package moe.hoshikuze.reader.ui.search
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlin.math.TAU
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import moe.hoshikuze.reader.ui.components.LocalRailContentInset
import moe.hoshikuze.reader.ui.components.LocalRailProgress
import moe.hoshikuze.reader.ui.components.isWideWindow
import moe.hoshikuze.reader.ui.components.rememberHapticClick
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
private const val SEARCH_TOP_BAR_BLUR_RADIUS = 50f
private val SearchModeEasing: Easing = run {
    val omega = TAU / 0.75f
    val stiffness = (omega * omega).toFloat()
    val damping = (0.98f * 2.0 * omega).toFloat()
    val decay = -damping / 2f
    val frequency = sqrt(-(damping.toDouble() * damping - stiffness.toDouble() * 4)).toFloat() / 2f
    val sineCoefficient = decay / frequency
    Easing { fraction ->
        (
            1.0 + exp((decay * fraction).toDouble()) *
                (-cos((frequency * fraction).toDouble()) + sineCoefficient * sin((frequency * fraction).toDouble()))
            ).toFloat()
    }
}
private val SearchOverlayProgressiveGradient = ProgressiveBlur.Top.copy(curve = 0.5f)
private val SearchIcon: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector() }
private val SearchCloseIcon: ImageVector by lazy { MiuixIcons.Symbol.Close.toImageVector() }
internal val SearchOverlayBarBlockHeight: Dp =
    GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2

private val SearchRailTopShiftHeight: Dp =
    GlassNavigationRailDefaults.CollapsedTop + GlassNavigationRailDefaults.CollapsedHeight + 4.dp

@Immutable
internal data class SearchOverlayMetrics(
    val topInset: Dp,
    val railTopShift: Dp,
    val contentStart: Dp,
    val contentEnd: Dp,
    val bottomInset: Dp,
) {
    val topShift: Dp get() = topInset + railTopShift
    val contentTop: Dp get() = topShift + SearchOverlayBarBlockHeight
}

/**
 * Safe-area metrics for the search overlay: avoids the status bar, caption bar, display cutout,
 * side navigation bars and the app's navigation rail, matching Megurine's search layout.
 */
@Composable
internal fun rememberSearchOverlayMetrics(): SearchOverlayMetrics {
    val density = LocalDensity.current
    val safeTop = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)
    val safeHorizontal = WindowInsets.displayCutout
        .union(WindowInsets.captionBar)
        .union(WindowInsets.navigationBarsIgnoringVisibility)
        .only(WindowInsetsSides.Horizontal)
    val safeBottom = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Bottom)
    val railInset = LocalRailContentInset.current()
    val railProgress = LocalRailProgress.current()
    val wide = isWideWindow(rememberWindowSizeDp())
    val railTopShift = if (wide) SearchRailTopShiftHeight * (1f - railProgress) else 0.dp
    return with(density) {
        SearchOverlayMetrics(
            topInset = safeTop.getTop(this).toDp(),
            railTopShift = railTopShift,
            contentStart = safeHorizontal.getLeft(this, LayoutDirection.Ltr).toDp() + railInset,
            contentEnd = safeHorizontal.getRight(this, LayoutDirection.Ltr).toDp(),
            bottomInset = safeBottom.getBottom(this).toDp(),
        )
    }
}

@Composable
fun GlassSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    scrollMaterialThreshold: Dp,
    label: String,
    scrollOffset: () -> Float,
    queryField: TextFieldState? = null,
    content: @Composable ColumnScope.(String) -> Unit,
) {
    val transition = updateTransition(expanded, label = "glassSearch")
    val progress = transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchModeEasing) },
        label = "glassSearchGeometry",
    ) { if (it) 1f else 0f }
    val cancelAlpha = transition.animateFloat(
        transitionSpec = { tween(150, delayMillis = if (targetState) 100 else 0, easing = LinearEasing) },
        label = "glassSearchCancelMaterial",
    ) { if (it) 1f else 0f }
    val queryState = queryField ?: rememberTextFieldState()
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val direction = LocalLayoutDirection.current
    val metrics = rememberSearchOverlayMetrics()
    val topShiftPx = with(LocalDensity.current) { metrics.topShift.roundToPx() }
    val active by remember(expanded, progress) {
        derivedStateOf { expanded || progress.value > 1f / 255f }
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            queryState.clearText()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        } else if (active) {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    if (!active) return
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = expanded,
        onBackCompleted = onDismissRequest,
    )
    val colors = MiuixTheme.colorScheme
    val blurActive = isRuntimeShaderSupported()
    val contentBackdrop = if (blurActive) rememberLayerBackdrop() else null
    val currentScrollOffset by rememberUpdatedState(scrollOffset)
    val contentScrolled by remember {
        derivedStateOf { currentScrollOffset() > 0.5f }
    }
    val bandProgress by animateFloatAsState(
        targetValue = if (expanded && contentScrolled) 1f else 0f,
        animationSpec = tween(100, easing = LinearEasing),
        label = "glassSearchHeaderMask",
    )
    val pillMaterialProgress = if (contentBackdrop != null && scrollMaterialThreshold.isSpecified) {
        val thresholdPx = with(LocalDensity.current) { scrollMaterialThreshold.toPx() }
        val hasOverlap by remember(thresholdPx) {
            derivedStateOf { currentScrollOffset() > thresholdPx }
        }
        animateFloatAsState(
            targetValue = if (expanded && hasOverlap) 1f else 0f,
            animationSpec = tween(450, easing = LinearEasing),
            label = "glassSearchPillMaterial",
        )
    } else {
        null
    }
    val pillShape = remember { GlassShape(22.dp) }
    val pillMaterial: GlassMaterial = GlassSearchOverlayDefaults.material()
    val pillStroke: EdgeStroke = GlassSearchOverlayDefaults.stroke()
    val pillShadow: GlassShadow = GlassSearchOverlayDefaults.shadow()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent {
                if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
                    onDismissRequest()
                    true
                } else {
                    false
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind { drawRect(colors.surface.copy(alpha = progress.value.coerceIn(0f, 1f))) }
                .clickable(interactionSource = null, indication = null) { keyboard?.hide() },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                    .background(colors.surface),
            ) {
                content(queryState.text.toString())
            }
            val baseBandHeight = GlassSearchOverlayDefaults.BarHeight +
                GlassSearchOverlayDefaults.VerticalPadding * 2 + GlassSearchOverlayDefaults.ProgressiveBlurOverhang
            val bandLayoutModifier = Modifier.layout { measurable, constraints ->
                val bandHeightPx = (topShiftPx + baseBandHeight.roundToPx())
                    .coerceIn(0, constraints.maxHeight)
                val placeable = measurable.measure(constraints.copy(minHeight = bandHeightPx, maxHeight = bandHeightPx))
                layout(placeable.width, bandHeightPx) { placeable.placeRelative(0, 0) }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(bandLayoutModifier)
                    .graphicsLayer { alpha = bandProgress }
                    .then(
                        if (contentBackdrop != null) {
                            val blendColors = remember(colors.surface) {
                                listOf(BlendColorEntry(colors.surface.copy(alpha = 0.3f)))
                            }
                            Modifier.progressiveTextureBlur(
                                backdrop = contentBackdrop,
                                shape = RectangleShape,
                                gradient = SearchOverlayProgressiveGradient,
                                blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                                colors = BlurDefaults.blurColors(blendColors = blendColors),
                                enabled = bandProgress > 0.001f,
                            )
                        } else {
                            Modifier.drawWithCache {
                                val insetFraction = (topShiftPx.toFloat() / size.height.coerceAtLeast(1f)).coerceIn(0f, 0.8f)
                                val fadeBrush = Brush.verticalGradient(
                                    0f to colors.surface,
                                    insetFraction to colors.surface,
                                    0.82f to colors.surface.copy(alpha = 0.85f),
                                    1f to Color.Transparent,
                                )
                                onDrawBehind { drawRect(fadeBrush) }
                            }
                        },
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = metrics.contentStart,
                        end = metrics.contentEnd,
                        top = metrics.topShift,
                    )
                    .padding(
                        horizontal = GlassSearchOverlayDefaults.HorizontalPadding,
                        vertical = GlassSearchOverlayDefaults.VerticalPadding,
                    )
                    .graphicsLayer { translationY = -topShiftPx * (1f - progress.value) },
            ) {
                SearchPill(
                    backdrop = contentBackdrop,
                    shape = pillShape,
                    material = pillMaterial,
                    stroke = pillStroke,
                    shadow = pillShadow,
                    fill = colors.surfaceContainerHigh,
                    strength = { if (blurActive) pillMaterialProgress?.value ?: 0f else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 52.dp * progress.value)
                        .height(GlassSearchOverlayDefaults.BarHeight),
                ) {
                    BasicTextField(
                        state = queryState,
                        enabled = expanded,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MiuixTheme.textStyles.body1.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { keyboard?.hide() },
                        modifier = Modifier.fillMaxSize().focusRequester(focusRequester),
                        decorator = { field ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 11.dp, end = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = SearchIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = colors.disabledOnSurface,
                                )
                                Box(Modifier.weight(1f)) {
                                    if (queryState.text.isEmpty()) {
                                        Text(
                                            label,
                                            color = colors.onSurfaceVariantActions,
                                            style = MiuixTheme.textStyles.body1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    field()
                                }
                                if (queryState.text.isNotEmpty()) {
                                    SearchClearButton(
                                        onClick = {
                                            queryState.clearText()
                                            focusRequester.requestFocus()
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        },
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .graphicsLayer {
                            val fraction = progress.value
                            translationX = 66.dp.toPx() * (1f - fraction) * if (direction == LayoutDirection.Ltr) 1f else -1f
                            scaleX = fraction
                            scaleY = fraction
                            alpha = cancelAlpha.value
                            val blur = 50f * (1f - cancelAlpha.value)
                            renderEffect = if (blurActive && blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                        },
                ) {
                    SearchPill(
                        backdrop = contentBackdrop,
                        shape = pillShape,
                        material = pillMaterial,
                        stroke = pillStroke,
                        shadow = pillShadow,
                        fill = colors.surfaceContainerHigh,
                        strength = { if (blurActive) pillMaterialProgress?.value ?: 0f else 0f },
                        modifier = Modifier.size(GlassSearchOverlayDefaults.BarHeight),
                    ) {
                        IconButton(
                            onClick = rememberHapticClick(onDismissRequest, expanded),
                            enabled = expanded,
                            modifier = Modifier.size(GlassSearchOverlayDefaults.BarHeight),
                        ) {
                            Icon(
                                SearchCloseIcon,
                                contentDescription = "退出搜索",
                                modifier = Modifier.size(28.dp),
                                tint = colors.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun SearchPill(
    backdrop: Backdrop?,
    shape: GlassShape,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    shadow: GlassShadow?,
    fill: Color,
    strength: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val currentStrength by rememberUpdatedState(strength)
    val strengthValue = currentStrength()
    val showGlass by remember {
        derivedStateOf { currentStrength() > 0.001f }
    }
    Box(
        modifier = modifier
            .glassShadow(shape, shadow, strengthValue)
            .background(fill, shape),
    ) {
        if (showGlass && backdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = currentStrength() }
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        }
        content()
    }
}
