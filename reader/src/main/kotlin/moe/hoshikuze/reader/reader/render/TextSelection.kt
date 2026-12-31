package moe.hoshikuze.reader.reader.render
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.ResolvedTextDirection
import moe.hoshikuze.reader.core.model.withInlineImageSpaces
import moe.hoshikuze.reader.reader.measure.MeasuredParagraph
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import java.text.BreakIterator
import java.util.Locale
data class TextSelection(
    val elementIndex: Int,
    val start: Int,
    val end: Int,
    val text: String,
    val endElementIndex: Int = elementIndex,
    val highlightTint: (() -> Color)? = null,
) {
    val isSingleParagraph: Boolean get() = endElementIndex == elementIndex
    val isEmpty: Boolean get() = (isSingleParagraph && end <= start) || text.isBlank()
    fun covers(element: Int): Boolean = element in elementIndex..endElementIndex
}
enum class SelectionEnd { START, END }
data class SelectionHandlePosition(val anchor: Offset, val lineCenterY: Float)
internal inline fun TextLayoutResult.forEachSelectionBox(start: Int, end: Int, action: (Rect) -> Unit) {
    forEachGlyphBox(start, end) { _, box -> action(box) }
}
internal inline fun TextLayoutResult.forEachGlyphBox(start: Int, end: Int, action: (Int, Rect) -> Unit) {
    val bounds = multiParagraph.fillBoundingBoxes(TextRange(start, end), FloatArray((end - start) * 4), 0)
    for (line in getLineForOffset(start)..getLineForOffset(end - 1)) {
        val top = getLineTop(line)
        val bottom = getLineBottom(line)
        val from = maxOf(start, getLineStart(line))
        val to = minOf(end, getLineEnd(line))
        for (offset in from until to) {
            val i = (offset - start) * 4
            val left = bounds[i]
            val right = bounds[i + 2]
            if (left < right) action(offset, Rect(left, top, right, bottom))
        }
    }
}
fun RenderablePage.selectWordAt(x: Float, y: Float, layout: LayoutSpec): TextSelection? {
    val (slice, offset) = hitTest(x, y, layout) ?: return null
    val para = measured[slice.elementIndex] ?: return null
    val visibleStart = para.lineStartOffset(slice.startLine)
    val visibleEnd = para.lineEndOffset(slice.endLine).coerceAtMost(para.text.length)
    if (visibleStart >= visibleEnd) return null
    val local = toParagraphLocal(slice, x, y, layout, para)
    val caretRange = para.caretRange(slice, local.second)
    if (caretRange.first >= caretRange.last) return null
    val breaks = characterBreaks(para.text)
    val caret = offset.coerceIn(caretRange)
    val previous = breaks.preceding(caret)
    val onPreviousGlyph = previous >= caretRange.first && run {
        val result = para.renderHandle as? TextLayoutResult ?: return@run false
        val from = para.layoutOffset(previous, afterImages = true)
        val to = para.layoutOffset(caret, afterImages = false)
        var hit = false
        if (from < to) result.forEachSelectionBox(from, to) { box ->
            hit = hit || box.contains(Offset(local.first, local.second))
        }
        hit
    }
    val word = para.wordBoundary((if (onPreviousGlyph) previous else caret).coerceAtMost(caretRange.last - 1))
    if (word.isEmpty()) return null
    val start = maxOf(word.first, visibleStart)
    val end = minOf(word.last + 1, visibleEnd)
    if (start >= end) return null
    val from = breaks.boundaryAt(start, SelectionEnd.START)
    val to = breaks.boundaryAt(end, SelectionEnd.END)
    return TextSelection(slice.elementIndex, from, to, para.text.substring(from, to))
}
fun RenderablePage.extendSelection(
    anchor: TextSelection,
    x: Float,
    y: Float,
    layout: LayoutSpec,
): TextSelection {
    val point = pointAt(x, y, layout) ?: return anchor
    val from = snap(minOf(anchor.startPoint, point), SelectionEnd.START) ?: return anchor
    val to = snap(maxOf(anchor.endPoint, point), SelectionEnd.END) ?: return anchor
    return selectionBetween(from, to) ?: anchor
}
fun RenderablePage.moveSelectionEnd(
    selection: TextSelection,
    edge: SelectionEnd,
    x: Float,
    y: Float,
    layout: LayoutSpec,
): TextSelection {
    val point = pointAt(x, y, layout) ?: return selection
    val target = snap(point, edge) ?: return selection
    return moveEnd(selection, edge, target)
}
fun RenderablePage.stepSelectionEnd(
    selection: TextSelection,
    edge: SelectionEnd,
    forward: Boolean,
): TextSelection {
    val point = if (edge == SelectionEnd.START) selection.startPoint else selection.endPoint
    val target = step(point, forward) ?: return selection
    return moveEnd(selection, edge, target)
}
private fun RenderablePage.moveEnd(selection: TextSelection, edge: SelectionEnd, target: TextPoint): TextSelection {
    val start = selection.startPoint
    val end = selection.endPoint
    if (start >= end) return selection
    val (from, to) = if (edge == SelectionEnd.START) {
        minOf(target, step(end, forward = false) ?: return selection) to end
    } else {
        start to maxOf(target, step(start, forward = true) ?: return selection)
    }
    val moved = selectionBetween(from, to) ?: return selection
    return if (moved.text.isBlank()) selection else moved
}
fun RenderablePage.selectionHandlePosition(
    selection: TextSelection,
    edge: SelectionEnd,
    layout: LayoutSpec,
): SelectionHandlePosition? {
    val start = edge == SelectionEnd.START
    val element = if (start) selection.elementIndex else selection.endElementIndex
    val slice = textSlice(element) ?: return null
    val para = measured[element] ?: return null
    val result = para.renderHandle as? TextLayoutResult ?: return null
    val adjacent = if (start) selection.start else selection.end - 1
    if (adjacent !in para.text.indices) return null
    val line = result.getLineForOffset(para.layoutOffset(adjacent, afterImages = true))
    if (line !in slice.lineRange) return null
    val boundary = if (start) selection.start else selection.end
    val breaks = characterBreaks(para.text)
    val clusterStart = para.layoutOffset(if (start) boundary else breaks.preceding(boundary), afterImages = true)
    val clusterEnd = para.layoutOffset(if (start) breaks.following(boundary) else boundary, afterImages = false)
    val rtl = result.getBidiRunDirection(clusterStart) == ResolvedTextDirection.Rtl
    val useLeft = start != rtl
    var x = if (useLeft) Float.POSITIVE_INFINITY else Float.NEGATIVE_INFINITY
    result.forEachSelectionBox(clusterStart, clusterEnd) { box ->
        x = if (useLeft) minOf(x, box.left) else maxOf(x, box.right)
    }
    if (!x.isFinite()) {
        val box = result.getBoundingBox(clusterStart)
        x = if (useLeft) box.left else box.right
    }
    val top = layout.marginTopPx + layout.headerHeightPx + slice.yTopInPage - para.lineTop(slice.startLine)
    val bottom = para.lineBottom(line)
    return SelectionHandlePosition(
        anchor = Offset(layout.marginLeftPx + slice.textLeft + x, top + bottom),
        lineCenterY = top + (para.lineTop(line) + bottom) / 2f,
    )
}
private data class TextPoint(val element: Int, val offset: Int) : Comparable<TextPoint> {
    override fun compareTo(other: TextPoint): Int =
        if (element != other.element) element.compareTo(other.element) else offset.compareTo(other.offset)
}
private val TextSelection.startPoint get() = TextPoint(elementIndex, start)
private val TextSelection.endPoint get() = TextPoint(endElementIndex, end)
private fun RenderablePage.textSlices(): List<PageItem.TextSlice> =
    spec.items.filterIsInstance<PageItem.TextSlice>().filter { slice ->
        val para = measured[slice.elementIndex] ?: return@filter false
        para.visibleStart(slice) < para.visibleEnd(slice)
    }
fun RenderablePage.readableSelectionText(selection: TextSelection): String =
    textSlices().filter { selection.covers(it.elementIndex) }.joinToString("\n") { slice ->
        val para = measured.getValue(slice.elementIndex)
        val start = if (slice.elementIndex == selection.elementIndex) selection.start else para.visibleStart(slice)
        val end = if (slice.elementIndex == selection.endElementIndex) selection.end else para.visibleEnd(slice)
        para.text.withInlineImageSpaces(para.inlineImageSpaceOffsets, start, end)
    }.ifEmpty { selection.text }
private fun MeasuredParagraph.visibleStart(slice: PageItem.TextSlice): Int = lineStartOffset(slice.startLine)
private fun MeasuredParagraph.visibleEnd(slice: PageItem.TextSlice): Int =
    lineEndOffset(slice.endLine).coerceAtMost(text.length)
private fun RenderablePage.selectionBetween(from: TextPoint, to: TextPoint): TextSelection? {
    val slices = textSlices()
    var a = from
    var b = to
    while (a.element < b.element) {
        val i = slices.indexOfFirst { it.elementIndex == a.element }
        val slice = slices.getOrNull(i) ?: return null
        if (a.offset < measured.getValue(a.element).visibleEnd(slice)) break
        val next = slices.getOrNull(i + 1) ?: return null
        a = TextPoint(next.elementIndex, measured.getValue(next.elementIndex).visibleStart(next))
    }
    while (a.element < b.element) {
        val i = slices.indexOfFirst { it.elementIndex == b.element }
        val slice = slices.getOrNull(i) ?: return null
        if (b.offset > measured.getValue(b.element).visibleStart(slice)) break
        val prev = slices.getOrNull(i - 1) ?: return null
        b = TextPoint(prev.elementIndex, measured.getValue(prev.elementIndex).visibleEnd(prev))
    }
    if (a >= b) return null
    val text = slices.filter { it.elementIndex in a.element..b.element }.joinToString("\n") { slice ->
        val para = measured.getValue(slice.elementIndex)
        val s = if (slice.elementIndex == a.element) a.offset else para.visibleStart(slice)
        val e = if (slice.elementIndex == b.element) b.offset else para.visibleEnd(slice)
        para.text.substring(s, e)
    }
    return TextSelection(a.element, a.offset, b.offset, text, endElementIndex = b.element)
}
private fun RenderablePage.step(point: TextPoint, forward: Boolean): TextPoint? {
    val slices = textSlices()
    val i = slices.indexOfFirst { it.elementIndex == point.element }
    val slice = slices.getOrNull(i) ?: return null
    val para = measured.getValue(point.element)
    return if (forward) {
        if (point.offset < para.visibleEnd(slice)) {
            TextPoint(point.element, characterBreaks(para.text).following(point.offset))
        } else {
            val next = slices.getOrNull(i + 1) ?: return null
            val nextPara = measured.getValue(next.elementIndex)
            TextPoint(next.elementIndex, characterBreaks(nextPara.text).following(nextPara.visibleStart(next)))
        }
    } else {
        if (point.offset > para.visibleStart(slice)) {
            TextPoint(point.element, characterBreaks(para.text).preceding(point.offset))
        } else {
            val prev = slices.getOrNull(i - 1) ?: return null
            val prevPara = measured.getValue(prev.elementIndex)
            TextPoint(prev.elementIndex, characterBreaks(prevPara.text).preceding(prevPara.visibleEnd(prev)))
        }
    }
}
private fun RenderablePage.snap(point: TextPoint, edge: SelectionEnd): TextPoint? {
    val para = measured[point.element] ?: return null
    return point.copy(offset = characterBreaks(para.text).boundaryAt(point.offset, edge))
}
private fun RenderablePage.pointAt(x: Float, y: Float, layout: LayoutSpec): TextPoint? {
    val contentTop = layout.marginTopPx + layout.headerHeightPx
    val slice = textSlices().minByOrNull { s ->
        val cell = s.tableCell
        val top = contentTop + s.yTopInPage - (cell?.padding ?: 0f)
        val dy = maxOf(top - y, y - top - (cell?.height ?: s.height), 0f)
        val dx = cell?.let {
            val left = layout.marginLeftPx + cell.left
            maxOf(left - x, x - left - cell.width, 0f)
        } ?: 0f
        dx * dx + dy * dy
    } ?: return null
    val para = measured[slice.elementIndex] ?: return null
    return TextPoint(slice.elementIndex, offsetOnSlice(slice, x, y, layout, para))
}
private fun RenderablePage.textSlice(elementIndex: Int): PageItem.TextSlice? =
    spec.items.firstOrNull { it is PageItem.TextSlice && it.elementIndex == elementIndex } as? PageItem.TextSlice
private fun offsetOnSlice(
    slice: PageItem.TextSlice,
    x: Float,
    y: Float,
    layout: LayoutSpec,
    para: MeasuredParagraph,
): Int {
    val (localX, localY) = toParagraphLocal(slice, x, y, layout, para)
    val top = para.lineTop(slice.startLine)
    val bottom = para.lineBottom(slice.endLine)
    if (localY < top) return para.lineStartOffset(slice.startLine)
    if (localY >= bottom) return para.lineEndOffset(slice.endLine)
    return para.offsetForPosition(localX, localY)
        .coerceIn(para.caretRange(slice, localY))
}
private fun MeasuredParagraph.caretRange(slice: PageItem.TextSlice, y: Float): IntRange {
    val layout = renderHandle as? TextLayoutResult
        ?: return visibleStart(slice)..visibleEnd(slice)
    val line = layout.getLineForVerticalPosition(y).coerceIn(slice.startLine, slice.endLine)
    val start = lineStartOffset(line)
    var end = lineEndOffset(line).coerceAtMost(text.length)
    while (end > start && text[end - 1].isWhitespace()) end--
    return start..end
}
private fun characterBreaks(text: String): BreakIterator =
    BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(text) }
private fun BreakIterator.boundaryAt(offset: Int, edge: SelectionEnd): Int = when {
    isBoundary(offset) -> offset
    edge == SelectionEnd.START -> preceding(offset)
    else -> following(offset)
}
fun RenderablePage.offsetAt(x: Float, y: Float, layout: LayoutSpec): Pair<Int, Int>? {
    val (slice, offset) = hitTest(x, y, layout) ?: return null
    return slice.elementIndex to offset
}
private fun RenderablePage.hitTest(
    x: Float,
    y: Float,
    layout: LayoutSpec,
): Pair<PageItem.TextSlice, Int>? {
    val contentTop = layout.marginTopPx + layout.headerHeightPx
    val slice = spec.items.firstOrNull { item ->
        item is PageItem.TextSlice && run {
            val s = item
            val top = contentTop + s.yTopInPage
            val inColumn = s.tableCell?.let { cell ->
                val left = layout.marginLeftPx + cell.left
                x >= left && x < left + cell.width
            } ?: true
            inColumn && y >= top && y <= top + s.height
        }
    } as? PageItem.TextSlice ?: return null
    val para = measured[slice.elementIndex] ?: return null
    val local = toParagraphLocal(slice, x, y, layout, para)
    return slice to para.offsetForPosition(local.first, local.second)
}
private fun toParagraphLocal(
    slice: PageItem.TextSlice,
    x: Float,
    y: Float,
    layout: LayoutSpec,
    para: moe.hoshikuze.reader.reader.measure.MeasuredParagraph,
): Pair<Float, Float> {
    val contentLeft = layout.marginLeftPx + slice.textLeft
    val contentTop = layout.marginTopPx + layout.headerHeightPx
    val sliceTopInParagraph = para.lineTop(slice.startLine)
    return (x - contentLeft) to (y - contentTop - slice.yTopInPage + sliceTopInParagraph)
}
