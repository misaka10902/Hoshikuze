package moe.hoshikuze.reader.data.repo
import moe.hoshikuze.reader.core.model.BookHandle
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.FootnoteBody
import moe.hoshikuze.reader.reader.api.ReaderBookSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
class LocalReaderBookSource private constructor(private val shared: SharedHandle) : ReaderBookSource, AutoCloseable {
    constructor(handle: BookHandle) : this(SharedHandle(handle))
    private val handle get() = shared.handle
    private var closed = false
    @Synchronized
    internal fun retain(): LocalReaderBookSource {
        check(!closed)
        shared.retain()
        return LocalReaderBookSource(shared)
    }
    val toc get() = handle.toc
    internal val hasNestedToc = handle.toc.any { it.level > 0 }
    override val chapterCount: Int get() = handle.chapters.size
    override fun chapterTitle(index: Int): String? =
        handle.chapters.getOrNull(index)?.title
    override suspend fun loadChapter(index: Int): ChapterContent = withContext(Dispatchers.IO) {
        retain().use { it.handle.loadChapter(index) }
    }
    override suspend fun loadImage(resourceId: String): ByteArray? = withContext(Dispatchers.IO) {
        retain().use { it.handle.loadResource(resourceId)?.data }
    }
    suspend fun resolveFootnote(noteId: String): FootnoteBody? = withContext(Dispatchers.IO) {
        retain().use { it.handle.resolveFootnote(noteId) }
    }
    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        shared.release()
    }
    private class SharedHandle(val handle: BookHandle) {
        private var references = 1
        @Synchronized
        fun retain() { references++ }
        @Synchronized
        fun release() {
            references--
            if (references == 0) handle.close()
        }
    }
}
