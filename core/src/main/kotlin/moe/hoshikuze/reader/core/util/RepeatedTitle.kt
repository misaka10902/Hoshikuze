package moe.hoshikuze.reader.core.util
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import java.text.Normalizer
object RepeatedTitle {
    private const val MAX_LEADING = 4
    private const val MIN_PARTIAL = 2
    fun strip(elements: List<ContentElement>, chapterTitle: String, bookTitle: String = ""): List<ContentElement> =
        strip(ChapterContent(elements), chapterTitle, bookTitle).elements
    fun strip(content: ChapterContent, chapterTitle: String, bookTitle: String = ""): ChapterContent {
        val title = titleKey(chapterTitle)
        if (title.isEmpty()) return content
        val book = key(bookTitle)
        val withBook = if (book.isEmpty()) null else book + title
        val range = repeatedRange(content.elements, title, withBook)
        val legacy = content.legacyElements?.let { it.without(repeatedRange(it, title, withBook)) }
        if (range == null && legacy === content.legacyElements) return content
        return content.copy(
            elements = content.elements.without(range),
            anchors = if (range == null) content.anchors else content.anchors.mapValues { (_, index) ->
                index - (index - range.first).coerceIn(0, range.last - range.first + 1)
            },
            legacyElements = legacy,
        )
    }
    private fun List<ContentElement>.without(range: IntRange?): List<ContentElement> =
        if (range == null) this else take(range.first) + drop(range.last + 1)
    private fun repeatedRange(elements: List<ContentElement>, title: String, withBook: String?): IntRange? {
        val limit = minOf(elements.size, MAX_LEADING)
        var first = 0
        while (first < limit && elements[first] is ContentElement.Image) first++
        var cut = first
        var pending = ""
        for (i in first until limit) {
            val el = elements[i]
            val text = when (el) {
                is ContentElement.Heading -> el.text
                is ContentElement.Paragraph -> if (el.inlineImages.isEmpty() && !el.isTableCaption) el.text else break
                else -> break
            }
            val k = titleKey(text)
            if (k.isEmpty()) break
            if (first == 0 && el is ContentElement.Heading && pending.isEmpty() && isTitleHeading(k, title, withBook)) {
                cut = i + 1
                continue
            }
            val joined = pending + k
            if (joined == title || joined == withBook) {
                cut = i + 1
                pending = ""
                continue
            }
            if (title.startsWith(joined) || withBook?.startsWith(joined) == true) {
                pending = joined
                continue
            }
            break
        }
        return if (cut == first) null else first until cut
    }
    private fun isTitleHeading(k: String, title: String, withBook: String?): Boolean =
        k == title || k == withBook || (k.length >= MIN_PARTIAL && title.contains(k))
    private val ordinal = Regex("第\\s*([${ChapterTitles.CN_DIGITS}]{1,16})\\s*([章节節回话話卷部篇])")
    private fun titleKey(text: String): String = key(ordinal.replace(text) { match ->
        val number = ChapterTitles.parseNumber(match.groupValues[1]) ?: return@replace match.value
        "第$number${match.groupValues[2]}"
    })
    internal fun key(text: String): String {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
        val sb = StringBuilder(normalized.length)
        var i = 0
        while (i < normalized.length) {
            val cp = normalized.codePointAt(i)
            if (Character.isLetterOrDigit(cp)) sb.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return sb.toString()
    }
}
