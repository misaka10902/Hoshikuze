package moe.hoshikuze.reader.ui.mine
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicReadingProgress
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.formatRelativeTime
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun ReadingHistoryScreen(
    onBack: () -> Unit,
    onOpenComic: (String) -> Unit,
    viewModel: ReadingHistoryViewModel = koinViewModel(),
) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    val listColumns = rememberListColumns()
    var pendingRemoval by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        topBar = {
            AppTopBar(
                title = "历史记录",
                scrollBehavior = topBarScroll,
                onBack = onBack,
                containerColor = pageColor,
            ) {
                TopBarGlassAction(
                    symbol = TopBarSymbols.Delete,
                    description = "清空历史",
                    enabled = records.isNotEmpty(),
                    onClick = { confirmClear = true },
                )
            }
        },
    ) { padding ->
        if (records.isEmpty()) {
            EmptyState(
                EmptyStateKind.NoReadingHistory,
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
                items(records, key = { it.comicId }) { record ->
                    HistoryRow(
                        record = record,
                        onClick = { onOpenComic(record.comicId) },
                        onLongClick = { pendingRemoval = record.comicId },
                    )
                }
            }
        }
    }
    if (confirmClear) {
        AppAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = "清空历史",
            text = "清空所有在线阅读历史？",
            confirmText = "清空",
            onConfirm = {
                confirmClear = false
                viewModel.clear()
            },
        )
    }
    pendingRemoval?.let { id ->
        val record = records.firstOrNull { it.comicId == id }
        AppAlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = "移除记录",
            text = record?.title.orEmpty(),
            confirmText = "移除",
            onConfirm = {
                pendingRemoval = null
                viewModel.remove(id)
            },
        )
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    record: ComicReadingProgress,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    Card(
        cornerRadius = AppShapes.radiusLarge,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .sinkOnPress(press)
            .combinedClickable(
                interactionSource = press,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        insideMargin = PaddingValues(10.dp),
        colors = CardDefaults.defaultColors(color = settingsCardColor()),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(60.dp).aspectRatio(3f / 4f)) {
                BookCover(
                    coverModel = record.coverUrl.takeIf { it.isNotBlank() },
                    modifier = Modifier.fillMaxSize(),
                    headers = CopyMangaImageHeaders,
                    contentDescription = null,
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = record.title.ifBlank { "在线漫画" },
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = progressText(record),
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatRelativeTime(record.updatedAt),
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
private fun progressText(record: ComicReadingProgress): String {
    val page = if (record.pageCount > 0) "第${record.page + 1}/${record.pageCount}页" else "第${record.page + 1}页"
    val chapter = record.chapterNumber?.let { "第${it + 1}话" }
    return if (chapter != null) "$chapter | $page" else page
}
