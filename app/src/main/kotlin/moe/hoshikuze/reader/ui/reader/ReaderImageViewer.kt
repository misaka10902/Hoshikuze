package moe.hoshikuze.reader.ui.reader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.blockTouchesBelow
import moe.hoshikuze.reader.ui.theme.AppTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun ReaderImageViewer(
    resourceId: String,
    load: suspend (maxWidth: Int, maxHeight: Int) -> ImageBitmap?,
    onDismiss: () -> Unit,
) {
    val window = LocalWindowInfo.current.containerSize
    var bitmap by remember(resourceId) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(resourceId) { mutableStateOf(false) }
    val loadLatest by rememberUpdatedState(load)
    LaunchedEffect(resourceId) {
        val limitW = (window.width * VIEWER_OVERSAMPLE).coerceIn(1, VIEWER_MAX_PX)
        val limitH = (window.height * VIEWER_OVERSAMPLE).coerceIn(1, VIEWER_MAX_PX)
        val loaded = loadLatest(limitW, limitH)
        bitmap = loaded
        failed = loaded == null
    }
    BackHandler(onBack = onDismiss)
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf(IntSize.Zero) }
    val scaleAnim = remember { Animatable(1f) }
    val offsetAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val dismissDragAnim = remember { Animatable(0f) }
    val spatial = AppTheme.motionScheme.defaultSpatialSpec<Float>()
    val spatialOffset = AppTheme.motionScheme.defaultSpatialSpec<Offset>()
    val onDismissLatest by rememberUpdatedState(onDismiss)
    fun clamp(o: Offset, s: Float): Offset {
        val maxX = (size.width * (s - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (size.height * (s - 1f) / 2f).coerceAtLeast(0f)
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }
    val dragFraction = if (size.height > 0) (dismissDragAnim.value / size.height).coerceIn(0f, 1f) else 0f
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .background(Color.Black.copy(alpha = 1f - dragFraction * BACKDROP_FADE))
            .blockTouchesBelow()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    scope.launch {
                        dismissDragAnim.stop()
                        scaleAnim.stop()
                        offsetAnim.stop()
                    }
                    var event = awaitPointerEvent()
                    while (true) {
                        val pressed = event.changes.count { it.pressed }
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (pressed >= 2 || scaleAnim.value > 1f) {
                            val next = (scaleAnim.value * zoom).coerceIn(1f, MAX_SCALE)
                            val clamped = clamp(offsetAnim.value + pan, next)
                            scope.launch {
                                scaleAnim.snapTo(next)
                                offsetAnim.snapTo(clamped)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (pan.y != 0f) {
                            val nextDrag = (dismissDragAnim.value + pan.y).coerceAtLeast(0f)
                            scope.launch { dismissDragAnim.snapTo(nextDrag) }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        if (event.changes.none { it.pressed }) break
                        event = awaitPointerEvent()
                    }
                    if (scaleAnim.value <= 1f) {
                        scope.launch { offsetAnim.animateTo(Offset.Zero, spatialOffset) }
                    }
                    if (dismissDragAnim.value > size.height * DISMISS_FRACTION) {
                        onDismissLatest()
                    } else if (dismissDragAnim.value > 0f) {
                        scope.launch { dismissDragAnim.animateTo(0f, spatial) }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scaleAnim.value > 1f) {
                            scope.launch { scaleAnim.animateTo(1f, spatial) }
                            scope.launch { offsetAnim.animateTo(Offset.Zero, spatialOffset) }
                        } else {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val targetOffset = clamp((center - tap) * (DOUBLE_TAP_SCALE - 1f), DOUBLE_TAP_SCALE)
                            scope.launch { scaleAnim.animateTo(DOUBLE_TAP_SCALE, spatial) }
                            scope.launch { offsetAnim.animateTo(targetOffset, spatialOffset) }
                        }
                    },
                )
            },
    ) {
        val shown = bitmap
        when {
            shown != null -> Image(
                bitmap = shown,
                contentDescription = "插图",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = scaleAnim.value
                        val o = offsetAnim.value
                        scaleX = s
                        scaleY = s
                        translationX = o.x
                        translationY = o.y + dismissDragAnim.value
                    },
            )
            failed -> Text(
                "图片打不开",
                color = Color.White,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.align(Alignment.Center),
            )
            else -> AppLoadingIndicator(modifier = Modifier.align(Alignment.Center), color = Color.White)
        }
        AppIconButton(
            onClick = onDismiss,
            contentColor = Color.White,
            backgroundColor = Color.White.copy(alpha = CLOSE_BUTTON_ALPHA),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(Dimens.gapL),
        ) {
            Icon(AppIcons.Close, contentDescription = "关闭")
        }
    }
}
private const val VIEWER_OVERSAMPLE = 2
private const val VIEWER_MAX_PX = 4096
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f
private const val DISMISS_FRACTION = 0.18f
private const val BACKDROP_FADE = 0.7f
private const val CLOSE_BUTTON_ALPHA = 0.14f
