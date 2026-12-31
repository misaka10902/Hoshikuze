package moe.hoshikuze.reader.ui.components
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
@Composable
internal fun FloatingGlassBar(
    visible: Boolean,
    onHeightChange: ((Dp) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalBarBackdrop.current
    AnimatedVisibility(visible = visible, enter = bottomBarEnter(), exit = bottomBarExit()) {
        GlassFloatingToolbar(
            modifier = Modifier
                .onFloatingToolbarHeightChanged(onHeightChange)
                .blockTouchesBelow(),
            backdrop = backdrop,
            content = content,
        )
    }
}
@Composable
internal fun Modifier.onFloatingToolbarHeightChanged(onHeightChange: ((Dp) -> Unit)?): Modifier {
    if (onHeightChange == null) return this
    val density = LocalDensity.current
    return onSizeChanged { size ->
        onHeightChange(if (size.height == 0) 0.dp else with(density) { size.height.toDp() } + TOOLBAR_LIFT)
    }
}
private val TOOLBAR_LIFT = Dimens.gapXS
