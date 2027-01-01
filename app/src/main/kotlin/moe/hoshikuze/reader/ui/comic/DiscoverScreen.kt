package moe.hoshikuze.reader.ui.comic
import moe.hoshikuze.reader.data.comic.ComicSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.prefs.AppPrefs
import org.koin.compose.koinInject
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicCard
import moe.hoshikuze.reader.data.comic.ComicCategory
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.bookshelf.ShelfGridCells
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTextTabs
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.components.sinkOnPress
import org.koin.compose.viewmodel.koinViewModel
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
private val ranks = listOf("rankDay" to "日榜", "rankWeek" to "周榜", "rankMonth" to "月榜")
private val updates = listOf("hot" to "热门更新", "new" to "最新上架")
private val copyTabs = listOf("rec" to "推荐", "hot" to "更新", "rankDay" to "排行", "finish" to "完结", "category" to "分类")
private val jmTabs = listOf("rec" to "推荐", "new" to "最新", "rankDay" to "排行", "weekly" to "每周", "category" to "分类")

@Composable
fun DiscoverScreen(
    onOpenComic: (String) -> Unit,
    onOpenCategory: (ComicCategory) -> Unit,
    bottomBar: @Composable () -> Unit = {},
    viewModel: DiscoverViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    val prefs = koinInject<AppPrefs>()
    val sources = prefs.enabledSourcesState.collectAsStateWithLifecycle().value ?: listOf(state.source)
    val scope = rememberCoroutineScope()
    val tabs = if (state.source == ComicSource.JM) jmTabs else copyTabs
    val charts = if (state.source == ComicSource.JM) ranks + ("rankAll" to "总榜") else ranks
    val sub = when {
        charts.any { it.first == state.section } -> charts
        state.source == ComicSource.COPY && updates.any { it.first == state.section } -> updates
        else -> emptyList()
    }
    val primary = sub.firstOrNull()?.first ?: state.section
    val tab = tabs.indexOfFirst { it.first == primary }.coerceAtLeast(0)
    var pullRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(state.loading) {
        if (!state.loading) pullRefreshing = false
    }
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        bottomBar = bottomBar,
        topBar = {
            AppTopBar(
                title = "发现",
                scrollBehavior = topBarScroll,
                containerColor = pageColor,
                bottomContent = {
                    Column {
                    AppTextTabs(
                        labels = sources.map { it.label },
                        selectedIndex = sources.indexOf(state.source).coerceAtLeast(0),
                        onSelect = { index ->
                            if (sources[index] != state.source) scope.launch {
                                prefs.setComicSource(sources[index])
                            }
                        },
                        modifier = Modifier.padding(horizontal = Dimens.gapM, vertical = Dimens.gapS),
                        fillWidth = true,
                    )
                    AppTextTabs(
                        labels = tabs.map { it.second },
                        selectedIndex = tab,
                        onSelect = { if (it != tab) viewModel.select(tabs[it].first) },
                        modifier = Modifier.padding(start = Dimens.gapM, end = Dimens.gapM, bottom = Dimens.gapS),
                        fillWidth = true,
                    )
                    if (sub.isNotEmpty()) AppTextTabs(
                        labels = sub.map { it.second },
                        selectedIndex = sub.indexOfFirst { it.first == state.section },
                        onSelect = { viewModel.select(sub[it].first) },
                        modifier = Modifier.padding(start = Dimens.gapM, end = Dimens.gapM, bottom = Dimens.gapS),
                        fillWidth = true,
                    )
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding.horizontalOnly())
                .pageScroll(),
        ) {
            key(state.source, state.section) {
                val grid = rememberLazyGridState()
                val category = state.section == "category"
                val dirty = category && state.draft != state.applied
                LaunchedEffect(state.more, state.paging, state.auto, dirty, state.comics.size) {
                    if (state.more && !state.paging && state.auto && !dirty) {
                        snapshotFlow { grid.layoutInfo }.collect { info ->
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                            if (last >= 0 && last >= info.totalItemsCount - 4) viewModel.more()
                        }
                    }
                }
                PullToRefresh(
                    isRefreshing = pullRefreshing && state.loading,
                    onRefresh = {
                        pullRefreshing = true
                        grid.requestScrollToItem(0)
                        viewModel.load()
                    },
                    pullToRefreshState = rememberPullToRefreshState(),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = padding.calculateTopPadding()),
                    refreshTexts = listOf("下拉刷新", "松手刷新", "正在刷新", "刷新完成"),
                ) {
                    LazyVerticalGrid(
                        columns = ShelfGridCells, state = grid,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Dimens.gapM, end = Dimens.gapM,
                            top = padding.calculateTopPadding() + Dimens.gapM,
                            bottom = padding.calculateBottomPadding() + Dimens.gapXL,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                        overscrollEffect = null,
                    ) {
                        if (category) item(key = "filter-header", span = { GridItemSpan(maxLineSpan) }) {
                            FilterHeader(state, viewModel)
                        }
                        items(state.comics, key = { it.id }) { comic ->
                            ComicGridCell(comic, onClick = { onOpenComic(comic.id) })
                        }
                        // A stable footer must not anchor the viewport when cards are inserted before it.
                        item(key = "filter-footer-${state.comics.size}", span = { GridItemSpan(maxLineSpan) }) {
                            val message = when {
                                state.loading || state.paging -> "正在加载…"
                                dirty -> ""
                                state.error != null -> "加载失败，稍后点击重试"
                                state.more && state.comics.isEmpty() -> "当前批次没有匹配，点击继续查找"
                                state.more -> "加载更多"
                                state.comics.isEmpty() -> "暂无匹配结果"
                                else -> ""
                            }
                            if (message.isNotEmpty()) Box(
                                Modifier.fillMaxWidth().clickable(enabled = !state.paging && !state.loading &&
                                    (state.more || state.error != null)) {
                                    if (state.more) viewModel.more() else viewModel.load()
                                }.padding(16.dp), contentAlignment = Alignment.Center,
                            ) { Text(message, style = MiuixTheme.textStyles.body2) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterHeader(state: DiscoverUiState, vm: DiscoverViewModel) {
    val groups = if (state.source == ComicSource.JM) listOf("类型" to state.categories) else listOf(
        "地区" to state.categories.filter { it.top && it.pathWord != "finish" },
        "题材" to state.categories.filterNot { it.top },
        "状态" to state.categories.filter { it.pathWord == "finish" },
    )
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (state.draft != state.applied) "下拉刷新应用筛选" else "已应用筛选",
                style = MiuixTheme.textStyles.body2)
            Text("重置", Modifier.clickable { vm.toggle("") }.padding(10.dp),
                color = MiuixTheme.colorScheme.primary)
        }
        if (state.categoryError) Text("分类加载失败，点击重试", Modifier.clickable { vm.select("category") })
        groups.forEach { (label, entries) ->
            if (entries.isNotEmpty()) {
                Text(label, style = MiuixTheme.textStyles.body2, modifier = Modifier.padding(vertical = 4.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entries.forEach { c ->
                        CategoryCapsule(c.name, c.pathWord in state.draft) { vm.toggle(c.pathWord) }
                    }
                }
            }
        }
    }
}
@Composable
private fun CategoryCapsule(
    name: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .semantics { selected = checked }
            .defaultMinSize(minHeight = Dimens.touchTarget)
            .sinkOnPress(press)
            .clickable(
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .heightIn(min = Dimens.chipHeight)
                .squircleSurface(if (checked) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.secondaryVariant, Dimens.chipHeight / 2)
                .padding(horizontal = Dimens.gapM, vertical = Dimens.gapXS),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name,
                style = MiuixTheme.textStyles.body2,
                color = if (checked) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSecondaryVariant,
                maxLines = 1,
            )
        }
    }
}
@Composable
internal fun ComicGridCell(
    comic: ComicCard,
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
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f),
        ) {
            BookCover(
                coverModel = comic.coverUrl.takeIf { it.isNotBlank() },
                modifier = Modifier.fillMaxSize(),
                headers = CopyMangaImageHeaders,
                contentDescription = null,
            )
        }
        Text(
            comic.title,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = Dimens.gapXS),
        )
        if (comic.author.isNotBlank()) {
            Text(
                comic.author,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
