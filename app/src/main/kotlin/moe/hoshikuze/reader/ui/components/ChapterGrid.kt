package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal const val CHAPTER_GRID_COLUMNS = 2
private val ChapterTileHeight = 44.dp
private val ChapterTileRadius = RoundedCornerShape(14.dp)
@Composable
internal fun <T> ChapterGridRow(
    items: List<T>,
    title: (T) -> String,
    onClick: (T) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = CHAPTER_GRID_COLUMNS,
    enabled: (T) -> Boolean = { true },
    highlighted: (T) -> Boolean = { false },
    downloaded: (T) -> Boolean = { false },
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        items.forEach { item ->
            ChapterGridTile(
                title = title(item),
                enabled = enabled(item),
                highlighted = highlighted(item),
                downloaded = downloaded(item),
                onClick = { onClick(item) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
    }
}
@Composable
internal fun ChapterGridTile(
    title: String,
    enabled: Boolean,
    highlighted: Boolean,
    downloaded: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = remember { MutableInteractionSource() }
    val scheme = MiuixTheme.colorScheme
    val container = when {
        downloaded -> scheme.tertiaryContainer
        highlighted -> scheme.primary
        else -> settingsCardColor()
    }
    val contentColor = when {
        downloaded -> scheme.onTertiaryContainer
        highlighted -> scheme.onPrimary
        else -> scheme.onSurface
    }
    Box(
        modifier
            .height(ChapterTileHeight)
            .alpha(if (enabled) 1f else 0.38f)
            .sinkOnPress(press)
            .clip(ChapterTileRadius)
            .background(container)
            .clickable(
                enabled = enabled,
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            style = MiuixTheme.textStyles.body2,
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
