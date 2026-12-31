package moe.hoshikuze.reader.core.model
import java.io.Closeable
import java.io.File
data class BookMetadata(
    val title: String,
    val author: String? = null,
    val description: String? = null,
    val language: String? = null,
    val identifier: String? = null,
    val cover: ImageBlob? = null,
)
class ImageBlob(
    val data: ByteArray,
    val mimeType: String? = null,
)
@kotlinx.serialization.Serializable
data class TocEntry(
    val title: String,
    val chapterIndex: Int,
    val anchor: String? = null,
    val level: Int = 0,
)
data class ChapterRef(
    val index: Int,
    val title: String,
)
data class TextColorSpan(
    val start: Int,
    val endExclusive: Int,
    val argb: Int,
)
sealed interface LinkTarget {
    data class Internal(val chapterIndex: Int, val anchor: String? = null) : LinkTarget
    data class External(val url: String) : LinkTarget
}
data class TextLink(
    val start: Int,
    val endExclusive: Int,
    val target: LinkTarget,
)
data class FootnoteRef(
    val start: Int,
    val endExclusive: Int,
    val noteId: String,
    val inlineImageIndex: Int? = null,
    val fallbackTarget: LinkTarget? = null,
)
data class FootnoteBody(
    val title: String? = null,
    val paragraphs: List<String>,
)
data class RubyAnnotation(
    val start: Int,
    val endExclusive: Int,
    val text: String,
    val fontScale: Float = 0.42f,
)
data class BookParagraphStyle(
    val fontScale: Float = 1f,
    val lineHeightEm: Float? = null,
    val letterSpacingEm: Float? = null,
    val marginTopEm: Float? = null,
    val marginBottomEm: Float? = null,
    val keepGroup: Int? = null,
)
sealed interface ContentElement {
    data class Paragraph(
        val text: String,
        val inlineImages: List<InlineImage> = emptyList(),
        val legacyLineNumbers: List<IntRange> = emptyList(),
        val isTableCaption: Boolean = false,
        val ruby: List<RubyAnnotation> = emptyList(),
        val bookStyle: BookParagraphStyle? = null,
        val legacyRubyRanges: List<IntRange> = emptyList(),
        val colorSpans: List<TextColorSpan> = emptyList(),
        val links: List<TextLink> = emptyList(),
        val footnotes: List<FootnoteRef> = emptyList(),
    ) : ContentElement
    data class Heading(
        val level: Int,
        val text: String,
        val ruby: List<RubyAnnotation> = emptyList(),
        val legacyRubyRanges: List<IntRange> = emptyList(),
        val colorSpans: List<TextColorSpan> = emptyList(),
        val links: List<TextLink> = emptyList(),
    ) : ContentElement
    data class Image(
        val resourceId: String,
        val alt: String? = null,
        val isPageArtwork: Boolean = false,
    ) : ContentElement
    data object Divider : ContentElement
    data class Code(val text: String, val language: String? = null) : ContentElement
    data class TableCell(
        val text: String,
        val column: Int,
        val columnCount: Int,
        val columnSpan: Int = 1,
        val isHeader: Boolean = false,
        val startsTable: Boolean = false,
    ) : ContentElement
    data class ListItem(val text: String, val marker: String, val depth: Int = 0) : ContentElement
    data class Quote(val text: String) : ContentElement
}
data class InlineImage(
    val offset: Int,
    val image: ContentElement.Image,
    val spaceBefore: Boolean = false,
    val spaceAfter: Boolean = false,
)
val ContentElement.charLength: Int
    get() = when (this) {
        is ContentElement.Paragraph -> text.length
        is ContentElement.Heading -> text.length
        is ContentElement.Image -> 0
        ContentElement.Divider -> 1
        is ContentElement.Code -> text.length
        is ContentElement.TableCell -> text.length
        is ContentElement.ListItem -> text.length
        is ContentElement.Quote -> text.length
    }
val ContentElement.textOrNull: String?
    get() = when (this) {
        is ContentElement.Paragraph -> text
        is ContentElement.Heading -> text
        is ContentElement.Code -> text
        is ContentElement.TableCell -> text
        is ContentElement.ListItem -> text
        is ContentElement.Quote -> text
        is ContentElement.Image, ContentElement.Divider -> null
    }
fun ContentElement.asParagraph(): ContentElement = when (this) {
    is ContentElement.ListItem -> ContentElement.Paragraph("$marker $text")
    is ContentElement.Quote -> ContentElement.Paragraph(text.replace(LINE_BREAKS, " ").trim())
    else -> this
}
private val LINE_BREAKS = Regex("\\s*\\n\\s*")
data class ChapterContent(
    val elements: List<ContentElement>,
    val anchors: Map<String, Int> = emptyMap(),
    val legacyElements: List<ContentElement>? = null,
    val footnotes: Map<String, FootnoteBody> = emptyMap(),
    val anchorOffsets: Map<String, Int> = emptyMap(),
)
interface BookHandle : Closeable {
    val metadata: BookMetadata
    val chapters: List<ChapterRef>
    val toc: List<TocEntry>
    fun loadChapter(index: Int): ChapterContent
    fun loadResource(resourceId: String): ImageBlob?
    fun resolveFootnote(noteId: String): FootnoteBody? = null
}
interface BookParser {
    fun sniff(file: File): Boolean
    @Throws(BookParseException::class)
    fun open(file: File): BookHandle
    fun evictCache(file: File) {}
}
sealed class BookParseException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class DrmProtected(message: String) : BookParseException(message)
    class Corrupted(message: String, cause: Throwable? = null) : BookParseException(message, cause)
}
