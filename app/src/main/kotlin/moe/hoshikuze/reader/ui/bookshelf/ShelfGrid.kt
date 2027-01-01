package moe.hoshikuze.reader.ui.bookshelf
import androidx.compose.foundation.lazy.grid.GridCells
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.adaptiveGridCells
internal const val SHELF_COLUMNS = 3
internal fun shelfColumnCount(available: Float, spacing: Float, minCell: Float): Int =
    ((available + spacing) / (minCell + spacing)).toInt().coerceIn(SHELF_COLUMNS, SHELF_MAX_COLUMNS)
private const val SHELF_MAX_COLUMNS = 8
internal val ShelfGridCells: GridCells
    get() = adaptiveGridCells(
        minimumCellWidth = Dimens.bookshelfGridMin,
        maximumColumns = SHELF_MAX_COLUMNS,
        minimumColumns = SHELF_COLUMNS,
    )
