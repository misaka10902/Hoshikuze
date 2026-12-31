package moe.hoshikuze.reader.data.repo
import android.content.Context
import android.net.Uri
import androidx.room3.withWriteTransaction
import moe.hoshikuze.reader.core.model.BookHandle
import moe.hoshikuze.reader.core.model.BookParserRegistry
import moe.hoshikuze.reader.core.util.htmlToPlainText
import moe.hoshikuze.reader.data.db.HoshikuzeDb
import moe.hoshikuze.reader.data.db.dao.BookDao
import moe.hoshikuze.reader.data.db.dao.ChapterDao
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import moe.hoshikuze.reader.data.db.entity.ShelfGroups
import moe.hoshikuze.reader.data.db.entity.ChapterEntity
import moe.hoshikuze.reader.data.db.entity.hasSameReadingSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
class BookRepository(
    private val context: Context,
    private val db: HoshikuzeDb,
    private val bookDao: BookDao,
    private val chapterDao: ChapterDao,
    private val parserRegistry: BookParserRegistry,
) {
    private val localImportMutex = Mutex()
    val books: Flow<List<BookEntity>> = bookDao.observeAll()
    suspend fun getBook(id: String): BookEntity? = bookDao.getById(id)
    fun observeBook(id: String): Flow<BookEntity?> = bookDao.observeById(id)
    suspend fun shelfLocalBookIdByKey(title: String, author: String?): String? =
        shelfLocalBookByKey(title, author)?.id
    private suspend fun localBooksByKey(
        title: String, author: String?, includeRemoved: Boolean = false, includeTxt: Boolean = false,
    ): List<BookEntity> {
        val key = bookKey(title, author)
        return bookDao.findLocalBooks(key.first, key.second, includeRemoved, BOOK_KEY_WHITESPACE, includeTxt)
    }
    private suspend fun shelfLocalBookByKey(title: String, author: String?, includeRemoved: Boolean = false): BookEntity? {
        val matches = localBooksByKey(title, author, includeRemoved)
        return matches.firstOrNull { it.inShelf && it.hasLocalFile() }
            ?: matches.firstOrNull { it.inShelf }
            ?: matches.firstOrNull { it.hasLocalFile() } ?: matches.firstOrNull()
    }
    private fun booksDir(): File = File(context.filesDir, "books").apply { mkdirs() }
    private fun coversDir(): File = File(context.filesDir, "covers").apply { mkdirs() }
    suspend fun importLocalBook(
        uri: Uri,
        initialGroup: String? = null,
        selectedDisplayName: String? = null,
    ): Result<LocalImportResult> = withContext(Dispatchers.IO) {
        try {
            val displayName = selectedDisplayName ?: context.contentResolver.queryDisplayName(uri)
                ?: "book_${System.currentTimeMillis()}.txt"
            Result.success(importUri(uri, displayName, initialGroup))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    private suspend fun importUri(
        uri: Uri, displayName: String, initialGroup: String? = null,
    ) = importCopy(displayName, initialGroup) { dest ->
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        } ?: error("无法读取所选文件")
    }
    suspend fun importLocalFile(file: File, displayName: String = file.name): Result<LocalImportResult> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(importCopy(displayName) { dest -> file.copyTo(dest, overwrite = true) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    private suspend fun importCopy(
        displayName: String,
        initialGroup: String? = null,
        copy: (File) -> Unit,
    ): LocalImportResult = localImportMutex.withLock {
        val bookId = UUID.randomUUID().toString()
        val ext = displayName.substringAfterLast('.', "txt").lowercase()
        val dest = File(booksDir(), "$bookId.$ext")
        try {
            copy(dest)
            insertCopiedLocal(dest, displayName, bookId, ext, initialGroup)
        } catch (e: Exception) {
            withContext(NonCancellable) { rollbackImport(dest, bookId) }
            throw e
        }
    }
    private suspend fun rollbackImport(dest: File, bookId: String) {
        if (bookDao.countByLocalPath(dest.absolutePath) > 0) return
        parserRegistry.evictCaches(dest)
        dest.delete()
        File(coversDir(), "$bookId.img").delete()
        bookDao.hardDelete(bookId)
        chapterDao.deleteByBook(bookId)
    }
    internal suspend fun restoreLocalBook(
        bookId: String,
        extension: String,
        receive: suspend (File) -> Unit,
    ): Unit = restoreLocalFile(bookId, extension, originalName = null, receive)
    suspend fun recoverLocalBook(bookId: String, uri: Uri) {
        val file = context.contentResolver.resolveExternalFile(uri, mimeType = null)
        require(file is ExternalFile) { "请选择 TXT 或 EPUB 书籍文件。" }
        val name = file.displayName
        val extension = name.substringAfterLast('.').lowercase()
        restoreLocalFile(bookId, extension, originalName = name) { part ->
            context.contentResolver.openInputStream(uri)?.use { input ->
                part.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取所选原文件")
        }
    }
    private suspend fun restoreLocalFile(
        bookId: String,
        extension: String,
        originalName: String?,
        receive: suspend (File) -> Unit,
    ): Unit = withContext(Dispatchers.IO) {
        val fileId = UUID.randomUUID().toString()
        val dest = File(booksDir(), "$fileId.$extension")
        val part = File.createTempFile("restore", ".part", context.cacheDir)
        try {
            receive(part)
            check(part.renameTo(dest)) { "无法写入书籍文件" }
            localImportMutex.withLock {
                insertCopiedLocal(dest, originalName ?: dest.name, fileId, extension, restoreId = bookId, verifyMetadata = originalName != null)
            }
        } catch (e: Exception) {
            withContext(NonCancellable) {
                part.delete()
                if (bookDao.countByLocalPath(dest.absolutePath) == 0) {
                    parserRegistry.evictCaches(dest)
                    dest.delete()
                    File(coversDir(), "$fileId.img").delete()
                }
            }
            throw e
        }
    }
    private suspend fun insertCopiedLocal(
        dest: File,
        displayName: String,
        bookId: String,
        ext: String,
        initialGroup: String? = null,
        restoreId: String? = null,
        verifyMetadata: Boolean = false,
    ): LocalImportResult {
        val handle = parserRegistry.open(dest)
        return handle.use { book ->
            val now = System.currentTimeMillis()
            val type = localBookTypeForExtension(ext) ?: BookType.LOCAL_TXT
            val fallbackTitle = displayName.substringBeforeLast('.').trim()
            val title = if (type == BookType.LOCAL_TXT) {
                fallbackTitle
            } else {
                book.metadata.title.takeIf { it.isNotBlank() && it != "未命名" } ?: fallbackTitle
            }.ifBlank { "未命名" }
            val author = book.metadata.author.orEmpty()
            var coverFile: File? = null
            val coverPath = book.metadata.cover?.let { cover ->
                val f = File(coversDir(), "$bookId.img")
                f.writeBytes(cover.data)
                coverFile = f
                f.absolutePath
            }
            if (restoreId != null) {
                val hash = dest.sha256()
                val chapters = book.detailChapters(restoreId)
                db.withWriteTransaction {
                    val existing = bookDao.getById(restoreId)
                    if (existing?.hidden == true && !verifyMetadata) throw HiddenBookFileException()
                    val eligible = if (verifyMetadata) existing?.inShelf == true && !existing.deleted && existing.type in BookType.LOCAL_TXT..BookType.LOCAL_EPUB else existing?.canBackUpFile() == true
                    check(existing != null && eligible && existing.type == type) {
                        "书架条目已变更，请同步书架后重试"
                    }
                    check(!existing.hasLocalFile()) { "本机已有原文件" }
                    if (verifyMetadata) verifyOriginal(existing, title, author, hash, chapters)
                    bookDao.update(existing.copy(
                        localPath = dest.absolutePath,
                        localFileHash = hash,
                        coverPath = coverPath,
                        totalChapters = chapters.size,
                    ))
                    chapterDao.deleteByBook(restoreId)
                    chapterDao.upsertAll(chapters)
                }
                return@use LocalImportResult.Added(restoreId)
            }
            val key = bookKey(title, author)
            suspend fun candidates() = localBooksByKey(
                title, author, includeRemoved = true, includeTxt = type == BookType.LOCAL_TXT,
            )
            val matches = candidates()
            val exact = matches.filter { bookKey(it.title, it.author) == key }
            val onShelf = exact.firstOrNull { it.inShelf && it.hasLocalFile() } ?: exact.firstOrNull { it.inShelf }
            fun discardCopy() {
                parserRegistry.evictCaches(dest)
                dest.delete()
                coverFile?.delete()
            }
            if (matches.size == exact.size && onShelf?.hasLocalFile() == true) {
                discardCopy()
                return@use LocalImportResult.AlreadyOnShelf(onShelf.id)
            }
            val hash = dest.sha256()
            suspend fun oldHash(path: String): String? = try {
                File(path).sha256()
            } catch (_: java.io.IOException) {
                null
            }
            val txtMatch = if (matches.size != exact.size) {
                val sameFile = matches.filter { candidate ->
                    candidate.type == BookType.LOCAL_TXT &&
                        (candidate.localFileHash ?: candidate.localPath?.let { oldHash(it) }) == hash
                }
                check(sameFile.size <= 1) { "书架中有多本同名 TXT，请先移出多余的条目" }
                sameFile.singleOrNull()
            } else null
            val existing = txtMatch ?: onShelf ?: findMatchingRemovedLocalBook(exact, hash, ::oldHash)
            val id = existing?.id ?: bookId
            val useExistingFile = existing?.hasLocalFile() == true
            if (existing?.inShelf == true && useExistingFile) {
                discardCopy()
                return@use LocalImportResult.AlreadyOnShelf(id)
            }
            val chapters = if (useExistingFile) emptyList() else book.detailChapters(id)
            val intro = book.metadata.description?.htmlToPlainText()
            db.withWriteTransaction {
                val fresh = existing?.let { checkNotNull(bookDao.getById(it.id)) }
                if (existing != null) {
                    check(
                        fresh != null && !fresh.deleted && fresh.hasSameReadingSource(existing) &&
                            fresh.localFileHash == existing.localFileHash && fresh.hasLocalFile() == useExistingFile &&
                            bookKey(fresh.title, fresh.author) == bookKey(existing.title, existing.author)
                    ) { "书架条目已变更，请重新选择文件" }
                }
                val row = when {
                    fresh == null -> BookEntity(
                        id = id, type = type, title = title, author = author, intro = intro,
                        groupName = ShelfGroups.encode(listOfNotNull(initialGroup)),
                        addedAt = now, updatedAt = now,
                    )
                    !fresh.inShelf -> {
                        check(fresh.removedFromShelf)
                        fresh.copy(inShelf = true, removedFromShelf = false, updatedAt = now)
                    }
                    else -> fresh
                }
                val linked = if (useExistingFile) row else {
                    check(row.localFileHash == null || row.localFileHash == hash) { "文件内容与书架上的原书不同" }
                    row.copy(
                        type = type, localPath = dest.absolutePath, localFileHash = hash, coverPath = coverPath,
                        intro = row.intro ?: intro, totalChapters = chapters.size,
                    )
                }
                if (fresh == null) bookDao.upsert(linked) else if (linked != fresh) bookDao.update(linked)
                if (!useExistingFile) {
                    if (fresh != null) chapterDao.deleteByBook(id)
                    chapterDao.upsertAll(chapters)
                }
            }
            if (useExistingFile) discardCopy()
            LocalImportResult.Added(id)
        }
    }
    fun BookHandle.detailChapters(bookId: String): List<ChapterEntity> {
        val indices = chapters.indices
        val rows = ArrayList<ChapterEntity>()
        val seen = HashSet<Int>()
        for (entry in toc) {
            if (entry.chapterIndex in indices && seen.add(entry.chapterIndex)) {
                rows += ChapterEntity(bookId, entry.chapterIndex, entry.title)
            }
        }
        if (rows.isEmpty()) {
            chapters.forEach { rows += ChapterEntity(bookId, it.index, it.title) }
        }
        return rows.sortedBy { it.index }
    }
    suspend fun refreshChapters(bookId: String) = withContext(Dispatchers.IO) {
        val book = bookDao.getById(bookId) ?: return@withContext
        val file = book.localPath?.let(::File)?.takeIf { it.isFile } ?: return@withContext
        val rows = runCatching { parserRegistry.open(file).use { it.detailChapters(bookId) } }.getOrNull().orEmpty()
        if (rows.isEmpty()) return@withContext
        val stored = chapterDao.getByBook(bookId)
        if (stored == rows && book.totalChapters == rows.size) return@withContext
        db.withWriteTransaction {
            chapterDao.deleteByBook(bookId)
            chapterDao.upsertAll(rows)
            val fresh = bookDao.getById(bookId)
            if (fresh != null && fresh.totalChapters != rows.size) bookDao.update(fresh.copy(totalChapters = rows.size))
        }
    }
    private suspend fun verifyOriginal(
        existing: BookEntity, title: String, author: String, hash: String, chapters: List<ChapterEntity>,
    ) {
        if (existing.localFileHash != null) {
            check(hash == existing.localFileHash) { "文件内容与原书不同，请选择原文件" }
            return
        }
        val previous = chapterDao.getByBook(existing.id)
        val originalAuthor = if (existing.type == BookType.LOCAL_TXT) existing.author else author
        check(
            bookKey(title, originalAuthor) == bookKey(existing.title, existing.author) &&
                (existing.totalChapters == 0 || existing.totalChapters == chapters.size) &&
                (previous.isEmpty() || previous.map { it.title } == chapters.map { it.title }),
        ) { "书名、作者或目录与原书不同，请检查所选文件" }
    }
    suspend fun removeFromShelf(ids: Collection<String>, clearFiles: Boolean = false) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        if (clearFiles) ids.mapNotNull { bookDao.getById(it) }.forEach(::deleteLocalFiles)
        val now = System.currentTimeMillis()
        db.withWriteTransaction {
            for (id in ids) bookDao.removeFromShelf(id, now)
        }
    }
    fun needsLocalFile(book: BookEntity): Boolean = !book.hasLocalFile()
    suspend fun deleteBook(id: String) = deleteBooks(listOf(id))
    suspend fun deleteBooks(ids: Collection<String>) = withContext(Dispatchers.IO) {
        localImportMutex.withLock {
            val books = ids.mapNotNull { bookDao.getById(it) }
            if (books.isEmpty()) return@withLock
            books.forEach { deleteLocalFiles(it) }
            val now = System.currentTimeMillis()
            db.withWriteTransaction {
                for (book in books) softDeleteRows(book.id, now)
            }
        }
    }
    private suspend fun softDeleteRows(id: String, now: Long) {
        chapterDao.deleteByBook(id)
        db.bookmarkDao().deleteByBook(id)
        bookDao.softDelete(id, now)
    }
    fun deleteLocalFiles(book: BookEntity, keepCustomCover: Boolean = false) {
        book.localPath?.let { parserRegistry.evictCaches(File(it)) }
        deleteOwnedFile(book.localPath, booksDir())
        deleteOwnedFile(book.coverPath, coversDir())
        if (!keepCustomCover) deleteCustomCover(book.customCoverPath)
    }
    internal fun deleteCustomCover(path: String?) = deleteOwnedFile(path, coversDir())
    suspend fun editGroups(ids: Collection<String>, changes: Map<String, Boolean>) {
        val now = System.currentTimeMillis()
        db.withWriteTransaction {
            for (id in ids) {
                val book = bookDao.getById(id)?.takeIf { it.inShelf && !it.deleted } ?: continue
                val updated = ShelfGroups.edit(book.groupName, changes)
                if (updated != book.groupName) bookDao.setGroup(id, updated, now)
            }
        }
    }
    suspend fun setHiddenAll(ids: Collection<String>, hidden: Boolean) {
        val now = System.currentTimeMillis()
        db.withWriteTransaction { for (id in ids) bookDao.setHidden(id, hidden, now) }
    }
    suspend fun markOpened(id: String) {
        bookDao.markOpened(id, System.currentTimeMillis())
    }
    suspend fun setHidden(id: String, hidden: Boolean) {
        bookDao.setHidden(id, hidden, System.currentTimeMillis())
    }
    suspend fun saveProgress(id: String, chapterIndex: Int, charOffset: Int) {
        bookDao.updateProgress(id, chapterIndex, charOffset, System.currentTimeMillis())
    }
    fun openLocal(book: BookEntity): BookHandle {
        val file = book.localPath?.let(::File)?.takeIf { it.isFile }
            ?: error("这本书的原文件不在本机，请重新导入原文件")
        return parserRegistry.open(file)
    }
}
private val BOOK_FILE_TYPES = mapOf(
    "txt" to BookType.LOCAL_TXT,
    "epub" to BookType.LOCAL_EPUB,
)
internal fun localBookTypeForExtension(extension: String): Int? = BOOK_FILE_TYPES[extension]
internal fun BookEntity.hasLocalFile(): Boolean = localPath?.let { File(it).isFile } == true
internal suspend fun findMatchingRemovedLocalBook(
    candidates: List<BookEntity>,
    fileHash: String,
    computeFileHash: suspend (String) -> String?,
): BookEntity? = candidates
    .filter { !it.inShelf && it.removedFromShelf }
    .firstOrNull { candidate ->
        candidate.localFileHash == fileHash ||
            (candidate.localFileHash == null && candidate.hasLocalFile() && computeFileHash(candidate.localPath!!) == fileHash)
    }
internal fun BookEntity.clearDeletedProgress(): BookEntity = if (!deleted) this else copy(
    readChapterIndex = 0, readCharOffset = 0, readAt = 0, openedAt = 0,
)
fun bookKey(title: String, author: String?): Pair<String, String> =
    title.trim() to author?.trim().orEmpty()
sealed interface LocalImportResult {
    val bookId: String
    data class Added(override val bookId: String) : LocalImportResult
    data class AlreadyOnShelf(override val bookId: String) : LocalImportResult
}
internal const val BOOK_KEY_WHITESPACE = "\u0009\u000a\u000b\u000c\u000d\u001c\u001d\u001e\u001f\u0020" +
    "\u00a0\u1680\u2000\u2001\u2002\u2003\u2004\u2005\u2006\u2007\u2008\u2009\u200a" +
    "\u2028\u2029\u202f\u205f\u3000"
