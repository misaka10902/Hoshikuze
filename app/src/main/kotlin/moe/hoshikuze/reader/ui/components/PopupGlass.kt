package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
internal val LocalOverlayBackdrop = compositionLocalOf<LayerBackdrop?> { null }
internal val LocalOverlayPageColor = compositionLocalOf { Color.Unspecified }
@Stable
internal class OverlayBackdropRegistry {
    var backdrop: LayerBackdrop? by mutableStateOf(null)
    var pageColor: Color by mutableStateOf(Color.Unspecified)
}
internal val LocalOverlayBackdropRegistry = staticCompositionLocalOf<OverlayBackdropRegistry?> { null }
internal val LocalOverlayBackdropActive = compositionLocalOf { true }
@Composable
internal fun ScreenOverlayHost(content: @Composable () -> Unit) {
    val registry = remember { OverlayBackdropRegistry() }
    CompositionLocalProvider(LocalOverlayBackdropRegistry provides registry) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
        ) { _ ->
            content()
        }
    }
}
@Composable
internal fun currentOverlayBackdrop(): LayerBackdrop? =
    LocalOverlayBackdrop.current ?: LocalOverlayBackdropRegistry.current?.backdrop
