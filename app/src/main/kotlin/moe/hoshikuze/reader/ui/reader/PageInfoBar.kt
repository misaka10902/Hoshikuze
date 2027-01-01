package moe.hoshikuze.reader.ui.reader
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.Dimens
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
@Composable
fun PageInfoBar(
    pageUi: ReaderPageUi,
    session: ReaderSessionUi,
    spec: LayoutSpec,
    showRaisedHeader: Boolean,
    menuProgress: State<Float>,
    pageLabelOverride: String? = null,
    chapterTitleOverride: String? = null,
    showSystemInfo: Boolean = true,
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val settings = session.settings
    val footerColor = remember(settings.theme.footerColor) {
        Color(settings.theme.footerColor)
    }
    val footerStyle = pageInfoTextStyle()
    val footerNumStyle = remember(footerStyle) { footerStyle.copy(fontFeatureSettings = "tnum") }
    val raisedHeader = spec.raisedHeader
    val showHeader = if (raisedHeader == null) spec.headerHeightPx > 0f else showRaisedHeader
    val showFooter = settings.hasVisibleFooter
    var time by remember { mutableStateOf(currentTime()) }
    var battery by remember(context) { mutableStateOf<BatteryState?>(null) }
    DisposableEffect(context, showFooter, showSystemInfo) {
        if (!showFooter || !showSystemInfo) return@DisposableEffect onDispose {}
        time = currentTime()
        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                time = currentTime()
            }
        }
        ContextCompat.registerReceiver(
            context,
            timeReceiver,
            IntentFilter(Intent.ACTION_TIME_TICK),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                battery = batteryState(intent) ?: battery
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        battery = batteryState(sticky)
        onDispose {
            context.unregisterReceiver(timeReceiver)
            context.unregisterReceiver(batteryReceiver)
        }
    }
    val pageLabel = pageLabelOverride ?: "${pageUi.pageInChapter + 1} / ${pageUi.pageCount}"
    val batteryIconSize = with(density) { (footerStyle.fontSize * 1.7f).toDp() }
    val marginLeft = with(density) { spec.marginLeftPx.toDp() }
    val marginRight = with(density) { spec.marginRightPx.toDp() }
    val footerBottom = with(density) { spec.marginBottomPx.toDp() }
    Box(Modifier.fillMaxSize()) {
        if (showHeader) {
            val top = with(density) {
                (raisedHeader?.topPx ?: spec.marginTopPx).toDp()
            }
            val headerModifier = if (raisedHeader != null) {
                Modifier.graphicsLayer { alpha = (1f - 2f * menuProgress.value).coerceIn(0f, 1f) }
            } else {
                Modifier
            }
            Box(
                Modifier.align(Alignment.TopStart).fillMaxWidth()
                    .absolutePadding(
                        left = with(density) { (raisedHeader?.leftInsetPx ?: spec.marginLeftPx).toDp() },
                        top = top,
                        right = with(density) { (raisedHeader?.rightInsetPx ?: spec.marginRightPx).toDp() },
                    ).then(headerModifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = chapterTitleOverride ?: pageUi.chapterTitle,
                    color = footerColor,
                    style = footerStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showFooter) {
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .absolutePadding(left = marginLeft, bottom = footerBottom, right = marginRight),
            ) {
                Text(
                    text = pageLabel,
                    color = footerColor,
                    style = footerNumStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                if (showSystemInfo) {
                    Text(
                        text = time,
                        color = footerColor,
                        style = footerNumStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        battery?.let {
                            BatteryIcon(it, footerColor, batteryIconSize)
                            Spacer(Modifier.width(Dimens.gapXS))
                            Text(
                                text = "${it.percent}%",
                                color = footerColor,
                                style = footerNumStyle,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
@ReadOnlyComposable
internal fun pageInfoTextStyle(): TextStyle =
    MiuixTheme.textStyles.footnote1.copy(lineHeight = 18.sp)
@Composable
internal fun BatteryIcon(state: BatteryState, color: Color, size: Dp) {
    Icon(
        imageVector = AppIcons.batteryIcon(state.percent, state.charging),
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(size),
    )
}
internal data class BatteryState(val percent: Int, val charging: Boolean)
internal fun currentTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
internal fun batteryState(intent: Intent?): BatteryState? {
    if (intent == null) return null
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val percent = (minOf(level, scale).toLong() * 100 / scale).toInt()
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    val charging = plugged || status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryState(percent, charging)
}
