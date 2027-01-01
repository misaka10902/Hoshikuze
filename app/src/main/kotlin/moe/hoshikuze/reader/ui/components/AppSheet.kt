package moe.hoshikuze.reader.ui.components
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal const val SheetCardAlpha = 0.45f
@Stable
interface AppSheetScope {
    fun dismiss(then: () -> Unit = {})
}
internal val LocalAppSheetTopInset = compositionLocalOf { 0.dp }
internal val LocalSheetContentBottomInset = staticCompositionLocalOf { 0.dp }
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    backgroundColor: Color = MiuixTheme.colorScheme.background,
    enableWindowDim: Boolean = true,
    allowDismiss: Boolean = true,
    startAction: (@Composable AppSheetScope.() -> Unit)? = null,
    endAction: (@Composable AppSheetScope.() -> Unit)? = null,
    headerBottomContent: (@Composable () -> Unit)? = null,
    dragHandleColor: Color = BottomSheetDefaults.dragHandleColor(),
    progressiveHeader: Boolean = false,
    immersive: Boolean = false,
    scrollOffset: (() -> Float)? = null,
    renderInRootScaffold: Boolean = true,
    content: @Composable AppSheetScope.() -> Unit,
) {
    var show by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val latestContent by rememberUpdatedState(content)
    val latestStartAction by rememberUpdatedState(startAction)
    val latestEndAction by rememberUpdatedState(endAction)
    val latestHeaderBottomContent by rememberUpdatedState(headerBottomContent)
    val latestProgressiveHeader by rememberUpdatedState(progressiveHeader)
    val latestScrollOffset by rememberUpdatedState(scrollOffset)
    val scope = remember {
        object : AppSheetScope {
            override fun dismiss(then: () -> Unit) {
                pending = then
                show = false
            }
        }
    }
    val overlayBackdrop = currentOverlayBackdrop()
    val scrollTracker = remember { SheetScrollTracker() }
    val headerScrolled by remember {
        derivedStateOf { (latestScrollOffset?.invoke() ?: 0f) > SCROLL_ICON_THRESHOLD }
    }
    val iconScrolled = if (scrollOffset != null) headerScrolled else scrollTracker.scrolled
    val bottomGap = sheetBottomGap()
    val cardColor = sheetCardColor(MiuixTheme.colorScheme)
    val onDismissFinished = {
        latestDismiss()
        pending?.invoke()
        pending = null
    }
    val scheme = MiuixTheme.colorScheme
    @Composable
    fun SheetSlot(slot: @Composable () -> Unit) {
        val layer = remember(cardColor) { CardLayer(color = cardColor, margin = SHEET_MARGIN) }
        CompositionLocalProvider(
            LocalContentColor provides scheme.onSurface,
            LocalCardLayer provides layer,
            LocalOverlayBackdrop provides null,
            LocalOverlayBackdropRegistry provides null,
            LocalSheetContentBottomInset provides bottomGap,
            content = slot,
        )
    }
    GlassBottomSheet(
        show = show,
        modifier = modifier.blockTouchesBelow(),
        backdrop = overlayBackdrop,
        title = title,
        cornerRadius = AppShapes.radiusExtraLarge,
        startAction = latestStartAction?.let {
            {
                SheetSlot {
                    SheetIconSurface(scrolled = iconScrolled) {
                        Box(Modifier.topBarSheetStartPadding()) { latestStartAction?.invoke(scope) }
                    }
                }
            }
        },
        endAction = latestEndAction?.let {
            {
                SheetSlot {
                    SheetIconSurface(scrolled = iconScrolled) {
                        Box(Modifier.topBarSheetEndPadding()) { latestEndAction?.invoke(scope) }
                    }
                }
            }
        },
        headerBottomContent = { latestHeaderBottomContent?.invoke() },
        enableWindowDim = enableWindowDim,
        dimColor = GlassBottomSheetDefaults.ScrimColor,
        allowDismiss = allowDismiss,
        progressiveBlur = latestProgressiveHeader,
        dragHandleColor = dragHandleColor,
        insideMargin = DpSize(0.dp, 0.dp),
        outsideMargin = DpSize(0.dp, 0.dp),
        defaultWindowInsetsPadding = false,
        renderInRootScaffold = renderInRootScaffold,
        containerColor = backgroundColor,
        scrollOffset = { latestScrollOffset?.invoke() ?: scrollTracker.offset },
        onDismissRequest = { show = false },
        onDismissFinished = onDismissFinished,
    ) { innerPadding ->
        SheetSlot {
            CompositionLocalProvider(LocalAppSheetTopInset provides innerPadding.calculateTopPadding()) {
                val wrapper = Modifier
                    .then(if (latestProgressiveHeader) Modifier else Modifier.padding(innerPadding))
                    .then(if (immersive) Modifier else Modifier.padding(bottom = bottomGap))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        )
                        .then(wrapper)
                        .nestedScroll(scrollTracker.connection),
                ) {
                    latestContent(scope)
                }
            }
        }
    }
}
internal fun sheetCardColor(scheme: Colors): Color = scheme.surfaceContainer.copy(alpha = SheetCardAlpha)
@Composable
internal fun sheetBottomGap(): Dp {
    val density = LocalDensity.current
    val view = LocalView.current
    val composeBottom = with(density) {
        WindowInsets.systemBarsIgnoringVisibility
            .union(WindowInsets.navigationBarsIgnoringVisibility)
            .union(WindowInsets.captionBar)
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Bottom)
            .getBottom(density)
            .toDp()
    }
    val rootBottom = with(density) {
        (ViewCompat.getRootWindowInsets(view)
            ?.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.displayCutout())
            ?.bottom ?: 0).toDp()
    }
    val bottom = maxOf(composeBottom, rootBottom)
    if (bottom <= 0.dp) return 0.dp
    val context = LocalContext.current
    val gestureNavigation = remember(context) {
        runCatching {
            Settings.Secure.getInt(context.contentResolver, "navigation_mode", 2) == 2
        }.getOrDefault(true)
    }
    return if (gestureNavigation) bottom + 12.dp else bottom
}
private val SHEET_MARGIN = Dimens.settingsCardMargin
@Composable
private fun SheetIconSurface(
    scrolled: Boolean,
    content: @Composable () -> Unit,
) {
    val surfaceAlpha by animateFloatAsState(
        targetValue = if (scrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sheetIconSurfaceAlpha",
    )
    CompositionLocalProvider(
        LocalTopBarIconSurfaceAlpha provides surfaceAlpha,
        content = content,
    )
}
private const val SCROLL_ICON_THRESHOLD = 0.5f
private class SheetScrollTracker {
    var scrolled by mutableStateOf(false)
    var offset by mutableStateOf(0f)
        private set
    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y != 0f) {
                offset = (offset + consumed.y).coerceAtLeast(0f)
                val next = offset > SCROLL_ICON_THRESHOLD
                if (scrolled != next) scrolled = next
            }
            return Offset.Zero
        }
    }
}
