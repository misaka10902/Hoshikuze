package moe.hoshikuze.reader.ui.comic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.data.comic.ComicChapter
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.ChapterListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.reader.ReaderGroup
import moe.hoshikuze.reader.ui.reader.rememberReaderControls
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
private const val TOC_CHUNK = 64
@Composable
internal fun ComicTocSheet(
    chapters: List<ComicChapter>,
    currentChapterId: String?,
    onDismiss: () -> Unit,
    onSelect: (ComicChapter) -> Unit,
) {
    val currentIndex = chapters.indexOfFirst { it.id == currentChapterId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex / TOC_CHUNK).coerceAtLeast(0))
    val sheetScheme = rememberReaderControls(onCard = false)
    MiuixTheme(colors = sheetScheme, textStyles = MiuixTheme.textStyles) {
        AppBottomSheet(
            onDismissRequest = onDismiss,
            title = "目录",
            progressiveHeader = true,
            immersive = true,
            scrollOffset = { listState.firstVisibleItemIndex * 100f + listState.firstVisibleItemScrollOffset },
            startAction = {
                TopBarGlassAction(
                    symbol = TopBarSymbols.Close,
                    description = "关闭目录",
                    onClick = { dismiss() },
                )
            },
        ) {
            val blocks = remember(chapters) { chapters.chunked(TOC_CHUNK) }
            val topPad = LocalAppSheetTopInset.current
            val bottomInset = LocalSheetContentBottomInset.current
            if (chapters.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = topPad, bottom = bottomInset)) {
                    EmptyState(
                        EmptyStateKind.NoChapters,
                        modifier = Modifier.fillMaxWidth().height(Dimens.sheetPlaceholderHeight),
                    )
                }
            } else {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().pageScroll(),
                        contentPadding = PaddingValues(
                            top = topPad,
                            bottom = bottomInset,
                        ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        overscrollEffect = null,
                    ) {
                        itemsIndexed(blocks) { _, block ->
                            ReaderGroup {
                                block.forEach { chapter ->
                                    val title = chapter.name.ifBlank { "第${chapter.number + 1}话" }
                                    CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onSurfaceContainer) {
                                        ChapterListItem(
                                            title = title,
                                            selected = chapter.id == currentChapterId,
                                            read = chapter.number < currentIndex,
                                            onClick = { dismiss { onSelect(chapter) } },
                                            readerTocStyle = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
