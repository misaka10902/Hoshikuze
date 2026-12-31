package moe.hoshikuze.reader.reader.api
import moe.hoshikuze.reader.core.model.ChapterContent
data class ReadPosition(
    val chapterIndex: Int,
    val charOffset: Int,
)
enum class FlipDirection { FORWARD, BACKWARD }
interface ReaderBookSource {
    val chapterCount: Int
    fun chapterTitle(index: Int): String?
    suspend fun loadChapter(index: Int): ChapterContent
    suspend fun loadImage(resourceId: String): ByteArray?
}
