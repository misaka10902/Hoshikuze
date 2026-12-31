package moe.hoshikuze.reader.reader.render
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
fun RenderablePage.imageAt(
    x: Float,
    y: Float,
    layout: LayoutSpec,
    originY: Float = layout.marginTopPx + layout.headerHeightPx + loneImageShift(layout),
): PageItem.ImageBox? {
    val localX = x - layout.marginLeftPx
    val localY = y - originY
    val hit = spec.items.firstOrNull { item ->
        item is PageItem.ImageBox &&
            localX >= item.left && localX <= item.left + item.width &&
            localY >= item.top && localY <= item.top + item.height
    } as PageItem.ImageBox? ?: return null
    return if (hit.bitmapKey in failedImages) hit.copy(failed = true) else hit
}
