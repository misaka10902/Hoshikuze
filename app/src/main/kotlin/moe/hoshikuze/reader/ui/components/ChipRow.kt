package moe.hoshikuze.reader.ui.components
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.squircle.squircleSurface
import moe.hoshikuze.reader.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun ChipRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    compact: Boolean = false,
    fontFamilies: List<FontFamily?>? = null,
    longClickActions: List<(() -> Unit)?>? = null,
    longClickLabel: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    bringSelectedIntoView: Boolean = false,
) {
    val selectedRequester = if (bringSelectedIntoView && !compact) remember { BringIntoViewRequester() } else null
    if (selectedRequester != null) {
        LaunchedEffect(selectedIndex) {
            withFrameNanos { }
            selectedRequester.bringIntoView()
        }
    }
    val chip: @Composable (Int) -> Unit = { i ->
        val interactionSource = remember { MutableInteractionSource() }
        val selected = i == selectedIndex
        val onLongClick = longClickActions?.getOrNull(i)
        val bring = if (selectedRequester != null && selected) {
            Modifier.bringIntoViewRequester(selectedRequester)
        } else Modifier
        ChipPill(
            selected = selected,
            label = options[i],
            compact = compact,
            interactionSource = interactionSource,
            fontFamily = fontFamilies?.getOrNull(i),
            modifier = bring.then(if (onLongClick == null) {
                Modifier.selectable(
                    selected = selected,
                    onClick = { onSelect(i) },
                    role = Role.RadioButton,
                    interactionSource = interactionSource,
                    indication = null,
                )
            } else {
                Modifier
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.RadioButton,
                        onLongClickLabel = longClickLabel,
                        onLongClick = onLongClick,
                        onClick = { onSelect(i) },
                    )
                    .semantics { this.selected = selected }
            }),
        )
    }
    val spacing = Arrangement.spacedBy(Dimens.chipSpacing)
    if (compact && bringSelectedIntoView) {
        val scroll = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
        LaunchedEffect(selectedIndex) {
            if (selectedIndex !in options.indices) return@LaunchedEffect
            withFrameNanos { }
            val layout = scroll.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
            if (item == null || item.offset < 0 || item.offset + item.size > layout.viewportEndOffset) {
                scroll.scrollToItem(selectedIndex)
            }
        }
        LazyRow(
            modifier = modifier.fillMaxWidth().selectableGroup(),
            state = scroll,
            contentPadding = contentPadding,
            horizontalArrangement = if (fontFamilies != null) Arrangement.SpaceBetween else spacing,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(options.size) { chip(it) }
            if (trailing != null) item { Row(content = trailing) }
        }
        return
    }
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding)
            .selectableGroup(),
        horizontalArrangement = spacing,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.indices.forEach { chip(it) }
        trailing?.invoke(this)
    }
}
@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    ChipPill(
        selected = selected,
        label = label,
        compact = false,
        interactionSource = interactionSource,
        modifier = modifier.appPopupAnchor().toggleable(
            value = selected,
            onValueChange = { onClick() },
            role = Role.Checkbox,
            interactionSource = interactionSource,
            indication = null,
        ),
    )
}
@Composable
private fun ChipPill(
    selected: Boolean,
    label: String,
    compact: Boolean,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
    fontFamily: FontFamily? = null,
) {
    val scheme = MiuixTheme.colorScheme
    val spec = AppTheme.motionScheme.defaultEffectsSpec<Color>()
    val container by animateColorAsState(
        when {
            selected -> scheme.tertiaryContainer
            compact -> Color.Transparent
            else -> scheme.secondaryVariant
        },
        spec,
        label = "chipContainer",
    )
    val content by animateColorAsState(
        when {
            selected -> scheme.onTertiaryContainer
            compact -> scheme.onSurfaceVariantSummary
            else -> scheme.onSecondaryVariant
        },
        spec,
        label = "chipContent",
    )
    Box(
        modifier.defaultMinSize(minWidth = if (compact) Dimens.touchTarget else 0.dp, minHeight = Dimens.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .heightIn(min = Dimens.chipHeight)
                .squircleSurface(container, Dimens.chipHeight / 2)
                .indication(interactionSource, LocalIndication.current)
                .padding(horizontal = if (compact) Dimens.gapS else Dimens.gapM),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MiuixTheme.textStyles.body2,
                color = content,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                fontFamily = fontFamily,
                maxLines = 1,
            )
        }
    }
}
