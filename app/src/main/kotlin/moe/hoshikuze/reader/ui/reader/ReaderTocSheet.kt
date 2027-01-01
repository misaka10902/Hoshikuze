package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.TopBarIconRow
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.data.prefs.BookTocRule
import moe.hoshikuze.reader.data.repo.ChineseConverter
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppSheetScope
import moe.hoshikuze.reader.ui.components.AppDropdownMenu
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppMenuItem
import moe.hoshikuze.reader.ui.components.AppPopupAnchorBox
import moe.hoshikuze.reader.ui.components.AppTextTabs
import moe.hoshikuze.reader.ui.components.appTabRowWidth
import moe.hoshikuze.reader.ui.components.ChapterListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.FastScroller
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.bottomBarEnter
import moe.hoshikuze.reader.ui.components.bottomBarExit
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAnimatorDurationScale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun ReaderTocSheet(
    toc: List<TocItem>,
    chapterCount: Int,
    simplifyChinese: Boolean,
    current: Int,
    position: TocReadingPosition?,
    bookmarks: ReaderBookmarksUi,
    openBookmarks: Boolean,
    pageBackdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    onSelect: (TocItem) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = if (openBookmarks) 1 else 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { tab = it }
    }
    val entries = toc
    val bookmarkState = remember { BookmarkListState() }
    val hasHierarchy = remember(entries) { entries.any { it.depth > 0 } }
    val parseVolumes = !hasHierarchy
    val rawTitles = remember(entries, parseVolumes, simplifyChinese) {
        if (parseVolumes || simplifyChinese) entries.map(TocItem::title) else emptyList()
    }
    val converter = koinInject<ChineseConverter>()
    val simplifiedTitles = if (simplifyChinese && rawTitles.isNotEmpty()) key(rawTitles) {
        produceState<List<String>?>(null) {
            value = withContext(Dispatchers.Default) {
                rawTitles.map { title ->
                    ensureActive()
                    converter.toSimplified(title)
                }
            }
        }.value
    } else null
    val titles = simplifiedTitles ?: rawTitles
    val volumes = remember(titles, parseVolumes) { if (parseVolumes) tocVolumes(titles) else emptyList() }
    val currentIndex = remember(entries, current, position) { currentTocIndex(entries, current, position) }
    val currentKey = entries.getOrNull(currentIndex)?.key
    val shown = remember(entries, volumes, simplifiedTitles) {
        displayToc(entries, volumes, BookTocRule.GROUP_VOLUMES, titles = simplifiedTitles)
    }
    val sections = remember(shown) { groupTocSections(shown) }
    val blocks = remember(sections) { tocBlocks(sections) }
    val itemOfSection = remember(sections, blocks) { sectionItemStarts(sections, blocks) }
    val sectionOfRow = remember(sections, shown.size) {
        IntArray(shown.size).also { out ->
            for (i in sections.indices) {
                val s = sections[i]
                for (r in s.rows.indices) out[s.rowStart + r] = i
            }
        }
    }
    val currentSection = sectionOfRow.getOrNull(currentIndex) ?: -1
    val rowHeightPx = with(LocalDensity.current) { Dimens.touchTarget.roundToPx() }
    val firstRow = (currentIndex - TOC_ROWS_ABOVE_CURRENT).coerceAtLeast(0)
    val firstSection = sectionOfRow.getOrNull(firstRow).takeIf { it != null && it >= 0 } ?: 0
    val initialItem = itemOfSection.getOrElse(firstSection) { 0 }
    val currentItem = itemOfSection.getOrElse(currentSection) { 0 }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialItem)
    val motionScale = rememberAnimatorDurationScale()
    val stageOpening = !openBookmarks && motionScale >= 1f
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var tocHeight by remember(entries.size, simplifyChinese, configuration) { mutableStateOf(0.dp) }
    val firstListLayout = remember(listState) { CompletableDeferred<Unit>() }
    val openingRows = remember {
        mutableIntStateOf(if (stageOpening && shown.size > TOC_OPEN_NEXT_ROWS) TOC_OPEN_INITIAL_ROWS else TOC_OPEN_ALL_ROWS)
    }
    val staging = stageOpening && openingRows.intValue != TOC_OPEN_ALL_ROWS
    val lockHeight = !staging && tocHeight > 0.dp
    LaunchedEffect(stageOpening, listState) {
        if (stageOpening && openingRows.intValue != TOC_OPEN_ALL_ROWS) {
            firstListLayout.await()
            withFrameNanos { }
            openingRows.intValue = TOC_OPEN_NEXT_ROWS
            withFrameNanos { }
        }
        openingRows.intValue = TOC_OPEN_ALL_ROWS
        if (currentSection > 0) {
            firstListLayout.await()
            withFrameNanos { }
            if (listState.firstVisibleItemIndex == initialItem && listState.firstVisibleItemScrollOffset == 0 &&
                !listState.isScrollInProgress && !listState.tocSectionVisible(blocks, currentSection)
            ) {
                listState.requestScrollToItem(currentItem, listState.tocScrollOffset(rowHeightPx))
            }
        }
    }
    val scrollOffset = remember(pagerState, listState, bookmarkState) {
        {
            val s = if (pagerState.currentPage == 0) listState else bookmarkState.list
            s.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val scrolled by remember(scrollOffset) {
        derivedStateOf { scrollOffset() > 0.5f }
    }
    var showOrder by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (tab != 1) showOrder = false
    }
    val sheetScheme = rememberReaderControls(onCard = false)
    val textStyles = MiuixTheme.textStyles
    val tabTitles = remember { listOf("目录", "书签") }
    val latestBackdrop = rememberUpdatedState(pageBackdrop)
    val latestBookmarks = rememberUpdatedState(bookmarks)
    val startAction: @Composable AppSheetScope.() -> Unit = {
        TopBarGlassAction(
            symbol = TopBarSymbols.Close,
            description = "关闭目录",
            onClick = { dismiss() },
        )
    }
    val endAction: @Composable AppSheetScope.() -> Unit = {
        TocSheetTopActions(
            visible = tab == 1,
            bookmarks = latestBookmarks.value,
            bookmarkState = bookmarkState,
            showOrder = showOrder,
            onShowOrderChange = { showOrder = it },
        )
    }
    val headerBottomContent: @Composable () -> Unit = remember {
        {
            val backdrop = latestBackdrop.value
            if (backdrop != null) {
                GlassSegmentedTabRow(
                    tabs = tabTitles,
                    selectedIndex = tab,
                    onSelect = { index ->
                        coroutineScope.launch { pagerState.springAnimateToPage(index) }
                    },
                    backdrop = backdrop,
                    surfaceAlpha = if (scrolled) 1f else 0f,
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
                    selectedIndex = tab,
                    onSelect = { index ->
                        coroutineScope.launch { pagerState.springAnimateToPage(index) }
                    },
                    fillWidth = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp),
                )
            }
        }
    }
    MiuixTheme(colors = sheetScheme, textStyles = textStyles) {
        AppBottomSheet(
            onDismissRequest = onDismiss,
            title = "目录与书签",
            renderInRootScaffold = false,
            progressiveHeader = true,
            immersive = true,
            scrollOffset = { scrollOffset() },
            startAction = startAction,
            endAction = endAction,
            headerBottomContent = headerBottomContent,
        ) {
            val topPad = LocalAppSheetTopInset.current
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (lockHeight) Modifier.height(tocHeight) else Modifier),
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = PagerNavigationSpringSpec,
                ),
                overscrollEffect = null,
                beyondViewportPageCount = 1,
            ) { page ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (page == 1) {
                                if (lockHeight) Modifier.fillMaxHeight() else Modifier
                            } else {
                                Modifier.onSizeChanged { size ->
                                    if (!stageOpening || openingRows.intValue == TOC_OPEN_ALL_ROWS) {
                                        tocHeight = with(density) { size.height.toDp() }
                                    }
                                }
                            },
                        )
                        .padding(horizontal = 12.dp),
                ) {
                    if (page == 1) {
                        ReaderBookmarkList(
                            bookmarks,
                            bookmarkState,
                            topPadding = topPad,
                            modifier = if (lockHeight) Modifier.fillMaxHeight() else Modifier,
                        )
                    } else {
                        TocPage(
                            chapterCount = chapterCount,
                            shown = shown,
                            blocks = blocks,
                            listState = listState,
                            current = current,
                            currentKey = currentKey,
                            currentSection = currentSection,
                            currentItem = currentItem,
                            openingRows = openingRows,
                            stageOpening = stageOpening,
                            animate = motionScale != 0f,
                            onListMeasured = { firstListLayout.complete(Unit) },
                            topPadding = topPad,
                            onSelect = onSelect,
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun TocSheetTopActions(
    visible: Boolean,
    bookmarks: ReaderBookmarksUi,
    bookmarkState: BookmarkListState,
    showOrder: Boolean,
    onShowOrderChange: (Boolean) -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "tocSheetTopActions",
    )
    val saved = bookmarks.pageSaved
    val canAdd = bookmarks.canAdd && !saved
    TopBarIconRow(
        modifier = Modifier
            .then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
            .graphicsLayer {
                this.alpha = alpha
                val scale = 0.92f + 0.08f * alpha
                scaleX = scale
                scaleY = scale
            },
    ) {
        AppPopupAnchorBox {
            TopBarGlassAction(
                symbol = TopBarSymbols.Sort,
                description = "书签排序",
                onClick = { if (visible) onShowOrderChange(true) },
            )
            AppDropdownMenu(
                expanded = showOrder && visible,
                onDismissRequest = { onShowOrderChange(false) },
                items = bookmarkOrders.mapIndexed { index, label ->
                    AppMenuItem(label, selected = (if (bookmarkState.readingOrder) 1 else 0) == index, onClick = {
                        onShowOrderChange(false)
                        if (bookmarkState.readingOrder != (index == 1)) {
                            bookmarkState.readingOrder = index == 1
                            bookmarkState.list.requestScrollToItem(0)
                        }
                    })
                },
            )
        }
        TopBarGlassAction(
            symbol = if (saved) TopBarSymbols.Ok else TopBarSymbols.Add,
            description = if (saved) "本页已添加书签" else "添加书签",
            onClick = { if (visible && canAdd) bookmarks.onAdd() },
            enabled = canAdd,
            tint = if (saved) {
                MiuixTheme.colorScheme.primary
            } else if (canAdd) {
                MiuixTheme.colorScheme.onSurface
            } else {
                MiuixTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            },
        )
    }
}
internal val bookmarkOrders = listOf("按添加时间", "按阅读顺序")
private data class TocSection(
    val heading: String?,
    val rows: List<TocDisplayRow>,
    val rowStart: Int,
) {
}
private fun groupTocSections(rows: List<TocDisplayRow>): List<TocSection> {
    if (rows.isEmpty()) return emptyList()
    val out = mutableListOf<TocSection>()
    var start = 0
    var heading = rows.first().volumeHeading
    for (i in 1..rows.lastIndex) {
        val next = rows[i].volumeHeading
        if (next != null) {
            out += TocSection(heading, rows.subList(start, i), start)
            start = i
            heading = next
        }
    }
    out += TocSection(heading, rows.subList(start, rows.size), start)
    return out
}
internal data class TocBlock(
    val heading: String?,
    val rows: List<TocDisplayRow>,
    val sectionIndex: Int,
)
private const val TOC_CHUNK_ROWS = 64
private fun tocBlocks(sections: List<TocSection>): List<TocBlock> = buildList {
    for (i in sections.indices) {
        val section = sections[i]
        if (section.rows.size <= TOC_CHUNK_ROWS) {
            add(TocBlock(section.heading, section.rows, i))
        } else {
            var from = 0
            var part = 0
            while (from < section.rows.size) {
                val to = minOf(from + TOC_CHUNK_ROWS, section.rows.size)
                add(TocBlock(if (part == 0) section.heading else null, section.rows.subList(from, to), i))
                from = to
                part++
            }
        }
    }
}
private fun sectionItemStarts(sections: List<TocSection>, blocks: List<TocBlock>): IntArray {
    val out = IntArray(sections.size)
    var prev = -1
    for (i in blocks.indices) {
        val s = blocks[i].sectionIndex
        if (s != prev) {
            out[s] = i
            prev = s
        }
    }
    return out
}
@Composable
private fun TocPage(
    chapterCount: Int,
    shown: List<TocDisplayRow>,
    blocks: List<TocBlock>,
    listState: LazyListState,
    current: Int,
    currentKey: Int?,
    currentSection: Int,
    currentItem: Int,
    openingRows: IntState,
    stageOpening: Boolean,
    animate: Boolean,
    onListMeasured: () -> Unit,
    topPadding: Dp,
    onSelect: (TocItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val bottomInset = LocalSheetContentBottomInset.current
    if (shown.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = topPadding, bottom = bottomInset)) {
            EmptyState(
                EmptyStateKind.NoChapters,
                modifier = Modifier.fillMaxWidth().height(Dimens.sheetPlaceholderHeight),
            )
        }
    } else {
        val canStage = stageOpening && shown.size > TOC_OPEN_NEXT_ROWS
        val opening by remember(openingRows) {
            derivedStateOf(structuralEqualityPolicy()) { openingRows.intValue != TOC_OPEN_ALL_ROWS }
        }
        val currentOffscreen by remember(listState, blocks, currentSection) {
            derivedStateOf(structuralEqualityPolicy()) {
                listState.layoutInfo.visibleItemsInfo.isNotEmpty() && !listState.tocSectionVisible(blocks, currentSection)
            }
        }
        val locatorVisible = currentSection >= 0 && currentOffscreen && (!canStage || !opening)
        val locatorTransition = remember { MutableTransitionState(false) }
        locatorTransition.targetState = locatorVisible
        var locatorHeight by remember { mutableStateOf(Dimens.touchTarget) }
        val listBottom = if (locatorVisible || locatorTransition.currentState || !locatorTransition.isIdle) {
            bottomInset + locatorHeight + Dimens.gapM
        } else bottomInset
        Box(Modifier.fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (canStage) Modifier.openingTocViewport(openingRows) else Modifier)
                    .onSizeChanged { onListMeasured() }
                    .pageScroll(),
                contentPadding = PaddingValues(top = topPadding, bottom = listBottom),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                overscrollEffect = null,
            ) {
                itemsIndexed(blocks, key = { _, block -> "toc-${block.sectionIndex}-${block.rows.first().item.key}" }) { blockIndex, block ->
                    Column {
                        if (block.heading != null) {
                            SmallTitle(
                                block.heading,
                                modifier = Modifier.semantics { heading() },
                                insideMargin = PaddingValues(
                                    start = Dimens.listHorizontal,
                                    end = Dimens.listHorizontal,
                                    top = if (blockIndex == 0) 0.dp else Dimens.gapS,
                                    bottom = 0.dp,
                                ),
                            )
                        }
                        ReaderGroup {
                            block.rows.forEach { row ->
                                val item = row.item
                                ChapterListItem(
                                    title = row.title,
                                    selected = item.key == currentKey,
                                    read = item.index < current,
                                    onClick = { onSelect(item) },
                                    titleIndent = Dimens.gapM * item.depth.coerceIn(0, 4),
                                    readerTocStyle = true,
                                )
                            }
                        }
                    }
                }
            }
            FastScroller(
                state = listState,
                itemCount = blocks.size,
                label = { blocks.getOrNull(it)?.rows?.firstOrNull()?.title.orEmpty() },
                detail = { row ->
                    val index = blocks.getOrNull(row)?.rows?.firstOrNull()?.item?.index ?: -1
                    "全书${tocChapterPercent(index, chapterCount)}%"
                },
                contentPadding = PaddingValues(bottom = bottomInset),
                modifier = Modifier.matchParentSize(),
            )
            val rowHeightPx = with(LocalDensity.current) { Dimens.touchTarget.roundToPx() }
            CurrentChapterPill(
                visibility = locatorTransition,
                listState = listState,
                currentPos = currentItem,
                onHeightChange = { locatorHeight = it },
                onClick = {
                    scope.launch {
                        val offset = listState.tocScrollOffset(rowHeightPx)
                        if (animate) listState.animateScrollToItem(currentItem, offset)
                        else listState.scrollToItem(currentItem, offset)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomInset),
            )
        }
    }
}
private fun Modifier.openingTocViewport(openingRows: IntState): Modifier = layout { measurable, constraints ->
    val rows = openingRows.intValue
    val cap = if (rows == TOC_OPEN_ALL_ROWS) constraints.maxHeight else (Dimens.touchTarget * rows).roundToPx()
    val maxHeight = cap.coerceIn(constraints.minHeight, constraints.maxHeight)
    val list = measurable.measure(constraints.copy(maxHeight = maxHeight))
    layout(list.width, list.height) { list.placeRelative(0, 0) }
}
private const val TOC_OPEN_INITIAL_ROWS = 3
private const val TOC_OPEN_NEXT_ROWS = 5
private const val TOC_OPEN_ALL_ROWS = Int.MAX_VALUE
@Composable
private fun CurrentChapterPill(
    visibility: MutableTransitionState<Boolean>,
    listState: LazyListState,
    currentPos: Int,
    onHeightChange: (Dp) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visibleState = visibility,
        modifier = modifier,
        enter = bottomBarEnter(),
        exit = bottomBarExit(),
    ) {
        val scheme = MiuixTheme.colorScheme
        val density = LocalDensity.current
        val above by remember(listState, currentPos) {
            derivedStateOf(structuralEqualityPolicy()) { currentPos < listState.firstVisibleItemIndex }
        }
        Row(
            Modifier
                .onSizeChanged { onHeightChange(with(density) { it.height.toDp() }) }
                .heightIn(min = Dimens.touchTarget)
                .squircleSurface(scheme.primary, Dimens.touchTarget / 2)
                .clickable(enabled = visibility.targetState, role = Role.Button, onClick = onClick)
                .padding(horizontal = Dimens.gapL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
        ) {
            Icon(
                if (above) AppIcons.ExpandLess else AppIcons.ExpandMore,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(Dimens.iconSm),
            )
            Text(
                "定位当前章",
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = scheme.onPrimary,
            )
        }
    }
}
private fun LazyListState.tocSectionVisible(blocks: List<TocBlock>, currentSection: Int): Boolean {
    val layout = layoutInfo
    val end = (layout.viewportEndOffset - layout.afterContentPadding).coerceAtLeast(1)
    return layout.visibleItemsInfo.any {
        it.index < blocks.size && blocks[it.index].sectionIndex == currentSection && it.offset < end
    }
}
private fun LazyListState.tocScrollOffset(rowHeightPx: Int): Int {
    val layout = layoutInfo
    return tocScrollOffset(layout.viewportEndOffset - layout.afterContentPadding, rowHeightPx)
}
internal fun tocScrollOffset(usableHeightPx: Int, rowHeightPx: Int): Int =
    -minOf((usableHeightPx - rowHeightPx).coerceAtLeast(0) / 2, rowHeightPx * TOC_ROWS_ABOVE_CURRENT)
private const val TOC_ROWS_ABOVE_CURRENT = 3
