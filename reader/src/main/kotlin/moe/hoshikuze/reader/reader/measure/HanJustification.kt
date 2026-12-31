package moe.hoshikuze.reader.reader.measure
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.floor
internal fun supportsMeasuredJustification(text: String): Boolean =
    text.none { it == '\n' || it == '\r' || it == '\u2028' || it == '\u2029' || it == '\u0085' } &&
        (' ' in text || text.codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN })
internal fun measureJustifiedParagraph(
    measurer: TextMeasurer,
    text: AnnotatedString,
    style: TextStyle,
    width: Int,
    letterSpacingEm: Float,
    density: Density,
    placeholders: List<AnnotatedString.Range<Placeholder>> = emptyList(),
): TextLayoutResult {
    val constraints = Constraints(maxWidth = width)
    fun nativeJustification() = measurer.measure(text, style, constraints = constraints, placeholders = placeholders)
    val startStyle = style.copy(textAlign = TextAlign.Start)
    val plain = measurer.measure(text, startStyle, constraints = constraints, placeholders = placeholders)
    if (plain.lineCount <= 1) return plain
    if (plain.getParagraphDirection(0) != ResolvedTextDirection.Ltr) {
        return nativeJustification()
    }
    if ((0 until plain.lineCount - 1).none { width - plain.getLineRight(it) > FIT_TOLERANCE_PX }) return plain
    val fontSizePx = with(density) { style.fontSize.toPx() }
    val lines = List(plain.lineCount) { index ->
        val start = plain.getLineStart(index)
        val end = plain.getLineEnd(index)
        if (index == plain.lineCount - 1) return@List HanLine(start, end)
        val visibleEnd = plain.getLineEnd(index, visibleEnd = true)
        val ranges = hanSpacingRanges(text.text, start, visibleEnd)
        val characterCount = ranges.sumOf { (from, to) -> text.text.codePointCount(from, to) }
        val wordGaps = if (characterCount < 2) {
            (start until visibleEnd).dropWhile { text.text[it] == ' ' }.filter { text.text[it] == ' ' }
        } else emptyList()
        HanLine(start, end, ranges, characterCount, wordGaps)
    }
    if (lines.none { it.characterCount >= 2 || it.wordGaps.isNotEmpty() }) return nativeJustification()
    val trailingSpaces = buildList {
        val zeroWidth = Placeholder(0.sp, 0.sp, PlaceholderVerticalAlign.AboveBaseline)
        for (index in 0 until lines.lastIndex) {
            val visibleEnd = plain.getLineEnd(index, visibleEnd = true)
            for (offset in visibleEnd until lines[index].end) {
                if (text.text[offset] == ' ' || text.text[offset] == '\t') {
                    add(AnnotatedString.Range(zeroWidth, offset, offset + 1))
                }
            }
        }
    }
    fun measureLines(
        spacing: FloatArray,
        wordSpaces: List<AnnotatedString.Range<Placeholder>> = emptyList(),
    ): TextLayoutResult {
        val builder = AnnotatedString.Builder(text)
        lines.forEachIndexed { index, line ->
            if (line.start == line.end) return@forEachIndexed
            val indent = if (index == 0) style.textIndent ?: TextIndent.None else TextIndent.None
            builder.addStyle(ParagraphStyle(textIndent = indent, textDirection = TextDirection.Ltr), line.start, line.end)
            if (spacing[index] > 0f) {
                val tracking = SpanStyle(letterSpacing = (letterSpacingEm + spacing[index]).em)
                for ((start, end) in line.ranges) builder.addStyle(tracking, start, end)
            }
        }
        val allPlaceholders = (placeholders + trailingSpaces + wordSpaces).sortedBy { it.start }
        return measurer.measure(
            builder.toAnnotatedString(), startStyle,
            softWrap = false, constraints = constraints, placeholders = allPlaceholders,
        )
    }
    val unspaced = measureLines(FloatArray(lines.size))
    if (!unspaced.keepsLineOffsets(plain)) return nativeJustification()
    val target = width - .5f
    val wordSpaces = buildList {
        lines.forEachIndexed { index, line ->
            val room = target - unspaced.getLineRight(index)
            if (room > FIT_TOLERANCE_PX && line.wordGaps.isNotEmpty()) {
                val extra = room / line.wordGaps.size
                var total = 0f
                var assigned = 0
                for (offset in line.wordGaps) {
                    total += unspaced.getBoundingBox(offset).width + extra
                    val next = floor(total).toInt()
                    val pixels = (next - assigned).coerceAtLeast(1)
                    assigned = next
                    val placeholder = Placeholder(
                        width = ((pixels - .01f) / fontSizePx).em,
                        height = 0.sp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.AboveBaseline,
                    )
                    add(AnnotatedString.Range(placeholder, offset, offset + 1))
                }
            }
        }
    }
    val spacing = FloatArray(lines.size) { index ->
        val count = lines[index].characterCount
        val room = target - unspaced.getLineRight(index)
        if (count < 2 || room <= FIT_TOLERANCE_PX) 0f else {
            (room / (fontSizePx * count)).coerceAtMost(MAX_ADDED_SPACING_EM)
        }
    }
    if (spacing.all { it == 0f } && wordSpaces.isEmpty()) return nativeJustification()
    val trial = measureLines(spacing, wordSpaces)
    if (!trial.keepsLineOffsets(plain)) return nativeJustification()
    var needsCorrection = false
    for (index in spacing.indices) {
        if (spacing[index] == 0f) continue
        val right = trial.getLineRight(index)
        val added = right - unspaced.getLineRight(index)
        if (abs(right - target) > FIT_TOLERANCE_PX && added > 0f) {
            val room = target - unspaced.getLineRight(index)
            val corrected = (spacing[index] * room / added).coerceIn(0f, MAX_ADDED_SPACING_EM)
            needsCorrection = needsCorrection || spacing[index] != corrected
            spacing[index] = corrected
        }
    }
    val aligned = if (needsCorrection) measureLines(spacing, wordSpaces) else trial
    return if (aligned.keepsLineOffsets(plain) && (0 until aligned.lineCount).all {
        aligned.getLineRight(it) <= maxOf(width + FIT_TOLERANCE_PX, plain.getLineRight(it))
    }) aligned else nativeJustification()
}
private fun TextLayoutResult.keepsLineOffsets(original: TextLayoutResult): Boolean =
    lineCount == original.lineCount && (0 until lineCount).all {
        getLineStart(it) == original.getLineStart(it) && getLineEnd(it) == original.getLineEnd(it)
    }
private data class HanLine(
    val start: Int,
    val end: Int,
    val ranges: List<Pair<Int, Int>> = emptyList(),
    val characterCount: Int = 0,
    val wordGaps: List<Int> = emptyList(),
)
private fun hanSpacingRanges(text: String, start: Int, end: Int): List<Pair<Int, Int>> = buildList {
    var from = -1
    var index = start
    while (index < end) {
        val code = text.codePointAt(index)
        val type = Character.getType(code)
        val mark = type == Character.NON_SPACING_MARK.toInt() || type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
        val spacing = Character.UnicodeScript.of(code) == Character.UnicodeScript.HAN ||
            code in 0x3001..0x303f || code in 0xff01..0xff0f || code in 0xff1a..0xff20 ||
            code in 0xff3b..0xff40 || code in 0xff5b..0xff60 || (mark && from >= 0)
        if (spacing && from < 0) from = index
        if (!spacing && from >= 0) {
            add(from to index)
            from = -1
        }
        index += Character.charCount(code)
    }
    if (from >= 0) add(from to end)
}
private const val FIT_TOLERANCE_PX = 1f
private const val MAX_ADDED_SPACING_EM = 0.25f
