package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.reader.api.ReaderSettings
data class LayoutSpec(
    val viewportWidthPx: Int,
    val viewportHeightPx: Int,
    val marginLeftPx: Float,
    val marginTopPx: Float,
    val marginRightPx: Float,
    val marginBottomPx: Float,
    val headerHeightPx: Float,
    val footerHeightPx: Float,
    val fontSizePx: Float,
    val lineHeightPx: Float,
    val paragraphSpacingPx: Float,
    val titleFontScale: Float = 1.4f,
    val titleTopSpacingPx: Float = 0f,
    val firstLineIndentEm: Float = ReaderSettings.DEFAULT_FIRST_LINE_INDENT_EM,
    val fontId: String = "system",
    val justify: Boolean = true,
    val letterSpacingEm: Float = 0f,
    val showImages: Boolean = false,
    val density: Float = 1f,
    val bodyFontWeight: Int = ReaderSettings.FONT_WEIGHT_NORMAL,
    val raisedHeader: RaisedReaderHeader? = null,
) {
    val contentWidthPx: Int get() = (viewportWidthPx - marginLeftPx - marginRightPx).toInt()
    val contentHeightPx: Float get() =
        viewportHeightPx - marginTopPx - marginBottomPx - headerHeightPx - footerHeightPx
}
data class RaisedReaderHeader(
    val topPx: Float,
    val leftInsetPx: Float,
    val rightInsetPx: Float,
)
data class PageSpec(
    val chapterIndex: Int,
    val pageIndexInChapter: Int,
    val items: List<PageItem>,
    val startCharOffset: Int,
    val endCharOffset: Int,
    val trailingGapPx: Float = 0f,
) {
    @Volatile private var cachedScrollHeight = Float.NaN
    internal val scrollHeightPx: Float
        get() {
            val cached = cachedScrollHeight
            if (!cached.isNaN()) return cached
            if (items.isEmpty()) return 0f
            var bottom = 0f
            for (item in items) {
                val edge = when (item) {
                    is PageItem.TextSlice -> {
                        val height = item.tableCell?.let { it.height - it.padding } ?: item.height
                        item.yTopInPage + height
                    }
                    is PageItem.ImageBox -> item.top + item.height
                }
                bottom = maxOf(bottom, edge)
            }
            return (bottom + trailingGapPx).also { cachedScrollHeight = it }
        }
}
sealed interface PageItem {
    data class TextSlice(
        val elementIndex: Int,
        val startLine: Int,
        val endLine: Int,
        val yTopInPage: Float,
        val height: Float,
        val isTitle: Boolean,
        val tableCell: TableCellBox? = null,
    ) : PageItem {
        val lineRange: IntRange get() = startLine..endLine
        val textLeft: Float get() = tableCell?.let { it.left + it.padding } ?: 0f
    }
    data class ImageBox(
        val elementIndex: Int,
        val resourceId: String,
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val failed: Boolean = false,
        val bitmapKey: Int = elementIndex,
    ) : PageItem
}
data class TableCellBox(
    val left: Float,
    val width: Float,
    val height: Float,
    val padding: Float,
    val isHeader: Boolean,
)
data class PaginatedChapter(
    val chapterIndex: Int,
    val title: String,
    val pages: List<PageSpec>,
    val totalChars: Int,
    val anchorOffsets: Map<String, Int> = emptyMap(),
    val anchorElements: Map<String, Int> = emptyMap(),
) {
    fun pageIndexForAnchor(anchor: String): Int? {
        val elementIndex = anchorElements[anchor]?.plus(1) ?: return null
        val offset = anchorOffsets[anchor] ?: return null
        val start = pageIndexFor(offset)
        if (pages.getOrNull(start)?.items?.any {
                it is PageItem.TextSlice && it.elementIndex == elementIndex
            } == true
        ) return start
        val matching = pages.indexOfFirst { page ->
            page.items.any { item ->
                when (item) {
                    is PageItem.TextSlice -> item.elementIndex == elementIndex
                    is PageItem.ImageBox -> item.elementIndex == elementIndex
                }
            }
        }
        return matching.takeIf { it >= 0 } ?: start
    }
    fun pageIndexFor(charOffset: Int): Int {
        if (pages.isEmpty()) return 0
        val clamped = charOffset.coerceIn(0, (totalChars - 1).coerceAtLeast(0))
        var lo = 0
        var hi = pages.lastIndex
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (pages[mid].startCharOffset <= clamped) lo = mid else hi = mid - 1
        }
        return lo
    }
}
