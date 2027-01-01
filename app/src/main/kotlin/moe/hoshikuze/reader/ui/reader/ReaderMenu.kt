package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import moe.hoshikuze.reader.ui.components.AppPopupAnchorBox
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppIcons
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.alpha
import android.view.WindowManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.mutableFloatStateOf
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.indication
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import moe.hoshikuze.reader.ui.components.AppFilterChip
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppDropdownMenu
import moe.hoshikuze.reader.ui.components.AppMenuItem
import moe.hoshikuze.reader.ui.components.AppSlider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.delay
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.ui.components.SwitchRow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.appTabRowWidth
import moe.hoshikuze.reader.ui.components.isLandscapeWindow
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.components.SectionActionButton
import moe.hoshikuze.reader.ui.components.SettingGroupPosition
import moe.hoshikuze.reader.ui.components.PickerOption
import moe.hoshikuze.reader.ui.components.SpinnerSettingRow
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.PageTurnDirection
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.api.ReaderTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.graphics.graphicsLayer
import moe.hoshikuze.reader.ui.components.AppTextTabs
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.LocalContentColor
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import moe.hoshikuze.reader.ui.components.sinkOnPress
import moe.hoshikuze.reader.data.prefs.ReaderOrientation
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
@Composable
internal fun ReaderMenu(
    visible: Boolean,
    chapterHandoff: State<Float>?,
    session: ReaderSessionUi,
    overlay: ReaderOverlayUi,
    pageUi: ReaderPageUi,
    bookmarks: ReaderBookmarksUi,
    toc: StateFlow<List<TocItem>>,
    onExit: () -> Unit,
    onGotoChapter: (Int) -> Unit,
    onGotoTocEntry: (TocItem) -> Unit,
    onShowTextSearch: () -> Unit,
    onSeekPercent: (Float) -> Unit,
    onUpdateSettings: (ReaderSettings) -> Unit,
    onPreviewSettings: (ReaderSettings) -> Unit,
    onCommitSettings: () -> Unit,
    onResetSettings: () -> Unit,
    onSelectPaper: (String) -> Unit,
    onPaperColorChange: (ReaderTheme) -> Unit,
    onSetTextSelection: (Boolean) -> Unit,
    onSetSimplifiedChinese: (Boolean) -> Unit,
    orientation: ReaderOrientationSetting,
    typography: TypographyActions,
    onDismiss: () -> Unit,
    onSwipePage: (FlipDirection) -> Unit,
    onReaderSheetOpen: (Boolean) -> Unit,
    pageBackdrop: LayerBackdrop? = null,
) {
    var showToc by remember { mutableStateOf(false) }
    var openBookmarks by remember { mutableStateOf(false) }
    fun openToc(bookmarkTab: Boolean) {
        openBookmarks = bookmarkTab
        showToc = true
    }
    var showSettings by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    val scrollMode = session.settings.flipAnimation == FlipAnimation.SCROLL
    LaunchedEffect(visible) {
        if (!visible) {
            showToc = false
            showSettings = false
            showMore = false
        }
    }
    LaunchedEffect(showToc, showSettings) {
        onReaderSheetOpen(showToc || showSettings)
    }
    val exit = rememberReaderExitAction(visible = visible, hideMenu = onDismiss, onExit = onExit)
    ReaderMenuLayer(
        visible = visible,
        onDismiss = onDismiss,
        onSwipePage = onSwipePage,
        swipeEnabled = visible && !scrollMode && !showToc && !showSettings,
        swipeReverse = session.settings.pageTurnDirection == PageTurnDirection.RIGHT_TO_LEFT,
        topBar = { motion ->
            ReaderTopBar(
                title = session.bookTitle,
                subtitle = pageUi.chapterTitle,
                onBack = exit,
                modifier = if (chapterHandoff == null) motion else Modifier,
                backdrop = pageBackdrop,
                subtitleModifier = if (chapterHandoff == null) Modifier else Modifier.graphicsLayer {
                    alpha = (2f * chapterHandoff.value - 1f).coerceIn(0f, 1f)
                },
                actions = { bars ->
                    TopBarGlassAction(
                        symbol = TopBarSymbols.ListView,
                        description = "目录",
                        onClick = { openToc(false) },
                        tint = bars.onSurface,
                    )
                    TopBarGlassAction(
                        symbol = TopBarSymbols.Tune,
                        description = "阅读设置",
                        onClick = { showSettings = true },
                        tint = bars.onSurface,
                    )
                    AppPopupAnchorBox {
                        TopBarGlassAction(
                            symbol = TopBarSymbols.More,
                            description = "更多阅读操作",
                            onClick = { showMore = true },
                            tint = bars.onSurface,
                        )
                        AppDropdownMenu(
                            expanded = showMore,
                            onDismissRequest = { showMore = false },
                            items = buildList {
                                add(
                                    AppMenuItem(
                                        text = "搜索正文",
                                        icon = AppIcons.FindText,
                                        enabled = pageUi.page != null,
                                        onClick = onShowTextSearch,
                                    ),
                                )
                                add(
                                    AppMenuItem(
                                        text = if (bookmarks.hasBookmark) "取消书签" else "添加书签",
                                        icon = AppIcons.Bookmark,
                                        enabled = bookmarks.canAdd,
                                        onClick = { if (bookmarks.hasBookmark) bookmarks.onRemove() else bookmarks.onAdd() },
                                    ),
                                )
                            },
                        )
                    }
                },
            )
        },
        bottomBar = { motion ->
            ReaderBottomBar(modifier = motion, backdrop = pageBackdrop) { scheme ->
                ChapterProgress(
                    scheme = scheme,
                    pageUi = pageUi,
                    chapterCount = session.chapterCount,
                    onGotoChapter = onGotoChapter,
                    onSeekPercent = onSeekPercent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.toolbarHeight)
                        .padding(horizontal = Dimens.gapXS),
                )
            }
        },
        middle = {
            if (!showToc && !showSettings && !showMore) {
                ReaderBookmarkSnackbar(bookmarks)
            }
        },
    )
    if (showToc) {
        val tocItems by toc.collectAsStateWithLifecycle()
        ReaderTocSheet(
            bookmarks = bookmarks.copy(onOpen = { showToc = false; bookmarks.onOpen(it); onDismiss() }),
            openBookmarks = openBookmarks,
            toc = tocItems,
            chapterCount = session.chapterCount,
            simplifyChinese = session.settings.simplifyChinese,
            current = pageUi.chapterIndex,
            position = pageUi.tocPosition,
            pageBackdrop = pageBackdrop,
            onDismiss = { showToc = false },
            onSelect = { showToc = false; onGotoTocEntry(it); onDismiss() },
        )
    }
    if (showSettings) {
        val currentSession by rememberUpdatedState(session)
        ReaderSettingsSheet(
            pageBackdrop = pageBackdrop,
            settings = currentSession.settings,
            onUpdate = onUpdateSettings,
            onPreview = onPreviewSettings,
            onCommit = onCommitSettings,
            onResetSettings = onResetSettings,
            onSelectPaper = onSelectPaper,
            onPaperColorChange = onPaperColorChange,
            textSelectionEnabled = currentSession.textSelectionEnabled,
            onTextSelectionChange = onSetTextSelection,
            onSimplifiedChineseChange = onSetSimplifiedChinese,
            orientation = orientation,
            typography = typography,
            onDismissFinished = { showSettings = false },
        )
    }
}
@Composable
private fun ChapterProgress(
    scheme: Colors,
    pageUi: ReaderPageUi,
    chapterCount: Int,
    onGotoChapter: (Int) -> Unit,
    onSeekPercent: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(
            onClick = { onGotoChapter(pageUi.chapterIndex - 1) },
            enabled = pageUi.chapterIndex > 0,
        ) {
            Icon(AppIcons.ChevronBackward, contentDescription = "上一章")
        }
        if (pageUi.pageCount == 1) {
            Text(
                "本章1页",
                style = MiuixTheme.textStyles.body2,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        } else {
            AppSlider(
                value = pageUi.pageInChapter.toFloat() / (pageUi.pageCount - 1),
                onValueChange = onSeekPercent,
                label = "章内进度",
                enabled = true,
                activeColor = scheme.primary,
                height = Dimens.sliderCompact,
                modifier = Modifier.weight(1f).padding(horizontal = Dimens.gapXS),
            )
        }
        AppIconButton(
            onClick = { onGotoChapter(pageUi.chapterIndex + 1) },
            enabled = pageUi.chapterIndex + 1 < chapterCount,
        ) {
            Icon(AppIcons.ChevronForward, contentDescription = "下一章")
        }
    }
}
private val PARA_SPACING_OPTIONS = listOf(
    "无" to 0f,
    "紧凑" to 0.3f,
    "标准" to 0.6f,
    "宽松" to 1.0f,
)
private val TITLE_SCALE_OPTIONS = listOf(
    "小" to 1.0f,
    "标准" to 1.4f,
    "大" to 1.8f,
)
private val TITLE_TOP_OPTIONS = listOf(
    "无" to 0f,
    "小" to 12f,
    "标准" to 24f,
    "大" to 48f,
)
@Composable
private fun ReaderSettingsSheet(
    pageBackdrop: LayerBackdrop?,
    settings: ReaderSettings,
    onUpdate: (ReaderSettings) -> Unit,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
    onResetSettings: () -> Unit,
    onSelectPaper: (String) -> Unit,
    onPaperColorChange: (ReaderTheme) -> Unit,
    textSelectionEnabled: Boolean,
    onTextSelectionChange: (Boolean) -> Unit,
    onSimplifiedChineseChange: (Boolean) -> Unit,
    orientation: ReaderOrientationSetting,
    typography: TypographyActions,
    onDismissFinished: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { selectedTab = it }
    }
    val commonScroll = rememberScrollState()
    val typesetScroll = rememberScrollState()
    val moreScroll = rememberScrollState()
    val scrollStates = remember(commonScroll, typesetScroll, moreScroll) {
        listOf(commonScroll, typesetScroll, moreScroll)
    }
    val isScrolled by remember(pagerState, scrollStates) {
        derivedStateOf { scrollStates[pagerState.currentPage].value > 0 }
    }
    val tabTitles = remember { listOf("常用", "排版", "更多") }
    var showResetDialog by remember { mutableStateOf(false) }
    val sheetScheme = rememberReaderControls(onCard = false)
    val textStyles = MiuixTheme.textStyles
    MiuixTheme(colors = sheetScheme, textStyles = textStyles) {
        val sheetMaxHeight = with(LocalDensity.current) {
            val metrics = LocalContext.current.getSystemService(WindowManager::class.java)
                ?.maximumWindowMetrics?.bounds?.height()
            (((metrics ?: LocalWindowInfo.current.containerSize.height) * 2) / 3).toDp()
        }
        AppBottomSheet(
            onDismissRequest = onDismissFinished,
            modifier = Modifier.heightIn(max = sheetMaxHeight),
            title = "阅读设置",
            renderInRootScaffold = false,
            progressiveHeader = true,
            immersive = true,
            scrollOffset = { scrollStates[pagerState.currentPage].value.toFloat() },
            startAction = {
                TopBarGlassAction(
                    symbol = TopBarSymbols.Close,
                    description = "关闭阅读设置",
                    onClick = { dismiss() },
                )
            },
            endAction = {
                TopBarGlassAction(
                    symbol = TopBarSymbols.Reset,
                    description = "重置阅读设置",
                    onClick = { showResetDialog = true },
                )
            },
            headerBottomContent = {
                if (pageBackdrop != null) {
                    GlassSegmentedTabRow(
                        tabs = tabTitles,
                        selectedIndex = selectedTab,
                        onSelect = { index ->
                            selectedTab = index
                            coroutineScope.launch { pagerState.springAnimateToPage(index) }
                        },
                        backdrop = pageBackdrop,
                        surfaceAlpha = if (isScrolled) 1f else 0f,
                        trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp)
                            .appTabRowWidth(),
                    )
                } else {
                    AppTextTabs(
                        labels = tabTitles,
                        selectedIndex = selectedTab,
                        onSelect = { index ->
                            selectedTab = index
                            coroutineScope.launch { pagerState.springAnimateToPage(index) }
                        },
                        fillWidth = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    )
                }
            },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = PagerNavigationSpringSpec,
                ),
                overscrollEffect = null,
                beyondViewportPageCount = 0,
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollStates[page])
                        .padding(top = LocalAppSheetTopInset.current)
                        .padding(horizontal = 12.dp)
                        .padding(bottom = LocalSheetContentBottomInset.current),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        0 -> CommonSettingsPage(
                            settings = settings,
                            onUpdate = onUpdate,
                            onPreview = onPreview,
                            onCommit = onCommit,
                            onSelectPaper = onSelectPaper,
                            onPaperColorChange = onPaperColorChange,
                            typography = typography,
                        )
                        1 -> TypesetSettingsPage(settings, typography, onPreview, onCommit)
                        else -> MoreSettingsPage(
                            settings = settings,
                            onUpdate = onUpdate,
                            textSelectionEnabled = textSelectionEnabled,
                            onTextSelectionChange = onTextSelectionChange,
                            onSimplifiedChineseChange = onSimplifiedChineseChange,
                            orientation = orientation,
                        )
                    }
                }
            }
        }
        if (showResetDialog) {
            AppAlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = "重置",
                renderInRootScaffold = false,
                text = "是否确定重置所有阅读设置？",
                confirmText = "确定",
                dismissText = "取消",
                closeOnConfirm = true,
                forceWindowDialog = true,
                onConfirm = {
                    showResetDialog = false
                    onResetSettings()
                },
            )
        }
    }
}
@Composable
private fun CommonSettingsPage(
    settings: ReaderSettings,
    onUpdate: (ReaderSettings) -> Unit,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
    onSelectPaper: (String) -> Unit,
    onPaperColorChange: (ReaderTheme) -> Unit,
    typography: TypographyActions,
) {
    ReaderGroup {
        BrightnessRow(settings = settings, onPreview = onPreview, onCommit = onCommit)
        FontSizeRow(
            settings = settings,
            onAdjust = typography.onAdjust,
            onPreview = onPreview,
            onCommit = onCommit,
        )
    }
    ReaderGroup {
        Column(Modifier.padding(bottom = 4.dp)) {
            val theme = settings.theme
            val basePreset = theme.basePaperPreset
            ReaderCardSectionHeader("纸张颜色") {
                if (basePreset != null && theme != basePreset) {
                    SectionActionButton("恢复默认", onClick = { onPaperColorChange(basePreset) })
                }
                if (basePreset != null || theme.id == ReaderTheme.CUSTOM_ID) {
                    PaperColorEditor(theme = theme, onChange = onPaperColorChange)
                }
            }
            ThemeSwatches(settings, onSelectPaper)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            FontSection(
                settings = settings,
                actions = typography,
                onSelect = { onUpdate(settings.copy(fontId = it)) },
            )
        }
    }
    val landscape = isLandscapeWindow(rememberWindowSizeDp())
    val flipChoices = if (landscape) {
        FLIP_ANIMATION_CHOICES.filterNot { it == FlipAnimation.SCROLL }
    } else {
        FLIP_ANIMATION_CHOICES
    }
    ReaderGroup(title = "翻页") {
        SpinnerSettingRow(
            title = "翻页方式",
            options = flipChoices.map { PickerOption(it.name, it.label) },
            selectedId = settings.flipAnimation.name,
            onSelect = { option -> onUpdate(settings.copy(flipAnimation = FlipAnimation.valueOf(option.id))) },
            position = SettingGroupPosition.First,
            enablePopupBackdrop = false,
        )
        SpinnerSettingRow(
            title = "翻页方向",
            subtitle = if (settings.flipAnimation == FlipAnimation.SCROLL) "滚动模式下不可用" else null,
            options = PageTurnDirection.entries.map { PickerOption(it.name, it.label) },
            selectedId = settings.pageTurnDirection.name,
            onSelect = { option ->
                onUpdate(settings.copy(pageTurnDirection = PageTurnDirection.valueOf(option.id)))
            },
            enabled = settings.flipAnimation != FlipAnimation.SCROLL,
            position = SettingGroupPosition.Middle,
            enablePopupBackdrop = false,
        )
        SwitchRow(
            title = "音量键翻页",
            checked = settings.volumeKeyFlip,
            onCheckedChange = { onUpdate(settings.copy(volumeKeyFlip = it)) },
            position = SettingGroupPosition.Last,
        )
    }
}
private val FLIP_ANIMATION_CHOICES = listOf(
    FlipAnimation.CURL, FlipAnimation.COVER, FlipAnimation.SCROLL, FlipAnimation.NONE,
)
@Composable
internal fun ReaderGroup(
    title: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTitle(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                    insideMargin = PaddingValues(vertical = 8.dp),
                )
                trailing?.invoke(this)
            }
        }
        val card = rememberReaderControls(onCard = true)
        MiuixTheme(colors = card, textStyles = MiuixTheme.textStyles) {
            CompositionLocalProvider(LocalContentColor provides card.onSurface) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = AppShapes.radiusLarge,
                    insideMargin = PaddingValues(0.dp),
                    colors = CardDefaults.defaultColors(color = settingsCardColor()),
                ) {
                    content()
                }
            }
        }
    }
}
@Composable
internal fun rememberReaderControls(onCard: Boolean): Colors {
    val colors = MiuixTheme.colorScheme
    return remember(colors, onCard) { derivedStateOf { colors.readerControls(onCard) } }.value
}
@Composable
private fun ReaderCardSectionHeader(
    title: String,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Dimens.listHorizontal, top = Dimens.gapM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        actions()
    }
}
@Composable
private fun PresetPopupRow(
    label: String,
    options: List<Pair<String, Float>>,
    value: Float,
    tolerance: Float,
    customValue: String? = null,
    onSelect: (Float) -> Unit,
) {
    val selected = options.indexOfFirst { kotlin.math.abs(it.second - value) < tolerance }
    SpinnerSettingRow(
        title = label,
        options = buildList {
            options.forEachIndexed { i, (name, _) -> add(PickerOption(i.toString(), name)) }
            if (selected < 0) {
                add(PickerOption(CUSTOM_OPTION, customValue ?: value.toString().removeSuffix(".0")))
            }
        },
        selectedId = if (selected >= 0) selected.toString() else CUSTOM_OPTION,
        onSelect = { option -> option.id.toIntOrNull()?.let { onSelect(options[it].second) } },
        position = SettingGroupPosition.Alone,
        enablePopupBackdrop = false,
    )
}
private const val CUSTOM_OPTION = "custom"
@Composable
private fun SettingsSliderRow(
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    readout: @Composable () -> Unit,
    slider: @Composable RowScope.() -> Unit,
) {
    val labelSize = MiuixTheme.textStyles.body2.fontSize
    val readoutWidth = with(LocalDensity.current) { labelSize.toDp() * 2 } + Dimens.gapM * 2
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listItemMinHeight)
            .padding(start = Dimens.gapS, end = Dimens.listHorizontal, top = Dimens.gapL, bottom = Dimens.gapL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Dimens.touchTarget), contentAlignment = Alignment.Center) { leading() }
        slider()
        Box(Modifier.size(Dimens.touchTarget), contentAlignment = Alignment.Center) { trailing() }
        Box(Modifier.widthIn(min = readoutWidth), contentAlignment = Alignment.Center) { readout() }
    }
}
@Composable
private fun BrightnessRow(
    settings: ReaderSettings,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
) {
    val context = LocalContext.current
    val following = settings.brightnessOverride == null
    var systemLevel by remember(context, following) {
        mutableFloatStateOf(settings.brightnessOverride ?: systemBrightnessLevel(context) ?: HALF_BRIGHTNESS)
    }
    DisposableEffect(context, following) {
        if (!following) return@DisposableEffect onDispose { }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemBrightnessLevel(context)?.let { systemLevel = it }
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    var manual by remember { mutableFloatStateOf(settings.brightnessOverride ?: systemLevel) }
    val scheme = MiuixTheme.colorScheme
    SettingsSliderRow(
        leading = { Icon(AppIcons.Brightness, contentDescription = null, modifier = Modifier.size(Dimens.iconSm)) },
        trailing = { Icon(AppIcons.Brightness, contentDescription = null, modifier = Modifier.size(Dimens.iconMd)) },
        readout = {
            AppFilterChip(
                selected = following,
                onClick = {
                    onPreview(settings.copy(brightnessOverride = if (following) manual else null))
                    onCommit()
                },
                label = "系统",
            )
        },
    ) {
        AppSlider(
            value = settings.brightnessOverride ?: systemLevel,
            onValueChange = { v ->
                manual = v.coerceIn(MIN_BRIGHTNESS, 1f)
                onPreview(settings.copy(brightnessOverride = manual))
            },
            onValueChangeFinished = onCommit,
            label = "亮度",
            activeColor = if (following) scheme.disabledPrimarySlider else null,
            inactiveColor = if (following) scheme.disabledSecondary else null,
            modifier = Modifier
                .weight(1f)
        )
    }
}
@Composable
private fun FontSizeRow(
    settings: ReaderSettings,
    onAdjust: (ReaderSettings.() -> ReaderSettings) -> Unit,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
) {
    val min = ReaderSettings.FONT_SIZE_MIN
    val max = ReaderSettings.FONT_SIZE_MAX
    val step = ReaderSettings.FONT_SIZE_STEP
    var pendingSize by remember { mutableStateOf<Float?>(null) }
    val size = pendingSize ?: settings.fontSizeSp
    val previewSize by rememberUpdatedState<(Float) -> Unit> { sp ->
        onPreview(settings.copy(fontSizeSp = sp))
    }
    LaunchedEffect(Unit) {
        snapshotFlow { pendingSize }.filterNotNull().collect { sp ->
            previewSize(sp)
            delay(FONT_PREVIEW_INTERVAL_MS)
        }
    }
    SettingsSliderRow(
        leading = {
            FontSizeEnd(
                text = "A",
                style = MiuixTheme.textStyles.footnote1,
                description = "字号减小",
                enabled = size > min,
                onClick = { onAdjust { copy(fontSizeSp = (fontSizeSp - step).coerceAtLeast(min)) } },
            )
        },
        trailing = {
            FontSizeEnd(
                text = "A",
                style = MiuixTheme.textStyles.title3,
                description = "字号增大",
                enabled = size < max,
                onClick = { onAdjust { copy(fontSizeSp = (fontSizeSp + step).coerceAtMost(max)) } },
            )
        },
        readout = {
            Text(
                size.toString().removeSuffix(".0"),
                modifier = Modifier.clearAndSetSemantics {},
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
    ) {
        AppSlider(
            value = size,
            valueRange = min..max,
            steps = ((max - min) / step).toInt() - 1,
            onValueChange = { v ->
                pendingSize = (v / step).roundToInt() * step
            },
            onValueChangeFinished = {
                pendingSize?.let(previewSize)
                onCommit()
                pendingSize = null
            },
            label = "字号",
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            modifier = Modifier
                .weight(1f)
        )
    }
}
private const val FONT_PREVIEW_INTERVAL_MS = 48L
@Composable
private fun FontSizeEnd(
    text: String,
    style: TextStyle,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val color = MiuixTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(Dimens.touchTarget)
            .squircleClip(AppShapes.radiusMedium)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = style,
            fontWeight = FontWeight.Medium,
            color = if (enabled) color else color.copy(alpha = color.alpha * DISABLED_CONTENT_ALPHA),
        )
    }
}
@Composable
private fun TypesetSettingsPage(
    settings: ReaderSettings,
    typography: TypographyActions,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
) {
    val onAdjust = typography.onAdjust
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReaderGroup(title = "正文") {
            LayoutNumberRow(
                "字号", settings, ReaderSettings::fontSizeSp,
                ReaderSettings.FONT_SIZE_MIN..ReaderSettings.FONT_SIZE_MAX, ReaderSettings.FONT_SIZE_STEP,
                "sp", 1, onPreview, onCommit,
            ) { copy(fontSizeSp = it) }
            LayoutNumberRow("行距", settings, ReaderSettings::lineSpacingMult, 1.2f..2.2f, 0.05f, "倍", 2, onPreview, onCommit) {
                copy(lineSpacingMult = it)
            }
            val fileFont = ReaderSettings.isFileFont(settings.fontId)
            val weights = if (fileFont) {
                listOf(ReaderSettings.FONT_WEIGHT_NORMAL, ReaderSettings.FONT_WEIGHT_BOLD)
            } else {
                ReaderSettings.BODY_FONT_WEIGHTS.sorted()
            }
            val weightLabels = if (fileFont) listOf("常规", "偏粗") else listOf("偏细", "常规", "偏粗")
            SpinnerSettingRow(
                title = "字重",
                options = weightLabels.mapIndexed { i, name -> PickerOption(i.toString(), name) },
                selectedId = (
                    weights.indexOf(settings.bodyFontWeight).takeIf { it >= 0 }
                        ?: weights.indexOf(ReaderSettings.FONT_WEIGHT_NORMAL)
                    ).toString(),
                onSelect = { option ->
                    option.id.toIntOrNull()?.let { onAdjust { copy(bodyFontWeight = weights[it]) } }
                },
                position = SettingGroupPosition.Alone,
                enablePopupBackdrop = false,
            )
            LayoutNumberRow("字距", settings, ReaderSettings::letterSpacingEm, 0f..0.15f, 0.01f, "em", 2, onPreview, onCommit) {
                copy(letterSpacingEm = it)
            }
        }
        ReaderGroup(title = "段落") {
            PresetPopupRow("段距", PARA_SPACING_OPTIONS, settings.paragraphSpacingEm, 0.05f) {
                onAdjust { copy(paragraphSpacingEm = it) }
            }
            SwitchRow(
                title = "首行缩进",
                checked = settings.firstLineIndentEm > 0f,
                onCheckedChange = { enabled -> onAdjust { copy(firstLineIndentEm = if (enabled) 2f else 0f) } },
                position = SettingGroupPosition.Alone,
            )
            SwitchRow(
                title = "两端对齐",
                checked = settings.justify,
                onCheckedChange = { onAdjust { copy(justify = it) } },
                position = SettingGroupPosition.Last,
            )
        }
        ReaderGroup(title = "页面边距") {
            LayoutNumberRow("头部留白", settings, ReaderSettings::effectiveHeaderTopSpacingDp, -48f..48f, 1f, "dp", onPreview = onPreview, onCommit = onCommit) {
                copy(headerTopSpacingDp = it)
            }
            LayoutNumberRow("下边距", settings, ReaderSettings::marginVerticalDp, 0f..48f, 1f, "dp", onPreview = onPreview, onCommit = onCommit) {
                copy(marginVerticalDp = it)
            }
            LayoutNumberRow("左右边距", settings, ReaderSettings::marginHorizontalDp, 8f..48f, 1f, "dp", onPreview = onPreview, onCommit = onCommit) {
                copy(marginHorizontalDp = it)
            }
        }
        ReaderGroup(title = "章节标题") {
            PresetPopupRow("字号", TITLE_SCALE_OPTIONS, settings.titleScale, 0.05f) {
                onAdjust { copy(titleScale = it) }
            }
            PresetPopupRow("上间距", TITLE_TOP_OPTIONS, settings.effectiveTitleTopSpacingDp, 1f) {
                onAdjust { copy(titleTopSpacingDp = it) }
            }
        }
    }
}
internal fun ReaderSettings.resetTypography(): ReaderSettings {
    val defaults = ReaderSettings()
    return copy(
        fontSizeSp = defaults.fontSizeSp,
        bodyFontWeight = defaults.bodyFontWeight,
        lineSpacingMult = defaults.lineSpacingMult,
        paragraphSpacingEm = defaults.paragraphSpacingEm,
        firstLineIndentEm = defaults.firstLineIndentEm,
        justify = defaults.justify,
        titleScale = defaults.titleScale,
        letterSpacingEm = defaults.letterSpacingEm,
        headerTopSpacingDp = defaults.headerTopSpacingDp,
        titleTopSpacingDp = defaults.titleTopSpacingDp,
        marginVerticalDp = defaults.marginVerticalDp,
        marginHorizontalDp = defaults.marginHorizontalDp,
    )
}
@Composable
private fun LayoutNumberRow(
    label: String,
    settings: ReaderSettings,
    read: (ReaderSettings) -> Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    unit: String,
    decimals: Int = 0,
    onPreview: (ReaderSettings) -> Unit,
    onCommit: () -> Unit,
    write: ReaderSettings.(Float) -> ReaderSettings,
) {
    val locale = LocalLocale.current.platformLocale
    val value = read(settings)
    var pending by remember { mutableStateOf<Float?>(null) }
    val shown = pending ?: value
    val previewValue by rememberUpdatedState<(Float) -> Unit> { v -> onPreview(settings.write(v)) }
    LaunchedEffect(Unit) {
        snapshotFlow { pending }.filterNotNull().collect { v ->
            previewValue(v)
            delay(FONT_PREVIEW_INTERVAL_MS)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.listItemMinHeight)
            .padding(horizontal = Dimens.listHorizontal, vertical = Dimens.gapL),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.headline1,
                fontWeight = FontWeight.Medium,
            )
            Text(
                String.format(locale, "%.${decimals}f %s", shown, unit),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
        AppSlider(
            value = shown,
            valueRange = range,
            steps = ((range.endInclusive - range.start) / step).toInt() - 1,
            onValueChange = { v ->
                val snapped = ((v / step).roundToInt() * step)
                pending = ((snapped * 100).roundToInt() / 100f).coerceIn(range.start, range.endInclusive)
            },
            onValueChangeFinished = {
                pending?.let(previewValue)
                onCommit()
                pending = null
            },
            label = label,
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.gapXS),
        )
    }
}
@Composable
private fun MoreSettingsPage(
    settings: ReaderSettings,
    onUpdate: (ReaderSettings) -> Unit,
    textSelectionEnabled: Boolean,
    onTextSelectionChange: (Boolean) -> Unit,
    onSimplifiedChineseChange: (Boolean) -> Unit,
    orientation: ReaderOrientationSetting,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReaderGroup(title = "文字") {
            SwitchRow(
                title = "繁体转简体",
                checked = settings.simplifyChinese,
                onCheckedChange = onSimplifiedChineseChange,
                position = SettingGroupPosition.First,
            )
            SwitchRow(
                title = "原书文字颜色",
                subtitle = "保留电子书 CSS 标注的彩色文字，并按当前纸张颜色自动调整对比度",
                checked = settings.showBookTextColor,
                onCheckedChange = { onUpdate(settings.copy(showBookTextColor = it)) },
                position = SettingGroupPosition.Last,
            )
        }
        ReaderGroup(title = "显示") {
            SpinnerSettingRow(
                title = "屏幕方向",
                options = ReaderOrientation.entries.map { PickerOption(it.name, it.label) },
                selectedId = orientation.selected.name,
                onSelect = { orientation.onSelect(ReaderOrientation.valueOf(it.id)) },
                position = SettingGroupPosition.First,
                enabled = !orientation.systemManaged,
                enablePopupBackdrop = false,
            )
            SwitchRow(
                title = "阅读时显示系统状态栏",
                checked = settings.showStatusBar,
                onCheckedChange = { onUpdate(settings.copy(showStatusBar = it)) },
                position = SettingGroupPosition.Middle,
            )
            SwitchRow(
                title = "阅读时保持屏幕常亮",
                checked = settings.keepScreenOn,
                onCheckedChange = { onUpdate(settings.copy(keepScreenOn = it)) },
                position = SettingGroupPosition.Last,
            )
        }
        ReaderGroup(title = "操作手势") {
            SwitchRow(
                title = "长按选字",
                checked = textSelectionEnabled,
                onCheckedChange = onTextSelectionChange,
                position = SettingGroupPosition.First,
            )
            SwitchRow(
                title = "双指缩放调整字号",
                checked = settings.pinchFontSize,
                onCheckedChange = { onUpdate(settings.copy(pinchFontSize = it)) },
                position = SettingGroupPosition.Last,
            )
        }
        ReaderGroup(title = "内容加载") {
            SwitchRow(
                title = "正文显示图片",
                checked = settings.showImages,
                onCheckedChange = { onUpdate(settings.copy(showImages = it)) },
                position = SettingGroupPosition.First,
            )
        }
    }
}
@Composable
private fun ThemeSwatches(
    settings: ReaderSettings,
    onSelect: (String) -> Unit,
) {
    val custom = if (settings.theme.id == ReaderTheme.CUSTOM_ID) settings.theme else settings.customPaper
    val themes = ReaderTheme.ALL.map { settings.paperPreset(it) } + custom
    val selected = themes.indexOfFirst { it.id == settings.theme.id }
    val scroll = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 2).coerceAtLeast(0))
    LazyRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        state = scroll,
        contentPadding = PaddingValues(horizontal = Dimens.listHorizontal),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        items(themes.size, key = { themes[it].id }) { index ->
            val theme = themes[index]
            ThemeSwatch(
                theme = theme,
                selected = index == selected,
                onClick = { onSelect(theme.id) },
            )
        }
    }
}
@Composable
private fun ThemeSwatch(theme: ReaderTheme, selected: Boolean, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier.selectable(
            selected = selected,
            interactionSource = press,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
    ) {
        Box(
            Modifier
                .size(Dimens.swatch)
                .sinkOnPress(press)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            val scheme = MiuixTheme.colorScheme
            Box(
                Modifier.matchParentSize()
                    .clip(CircleShape)
                    .background(Color(theme.background))
                    .indication(press, LocalIndication.current)
                    .border(
                        width = if (selected) Dimens.strokeThick else Dimens.strokeThin,
                        color = if (selected) scheme.primary else scheme.dividerLine,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "文",
                    color = Color(theme.textColor),
                    style = MiuixTheme.textStyles.body2,
                )
            }
            if (selected) {
                Icon(
                    AppIcons.Ok,
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .size(Dimens.iconSm + Dimens.strokeThick * 2)
                        .background(readerCardColor(), CircleShape)
                        .padding(Dimens.strokeThick)
                        .background(scheme.primary, CircleShape)
                        .padding(Dimens.strokeThick),
                    tint = scheme.onPrimary,
                )
            }
        }
        Text(
            theme.label,
            style = MiuixTheme.textStyles.footnote2,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) MiuixTheme.colorScheme.primary
            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
private const val DISABLED_CONTENT_ALPHA = 0.38f
