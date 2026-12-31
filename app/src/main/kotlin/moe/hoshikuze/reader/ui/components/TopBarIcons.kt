package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Sort
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
object TopBarIconDefaults {
    val Size: Dp = 28.dp
    val Weight: Float = 300f
    val IconSpacing: Dp = 8.dp
    val HorizontalPadding: Dp = GlassTopAppBarDefaults.HorizontalPadding
}
fun VariableSymbol.toTopBarVector(): ImageVector = toImageVector(TopBarIconDefaults.Weight)
object TopBarSymbols {
    val Back get() = MiuixIcons.Symbol.ChevronBackward
    val Close get() = MiuixIcons.Symbol.Close
    val Ok get() = MiuixIcons.Symbol.Ok
    val Delete get() = MiuixIcons.Symbol.Delete
    val Pause get() = MiuixIcons.Symbol.Pause
    val Play get() = MiuixIcons.Symbol.Play
    val Add get() = MiuixIcons.Symbol.Add
    val Search get() = MiuixIcons.Symbol.Search
    val Settings get() = MiuixIcons.Symbol.Settings
    val SelectAll get() = MiuixIcons.Symbol.SelectAll
    val Refresh get() = MiuixIcons.Symbol.Refresh
    val Reset get() = MiuixIcons.Symbol.Reset
    val Sort get() = MiuixIcons.Symbol.Sort
    val More get() = MiuixIcons.Symbol.More
    val Tune get() = MiuixIcons.Symbol.Tune
    val GridView get() = MiuixIcons.Symbol.GridView
    val ListView get() = MiuixIcons.Symbol.ListView
    val Share get() = MiuixIcons.Symbol.Share
    val Import get() = MiuixIcons.Symbol.Import
    val ChevronForward get() = MiuixIcons.Symbol.ChevronForward
}
@Immutable
data class TopBarSlotFx(
    val alpha: Float = 1f,
)
val LocalTopBarSlotFx = compositionLocalOf { TopBarSlotFx() }
@Composable
fun topBarSlotAlpha(): Float = LocalTopBarSlotFx.current.alpha
@Composable
fun TopBarIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        imageVector = symbol.toTopBarVector(),
        contentDescription = contentDescription,
        modifier = Modifier.size(TopBarIconDefaults.Size).topBarSlotGlyph(modifier),
        tint = tint,
    )
}
@Composable
fun TopBarIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = Modifier.size(TopBarIconDefaults.Size).topBarSlotGlyph(modifier),
        tint = tint,
    )
}
@Composable
private fun Modifier.topBarSlotGlyph(outer: Modifier): Modifier {
    val glyphAlpha = LocalTopBarSlotFx.current.alpha
    return this
        .then(outer)
        .then(if (glyphAlpha < 1f) Modifier.graphicsLayer { alpha = glyphAlpha } else Modifier)
}
@Composable
fun TopBarGlassAction(
    imageVector: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
) {
    TopBarGlassSlot(onClick = onClick, modifier = modifier, enabled = enabled) {
        TopBarIcon(
            imageVector = imageVector,
            contentDescription = description,
            tint = tint,
        )
    }
}
@Composable
fun TopBarGlassAction(
    symbol: VariableSymbol,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
) {
    TopBarGlassSlot(onClick = onClick, modifier = modifier, enabled = enabled) {
        TopBarIcon(
            symbol = symbol,
            contentDescription = description,
            tint = tint,
        )
    }
}
@Composable
fun TopBarGlassSlot(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val anchorScope = LocalAppPopupAnchor.current
    val anchorModifier = modifier.appPopupAnchor()
    val iconContent: @Composable () -> Unit = {
        if (anchorScope != null) {
            val anchor = anchorScope.anchor
            SideEffect { anchorScope.anchorContent = content }
            Box(Modifier.glassPopupAnchorContent(anchor)) { content() }
        } else {
            content()
        }
    }
    val slotAlpha = topBarSlotAlpha()
    val surfaceAlpha = LocalTopBarIconSurfaceAlpha.current?.let { it * slotAlpha } ?: slotAlpha
    val click = rememberHapticClick(onClick, enabled)
    if (surfaceAlpha <= 0f) {
        IconButton(
            onClick = click,
            modifier = anchorModifier,
            enabled = enabled,
            backgroundColor = Color.Transparent,
            minWidth = GlassTopAppBarDefaults.ButtonSize,
            minHeight = GlassTopAppBarDefaults.ButtonSize,
            content = iconContent,
        )
        return
    }
    GlassIconButton(
        onClick = click,
        modifier = anchorModifier,
        surfaceAlpha = surfaceAlpha,
        shadow = GlassShadows.Regular,
        content = iconContent,
    )
}
@Composable
fun Modifier.topBarSheetStartPadding(): Modifier =
    this.padding(start = TopBarIconDefaults.HorizontalPadding)
@Composable
fun Modifier.topBarSheetEndPadding(): Modifier =
    this.padding(end = TopBarIconDefaults.HorizontalPadding)
@Composable
fun TopBarIconRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TopBarIconDefaults.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
class TopBarTitleSwap internal constructor(
    val title: String,
    private val alphaAnim: Animatable<Float, *>,
) {
    val alpha: Float get() = alphaAnim.value
}
@Composable
fun rememberTopBarTitleSwap(
    normalTitle: String,
    editing: Boolean,
    editingTitle: String,
): TopBarTitleSwap {
    var shown by remember { mutableStateOf(if (editing) editingTitle else normalTitle) }
    val alpha = remember { Animatable(1f) }
    var previousEditing by remember { mutableStateOf(editing) }
    LaunchedEffect(editing, normalTitle, editingTitle) {
        val target = if (editing) editingTitle else normalTitle
        val changed = editing != previousEditing
        previousEditing = editing
        if (changed) {
            alpha.animateTo(0f, tween(90, easing = FastOutSlowInEasing))
            shown = target
            alpha.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        } else {
            shown = target
        }
    }
    return remember(shown, alpha) { TopBarTitleSwap(shown, alpha) }
}
@Composable
fun TopBarSlotSwap(
    selecting: Boolean,
    modifier: Modifier = Modifier,
    align: Alignment = Alignment.CenterEnd,
    normal: @Composable () -> Unit,
    selectingContent: @Composable () -> Unit,
) {
    val timeline = remember { Animatable(if (selecting) 1f else 0f) }
    LaunchedEffect(selecting) {
        timeline.animateTo(
            targetValue = if (selecting) 1f else 0f,
            animationSpec = tween(SlotSwapMillis, easing = FastOutSlowInEasing),
        )
    }
    val progress = timeline.value
    val travel = if (selecting) progress else 1f - progress
    val outT = (travel / SlotOutFraction).coerceIn(0f, 1f)
    val inT = ((travel - SlotInDelay) / (1f - SlotInDelay)).coerceIn(0f, 1f)
    val outAlpha = 1f - outT
    val inAlpha = inT.coerceIn(0f, 1f)
    val outScale = 1f - SlotExitShrink * outT
    val inScale = SlotEnterScale + (1f - SlotEnterScale) * easeOutCubic(inT)
    val selectingAlpha = if (selecting) inAlpha else outAlpha
    val selectingScale = if (selecting) inScale else outScale
    val normalAlpha = if (selecting) outAlpha else inAlpha
    val normalScale = if (selecting) outScale else inScale
    val showNormal = normalAlpha > 0.002f || progress <= 0.002f
    val showSelecting = selectingAlpha > 0.002f || progress >= 0.998f
    Layout(
        modifier = modifier,
        content = {
            if (showNormal) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = normalScale
                        scaleY = normalScale
                    },
                ) {
                    CompositionLocalProvider(LocalTopBarSlotFx provides TopBarSlotFx(alpha = normalAlpha)) {
                        normal()
                    }
                }
            }
            if (showSelecting) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = selectingScale
                        scaleY = selectingScale
                    },
                ) {
                    CompositionLocalProvider(LocalTopBarSlotFx provides TopBarSlotFx(alpha = selectingAlpha)) {
                        selectingContent()
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val width = when {
            placeables.isEmpty() -> 0
            placeables.size == 1 -> placeables[0].width
            else -> lerpInt(
                placeables[0].width,
                placeables[1].width,
                (travel / 0.5f).coerceIn(0f, 1f),
            )
        }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEach { placeable ->
                val x = if (align == Alignment.CenterEnd) width - placeable.width else 0
                placeable.place(x, (height - placeable.height) / 2)
            }
        }
    }
}
private const val SlotSwapMillis = 460
private const val SlotOutFraction = 0.26f
private const val SlotInDelay = 0.30f
private const val SlotEnterScale = 0.72f
private const val SlotExitShrink = 0.10f
private fun easeOutCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}
private fun lerpInt(start: Int, stop: Int, fraction: Float): Int =
    (start + (stop - start) * fraction).roundToInt()
