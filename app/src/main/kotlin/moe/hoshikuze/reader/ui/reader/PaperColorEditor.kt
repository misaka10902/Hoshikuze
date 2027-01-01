package moe.hoshikuze.reader.ui.reader
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.LocalDialogConfirm
import moe.hoshikuze.reader.ui.components.rememberSyncedTextFieldState
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdrop
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdropRegistry
import moe.hoshikuze.reader.ui.components.currentOverlayBackdrop
import moe.hoshikuze.reader.ui.components.AppSurface
import moe.hoshikuze.reader.ui.components.appTabRowWidth
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.SectionActionButton
import moe.hoshikuze.reader.ui.components.LocalDialogConfirm
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.theme.AppThemes
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun PaperColorEditor(theme: ReaderTheme, onChange: (ReaderTheme) -> Unit) {
    var editing by remember(theme.id) { mutableStateOf(false) }
    SectionActionButton("调整配色", onClick = { editing = true })
    if (editing) {
        PaperColorDialog(
            theme = theme,
            onDismiss = { editing = false },
            onApply = { background, text ->
                editing = false
                if (background != theme.background || text != theme.textColor) {
                    onChange(theme.basePaperPreset?.withPaperColors(background, text) ?: ReaderTheme.custom(background, text))
                }
            },
        )
    }
}
private enum class PaperColorTarget(val label: String) {
    Background("背景色"),
    Text("文字颜色"),
}
internal class PaperColorDraft(initial: Long) {
    var input by mutableStateOf(paperColorHex(initial))
        private set
    val palette = mutableStateOf(PaperPaletteColor.from(initial))
    val color: Long? get() = parsePaperColor(input)
    fun updateInput(value: String) {
        input = value
        color?.let { palette.value = PaperPaletteColor.from(it, palette.value.hue) }
    }
    fun pick(value: PaperPaletteColor) {
        palette.value = value
        input = paperColorHex(value.argb())
    }
}
@Composable
private fun PaperColorDialog(
    theme: ReaderTheme,
    onDismiss: () -> Unit,
    onApply: (background: Long, text: Long) -> Unit,
) {
    val backgroundDraft = remember { PaperColorDraft(theme.background) }
    val textDraft = remember { PaperColorDraft(theme.textColor) }
    var target by remember { mutableStateOf(PaperColorTarget.Background) }
    var paletteSelected by remember { mutableStateOf(true) }
    val draft = if (target == PaperColorTarget.Background) backgroundDraft else textDraft
    val backgroundColor = backgroundDraft.color
    val textColor = textDraft.color
    val background = backgroundColor ?: backgroundDraft.palette.value.argb()
    val text = textColor ?: textDraft.palette.value.argb()
    val ratio = ReaderTheme.contrastRatio(background, text)
    val invalidTarget = when {
        draft.color == null -> target
        backgroundColor == null -> PaperColorTarget.Background
        textColor == null -> PaperColorTarget.Text
        else -> null
    }
    val contrast = paperTextContrast(ratio)
    val canApply = invalidTarget == null && contrast != PaperTextContrast.Unreadable
    val choices = if (target == PaperColorTarget.Background) backgroundColorChoices else textColorChoices
    val backdrop = currentOverlayBackdrop()
    var show by remember { mutableStateOf(true) }
    var exit by remember { mutableStateOf(PaperColorExit.Request) }
    val requestDismiss = {
        if (show) {
            exit = PaperColorExit.Request
            show = false
        }
    }
    val confirm = {
        if (show && canApply) {
            exit = PaperColorExit.Confirm
            show = false
        }
    }
    CompositionLocalProvider(
        LocalOverlayBackdrop provides null,
        LocalOverlayBackdropRegistry provides null,
        LocalDialogConfirm provides confirm,
    ) {
        GlassDialog(
            show = show,
            backdrop = backdrop,
            renderInRootScaffold = false,
            title = "阅读配色",
            titleColor = MiuixTheme.colorScheme.onSurface,
            onDismissRequest = requestDismiss,
            onDismissFinished = {
                when (exit) {
                    PaperColorExit.Request -> onDismiss()
                    PaperColorExit.Confirm -> onApply(background, text)
                }
            },
        ) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
            ) {
                GlassTabRow(
                    tabs = PaperColorTarget.entries.map { it.label },
                    selectedIndex = target.ordinal,
                    onSelect = { target = PaperColorTarget.entries[it] },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth().appTabRowWidth(),
                    colors = GlassTabRowDefaults.primaryColors(),
                )
                ColorPickerControls(draft, choices, paletteSelected, onToggle = { paletteSelected = !paletteSelected })
                AppSurface(
            cornerRadius = AppShapes.radiusMedium,
            modifier = Modifier.fillMaxWidth(),
            color = Color(background),
            contentColor = Color(text),
            borderColor = MiuixTheme.colorScheme.dividerLine,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(Dimens.gapM),
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "阅读预览",
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.body1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        invalidTarget != null -> "${invalidTarget.label}需6位色号"
                        contrast == PaperTextContrast.Unreadable -> "文字对比度须达4.5:1"
                        contrast == PaperTextContrast.Low -> "文字对比度较低"
                        else -> "对比度 %.1f:1".format(ratio)
                    },
                    color = if (invalidTarget != null || contrast != PaperTextContrast.Good) AppThemes.readableOn(MiuixTheme.colorScheme.error, Color(background))
                        else Color(text),
                    style = MiuixTheme.textStyles.footnote1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GlassDialogButton(
                        onClick = requestDismiss,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Normal,
                    ) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = confirm,
                        modifier = Modifier.weight(1f),
                        enabled = canApply,
                        role = GlassDialogButtonRole.Primary,
                    ) {
                        Text("应用", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}
private enum class PaperColorExit { Request, Confirm }
@Composable
internal fun ColorPickerControls(
    draft: PaperColorDraft,
    choices: List<List<Pair<String, Long>>>,
    paletteSelected: Boolean,
    onToggle: () -> Unit,
) {
    val confirm = LocalDialogConfirm.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        if (paletteSelected) {
            PaperPalette(draft.palette, onPick = draft::pick)
        } else {
            PaperQuickColors(choices, draft.color) { draft.updateInput(paperColorHex(it)) }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassTextField(
                state = rememberSyncedTextFieldState(draft.input, draft::updateInput),
                modifier = Modifier.weight(1f),
                label = "#RRGGBB",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                colors = GlassTextFieldDefaults.textFieldColors().copy(
                    backgroundColor = Color.Transparent,
                    borderColor = Color.Transparent,
                ),
                cornerRadius = 0.dp,
                insideMargin = DpSize(0.dp, 4.dp),
                textStyle = MiuixTheme.textStyles.body2.copy(
                    color = if (draft.color == null) MiuixTheme.colorScheme.error
                    else MiuixTheme.colorScheme.onSurface,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                onKeyboardAction = { confirm() },
                leadingIcon = {
                    Text(
                        "色号",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        modifier = Modifier.padding(start = Dimens.gapXS),
                    )
                },
            )
            TextButton(
                text = if (paletteSelected) "快捷色" else "调色盘",
                onClick = onToggle,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                minWidth = Dimens.touchTarget,
                minHeight = 32.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                textStyle = MiuixTheme.textStyles.body2,
            )
        }
    }
}
@Composable
private fun PaperQuickColors(choices: List<List<Pair<String, Long>>>, color: Long?, onPick: (Long) -> Unit) {
    val indication = LocalIndication.current
    Column(
        Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        for (row in choices) {
            Row(Modifier.fillMaxWidth()) {
                for ((name, argb) in row) {
                    val fill = Color(argb)
                    val selected = color == argb
                    val pressSource = remember { MutableInteractionSource() }
                    Column(
                        Modifier.weight(1f).selectable(
                            selected = selected,
                            interactionSource = pressSource,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onPick(argb) },
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                    ) {
                        Box(
                            Modifier.size(Dimens.swatch)
                                .clip(CircleShape)
                                .background(fill, CircleShape)
                                .indication(pressSource, indication)
                                .border(
                                    if (selected) Dimens.strokeThick else Dimens.strokeThin,
                                    if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.dividerLine,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(
                                AppIcons.Ok, null,
                                Modifier.size(Dimens.iconSm),
                                tint = AppThemes.readableOn(Color.Black, fill),
                            )
                        }
                        Text(name, style = MiuixTheme.textStyles.footnote2)
                    }
                }
            }
        }
    }
}
internal enum class PaperTextContrast { Unreadable, Low, Good }
internal fun paperTextContrast(ratio: Double): PaperTextContrast = when {
    ratio < ReaderTheme.MIN_SMALL_TEXT_CONTRAST -> PaperTextContrast.Unreadable
    ratio < 7.0 -> PaperTextContrast.Low
    else -> PaperTextContrast.Good
}
internal fun parsePaperColor(input: String): Long? {
    val hex = input.trim().removePrefix("#")
    if (hex.length != 6 || hex.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
    return 0xFF000000L or hex.toLong(16)
}
internal fun paperColorHex(argb: Long): String =
    "#" + (argb and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()
private val backgroundColorChoices = listOf(
    listOf("净白" to ReaderTheme.WHITE.background, "暖纸" to ReaderTheme.PAPER.background,
        "青竹" to ReaderTheme.GREEN.background, "灰岩" to ReaderTheme.STONE.background),
    listOf("牛皮" to ReaderTheme.KRAFT.background, "深灰" to ReaderTheme.CHARCOAL.background,
        "墨蓝" to ReaderTheme.INKBLUE.background, "夜色" to ReaderTheme.NIGHT.background),
)
private val textColorChoices = listOf(
    listOf("墨黑" to 0xFF212121L, "暖棕" to 0xFF3A3226L, "深蓝" to 0xFF243D58L, "深绿" to 0xFF2E4033L),
    listOf("纯白" to 0xFFFFFFFFL, "暖白" to 0xFFF5EFDDL, "浅灰" to 0xFFC4C4C4L, "浅蓝" to 0xFFBDD5EFL),
)
