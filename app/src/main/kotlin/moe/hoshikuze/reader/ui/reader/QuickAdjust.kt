package moe.hoshikuze.reader.ui.reader
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.scrimEnter
import moe.hoshikuze.reader.ui.components.scrimExit
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt
@Immutable
sealed interface QuickAdjust {
    data class FontSize(val sp: Int) : QuickAdjust
}
internal class QuickAdjustHandler(
    val fontSize: () -> Float,
    val onFontSize: (Float) -> Unit,
    val onFinish: () -> Unit,
    val onHud: (QuickAdjust?) -> Unit,
)
internal fun Modifier.quickAdjustGestures(
    enabled: Boolean,
    pinch: Boolean,
    handler: State<QuickAdjustHandler>,
): Modifier {
    if (!enabled || !pinch) return this
    return pointerInput(pinch) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var mode = Mode.Watching
            var startDistance = 1f
            var startSize = 0f
            var lastSize = 0
            var appliedSize = 0
            var lastAppliedAt = 0L
            var finished = false
            fun finish() {
                if (finished || mode == Mode.Watching) return
                finished = true
                handler.value.onHud(null)
                if (lastSize != appliedSize) {
                    appliedSize = lastSize
                    handler.value.onFontSize(lastSize.toFloat())
                }
                handler.value.onFinish()
            }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    when (mode) {
                        Mode.Watching -> {
                            if (pressed.size >= 2) {
                                mode = Mode.Pinch
                                startDistance = distance(pressed[0], pressed[1]).coerceAtLeast(1f)
                                startSize = handler.value.fontSize()
                                lastSize = startSize.roundToInt()
                                appliedSize = lastSize
                                handler.value.onHud(QuickAdjust.FontSize(lastSize))
                                event.changes.forEach { it.consume() }
                            } else {
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val d: Offset = change.position - down.position
                                if (abs(d.x) > slop || abs(d.y) > slop) return@awaitEachGesture
                            }
                        }
                        Mode.Pinch -> {
                            event.changes.forEach { it.consume() }
                            if (finished) continue
                            if (pressed.size < 2) {
                                finish()
                                continue
                            }
                            val target = pinchFontSize(startSize, distance(pressed[0], pressed[1]) / startDistance)
                            if (target != lastSize) {
                                lastSize = target
                                val now = event.changes.firstOrNull()?.uptimeMillis ?: return@awaitEachGesture
                                if (target != appliedSize && now - lastAppliedAt >= PINCH_APPLY_INTERVAL_MS) {
                                    appliedSize = target
                                    lastAppliedAt = now
                                    handler.value.onFontSize(target.toFloat())
                                }
                                handler.value.onHud(QuickAdjust.FontSize(target))
                            }
                        }
                    }
                }
            } finally {
                finish()
            }
        }
    }
}
private enum class Mode { Watching, Pinch }
private const val PINCH_APPLY_INTERVAL_MS = 48L
private fun distance(a: PointerInputChange, b: PointerInputChange): Float = (a.position - b.position).getDistance()
internal fun pinchFontSize(startSp: Float, scale: Float): Int =
    (startSp * scale).roundToInt()
        .coerceIn(ReaderSettings.FONT_SIZE_MIN.toInt(), ReaderSettings.FONT_SIZE_MAX.toInt())
internal const val MIN_BRIGHTNESS = 0.01f
internal const val HALF_BRIGHTNESS = 0.5f
@SuppressLint("DiscouragedApi")
internal fun systemBrightnessLevel(context: Context): Float? = runCatching {
    val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    val res = Resources.getSystem()
    val id = res.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
    val max = if (id != 0) res.getInteger(id) else DEFAULT_BRIGHTNESS_MAX
    if (max <= 0 || raw < 0 || raw > max) null else (raw.toFloat() / max).coerceIn(MIN_BRIGHTNESS, 1f)
}.getOrNull()
private const val DEFAULT_BRIGHTNESS_MAX = 255
@Composable
internal fun BoxScope.QuickAdjustOverlay(adjust: QuickAdjust?) {
    var last by remember { mutableStateOf<QuickAdjust?>(null) }
    if (adjust != null) last = adjust
    AnimatedVisibility(
        visible = adjust is QuickAdjust.FontSize,
        enter = scrimEnter(),
        exit = scrimExit(),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top),
            )
            .padding(top = Dimens.gapXXL),
    ) {
        val sp = (last as? QuickAdjust.FontSize)?.sp ?: return@AnimatedVisibility
        ReaderFloatingSurface(
            cornerRadius = AppShapes.radiusLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                "字号${sp}",
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = Dimens.gapL, vertical = Dimens.gapS),
            )
        }
    }
}
