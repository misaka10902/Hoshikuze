package moe.hoshikuze.reader.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
private const val ACTION_BAR_OFFSET_DP = 15f
private val ActionBarFadeSpec = tween<Float>(150)
private val ActionBarSlideSpec = GlassMotion.springOf<Float>(0.82f, 0.3f)
@Composable
internal fun SelectionBarLayer(
    bar: List<SelectionAction>?,
    backdrop: Backdrop?,
    enterDelayMillis: Long,
) {
    var cache by remember { mutableStateOf<List<SelectionAction>?>(null) }
    LaunchedEffect(bar) {
        if (bar != null) cache = bar
    }
    val snapshot = bar ?: cache
    val currentActions by rememberUpdatedState(snapshot)
    SelectionActionBar(
        actions = snapshot.orEmpty(),
        onAction = { index -> currentActions?.getOrNull(index)?.takeIf { it.enabled }?.onClick?.invoke() },
        backdrop = backdrop,
        visible = bar != null && snapshot != null,
        enterDelayMillis = enterDelayMillis,
    )
}
@Composable
internal fun SelectionActionBar(
    actions: List<SelectionAction>,
    onAction: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    enterDelayMillis: Long = 0L,
) {
    if (actions.isEmpty()) return
    val presented = remember { MutableTransitionState(visible && enterDelayMillis == 0L) }
    LaunchedEffect(visible, enterDelayMillis) {
        if (visible && presented.isIdle && !presented.currentState) delay(enterDelayMillis)
        presented.targetState = visible
    }
    AnimatedVisibility(
        visibleState = presented,
        modifier = modifier,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
    ) {
        val opacity by transition.animateFloat(
            transitionSpec = { ActionBarFadeSpec },
            label = "actionBarOpacity",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        val offset by transition.animateFloat(
            transitionSpec = { ActionBarSlideSpec },
            label = "actionBarOffset",
        ) { if (it == EnterExitState.Visible) 0f else ACTION_BAR_OFFSET_DP }
        if (!visible && opacity <= 0f) return@AnimatedVisibility
        val density = LocalDensity.current
        val labelSize = with(density) {
            if (fontScale >= 1.6f) GlassNavigationBarDefaults.LargeLabelSize.toSp()
            else GlassNavigationBarDefaults.LabelSize.toSp()
        }
        val shape = GlassNavigationBarDefaults.shape()
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = GlassNavigationBarDefaults.maxWidth(actions.size))
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = opacity
                        translationY = offset.dp.toPx()
                        val blur = ((1f - opacity) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                    }
                    .glassPanel(
                        backdrop = backdrop,
                        shape = shape,
                        style = GlassDefaults.Style,
                        alpha = 1f,
                        material = GlassNavigationBarDefaults.material(),
                        stroke = GlassNavigationBarDefaults.stroke(),
                        shadow = GlassShadows.Float,
                        shading = false,
                        fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                            Modifier.background(MiuixTheme.colorScheme.surfaceContainer)
                        } else {
                            null
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GlassNavigationBarDefaults.ContentPaddingHorizontal - GlassNavigationBarDefaults.IndicatorOverhang),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEachIndexed { index, action ->
                        key(index, action.label) {
                            SelectionActionItem(
                                action = action,
                                labelSize = labelSize,
                                visible = visible,
                                onClick = { onAction(index) },
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun RowScope.SelectionActionItem(
    action: SelectionAction,
    labelSize: androidx.compose.ui.unit.TextUnit,
    visible: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed && action.enabled) GlassNavigationBarDefaults.PressedAlpha else 1f,
        animationSpec = ActionBarSlideSpec,
        label = "selectionActionPress",
    )
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (pressed && action.enabled) 1f else 0f,
        animationSpec = ActionBarFadeSpec,
        label = "selectionActionIndicator",
    )
    val scheme = MiuixTheme.colorScheme
    val tint = if (action.enabled) scheme.onBackground else scheme.disabledOnSurface
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = GlassNavigationBarDefaults.Height)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = visible && action.enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = action.label
                if (!action.enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = GlassNavigationBarDefaults.IndicatorPaddingVertical)
                .graphicsLayer { alpha = indicatorAlpha }
                .squircleSurface(
                    GlassNavigationBarDefaults.indicatorPressedColor(),
                    SquircleCorners.all(GlassNavigationBarDefaults.Height / 2),
                ),
        )
        Column(
            modifier = Modifier
                .graphicsLayer { alpha = pressAlpha }
                .padding(
                    horizontal = GlassNavigationBarDefaults.IndicatorOverhang,
                    vertical = GlassNavigationBarDefaults.ContentPaddingVertical,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GlassNavigationBarDefaults.LabelSpacing),
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                modifier = Modifier.size(GlassNavigationBarDefaults.IconSize),
                tint = tint,
            )
            Text(
                text = action.label,
                color = tint,
                style = MiuixTheme.textStyles.footnote2.copy(fontSize = labelSize),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
