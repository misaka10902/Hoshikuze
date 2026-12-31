package moe.hoshikuze.reader.reader.render
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.reader.measure.MeasuredParagraph
import moe.hoshikuze.reader.reader.measure.RubyLayout
import moe.hoshikuze.reader.reader.measure.RubyParagraph
import moe.hoshikuze.reader.reader.paginate.IMAGE_FAILED_LABEL
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.PageSpec
class RenderablePage(
    val spec: PageSpec,
    val measured: Map<Int, MeasuredParagraph>,
    val images: Map<Int, ImageBitmap> = emptyMap(),
    val header: String = "",
    val footer: String = "",
    val failedImages: Set<Int> = emptySet(),
) {
    private var annotationCache: MutableMap<Int, SliceAnnotationPaths?>? = null
    internal fun annotationPaths(
        slice: PageItem.TextSlice,
        paragraph: MeasuredParagraph,
        result: TextLayoutResult,
        fontSizePx: Float,
    ): SliceAnnotationPaths? {
        if (paragraph.colorSpans.isEmpty() && paragraph.links.isEmpty() && paragraph.footnotes.isEmpty()) return null
        val cache = annotationCache ?: mutableMapOf<Int, SliceAnnotationPaths?>().also { annotationCache = it }
        val index = slice.elementIndex
        if (index !in cache) cache[index] = result.annotationPaths(paragraph, slice, fontSizePx)
        return cache[index]
    }
}
fun DrawScope.drawPage(
    page: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    val bg = Color(theme.background)
    drawRect(bg)
    if (page == null) return
    drawPageContent(page, layout, theme, selection, showBookTextColor)
}
internal fun DrawScope.drawPageContent(
    page: RenderablePage,
    layout: LayoutSpec,
    theme: ReaderTheme,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    val contentTop = layout.marginTopPx + layout.headerHeightPx
    drawPageItems(
        page, layout, theme,
        originY = contentTop + page.loneImageShift(layout),
        selection = selection,
        showBookTextColor = showBookTextColor,
    )
}
fun DrawScope.drawPageItems(
    page: RenderablePage,
    layout: LayoutSpec,
    theme: ReaderTheme,
    originY: Float,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    val text = Color(theme.textColor)
    val title = Color(theme.titleColor)
    val linkAccent = Color(BookColorAdapter.linkAccentColor(theme))
    val contentLeft = layout.marginLeftPx
    page.spec.items.forEach { item ->
        when (item) {
            is PageItem.TextSlice -> {
                val cell = item.tableCell
                if (cell != null) {
                    val topLeft = Offset(contentLeft + cell.left, originY + item.yTopInPage - cell.padding)
                    val size = Size(cell.width, cell.height)
                    if (cell.isHeader) drawRect(text.copy(alpha = 0.08f), topLeft, size)
                    drawRect(text.copy(alpha = 0.24f), topLeft, size, style = Stroke())
                }
                val measured = page.measured[item.elementIndex] ?: return@forEach
                val handle = measured.renderHandle as? TextLayoutResult
                    ?: return@forEach
                val selected = if (selection != null && selection.covers(item.elementIndex)) {
                    selectionPath(handle, measured, item, selection)
                } else null
                val annotations = page.annotationPaths(item, measured, handle, layout.fontSizePx)
                drawTextSlice(
                    handle, item,
                    left = contentLeft + item.textLeft, top = originY,
                    color = if (item.isTitle) title else text,
                    theme = theme,
                    linkAccent = linkAccent,
                    showBookTextColor = showBookTextColor,
                    annotations = annotations,
                    selection = selected,
                    selectionColor = selection?.highlightTint?.invoke() ?: text.copy(alpha = .25f),
                    ruby = (measured as? RubyParagraph)?.rubyLayout,
                )
            }
            is PageItem.ImageBox -> {
                val dst = Rect(Offset(contentLeft + item.left, originY + item.top), Size(item.width, item.height))
                val radius = if (item.bitmapKey == item.elementIndex) IMAGE_CORNER_DP.dp.toPx() else 0f
                when {
                    item.failed || item.bitmapKey in page.failedImages -> drawFailedImageRow(
                        dst, radius, theme,
                        if (item.bitmapKey >= 0) page.measured[item.elementIndex]?.renderHandle as? TextLayoutResult else null,
                    )
                    else -> {
                        val bmp = page.images[item.bitmapKey]
                        val clip = Path().apply { addRoundRect(RoundRect(dst, CornerRadius(radius))) }
                        clipPath(clip) {
                            if (bmp != null) {
                                drawFittedImage(bmp, dst)
                                if (theme.isDark) drawRect(Color.Black.copy(alpha = DARK_PAPER_IMAGE_DIM), dst.topLeft, dst.size)
                            } else {
                                drawRect(text.copy(alpha = PLACEHOLDER_ALPHA), dst.topLeft, dst.size)
                            }
                        }
                    }
                }
            }
        }
    }
}
private fun DrawScope.drawFailedImageRow(dst: Rect, radius: Float, theme: ReaderTheme, label: TextLayoutResult?) {
    val ink = Color(theme.footerColor)
    drawRoundRect(
        Color(theme.textColor).copy(alpha = PLACEHOLDER_ALPHA),
        topLeft = dst.topLeft, size = dst.size, cornerRadius = CornerRadius(radius),
    )
    val icon = minOf(FAILED_ICON_DP.dp.toPx(), dst.width, dst.height)
    val gap = FAILED_ICON_GAP_DP.dp.toPx()
    val textW = label?.let { l -> (0 until l.lineCount).maxOf { l.getLineRight(it) - l.getLineLeft(it) } } ?: 0f
    val textH = label?.size?.height?.toFloat() ?: 0f
    val total = icon + (if (label != null) gap + textW else 0f)
    val startX = dst.left + (dst.width - total).coerceAtLeast(0f) / 2f
    val centerY = dst.top + dst.height / 2f
    drawPictureIcon(Rect(Offset(startX, centerY - icon / 2f), Size(icon, icon)), ink)
    if (label != null) {
        val left = startX + icon + gap - label.getLineLeft(0)
        translate(left = left, top = centerY - textH / 2f) {
            drawIntoCanvas { canvas -> label.multiParagraph.paint(canvas, color = ink) }
        }
    }
}
private fun DrawScope.drawPictureIcon(box: Rect, color: Color) {
    val stroke = Stroke(width = box.width / 13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val inset = box.width * 0.12f
    val frame = Rect(box.left + inset, box.top + inset * 1.4f, box.right - inset, box.bottom - inset * 1.4f)
    drawRoundRect(color, frame.topLeft, frame.size, CornerRadius(box.width * 0.1f), style = stroke)
    val hills = Path().apply {
        moveTo(frame.left, frame.bottom - frame.height * 0.22f)
        lineTo(frame.left + frame.width * 0.3f, frame.top + frame.height * 0.5f)
        lineTo(frame.left + frame.width * 0.55f, frame.bottom - frame.height * 0.3f)
        lineTo(frame.left + frame.width * 0.72f, frame.top + frame.height * 0.62f)
        lineTo(frame.right, frame.bottom - frame.height * 0.18f)
    }
    drawPath(hills, color, style = stroke)
    drawCircle(
        color,
        radius = frame.width * 0.09f,
        center = Offset(frame.left + frame.width * 0.7f, frame.top + frame.height * 0.3f),
        style = stroke,
    )
}
fun RenderablePage.loneImageShift(layout: LayoutSpec): Float {
    val only = spec.items.singleOrNull() as? PageItem.ImageBox ?: return 0f
    if (only.failed) return 0f
    return ((layout.contentHeightPx - only.height) / 2f - only.top).coerceAtLeast(0f)
}
@Composable
fun PageCanvas(
    page: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    modifier: Modifier = Modifier,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    Spacer(modifier.fillMaxSize().drawBehind { drawPage(page, layout, theme, selection, showBookTextColor) })
}
private fun selectionPath(
    layoutResult: TextLayoutResult,
    measured: MeasuredParagraph,
    slice: PageItem.TextSlice,
    selection: TextSelection,
): Path? {
    val visibleStart = layoutResult.getLineStart(slice.startLine)
    val visibleEnd = layoutResult.getLineEnd(slice.endLine)
    val start = if (slice.elementIndex == selection.elementIndex) {
        maxOf(measured.layoutOffset(selection.start, afterImages = true), visibleStart)
    } else visibleStart
    val end = if (slice.elementIndex == selection.endElementIndex) {
        minOf(measured.layoutOffset(selection.end, afterImages = false), visibleEnd)
    } else visibleEnd
    if (end <= start) return null
    val highlight = Path()
    layoutResult.forEachSelectionBox(start, end) { highlight.addRect(it) }
    return highlight
}
private fun DrawScope.drawTextSlice(
    layoutResult: TextLayoutResult,
    slice: PageItem.TextSlice,
    left: Float,
    top: Float,
    color: Color,
    theme: ReaderTheme,
    linkAccent: Color,
    showBookTextColor: Boolean,
    annotations: SliceAnnotationPaths?,
    selection: Path?,
    selectionColor: Color,
    ruby: RubyLayout?,
) {
    val sliceTopInParagraph = layoutResult.getLineTop(slice.startLine)
    val lastLine = layoutResult.lineCount - 1
    val fullParagraph = slice.startLine == 0 && slice.endLine >= lastLine
    translate(left = left, top = top + slice.yTopInPage - sliceTopInParagraph) {
        if (fullParagraph && slice.tableCell == null) {
            paintParagraph(
                layoutResult, color, theme, linkAccent, showBookTextColor, annotations,
                selection, selectionColor,
            )
        } else {
            clipRect(
                top = sliceTopInParagraph,
                right = if (slice.tableCell != null) layoutResult.size.width.toFloat() else size.width,
                bottom = layoutResult.getLineBottom(slice.endLine),
            ) {
                paintParagraph(
                    layoutResult, color, theme, linkAccent, showBookTextColor, annotations,
                    selection, selectionColor,
                )
            }
        }
        if (ruby != null) drawIntoCanvas {
            ruby.draw(it.nativeCanvas, slice.startLine, slice.endLine, color.toArgb())
        }
    }
}
private fun DrawScope.paintParagraph(
    layout: TextLayoutResult,
    color: Color,
    theme: ReaderTheme,
    linkAccent: Color,
    showBookTextColor: Boolean,
    annotations: SliceAnnotationPaths?,
    selection: Path?,
    selectionColor: Color,
) {
    if (selection != null) drawPath(selection, selectionColor)
    val noteInk = if (annotations != null && annotations.footnotes.isNotEmpty()) {
        val noteColors = annotations.footnoteColors(Color(theme.background), linkAccent)
        for (marker in annotations.footnotes) {
            val pill = marker.pill
            val icon = marker.ref.inlineImageIndex != null && marker.ref.start == marker.ref.endExclusive
            drawRoundRect(
                color = noteColors.veil,
                topLeft = pill.topLeft,
                size = pill.size,
                cornerRadius = CornerRadius(if (icon) pill.height * 0.35f else pill.height / 2f),
            )
            if (icon) drawCircle(
                color = noteColors.ink,
                radius = (pill.minDimension * 0.22f).coerceAtLeast(2f),
                center = pill.center,
            )
        }
        noteColors.ink
    } else linkAccent
    val colorGroups = if (showBookTextColor) annotations?.colorGroups.orEmpty() else emptyList()
    val linkInk = annotations?.linkInk
    val footnoteInk = annotations?.footnoteInk
    val hasAnyOverride = colorGroups.isNotEmpty() || linkInk != null || footnoteInk != null
    if (!hasAnyOverride) {
        drawIntoCanvas { layout.multiParagraph.paint(it, color = color) }
    } else {
        var exclude = Path()
        for ((_, p) in colorGroups) exclude = Path.combine(PathOperation.Union, exclude, p)
        if (linkInk != null) exclude = Path.combine(PathOperation.Union, exclude, linkInk)
        if (footnoteInk != null) exclude = Path.combine(PathOperation.Union, exclude, footnoteInk)
        clipPath(exclude, ClipOp.Difference) { drawIntoCanvas { layout.multiParagraph.paint(it, color = color) } }
        var higher = Path()
        if (footnoteInk != null) {
            val clipped = if (higher.isEmpty) footnoteInk else Path.combine(PathOperation.Difference, footnoteInk, higher)
            if (!clipped.isEmpty) {
                clipPath(clipped) { drawIntoCanvas { layout.multiParagraph.paint(it, color = noteInk) } }
            }
            higher = Path.combine(PathOperation.Union, higher, footnoteInk)
        }
        if (linkInk != null) {
            val clipped = if (higher.isEmpty) linkInk else Path.combine(PathOperation.Difference, linkInk, higher)
            if (!clipped.isEmpty) {
                clipPath(clipped) { drawIntoCanvas { layout.multiParagraph.paint(it, color = linkAccent) } }
            }
            higher = Path.combine(PathOperation.Union, higher, linkInk)
        }
        for ((argb, p) in colorGroups) {
            val clipped = if (higher.isEmpty) p else Path.combine(PathOperation.Difference, p, higher)
            if (!clipped.isEmpty) {
                val adapted = Color(BookColorAdapter.adaptTextColor(argb, theme))
                clipPath(clipped) { drawIntoCanvas { layout.multiParagraph.paint(it, color = adapted) } }
            }
        }
    }
    annotations?.linkUnderline?.let { underline ->
        drawPath(
            path = underline,
            color = linkAccent.copy(alpha = 0.55f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}
internal fun DrawScope.drawFittedImage(bitmap: ImageBitmap, dst: Rect) {
    val scale = minOf(dst.width / bitmap.width, dst.height / bitmap.height)
    val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
    val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
    val left = (dst.left + (dst.width - w) / 2f).toInt()
    val top = (dst.top + (dst.height - h) / 2f).toInt()
    drawImage(
        image = bitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(left, top),
        dstSize = IntSize(w, h),
    )
}
fun RenderablePage.accessibleText(): String = buildString {
    for (item in spec.items) {
        val piece = when (item) {
            is PageItem.ImageBox -> if (item.failed || item.bitmapKey in failedImages) IMAGE_FAILED_LABEL else "插图"
            is PageItem.TextSlice -> {
                val layout = measured[item.elementIndex]?.renderHandle as? TextLayoutResult ?: continue
                val text = layout.layoutInput.text.text
                val start = layout.getLineStart(item.startLine).coerceIn(0, text.length)
                val end = layout.getLineEnd(item.endLine).coerceIn(start, text.length)
                if (start == end) continue
                text.substring(start, end)
            }
        }
        if (isNotEmpty()) append('\n')
        append(piece)
    }
}
private const val IMAGE_CORNER_DP = 8
private const val DARK_PAPER_IMAGE_DIM = 0.2f
private const val PLACEHOLDER_ALPHA = 0.07f
private const val FAILED_ICON_DP = 18
private const val FAILED_ICON_GAP_DP = 8
