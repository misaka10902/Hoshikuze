package moe.hoshikuze.reader.ui.nav
import android.content.Intent
import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcherOwner
import moe.hoshikuze.reader.data.comic.ComicAuthor
import moe.hoshikuze.reader.data.comic.ComicReaderPrefs
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.ui.bookshelf.BookshelfViewModel
import moe.hoshikuze.reader.ui.comic.ComicDetailScreen
import moe.hoshikuze.reader.ui.comic.ComicReaderScreen
import moe.hoshikuze.reader.ui.comic.ComicPagedScreen
import moe.hoshikuze.reader.ui.comic.ComicPagedSource
import moe.hoshikuze.reader.ui.comic.ComicPagedViewModel
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.LocalRailContentInset
import moe.hoshikuze.reader.ui.components.LocalRailObstructionStart
import moe.hoshikuze.reader.ui.components.LocalRailProgress
import moe.hoshikuze.reader.ui.components.ScreenOverlayHost
import moe.hoshikuze.reader.ui.components.SelectionAction
import moe.hoshikuze.reader.ui.components.SelectionBarLayer
import moe.hoshikuze.reader.ui.components.isWideWindow
import moe.hoshikuze.reader.ui.components.rememberGlassBackdrop
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.detail.BookDetailScreen
import moe.hoshikuze.reader.ui.detail.BookDetailViewModel
import moe.hoshikuze.reader.ui.home.HomeScreen
import moe.hoshikuze.reader.ui.home.HomeTab
import moe.hoshikuze.reader.ui.mine.ComicDownloadsScreen
import moe.hoshikuze.reader.ui.mine.ReadingHistoryScreen
import moe.hoshikuze.reader.ui.stats.ReadingStatsScreen
import moe.hoshikuze.reader.ui.reader.ReaderScreen
import moe.hoshikuze.reader.ui.reader.ReaderViewModel
import moe.hoshikuze.reader.ui.reader.rememberReaderOrientation
import moe.hoshikuze.reader.ui.search.SearchScreen
import moe.hoshikuze.reader.ui.search.SearchViewModel
import moe.hoshikuze.reader.ui.settings.SettingsScreen
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun AppNavHost(
    externalFile: Intent? = null,
    onExternalFileHandled: (Intent) -> Unit = {},
) = key("nav-stack-v3") {
    val backStack = rememberNavBackStack<HoshikuzeRoute>(BookshelfRoute)
    val nav = remember(backStack) { HoshikuzeNavigator(backStack) }
    val readerOrientation = rememberReaderOrientation(reading = backStack.lastOrNull() is ReaderRoute)
    val backdropColor = MiuixTheme.colorScheme.surface
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var homeTab by rememberSaveable { mutableStateOf(HomeTab.DISCOVER) }
    val windowSize = rememberWindowSizeDp()
    val wide = isWideWindow(windowSize)
    val expandRail = windowSize.width >= 1200.dp
    val railState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) { railState.expanded = expandRail }
    if (externalFile != null) key(externalFile) {
        ExternalFileImport(
            request = externalFile,
            onDismiss = { onExternalFileHandled(externalFile) },
            onOpen = { id ->
                if (backStack.lastOrNull() is ReaderRoute) nav.go(ReaderRoute(id))
                else nav.openBook(id)
                onExternalFileHandled(externalFile)
            },
        )
    }
    val cornerRadius = rememberNavSystemCornerRadius()
    val effects = remember(cornerRadius, backdropColor, wide) {
        NavDisplayEffects(
            enableCornerClip = true,
            cornerClipRadius = if (wide) 0.dp else cornerRadius,
            cornerClipMode = NavCornerClipMode.Leading,
            dimAmount = 0.5f,
            blockInputDuringTransition = false,
            backdropColor = backdropColor,
        )
    }
    val appPrefs = koinInject<AppPrefs>()
    val predictiveBack = appPrefs.predictiveBackState.collectAsStateWithLifecycle().value ?: false
    val activity = LocalActivity.current
    val backDispatcher = (activity as? NavigationEventDispatcherOwner)?.navigationEventDispatcher
    DisposableEffect(backDispatcher, predictiveBack) {
        if (activity != null && backDispatcher != null && !predictiveBack) {
            val input = DirectNavigationEventInput()
            backDispatcher.addInput(input)
            val callback = OnBackInvokedCallback { input.backCompleted() }
            activity.window.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                callback,
            )
            onDispose {
                activity.window.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
                backDispatcher.removeInput(input)
            }
        } else {
            onDispose {}
        }
    }
    val currentRoute = backStack.lastOrNull()
    val immersiveRoute = currentRoute is ReaderRoute || currentRoute is ComicReaderRoute
    val showRail = wide && !immersiveRoute
    val railInset: () -> Dp = remember(showRail, railState) {
        {
            if (showRail) {
                (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) *
                    railState.progress
            } else {
                0.dp
            }
        }
    }
    val railTitleAlpha: () -> Float = remember(showRail, railState) {
        { if (showRail) railState.progress else 1f }
    }
    val railObstructionStart: () -> Dp = remember(showRail, railState) {
        {
            if (showRail && !railState.expanded && railState.collapsedWidth > 0.dp) {
                railState.collapsedStart
            } else {
                Dp.Unspecified
            }
        }
    }
    val railBackdrop = rememberGlassBackdrop(backdropColor)
    val railItems = remember {
        HomeTab.entries.map { GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.label) }
    }
    val railSecondaryItems = remember {
        listOf(GlassNavigationItem(icon = AppIcons.Search, label = "搜索", contentDescription = "搜索"))
    }
    val onRailSelect: (Int) -> Unit = { index ->
        while (backStack.size > 1) backStack.removeLastOrNull()
        if (index < HomeTab.entries.size) {
            homeTab = HomeTab.entries[index]
        } else {
            searchExpanded = true
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { _ ->
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(backdropColor)
                .then(if (railBackdrop != null) Modifier.layerBackdrop(railBackdrop) else Modifier),
        ) {
            CompositionLocalProvider(
                LocalRailProgress provides railTitleAlpha,
                LocalRailObstructionStart provides railObstructionStart,
                LocalRailContentInset provides railInset,
            ) {
    NavDisplay(
        backStack = backStack,
        onBack = { nav.back() },
        effects = effects,
    ) {
        entry<BookshelfRoute> {
            ScreenOverlayHost {
                val vm = koinViewModel<BookshelfViewModel>()
                val library = koinInject<moe.hoshikuze.reader.data.comic.ComicLibrary>()
                val searchVm = koinViewModel<SearchViewModel>()
                HomeScreen(
                    selectedTab = homeTab,
                    onSelectTab = { homeTab = it },
                    onOpenBook = { id -> searchExpanded = false; nav.openBook(id) },
                    onOpenDetail = { searchExpanded = false; nav.go(BookDetailRoute(it)) },
                    onOpenComic = { id -> searchExpanded = false; nav.go(ComicDetailRoute(id)) },
                    onOpenShelfComic = { id ->
                        searchExpanded = false
                        val resume = library.progress.value.firstOrNull { it.comicId == id }
                        nav.go(if (resume != null) ComicReaderRoute(id, resume.chapterId) else ComicDetailRoute(id))
                    },
                    onOpenCategory = { category -> searchExpanded = false; nav.go(DiscoverCategoryRoute(category.pathWord, category.name, category.top)) },
                    onOpenSearch = { searchExpanded = true },
                    onOpenSettings = { searchExpanded = false; nav.go(SettingsRoute) },
                    onOpenHistory = { searchExpanded = false; nav.go(ReadingHistoryRoute) },
                    onOpenStats = { searchExpanded = false; nav.go(ReadingStatsRoute) },
                    onOpenDownloads = { searchExpanded = false; nav.go(LocalDownloadsRoute) },
                    onHiddenCollapsed = { ids -> nav.closeBookDetail(ids) },
                    bookshelfViewModel = vm,
                    readerOpen = backStack.any { it is ReaderRoute },
                    searchExpanded = searchExpanded,
                    searchOverlay = {
                        SearchScreen(
                            expanded = searchExpanded,
                            onDismissRequest = { searchExpanded = false },
                            onOpenBook = { searchExpanded = false; nav.go(BookDetailRoute(it)) },
                            onOpenComic = { searchExpanded = false; nav.go(ComicDetailRoute(it)) },
                            viewModel = searchVm,
                        )
                    },
                )
            }
        }
        entry<BookDetailRoute> { route ->
            ScreenOverlayHost {
                val vm = koinViewModel<BookDetailViewModel> { parametersOf(route.bookId) }
                BookDetailScreen(
                    showBack = true,
                    onRead = { nav.openBook(route.bookId) },
                    onBack = { nav.back() },
                    viewModel = vm,
                )
            }
        }
        entry<ReaderRoute> { route ->
            ScreenOverlayHost {
                val vm = koinViewModel<ReaderViewModel> { parametersOf(route.bookId) }
                ReaderScreen(
                    bookId = route.bookId,
                    orientation = readerOrientation,
                    onExit = { nav.back() },
                    viewModel = vm,
                )
            }
        }
        entry<ComicDetailRoute> { route ->
            ScreenOverlayHost {
                ComicDetailScreen(
                    comicId = route.comicId,
                    onBack = { nav.back() },
                    onRead = { nav.go(ComicReaderRoute(route.comicId, it)) },
                    onOpenAuthor = { nav.go(ComicAuthorRoute(it.name, it.pathWord)) },
                )
            }
        }
        entry<ComicReaderRoute> { route ->
            ScreenOverlayHost {
                val prefs = org.koin.compose.koinInject<ComicReaderPrefs>()
                ComicReaderScreen(
                    comicId = route.comicId,
                    chapterId = route.chapterId,
                    prefs = prefs,
                    onExit = { nav.back() },
                )
            }
        }
        entry<DiscoverCategoryRoute> { route ->
            ScreenOverlayHost {
                val repo = org.koin.compose.koinInject<ComicRepository>()
                val vm = koinViewModel<ComicPagedViewModel> {
                    parametersOf(ComicPagedSource { page -> repo.categoryComics(route.theme, route.top, page) })
                }
                ComicPagedScreen(
                    title = route.name,
                    onBack = { nav.back() },
                    onOpenComic = { nav.go(ComicDetailRoute(it)) },
                    viewModel = vm,
                )
            }
        }
        entry<ComicAuthorRoute> { route ->
            ScreenOverlayHost {
                val repo = org.koin.compose.koinInject<ComicRepository>()
                val vm = koinViewModel<ComicPagedViewModel> {
                    parametersOf(ComicPagedSource { page -> repo.authorComics(ComicAuthor(route.name, route.pathWord), page) })
                }
                ComicPagedScreen(
                    title = route.name,
                    onBack = { nav.back() },
                    onOpenComic = { nav.go(ComicDetailRoute(it)) },
                    viewModel = vm,
                )
            }
        }
        entry<ReadingHistoryRoute> {
            ScreenOverlayHost {
                ReadingHistoryScreen(
                    onBack = { nav.back() },
                    onOpenComic = { nav.go(ComicDetailRoute(it)) },
                )
            }
        }
        entry<ReadingStatsRoute> {
            ScreenOverlayHost {
                ReadingStatsScreen(
                    onBack = { nav.back() },
                    viewModel = koinViewModel(),
                )
            }
        }
        entry<LocalDownloadsRoute> {
            var selectionBar by remember { mutableStateOf<List<SelectionAction>?>(null) }
            ScreenOverlayHost {
                Box(Modifier.fillMaxSize()) {
                    ComicDownloadsScreen(
                        onBack = { nav.back() },
                        onOpenComic = { nav.go(ComicDetailRoute(it)) },
                        onSelectionChange = { selectionBar = it },
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = railInset())
                            .windowInsetsPadding(
                                WindowInsets.navigationBars
                                    .union(WindowInsets.captionBar)
                                    .union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.Bottom),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        SelectionBarLayer(selectionBar, backdrop = null, enterDelayMillis = 0L)
                    }
                }
            }
        }
        entry<SettingsRoute> {
            ScreenOverlayHost {
                SettingsScreen(onBack = { nav.back() })
            }
        }
    }
            }
        }
        if (showRail) {
            GlassNavigationRail(
                items = railItems,
                secondaryItems = railSecondaryItems,
                selectedIndex = homeTab.ordinal,
                onSelect = onRailSelect,
                backdrop = railBackdrop,
                state = railState,
                modifier = Modifier
                    .windowInsetsPadding(
                        WindowInsets.statusBarsIgnoringVisibility
                            .union(WindowInsets.captionBar)
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top),
                    )
                    .consumeWindowInsets(WindowInsets.statusBars.only(WindowInsetsSides.Top)),
            )
        }
    }
    }
}
