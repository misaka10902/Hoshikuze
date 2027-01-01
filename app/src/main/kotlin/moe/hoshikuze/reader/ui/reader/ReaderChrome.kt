package moe.hoshikuze.reader.ui.reader
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.flip.FLIP_SLOP_DP
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.LocalTopBarIconSurfaceAlpha
import moe.hoshikuze.reader.ui.components.TopBarGlassSlot
import moe.hoshikuze.reader.ui.components.TopBarIcon
import moe.hoshikuze.reader.ui.components.TopBarIconRow
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.readerBarWidth
import moe.hoshikuze.reader.ui.components.bottomBarEnter
import moe.hoshikuze.reader.ui.components.bottomBarExit
import moe.hoshikuze.reader.ui.components.blockTouchesBelow
import moe.hoshikuze.reader.ui.components.scrimEnter
import moe.hoshikuze.reader.ui.components.scrimExit
import moe.hoshikuze.reader.ui.components.topBarEnter
import moe.hoshikuze.reader.ui.components.topBarExit
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal const val READER_MENU_EXIT_MS = 260L
@Composable
internal fun rememberReaderExitAction(
    visible: Boolean,
    hideMenu: () -> Unit,
    onExit: () -> Unit,
): () -> Unit {
    var exiting by remember { mutableStateOf(false) }
    val visibleState by rememberUpdatedState(visible)
    val hide by rememberUpdatedState(hideMenu)
    val exit by rememberUpdatedState(onExit)
    val animated = animationsEnabled()
    LaunchedEffect(exiting, visible) {
        if (!exiting || visible) return@LaunchedEffect
        if (animated) delay(READER_MENU_EXIT_MS)
        exiting = false
        exit()
    }
    return remember {
        {
            if (exiting) return@remember
            if (visibleState) {
                exiting = true
                hide()
            } else {
                exit()
            }
        }
    }
}
@Composable
internal fun ReaderMenuLayer(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSwipePage: ((FlipDirection) -> Unit)?,
    swipeEnabled: Boolean,
    swipeReverse: Boolean = false,
    topBar: @Composable (Modifier) -> Unit,
    bottomBar: @Composable (Modifier) -> Unit,
    middle: @Composable ColumnScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    val slopPx = with(density) { FLIP_SLOP_DP.dp.toPx() }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = scrimEnter(),
            exit = scrimExit(),
        ) {
            val gesture = if (onSwipePage != null) {
                Modifier.menuBodyGesture(
                    enabled = swipeEnabled,
                    slopPx = slopPx,
                    reverse = swipeReverse,
                    onTap = onDismiss,
                    onFlip = onSwipePage,
                )
            } else if (swipeEnabled) {
                Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } }
            } else {
                Modifier
            }
            Box(Modifier.fillMaxSize().then(gesture))
        }
        AnimatedVisibility(
            visible = visible,
            enter = topBarEnter(),
            exit = topBarExit(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            topBar(Modifier)
        }
        AnimatedVisibility(
            visible = visible,
            enter = bottomBarEnter(),
            exit = bottomBarExit(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                middle()
                bottomBar(Modifier)
            }
        }
    }
}
@Composable
internal fun ReaderTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    subtitleModifier: Modifier = Modifier,
    actions: @Composable (Colors) -> Unit = {},
) {
    val bars = rememberReaderControls(onCard = false)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    GlassFloatingToolbar(
        backdrop = backdrop,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(readerMenuTopInsets())
            .padding(start = Dimens.gapS, end = Dimens.gapS, top = Dimens.gapXS)
            .readerBarWidth()
            .height(Dimens.toolbarHeight)
            .blockTouchesBelow(),
        cornerRadius = Dimens.toolbarHeight / 2,
        outSidePadding = PaddingValues(0.dp),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides bars.onSurface,
            LocalTopBarIconSurfaceAlpha provides 0f,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(Dimens.toolbarHeight)
                    .padding(horizontal = Dimens.gapXS),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopBarGlassSlot(onClick = onBack) {
                    TopBarIcon(
                        symbol = TopBarSymbols.Back,
                        contentDescription = "退出阅读",
                        modifier = if (rtl) Modifier.graphicsLayer { scaleX = -1f } else Modifier,
                        tint = bars.onSurface,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MiuixTheme.textStyles.headline2,
                        fontWeight = FontWeight.Medium,
                        color = bars.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        modifier = subtitleModifier,
                        style = MiuixTheme.textStyles.footnote1,
                        color = bars.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TopBarIconRow {
                    actions(bars)
                }
            }
        }
    }
}
@Composable
internal fun ReaderBottomBar(
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    content: @Composable (Colors) -> Unit,
) {
    val bars = rememberReaderControls(onCard = false)
    GlassFloatingToolbar(
        backdrop = backdrop,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.navigationBarsIgnoringVisibility
                    .union(WindowInsets.captionBar)
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            .padding(start = Dimens.gapS, end = Dimens.gapS, bottom = Dimens.gapS)
            .readerBarWidth()
            .height(Dimens.toolbarHeight)
            .blockTouchesBelow(),
        cornerRadius = Dimens.toolbarHeight / 2,
        outSidePadding = PaddingValues(0.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides bars.onSurface) {
            content(bars)
        }
    }
}
