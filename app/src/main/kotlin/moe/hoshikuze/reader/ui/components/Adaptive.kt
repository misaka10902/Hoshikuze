package moe.hoshikuze.reader.ui.components

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

data class WindowSizeDp(val width: Dp, val height: Dp)

@Composable
@ReadOnlyComposable
fun rememberWindowSizeDp(): WindowSizeDp {
    val info = LocalWindowInfo.current
    val density = LocalDensity.current
    return with(density) {
        WindowSizeDp(info.containerSize.width.toDp(), info.containerSize.height.toDp())
    }
}

fun isWideWindow(size: WindowSizeDp): Boolean {
    if (size.width <= 0.dp) return false
    return size.width >= 840.dp || (size.width >= 600.dp && size.height / size.width < 1.2f)
}

fun isLandscapeWindow(size: WindowSizeDp): Boolean =
    size.width > 0.dp && size.width > size.height

fun isPhoneLandscape(size: WindowSizeDp): Boolean =
    isWideWindow(size) && size.height < 480.dp

fun isTabletPortrait(size: WindowSizeDp): Boolean =
    size.width >= 600.dp && size.height > size.width

/** Tablets in either orientation, plus phones in landscape. */
fun usesReducedRowWidth(size: WindowSizeDp): Boolean =
    isLandscapeWindow(size) || isTabletPortrait(size)

private const val ReducedRowWidthFraction = 2f / 3f

/**
 * Measures the content at [fraction] of the available width and centers it inside the full
 * width, leaving the outer layout footprint unchanged so siblings and insets are not affected.
 */
fun Modifier.centeredFractionWidth(fraction: Float): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val fullWidth = constraints.maxWidth
    val targetWidth = (fullWidth * fraction).roundToInt().coerceIn(0, fullWidth)
    val placeable = measurable.measure(
        constraints.copy(minWidth = targetWidth, maxWidth = targetWidth),
    )
    layout(fullWidth, placeable.height) {
        placeable.place((fullWidth - targetWidth) / 2, 0)
    }
}

/** App-wide tab rows take 2/3 of the available width on tablets and phone landscape. */
@Composable
fun Modifier.appTabRowWidth(): Modifier =
    if (usesReducedRowWidth(rememberWindowSizeDp())) {
        centeredFractionWidth(ReducedRowWidthFraction)
    } else {
        this
    }

/** Reader top/bottom floating bars take 2/3 of the available width in landscape only. */
@Composable
fun Modifier.readerBarWidth(): Modifier =
    if (isLandscapeWindow(rememberWindowSizeDp())) {
        centeredFractionWidth(ReducedRowWidthFraction)
    } else {
        this
    }

fun responsiveColumnCount(
    availableWidth: Dp,
    horizontalPadding: Dp = 0.dp,
    minimumCellWidth: Dp = 280.dp,
    spacing: Dp = 12.dp,
    minimumColumns: Int = 1,
    maximumColumns: Int = 4,
): Int {
    if (availableWidth <= 0.dp) return minimumColumns
    val contentWidth = (availableWidth - horizontalPadding).coerceAtLeast(0.dp)
    val measured = ((contentWidth + spacing) / (minimumCellWidth + spacing)).toInt()
    return measured.coerceIn(minimumColumns, maximumColumns)
}

@Composable
fun rememberResponsiveColumns(
    minimumCellWidth: Dp,
    horizontalPadding: Dp = 0.dp,
    spacing: Dp = 12.dp,
    minimumColumns: Int = 1,
    maximumColumns: Int = 8,
): Int {
    val size = rememberWindowSizeDp()
    return responsiveColumnCount(
        availableWidth = size.width,
        horizontalPadding = horizontalPadding,
        minimumCellWidth = minimumCellWidth,
        spacing = spacing,
        minimumColumns = minimumColumns,
        maximumColumns = maximumColumns,
    )
}

@Composable
fun rememberListColumns(): Int =
    if (isWideWindow(rememberWindowSizeDp())) 2 else 1

private class BoundedAdaptiveCells(
    private val minCell: Dp,
    private val minColumns: Int,
    private val maxColumns: Int,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val cell = minCell.toPx()
        val fit = if (cell <= 0f) minColumns else ((availableSize + spacing) / (cell + spacing)).toInt()
        val count = fit.coerceIn(minColumns, maxColumns).coerceAtLeast(1)
        val withoutSpacing = (availableSize - spacing * (count - 1)).coerceAtLeast(1)
        val slot = withoutSpacing / count
        val remaining = withoutSpacing % count
        return List(count) { slot + if (it < remaining) 1 else 0 }
    }
}

internal fun adaptiveGridCells(
    minimumCellWidth: Dp,
    maximumColumns: Int = 6,
    minimumColumns: Int = 2,
): GridCells = BoundedAdaptiveCells(minimumCellWidth, minimumColumns, maximumColumns)
