package moe.hoshikuze.reader.ui.comic
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.ui.components.GlassDropdownPopup
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.comic.ComicCard
import moe.hoshikuze.reader.data.comic.ComicCategory
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.ui.bookshelf.ShelfGridCells
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTextTabs
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.emptyStateForError
import moe.hoshikuze.reader.ui.components.LoadingState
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
private fun SourceMenu(jm: Boolean) {
    val prefs = koinInject<AppPrefs>()
    val scope = rememberCoroutineScope()
    val anchor = rememberGlassPopupAnchor()
    val haptic = LocalHapticFeedback.current
    var open by remember { mutableStateOf(false) }
    val color = if (open) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
    Box(contentAlignment = Alignment.CenterEnd) {
        Row(
            Modifier.height(44.dp).clickable(role = Role.DropdownList) {
                open = true
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            }.padding(horizontal = Dimens.gapS).glassPopupAnchorValue(anchor),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (jm) "JM漫画" else "拷贝漫画", modifier = Modifier.padding(end = Dimens.gapS),
                style = MiuixTheme.textStyles.body2, color = color, maxLines = 1)
            DropdownArrowEndAction(actionColor = color)
        }
        GlassDropdownPopup(show = open, anchor = anchor, onDismissRequest = { open = false },
            items = listOf(AppPrefs.COMIC_SOURCE_COPY to "拷贝漫画", "jm" to "JM漫画").map { (id, title) ->
                DropdownItem(text = title, selected = (id == "jm") == jm,
                    onClick = { scope.launch { prefs.setComicSource(id) } })
            })
    }
}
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
    val tabs = if (state.jm) jmTabs else copyTabs
    val sub = when {
        ranks.any { it.first == state.section } -> ranks
        !state.jm && updates.any { it.first == state.section } -> updates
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
                actions = { SourceMenu(state.jm) },
                bottomContent = {
                    Column {
                    AppTextTabs(
                        labels = tabs.map { it.second },
                        selectedIndex = tab,
                        onSelect = { if (it != tab) viewModel.select(tabs[it].first) },
                        modifier = Modifier.padding(horizontal = Dimens.gapM, vertical = Dimens.gapS),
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
            AnimatedContent(
                targetState = state.jm to state.section,
                transitionSpec = {
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
                        initialContentExit = fadeOut(tween(160, easing = FastOutSlowInEasing)),
                        sizeTransform = null,
                    )
                },
                label = "discoverTabFade",
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                if (page.second != "category") {
                    val gridState = rememberLazyGridState()
                    PullToRefresh(
                        isRefreshing = pullRefreshing && state.loading,
                        onRefresh = {
                            pullRefreshing = true
                            viewModel.load()
                        },
                        pullToRefreshState = rememberPullToRefreshState(),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = padding.calculateTopPadding()),
                        refreshTexts = listOf("下拉刷新", "松手刷新", "正在刷新", "刷新成功"),
                    ) {
                        RecommendGrid(state, padding, gridState, onOpenComic)
                    }
                } else {
                    CategoryList(state, padding, onOpenCategory)
                }
            }
        }
    }
}
@Composable
private fun RecommendGrid(
    state: DiscoverUiState,
    padding: PaddingValues,
    gridState: LazyGridState,
    onOpenComic: (String) -> Unit,
) {
    when {
        state.loading && state.comics.isEmpty() -> LoadingState(Modifier.padding(padding))
        state.comics.isEmpty() -> EmptyState(
            emptyStateForError(state.error, EmptyStateKind.NoContent),
            modifier = Modifier.padding(padding),
        )
        else -> LazyVerticalGrid(
            columns = ShelfGridCells,
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = Dimens.gapM,
                end = Dimens.gapM,
                top = padding.calculateTopPadding() + Dimens.gapM,
                bottom = padding.calculateBottomPadding() + Dimens.gapXL,
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
            overscrollEffect = null,
        ) {
            items(state.comics, key = { it.id }) { comic ->
                ComicGridCell(comic, onClick = { onOpenComic(comic.id) })
            }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryList(
    state: DiscoverUiState,
    padding: PaddingValues,
    onOpenCategory: (ComicCategory) -> Unit,
) {
    when {
        state.categoriesLoading && state.categories.isEmpty() -> LoadingState(Modifier.padding(padding))
        state.categories.isEmpty() -> EmptyState(
            emptyStateForError(state.categoriesError, EmptyStateKind.NoCategories),
            modifier = Modifier.padding(padding),
        )
        else -> FlowRow(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = Dimens.gapM,
                    end = Dimens.gapM,
                    top = padding.calculateTopPadding() + Dimens.gapM,
                    bottom = padding.calculateBottomPadding() + Dimens.gapXL,
                ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            state.categories.forEach { category ->
                CategoryCapsule(category.name, onClick = { onOpenCategory(category) })
            }
        }
    }
}
@Composable
private fun CategoryCapsule(
    name: String,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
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
                .squircleSurface(MiuixTheme.colorScheme.secondaryVariant, Dimens.chipHeight / 2)
                .padding(horizontal = Dimens.gapM, vertical = Dimens.gapXS),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSecondaryVariant,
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
