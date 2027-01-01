package moe.hoshikuze.reader.ui.detail
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.DetailChapter
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookIntro
import moe.hoshikuze.reader.ui.components.ChapterGridRow
import moe.hoshikuze.reader.ui.components.CHAPTER_GRID_COLUMNS
import moe.hoshikuze.reader.ui.components.CollectMessages
import moe.hoshikuze.reader.ui.components.DetailHeaderCard
import moe.hoshikuze.reader.ui.components.DetailHeaderPill
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.LocalRailContentInset
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingBlock
import moe.hoshikuze.reader.ui.components.SettingCard
import moe.hoshikuze.reader.ui.components.TocOrderButton
import moe.hoshikuze.reader.ui.components.WideDetailLayout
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
import moe.hoshikuze.reader.ui.components.settingsPageColor
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun BookDetailScreen(
    onRead: () -> Unit,
    onBack: () -> Unit,
    showBack: Boolean = true,
    viewModel: BookDetailViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recovering by viewModel.recovering.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::recoverLocalFile)
    }
    CollectMessages(viewModel.messages)
    LaunchedEffect(Unit) {
        viewModel.openReader.collect { onRead() }
    }
    val book = state.book
    val chapters = state.chapters
    var tocReversed by rememberSaveable { mutableStateOf(false) }
    val shownChapters = remember(chapters, tocReversed) {
        if (tocReversed) chapters.asReversed() else chapters
    }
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
    val listState = rememberLazyListState()
    val topBarScroll = rememberAppTopBarScroll()
    val pageColor = settingsPageColor()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        deferBarBlur = rememberBarBlurDeferral(listState),
        topBar = {
            AppTopBar(
                title = book?.displayTitle.orEmpty(),
                scrollBehavior = topBarScroll,
                titleOnScroll = true,
                containerColor = pageColor,
                onBack = if (showBack) onBack else null,
            )
        },
    ) { padding ->
        val b = book
        if (b == null) {
            if (state.loaded) {
                EmptyState(
                    EmptyStateKind.BookNotFound,
                    modifier = Modifier.padding(padding),
                )
            } else {
                LoadingState(Modifier.padding(padding))
            }
            return@AppScaffold
        }
        val introShown = state.plainIntro.isNotBlank()
        val header: @Composable (Dp) -> Unit = { topPadding ->
            Header(
                book = b,
                topPadding = topPadding,
                onRead = if (state.missingLocalFile) ({ filePicker.launch(arrayOf("*/*")) }) else onRead,
                missingLocalFile = state.missingLocalFile,
                recovering = recovering,
                wide = split,
                fillHeight = tallLeft,
            )
        }
        val sections: LazyListScope.() -> Unit = {
            if (introShown) {
                item { BookIntroSection(state.plainIntro, Dimens.screenPadding) }
            }
            item {
                BookTocHeader(
                    totalChapters = b.totalChapters,
                    chaptersLoaded = state.chaptersLoaded,
                    chapterCount = chapters.size,
                    reversed = tocReversed,
                    onToggle = { tocReversed = !tocReversed },
                    topPadding = Dimens.screenPadding,
                )
            }
            when {
                !state.chaptersLoaded -> Unit
                chapters.isEmpty() -> item { EmptyChaptersText() }
                else -> {
                    items(chapterRows, key = { row -> "detail-toc-${row.first().index}" }) { row ->
                        ChapterGridRow(
                            items = row,
                            columns = chapterColumns,
                            title = { it.title },
                            enabled = { !state.missingLocalFile },
                            highlighted = { it.index == state.currentChapterPos },
                            onClick = { viewModel.openChapter(it.index) },
                            modifier = Modifier.padding(horizontal = DETAIL_TOC_CARD_MARGIN, vertical = Dimens.gapXS),
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(Dimens.gapXL)) }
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
                            if (introShown) {
                                BookIntroSection(state.plainIntro, 0.dp)
                            }
                            BookTocHeader(
                                totalChapters = b.totalChapters,
                                chaptersLoaded = state.chaptersLoaded,
                                chapterCount = chapters.size,
                                reversed = tocReversed,
                                onToggle = { tocReversed = !tocReversed },
                                topPadding = if (introShown) Dimens.screenPadding else 0.dp,
                            )
                            if (state.chaptersLoaded) {
                                if (chapters.isEmpty()) {
                                    EmptyChaptersText()
                                } else {
                                    BookChapterRows(
                                        rows = chapterRows,
                                        columns = chapterColumns,
                                        currentChapterPos = state.currentChapterPos,
                                        enabled = !state.missingLocalFile,
                                        onClick = viewModel::openChapter,
                                    )
                                }
                            }
                            Spacer(Modifier.height(Dimens.gapXL))
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize().pageScroll(),
                            state = listState,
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
                state = listState,
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                overscrollEffect = null,
            ) {
                item { header(padding.calculateTopPadding() + Dimens.screenPadding) }
                sections()
            }
        }
    }
}
@Composable
private fun Header(
    book: BookEntity,
    topPadding: Dp,
    onRead: () -> Unit,
    missingLocalFile: Boolean,
    recovering: Boolean,
    wide: Boolean = false,
    fillHeight: Boolean = false,
) {
    Column(
        Modifier
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .padding(top = topPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
    ) {
        DetailHeaderCard(
            title = book.displayTitle,
            coverModel = book.displayCoverPath,
            authors = listOfNotNull(
                book.author.takeIf { it.isNotBlank() }?.let {
                    DetailHeaderPill(it, emphasized = true)
                },
            ),
            wide = wide,
            fillHeight = fillHeight,
            modifier = if (fillHeight) Modifier.weight(1f) else Modifier,
        )
        val readLabel = when {
            recovering -> "正在校验原文件…"
            missingLocalFile -> "选择原文件"
            book.readAt > 0 -> "继续阅读"
            else -> "开始阅读"
        }
        PrimaryButton(
            text = readLabel,
            onClick = onRead,
            enabled = !recovering,
            modifier = Modifier.fillMaxWidth().padding(horizontal = cardMargin()),
        )
    }
}
internal val DETAIL_TOC_CARD_MARGIN = 12.dp
@Composable
private fun BookIntroSection(intro: String, topPadding: Dp) {
    SectionHeader("简介", topPadding = topPadding)
    SettingCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = cardMargin()),
    ) {
        SettingBlock {
            BookIntro(
                intro,
                showTitle = false,
                bodyColor = MiuixTheme.colorScheme.onSurfaceContainer,
            )
        }
    }
}
@Composable
private fun BookTocHeader(
    totalChapters: Int,
    chaptersLoaded: Boolean,
    chapterCount: Int,
    reversed: Boolean,
    onToggle: () -> Unit,
    topPadding: Dp,
) {
    SectionHeader(
        "共${if (chaptersLoaded) chapterCount else totalChapters}章",
        topPadding = topPadding,
        trailing = if (chapterCount > 1) {
            { TocOrderButton(reversed = reversed, onToggle = onToggle) }
        } else null,
    )
}
@Composable
private fun EmptyChaptersText() {
    Text(
        "这本书没有章节",
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.fillMaxWidth().padding(Dimens.gapXXL),
    )
}
@Composable
private fun BookChapterRows(
    rows: List<List<DetailChapter>>,
    columns: Int,
    currentChapterPos: Int,
    enabled: Boolean,
    onClick: (Int) -> Unit,
) {
    rows.forEach { row ->
        ChapterGridRow(
            items = row,
            columns = columns,
            title = { it.title },
            enabled = { enabled },
            highlighted = { it.index == currentChapterPos },
            onClick = { onClick(it.index) },
            modifier = Modifier.padding(horizontal = DETAIL_TOC_CARD_MARGIN, vertical = Dimens.gapXS),
        )
    }
}
