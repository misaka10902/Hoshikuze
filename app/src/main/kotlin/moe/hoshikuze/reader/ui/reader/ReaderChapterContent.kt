package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.util.RepeatedTitle
import moe.hoshikuze.reader.data.repo.ChineseConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
internal fun prepareReaderChapter(content: ChapterContent, title: String, bookTitle: String): ChapterContent =
    RepeatedTitle.strip(content, title, bookTitle)
internal suspend fun readerChapterText(
    title: String,
    content: ChapterContent,
    simplify: Boolean,
    chineseConverter: ChineseConverter,
): ReaderChineseText {
    if (!simplify && content.legacyElements == null) return ReaderChineseText(title, content)
    return withContext(Dispatchers.Default) {
        if (simplify) {
            simplifyReaderChapter(title, content, chineseConverter::toSimplified) { ensureActive() }
        } else {
            ReaderChineseText(title, content, bookFormatOffsets(title, content) { ensureActive() })
        }
    }
}
