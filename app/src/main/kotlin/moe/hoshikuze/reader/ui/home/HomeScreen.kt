package moe.hoshikuze.reader.ui.home
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.data.comic.ComicCategory
import moe.hoshikuze.reader.ui.bookshelf.BookshelfScreen
import moe.hoshikuze.reader.ui.bookshelf.BookshelfViewModel
import moe.hoshikuze.reader.ui.comic.DiscoverScreen
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.BottomScrim
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdropActive
import moe.hoshikuze.reader.ui.components.LocalTopBarTransition
import moe.hoshikuze.reader.ui.components.SelectionAction
import moe.hoshikuze.reader.ui.components.rememberGlassBackdrop
import moe.hoshikuze.reader.ui.components.rememberHapticClick
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.components.SelectionBarLayer
import moe.hoshikuze.reader.ui.mine.ProfileScreen
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.theme.MiuixTheme
private enum class HomeTab(val label: String, val icon: ImageVector) {
    DISCOVER("发现", AppIcons.Book),
    SHELF("书架", AppIcons.RecentTasks),
    MINE("我的", AppIcons.ContactsFill),
}
private val RAIL_MIN_WIDTH = 480.dp
private val NAV_HEIGHT = 52.dp
@Composable
fun HomeScreen(
    onOpenBook: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenComic: (String) -> Unit,
    onOpenShelfComic: (String) -> Unit,
    onOpenCategory: (ComicCategory) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenDownloads: () -> Unit,
    onHiddenCollapsed: (Set<String>) -> Unit,
    bookshelfViewModel: BookshelfViewModel,
    readerOpen: Boolean,
    searchExpanded: Boolean = false,
    searchOverlay: @Composable () -> Unit = {},
) {
    val searchBarAlpha = rememberGlassSearchBarAlpha(searchExpanded)
    val topBarTransition = Modifier.glassSearchBarTransition(searchExpanded) { 1f }
    var tab by rememberSaveable { mutableStateOf(HomeTab.DISCOVER) }
    val pagerState = rememberPagerState(initialPage = tab.ordinal, pageCount = { HomeTab.entries.size })
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { tab = HomeTab.entries[it] }
    }
    val selectTab: (Int) -> Unit = { index ->
        tab = HomeTab.entries[index]
        coroutineScope.launch { pagerState.springAnimateToPage(index) }
    }
    val items = remember {
        HomeTab.entries.map { GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.label) }
    }
    val navGroupWidth = HomeDockGeometry.groupWidth(items.size, NAV_HEIGHT)
    val density = LocalDensity.current
    val pageColor = settingsPageColor()
    val navBackdrop = if (tab == HomeTab.DISCOVER && moe.hoshikuze.reader.ui.comic.isJmSource()) null else rememberGlassBackdrop(pageColor)
    val bottomDockInset = with(density) {
        WindowInsets.navigationBarsIgnoringVisibility
            .union(WindowInsets.captionBar)
            .union(WindowInsets.displayCutout)
            .getBottom(density).toDp()
    }.coerceAtLeast(24.dp)
    val horizontalSafeInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBarsIgnoringVisibility)
        .only(WindowInsetsSides.Horizontal)
    var navBarHeightPx by remember { mutableIntStateOf(0) }
    val barLift = if (navBarHeightPx > 0) {
        with(density) { navBarHeightPx.toDp() }
    } else {
        NAV_HEIGHT + bottomDockInset
    }
    val barHeight = barLift + 12.dp
    val wide = with(density) {
        LocalWindowInfo.current.containerSize.width.toDp() >= RAIL_MIN_WIDTH
    }
    var selectionBar by remember { mutableStateOf<List<SelectionAction>?>(null) }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalTopBarTransition provides topBarTransition) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = searchBarAlpha.value }) {
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight().then(if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier)) {
                            HomeTabPager(pagerState, Modifier.matchParentSize(), enabled = selectionBar == null) { page ->
                                CompositionLocalProvider(LocalOverlayBackdropActive provides (page == tab.ordinal)) {
                                    TabContent(
                                        HomeTab.entries[page], searchExpanded, onOpenBook, onOpenDetail, onOpenComic, onOpenShelfComic, onOpenCategory, onOpenSettings, onOpenHistory, onOpenStats, onOpenDownloads, onHiddenCollapsed, bookshelfViewModel, readerOpen,
                                        onSelectionChange = { selectionBar = it },
                                    )
                                }
                            }
                        }
                        GlassNavigationRail(
                            items = items,
                            selectedIndex = tab.ordinal,
                            onSelect = { if (selectionBar == null) selectTab(it) },
                            backdrop = navBackdrop,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = 96.dp)
                            .windowInsetsPadding(horizontalSafeInsets)
                            .padding(bottom = bottomDockInset),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        SelectionBarLayer(selectionBar, navBackdrop, enterDelayMillis = 0L)
                    }
                } else {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().then(if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier)) {
                            HomeTabPager(pagerState, Modifier.matchParentSize(), enabled = selectionBar == null) { page ->
                                CompositionLocalProvider(LocalOverlayBackdropActive provides (page == tab.ordinal)) {
                                    TabContent(
                                        HomeTab.entries[page], searchExpanded, onOpenBook, onOpenDetail, onOpenComic, onOpenShelfComic, onOpenCategory, onOpenSettings, onOpenHistory, onOpenStats, onOpenDownloads, onHiddenCollapsed, bookshelfViewModel, readerOpen,
                                        bottomBar = { Box(Modifier.fillMaxWidth().height(barHeight)) },
                                        floatingAboveBarHeight = barLift,
                                        onSelectionChange = { selectionBar = it },
                                    )
                                }
                            }
                        }
                        BottomScrim(modifier = Modifier.align(Alignment.BottomCenter))
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .windowInsetsPadding(horizontalSafeInsets)
                                .padding(bottom = bottomDockInset)
                                .onSizeChanged { navBarHeightPx = it.height },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .widthIn(max = navGroupWidth)
                                    .fillMaxWidth(),
                            ) {
                                GlassNavigationBar(
                                    items = items,
                                    selectedIndex = tab.ordinal,
                                    onSelect = { if (selectionBar == null) selectTab(it) },
                                    backdrop = navBackdrop,
                                    defaultWindowInsetsPadding = false,
                                    visible = selectionBar == null,
                                    height = NAV_HEIGHT,
                                    trailingAction = {
                                        GlassIconButton(
                                            onClick = rememberHapticClick(onOpenSearch),
                                            backdrop = navBackdrop,
                                            size = NAV_HEIGHT,
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.Search,
                                                contentDescription = "搜索",
                                                tint = MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.8f),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .windowInsetsPadding(horizontalSafeInsets)
                                .padding(bottom = bottomDockInset),
                            contentAlignment = Alignment.Center,
                        ) {
                            SelectionBarLayer(selectionBar, navBackdrop, enterDelayMillis = 100L)
                        }
                    }
                }
            }
        }
        searchOverlay()
    }
}
@Composable
private fun TabContent(
    tab: HomeTab,
    searchExpanded: Boolean,
    onOpenBook: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    onOpenComic: (String) -> Unit,
    onOpenShelfComic: (String) -> Unit,
    onOpenCategory: (ComicCategory) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenDownloads: () -> Unit,
    onHiddenCollapsed: (Set<String>) -> Unit,
    bookshelfViewModel: BookshelfViewModel,
    readerOpen: Boolean,
    bottomBar: @Composable () -> Unit = {},
    floatingAboveBarHeight: Dp = 0.dp,
    onSelectionChange: (List<SelectionAction>?) -> Unit = {},
) {
    when (tab) {
        HomeTab.DISCOVER -> if (moe.hoshikuze.reader.ui.comic.isJmSource()) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().statusBarsPadding()) {
                moe.hoshikuze.reader.ui.comic.JmPage(
                    query = "",
                    active = LocalOverlayBackdropActive.current && !searchExpanded,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                bottomBar()
            }
        } else DiscoverScreen(
            onOpenComic = onOpenComic,
            onOpenCategory = onOpenCategory,
            bottomBar = bottomBar,
        )
        HomeTab.SHELF -> BookshelfScreen(
            onOpenBook = onOpenBook,
            onOpenDetail = onOpenDetail,
            onOpenComic = onOpenShelfComic,
            onOpenComicDetail = onOpenComic,
            onHiddenCollapsed = onHiddenCollapsed,
            viewModel = bookshelfViewModel,
            bottomBar = bottomBar,
            floatingAboveBarHeight = floatingAboveBarHeight,
            readerOpen = readerOpen,
            onSelectionChange = onSelectionChange,
        )
        HomeTab.MINE -> ProfileScreen(
            onOpenSettings = onOpenSettings,
            onOpenHistory = onOpenHistory,
            onOpenStats = onOpenStats,
            onOpenDownloads = onOpenDownloads,
            bottomBar = bottomBar,
        )
    }
}
@Composable
private fun HomeTabPager(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable (Int) -> Unit,
) {
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    HorizontalPager(
        state = pagerState,
        modifier = modifier.pagerGestureOverride(pagerState, flingBehavior, enabled = enabled),
        userScrollEnabled = false,
        flingBehavior = flingBehavior,
        pageNestedScrollConnection = PagerGestureNestedScrollConnection,
        overscrollEffect = null,
        beyondViewportPageCount = 0,
    ) { page -> content(page) }
}
