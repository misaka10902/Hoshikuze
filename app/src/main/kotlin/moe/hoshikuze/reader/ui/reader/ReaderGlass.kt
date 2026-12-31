package moe.hoshikuze.reader.ui.reader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import moe.hoshikuze.reader.ui.components.AppSurface
import moe.hoshikuze.reader.ui.components.blockTouchesBelow
import moe.hoshikuze.reader.ui.theme.AppThemes
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal data class ReaderFloatingColors(val background: Color, val content: Color, val action: Color)
@Composable
internal fun ReaderFloatingSurface(
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    solidBorder: Boolean = false,
    content: @Composable (ReaderFloatingColors) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val colors = remember(scheme.background, scheme.onBackground, scheme.primary) {
        ReaderFloatingColors(
            background = scheme.background,
            content = AppThemes.readableOn(scheme.onBackground, scheme.background),
            action = AppThemes.readableOn(scheme.primary, scheme.background),
        )
    }
    AppSurface(
        cornerRadius = cornerRadius,
        modifier = modifier.blockTouchesBelow(),
        color = colors.background,
        contentColor = colors.content,
        borderColor = if (solidBorder) scheme.dividerLine else null,
    ) { content(colors) }
}
