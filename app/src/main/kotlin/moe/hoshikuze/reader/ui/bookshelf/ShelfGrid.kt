package moe.hoshikuze.reader.ui.bookshelf
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.unit.Density
import moe.hoshikuze.reader.ui.components.Dimens
internal const val SHELF_COLUMNS = 3
internal fun shelfColumnCount(available: Float, spacing: Float, minCell: Float): Int =
    maxOf(SHELF_COLUMNS, ((available + spacing) / (minCell + spacing)).toInt())
internal object ShelfGridCells : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = shelfColumnCount(availableSize.toFloat(), spacing.toFloat(), Dimens.bookshelfGridMin.toPx())
        val withoutSpacing = availableSize - spacing * (count - 1)
        val slot = withoutSpacing / count
        val remaining = withoutSpacing % count
        return List(count) { slot + if (it < remaining) 1 else 0 }
    }
}
