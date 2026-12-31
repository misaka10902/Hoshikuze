package moe.hoshikuze.reader.reader.flip
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.reader.api.TapZones
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.render.PageAnnotationHit
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.reader.render.annotationAt
import moe.hoshikuze.reader.reader.render.drawPageItems
import moe.hoshikuze.reader.reader.render.extendSelection
import moe.hoshikuze.reader.reader.render.imageAt
import moe.hoshikuze.reader.reader.render.selectWordAt
class ScrollPageState {
    internal val offset = mutableFloatStateOf(0f)
    val hiddenTopPx: Float get() = (-offset.floatValue).coerceAtLeast(0f)
    fun resetOffset() {
        offset.floatValue = 0f
    }
}
@Composable
fun ScrollPageReader(
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    hasPrev: Boolean,
    hasNext: Boolean,
    gesturesEnabled: Boolean,
    tapZones: TapZones = TapZones.DEFAULT,
    onFlip: (FlipDirection) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier,
    onImageTap: ((PageItem.ImageBox) -> Boolean)? = null,
    onAnnotationTap: ((PageAnnotationHit) -> Boolean)? = null,
    onImageLongPress: ((PageItem.ImageBox) -> Unit)? = null,
    onTrace: (ReaderTrace) -> Unit = {},
    highlight: TextSelection? = null,
    selectedPage: PageSpec? = null,
    textSelection: TextSelection? = null,
    onTextSelection: ((PageSpec, Float, TextSelection) -> Unit)? = null,
    onClearSelection: () -> Unit = {},
    waitingForPage: Boolean = false,
    onScroll: () -> Unit = {},
    afterNext: RenderablePage? = null,
    showBookTextColor: Boolean = true,
    scrollState: ScrollPageState = remember { ScrollPageState() },
) {
    val traceLatest = rememberUpdatedState(onTrace)
    fun trace(action: ReaderTrace.Action, dir: FlipDirection? = null) {
        traceLatest.value(ReaderTrace(action, dir))
    }
    val offset = scrollState.offset
    var size by remember { mutableStateOf(IntSize.Zero) }
    var pendingFlip by remember { mutableStateOf<FlipDirection?>(null) }
    var pendingDispatched by remember { mutableStateOf(false) }
    var pendingWithoutNeighbor by remember { mutableStateOf(false) }
    var handoffStart by remember { mutableStateOf<Float?>(null) }
    val currentLatest = rememberUpdatedState(current)
    val prevLatest = rememberUpdatedState(prev)
    val nextLatest = rememberUpdatedState(next)
    val layoutLatest = rememberUpdatedState(layout)
    val hasPrevLatest = rememberUpdatedState(hasPrev)
    val hasNextLatest = rememberUpdatedState(hasNext)
    val onFlipLatest = rememberUpdatedState(onFlip)
    val tapZonesLatest = rememberUpdatedState(tapZones)
    val onCenterTapLatest = rememberUpdatedState(onCenterTap)
    val waitingForPageLatest = rememberUpdatedState(waitingForPage)
    val onScrollLatest = rememberUpdatedState(onScroll)
    val onImageTapLatest = rememberUpdatedState(onImageTap)
    val onAnnotationTapLatest = rememberUpdatedState(onAnnotationTap)
    val onImageLongPressLatest = rememberUpdatedState(onImageLongPress)
    val onTextSelectionLatest = rememberUpdatedState(onTextSelection)
    val onClearSelectionLatest = rememberUpdatedState(onClearSelection)
    val selectionActive = textSelection != null
    val selectionActiveLatest = rememberUpdatedState(selectionActive)
    val placements = remember(current, prev, next, afterNext) { scrollPagePlacements(current, prev, next, afterNext) }
    val placementsLatest = rememberUpdatedState(placements)
    val leftover = remember { mutableFloatStateOf(0f) }
    var leftoverChain by remember { mutableIntStateOf(0) }
    val heldDeltas = remember { intArrayOf(0) }
    val pageKey = current?.spec?.chapterIndex to current?.spec?.pageIndexInChapter
    var seenPageKey by remember { mutableStateOf(pageKey) }
    if (pageKey != seenPageKey) {
        val outgoingKey = seenPageKey
        seenPageKey = pageKey
        val extra = leftover.floatValue
        val incoming = pendingFlip
        fun RenderablePage?.isOutgoingPage() =
            this != null && spec.chapterIndex == outgoingKey.first && spec.pageIndexInChapter == outgoingKey.second
        handoffStart = if (pendingWithoutNeighbor) when {
            incoming == FlipDirection.FORWARD && prev.isOutgoingPage() -> offset.floatValue + scrollPageHeight(prev)
            incoming == FlipDirection.BACKWARD && next.isOutgoingPage() -> offset.floatValue - scrollPageHeight(current)
            else -> null
        } else null
        leftover.floatValue = 0f
        pendingFlip = null
        pendingWithoutNeighbor = false
        heldDeltas[0] = 0
        val handoff = handoffStart
        if (handoff != null || incoming == null || extra == 0f) {
            offset.floatValue = handoff ?: 0f
        } else if (leftoverChain >= 8) {
            offset.floatValue = 0f
        } else {
            leftoverChain++
            val curH = scrollPageHeight(current).let { if (it <= 0f) 1f else it }
            val step = consumeScroll(
                pageOffset = 0f,
                dragDelta = extra,
                currentHeight = curH,
                prevHeight = scrollPageHeight(prev),
                nextHeight = scrollPageHeight(next),
                hasPrev = hasPrev,
                hasNext = hasNext,
                viewportHeight = layout.contentHeightPx,
            )
            offset.floatValue = step.drawOffset
            pendingFlip = step.flip
            pendingWithoutNeighbor = when (step.flip) {
                FlipDirection.FORWARD -> scrollPageHeight(next) <= 0f
                FlipDirection.BACKWARD -> scrollPageHeight(prev) <= 0f
                null -> false
            }
            leftover.floatValue = if (pendingWithoutNeighbor) 0f else step.leftover
            pendingDispatched = false
        }
    }
    val nextReady = next != null
    val prevReady = prev != null
    LaunchedEffect(pageKey, nextReady, prevReady, pendingFlip) {
        val chained = pendingFlip ?: return@LaunchedEffect
        if (pendingDispatched) return@LaunchedEffect
        if (leftoverChain >= 8) {
            leftover.floatValue = 0f
            pendingFlip = null
            pendingWithoutNeighbor = false
            return@LaunchedEffect
        }
        leftoverChain++
        pendingDispatched = true
        heldDeltas[0] = 0
        trace(ReaderTrace.Action.SCROLL_BOUNDARY, chained)
        onFlipLatest.value(chained)
    }
    val scrollableState = rememberScrollableState { composeDelta ->
        if (selectionActiveLatest.value || waitingForPageLatest.value) return@rememberScrollableState 0f
        if (composeDelta != 0f) onScrollLatest.value()
        val drag = composeDelta
        val pending = pendingFlip
        if (pending != null) {
            val neighborArrived = pendingWithoutNeighbor && when (pending) {
                FlipDirection.FORWARD -> scrollPageHeight(nextLatest.value) > 0f
                FlipDirection.BACKWARD -> scrollPageHeight(prevLatest.value) > 0f
            }
            if (!neighborArrived && ++heldDeltas[0] <= FLIP_PENDING_MAX_DELTAS) {
                if (pendingWithoutNeighbor) return@rememberScrollableState 0f
                leftover.floatValue += drag
                return@rememberScrollableState composeDelta
            }
            pendingFlip = null
            pendingWithoutNeighbor = false
            leftover.floatValue = 0f
        }
        val spec = layoutLatest.value
        val curH = scrollPageHeight(currentLatest.value).let {
            if (it <= 0f) 1f else it
        }
        val prevH = scrollPageHeight(prevLatest.value)
        val nextH = scrollPageHeight(nextLatest.value)
        leftoverChain = 0
        val before = offset.floatValue
        val step = consumeScroll(
            pageOffset = before,
            dragDelta = drag,
            currentHeight = curH,
            prevHeight = prevH,
            nextHeight = nextH,
            hasPrev = hasPrevLatest.value,
            hasNext = hasNextLatest.value,
            viewportHeight = spec.contentHeightPx,
        )
        offset.floatValue = step.drawOffset
        if (step.flip != null) {
            val ready = if (step.flip == FlipDirection.FORWARD) nextH > 0f else prevH > 0f
            pendingWithoutNeighbor = !ready
            leftover.floatValue = if (ready) step.leftover else 0f
            pendingFlip = step.flip
            pendingDispatched = true
            heldDeltas[0] = 0
            trace(ReaderTrace.Action.SCROLL_BOUNDARY, step.flip)
            onFlipLatest.value(step.flip)
            return@rememberScrollableState if (ready) composeDelta else step.drawOffset - before
        }
        val applied = step.drawOffset - before
        if (drag == 0f) 0f else composeDelta * (applied / drag)
    }
    LaunchedEffect(pageKey, handoffStart) {
        val start = handoffStart ?: return@LaunchedEffect
        scrollableState.scroll {
            animate(start, 0f, animationSpec = tween(CHAPTER_HANDOFF_MS, easing = LinearOutSlowInEasing)) { value, _ ->
                offset.floatValue = value
            }
        }
    }
    fun flipBy(dir: FlipDirection) {
        if (waitingForPageLatest.value) return
        val can = when (dir) {
            FlipDirection.BACKWARD -> hasPrevLatest.value
            FlipDirection.FORWARD -> hasNextLatest.value
        }
        if (can) {
            leftover.floatValue = 0f
            pendingFlip = dir
            pendingDispatched = true
            pendingWithoutNeighbor = false
            heldDeltas[0] = 0
            onFlipLatest.value(dir)
        } else {
            trace(ReaderTrace.Action.BLOCKED, dir)
        }
    }
    val contentTop = scrollContentTop(layout)
    val contentBottom = scrollContentBottom(layout)
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .drawBehind { drawRect(Color(theme.background)) }
            .readerPageSemantics(
                page = current,
                canFlip = { dir ->
                    gesturesEnabled && !selectionActive && if (dir == FlipDirection.BACKWARD) hasPrev else hasNext
                },
                onFlip = { trace(ReaderTrace.Action.ACCESSIBILITY, it); flipBy(it) },
                onMenu = { onCenterTapLatest.value() },
            )
            .scrollable(
                state = scrollableState,
                orientation = Orientation.Vertical,
                enabled = gesturesEnabled && !selectionActive,
                reverseDirection = false,
            )
            .pointerInput(gesturesEnabled, size, onImageLongPress != null, onTextSelection != null) {
                if (!gesturesEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val up = try {
                        if (!selectionActiveLatest.value &&
                            (onImageLongPressLatest.value != null || onTextSelectionLatest.value != null)
                        ) {
                            withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                        } else {
                            waitForUpOrCancellation()
                        }
                    } catch (_: PointerEventTimeoutCancellationException) {
                        val pos = currentEvent.changes.firstOrNull { it.id == down.id && it.pressed }?.position
                            ?: return@awaitEachGesture
                        val spec = layoutLatest.value
                        val scrollOffset = offset.floatValue
                        val placement = placementsLatest.value.pageAt(pos.y, spec, scrollOffset)
                            ?: return@awaitEachGesture
                        val shift = placement.offsetY + scrollOffset
                        val page = placement.page
                        val image = page.imageAt(pos.x, pos.y, spec, originY = scrollContentTop(spec) + shift)
                        val openImage = onImageLongPressLatest.value
                        if (openImage != null && image != null && !image.failed) {
                            openImage(image)
                            drag(down.id) { it.consume() }
                        } else {
                            val select = onTextSelectionLatest.value ?: return@awaitEachGesture
                            val anchor = page.selectWordAt(pos.x, pos.y - shift, spec)
                                ?.takeUnless { it.isEmpty } ?: return@awaitEachGesture
                            select(page.spec, shift, anchor)
                            drag(down.id) { change ->
                                change.consume()
                                val y = change.position.y.coerceIn(scrollContentTop(spec), scrollContentBottom(spec))
                                val extended = page.extendSelection(anchor, change.position.x, y - shift, spec)
                                onTextSelectionLatest.value?.invoke(page.spec, shift, extended)
                            }
                        }
                        return@awaitEachGesture
                    } ?: return@awaitEachGesture
                    up.consume()
                    if (selectionActiveLatest.value) {
                        onClearSelectionLatest.value()
                        return@awaitEachGesture
                    }
                    val pos = up.position
                    val spec = layoutLatest.value
                    val scrollOffset = offset.floatValue
                    val placement = placementsLatest.value.pageAt(pos.y, spec, scrollOffset)
                    val image = placement?.let {
                        it.page.imageAt(pos.x, pos.y, spec, originY = scrollContentTop(spec) + scrollOffset + it.offsetY)
                    }
                    if (image != null && onImageTapLatest.value?.invoke(image) == true) return@awaitEachGesture
                    val annotation = placement?.let {
                        it.page.annotationAt(pos.x, pos.y, spec, originY = scrollContentTop(spec) + scrollOffset + it.offsetY)
                    }
                    if (annotation != null && onAnnotationTapLatest.value?.invoke(annotation) == true) return@awaitEachGesture
                    onCenterTapLatest.value()
                }
            },
    ) {
        if (current != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(left = 0f, top = contentTop, right = this.size.width, bottom = contentBottom) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                for (placement in placements) {
                    val page = placement.page
                    key(page.spec.chapterIndex, page.spec.pageIndexInChapter) {
                        ScrollPageLayer(
                            page, layout, theme, baseY = contentTop + placement.offsetY, offset = offset,
                                        showBookTextColor = showBookTextColor,
                            selection = when {
                                page.spec == selectedPage -> textSelection
                                !selectionActive && page.spec == current.spec -> highlight
                                else -> null
                            },
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun ScrollPageLayer(
    page: RenderablePage,
    layout: LayoutSpec,
    theme: ReaderTheme,
    baseY: Float,
    offset: FloatState,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = baseY + offset.floatValue }
            .drawBehind {
                drawPageItems(page, layout, theme, originY = 0f, selection = selection, showBookTextColor = showBookTextColor)
            },
    )
}
private const val FLIP_PENDING_MAX_DELTAS = 8
private const val CHAPTER_HANDOFF_MS = 200
