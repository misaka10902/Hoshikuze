package moe.hoshikuze.reader.ui.detail
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookIntro
import moe.hoshikuze.reader.ui.components.ChapterGridRow
import moe.hoshikuze.reader.ui.components.CHAPTER_GRID_COLUMNS
import moe.hoshikuze.reader.ui.components.CollectMessages
import moe.hoshikuze.reader.ui.components.DetailHeaderCard
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingBlock
import moe.hoshikuze.reader.ui.components.SettingCard
import moe.hoshikuze.reader.ui.components.TocOrderButton
import moe.hoshikuze.reader.ui.components.cardMargin
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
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
    val chapterRows = remember(shownChapters) { shownChapters.chunked(CHAPTER_GRID_COLUMNS) }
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
        LazyColumn(
            Modifier.fillMaxSize().padding(padding.horizontalOnly()).pageScroll(),
            state = listState,
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
            overscrollEffect = null,
        ) {
            item {
                Header(
                    book = b,
                    topInset = padding.calculateTopPadding(),
                    onRead = if (state.missingLocalFile) ({ filePicker.launch(arrayOf("*/*")) }) else onRead,
                    missingLocalFile = state.missingLocalFile,
                    recovering = recovering,
                )
            }
            if (introShown) {
                item { SectionHeader("简介", topPadding = Dimens.screenPadding) }
                item {
                    SettingCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = cardMargin()),
                    ) {
                        SettingBlock {
                            BookIntro(
                                state.plainIntro,
                                showTitle = false,
                                bodyColor = MiuixTheme.colorScheme.onSurfaceContainer,
                            )
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    "共${if (state.chaptersLoaded) chapters.size else b.totalChapters}章",
                    topPadding = Dimens.screenPadding,
                    trailing = if (chapters.size > 1) {
                        { TocOrderButton(reversed = tocReversed, onToggle = { tocReversed = !tocReversed }) }
                    } else null,
                )
            }
            when {
                !state.chaptersLoaded -> Unit
                chapters.isEmpty() -> {
                    item {
                        Text(
                            "这本书没有章节",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.fillMaxWidth().padding(Dimens.gapXXL),
                        )
                    }
                }
                else -> {
                    items(chapterRows, key = { row -> "detail-toc-${row.first().index}" }) { row ->
                        ChapterGridRow(
                            items = row,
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
    }
}
@Composable
private fun Header(
    book: BookEntity,
    topInset: Dp,
    onRead: () -> Unit,
    missingLocalFile: Boolean,
    recovering: Boolean,
) {
    Column(
        Modifier
            .padding(top = topInset + Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
    ) {
        DetailHeaderCard(
            title = book.displayTitle,
            author = book.author.takeIf { it.isNotBlank() },
            categories = emptyList(),
            coverModel = book.displayCoverPath,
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
