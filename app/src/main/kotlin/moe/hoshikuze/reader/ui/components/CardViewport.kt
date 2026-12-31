package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.squircle.squircleClip
@Composable
fun CardViewport(
    modifier: Modifier = Modifier,
    clipBottom: Boolean = false,
    content: @Composable () -> Unit,
) {
    val radius = AppShapes.radiusLarge
    val bottomRadius = if (clipBottom) radius else 0.dp
    val color = settingsCardColor()
    val inner = remember(color) { CardLayer(color = color, margin = 0.dp) }
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = cardMargin())
            .squircleClip(topStart = radius, topEnd = radius, bottomEnd = bottomRadius, bottomStart = bottomRadius),
    ) {
        CompositionLocalProvider(LocalCardLayer provides inner, content = content)
    }
}
