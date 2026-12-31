package moe.hoshikuze.reader.ui.comic
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.ui.bookshelf.ShelfGridCells
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTextButton
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.emptyStateForError
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.rememberBarBlurDeferral
import moe.hoshikuze.reader.ui.components.settingsPageColor
@Composable
fun ComicPagedScreen(
    title: String,
    onBack: () -> Unit,
    onOpenComic: (String) -> Unit,
    viewModel: ComicPagedViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val gridState = rememberLazyGridState()
    val topBarScroll = rememberAppTopBarScroll()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        deferBarBlur = rememberBarBlurDeferral(gridState),
        topBar = {
            AppTopBar(
                title = title,
                scrollBehavior = topBarScroll,
                containerColor = pageColor,
                onBack = onBack,
            )
        },
    ) { padding ->
        when {
            state.loading && state.comics.isEmpty() -> LoadingState(Modifier.padding(padding))
            state.comics.isEmpty() -> EmptyState(
                emptyStateForError(state.error, EmptyStateKind.NoContent),
                modifier = Modifier.padding(padding),
            )
            else -> {
                val shouldLoadMore by remember(gridState, state.comics.size, state.endReached) {
                    derivedStateOf {
                        if (state.endReached) return@derivedStateOf false
                        val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                            ?: return@derivedStateOf false
                        last >= state.comics.size - 6
                    }
                }
                LaunchedEffect(shouldLoadMore) {
                    if (shouldLoadMore) viewModel.loadMore()
                }
                LazyVerticalGrid(
                    columns = ShelfGridCells,
                    state = gridState,
                    modifier = Modifier.fillMaxSize().padding(padding.horizontalOnly()).pageScroll(),
                    contentPadding = PaddingValues(
                        start = Dimens.gapM,
                        end = Dimens.gapM,
                        top = padding.calculateTopPadding() + Dimens.gapM,
                        bottom = padding.calculateBottomPadding() + Dimens.gapM,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                    overscrollEffect = null,
                ) {
                    items(state.comics, key = { it.id }) { comic ->
                        ComicGridCell(comic, onClick = { onOpenComic(comic.id) })
                    }
                    if (state.loadingMore || state.loadMoreError != null) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "comic-paged-footer") {
                            Box(
                                Modifier.fillMaxWidth().padding(Dimens.gapM),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.loadingMore) {
                                    AppLoadingIndicator(Modifier.size(24.dp))
                                } else {
                                    AppTextButton(text = "重试", onClick = viewModel::loadMore)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
