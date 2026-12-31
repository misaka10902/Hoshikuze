package moe.hoshikuze.reader.ui.components
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.theme.AppTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun FastScroller(
    state: LazyListState,
    itemCount: Int,
    label: (Int) -> String,
    modifier: Modifier = Modifier,
    detail: ((Int) -> String)? = null,
    contentPadding: PaddingValues = PaddingValues(),
    minItems: Int = FAST_SCROLL_MIN_ITEMS,
) {
    if (itemCount < minItems) return
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragTarget by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val count by rememberUpdatedState(itemCount)
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress || dragging }.collectLatest { active ->
            if (active) {
                shown = true
            } else {
                delay(FAST_SCROLL_HIDE_DELAY_MS)
                shown = false
            }
        }
    }
    val motion = AppTheme.motionScheme
    val fade = animateFloatAsState(
        if (shown) 1f else 0f,
        if (shown) motion.defaultEffectsSpec() else motion.fastEffectsSpec(),
        label = "fastScrollAlpha",
    )
    val thumbWidth = animateDpAsState(
        if (dragging) Dimens.gapS else Dimens.gapXS,
        if (dragging) motion.defaultSpatialSpec() else motion.fastSpatialSpec(),
        label = "fastScrollThumb",
    )
    val thumbVisible by remember(fade) { derivedStateOf(structuralEqualityPolicy()) { fade.value > 0f } }
    if (!thumbVisible) return
    val listFraction by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                0f
            } else {
                val first = state.firstVisibleItemIndex +
                    state.firstVisibleItemScrollOffset / visible.first().size.coerceAtLeast(1).toFloat()
                (first / scrollableRows(info.totalItemsCount, visible.size)).coerceIn(0f, 1f)
            }
        }
    }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .padding(contentPadding)
            .clearAndSetSemantics { },
    ) {
        val density = LocalDensity.current
        val hit = Dimens.touchTarget
        val travel = with(density) { (maxHeight - hit).toPx() }.coerceAtLeast(1f)
        fun thumbY(): Int = ((if (dragging) dragFraction else listFraction) * travel).roundToInt()
        val scheme = MiuixTheme.colorScheme
        val thumbColor = if (dragging) scheme.primary else scheme.onSurfaceVariantSummary
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, thumbY()) }
                .size(hit)
                .drawBehind {
                    val width = thumbWidth.value.toPx()
                    val inset = Dimens.gapS.toPx()
                    val left = if (layoutDirection == LayoutDirection.Ltr) size.width - inset - width else inset
                    drawRoundRect(
                        color = thumbColor.copy(alpha = thumbColor.alpha * fade.value),
                        topLeft = Offset(left, inset / 2),
                        size = Size(width, size.height - inset),
                        cornerRadius = CornerRadius(width / 2),
                    )
                }
                .pointerInput(state, travel) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragFraction = listFraction
                            dragTarget = state.firstVisibleItemIndex
                            dragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, dy ->
                        change.consume()
                        val before = (dragFraction * 100).toInt()
                        dragFraction = (dragFraction + dy / travel).coerceIn(0f, 1f)
                        if ((dragFraction * 100).toInt() != before) {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }
                        val visible = state.layoutInfo.visibleItemsInfo.size
                        val target = (dragFraction * scrollableRows(count, visible)).roundToInt()
                            .coerceIn(0, (count - 1).coerceAtLeast(0))
                        if (target != dragTarget) {
                            dragTarget = target
                            state.requestScrollToItem(target)
                        }
                    }
                },
        )
        if (dragging) {
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-hit.roundToPx(), thumbY()) }
                    .widthIn(max = maxWidth * FAST_SCROLL_BUBBLE_MAX_WIDTH)
                    .squircleSurface(scheme.onSurface, AppShapes.radiusMedium)
                    .padding(horizontal = Dimens.gapM, vertical = Dimens.gapS),
            ) {
                Text(
                    label(dragTarget),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = scheme.surface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail != null) {
                    Text(
                        detail(dragTarget),
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.surface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
private fun scrollableRows(total: Int, visible: Int): Float = (total - visible).coerceAtLeast(1).toFloat()
const val FAST_SCROLL_MIN_ITEMS = 100
private const val FAST_SCROLL_HIDE_DELAY_MS = 1500L
private const val FAST_SCROLL_BUBBLE_MAX_WIDTH = 0.7f
