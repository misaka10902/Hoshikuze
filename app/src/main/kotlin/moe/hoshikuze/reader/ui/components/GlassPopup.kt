package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup as MiuixGlassDropdownPopup
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils
@Stable
internal class AppPopupAnchorScope(
    val anchor: GlassPopupAnchor,
) {
    var anchorContent: (@Composable () -> Unit)? by mutableStateOf(null)
}
internal val LocalAppPopupAnchor = compositionLocalOf<AppPopupAnchorScope?> { null }
@Composable
internal fun Modifier.appPopupAnchor(): Modifier {
    val scope = LocalAppPopupAnchor.current ?: return this
    return this.glassPopupAnchor(
        anchor = scope.anchor,
        cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
    )
}
@Composable
fun AppPopupAnchorBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val anchor = rememberGlassPopupAnchor()
    val scope = remember(anchor) { AppPopupAnchorScope(anchor) }
    CompositionLocalProvider(LocalAppPopupAnchor provides scope) {
        Box(modifier, content = content)
    }
}
@Composable
internal fun GlassDropdownPopup(
    show: Boolean,
    items: List<DropdownItem>,
    onDismissRequest: () -> Unit,
    enableWindowBackdrop: Boolean = true,
    anchor: GlassPopupAnchor? = null,
    anchorContent: (@Composable () -> Unit)? = null,
    icons: List<ImageVector?> = emptyList(),
    multiSelect: Boolean = false,
    onDismissFinished: () -> Unit = {},
) {
    val mounted = remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val latestDismissFinished by rememberUpdatedState(onDismissFinished)
    LaunchedEffect(show) {
        if (show) {
            mounted.value = true
        } else if (mounted.value) {
            delay(EXIT_SETTLE_MS)
            mounted.value = false
            latestDismissFinished()
        }
    }
    val tracking = show || mounted.value
    Box(
        Modifier.then(
            if (tracking) {
                Modifier.onGloballyPositioned { coords ->
                    val parent = coords.parentLayoutCoordinates ?: coords
                    val bounds = parent.boundsInWindow()
                    if (bounds != anchorBounds) anchorBounds = bounds
                }
            } else {
                Modifier
            },
        ),
    )
    if (!mounted.value) return
    val latestItems by rememberUpdatedState(items)
    val latestDismissRequest by rememberUpdatedState(onDismissRequest)
    val latestAnchorContent by rememberUpdatedState(anchorContent)
    val latestIcons by rememberUpdatedState(icons)
    val haptic = LocalHapticFeedback.current
    val backdrop = currentOverlayBackdrop().takeIf { enableWindowBackdrop }
    val anchorScope = LocalAppPopupAnchor.current
    val effectiveAnchor = anchor ?: anchorScope?.anchor
    val rows: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Column(
            Modifier
                .heightIn(max = POPUP_MAX_HEIGHT)
                .verticalScroll(rememberScrollState()),
        ) {
            latestItems.forEachIndexed { index, item ->
                if (multiSelect) {
                    Row(
                        Modifier.width(208.dp).heightIn(min = 48.dp)
                            .toggleable(item.selected, enabled = item.enabled, role = Role.Checkbox) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                item.onClick?.invoke()
                            }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val colors = MiuixTheme.colorScheme
                        val available = item.enabled || item.selected
                        Column(Modifier.weight(1f).padding(end = 8.dp, top = 6.dp, bottom = 6.dp)) {
                            Text(
                                item.text,
                                color = if (available) colors.onSurface else colors.onSurfaceVariantSummary,
                            )
                            item.summary?.let {
                                Text(it, style = MiuixTheme.textStyles.footnote1, color = colors.onSurfaceVariantSummary)
                            }
                        }
                        Checkbox(state = ToggleableState(item.selected), onClick = null, enabled = available)
                    }
                } else GlassPopupItem(
                    text = item.text,
                    icon = latestIcons.getOrNull(index),
                    summary = item.summary,
                    enabled = item.enabled,
                    selected = item.selected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        item.onClick?.invoke()
                        latestDismissRequest()
                    },
                )
            }
        }
    }
    MiuixPopupUtils.PopupLayout(
        visible = mounted,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        enableWindowDim = false,
        enableBackHandler = false,
        renderInRootScaffold = false,
    ) {
        Box(Modifier.fillMaxSize()) {
            var presented by remember { mutableStateOf(false) }
            LaunchedEffect(show) { presented = show }
            val anchorCopy = latestAnchorContent
            if (effectiveAnchor != null && anchorCopy != null) {
                GlassTransformPopup(
                    show = presented,
                    onDismissRequest = { latestDismissRequest() },
                    anchor = effectiveAnchor,
                    backdrop = backdrop,
                    anchorContent = anchorCopy,
                    sizing = popupSizing,
                    content = rows,
                )
            } else {
                MiuixGlassDropdownPopup(
                    show = presented,
                    onDismissRequest = { latestDismissRequest() },
                    anchorBounds = anchorBounds,
                    backdrop = backdrop,
                    anchor = effectiveAnchor,
                    sizing = popupSizing,
                    content = rows,
                )
            }
        }
    }
}
private const val EXIT_SETTLE_MS = 420L
private val POPUP_MAX_HEIGHT = 44.dp * 5 + 16.dp
private val popupSizing = GlassPopupSizing(maxHeight = POPUP_MAX_HEIGHT)
