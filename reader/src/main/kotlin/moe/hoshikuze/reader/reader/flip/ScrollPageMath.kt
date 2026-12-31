package moe.hoshikuze.reader.reader.flip
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.render.RenderablePage
data class ScrollConsume(
    val drawOffset: Float,
    val flip: FlipDirection?,
    val leftover: Float,
)
fun consumeScroll(
    pageOffset: Float,
    dragDelta: Float,
    currentHeight: Float,
    prevHeight: Float,
    nextHeight: Float,
    hasPrev: Boolean,
    hasNext: Boolean,
    viewportHeight: Float,
): ScrollConsume {
    val curH = currentHeight.coerceAtLeast(1f)
    val offset = pageOffset + dragDelta
    if (offset > 0f) {
        if (!hasPrev) {
            return ScrollConsume(0f, null, 0f)
        }
        if (prevHeight <= 0f) {
            return ScrollConsume(0f, FlipDirection.BACKWARD, offset)
        }
        val prevH = prevHeight.coerceAtLeast(1f)
        if (offset > prevH) {
            return ScrollConsume(prevH, FlipDirection.BACKWARD, offset - prevH)
        }
        return ScrollConsume(offset, null, 0f)
    }
    if (nextHeight <= 0f) {
        val fillClamp = minOf(0f, viewportHeight - curH)
        if (offset < fillClamp) {
            return ScrollConsume(
                drawOffset = fillClamp,
                flip = if (hasNext) FlipDirection.FORWARD else null,
                leftover = if (hasNext) offset - fillClamp else 0f,
            )
        }
        return ScrollConsume(offset, null, 0f)
    }
    if (offset < -curH) {
        return ScrollConsume(-curH, FlipDirection.FORWARD, offset + curH)
    }
    return ScrollConsume(offset, null, 0f)
}
fun scrollContentTop(layout: LayoutSpec): Float =
    layout.marginTopPx + layout.headerHeightPx
fun scrollContentBottom(layout: LayoutSpec): Float =
    layout.viewportHeightPx - layout.marginBottomPx - layout.footerHeightPx
internal data class ScrollPagePlacement(
    val page: RenderablePage,
    val offsetY: Float,
    val height: Float,
)
internal fun scrollPagePlacements(
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    afterNext: RenderablePage? = null,
): List<ScrollPagePlacement> {
    if (current == null) return emptyList()
    val currentHeight = scrollPageHeight(current).coerceAtLeast(1f)
    val prevHeight = scrollPageHeight(prev)
    return buildList {
        add(ScrollPagePlacement(current, 0f, currentHeight))
        if (next != null) {
            val nextHeight = scrollPageHeight(next)
            add(ScrollPagePlacement(next, currentHeight, nextHeight))
            if (afterNext != null) add(ScrollPagePlacement(afterNext, currentHeight + nextHeight, scrollPageHeight(afterNext)))
        }
        if (prev != null) add(ScrollPagePlacement(prev, -prevHeight, prevHeight))
    }
}
internal fun List<ScrollPagePlacement>.pageAt(
    y: Float,
    layout: LayoutSpec,
    scrollOffset: Float,
): ScrollPagePlacement? {
    val contentTop = scrollContentTop(layout)
    if (y < contentTop || y >= scrollContentBottom(layout)) return null
    val relativeY = y - contentTop - scrollOffset
    return firstOrNull { relativeY >= it.offsetY && relativeY < it.offsetY + it.height }
}
fun scrollPageHeight(page: RenderablePage?): Float = page?.spec?.scrollHeightPx ?: 0f
