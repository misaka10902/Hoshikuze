package moe.hoshikuze.reader.ui.search
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.bookshelf.ShelfGridCells
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppTextTabs
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.CollectMessages
import moe.hoshikuze.reader.ui.components.ContentListDefaults
import moe.hoshikuze.reader.ui.components.ContentListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.emptyStateForError
import moe.hoshikuze.reader.ui.components.SectionActionButton
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.groupedCardItem
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.sinkOnPress
import moe.hoshikuze.reader.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
private enum class SearchTab(val label: String) {
    COMIC("拷贝"),
    LOCAL("本地"),
}
@Composable
fun SearchScreen(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenComic: (String) -> Unit,
    viewModel: SearchViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val shelfResults by viewModel.shelfResults.collectAsStateWithLifecycle()
    val comicResults by viewModel.comicSearch.collectAsStateWithLifecycle()
    CollectMessages(viewModel.messages)
    var confirmClearHistory by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(SearchTab.COMIC.ordinal) }
    val historyListState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val topInsets = WindowInsets.statusBars
    val topInset = with(density) { topInsets.getTop(density).toDp() }
    val searchBarPadding = GlassSearchOverlayDefaults.VerticalPadding
    val searchResultTopPadding = 12.dp
    val tabRowHeight = GlassTabRowDefaults.NeutralHeight + Dimens.gapS * 2
    val searchContentTop = topInset + GlassSearchOverlayDefaults.BarHeight +
        searchBarPadding * 2
    val resultTop = searchContentTop + tabRowHeight
    val keyword = normalizeSearchMatch(state.query)
    val queryField: TextFieldState = rememberTextFieldState()
    LaunchedEffect(expanded) {
        if (!expanded) {
            viewModel.reset()
            historyListState.scrollToItem(0)
            tab = SearchTab.COMIC.ordinal
            confirmClearHistory = false
        }
    }
    var previousKeyword by rememberSaveable { mutableStateOf(keyword) }
    var previousTab by rememberSaveable { mutableStateOf(tab) }
    LaunchedEffect(keyword, tab) {
        if (previousKeyword == keyword && previousTab == tab) return@LaunchedEffect
        previousKeyword = keyword
        previousTab = tab
        if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
            gridState.scrollToItem(0)
        }
    }
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        scrollMaterialThreshold = searchBarPadding + searchResultTopPadding,
        label = "搜索书名或作者",
        topInsets = topInsets,
        queryField = queryField,
        scrollOffset = {
            if (keyword.isEmpty()) {
                when {
                    historyListState.layoutInfo.totalItemsCount == 0 -> 0f
                    historyListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> historyListState.firstVisibleItemScrollOffset.toFloat()
                }
            } else {
                when {
                    gridState.layoutInfo.totalItemsCount == 0 -> 0f
                    gridState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> gridState.firstVisibleItemScrollOffset.toFloat()
                }
            }
        },
    ) { text ->
        LaunchedEffect(text) {
            if (!expanded || text == viewModel.query) return@LaunchedEffect
            viewModel.setQuery(text)
            if (normalizeSearchMatch(text).isNotEmpty()) {
                delay(SEARCH_DEBOUNCE_MS)
                viewModel.recordHistory(text)
            }
        }
        AnimatedContent(
            targetState = keyword.isEmpty(),
            transitionSpec = {
                ContentTransform(
                    targetContentEnter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
                    initialContentExit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                    sizeTransform = null,
                )
            },
            label = "searchContentFade",
            modifier = Modifier.fillMaxSize(),
        ) { showHistory ->
            if (showHistory) {
                var lastHistory by remember { mutableStateOf(state.history) }
                LaunchedEffect(state.history) {
                    if (state.history.isNotEmpty()) lastHistory = state.history
                }
                AnimatedVisibility(
                    visible = state.history.isNotEmpty(),
                    enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                ) {
                    SearchHistory(
                        history = if (state.history.isNotEmpty()) state.history else lastHistory,
                        listState = historyListState,
                        contentPadding = PaddingValues(top = searchContentTop, bottom = Dimens.gapL),
                        onSelect = { word ->
                            queryField.edit { replace(0, length, word) }
                            viewModel.searchFromHistory(word)
                        },
                        onRemove = viewModel::removeHistory,
                        onClear = { confirmClearHistory = true },
                    )
                }
            } else {
                val books = shelfResults?.takeIf { it.keyword == keyword }?.books.orEmpty()
                val comics = comicResults.takeIf { it.keyword == keyword }
                when (SearchTab.entries[tab]) {
                    SearchTab.LOCAL -> {
                        if (books.isEmpty()) {
                            EmptyState(
                                EmptyStateKind.SearchNotFound,
                                modifier = Modifier.fillMaxSize().padding(top = resultTop),
                            )
                        } else {
                            SearchResultGrid(
                                gridState,
                                Modifier.fillMaxSize(),
                                topPadding = resultTop + Dimens.gapM,
                            ) {
                                items(books, key = { it.id }) { book ->
                                    SearchResultCell(
                                        title = book.displayTitle,
                                        coverModel = book.displayCoverPath,
                                        onClick = { onOpenBook(book.id) },
                                    )
                                }
                            }
                        }
                    }
                    SearchTab.COMIC -> if (moe.hoshikuze.reader.ui.comic.isJmSource()) {
                        moe.hoshikuze.reader.ui.comic.JmPage(
                            query = state.query.trim(),
                            active = expanded,
                            modifier = Modifier.fillMaxSize().padding(top = resultTop),
                        )
                    } else when {
                        comics == null || (comics.loading && comics.comics.isEmpty()) -> Box(
                            Modifier.fillMaxSize().padding(top = resultTop),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppLoadingIndicator()
                        }
                        comics.comics.isEmpty() -> EmptyState(
                            emptyStateForError(comics.error, EmptyStateKind.SearchNotFound),
                            modifier = Modifier.fillMaxSize().padding(top = resultTop),
                        )
                        else -> SearchResultGrid(
                            gridState,
                            Modifier.fillMaxSize(),
                            topPadding = resultTop + Dimens.gapM,
                        ) {
                            items(comics.comics, key = { it.id }) { comic ->
                                SearchResultCell(
                                    title = comic.title,
                                    coverModel = comic.coverUrl.takeIf { it.isNotBlank() },
                                    headers = CopyMangaImageHeaders,
                                    onClick = { onOpenComic(comic.id) },
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = searchContentTop)
                        .zIndex(2f),
                ) {
                    AppTextTabs(
                        labels = SearchTab.entries.map { it.label },
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        modifier = Modifier.padding(horizontal = Dimens.gapM, vertical = Dimens.gapS),
                        fillWidth = true,
                    )
                }
            }
        }
    }
    if (confirmClearHistory) {
        AppAlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = "清空搜索历史？",
            confirmText = "清空",
            closeOnConfirm = true,
            onConfirm = {
                confirmClearHistory = false
                viewModel.clearHistory()
            },
        )
    }
}
@Composable
private fun SearchHistory(
    history: List<String>,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().pageScroll(),
        contentPadding = contentPadding,
        overscrollEffect = null,
    ) {
        item(key = "history-header") {
            SectionHeader(
                "搜索历史",
                trailing = { SectionActionButton("清空", onClick = onClear) },
            )
        }
        itemsIndexed(history, key = { _, it -> "h:$it" }) { index, word ->
            ContentListItem(
                onClick = { onSelect(word) },
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = if (animationsEnabled()) AppTheme.motionScheme.defaultEffectsSpec() else null,
                        placementSpec = if (animationsEnabled()) AppTheme.motionScheme.defaultSpatialSpec() else null,
                        fadeOutSpec = if (animationsEnabled()) AppTheme.motionScheme.fastEffectsSpec() else null,
                    )
                    .groupedCardItem(index, history.size),
                contentPadding = ContentListDefaults.MediaPadding,
                leadingContent = {
                    Icon(AppIcons.Recent, contentDescription = null, Modifier.size(SearchIconSize))
                },
                trailingContent = {
                    Icon(
                        AppIcons.Close,
                        contentDescription = "删除「$word」",
                        modifier = Modifier
                            .size(SearchIconSize)
                            .clickable(role = Role.Button, onClick = { onRemove(word) }),
                    )
                },
            ) {
                Text(word, style = ContentListDefaults.titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
@Composable
private fun SearchResultGrid(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    topPadding: Dp,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = ShelfGridCells,
        state = state,
        modifier = modifier.pageScroll(),
        contentPadding = PaddingValues(
            start = Dimens.gapM,
            end = Dimens.gapM,
            top = topPadding,
            bottom = Dimens.gapL,
        ),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
        overscrollEffect = null,
        content = content,
    )
}
@Composable
private fun SearchResultCell(
    title: String,
    coverModel: Any?,
    headers: Map<String, String>? = null,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Column(
        Modifier
            .sinkOnPress(press)
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) {
            BookCover(
                coverModel = coverModel,
                modifier = Modifier.fillMaxSize(),
                headers = headers,
                contentDescription = null,
            )
        }
        Text(
            title,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.gapXS),
        )
    }
}
private val SearchIconSize = 25.dp
private const val SEARCH_DEBOUNCE_MS = 220L
