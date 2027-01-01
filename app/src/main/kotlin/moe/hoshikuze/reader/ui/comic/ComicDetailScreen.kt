package moe.hoshikuze.reader.ui.comic
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicAuthor
import moe.hoshikuze.reader.data.comic.ComicChapter
import moe.hoshikuze.reader.data.comic.ComicDownloadState
import moe.hoshikuze.reader.data.comic.ComicDownloadTask
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookIntro
import moe.hoshikuze.reader.ui.components.ChapterGridRow
import moe.hoshikuze.reader.ui.components.CHAPTER_GRID_COLUMNS
import moe.hoshikuze.reader.ui.components.DetailHeaderCard
import moe.hoshikuze.reader.ui.components.DetailHeaderPill
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.emptyStateForError
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.LocalRailContentInset
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingBlock
import moe.hoshikuze.reader.ui.components.SettingCard
import moe.hoshikuze.reader.ui.components.TocOrderButton
import moe.hoshikuze.reader.ui.components.WideDetailLayout
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarIconRow
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.cardMargin
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.isPhoneLandscape
import moe.hoshikuze.reader.ui.components.isTabletPortrait
import moe.hoshikuze.reader.ui.components.isWideWindow
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.components.responsiveColumnCount
import moe.hoshikuze.reader.ui.components.rememberBarBlurDeferral
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.components.sinkOnPress
import moe.hoshikuze.reader.ui.detail.DETAIL_TOC_CARD_MARGIN
import moe.hoshikuze.reader.ui.theme.AppShapes
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
@Composable
fun ComicDetailScreen(
    comicId: String,
    onBack: () -> Unit,
    onRead: (chapterId: String) -> Unit,
    onOpenAuthor: (ComicAuthor) -> Unit,
    viewModel: ComicDetailViewModel = koinViewModel { parametersOf(comicId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val scroll = rememberLazyListState()
    val topBarScroll = rememberAppTopBarScroll()
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showComments by remember { mutableStateOf(false) }
    val detail = state.detail
    val chapters = detail?.chapters.orEmpty()
    var tocReversed by rememberSaveable { mutableStateOf(false) }
    val shownChapters = remember(chapters, tocReversed) { if (tocReversed) chapters.asReversed() else chapters }
    val windowSize = rememberWindowSizeDp()
    val wide = isWideWindow(windowSize)
    val phoneLandscape = isPhoneLandscape(windowSize)
    val tabletPortrait = isTabletPortrait(windowSize)
    val split = wide || tabletPortrait
    val unifiedScroll = phoneLandscape || tabletPortrait
    val tallLeft = split && !unifiedScroll
    val railInset = LocalRailContentInset.current()
    val chapterPaneWidth = if (split) {
        (windowSize.width - railInset) * (if (tabletPortrait) 0.5f else 2f / 3f)
    } else {
        windowSize.width
    }
    val chapterColumns = remember(chapterPaneWidth) {
        responsiveColumnCount(
            availableWidth = chapterPaneWidth,
            horizontalPadding = 24.dp,
            minimumCellWidth = 120.dp,
            spacing = 8.dp,
            minimumColumns = CHAPTER_GRID_COLUMNS,
            maximumColumns = 6,
        )
    }
    val chapterRows = remember(shownChapters, chapterColumns) { shownChapters.chunked(chapterColumns) }
    val resumeChapter = state.progress?.let { record -> chapters.firstOrNull { it.id == record.chapterId } }
    val firstChapter = chapters.firstOrNull()
    val resuming = resumeChapter != null
    val downloadedIds = remember(chapters, state.tasks) {
        chapters.asSequence().filter { viewModel.isDownloaded(it.id) }.map { it.id }.toSet()
    }
    val allDownloaded = chapters.isNotEmpty() && chapters.all { it.id in downloadedIds }
    val downloading = chapters.any { chapter ->
        val taskState = state.tasks[chapter.id]?.state
        taskState == ComicDownloadState.QUEUED || taskState == ComicDownloadState.RUNNING
    }
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        deferBarBlur = rememberBarBlurDeferral(scroll),
        topBar = {
            AppTopBar(
                title = detail?.title.orEmpty(),
                scrollBehavior = topBarScroll,
                titleOnScroll = true,
                containerColor = pageColor,
                onBack = onBack,
            )
        },
    ) { padding ->
        when {
            state.loading -> LoadingState(Modifier.padding(padding))
            detail == null -> EmptyState(
                emptyStateForError(state.error, EmptyStateKind.BookNotFound),
                modifier = Modifier.padding(padding),
            )
            else -> {
                val header: @Composable (Dp) -> Unit = { topPadding ->
                    Column(
                        Modifier
                            .then(if (tallLeft) Modifier.fillMaxHeight() else Modifier)
                            .padding(top = topPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                    ) {
                        DetailHeaderCard(
                            title = detail.title,
                            coverModel = detail.coverUrl.takeIf { it.isNotBlank() },
                            coverHeaders = CopyMangaImageHeaders,
                            authors = detail.authors.map { author ->
                                DetailHeaderPill(
                                    text = author.name,
                                    emphasized = true,
                                    onClick = { onOpenAuthor(author) },
                                )
                            },
                            info = buildList {
                                add(DetailHeaderPill("拷贝漫画"))
                                detail.views?.let { add(DetailHeaderPill("${it}次观看")) }
                                formatComicUpdateDate(detail.updatedAt)?.let {
                                    add(DetailHeaderPill("最近更新 $it"))
                                }
                            },
                            categories = detail.tags,
                            wide = split,
                            fillHeight = tallLeft,
                            modifier = if (tallLeft) Modifier.weight(1f) else Modifier,
                        )
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = cardMargin()),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PrimaryButton(
                                    text = if (resuming) "继续阅读" else "开始阅读",
                                    onClick = { (resumeChapter ?: firstChapter)?.let { onRead(it.id) } },
                                    enabled = firstChapter != null,
                                    modifier = Modifier.weight(1f),
                                )
                                CommentButton(onClick = { showComments = true })
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                            ) {
                                if (resuming) {
                                    ComicActionTile(
                                        icon = AppIcons.Refresh,
                                        label = "从头开始",
                                        active = false,
                                        onClick = { firstChapter?.let { onRead(it.id) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                ComicActionTile(
                                    icon = if (state.onShelf) AppIcons.BookmarkFill else AppIcons.Bookmark,
                                    label = if (state.onShelf) "已在书架" else "加入书架",
                                    active = state.onShelf,
                                    onClick = viewModel::toggleShelf,
                                    modifier = Modifier.weight(1f),
                                )
                                ComicActionTile(
                                    icon = AppIcons.Download,
                                    label = when {
                                        allDownloaded -> "已下载"
                                        downloading -> "下载中"
                                        else -> "下载"
                                    },
                                    active = allDownloaded,
                                    onClick = {
                                        val single = firstChapter
                                        when {
                                            chapters.size > 1 -> showDownloadSheet = true
                                            single != null && !viewModel.isDownloaded(single.id) ->
                                                viewModel.download(listOf(single))
                                            else -> Unit
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                val sections: LazyListScope.() -> Unit = {
                    if (detail.description.isNotBlank()) {
                        item(key = "intro") { ComicIntroSection(detail.description, Dimens.screenPadding) }
                    }
                    item(key = "toc-header") {
                        ComicTocHeader(
                            chapterCount = detail.chapters.size,
                            reversed = tocReversed,
                            onToggle = { tocReversed = !tocReversed },
                            topPadding = Dimens.screenPadding,
                        )
                    }
                    itemsIndexed(chapterRows, key = { _, row -> "comic-toc-${row.first().id}" }) { _, row ->
                        ChapterGridRow(
                            items = row,
                            columns = chapterColumns,
                            title = { it.name.ifBlank { "第${it.number + 1}话" } },
                            highlighted = { it.id == resumeChapter?.id },
                            downloaded = { it.id in downloadedIds },
                            onClick = { onRead(it.id) },
                            modifier = Modifier.padding(horizontal = DETAIL_TOC_CARD_MARGIN, vertical = Dimens.gapXS),
                        )
                    }
                    item(key = "bottom") { Spacer(Modifier.height(Dimens.gapXL)) }
                }
                if (split) {
                    WideDetailLayout(
                        topInset = padding.calculateTopPadding(),
                        bottomInset = padding.calculateBottomPadding(),
                        modifier = Modifier.fillMaxSize().padding(padding.horizontalOnly()),
                        unifiedScroll = unifiedScroll,
                        rightWeight = if (tabletPortrait) 1f else 2f,
                        left = { header(0.dp) },
                        right = {
                            if (unifiedScroll) {
                                Column(Modifier.fillMaxWidth()) {
                                    if (detail.description.isNotBlank()) {
                                        ComicIntroSection(detail.description, 0.dp)
                                    }
                                    ComicTocHeader(
                                        chapterCount = detail.chapters.size,
                                        reversed = tocReversed,
                                        onToggle = { tocReversed = !tocReversed },
                                        topPadding = if (detail.description.isNotBlank()) Dimens.screenPadding else 0.dp,
                                    )
                                    ComicChapterRows(
                                        rows = chapterRows,
                                        columns = chapterColumns,
                                        resumeChapterId = resumeChapter?.id,
                                        downloadedIds = downloadedIds,
                                        onOpen = onRead,
                                    )
                                    Spacer(Modifier.height(Dimens.gapXL))
                                }
                            } else {
                                LazyColumn(
                                    Modifier.fillMaxSize().pageScroll(),
                                    state = scroll,
                                    contentPadding = PaddingValues(
                                        top = padding.calculateTopPadding(),
                                        bottom = padding.calculateBottomPadding(),
                                    ),
                                    overscrollEffect = null,
                                ) {
                                    sections()
                                }
                            }
                        },
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(padding.horizontalOnly()).pageScroll(),
                        state = scroll,
                        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                        overscrollEffect = null,
                    ) {
                        item(key = "header") { header(padding.calculateTopPadding() + Dimens.screenPadding) }
                        sections()
                    }
                }
            }
        }
    }
    if (showComments && detail != null) {
        ComicCommentsSheet(
            comicId = detail.uuid,
            onDismiss = { showComments = false },
        )
    }
    if (showDownloadSheet && detail != null) {
        DownloadChaptersSheet(
            chapters = detail.chapters,
            tasks = state.tasks,
            isDownloaded = viewModel::isDownloaded,
            onDismiss = { showDownloadSheet = false },
            onConfirm = { picked -> viewModel.download(picked) },
        )
    }
}
@Composable
private fun ComicIntroSection(description: String, topPadding: Dp) {
    SectionHeader("简介", topPadding = topPadding)
    SettingCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = cardMargin()),
    ) {
        SettingBlock {
            BookIntro(
                description,
                showTitle = false,
                bodyColor = MiuixTheme.colorScheme.onSurfaceContainer,
            )
        }
    }
}
@Composable
private fun ComicTocHeader(
    chapterCount: Int,
    reversed: Boolean,
    onToggle: () -> Unit,
    topPadding: Dp,
) {
    SectionHeader(
        "共${chapterCount}章",
        topPadding = topPadding,
        trailing = if (chapterCount > 1) {
            { TocOrderButton(reversed = reversed, onToggle = onToggle) }
        } else null,
    )
}
@Composable
private fun ComicChapterRows(
    rows: List<List<ComicChapter>>,
    columns: Int,
    resumeChapterId: String?,
    downloadedIds: Set<String>,
    onOpen: (String) -> Unit,
) {
    rows.forEach { row ->
        ChapterGridRow(
            items = row,
            columns = columns,
            title = { it.name.ifBlank { "第${it.number + 1}话" } },
            highlighted = { it.id == resumeChapterId },
            downloaded = { it.id in downloadedIds },
            onClick = { onOpen(it.id) },
            modifier = Modifier.padding(horizontal = DETAIL_TOC_CARD_MARGIN, vertical = Dimens.gapXS),
        )
    }
}
private fun formatComicUpdateDate(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    Regex("""^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})""").find(value)?.let { match ->
        val (year, month, day) = match.destructured
        return "%04d-%02d-%02d".format(year.toInt(), month.toInt(), day.toInt())
    }
    val numeric = value.toLongOrNull() ?: return null
    val millis = if (numeric < 10_000_000_000L) numeric * 1000L else numeric
    return java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault())
        .toLocalDate()
        .toString()
}
@Composable
private fun CommentButton(onClick: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(50.dp)
            .sinkOnPress(press)
            .clip(CircleShape)
            .background(scheme.tertiaryContainer)
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.MessagesFill,
            contentDescription = "评论",
            tint = scheme.onTertiaryContainer,
            modifier = Modifier.size(24.dp),
        )
    }
}
@Composable
private fun ComicActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    val container = if (active) scheme.tertiaryContainer else settingsCardColor()
    val content = if (active) scheme.onTertiaryContainer else scheme.onSurface
    Column(
        modifier
            .heightIn(min = 60.dp)
            .sinkOnPress(press)
            .squircleSurface(container, AppShapes.radiusLarge)
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = Dimens.gapM),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = content,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
@Composable
private fun DownloadChaptersSheet(
    chapters: List<ComicChapter>,
    tasks: Map<String, ComicDownloadTask>,
    isDownloaded: (String) -> Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<ComicChapter>) -> Unit,
) {
    var selected by remember(chapters) { mutableStateOf(emptySet<String>()) }
    val gridState = rememberLazyGridState()
    val scrolled by remember {
        derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 }
    }
    val taken = chapters.mapNotNull { chapter ->
        val task = tasks[chapter.id]
        when {
            isDownloaded(chapter.id) -> chapter.id to ComicDownloadState.DONE
            task?.state == ComicDownloadState.QUEUED || task?.state == ComicDownloadState.RUNNING ->
                chapter.id to task.state
            else -> null
        }
    }.toMap()
    val available = chapters.filterNot { it.id in taken }
    val allSelected = available.isNotEmpty() && available.all { it.id in selected }
    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "选择章节",
        progressiveHeader = true,
        scrollOffset = { if (scrolled) 1f else 0f },
        immersive = true,
        startAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Close,
                description = "关闭",
                onClick = { dismiss() },
            )
        },
        endAction = {
            TopBarIconRow {
                TopBarGlassAction(
                    symbol = TopBarSymbols.SelectAll,
                    description = if (allSelected) "取消全选" else "全选",
                    onClick = { selected = if (allSelected) emptySet() else available.map { it.id }.toSet() },
                    enabled = available.isNotEmpty(),
                    tint = when {
                        available.isEmpty() -> MiuixTheme.colorScheme.disabledOnSecondaryVariant
                        allSelected -> MiuixTheme.colorScheme.primary
                        else -> MiuixTheme.colorScheme.onSurface
                    },
                )
                TopBarGlassAction(
                    symbol = TopBarSymbols.Ok,
                    description = "下载选中章节",
                    onClick = { dismiss { onConfirm(chapters.filter { it.id in selected }) } },
                    enabled = selected.isNotEmpty(),
                )
            }
        },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 72.dp),
            state = gridState,
            modifier = Modifier.fillMaxWidth().overScrollVertical(),
            contentPadding = PaddingValues(
                start = cardMargin(),
                end = cardMargin(),
                top = LocalAppSheetTopInset.current + Dimens.gapS,
                bottom = LocalSheetContentBottomInset.current,
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
            overscrollEffect = null,
        ) {
            items(chapters, key = { it.id }) { chapter ->
                DownloadChapterTile(
                    chapter = chapter,
                    state = taken[chapter.id],
                    selected = chapter.id in selected,
                    onClick = {
                        selected = if (chapter.id in selected) selected - chapter.id else selected + chapter.id
                    },
                )
            }
        }
    }
}
@Composable
private fun DownloadChapterTile(
    chapter: ComicChapter,
    state: ComicDownloadState?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    val done = state == ComicDownloadState.DONE
    val container = when {
        done || selected -> scheme.primary
        state != null -> scheme.secondaryVariant
        else -> settingsCardColor()
    }
    Box(
        Modifier
            .height(44.dp)
            .sinkOnPress(press)
            .squircleSurface(container, AppShapes.radiusMedium)
            .clickable(
                enabled = state == null,
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = Dimens.gapXS),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "第${chapter.number + 1}话",
            style = MiuixTheme.textStyles.footnote1,
            color = if (done || selected) scheme.onPrimary else scheme.onSurface,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
