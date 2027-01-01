package moe.hoshikuze.reader.ui.reader
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.repo.FontImportStage
import moe.hoshikuze.reader.data.repo.ReaderFontStore
import moe.hoshikuze.reader.data.repo.UserFont
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.measure.FontRegistry
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.ChipRow
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.AppTextButton
import moe.hoshikuze.reader.ui.settings.formatSize
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Stable
class TypographyActions(
    val fonts: List<UserFont>,
    val fontRegistry: FontRegistry,
    val onImportFont: (Uri) -> Unit,
    val onAdjust: (ReaderSettings.() -> ReaderSettings) -> Unit,
    val fontImportStage: FontImportStage?,
    val fontImportError: String?,
    val onDismissFontImportError: () -> Unit,
    val onDeleteFont: (UserFont) -> Unit,
    val bookLayoutEnabled: Boolean,
    val onSetBookLayoutEnabled: (Boolean) -> Unit,
)
@Composable
fun rememberTypographyActions(viewModel: ReaderViewModel): TypographyActions {
    val fonts by viewModel.userFonts.collectAsStateWithLifecycle()
    val bookLayoutEnabled by viewModel.bookLayoutEnabled.collectAsStateWithLifecycle()
    val importStage by viewModel.fontImportStage.collectAsStateWithLifecycle()
    val importError by viewModel.fontImportError.collectAsStateWithLifecycle()
    val fontRegistry = koinInject<ReaderFontStore>().registry
    return remember(fonts, bookLayoutEnabled, importStage, importError, viewModel, fontRegistry) {
        TypographyActions(
            fonts = fonts,
            fontRegistry = fontRegistry,
            onImportFont = viewModel::importFont,
            onAdjust = viewModel::adjustTypography,
            fontImportStage = importStage,
            fontImportError = importError,
            onDismissFontImportError = viewModel::dismissFontImportError,
            onDeleteFont = viewModel::deleteFont,
            bookLayoutEnabled = bookLayoutEnabled,
            onSetBookLayoutEnabled = viewModel::setBookLayoutEnabled,
        )
    }
}
@Composable
internal fun FontSection(
    settings: ReaderSettings,
    actions: TypographyActions,
    onSelect: (String) -> Unit,
) {
    var deleting by remember { mutableStateOf<UserFont?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(actions.onImportFont)
    }
    val ids = ReaderSettings.FONT_PRESETS.map { it.first } + actions.fonts.map { it.id }
    val labels = ReaderSettings.FONT_PRESETS.map { it.second } + actions.fonts.map { it.label }
    val selected = ids.indexOf(settings.fontId).takeIf { it >= 0 } ?: 0
    val families = remember(ids, actions.fontRegistry) { ids.map { actions.fontRegistry.resolve(it) } }
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = Dimens.listHorizontal - Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChipRow(
            options = labels,
            selectedIndex = selected,
            onSelect = { onSelect(ids[it]) },
            modifier = Modifier.weight(1f).padding(end = Dimens.gapS).semantics { contentDescription = "字体" },
            contentPadding = PaddingValues(start = Dimens.gapM, end = Dimens.gapS),
            compact = true,
            bringSelectedIntoView = true,
            fontFamilies = families,
            longClickActions = ReaderSettings.FONT_PRESETS.map { null } +
                actions.fonts.map { font -> { deleting = font } },
            longClickLabel = "删除字体",
        )
        VerticalDivider(Modifier.height(Dimens.iconSm))
        val stage = actions.fontImportStage
        if (stage == null) {
            AppTextButton(
                "导入字体",
                onClick = { picker.launch(arrayOf("*/*")) },
            )
        } else {
            Row(
                modifier = Modifier.heightIn(min = Dimens.touchTarget).padding(horizontal = Dimens.gapM),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
            ) {
                AppLoadingIndicator(size = Dimens.iconSm)
                Text(
                    when (stage) {
                        FontImportStage.READING -> "读取中"
                        FontImportStage.VALIDATING -> "校验中"
                    },
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
    }
    actions.fontImportError?.let { error ->
        AppAlertDialog(
            onDismissRequest = actions.onDismissFontImportError,
            title = "字体导入失败",
            renderInRootScaffold = false,
            text = error,
            confirmText = "重新选择",
            closeOnConfirm = true,
            onConfirm = {
                actions.onDismissFontImportError()
                picker.launch(arrayOf("*/*"))
            },
        )
    }
    deleting?.let { font ->
        val size = formatSize(font.sizeBytes)
        val deleteMessage = "将删除本机的字体文件（$size）。"
        AppAlertDialog(
            onDismissRequest = { deleting = null },
            title = "删除字体「${font.label}」？",
            renderInRootScaffold = false,
            text = if (font.id == settings.fontId) "${deleteMessage}正文将换回默认字体。" else deleteMessage,
            confirmText = "删除",
            closeOnConfirm = true,
            onConfirm = {
                actions.onDeleteFont(font)
                deleting = null
            },
        )
    }
}
