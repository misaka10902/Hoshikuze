package moe.hoshikuze.reader.ui.mine
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicDownloadedBook
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.SelectionAction
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSlotSwap
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.rememberTopBarTitleSwap
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.rememberListColumns
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.components.sinkOnPress
import moe.hoshikuze.reader.ui.theme.AppShapes
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun ComicDownloadsScreen(
    onBack: () -> Unit,
    onOpenComic: (String) -> Unit,
    viewModel: ComicDownloadsViewModel = koinViewModel(),
    onSelectionChange: (List<SelectionAction>?) -> Unit = {},
) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    val editing by viewModel.editing.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val selectedCount = selected.size
    val currentOnSelectionChange by rememberUpdatedState(onSelectionChange)
    var confirmDelete by remember { mutableStateOf(false) }
    val titleSwap = rememberTopBarTitleSwap(
        normalTitle = "本地下载",
        editing = editing,
        editingTitle = if (selectedCount > 0) "已选择${selectedCount}项" else "请选择项目",
    )
    BackHandler(editing) { viewModel.clearSelection() }
    LaunchedEffect(editing, selectedCount) {
        currentOnSelectionChange(
            if (editing) {
                listOf(
                    SelectionAction("删除", AppIcons.Delete, enabled = selectedCount > 0) {
                        confirmDelete = true
                    },
                )
            } else null,
        )
    }
    DisposableEffect(Unit) {
        onDispose { currentOnSelectionChange(null) }
    }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    val listColumns = rememberListColumns()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        topBar = {
            AppTopBar(
                title = titleSwap.title,
                largeTitle = titleSwap.title,
                titleAlpha = { titleSwap.alpha },
                scrollBehavior = topBarScroll,
                navigationIcon = {
                    TopBarSlotSwap(
                        selecting = editing,
                        align = Alignment.CenterStart,
                        normal = {
                            TopBarGlassAction(
                                symbol = TopBarSymbols.Back,
                                description = "返回",
                                onClick = onBack,
                            )
                        },
                        selectingContent = {
                            TopBarGlassAction(
                                symbol = TopBarSymbols.Close,
                                description = "退出多选",
                                onClick = viewModel::clearSelection,
                            )
                        },
                    )
                },
                containerColor = pageColor,
            )
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().animateContentSize()) {
                if (editing) {
                    Column {
                        Spacer(Modifier.height(GlassNavigationBarDefaults.Height + Dimens.gapS))
                        Spacer(
                            Modifier.windowInsetsBottomHeight(
                                WindowInsets.navigationBars
                                    .union(WindowInsets.captionBar)
                                    .union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.Bottom),
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (books.isEmpty()) {
            EmptyState(
                EmptyStateKind.NoDownloads,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.horizontalOnly())
                    .pageScroll(),
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(listColumns),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.horizontalOnly())
                    .pageScroll(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 12.dp,
                ),
                overscrollEffect = null,
            ) {
                items(books, key = { it.comicId }) { book ->
                    DownloadAlbumRow(
                        book = book,
                        formatSize = { Formatter.formatShortFileSize(context, it) },
                        selectionMode = editing,
                        selected = book.comicId in selected,
                        onClick = {
                            if (editing) viewModel.toggleSelect(book.comicId)
                            else onOpenComic(book.comicId)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (editing) viewModel.toggleSelect(book.comicId)
                            else viewModel.startSelection(book.comicId)
                        },
                        onPause = { viewModel.pause(book.comicId) },
                        onResume = { viewModel.resume(book.comicId) },
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        AppAlertDialog(
            title = "删除本地书籍",
            text = "确定从本地删除这些书籍吗？",
            confirmText = "删除",
            dismissText = "取消",
            onDismissRequest = { confirmDelete = false },
            onConfirm = {
                viewModel.deleteSelected()
                confirmDelete = false
            },
        )
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadAlbumRow(
    book: ComicDownloadedBook,
    formatSize: (Long) -> String,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .sinkOnPress(press)
            .combinedClickable(
                interactionSource = press,
                indication = null,
                role = if (selectionMode) Role.Checkbox else Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        insideMargin = PaddingValues(start = 10.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
        cornerRadius = AppShapes.radiusLarge,
        colors = CardDefaults.defaultColors(color = settingsCardColor()),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(56.dp).aspectRatio(3f / 4f)) {
                BookCover(
                    coverModel = book.coverUrl.takeIf { it.isNotBlank() },
                    modifier = Modifier.fillMaxSize(),
                    headers = CopyMangaImageHeaders,
                    contentDescription = null,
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
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = book.title,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "已下载${book.doneCount}/${book.chapterCount}话 | ${formatSize(book.bytes)}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
                Text(
                    text = downloadStatus(book),
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (book.failed && !book.waiting) scheme.error else scheme.primary,
                    maxLines = 1,
                )
                if (book.waiting) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        progress = (book.doneCount.toFloat() / book.chapterCount.coerceAtLeast(1)).coerceIn(0.05f, 1f),
                    )
                }
            }
            if (!selectionMode) {
                when {
                    book.waiting -> StateButton(AppIcons.Pause, "暂停下载", onPause)
                    book.pausedCount > 0 -> StateButton(AppIcons.Play, "继续下载", onResume)
                    book.failed -> StateButton(AppIcons.Play, "重试下载", onResume)
                }
            }
        }
    }
}
@Composable
private fun StateButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(36.dp)
            .sinkOnPress(press)
            .clickable(interactionSource = press, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(20.dp),
        )
    }
}
private fun downloadStatus(book: ComicDownloadedBook): String = when {
    book.waiting -> "下载中${book.doneCount}/${book.chapterCount}"
    book.pausedCount > 0 -> "已暂停${book.pausedCount}话"
    book.failed -> "部分下载失败"
    book.allDone -> "全部下载完成"
    else -> "等待下载"
}
