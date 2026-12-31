package moe.hoshikuze.reader.data.repo
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
data class FolderBook(
    val uri: Uri,
    val name: String,
    val folder: String,
    val size: Long,
    val format: String,
)
data class FolderScan(
    val folderName: String,
    val books: List<FolderBook>,
    val truncated: Boolean,
)
class LocalFolderScanner(private val context: Context) {
    suspend fun scan(treeUri: Uri, maxBooks: Int = MAX_BOOKS, maxDepth: Int = MAX_DEPTH, onProgress: (Int) -> Unit = {}): FolderScan = withContext(Dispatchers.IO) {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val folderName = displayName(DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId))
            ?: rootId.substringAfterLast(':').substringAfterLast('/').ifEmpty { "所选文件夹" }
        val books = ArrayList<FolderBook>()
        suspend fun visit(docId: String, path: List<String>): List<Pair<String, String>>? {
            currentCoroutineContext().ensureActive()
            val subDirs = ArrayList<Pair<String, String>>()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val cursor = context.contentResolver.query(children, COLUMNS, null, null, null)
                ?: error("无法读取文件夹，请检查目录是否仍然可用")
            cursor.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR ->
                            if (!name.startsWith('.')) subDirs += id to name
                        else -> {
                            val format = FolderBooks.formatOf(name) ?: continue
                            if (books.size >= maxBooks) return null
                            books += FolderBook(
                                uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                                name = name,
                                folder = path.joinToString(" / "),
                                size = if (c.isNull(3)) 0L else c.getLong(3),
                                format = format,
                            )
                            onProgress(books.size)
                        }
                    }
                }
            }
            return subDirs
        }
        val truncated = walkFolderTree(rootId, maxDepth, ::visit)
        FolderScan(folderName, FolderBooks.sorted(books), truncated)
    }
    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
    companion object {
        const val MAX_DEPTH = 6
        const val MAX_BOOKS = 1000
        private val COLUMNS = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )
    }
}
internal suspend fun walkFolderTree(
    rootId: String,
    maxDepth: Int,
    visit: suspend (String, List<String>) -> List<Pair<String, String>>?,
): Boolean {
    var depthLimited = false
    suspend fun walk(id: String, path: List<String>): Boolean {
        val subDirs = visit(id, path) ?: return true
        if (path.size >= maxDepth) {
            depthLimited = depthLimited || subDirs.isNotEmpty()
            return false
        }
        return subDirs.sortedWith(compareBy(FolderBooks.NAME_ORDER) { it.second })
            .any { (childId, name) -> walk(childId, path + name) }
    }
    return walk(rootId, emptyList()) || depthLimited
}
object FolderBooks {
    fun groupName(rootName: String, relativeFolder: String): String =
        listOf(rootName.trim(), relativeFolder.trim()).filter { it.isNotEmpty() }.joinToString(" / ")
    fun formatOf(fileName: String): String? {
        if (fileName.startsWith('.')) return null
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return ext.takeIf { localBookTypeForExtension(it) != null }?.uppercase()
    }
    val NAME_ORDER: Comparator<String> = String.CASE_INSENSITIVE_ORDER
    fun sorted(books: List<FolderBook>): List<FolderBook> =
        books.sortedWith(
            compareBy<FolderBook> { it.folder.isNotEmpty() }
                .thenBy(NAME_ORDER) { it.folder }
                .thenBy(NAME_ORDER) { it.name },
        )
}
