package moe.hoshikuze.reader.ui.components
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
internal val LocalBarBackdrop = compositionLocalOf<LayerBackdrop?> { null }
internal val LocalBarBlurDeferred = compositionLocalOf { false }
internal val LocalPageSettled = compositionLocalOf { true }
internal val LocalTopBarScrollBehavior = compositionLocalOf<ScrollBehavior?> { null }
internal val LocalRailContentInset = compositionLocalOf<() -> Dp> { { 0.dp } }
@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
internal fun supportsGlassEffects(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
@Composable
internal fun rememberBarBlurDeferral(scroll: ScrollState): Boolean =
    remember(scroll) { scroll.value == 0 }
@Composable
internal fun rememberBarBlurDeferral(list: LazyListState): Boolean =
    remember(list) { list.atBarStart }
internal val LazyListState.atBarStart: Boolean
    get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0
@Composable
internal fun rememberBarBlurDeferral(grid: LazyGridState): Boolean =
    remember(grid) { grid.atBarStart }
internal val LazyGridState.atBarStart: Boolean
    get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0
@Composable
private fun rememberDeferredBarBlur(): Boolean {
    val settled = LocalPageSettled.current
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(settled) {
        if (!ready && settled) {
            withFrameNanos { }
            ready = true
        }
    }
    return ready
}
@Composable
internal fun rememberGlassBackdrop(backgroundColor: Color = Color.Unspecified): LayerBackdrop? =
    if (supportsGlassEffects()) rememberLayerBackdrop(backgroundColor = backgroundColor) else null
internal fun Modifier.recordGlassBackdrop(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) layerBackdrop(backdrop) else this
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    topBarScroll: ScrollBehavior? = null,
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingToolbar: @Composable () -> Unit = {},
    containerColor: Color = MiuixTheme.colorScheme.surface,
    blurBars: Boolean = true,
    avoidIme: Boolean = false,
    deferBarBlur: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = rememberGlassBackdrop(containerColor)
    val canBlur = blurBars && supportsGlassEffects()
    val barBlurReady = rememberDeferredBarBlur()
    val deferred = canBlur && deferBarBlur && !barBlurReady
    val activeBackdrop = backdrop.takeIf { canBlur && !deferred }
    val overlayRegistry = LocalOverlayBackdropRegistry.current
    val overlayActive = LocalOverlayBackdropActive.current
    DisposableEffect(overlayRegistry, activeBackdrop, containerColor, overlayActive) {
        val registry = overlayRegistry
        if (registry != null && overlayActive && activeBackdrop != null) {
            registry.backdrop = activeBackdrop
            registry.pageColor = containerColor
            onDispose {
                if (registry.backdrop === activeBackdrop) registry.backdrop = null
            }
        } else {
            onDispose { }
        }
    }
    val contentInsets = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
    CompositionLocalProvider(
        LocalBarBackdrop provides activeBackdrop,
        LocalOverlayBackdrop provides activeBackdrop,
        LocalOverlayPageColor provides containerColor,
        LocalTopBarScrollBehavior provides topBarScroll,
    ) {
        Scaffold(
            modifier = modifier,
            topBar = { CompositionLocalProvider(LocalBarBlurDeferred provides deferred, content = topBar) },
            bottomBar = bottomBar,
            floatingActionButton = floatingActionButton,
            snackbarHost = snackbarHost,
            floatingToolbar = floatingToolbar,
            containerColor = containerColor,
            contentWindowInsets = contentInsets,
        ) { padding ->
            CompositionLocalProvider(LocalBarBackdrop provides null) {
                Box(Modifier.fillMaxSize().recordGlassBackdrop(activeBackdrop)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = LocalRailContentInset.current())
                            .then(if (avoidIme) Modifier.imePadding() else Modifier),
                    ) {
                        content(padding)
                    }
                }
            }
        }
    }
}
@Composable
fun Modifier.pageScroll(onOffsetChanged: ((Float) -> Unit)? = null): Modifier {
    var chain = this
        .scrollEndHaptic()
        .overScrollVertical(onOffsetChanged = onOffsetChanged)
    LocalTopBarScrollBehavior.current?.let { behavior ->
        chain = chain.nestedScroll(behavior.nestedScrollConnection)
    }
    return chain
}
@Composable
@ReadOnlyComposable
fun PaddingValues.horizontalOnly(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        end = calculateEndPadding(direction),
    )
}
