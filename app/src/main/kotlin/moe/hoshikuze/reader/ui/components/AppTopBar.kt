package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
internal val LocalInGlassTopBar = staticCompositionLocalOf { false }
internal val LocalTopBarIconSurfaceAlpha = compositionLocalOf<Float?> { null }
internal val LocalTopBarTransition = compositionLocalOf<Modifier?> { null }
internal val LocalRailTitleAlpha = compositionLocalOf<() -> Float> { { 1f } }
internal val LocalRailProgress = compositionLocalOf<() -> Float> { { 1f } }
internal val LocalRailObstructionStart = compositionLocalOf<() -> Dp> { { Dp.Unspecified } }
@Composable
fun AppTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    largeTitle: String? = null,
    expandable: Boolean = true,
    titleOnScroll: Boolean = false,
    titleAlpha: (() -> Float)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    containerColor: Color = MiuixTheme.colorScheme.surface,
    bottomContent: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val scrolled by remember(scrollBehavior) {
        derivedStateOf {
            val state = scrollBehavior.state
            state.collapsedFraction > 0.001f ||
                state.contentOffset < -1f ||
                state.overscrollOffset < -1f
        }
    }
    val backdrop = LocalBarBackdrop.current
    val bandSurface = containerColor
    val railTitleAlpha = LocalRailTitleAlpha.current
    val railObstructionStart = LocalRailObstructionStart.current()
    val wide = isWideWindow(rememberWindowSizeDp())
    val collapseRamp = GlassTopAppBarDefaults.collapseRamp(scrollBehavior)
    val baseStyles = MiuixTheme.textStyles
    val topBarTextStyles = remember(baseStyles) {
        TextStyles(
            baseStyles.main,
            baseStyles.paragraph,
            baseStyles.body1,
            baseStyles.body2,
            baseStyles.button,
            baseStyles.footnote1,
            baseStyles.footnote2,
            baseStyles.headline1,
            baseStyles.headline2,
            baseStyles.subtitle,
            baseStyles.title1,
            baseStyles.title2,
            baseStyles.title3.copy(fontSize = 18.sp),
            baseStyles.title4,
        )
    }
    MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = topBarTextStyles) {
    StableTopBarHeight {
        GlassTopAppBar(
            title = title,
            largeTitle = largeTitle ?: title,
            modifier = modifier.blockTouchesBelow(),
            contentModifier = Modifier
                .padding(start = LocalRailContentInset.current())
                .then(LocalTopBarTransition.current ?: Modifier),
            expandable = expandable && !titleOnScroll && !wide,
            progressiveBlur = backdrop != null,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            isContentScrolled = scrolled,
            bandBrush = remember(bandSurface) { GlassTopAppBarDefaults.bandBrush(bandSurface) },
            buttonShadow = GlassShadows.Regular,
            titleAlpha = {
                val base = titleAlpha?.invoke() ?: if (titleOnScroll) collapseRamp.value else 1f
                base * railTitleAlpha()
            },
            centerObstructionStart = railObstructionStart,
            navigationIcon = {
                if (navigationIcon != null || onBack != null) {
                    CompositionLocalProvider(LocalInGlassTopBar provides true) {
                        when {
                            navigationIcon != null -> navigationIcon()
                            else -> BackButton(onClick = onBack!!)
                        }
                    }
                }
            },
            actions = {
                CompositionLocalProvider(LocalInGlassTopBar provides true) {
                    TopBarIconRow(content = actions)
                }
            },
            bottomContent = bottomContent,
        )
    }
    }
}
@Composable
private fun StableTopBarHeight(content: @Composable () -> Unit) {
    val stableInsets = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .union(WindowInsets(top = GlassNavigationRailDefaults.MinTopInset))
    val visibleInsets = WindowInsets.systemBars
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .union(WindowInsets(top = GlassNavigationRailDefaults.MinTopInset))
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minHeight = 0))
        val stableTop = stableInsets.getTop(this)
        val visibleTop = visibleInsets.getTop(this)
        val extra = (stableTop - visibleTop).coerceAtLeast(0)
        layout(constraints.maxWidth, placeable.height + extra) {
            placeable.place(0, extra)
        }
    }
}
@Composable
fun rememberAppTopBarScroll(): ScrollBehavior = MiuixScrollBehavior()
