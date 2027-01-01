package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.theme.AppThemes
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    topPadding: Dp? = null,
) {
    val settingsLayout = LocalSettingsLayout.current
    val start = if (settingsLayout) Dimens.settingsTitleStart else cardMargin() + Dimens.listHorizontal
    if (trailing == null) {
        SmallTitle(
            text = text,
            modifier = modifier,
            insideMargin = PaddingValues(
                start = start,
                end = start,
                top = topPadding ?: if (settingsLayout) Dimens.settingsTitleVertical else Dimens.sectionHeaderTop,
                bottom = if (settingsLayout) Dimens.settingsTitleVertical else Dimens.gapS,
            ),
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                top = if (settingsLayout) 0.dp else (topPadding ?: Dimens.gapS),
                end = (start - 16.dp).coerceAtLeast(0.dp),
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallTitle(
            text = text,
            modifier = Modifier.weight(1f),
            insideMargin = if (settingsLayout) {
                PaddingValues(
                    start = start,
                    end = Dimens.gapS,
                    top = topPadding ?: Dimens.settingsTitleVertical,
                    bottom = Dimens.settingsTitleVertical,
                )
            } else {
                PaddingValues(start = start, end = Dimens.gapS)
            },
        )
        trailing()
    }
}
enum class SettingGroupPosition {
    Alone,
    First,
    Middle,
    Last,
}
internal fun settingGroupItemCorners(position: SettingGroupPosition): SquircleCorners {
    val r = AppShapes.radiusLarge
    return when (position) {
        SettingGroupPosition.Alone -> SquircleCorners.all(r)
        SettingGroupPosition.First -> SquircleCorners(topStart = r, topEnd = r, bottomEnd = 0.dp, bottomStart = 0.dp)
        SettingGroupPosition.Middle -> SquircleCorners.Square
        SettingGroupPosition.Last -> SquircleCorners(topStart = 0.dp, topEnd = 0.dp, bottomEnd = r, bottomStart = r)
    }
}
@Composable
fun settingsPageColor(): Color = MiuixTheme.colorScheme.surface
@Immutable
class CardLayer(val color: Color, val margin: Dp)
internal val LocalCardLayer = staticCompositionLocalOf<CardLayer?> { null }
@Composable
@ReadOnlyComposable
fun settingsCardColor(): Color = LocalCardLayer.current?.color ?: MiuixTheme.colorScheme.surfaceContainer
internal fun cardAccentColor(primary: Color, card: Color): Color =
    AppThemes.readableOn(primary, card)
internal val LocalSettingsLayout = staticCompositionLocalOf { false }
@Composable
internal fun SettingsSectionSpacer() = Spacer(Modifier.height(Dimens.settingsSectionGap))
@Composable
@ReadOnlyComposable
fun cardMargin(): Dp = when {
    LocalSettingsLayout.current -> Dimens.settingsCardMargin
    else -> LocalCardLayer.current?.margin ?: Dimens.listHorizontal
}
@Composable
fun SettingGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = cardMargin())
            .padding(vertical = if (LocalSettingsLayout.current) 0.dp else Dimens.gapS),
        content = content,
    )
}
@Composable
internal fun SettingCard(
    modifier: Modifier = Modifier.fillMaxWidth(),
    color: Color = settingsCardColor(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        cornerRadius = AppShapes.radiusLarge,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = color),
        content = content,
    )
}
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    position: SettingGroupPosition? = null,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val chrome = if (position != null) Modifier else Modifier.standaloneRowCard()
    val startAction: (@Composable () -> Unit)? = icon?.let { { SettingIcon(it) } }
    val summary = subtitle?.takeIf { it.isNotBlank() }
    val valueText = value?.takeIf { it.isNotBlank() }
    val endActions: (@Composable RowScope.() -> Unit)? = when {
        trailing != null -> { { trailing() } }
        valueText != null -> {
            { RowValue(valueText) }
        }
        else -> null
    }
    if (onClick != null && trailing == null && !destructive) {
        ArrowPreference(
            title = title,
            modifier = chrome.semantics { role = Role.Button },
            summary = summary,
            startAction = startAction,
            endActions = endActions ?: {},
            onClick = onClick,
            enabled = enabled,
        )
    } else {
        BasicComponent(
            modifier = chrome,
            title = title,
            titleColor = if (destructive) {
                BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error)
            } else {
                BasicComponentDefaults.titleColor()
            },
            summary = summary,
            startAction = startAction,
            endActions = endActions,
            onClick = onClick,
            role = if (onClick != null) Role.Button else null,
            enabled = enabled,
        )
    }
}
@Composable
fun SpinnerSettingRow(
    title: String,
    options: List<PickerOption>,
    selectedId: String?,
    onSelect: (PickerOption) -> Unit,
    position: SettingGroupPosition? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    enablePopupBackdrop: Boolean = true,
    checkedIds: Set<String>? = null,
    valuePreview: (@Composable () -> Unit)? = null,
) {
    val currentOnSelect by rememberUpdatedState(onSelect)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val popupAnchor = rememberGlassPopupAnchor()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val haptic = LocalHapticFeedback.current
    val actualEnabled = enabled && options.isNotEmpty()
    val scheme = MiuixTheme.colorScheme
    val actionColor = when {
        !actualEnabled -> scheme.disabledOnSecondaryVariant
        pressed || focused || expanded -> cardAccentColor(scheme.primary, settingsCardColor())
        else -> scheme.onSurfaceVariantActions
    }
    val currentLabel = if (checkedIds == null) options.firstOrNull { it.id == selectedId }?.label
        else "已选 ${checkedIds.size} 项"
    val chrome = if (position != null) Modifier else Modifier.standaloneRowCard()
    BasicComponent(
        modifier = chrome.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = actualEnabled,
            role = Role.DropdownList,
        ) {
            expanded = !expanded
            if (expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        },
        title = title,
        summary = subtitle?.takeIf { it.isNotBlank() },
        startAction = icon?.let { { SettingIcon(it) } },
        endActions = {
            Row(
                Modifier.glassPopupAnchorValue(popupAnchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (valuePreview != null) valuePreview()
                if (!currentLabel.isNullOrBlank()) {
                    Text(
                        currentLabel,
                        modifier = Modifier
                            .padding(end = Dimens.gapS)
                            .weight(1f, fill = false),
                        style = MiuixTheme.textStyles.body2,
                        color = actionColor,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
            if (options.isNotEmpty()) {
                GlassDropdownPopup(
                    show = expanded,
                    multiSelect = checkedIds != null,
                    items = options.map { opt ->
                        DropdownItem(
                            text = opt.label,
                            summary = opt.subtitle?.takeIf { it.isNotBlank() },
                            selected = checkedIds?.contains(opt.id) ?: (opt.id == selectedId),
                            enabled = opt.enabled && !(checkedIds?.size == 1 && opt.id in checkedIds),
                            onClick = { currentOnSelect(opt) },
                        )
                    },
                    onDismissRequest = { expanded = false },
                    anchor = popupAnchor,
                    enableWindowBackdrop = enablePopupBackdrop,
                )
            }
        },
        enabled = actualEnabled,
    )
}
data class PickerOption(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val enabled: Boolean = true,
)
@Composable
private fun RowValue(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
@Composable
private fun Modifier.standaloneRowCard(): Modifier = this
    .then(ContentListDefaults.rowChrome())
    .squircleSurface(settingsCardColor(), ContentListDefaults.Corners)
@Composable
fun SettingBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.listHorizontal, vertical = Dimens.gapM),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
        content = content,
    )
}
@Composable
fun SettingFootnote(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    SettingFootnote(AnnotatedString(text), modifier, color)
}
@Composable
fun SettingFootnote(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = color,
        modifier = modifier.padding(horizontal = cardMargin() + Dimens.listHorizontal, vertical = Dimens.gapXS),
    )
}
@Composable
private fun SettingIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.size(Dimens.iconMd),
        tint = MiuixTheme.colorScheme.onSurface,
    )
}
@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    position: SettingGroupPosition? = null,
    icon: ImageVector? = null,
) {
    val chrome = if (position != null) Modifier else Modifier.standaloneRowCard()
    BasicComponent(
        modifier = chrome.semantics { toggleableState = ToggleableState(checked) },
        title = title,
        summary = subtitle?.takeIf { it.isNotBlank() },
        startAction = icon?.let { { SettingIcon(it) } },
        endActions = {
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = null,
            )
        },
        onClick = { onCheckedChange(!checked) },
        role = Role.Switch,
        enabled = enabled,
    )
}
@Composable
fun Modifier.groupedCardItem(index: Int, count: Int): Modifier = this
    .padding(horizontal = cardMargin())
    .squircleSurface(settingsCardColor(), settingGroupItemCorners(groupPosition(index, count)))
fun groupPosition(index: Int, count: Int): SettingGroupPosition = when {
    count <= 1 -> SettingGroupPosition.Alone
    index == 0 -> SettingGroupPosition.First
    index == count - 1 -> SettingGroupPosition.Last
    else -> SettingGroupPosition.Middle
}
