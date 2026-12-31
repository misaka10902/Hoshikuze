package moe.hoshikuze.reader.data.comic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import moe.hoshikuze.reader.data.db.entity.ShelfGroups

@Serializable
data class ComicShelfItem(
    val id: String,
    val title: String,
    val author: String = "",
    val coverUrl: String = "",
    val chapterCount: Int = 0,
    val addedAt: Long = 0L,
    val groupName: String = "",
)

@Serializable
data class ComicReadingProgress(
    val comicId: String,
    val chapterId: String,
    val page: Int = 0,
    val updatedAt: Long = 0L,
    val title: String = "",
    val author: String = "",
    val coverUrl: String = "",
    val chapterNumber: Int? = null,
    val chapterName: String = "",
    val pageCount: Int = 0,
)

class ComicLibrary(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()
    private val _shelf = MutableStateFlow(readShelf())
    val shelf: StateFlow<List<ComicShelfItem>> = _shelf.asStateFlow()
    private val _progress = MutableStateFlow(readProgress())
    val progress: StateFlow<List<ComicReadingProgress>> = _progress.asStateFlow()

    fun isOnShelf(comicId: String): Boolean = _shelf.value.any { it.id == comicId }

    fun toggleShelf(detail: ComicDetail) {
        if (isOnShelf(detail.id)) removeShelf(detail.id) else addShelf(detail)
    }

    fun addShelf(detail: ComicDetail) = synchronized(lock) {
        val item = ComicShelfItem(
            id = detail.id,
            title = detail.title,
            author = detail.authors.firstOrNull()?.name.orEmpty(),
            coverUrl = detail.coverUrl,
            chapterCount = detail.chapters.size,
            addedAt = System.currentTimeMillis(),
        )
        writeShelf(listOf(item) + _shelf.value.filterNot { it.id == detail.id })
    }

    fun removeShelf(comicId: String) = synchronized(lock) {
        writeShelf(_shelf.value.filterNot { it.id == comicId })
    }

    fun editGroups(ids: Set<String>, changes: Map<String, Boolean>) = synchronized(lock) {
        writeShelf(_shelf.value.map {
            if (it.id in ids) it.copy(groupName = ShelfGroups.edit(it.groupName, changes)) else it
        })
    }

    fun refreshShelf(detail: ComicDetail) = synchronized(lock) {
        if (_shelf.value.none { it.id == detail.id }) return@synchronized
        writeShelf(
            _shelf.value.map {
                if (it.id == detail.id) {
                    it.copy(
                        title = detail.title,
                        author = detail.authors.firstOrNull()?.name.orEmpty(),
                        coverUrl = detail.coverUrl,
                        chapterCount = detail.chapters.size,
                    )
                } else it
            },
        )
    }

    fun recordProgress(
        comicId: String,
        chapterId: String,
        page: Int,
        title: String = "",
        author: String = "",
        coverUrl: String = "",
        chapterNumber: Int? = null,
        chapterName: String = "",
        pageCount: Int = 0,
    ) = synchronized(lock) {
        val safePage = page.coerceAtLeast(0)
        val existing = _progress.value.firstOrNull { it.comicId == comicId }
        val shelfItem = _shelf.value.firstOrNull { it.id == comicId }
        val record = ComicReadingProgress(
            comicId = comicId,
            chapterId = chapterId,
            page = safePage,
            updatedAt = System.currentTimeMillis(),
            title = title.ifBlank { existing?.title.orEmpty().ifBlank { shelfItem?.title.orEmpty() } },
            author = author.ifBlank { existing?.author.orEmpty().ifBlank { shelfItem?.author.orEmpty() } },
            coverUrl = coverUrl.ifBlank { existing?.coverUrl.orEmpty().ifBlank { shelfItem?.coverUrl.orEmpty() } },
            chapterNumber = chapterNumber ?: existing?.chapterNumber,
            chapterName = chapterName.ifBlank { existing?.chapterName.orEmpty() },
            pageCount = pageCount.takeIf { it > 0 } ?: existing?.pageCount ?: 0,
        )
        if (existing == record) return@synchronized
        writeProgress((listOf(record) + _progress.value.filterNot { it.comicId == comicId }).take(PROGRESS_LIMIT))
    }
    fun removeProgress(comicId: String) = synchronized(lock) {
        writeProgress(_progress.value.filterNot { it.comicId == comicId })
    }
    fun clearProgress() = synchronized(lock) { writeProgress(emptyList()) }

    private fun writeShelf(items: List<ComicShelfItem>) {
        _shelf.value = items
        prefs.edit().putString(KEY_SHELF, JsonFormat.encodeToString(ShelfSerializer, items)).apply()
    }

    private fun writeProgress(items: List<ComicReadingProgress>) {
        _progress.value = items
        prefs.edit().putString(KEY_PROGRESS, JsonFormat.encodeToString(ProgressSerializer, items)).apply()
    }

    private fun readShelf(): List<ComicShelfItem> =
        prefs.getString(KEY_SHELF, null)?.let { raw ->
            runCatching { JsonFormat.decodeFromString(ShelfSerializer, raw) }.getOrNull()
        }.orEmpty()

    private fun readProgress(): List<ComicReadingProgress> =
        prefs.getString(KEY_PROGRESS, null)?.let { raw ->
            runCatching { JsonFormat.decodeFromString(ProgressSerializer, raw) }.getOrNull()
        }.orEmpty()

    private companion object {
        const val PREFS_NAME = "comic_library"
        const val KEY_SHELF = "shelf"
        const val KEY_PROGRESS = "progress"
        const val PROGRESS_LIMIT = 300
        val JsonFormat = Json { ignoreUnknownKeys = true }
        val ShelfSerializer = ListSerializer(ComicShelfItem.serializer())
        val ProgressSerializer = ListSerializer(ComicReadingProgress.serializer())
    }
}
