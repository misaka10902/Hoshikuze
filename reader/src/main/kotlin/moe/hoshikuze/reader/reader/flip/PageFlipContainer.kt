package moe.hoshikuze.reader.reader.flip
import android.os.SystemClock
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.PageTurnDirection
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.reader.api.TapZones
import moe.hoshikuze.reader.reader.measure.MeasuredParagraph
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.render.PageAnnotationHit
import moe.hoshikuze.reader.reader.render.PageCanvas
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.annotationAt
import moe.hoshikuze.reader.reader.render.drawPage
import moe.hoshikuze.reader.reader.render.drawPageContent
import moe.hoshikuze.reader.reader.render.imageAt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
class FlipController {
    internal val requests = MutableSharedFlow<FlipDirection>(extraBufferCapacity = 2)
    fun requestFlip(direction: FlipDirection) {
        requests.tryEmit(direction)
    }
}
private data class HeldPages(
    val current: RenderablePage?,
    val prev: RenderablePage?,
    val next: RenderablePage?,
)
@Composable
fun PageFlipContainer(
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    animation: FlipAnimation,
    pageTurnDirection: PageTurnDirection = PageTurnDirection.LEFT_TO_RIGHT,
    animationsEnabled: Boolean,
        gesturesEnabled: Boolean,
    canFlip: (FlipDirection) -> Boolean,
    onCommit: (FlipDirection) -> Unit,
    onCenterTap: () -> Unit,
    controller: FlipController,
    tapZones: TapZones = TapZones.DEFAULT,
    modifier: Modifier = Modifier,
    selection: TextSelection? = null,
    highlight: TextSelection? = null,
    showBookTextColor: Boolean = true,
    onImageTap: ((PageItem.ImageBox) -> Boolean)? = null,
    onAnnotationTap: ((PageAnnotationHit) -> Boolean)? = null,
    onTrace: (ReaderTrace) -> Unit = {},
) {
    val traceLatest = rememberUpdatedState(onTrace)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val flipSlopPx = with(density) { FLIP_SLOP_DP.dp.toPx() }
    val effectiveAnim = if (!animationsEnabled) FlipAnimation.NONE else animation
    val offset = remember { mutableFloatStateOf(0f) }
    val touchX = remember { mutableFloatStateOf(0f) }
    val touchY = remember { mutableFloatStateOf(0f) }
    var downX by remember { mutableFloatStateOf(0f) }
    var cornerBottom by remember { mutableStateOf(true) }
    var flatSwipe by remember { mutableStateOf(false) }
    var direction by remember { mutableStateOf<FlipDirection?>(null) }
    var flipId by remember { mutableStateOf(0) }
    var settling by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val mirrorFlip = pageTurnDirection == PageTurnDirection.RIGHT_TO_LEFT
    fun mx(x: Float) = if (mirrorFlip) size.width.toFloat() - x else x
    fun mv(v: Float) = if (mirrorFlip) -v else v
    val settleJob = remember { arrayOf<Job?>(null) }
    val settleGen = remember { intArrayOf(0) }
    val settleStartedAt = remember { longArrayOf(0L) }
    val inFlightCommitDir = remember { arrayOf<FlipDirection?>(null) }
    var heldPages by remember { mutableStateOf<HeldPages?>(null) }
    val currentLatest = rememberUpdatedState(current)
    val prevLatest = rememberUpdatedState(prev)
    val nextLatest = rememberUpdatedState(next)
    val canFlipLatest by rememberUpdatedState(canFlip)
    val onCommitLatest by rememberUpdatedState(onCommit)
    fun trace(
        action: ReaderTrace.Action,
        dir: FlipDirection? = null,
        reason: String? = null,
        settleMs: Long? = null,
        id: Int? = flipId.takeIf { direction != null },
    ) {
        traceLatest.value(ReaderTrace(action, dir, id, reason = reason, settleMs = settleMs))
    }
    SideEffect {
        if (heldPages != null && current?.spec != null && current.spec == heldPages?.current?.spec) {
            heldPages = null
        }
    }
    val held = heldPages?.takeUnless { current?.spec != null && current.spec == it.current?.spec }
    val shownCurrent = held?.current ?: current
    val shownPrev = if (held == null) prev else held.prev
    val shownNext = if (held == null) next else held.next
    fun settleDuration(velocity: Float, minMs: Int, maxMs: Int): Int {
        val speed = abs(velocity)
        val t = (speed / 4000f).coerceIn(0f, 1f)
        return (maxMs - (maxMs - minMs) * t).toInt()
    }
    fun commitFlip(dir: FlipDirection, reason: String, settleMs: Long? = null) {
        trace(ReaderTrace.Action.COMMIT, dir, reason, settleMs)
        onCommitLatest(dir)
    }
    fun resetFlipState() {
        direction = null
        settling = false
    }
    SideEffect {
        if (direction == null) offset.floatValue = 0f
    }
    fun holdAfterCommit(dir: FlipDirection) {
        val cur = currentLatest.value
        val prv = prevLatest.value
        val nxt = nextLatest.value
        val shifted = when (dir) {
            FlipDirection.FORWARD -> nxt?.let { HeldPages(current = it, prev = cur, next = null) }
            FlipDirection.BACKWARD -> prv?.let { HeldPages(current = it, prev = null, next = cur) }
        }
        if (shifted != null) heldPages = shifted
    }
    fun consumeInFlightCommit(elapsedMs: Long) {
        val dir = inFlightCommitDir[0] ?: return
        inFlightCommitDir[0] = null
        holdAfterCommit(dir)
        commitFlip(dir, "interrupted", elapsedMs)
    }
    suspend fun settle(commit: Boolean, durationMs: Int, gen: Int) {
        val dir = direction ?: return
        val width = size.width.toFloat()
        val targetOffset = when {
            !commit -> 0f
            dir == FlipDirection.FORWARD -> -width
            else -> width
        }
        try {
            if (effectiveAnim == FlipAnimation.CURL) {
                val target = when {
                    commit && dir == FlipDirection.FORWARD -> forwardCurlEndX(width)
                    commit -> downX + width
                    dir == FlipDirection.FORWARD -> width - 1.5f
                    else -> downX - width * 0.3f
                }
                val startOffset = offset.floatValue
                val startTouchX = touchX.floatValue
                val startTouchY = touchY.floatValue
                val finishForward = commit && dir == FlipDirection.FORWARD
                val endTouchY = if (cornerBottom) size.height - 1f else 1f
                animate(0f, 1f, animationSpec = tween(durationMs, easing = LinearOutSlowInEasing)) { progress, _ ->
                    touchX.floatValue = startTouchX + (target - startTouchX) * progress
                    if (finishForward) touchY.floatValue = startTouchY + (endTouchY - startTouchY) * progress
                    offset.floatValue = startOffset + (targetOffset - startOffset) * progress
                }
            } else {
                animate(offset.floatValue, targetOffset, animationSpec = tween(durationMs, easing = LinearOutSlowInEasing)) { v, _ ->
                    offset.floatValue = v
                }
            }
            val elapsedMs = SystemClock.uptimeMillis() - settleStartedAt[0]
            if (commit) {
                inFlightCommitDir[0] = null
                holdAfterCommit(dir)
                commitFlip(dir, "animation_finished", elapsedMs)
            } else {
                trace(ReaderTrace.Action.ROLLBACK, dir, "animation_finished", elapsedMs)
            }
        } finally {
            if (gen == settleGen[0]) {
                inFlightCommitDir[0] = null
                resetFlipState()
            }
        }
    }
    fun launchSettle(commit: Boolean, velocity: Float = 0f) {
        if (settling) return
        val dir = direction ?: return
        val durationMs = when {
            effectiveAnim == FlipAnimation.CURL && commit -> settleDuration(velocity, 200, 320)
            effectiveAnim == FlipAnimation.CURL -> settleDuration(velocity, 160, 240)
            commit -> settleDuration(velocity, 180, 260)
            else -> settleDuration(velocity, 140, 200)
        }
        val gen = ++settleGen[0]
        settleStartedAt[0] = SystemClock.uptimeMillis()
        settling = true
        trace(ReaderTrace.Action.ANIMATION_START, dir, if (commit) "commit" else "rollback", durationMs.toLong())
        inFlightCommitDir[0] = if (commit) direction else null
        settleJob[0] = scope.launch { settle(commit, durationMs, gen) }
    }
    fun interruptSettle(reason: String) {
        if (settling) {
            val elapsedMs = SystemClock.uptimeMillis() - settleStartedAt[0]
            trace(ReaderTrace.Action.INTERRUPTED, direction, reason, elapsedMs)
            consumeInFlightCommit(elapsedMs)
        }
        settleGen[0] += 1
        settleJob[0]?.cancel()
        resetFlipState()
    }
    fun startProgrammaticFlip(dir: FlipDirection, reason: String) {
        interruptSettle(reason)
        if (!canFlipLatest(dir)) {
            trace(ReaderTrace.Action.BLOCKED, dir)
            if (dir == FlipDirection.FORWARD) commitFlip(dir, "boundary")
            return
        }
        if (effectiveAnim == FlipAnimation.NONE) {
            commitFlip(dir, if (animationsEnabled) "animation_none" else "system_animations_disabled")
            return
        }
        cornerBottom = true
        flatSwipe = true
        touchY.floatValue = size.height.toFloat()
        downX = mx(if (dir == FlipDirection.FORWARD) size.width * 0.92f else size.width * 0.08f)
        touchX.floatValue = downX
        offset.floatValue = 0f
        flipId++
        direction = dir
        launchSettle(commit = true)
    }
    val programmaticFlip by rememberUpdatedState<(FlipDirection, String) -> Unit> { dir, reason ->
        startProgrammaticFlip(dir, reason)
    }
    val selectionLatest = rememberUpdatedState(selection)
    val tapZonesLatest = rememberUpdatedState(tapZones)
    val onImageTapLatest = rememberUpdatedState(onImageTap)
    val onAnnotationTapLatest = rememberUpdatedState(onAnnotationTap)
    val layoutLatest = rememberUpdatedState(layout)
    LaunchedEffect(controller) {
        controller.requests.collect { dir ->
            if (selectionLatest.value != null) {
                trace(ReaderTrace.Action.BLOCKED, dir)
                return@collect
            }
            programmaticFlip(dir, "controller")
        }
    }
    LaunchedEffect(gesturesEnabled) {
        if (!gesturesEnabled) interruptSettle("gestures_disabled")
    }
    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .readerPageSemantics(
                page = current,
                canFlip = { gesturesEnabled && canFlip(it) },
                onFlip = { trace(ReaderTrace.Action.ACCESSIBILITY, it); programmaticFlip(it, "accessibility") },
                onMenu = onCenterTap,
            )
            .pointerInput(gesturesEnabled, effectiveAnim, flipSlopPx, mirrorFlip) {
                if (!gesturesEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val startedDuringFlip = direction != null
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var last = down
                    var dragDir: FlipDirection? = null
                    var followedFlipId: Int? = null
                    fun isFollowing() = followedFlipId == flipId && direction != null && !settling
                    fun traceSwipe(dir: FlipDirection, velocityX: Float, elapsed: Long) {
                        val swipe = ReaderTrace.Swipe(
                            down.position.round(), last.position.round(), size, elapsed, velocityX.toInt(),
                        )
                        traceLatest.value(ReaderTrace(ReaderTrace.Action.SWIPE_RELEASE, dir, followedFlipId, swipe = swipe))
                    }
                    var cancelled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }
                            tracker.addPosition(change.uptimeMillis, change.position)
                            last = change
                            val dx = mx(change.position.x) - mx(down.position.x)
                            val dy = change.position.y - down.position.y
                            if (dragDir == null) {
                                val dir = passedFlipSlop(dx, dy, flipSlopPx)
                                if (dir == null) {
                                    if (!change.pressed) break
                                    continue
                                }
                                change.consume()
                                dragDir = dir
                                if (settling || direction != null || inFlightCommitDir[0] != null) {
                                    interruptSettle("next_swipe")
                                }
                                val flippable = canFlipLatest(dir)
                                val width = size.width.toFloat()
                                if (flippable && effectiveAnim != FlipAnimation.NONE) {
                                    val h = size.height.toFloat()
                                    val grip = curlGrip(dir, down.position.y, h)
                                    cornerBottom = grip.cornerBottom
                                    flatSwipe = grip.pinTouchY
                                    touchY.floatValue = if (flatSwipe) {
                                        if (cornerBottom) h else 0f
                                    } else {
                                        change.position.y
                                    }
                                    downX = mx(down.position.x)
                                    touchX.floatValue = mx(change.position.x)
                                    offset.floatValue = seedFlipOffset(dx, dir, width)
                                    flipId++
                                    direction = dir
                                    followedFlipId = flipId
                                }
                                if (!change.pressed) break
                                continue
                            }
                            change.consume()
                            if (isFollowing()) {
                                val width = size.width.toFloat()
                                val dir = dragDir
                                touchY.floatValue = if (flatSwipe) {
                                    if (cornerBottom) size.height.toFloat() else 0f
                                } else {
                                    change.position.y
                                }
                                touchX.floatValue = mx(change.position.x)
                                offset.floatValue = seedFlipOffset(
                                    mx(change.position.x) - mx(down.position.x), dir, width,
                                )
                            }
                            if (!change.pressed) break
                        }
                    } catch (e: CancellationException) {
                        trace(ReaderTrace.Action.SWIPE_CANCELLED, dragDir, "input_restarted", id = followedFlipId)
                        if (isFollowing()) {
                            val dir = direction
                            if (dir != null && canFlipLatest(dir)) {
                                val width = size.width.toFloat()
                                val elapsed = (last.uptimeMillis - down.uptimeMillis).coerceAtLeast(0L)
                                if (shouldCommitHorizontalFlip(
                                        offset.floatValue,
                                        mv(tracker.calculateVelocity().x),
                                        width,
                                        dir,
                                        elapsed,
                                    )
                                ) {
                                    holdAfterCommit(dir)
                                    commitFlip(dir, "gesture_cancelled")
                                }
                            }
                            resetFlipState()
                        }
                        throw e
                    }
                    if (cancelled) {
                        trace(ReaderTrace.Action.SWIPE_CANCELLED, dragDir, "input_consumed", id = followedFlipId)
                        if (isFollowing()) launchSettle(commit = false)
                        return@awaitEachGesture
                    }
                    if (dragDir == null) {
                        val dx = mx(last.position.x) - mx(down.position.x)
                        val dy = last.position.y - down.position.y
                        val velocity = tracker.calculateVelocity().x
                        val action = classifyReleaseBeforeSlop(
                            dx, dy, mv(velocity), flipSlopPx, FLIP_COMMIT_VELOCITY_PX,
                        )
                        when (action) {
                            is FlipReleaseBeforeSlop.Flick -> {
                                traceSwipe(action.direction, velocity, (last.uptimeMillis - down.uptimeMillis).coerceAtLeast(0L))
                                programmaticFlip(action.direction, "next_flick")
                            }
                            FlipReleaseBeforeSlop.Tap -> {
                                val idle = !startedDuringFlip && direction == null
                                val activePage = heldPages?.current ?: currentLatest.value
                                val hit = if (!idle) null else onImageTapLatest.value?.let {
                                    activePage?.imageAt(down.position.x, down.position.y, layoutLatest.value)
                                }
                                val consumedByImage = hit != null && onImageTapLatest.value?.invoke(hit) == true
                                val annotationHit = if (!idle || consumedByImage) null else onAnnotationTapLatest.value?.let {
                                    activePage?.annotationAt(down.position.x, down.position.y, layoutLatest.value)
                                }
                                val consumedByAnnotation = annotationHit != null &&
                                    onAnnotationTapLatest.value?.invoke(annotationHit) == true
                                if (!consumedByImage && !consumedByAnnotation) {
                                    tapAction(
                                        down.position.x, down.position.y,
                                        size.width.toFloat(), size.height.toFloat(),
                                        tapZonesLatest.value,
                                    ).dispatch(
                                        onMenu = {
                                            if (idle) {
                                                trace(ReaderTrace.Action.TAP)
                                                onCenterTap()
                                            }
                                        },
                                        onFlip = {
                                            trace(ReaderTrace.Action.TAP, it, id = null)
                                            programmaticFlip(it, "next_tap")
                                        },
                                    )
                                }
                            }
                            FlipReleaseBeforeSlop.Ignore -> Unit
                        }
                        return@awaitEachGesture
                    }
                    val dir = dragDir
                    val velocity = tracker.calculateVelocity().x
                    val elapsed = (last.uptimeMillis - down.uptimeMillis).coerceAtLeast(0L)
                    traceSwipe(dir, velocity, elapsed)
                    if (followedFlipId != null && !isFollowing()) return@awaitEachGesture
                    val flippable = canFlipLatest(dir)
                    val width = size.width.toFloat()
                    if (!flippable) {
                        trace(ReaderTrace.Action.BLOCKED, dir)
                        if (dir == FlipDirection.FORWARD) commitFlip(dir, "boundary")
                        if (isFollowing()) resetFlipState()
                        return@awaitEachGesture
                    }
                    if (effectiveAnim == FlipAnimation.NONE) {
                        commitFlip(dir, if (animationsEnabled) "animation_none" else "system_animations_disabled")
                        return@awaitEachGesture
                    }
                    val displacement = seedFlipOffset(mx(last.position.x) - mx(down.position.x), dir, width)
                    val commit = shouldCommitHorizontalFlip(displacement, mv(velocity), width, dir, elapsed)
                    if (isFollowing()) {
                        launchSettle(commit, velocity)
                    } else if (commit) {
                        programmaticFlip(dir, "next_swipe")
                    }
                }
            },
    ) {
        val painted = selection ?: highlight
        when (effectiveAnim) {
            FlipAnimation.NONE, FlipAnimation.SCROLL ->
                PageCanvas(shownCurrent, layout, theme, selection = painted, showBookTextColor = showBookTextColor)
            FlipAnimation.SLIDE -> SlideLayers(
                painted, shownCurrent, shownPrev, shownNext, layout, theme, direction, offset, size.width.toFloat(),
                showBookTextColor = showBookTextColor,
            )
            FlipAnimation.COVER -> CoverLayers(
                painted, shownCurrent, shownPrev, shownNext, layout, theme, direction, offset, size.width.toFloat(),
                showBookTextColor = showBookTextColor,
            )
            FlipAnimation.CURL -> CurlLayer(
                selection = painted,
                showBookTextColor = showBookTextColor,
                current = shownCurrent, prev = shownPrev, next = shownNext,
                layout = layout, theme = theme, direction = direction,
                gesturesEnabled = gesturesEnabled,
                touchX = touchX,
                downX = downX,
                touchY = touchY,
                cornerBottom = cornerBottom,
                pinTouchY = flatSwipe,
                size = size,
                flipId = flipId, onTrace = { traceLatest.value(it) },
            )
        }
    }
}
@Composable
private fun SlideLayers(
    selection: TextSelection? = null,
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    direction: FlipDirection?,
    offset: MutableFloatState,
    width: Float,
    showBookTextColor: Boolean = true,
) {
    when (direction) {
        null -> PageCanvas(current, layout, theme, selection = selection, showBookTextColor = showBookTextColor)
        FlipDirection.FORWARD -> {
            PageCanvas(current, layout, theme, Modifier.graphicsLayer { translationX = offset.floatValue }, showBookTextColor = showBookTextColor)
            PageCanvas(next, layout, theme, Modifier.graphicsLayer { translationX = offset.floatValue + width }, showBookTextColor = showBookTextColor)
        }
        FlipDirection.BACKWARD -> {
            PageCanvas(current, layout, theme, Modifier.graphicsLayer { translationX = offset.floatValue }, showBookTextColor = showBookTextColor)
            PageCanvas(prev, layout, theme, Modifier.graphicsLayer { translationX = offset.floatValue - width }, showBookTextColor = showBookTextColor)
        }
    }
}
@Composable
private fun CoverLayers(
    selection: TextSelection? = null,
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    direction: FlipDirection?,
    offset: MutableFloatState,
    width: Float,
    showBookTextColor: Boolean = true,
) {
    when (direction) {
        null -> PageCanvas(current, layout, theme, selection = selection, showBookTextColor = showBookTextColor)
        FlipDirection.FORWARD -> {
            PageCanvas(next, layout, theme, showBookTextColor = showBookTextColor)
            PageCanvas(
                current, layout, theme,
                Modifier.graphicsLayer { translationX = offset.floatValue }.edgeShadow(),
                showBookTextColor = showBookTextColor,
            )
        }
        FlipDirection.BACKWARD -> {
            PageCanvas(current, layout, theme, showBookTextColor = showBookTextColor)
            PageCanvas(
                prev, layout, theme,
                Modifier.graphicsLayer { translationX = offset.floatValue - width }.edgeShadow(),
                showBookTextColor = showBookTextColor,
            )
        }
    }
}
private val EDGE_SHADOW_COLORS = listOf(Color(0x33000000), Color.Transparent)
private fun Modifier.edgeShadow(): Modifier = drawBehind {
    val shadow = 16f
    drawRect(
        brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
            colors = EDGE_SHADOW_COLORS,
            startX = size.width,
            endX = size.width + shadow,
        ),
        topLeft = Offset(size.width, 0f),
        size = androidx.compose.ui.geometry.Size(shadow, size.height),
    )
}
@Composable
private fun CurlLayer(
    current: RenderablePage?,
    prev: RenderablePage?,
    next: RenderablePage?,
    layout: LayoutSpec,
    theme: ReaderTheme,
    direction: FlipDirection?,
    gesturesEnabled: Boolean,
    touchX: MutableFloatState,
    downX: Float,
    touchY: MutableFloatState,
    cornerBottom: Boolean,
    pinTouchY: Boolean,
    size: IntSize,
    flipId: Int,
    onTrace: (ReaderTrace) -> Unit,
    selection: TextSelection? = null,
    showBookTextColor: Boolean = true,
) {
    if (size.width <= 1 || size.height <= 1 || (!gesturesEnabled && direction == null)) {
        PageCanvas(current, layout, theme, selection = selection, showBookTextColor = showBookTextColor)
        return
    }
    val renderer = remember(size) { CurlRenderer(size.width.toFloat(), size.height.toFloat()) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val pages = listOfNotNull(current, prev, next).associateBy { it.curlKey() }
    val recordings = pages.mapValues { (pageKey, page) ->
        key(pageKey, layout, theme, showBookTextColor, size, density, layoutDirection) {
            val layer = rememberGraphicsLayer()
            remember(layer) {
                CurlPageRecording(layer) {
                    layer.record(density, layoutDirection, size) { drawCurlPage(page, layout, theme, showBookTextColor) }
                }
            }
        }
    }
    if (direction == null) {
        LaunchedEffect(recordings) {
            for (recording in recordings.values) {
                if (!recording.isPrepared) withFrameNanos { recording.prepare() }
            }
        }
        PageCanvas(current, layout, theme, selection = selection, showBookTextColor = showBookTextColor)
        return
    }
    val frontPage = if (direction == FlipDirection.FORWARD) current else prev
    val underPage = if (direction == FlipDirection.FORWARD) next else current
    val grip = CurlGrip(cornerBottom, pinTouchY)
    val missingPageReason = when {
        frontPage == null -> "front_page_unavailable"
        underPage == null -> "under_page_unavailable"
        else -> null
    }
    val pendingPage = remember(flipId) { missingPageReason } ?: missingPageReason
    if (pendingPage != null) {
        LaunchedEffect(flipId, pendingPage) {
            onTrace(
                ReaderTrace(
                    ReaderTrace.Action.RENDER_SELECTED, direction, flipId,
                    ReaderTrace.Render.CURL_PENDING_PAGE, pendingPage, curlGrip = grip,
                ),
            )
        }
        PageCanvas(current, layout, theme, selection = selection, showBookTextColor = showBookTextColor)
        return
    }
    val front = checkNotNull(frontPage)
    val under = checkNotNull(underPage)
    val frontRecording = recordings.getValue(front.curlKey())
    val underRecording = recordings.getValue(under.curlKey())
    LaunchedEffect(flipId) {
        onTrace(
            ReaderTrace(ReaderTrace.Action.RENDER_SELECTED, direction, flipId, ReaderTrace.Render.CURL_LAYERS, curlGrip = grip),
        )
    }
    val drawing = remember(renderer, frontRecording, underRecording, direction, downX, cornerBottom, touchX, touchY) {
        Modifier.drawWithCache {
            val frontLayer = frontRecording.prepare()
            val underLayer = underRecording.prepare()
            val backLayer = obtainGraphicsLayer().apply {
                compositingStrategy = CompositingStrategy.Offscreen
                alpha = CURL_BACK_INK_ALPHA / 255f
                record { drawLayer(frontLayer) }
            }
            onDrawBehind {
                val tx = if (direction == FlipDirection.BACKWARD) touchX.floatValue - downX else touchX.floatValue
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    val hardware = native.isHardwareAccelerated
                    renderer.draw(
                        native, tx, touchY.floatValue, cornerBottom,
                        paperColor = theme.background.toInt(),
                        drawFront = { if (hardware) drawLayer(frontLayer) else drawCurlPage(front, layout, theme, showBookTextColor) },
                        drawUnder = { if (hardware) drawLayer(underLayer) else drawCurlPage(under, layout, theme, showBookTextColor) },
                        drawBack = if (hardware) ({ drawLayer(backLayer) }) else null,
                    )
                }
            }
        }
    }
    Spacer(Modifier.fillMaxSize().then(drawing))
}
private class CurlPageRecording(
    private val layer: GraphicsLayer,
    private val record: () -> Unit,
) {
    var isPrepared = false
        private set
    fun prepare(): GraphicsLayer {
        if (!isPrepared) {
            record()
            isPrepared = true
        }
        return layer
    }
}
private fun DrawScope.drawCurlPage(
    page: RenderablePage,
    layout: LayoutSpec,
    theme: ReaderTheme,
    showBookTextColor: Boolean,
) {
    if (Color(theme.background).alpha == 1f) {
        drawPageContent(page, layout, theme, showBookTextColor = showBookTextColor)
    } else {
        drawPage(page, layout, theme, showBookTextColor = showBookTextColor)
    }
}
internal class CurlPageKey(
    val spec: PageSpec,
    val measured: Map<Int, MeasuredParagraph>,
    val images: Map<Int, androidx.compose.ui.graphics.ImageBitmap>,
    val failedImages: Set<Int> = emptySet(),
) {
    override fun equals(other: Any?): Boolean =
        other is CurlPageKey && other.measured === measured && other.spec == spec &&
            other.images == images && other.failedImages == failedImages
    override fun hashCode(): Int =
        31 * (31 * spec.chapterIndex + spec.pageIndexInChapter) + System.identityHashCode(measured)
}
private fun RenderablePage.curlKey() = CurlPageKey(spec, measured, images, failedImages)
