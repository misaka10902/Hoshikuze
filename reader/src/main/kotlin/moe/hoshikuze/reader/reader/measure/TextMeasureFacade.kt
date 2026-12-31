package moe.hoshikuze.reader.reader.measure
import moe.hoshikuze.reader.core.model.FootnoteRef
import moe.hoshikuze.reader.core.model.RubyAnnotation
import moe.hoshikuze.reader.core.model.TextColorSpan
import moe.hoshikuze.reader.core.model.TextLink
import moe.hoshikuze.reader.reader.api.ReaderSettings
interface TextMeasureFacade {
    fun measureParagraph(
        text: String,
        style: ResolvedTextStyle,
        widthPx: Int,
    ): MeasuredParagraph
    fun measureParagraph(
        text: String,
        style: ResolvedTextStyle,
        widthPx: Int,
        inlineImages: List<InlineImageSpan>,
    ): MeasuredParagraph = measureParagraph(text, style, widthPx)
    fun measureParagraph(
        text: String,
        style: ResolvedTextStyle,
        widthPx: Int,
        inlineImages: List<InlineImageSpan>,
        ruby: List<RubyAnnotation>,
    ): MeasuredParagraph = measureParagraph(text, style, widthPx, inlineImages)
}
data class InlineImageSpan(
    val offset: Int,
    val resourceId: String?,
    val width: Float,
    val height: Float,
    val spaceBefore: Float,
    val spaceAfter: Float,
    val sourceIndex: Int = -1,
)
data class InlineImagePlacement(val span: InlineImageSpan, val line: Int, val left: Float, val top: Float)
interface MeasuredParagraph {
    val lineCount: Int
    fun lineTop(line: Int): Float
    fun lineBottom(line: Int): Float
    fun lineStartOffset(line: Int): Int
    fun lineEndOffset(line: Int): Int
    val text: String
    fun offsetForPosition(x: Float, y: Float): Int
    fun wordBoundary(offset: Int): IntRange
    val renderHandle: Any?
    val dialogueRanges: List<IntRange> get() = emptyList()
    val colorSpans: List<TextColorSpan> get() = emptyList()
    val links: List<TextLink> get() = emptyList()
    val footnotes: List<FootnoteRef> get() = emptyList()
    val inlineImages: List<InlineImagePlacement> get() = emptyList()
    val inlineImageSpaceOffsets: List<Int> get() = emptyList()
    fun layoutOffset(textOffset: Int, afterImages: Boolean): Int = textOffset
}
data class ResolvedTextStyle(
    val fontSizePx: Float,
    val lineHeightPx: Float,
    val fontId: String,
    val firstLineIndentEm: Float,
    val isBold: Boolean = false,
    val justify: Boolean = true,
    val letterSpacingEm: Float = 0f,
    val fontWeight: Int = ReaderSettings.FONT_WEIGHT_NORMAL,
    val isBodyText: Boolean = false,
) {
    internal val indentWidthEm: Float get() = firstLineIndentEm * (1f + letterSpacingEm)
}
