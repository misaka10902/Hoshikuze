package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
object ContentListDefaults {
    val ListSpacing = Dimens.gapXS
    fun rowChrome(): Modifier = Modifier
        .padding(horizontal = Dimens.listHorizontal)
        .padding(vertical = ListSpacing / 2)
    val Corners: SquircleCorners = SquircleCorners.all(AppShapes.radiusLarge)
    @Composable
    @ReadOnlyComposable
    fun colors(
        containerColor: Color = Color.Transparent,
        selectedContainerColor: Color = MiuixTheme.colorScheme.tertiaryContainer,
    ): ContentListColors {
        val scheme = MiuixTheme.colorScheme
        return ContentListColors(
            containerColor = containerColor,
            selectedContainerColor = selectedContainerColor,
            contentColor = scheme.onSurfaceContainer,
            selectedContentColor = scheme.onTertiaryContainer,
            supportingColor = scheme.onSurfaceVariantSummary,
            selectedSupportingColor = scheme.onTertiaryContainer,
        )
    }
    @Composable
    @ReadOnlyComposable
    fun plainColors(containerColor: Color = Color.Transparent): ContentListColors {
        val scheme = MiuixTheme.colorScheme
        return ContentListColors(
            containerColor = containerColor,
            selectedContainerColor = containerColor,
            contentColor = scheme.onSurfaceContainer,
            selectedContentColor = scheme.onSurfaceContainer,
            supportingColor = scheme.onSurfaceVariantSummary,
            selectedSupportingColor = scheme.onSurfaceVariantSummary,
        )
    }
    val titleStyle: TextStyle
        @Composable @ReadOnlyComposable
        get() = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium)
    val supportingStyle: TextStyle
        @Composable @ReadOnlyComposable
        get() = MiuixTheme.textStyles.body2
    val overlineStyle: TextStyle
        @Composable @ReadOnlyComposable
        get() = MiuixTheme.textStyles.footnote1
    val DefaultPadding: PaddingValues = PaddingValues(
        horizontal = Dimens.listHorizontal,
        vertical = Dimens.gapL,
    )
    val MediaPadding: PaddingValues = PaddingValues(
        horizontal = Dimens.listHorizontal,
        vertical = Dimens.gapS,
    )
    val CompactPadding: PaddingValues = PaddingValues(
        horizontal = Dimens.listHorizontal,
        vertical = Dimens.gapM,
    )
}
@Immutable
class ContentListColors(
    val containerColor: Color,
    val selectedContainerColor: Color,
    val contentColor: Color,
    val selectedContentColor: Color,
    val supportingColor: Color,
    val selectedSupportingColor: Color,
)
@Composable
fun ContentListItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = ContentListDefaults.DefaultPadding,
    colors: ContentListColors = ContentListDefaults.colors(),
    corners: SquircleCorners = SquircleCorners.Square,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    ListRow(
        interaction = Modifier.rowClick(
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick,
            interactionSource = interactionSource,
        ),
        modifier = modifier,
        selected = false,
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        contentPadding = contentPadding,
        colors = colors,
        corners = corners,
        content = content,
    )
}
@Composable
fun ContentListItem(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = ContentListDefaults.DefaultPadding,
    colors: ContentListColors = ContentListDefaults.colors(),
    corners: SquircleCorners = SquircleCorners.Square,
    minHeight: Dp = Dimens.listItemMinHeight,
    content: @Composable () -> Unit,
) {
    ListRow(
        interaction = Modifier
            .semantics { this.selected = selected }
            .rowClick(
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
                onLongClick = onLongClick,
                interactionSource = null,
            ),
        modifier = modifier,
        selected = selected,
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        contentPadding = contentPadding,
        colors = colors,
        corners = corners,
        minHeight = minHeight,
        content = content,
    )
}
@Composable
fun ContentListItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = ContentListDefaults.DefaultPadding,
    colors: ContentListColors = ContentListDefaults.colors(),
    corners: SquircleCorners = SquircleCorners.Square,
    interactionSource: MutableInteractionSource? = null,
    role: Role = Role.Checkbox,
    content: @Composable () -> Unit,
) {
    ListRow(
        interaction = Modifier
            .semantics { toggleableState = ToggleableState(checked) }
            .rowClick(
                enabled = enabled,
                role = role,
                onClick = { onCheckedChange(!checked) },
                onLongClick = onLongClick,
                interactionSource = interactionSource,
            ),
        modifier = modifier,
        selected = checked,
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        contentPadding = contentPadding,
        colors = colors,
        corners = corners,
        content = content,
    )
}
@Composable
fun ContentListItem(
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    overlineContent: (@Composable () -> Unit)? = null,
    supportingContent: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = ContentListDefaults.DefaultPadding,
    colors: ContentListColors = ContentListDefaults.colors(),
    corners: SquircleCorners = SquircleCorners.Square,
    content: @Composable () -> Unit,
) {
    ListRow(
        interaction = Modifier.semantics(mergeDescendants = true) {},
        modifier = modifier,
        selected = false,
        enabled = true,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        contentPadding = contentPadding,
        colors = colors,
        corners = corners,
        content = content,
    )
}
@Composable
fun ChapterListItem(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    read: Boolean = false,
    highlight: String? = null,
    titleIndent: Dp = 0.dp,
    trailingContent: (@Composable () -> Unit)? = null,
    readerTocStyle: Boolean = false,
    detailTocStyle: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val compactToc = readerTocStyle || detailTocStyle
    val dimmed = read && !selected
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    val summary = if (selected && !compactToc) scheme.onTertiaryContainer else scheme.onSurfaceVariantSummary
    val accent = cardAccentColor(scheme.primary, settingsCardColor())
    val titleColor = when {
        dimmed -> scheme.onSurfaceVariantSummary
        selected && compactToc -> accent.copy(alpha = accent.alpha * alpha)
        selected -> scheme.onTertiaryContainer.copy(alpha = scheme.onTertiaryContainer.alpha * alpha)
        else -> scheme.onSurfaceContainer.copy(alpha = scheme.onSurfaceContainer.alpha * alpha)
    }
    val weight = if (compactToc || selected) FontWeight.Medium else FontWeight.Normal
    val styles = MiuixTheme.textStyles
    val titleStyle = if (compactToc) ContentListDefaults.titleStyle else styles.body2
    val selectionBar = when {
        selected && detailTocStyle -> scheme.primary.copy(alpha = 0.10f)
            .compositeOver(scheme.onSurface.copy(alpha = 0.06f))
        selected && !compactToc -> scheme.tertiaryContainer
        else -> null
    }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (selectionBar != null) Modifier.selectionBlock(selectionBar) else Modifier)
            .semantics {
                this.selected = selected
                if (dimmed) stateDescription = "已读"
            }
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = if (compactToc) Dimens.listItemMinHeight else Dimens.touchTarget)
            .padding(if (compactToc) ContentListDefaults.DefaultPadding else ContentListDefaults.CompactPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val titleModifier = Modifier.weight(1f)
            .then(if (titleIndent == 0.dp) Modifier else Modifier.padding(start = titleIndent))
        if (highlight.isNullOrBlank()) {
            Text(
                title, titleModifier, color = titleColor, style = titleStyle, fontWeight = weight,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else {
            val text = remember(title, highlight, scheme.primary) { highlightMatches(title, highlight, scheme.primary) }
            Text(
                text, titleModifier, color = titleColor, style = titleStyle, fontWeight = weight,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        val showReadingLabel = selected && (!compactToc || detailTocStyle)
        if (showReadingLabel || trailingContent != null) {
            val color = summary.copy(alpha = summary.alpha * alpha)
            Box(Modifier.padding(start = Dimens.gapL), contentAlignment = Alignment.CenterEnd) {
                if (showReadingLabel) {
                    Text(
                        "在读",
                        color = color,
                        style = if (detailTocStyle) styles.body2 else styles.footnote1,
                        fontWeight = if (detailTocStyle) FontWeight.Normal else FontWeight.Medium,
                    )
                } else if (trailingContent != null) {
                    CompositionLocalProvider(LocalContentColor provides color, content = trailingContent)
                }
            }
        }
    }
}
internal fun highlightMatches(text: String, query: String?, color: Color): AnnotatedString {
    val q = query?.trim().orEmpty()
    if (q.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var from = 0
        while (true) {
            val at = text.indexOf(q, from, ignoreCase = true)
            if (at < 0) break
            addStyle(SpanStyle(color = color, fontWeight = FontWeight.Medium), at, at + q.length)
            from = at + q.length
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.rowClick(
    enabled: Boolean,
    role: Role,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource?,
): Modifier {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    return combinedClickable(
        interactionSource = source,
        indication = LocalIndication.current,
        enabled = enabled,
        role = role,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}
@Composable
private fun ListRow(
    interaction: Modifier,
    modifier: Modifier,
    selected: Boolean,
    enabled: Boolean,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
    overlineContent: (@Composable () -> Unit)?,
    supportingContent: (@Composable () -> Unit)?,
    contentPadding: PaddingValues,
    colors: ContentListColors,
    corners: SquircleCorners,
    content: @Composable () -> Unit,
    minHeight: Dp = Dimens.listItemMinHeight,
) {
    val tinted = selected && colors.selectedContainerColor != colors.containerColor
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    val main = (if (selected) colors.selectedContentColor else colors.contentColor).let { it.copy(alpha = it.alpha * alpha) }
    val support = (if (selected) colors.selectedSupportingColor else colors.supportingColor).let { it.copy(alpha = it.alpha * alpha) }
    Row(
        modifier
            .fillMaxWidth()
            .squircleSurface(colors.containerColor, corners)
            .then(if (tinted) Modifier.selectionBlock(colors.selectedContainerColor) else Modifier)
            .then(interaction)
            .heightIn(min = minHeight)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingContent != null) {
            Box(Modifier.padding(end = Dimens.gapL), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides main, content = leadingContent)
            }
        }
        Column(Modifier.weight(1f)) {
            if (overlineContent != null) {
                CompositionLocalProvider(LocalContentColor provides support, content = overlineContent)
            }
            CompositionLocalProvider(LocalContentColor provides main, content = content)
            if (supportingContent != null) {
                CompositionLocalProvider(LocalContentColor provides support, content = supportingContent)
            }
        }
        if (trailingContent != null) {
            Box(Modifier.padding(start = Dimens.gapL), contentAlignment = Alignment.CenterEnd) {
                CompositionLocalProvider(LocalContentColor provides support, content = trailingContent)
            }
        }
    }
}
private const val DISABLED_ALPHA = 0.38f
private fun Modifier.selectionBlock(color: Color): Modifier = drawWithCache {
    val inset = SelectionInset.toPx()
    val block = Size(
        (size.width - inset * 2).coerceAtLeast(0f),
        (size.height - inset * 2).coerceAtLeast(0f),
    )
    val outline = squircleShape(SelectionRadius).createOutline(block, layoutDirection, this)
    onDrawBehind { translate(inset, inset) { drawOutline(outline, color) } }
}
private val SelectionInset = Dimens.gapXS
private val SelectionRadius = AppShapes.radiusLarge - SelectionInset
