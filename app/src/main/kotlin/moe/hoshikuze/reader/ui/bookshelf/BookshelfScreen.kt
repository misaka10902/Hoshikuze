package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.ui.components.TopBarGlassSlot
import android.os.SystemClock
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.onFloatingToolbarHeightChanged
import moe.hoshikuze.reader.ui.components.pageScroll
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.font.FontWeight
import moe.hoshikuze.reader.ui.components.FloatingGlassBar
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.state.ToggleableState
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppPopupAnchorBox
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarIcon
import moe.hoshikuze.reader.ui.components.TopBarIconRow
import moe.hoshikuze.reader.ui.components.TopBarSlotSwap
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.rememberTopBarTitleSwap
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.appTabRowWidth
import moe.hoshikuze.reader.ui.components.rememberListColumns
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import moe.hoshikuze.reader.ui.components.ContentListDefaults
import moe.hoshikuze.reader.ui.components.ContentListItem
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.components.settingsPageColor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import moe.hoshikuze.reader.util.BiometricAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import moe.hoshikuze.reader.ui.components.Motion
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicShelfItem
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.ui.components.SelectionAction
import moe.hoshikuze.reader.ui.components.SquircleCorners
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.CollectMessages
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.hoshikuze.reader.ui.components.sinkOnPress
internal class CoverAnchor {
    var coordinates: LayoutCoordinates? = null
    fun boundsInWindow(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInWindow()
}
private val ShelfListContentPadding = PaddingValues(start = Dimens.gapS, top = Dimens.gapS, end = Dimens.listHorizontal, bottom = Dimens.gapS)

@Composable
fun BookshelfScreen(
    onOpenBook: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenComic: (String) -> Unit,
    onOpenComicDetail: (String) -> Unit,
    onHiddenCollapsed: (hiddenIds: Set<String>) -> Unit,
    viewModel: BookshelfViewModel,
    bottomBar: @Composable () -> Unit = {},
    floatingAboveBarHeight: Dp = 0.dp,
    readerOpen: Boolean = false,
    onSelectionChange: (List<SelectionAction>?) -> Unit = {},
) {
    val openedAt = remember { SystemClock.elapsedRealtime() }
    val snapshot by viewModel.content.collectAsStateWithLifecycle()
    val allBooks = snapshot?.allBooks.orEmpty()
    val books = snapshot?.books.orEmpty()
    val groups = snapshot?.groups.orEmpty()
    val group = snapshot?.group
    val comics by viewModel.comics.collectAsStateWithLifecycle()
    val savedLayout by viewModel.layout.collectAsStateWithLifecycle()
    val layout = savedLayout ?: BookshelfLayout.GRID
    val shelfReady = snapshot?.let {
        when {
            it.allBooks.isEmpty() -> true
            it.allHidden -> true
            else -> savedLayout != null
        }
    } == true
    ReportDrawnWhen { shelfReady }
    LaunchedEffect(readerOpen) {
        if (!readerOpen) {
            delay((Motion.READER_EXIT_MS + Motion.PREDICTIVE_BACK_MS).toLong())
            viewModel.releaseShelfOrder()
        }
    }
    val windowSize = LocalWindowInfo.current.containerSize
    val titleLines = with(LocalDensity.current) {
        if (fontScale > 1f || windowSize.width.toDp() < 360.dp) 2 else 1
    }
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val showHidden by viewModel.showHidden.collectAsState()
    val shelfComics = if (!showHidden) comics.filter { it.inBookshelfGroup(group) } else emptyList()
    val selectedBooks = remember(books, selected, showHidden) {
        snapshot?.selectedBooks(selected, showHidden).orEmpty()
    }
    val selectedComics = remember(shelfComics, selected) {
        shelfComics.filter { BookshelfViewModel.COMIC_SELECTION_PREFIX + it.id in selected }
    }
    val selectedCount = selectedBooks.size + selectedComics.size
    val allSelected = remember(books, shelfComics, selected) {
        val ids = books.map { it.id } + shelfComics.map { BookshelfViewModel.COMIC_SELECTION_PREFIX + it.id }
        ids.isNotEmpty() && ids.all { it in selected }
    }
    val selectionMode by viewModel.editing.collectAsStateWithLifecycle()
    val titleSwap = rememberTopBarTitleSwap(
        normalTitle = "书架",
        editing = selectionMode,
        editingTitle = if (selectedCount > 0) "已选择${selectedCount}项" else "请选择项目",
    )
    var floatingToolbarHeight by remember { mutableStateOf(0.dp) }
    BackHandler(selectionMode) { viewModel.clearSelection() }
    var showGroupAssign by remember(showHidden) { mutableStateOf(false) }
    var confirmBatchDelete by remember(showHidden, selected) { mutableStateOf(false) }
    val currentOnSelectionChange by rememberUpdatedState(onSelectionChange)
    LaunchedEffect(selectionMode, selectedCount, showHidden) {
        if (!selectionMode) {
            currentOnSelectionChange(null)
            return@LaunchedEffect
        }
        currentOnSelectionChange(
            buildList {
                add(
                    SelectionAction("信息", AppIcons.Info, enabled = selectedCount == 1) {
                        val local = selectedBooks.firstOrNull()
                        val comic = selectedComics.firstOrNull()
                        viewModel.clearSelection()
                        when {
                            local != null -> onOpenDetail(local.id)
                            comic != null -> onOpenComicDetail(comic.id)
                        }
                    },
                )
                add(SelectionAction("分组", AppIcons.Folder, enabled = selectedCount > 0) { showGroupAssign = true })
                if (showHidden) {
                    add(SelectionAction("隐藏", AppIcons.Hide, enabled = selectedCount > 0) { viewModel.setHiddenSelected(true) })
                    add(SelectionAction("取消隐藏", AppIcons.Show, enabled = selectedCount > 0) { viewModel.setHiddenSelected(false) })
                }
                add(SelectionAction("移出书架", AppIcons.Delete, enabled = selectedCount > 0) { confirmBatchDelete = true })
            },
        )
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { currentOnSelectionChange(null) }
    }
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val watchedFolders by viewModel.watchedFolders.collectAsStateWithLifecycle()
    val scanningFolders by viewModel.scanningFolders.collectAsStateWithLifecycle()
    var showWatchedFolders by remember { mutableStateOf(false) }
    CollectMessages(viewModel.messages)
    val requireAuth by viewModel.hiddenRequireAuth.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as? androidx.fragment.app.FragmentActivity
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val listColumns = rememberListColumns()
    var scrollTopOnReveal by remember { mutableStateOf(false) }
    LaunchedEffect(scrollTopOnReveal, books) {
        if (scrollTopOnReveal && books.any { it.hidden }) {
            if (layout == BookshelfLayout.GRID) gridState.requestScrollToItem(0)
            else listState.requestScrollToItem(0)
            scrollTopOnReveal = false
        }
    }
    LaunchedEffect(showHidden) { if (!showHidden) scrollTopOnReveal = false }
    var groupSwitchFrom by remember { mutableStateOf<List<BookEntity>?>(null) }
    LaunchedEffect(groupSwitchFrom) {
        val from = groupSwitchFrom ?: return@LaunchedEffect
        withTimeoutOrNull(GROUP_SWITCH_WAIT_MS) { snapshotFlow { snapshot?.books.orEmpty() }.first { it !== from } }
        if (layout == BookshelfLayout.GRID) gridState.requestScrollToItem(0)
        else listState.requestScrollToItem(0)
        groupSwitchFrom = null
    }
    fun openHidden() {
        if (viewModel.openHiddenPanel()) scrollTopOnReveal = true
    }
    fun revealHidden() {
        val locked = requireAuth ?: return
        if (!locked) {
            openHidden()
            return
        }
        if (activity == null) return
        if (!BiometricAuth.isAvailable(context)) {
            openHidden()
            viewModel.messages.emit("这台设备没有设置锁屏，已跳过验证。不需要这把锁的话，可以在下方关掉它")
            return
        }
        scope.launch {
            when (val r = BiometricAuth.authenticate(activity, "查看隐藏的书")) {
                BiometricAuth.Result.Success -> openHidden()
                BiometricAuth.Result.Cancelled -> Unit
                is BiometricAuth.Result.Failed -> viewModel.messages.emit("验证失败: ${r.message}")
            }
        }
    }
    val currentOnHiddenCollapsed by rememberUpdatedState(onHiddenCollapsed)
    var wasShowingHidden by remember { mutableStateOf(showHidden) }
    LaunchedEffect(showHidden) {
        if (wasShowingHidden && !showHidden) {
            currentOnHiddenCollapsed(allBooks.filter { it.hidden }.mapTo(HashSet()) { it.id })
        }
        wasShowingHidden = showHidden
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.importBooks(uris) }
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(viewModel::scanFolder) }
    fun launchImport() {
        importLauncher.launch(
            arrayOf(
                "text/plain", "application/epub+zip", "application/octet-stream",
            )
        )
    }
    var importMenuExpanded by remember { mutableStateOf(false) }
    @Composable
    fun importMenu() = ImportBooksMenu(
        expanded = importMenuExpanded,
        onDismiss = { importMenuExpanded = false },
        onPickFiles = ::launchImport,
        onManageFolders = { showWatchedFolders = true },
        onPickFolder = { folderLauncher.launch(null) },
    )
    fun BookEntity.stillVisible() = showHidden || !hidden
    val allHidden = snapshot?.allHidden == true
    val showShelf = shelfReady && (allBooks.isNotEmpty() || comics.isNotEmpty()) && !allHidden
    val topBarScroll = rememberAppTopBarScroll()
    val shelfHeader: @Composable () -> Unit = {
        if (showShelf && groups.isNotEmpty()) {
            val chipOptions = listOf("全部") + groups + listOf("未分组")
            val selectedChip = when (group) {
                null -> 0
                BookshelfViewModel.UNGROUPED -> chipOptions.lastIndex
                else -> (groups.indexOf(group) + 1).coerceAtLeast(0)
            }
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                GlassScrollableTabRow(
                    tabs = chipOptions,
                    selectedIndex = selectedChip,
                    onSelect = { i ->
                        groupSwitchFrom = books
                        viewModel.setGroup(
                            when (i) {
                                0 -> null
                                chipOptions.lastIndex -> BookshelfViewModel.UNGROUPED
                                else -> groups[i - 1]
                            }
                        )
                    },
                    backdrop = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.gapS)
                        .appTabRowWidth(),
                    contentPadding = PaddingValues(horizontal = Dimens.gapM),
                    height = GlassTabRowDefaults.NeutralHeight,
                )
            }
        }
    }
    val pageColor = settingsPageColor()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        topBar = {
            AppTopBar(
                title = titleSwap.title,
                largeTitle = titleSwap.title,
                titleAlpha = { titleSwap.alpha },
                scrollBehavior = topBarScroll,
                containerColor = pageColor,
                modifier = Modifier
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = { if (showHidden) viewModel.collapseHiddenAll() else revealHidden() },
                    ),
                navigationIcon = {
                    TopBarSlotSwap(
                        selecting = selectionMode,
                        align = Alignment.CenterStart,
                        normal = {},
                        selectingContent = {
                            TopBarGlassAction(
                                symbol = TopBarSymbols.Close,
                                description = "退出多选",
                                onClick = viewModel::clearSelection,
                            )
                        },
                    )
                },
                bottomContent = shelfHeader,
            ) {
                TopBarSlotSwap(
                    selecting = selectionMode,
                    normal = {
                        TopBarIconRow {
                            TopBarGlassSlot(
                                onClick = viewModel::toggleLayout,
                                enabled = showShelf,
                            ) {
                                TopBarIcon(
                                    symbol = if (layout == BookshelfLayout.GRID) TopBarSymbols.GridView else TopBarSymbols.ListView,
                                    contentDescription = if (layout == BookshelfLayout.GRID) "切换为列表布局" else "切换为网格布局",
                                )
                            }
                            AppPopupAnchorBox {
                                TopBarGlassSlot(
                                    onClick = { importMenuExpanded = true },
                                    enabled = !importing,
                                ) {
                                    if (importing) {
                                        AppLoadingIndicator(
                                            color = LocalContentColor.current,
                                            size = Dimens.buttonSpinner,
                                        )
                                    } else {
                                        TopBarIcon(TopBarSymbols.Add, contentDescription = "导入本地书")
                                    }
                                }
                                importMenu()
                            }
                        }
                    },
                    selectingContent = {
                        val canSelectAll = books.isNotEmpty() || shelfComics.isNotEmpty()
                        TopBarGlassAction(
                            symbol = TopBarSymbols.SelectAll,
                            description = if (allSelected) "取消全选" else "全选",
                            enabled = canSelectAll,
                            tint = when {
                                !canSelectAll -> MiuixTheme.colorScheme.disabledOnSecondaryVariant
                                allSelected -> MiuixTheme.colorScheme.primary
                                else -> MiuixTheme.colorScheme.onSurface
                            },
                            onClick = viewModel::toggleSelectAll,
                        )
                    },
                )
            }
        },
        bottomBar = bottomBar,
        floatingToolbar = {
            Column(
                modifier = Modifier.padding(bottom = floatingAboveBarHeight)
                    .onFloatingToolbarHeightChanged { floatingToolbarHeight = it },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HiddenCapsule(
                    visible = showHidden && showShelf && !selectionMode,
                    requireAuth = requireAuth == true,
                    onToggleAuth = { viewModel.setHiddenRequireAuth(it) },
                    onCollapse = { viewModel.collapseHiddenAll() },
                )
            }
        },
    ) { padding ->
        if (!shelfReady) return@AppScaffold
        if (!showShelf) {
            EmptyState(
                EmptyStateKind.ShelfEmpty,
                modifier = Modifier.padding(padding),
            )
        } else {
            val topInset = padding.calculateTopPadding()
            val contentTopGap = Dimens.gapM
            val bottomInset = padding.calculateBottomPadding() + floatingToolbarHeight +
                if (selectionMode) GlassNavigationBarDefaults.Height + Dimens.gapS else 0.dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.horizontalOnly()),
            ) {
                val motionOn = animationsEnabled()
                val motion = AppTheme.motionScheme
                fun longPress(book: BookEntity) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (selectionMode) viewModel.toggleSelect(book.id) else viewModel.startSelection(book.id)
                }
                fun clickComic(comic: ComicShelfItem) {
                    val key = BookshelfViewModel.COMIC_SELECTION_PREFIX + comic.id
                    if (selectionMode) viewModel.toggleSelect(key) else onOpenComic(comic.id)
                }
                fun longPressComic(comic: ComicShelfItem) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val key = BookshelfViewModel.COMIC_SELECTION_PREFIX + comic.id
                    if (selectionMode) viewModel.toggleSelect(key) else viewModel.startSelection(key)
                }
                fun click(book: BookEntity) {
                    if (selectionMode) viewModel.toggleSelect(book.id)
                    else {
                        viewModel.freezeShelfOrder(books)
                        onOpenBook(book.id)
                    }
                }
                when {
                    layout == BookshelfLayout.GRID -> LazyVerticalGrid(
                        columns = ShelfGridCells,
                        modifier = Modifier
                            .fillMaxSize()
                            .pageScroll(),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = Dimens.gapM,
                            end = Dimens.gapM,
                            top = topInset + contentTopGap,
                            bottom = Dimens.gapXL + bottomInset,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        overscrollEffect = null,
                    ) {
                        items(books, key = { it.id }) { book ->
                            Box(
                                Modifier.animateItem(
                                    fadeInSpec = if (motionOn) motion.defaultEffectsSpec() else null,
                                    placementSpec = if (motionOn) motion.defaultSpatialSpec() else null,
                                    fadeOutSpec = if (motionOn) motion.fastEffectsSpec() else null,
                                ),
                            ) {
                                BookCard(
                                    book = book,
                                    selected = book.id in selected,
                                    selectionMode = selectionMode,
                                    titleLines = titleLines,
                                    onClick = { _ -> click(book) },
                                    onLongClick = { longPress(book) },
                                )
                            }
                        }
                        items(shelfComics, key = { "comic-${it.id}" }) { comic ->
                            Box(
                                Modifier.animateItem(
                                    fadeInSpec = if (motionOn) motion.defaultEffectsSpec() else null,
                                    placementSpec = if (motionOn) motion.defaultSpatialSpec() else null,
                                    fadeOutSpec = if (motionOn) motion.fastEffectsSpec() else null,
                                ),
                            ) {
                                ComicShelfCard(
                                    comic = comic,
                                    selected = BookshelfViewModel.COMIC_SELECTION_PREFIX + comic.id in selected,
                                    selectionMode = selectionMode,
                                    titleLines = titleLines,
                                    onClick = { clickComic(comic) },
                                    onLongClick = { longPressComic(comic) },
                                )
                            }
                        }
                    }
                    else -> {
                        val bookRows = remember(books, listColumns) { books.chunked(listColumns) }
                        val comicRows = remember(shelfComics, listColumns) { shelfComics.chunked(listColumns) }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .pageScroll(),
                            state = listState,
                            contentPadding = PaddingValues(
                                start = Dimens.gapM,
                                end = Dimens.gapM,
                                top = topInset + contentTopGap,
                                bottom = Dimens.gapXL + bottomInset,
                            ),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
                            overscrollEffect = null,
                        ) {
                            itemsIndexed(bookRows, key = { _, row -> "row-${row.first().id}" }) { _, row ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                                ) {
                                    row.forEach { book ->
                                        Box(
                                            Modifier.weight(1f).animateItem(
                                                fadeInSpec = if (motionOn) motion.defaultEffectsSpec() else null,
                                                placementSpec = if (motionOn) motion.defaultSpatialSpec() else null,
                                                fadeOutSpec = if (motionOn) motion.fastEffectsSpec() else null,
                                            ),
                                        ) {
                                            BookShelfListRow(
                                                book = book,
                                                selected = book.id in selected,
                                                selectionMode = selectionMode,
                                                onClick = { _ -> click(book) },
                                                onLongClick = { longPress(book) },
                                            )
                                        }
                                    }
                                    repeat(listColumns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            itemsIndexed(comicRows, key = { _, row -> "comic-row-${row.first().id}" }) { _, row ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                                ) {
                                    row.forEach { comic ->
                                        Box(
                                            Modifier.weight(1f).animateItem(
                                                fadeInSpec = if (motionOn) motion.defaultEffectsSpec() else null,
                                                placementSpec = if (motionOn) motion.defaultSpatialSpec() else null,
                                                fadeOutSpec = if (motionOn) motion.fastEffectsSpec() else null,
                                            ),
                                        ) {
                                            ComicShelfListRow(
                                                comic = comic,
                                                selected = BookshelfViewModel.COMIC_SELECTION_PREFIX + comic.id in selected,
                                                selectionMode = selectionMode,
                                                onClick = { clickComic(comic) },
                                                onLongClick = { longPressComic(comic) },
                                            )
                                        }
                                    }
                                    repeat(listColumns - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showWatchedFolders) {
        WatchedFoldersSheet(watchedFolders, viewModel::setWatchedFolderEnabled, viewModel::removeWatchedFolder,
            onScan = { viewModel.scanWatchedFolders(manual = true) }, scanning = scanningFolders,
            onDismiss = { showWatchedFolders = false })
    }
    FolderImportHost(viewModel)
    if (showGroupAssign && selectionMode) {
        ShelfGroupsSheet(
            groupNames = selectedBooks.map { it.groupName } + selectedComics.map { it.groupName },
            groups = groups,
            onDismiss = { showGroupAssign = false },
            onSave = { changes -> viewModel.editGroups(changes) },
        )
    }
    if (confirmBatchDelete) {
        RemoveFromShelfDialog(
            titles = selectedBooks.map { it.displayTitle } + selectedComics.map { it.title },
            onDismiss = { confirmBatchDelete = false },
            onRemove = {
                viewModel.removeBooks(selectedBooks.map { it.id })
                viewModel.removeComics(selectedComics.map { it.id })
                confirmBatchDelete = false
            },
        )
    }
}
@Composable
private fun BookShelfListRow(
    book: BookEntity,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cover = remember { CoverAnchor() }
    val leadingContent: @Composable () -> Unit = {
        BookShelfListLeading(
            book = book,
            selectionMode = selectionMode,
            anchor = cover,
        )
    }
    val trailingContent: (@Composable () -> Unit)? = if (selectionMode) {
        {
            Checkbox(
                state = ToggleableState(selected),
                onClick = null,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    } else {
        null
    }
    val supportingContent: (@Composable () -> Unit)? = if (book.author.isNotBlank()) {
        {
            Text(book.author, style = ContentListDefaults.supportingStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        null
    }
    val headline: @Composable () -> Unit = {
        Text(book.displayTitle, style = ContentListDefaults.titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val colors = ContentListDefaults.plainColors(containerColor = settingsCardColor())
    val corners = SquircleCorners.all(AppShapes.radiusLarge)
    ContentListItem(
        onClick = { onClick(cover.boundsInWindow()) },
        onLongClick = onLongClick,
        modifier = modifier,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        supportingContent = supportingContent,
        contentPadding = ShelfListContentPadding,
        colors = colors,
        corners = corners,
        content = headline,
    )
}
@Composable
private fun BookShelfListLeading(
    book: BookEntity,
    selectionMode: Boolean,
    anchor: CoverAnchor,
) {
    Box(
        Modifier
            .width(Dimens.coverThumbWidth)
            .height(Dimens.coverThumbHeight),
    ) {
        BookCover(
            coverModel = book.displayCoverPath,
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { anchor.coordinates = it },
            fixedSize = DpSize(Dimens.coverThumbWidth, Dimens.coverThumbHeight),
            contentDescription = null,
        )
        if (book.hidden) {
            Icon(
                AppIcons.Hide,
                contentDescription = "已隐藏",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimens.gapXS)
                    .size(Dimens.iconSm),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookCard(
    book: BookEntity,
    selected: Boolean,
    selectionMode: Boolean,
    titleLines: Int,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cover = remember { CoverAnchor() }
    val press = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sinkOnPress(press)
            .semantics(mergeDescendants = true) {
                if (selectionMode) {
                    role = Role.Checkbox
                    this.selected = selected
                }
            }
            .combinedClickable(
                interactionSource = press,
                indication = null,
                role = if (selectionMode) null else Role.Button,
                onClick = { onClick(cover.boundsInWindow()) },
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f),
        ) {
            BookCover(
                coverModel = book.displayCoverPath,
                modifier = Modifier
                    .fillMaxSize()
                    .onPlaced { cover.coordinates = it },
                contentDescription = null,
            )
            if (book.hidden) {
                Icon(
                    AppIcons.Hide,
                    contentDescription = "已隐藏",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(Dimens.gapXS)
                        .size(Dimens.iconSm),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (selectionMode) {
                Checkbox(
                    state = ToggleableState(selected),
                    onClick = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.gapXS)
                        .clearAndSetSemantics {},
                )
            }
        }
        Text(
            book.displayTitle,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.gapXS),
        )
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComicShelfCard(
    comic: ComicShelfItem,
    selected: Boolean,
    selectionMode: Boolean,
    titleLines: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .sinkOnPress(press)
            .semantics(mergeDescendants = true) {
                if (selectionMode) {
                    role = Role.Checkbox
                    this.selected = selected
                }
            }
            .combinedClickable(
                interactionSource = press,
                indication = null,
                role = if (selectionMode) null else Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f),
        ) {
            BookCover(
                coverModel = comic.coverUrl.takeIf { it.isNotBlank() },
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                headers = CopyMangaImageHeaders,
            )
            if (selectionMode) {
                Checkbox(
                    state = ToggleableState(selected),
                    onClick = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(Dimens.gapXS)
                        .clearAndSetSemantics {},
                )
            }
        }
        Text(
            comic.title,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = titleLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.gapXS),
        )
    }
}
@Composable
private fun ComicShelfListRow(
    comic: ComicShelfItem,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val supporting: (@Composable () -> Unit)? = comic.author.takeIf { it.isNotBlank() }?.let { author ->
        {
            Text(author, style = ContentListDefaults.supportingStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val trailing: (@Composable () -> Unit)? = if (selectionMode) {
        {
            Checkbox(
                state = ToggleableState(selected),
                onClick = null,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    } else null
    val content: @Composable () -> Unit = {
        Text(
            comic.title,
            style = ContentListDefaults.titleStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val colors = ContentListDefaults.plainColors(containerColor = settingsCardColor())
    val corners = SquircleCorners.all(AppShapes.radiusLarge)
    ContentListItem(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        leadingContent = {
            BookCover(
                coverModel = comic.coverUrl.takeIf { it.isNotBlank() },
                modifier = Modifier.width(Dimens.coverThumbWidth).height(Dimens.coverThumbHeight),
                fixedSize = DpSize(Dimens.coverThumbWidth, Dimens.coverThumbHeight),
                contentDescription = null,
                headers = CopyMangaImageHeaders,
            )
        },
        trailingContent = trailing,
        supportingContent = supporting,
        contentPadding = ShelfListContentPadding,
        colors = colors,
        corners = corners,
        content = content,
    )
}
@Composable
private fun HiddenCapsule(
    visible: Boolean,
    requireAuth: Boolean,
    onToggleAuth: (Boolean) -> Unit,
    onCollapse: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    FloatingGlassBar(visible = visible) {
        val context = LocalContext.current
        var biometricAvailable by remember(context) { mutableStateOf(BiometricAuth.isAvailable(context)) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            biometricAvailable = BiometricAuth.isAvailable(context)
        }
        val toggleEnabled = biometricAvailable || requireAuth
        val text = scheme.onSurface
        val summary = scheme.onSurfaceVariantSummary
        Row(
            Modifier.padding(start = Dimens.gapL, end = Dimens.gapXS),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AppIcons.Unlock,
                contentDescription = null,
                tint = text,
                modifier = Modifier.size(Dimens.iconSm),
            )
            Text(
                "隐藏区",
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = text,
                maxLines = 1,
                modifier = Modifier.padding(start = Dimens.gapXS),
            )
            VerticalDivider(
                Modifier
                    .padding(horizontal = Dimens.gapM)
                    .height(Dimens.iconSm),
            )
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = Dimens.touchTarget)
                    .squircleClip(AppShapes.radiusMedium)
                    .toggleable(
                        value = requireAuth,
                        enabled = toggleEnabled,
                        role = Role.Switch,
                        onValueChange = onToggleAuth,
                    )
                    .padding(horizontal = Dimens.gapS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            ) {
                Text(
                    when {
                        biometricAvailable -> "展开需验证"
                        requireAuth -> "未设锁屏，验证暂不生效"
                        else -> "无法上锁"
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = if (biometricAvailable) text else summary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Switch(
                    checked = requireAuth,
                    enabled = toggleEnabled,
                    onCheckedChange = null,
                )
            }
            AppIconButton(onClick = onCollapse) {
                Icon(AppIcons.Close, contentDescription = "收起隐藏区")
            }
        }
    }
}
private const val GROUP_SWITCH_WAIT_MS = 500L
