package moe.hoshikuze.reader.reader.measure
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.font.Font
import moe.hoshikuze.reader.core.model.RubyAnnotation
import moe.hoshikuze.reader.core.model.inlineImageSpaceOffsets
import moe.hoshikuze.reader.reader.api.ReaderSettings
import java.io.File
interface FontRegistry {
    fun resolve(fontId: String): FontFamily
}
object SystemFontRegistry : FontRegistry {
    override fun resolve(fontId: String): FontFamily = when (fontId) {
        "serif" -> FontFamily.Serif
        "sans" -> FontFamily.SansSerif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Default
    }
}
class FileFontRegistry internal constructor(
    private val fontsDir: File,
    private val loadFontFamily: (File) -> FontFamily,
) : FontRegistry {
    constructor(fontsDir: File) : this(fontsDir, { FontFamily(Font(it)) })
    private val cache = HashMap<String, Pair<Long, FontFamily>>()
    fun evictAfterDelete(fontId: String, deleteFile: () -> Unit) {
        synchronized(cache) {
            deleteFile()
            cache.remove(fontId)
        }
    }
    override fun resolve(fontId: String): FontFamily {
        if (!ReaderSettings.isFileFont(fontId)) return SystemFontRegistry.resolve(fontId)
        return synchronized(cache) {
            val file = File(fontsDir, fontId.removePrefix(ReaderSettings.FONT_FILE_PREFIX))
            if (file.parentFile?.canonicalPath != fontsDir.canonicalPath || !file.isFile) {
                cache.remove(fontId)
                return@synchronized FontFamily.Default
            }
            val stamp = file.lastModified()
            cache[fontId]?.let { (at, family) -> if (at == stamp) return@synchronized family }
            loadFontFamily(file).also { cache[fontId] = stamp to it }
        }
    }
}
@Suppress("DEPRECATION")
class ComposeTextMeasureFacade(
    private val fontFamilyResolver: FontFamily.Resolver,
    private val density: Density,
    private val fontRegistry: FontRegistry = SystemFontRegistry,
) : TextMeasureFacade {
    private val measurer = TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr, cacheSize = 0)
    private val styleCache = HashMap<ResolvedTextStyle, TextStyle>(4)
    override fun measureParagraph(text: String, style: ResolvedTextStyle, widthPx: Int): MeasuredParagraph {
        val width = widthPx.coerceAtLeast(1)
        val composeStyle = textStyleOf(style)
        val annotated = AnnotatedString(text)
        val result = if (style.justify && supportsMeasuredJustification(text)) {
            measureJustifiedParagraph(measurer, annotated, composeStyle, width, style.letterSpacingEm, density)
        } else {
            measurer.measure(annotated, composeStyle, constraints = Constraints(maxWidth = width))
        }
        return ComposeMeasuredParagraph(result, style.isBodyText)
    }
    override fun measureParagraph(
        text: String,
        style: ResolvedTextStyle,
        widthPx: Int,
        inlineImages: List<InlineImageSpan>,
    ): MeasuredParagraph = measureParagraph(text, style, widthPx, inlineImages, emptyList())
    override fun measureParagraph(
        text: String,
        style: ResolvedTextStyle,
        widthPx: Int,
        inlineImages: List<InlineImageSpan>,
        ruby: List<RubyAnnotation>,
    ): MeasuredParagraph {
        if (inlineImages.isEmpty() && ruby.isEmpty()) return measureParagraph(text, style, widthPx)
        val positions = if (inlineImages.isEmpty()) NO_IMAGES else IntArray(inlineImages.size)
        val annotated = if (inlineImages.isEmpty()) text else buildString {
            var start = 0
            for ((index, image) in inlineImages.withIndex()) {
                append(text, start, image.offset)
                positions[index] = length
                append('\uFFFC')
                start = image.offset
            }
            append(text, start, text.length)
        }
        val placeholders = if (inlineImages.isEmpty()) emptyList() else inlineImages.mapIndexed { index, image ->
            val placeholder = with(density) {
                Placeholder(
                    width = (image.width + image.spaceBefore + image.spaceAfter).toSp(),
                    height = image.height.toSp(),
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                )
            }
            AnnotatedString.Range(placeholder, positions[index], positions[index] + 1)
        }
        val width = widthPx.coerceAtLeast(1)
        val composeStyle = textStyleOf(style)
        if (ruby.isNotEmpty()) {
            val measured = measureRuby(
                measurer, annotated, composeStyle, style, width, density, fontFamilyResolver,
                placeholders, inlineImages, ruby,
            )
            return ComposeMeasuredParagraph(
                measured.result, style.isBodyText, text, positions, inlineImages, measured,
            )
        }
        val input = AnnotatedString(annotated)
        val result = if (style.justify && supportsMeasuredJustification(text)) {
            measureJustifiedParagraph(measurer, input, composeStyle, width, style.letterSpacingEm, density, placeholders)
        } else {
            measurer.measure(input, composeStyle, constraints = Constraints(maxWidth = width), placeholders = placeholders)
        }
        return ComposeMeasuredParagraph(result, style.isBodyText, text, positions, inlineImages)
    }
    private fun textStyleOf(style: ResolvedTextStyle): TextStyle = styleCache.getOrPut(style) {
        if (styleCache.size >= 64) styleCache.clear()
        val fontSizeSp = with(density) { style.fontSizePx.toSp() }
        val lineHeightSp = with(density) { style.lineHeightPx.toSp() }
        TextStyle(
            fontSize = fontSizeSp,
            lineHeight = lineHeightSp,
            fontFamily = fontRegistry.resolve(style.fontId),
            fontWeight = when {
                style.isBold -> FontWeight.Bold
                style.fontWeight == ReaderSettings.FONT_WEIGHT_LIGHT && ReaderSettings.isFileFont(style.fontId) ->
                    FontWeight.Normal
                else -> FontWeight(style.fontWeight)
            },
            textIndent = TextIndent(firstLine = style.indentWidthEm.em),
            textAlign = if (style.justify) TextAlign.Justify else TextAlign.Start,
            letterSpacing = style.letterSpacingEm.em,
            lineBreak = LineBreak.Paragraph,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None,
            ),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    private class ComposeMeasuredParagraph(
        private val result: TextLayoutResult,
        isBodyText: Boolean,
        override val text: String = result.layoutInput.text.text,
        private val imagePositions: IntArray = NO_IMAGES,
        spans: List<InlineImageSpan> = emptyList(),
        override val rubyLayout: RubyLayout? = null,
    ) : RubyParagraph {
        private var dialogue: List<IntRange>? = if (isBodyText) null else emptyList()
        override val dialogueRanges: List<IntRange>
            get() = dialogue ?: dialogueRanges(text).also { dialogue = it }
        private val lineTops: FloatArray
        private val lineBottoms: FloatArray
        private val lineStarts: IntArray
        private val lineEnds: IntArray
        init {
            val n = result.lineCount
            lineTops = FloatArray(n)
            lineBottoms = FloatArray(n)
            lineStarts = IntArray(n)
            lineEnds = IntArray(n)
            for (i in 0 until n) {
                lineTops[i] = result.getLineTop(i)
                lineBottoms[i] = result.getLineBottom(i)
                lineStarts[i] = textOffset(result.getLineStart(i))
                lineEnds[i] = textOffset(result.getLineEnd(i))
            }
        }
        override val lineCount: Int get() = lineTops.size
        override fun lineTop(line: Int): Float = lineTops[line]
        override fun lineBottom(line: Int): Float = lineBottoms[line]
        override fun lineStartOffset(line: Int): Int = lineStarts[line]
        override fun lineEndOffset(line: Int): Int = lineEnds[line]
        override val inlineImageSpaceOffsets = text.inlineImageSpaceOffsets(
            spans.asSequence().filter { it.spaceBefore > 0f || it.spaceAfter > 0f }.map(InlineImageSpan::offset),
        )
        override val inlineImages = spans.mapIndexedNotNull { index, span ->
            if (span.resourceId == null) return@mapIndexedNotNull null
            val position = imagePositions[index]
            val placeholder = result.layoutInput.placeholders.indexOfFirst { it.start == position }
            val rect = result.placeholderRects.getOrNull(placeholder) ?: return@mapIndexedNotNull null
            InlineImagePlacement(span, result.getLineForOffset(imagePositions[index]), rect.left + span.spaceBefore, rect.top)
        }
        private fun textOffset(offset: Int): Int {
            val index = imagePositions.binarySearch(offset)
            return offset - if (index >= 0) index else -index - 1
        }
        override fun layoutOffset(textOffset: Int, afterImages: Boolean): Int {
            var offset = textOffset
            for (position in imagePositions) {
                if (position > offset || (position == offset && !afterImages)) break
                offset++
            }
            return offset
        }
        override fun offsetForPosition(x: Float, y: Float): Int =
            textOffset(result.getOffsetForPosition(Offset(x, y)))
        override fun wordBoundary(offset: Int): IntRange {
            val len = text.length
            if (len == 0) return IntRange.EMPTY
            val safe = offset.coerceIn(0, len - 1)
            val range = result.getWordBoundary(layoutOffset(safe, afterImages = true))
            val start = textOffset(range.start)
            val end = textOffset(range.end)
            return if (end > start) {
                start until end
            } else {
                safe until (safe + 1).coerceAtMost(len)
            }
        }
        override val renderHandle: Any get() = result
    }
    private companion object {
        val NO_IMAGES = IntArray(0)
    }
}
