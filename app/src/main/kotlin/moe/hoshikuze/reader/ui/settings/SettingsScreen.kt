package moe.hoshikuze.reader.ui.settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.CompactTextField
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.LocalSettingsLayout
import moe.hoshikuze.reader.ui.components.PickerOption
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingGroup
import moe.hoshikuze.reader.ui.components.SettingGroupPosition
import moe.hoshikuze.reader.ui.components.SettingRow
import moe.hoshikuze.reader.ui.components.SettingsSectionSpacer
import moe.hoshikuze.reader.ui.components.SpinnerSettingRow
import moe.hoshikuze.reader.ui.components.SwitchRow
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.rememberBarBlurDeferral
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.theme.AppThemes
import moe.hoshikuze.reader.ui.theme.ThemeConfig
import moe.hoshikuze.reader.ui.theme.ThemeMode
import moe.hoshikuze.reader.ui.theme.ThemePreset
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
) {
    val appPrefs = koinInject<AppPrefs>()
    val repo = koinInject<ComicRepository>()
    val scope = rememberCoroutineScope()
    val config = appPrefs.themeState.collectAsStateWithLifecycle().value ?: ThemeConfig()
    val predictiveBack = appPrefs.predictiveBackState.collectAsStateWithLifecycle().value ?: false
    val comicSource = appPrefs.comicSourceState.collectAsStateWithLifecycle().value ?: AppPrefs.COMIC_SOURCE_COPY
    var lineHosts by remember { mutableStateOf(repo.apiHostsState()) }
    var currentHost by remember { mutableStateOf(repo.currentHost()) }
    var manualHost by remember { mutableStateOf(repo.manualHost()) }
    var customLine by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }
    fun refreshLine() {
        lineHosts = repo.apiHostsState()
        currentHost = repo.currentHost()
        manualHost = repo.manualHost()
    }
    LaunchedEffect(Unit) { refreshLine() }
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    val scroll = rememberScrollState()
    val systemDark = isSystemInDarkTheme()
    val hostNames = lineHosts.map { it.host }
    fun listed(host: String?): Boolean = host != null && hostNames.any { it == host }
    val selectedLine = when {
        customLine -> LINE_CUSTOM
        manualHost == null -> LINE_AUTO
        listed(manualHost) -> manualHost.orEmpty()
        else -> LINE_CUSTOM
    }
    val lineOptions = buildList {
        add(PickerOption(id = LINE_AUTO, label = "自动选择", subtitle = currentHost))
        lineHosts.forEach { add(PickerOption(id = it.host, label = it.host)) }
        add(PickerOption(id = LINE_CUSTOM, label = "自定义"))
    }
    val customHost = manualHost?.takeIf { !listed(it) }
    fun update(new: ThemeConfig) {
        scope.launch { appPrefs.setThemeConfig(new) }
    }
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        deferBarBlur = rememberBarBlurDeferral(scroll),
        topBar = { AppTopBar("设置", topBarScroll, onBack = onBack, containerColor = pageColor) },
    ) { padding ->
        CompositionLocalProvider(LocalSettingsLayout provides true) {
            val appearance: @Composable () -> Unit = {
                            ThemeModeSelector(
                                darkSelected = AppThemes.isDark(config.mode, systemDark),
                                onPick = { dark -> update(config.copy(mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT)) },
                                modifier = Modifier.padding(horizontal = Dimens.settingsCardMargin),
                            )
                            SettingsSectionSpacer()
                            SettingGroup {
                                SwitchRow(
                                    title = "跟随系统",
                                    checked = config.mode == ThemeMode.SYSTEM,
                                    onCheckedChange = { checked ->
                                        update(
                                            config.copy(
                                                mode = when {
                                                    checked -> ThemeMode.SYSTEM
                                                    systemDark -> ThemeMode.DARK
                                                    else -> ThemeMode.LIGHT
                                                },
                                            ),
                                        )
                                    },
                                    position = SettingGroupPosition.First,
                                )
                                SettingRow(
                                    title = "日间主题",
                                    position = SettingGroupPosition.Middle,
                                    trailing = {
                                        ThemePresetValue(
                                            label = themePresetLabel(config.lightPreset, AppThemes.lightPresets),
                                            color = themePreviewColor(config.lightPreset, AppThemes.lightPresets, dark = false),
                                        )
                                    },
                                )
                                ThemePresetPicker(
                                    dark = false,
                                    presets = AppThemes.lightPresets,
                                    selectedId = config.lightPreset,
                                    onSelect = { id -> update(config.copy(lightPreset = id)) },
                                )
                                SettingRow(
                                    title = "夜间主题",
                                    position = SettingGroupPosition.Middle,
                                    trailing = {
                                        ThemePresetValue(
                                            label = themePresetLabel(config.darkPreset, AppThemes.darkPresets),
                                            color = themePreviewColor(config.darkPreset, AppThemes.darkPresets, dark = true),
                                        )
                                    },
                                )
                                ThemePresetPicker(
                                    dark = true,
                                    presets = AppThemes.darkPresets,
                                    selectedId = config.darkPreset,
                                    onSelect = { id -> update(config.copy(darkPreset = id)) },
                                )
                            }
            }
            val others: @Composable () -> Unit = {
                            SectionHeader("交互")
                            SettingGroup {
                                SwitchRow(
                                    title = "预测性返回手势",
                                    checked = predictiveBack,
                                    onCheckedChange = { checked -> scope.launch { appPrefs.setPredictiveBack(checked) } },
                                    position = SettingGroupPosition.Alone,
                                )
                            }
                            SettingsSectionSpacer()
                            SectionHeader("数据源")
                            SettingGroup {
                                SpinnerSettingRow(
                                    title = "书源选择",
                                    subtitle = "当前版本除拷贝漫画外，其他书源仅作预览演示，切换后无实际作用",
                                    options = COMIC_SOURCE_OPTIONS,
                                    selectedId = comicSource,
                                    onSelect = { option -> scope.launch { appPrefs.setComicSource(option.id) } },
                                    position = SettingGroupPosition.First,
                                )
                                SpinnerSettingRow(
                                    title = "线路选择",
                                    options = lineOptions,
                                    selectedId = selectedLine,
                                    onSelect = { option ->
                                        when (option.id) {
                                            LINE_AUTO -> {
                                                customLine = false
                                                repo.useApiHost(null)
                                                refreshLine()
                                            }
                                            LINE_CUSTOM -> {
                                                customLine = true
                                                if (manualHost == null || listed(manualHost)) repo.useApiHost(null)
                                                refreshLine()
                                            }
                                            else -> {
                                                customLine = false
                                                repo.useApiHost(option.id)
                                                refreshLine()
                                            }
                                        }
                                    },
                                    position = SettingGroupPosition.Middle,
                                )
                                SettingRow(
                                    title = "自定义地址",
                                    value = customHost.orEmpty(),
                                    onClick = {
                                        manualInput = manualHost.orEmpty()
                                        showManual = true
                                    },
                                    position = SettingGroupPosition.Last,
                                    enabled = selectedLine == LINE_CUSTOM,
                                )
                            }
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding.horizontalOnly())
                    .pageScroll()
                    .verticalScroll(scroll, overscrollEffect = null)
                    .padding(
                        top = padding.calculateTopPadding() + Dimens.settingsSectionGap,
                        bottom = padding.calculateBottomPadding() + Dimens.settingsSectionGap,
                    ),
            ) {
                appearance()
                SettingsSectionSpacer()
                others()
            }
        }
    }
    if (showManual) {
        AppAlertDialog(
            onDismissRequest = { showManual = false },
            title = "手动域名",
            confirmText = "确定",
            confirmEnabled = manualInput.isNotBlank() && !manualInput.contains(' '),
            onConfirm = {
                showManual = false
                repo.useApiHost(manualInput)
                refreshLine()
            },
        ) {
            Column(Modifier.fillMaxSize()) {
                CompactTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it },
                    placeholder = "api.example.com",
                )
                Spacer(Modifier.height(Dimens.gapS))
            }
        }
    }
}
private const val LINE_AUTO = "__auto__"
private const val LINE_CUSTOM = "__custom__"
private val COMIC_SOURCE_OPTIONS = listOf(
    PickerOption(id = AppPrefs.COMIC_SOURCE_COPY, label = "拷贝漫画"),
    PickerOption(id = "jm", label = "JMComic"),
    PickerOption(id = "manwa", label = "漫蛙漫画"),
    PickerOption(id = "mangadex", label = "MangaDex"),
    PickerOption(id = "light_novel", label = "轻小说文库"),
    PickerOption(id = "ciweimao", label = "轻之文库"),
)
@Composable
private fun ThemePresetValue(label: String, color: Color) {
    val colors = MiuixTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapS)) {
        Spacer(Modifier.size(Dimens.gapM).background(color, CircleShape))
        Text(label, style = MiuixTheme.textStyles.body2, color = colors.onSurfaceVariantSummary)
    }
}
private fun themePresetLabel(id: String, presets: List<ThemePreset>): String = when (id) {
    AppThemes.DYNAMIC -> "跟随壁纸"
    else -> presets.firstOrNull { it.id == id }?.label ?: presets.first().label
}
@Composable
private fun themePreviewColor(id: String, presets: List<ThemePreset>, dark: Boolean): Color = when (id) {
    AppThemes.DYNAMIC -> colorResource(
        if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
    )
    else -> presets.firstOrNull { it.id == id }?.previewAccent ?: MiuixTheme.colorScheme.primary
}
@Composable
private fun ThemeModeSelector(
    darkSelected: Boolean,
    onPick: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ThemeModePreview(
            dark = false,
            isSelected = !darkSelected,
            onClick = { onPick(false) },
            modifier = Modifier.weight(1f),
        )
        ThemeModePreview(
            dark = true,
            isSelected = darkSelected,
            onClick = { onPick(true) },
            modifier = Modifier.weight(1f),
        )
    }
}
@Composable
private fun ThemeModePreview(
    dark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent,
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            ThemeModeIllustration(dark = dark)
        }
        Text(
            text = if (dark) "深色模式" else "浅色模式",
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) MiuixTheme.colorScheme.primary
            else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}
@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MiuixTheme.colorScheme.primary
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (wide) 2f else 1f)
            .squircleClip(20.dp),
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(primary, lerp(primary, Color.White, 0.45f)),
            ),
        )
        val illustrationWidth = size.width * if (wide) 0.7f else 1f
        val start = (size.width - illustrationWidth) / 2f
        val unitX = illustrationWidth / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
        val lineColor = if (dark) Color.White.copy(alpha = 0.35f)
        else lerp(primary, Color.Black, 0.48f).copy(alpha = 0.6f)
        for (top in listOf(148f, 356f)) {
            drawRoundRect(
                color = panelColor,
                topLeft = Offset(start + 48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit),
            )
            for ((offset, width) in listOf(52f to 460f, 100f to 312f)) {
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(start + 112f * unitX, (top + offset) * unitY),
                    size = Size(width * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit),
                )
            }
        }
    }
}
