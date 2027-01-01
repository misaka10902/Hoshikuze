package moe.hoshikuze.reader.ui.reader
import android.app.Activity
import android.content.ClipData
import android.view.WindowManager
import moe.hoshikuze.reader.MainActivity
import moe.hoshikuze.reader.ui.theme.AppTheme
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import moe.hoshikuze.reader.core.model.LinkTarget
import moe.hoshikuze.reader.reader.render.PageAnnotationHit
import moe.hoshikuze.reader.reader.render.PageCanvas
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.reader.render.SelectionEnd
import moe.hoshikuze.reader.reader.render.moveSelectionEnd
import moe.hoshikuze.reader.reader.render.stepSelectionEnd
import moe.hoshikuze.reader.reader.render.selectionHandlePosition
import moe.hoshikuze.reader.reader.render.imageAt
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.render.extendSelection
import moe.hoshikuze.reader.reader.render.selectWordAt
import moe.hoshikuze.reader.reader.render.readableSelectionText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextAlign
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.ErrorState
import moe.hoshikuze.reader.ui.components.AppTextButton
import moe.hoshikuze.reader.ui.components.FloatingGlassBar
import top.yukonga.miuix.kmp.basic.Icon
import moe.hoshikuze.reader.ui.components.LocalBarBackdrop
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdrop
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdropRegistry
import moe.hoshikuze.reader.ui.components.LocalOverlayPageColor
import moe.hoshikuze.reader.ui.components.recordGlassBackdrop
import moe.hoshikuze.reader.ui.components.rememberGlassBackdrop
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import androidx.compose.runtime.snapshotFlow
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.Motion
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.bottomBarEnter
import moe.hoshikuze.reader.ui.components.bottomBarExit
import moe.hoshikuze.reader.ui.components.scrimEnter
import moe.hoshikuze.reader.ui.components.scrimExit
import moe.hoshikuze.reader.ui.components.sheetBottomInset
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.TapZones
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.isLandscapeWindow
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.theme.AppShapes
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.flip.FlipController
import moe.hoshikuze.reader.reader.flip.PageFlipContainer
import moe.hoshikuze.reader.reader.flip.ScrollPageReader
import moe.hoshikuze.reader.reader.flip.ScrollPageState
import moe.hoshikuze.reader.reader.flip.scrollContentBottom
import moe.hoshikuze.reader.reader.flip.scrollContentTop
import moe.hoshikuze.reader.reader.measure.ComposeTextMeasureFacade
import moe.hoshikuze.reader.data.repo.ReaderFontStore
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.paginate.RaisedReaderHeader
import moe.hoshikuze.reader.util.KeyEventBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.luminance
private const val READER_ACTION_HINT_MS = 8_000L
private const val READER_TOAST_MS = 1_800L
private const val PAGE_GLASS_LINGER_MS = 600L
private data class ScrollSelectionTarget(val page: PageSpec, val offsetY: Float)
internal enum class ReaderFooterHint { SEARCH, JUMP, BOOK_END }
internal fun readerFooterHint(
    available: Boolean,
    searchResult: Boolean,
    jumpBack: Boolean,
    atBookEnd: Boolean,
): ReaderFooterHint? = when {
    !available -> null
    searchResult -> ReaderFooterHint.SEARCH
    jumpBack -> ReaderFooterHint.JUMP
    atBookEnd -> ReaderFooterHint.BOOK_END
    else -> null
}
@Composable
internal fun ReaderScreen(
    bookId: String,
    orientation: ReaderOrientationSetting,
    onExit: () -> Unit,
    viewModel: ReaderViewModel,
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val app = MiuixTheme.colorScheme
    val lightApp = app.surface.luminance() > 0.5f
    val bookmarkAccent = paperAccent(Color(session.settings.theme.background), app.primary)
    val windowSize = rememberWindowSizeDp()
    val displaySession = if (isLandscapeWindow(windowSize) && session.settings.flipAnimation == FlipAnimation.SCROLL) {
        session.copy(settings = session.settings.copy(flipAnimation = FlipAnimation.NONE))
    } else {
        session
    }
    ReaderOverlayHost(session.settings) {
        ReaderScreenContent(bookId, orientation, onExit, viewModel, displaySession, lightApp, bookmarkAccent)
    }
}
@Composable
internal fun ReaderOverlayHost(settings: ReaderSettings, content: @Composable () -> Unit) {
    val paper = Color(settings.theme.background)
    val backdrop = rememberGlassBackdrop(paper)
    CompositionLocalProvider(
        LocalOverlayBackdrop provides backdrop,
        LocalOverlayPageColor provides paper,
        LocalOverlayBackdropRegistry provides null,
    ) {
        ReaderThemeScope(settings.theme) {
            Scaffold(Modifier.fillMaxSize(), containerColor = Color.Transparent) {
                content()
            }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderScreenContent(
    bookId: String,
    orientation: ReaderOrientationSetting,
    onExit: () -> Unit,
    viewModel: ReaderViewModel,
    session: ReaderSessionUi,
    lightApp: Boolean,
    bookmarkAccent: Color,
) {
    val pageUi by viewModel.page.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    var showTextSearch by rememberSaveable { mutableStateOf(false) }
    var selection by remember { mutableStateOf<TextSelection?>(null) }
    var menuSheetOpen by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        snapshotFlow { menuSheetOpen || showTextSearch }
            .collect(viewModel::setReaderSheetOpen)
    }
    val showOverlayBars = overlay.menuVisible || showTextSearch
    val showRaisedHeader = !WindowInsets.areStatusBarsVisible
    val motion = AppTheme.motionScheme
    val menuProgress = animateFloatAsState(
        targetValue = if (overlay.menuVisible) 1f else 0f,
        animationSpec = if (overlay.menuVisible) motion.defaultEffectsSpec() else motion.fastEffectsSpec(),
        label = "readerMenuChapterTitle",
    )
    val scrollTransitionLoading = pageUi.loading && pageUi.scrollTransitionLoading &&
        session.settings.flipAnimation == FlipAnimation.SCROLL
    val textMatch by viewModel.textMatch.collectAsStateWithLifecycle()
    val searchDestination by viewModel.textSearchDestination.collectAsStateWithLifecycle()
    val onSearchResultPage = searchDestination?.isOnPage(pageUi.page?.spec) == true
    val scrollState = remember(bookId) { ScrollPageState() }
    val bookmarks = rememberReaderBookmarks(viewModel, pageUi, overlay, scrollState)
    val landing = bookmarkHighlight(
        viewModel, pageUi.page?.spec, scrollState,
        bookmarkAccent,
    )
    val readingHighlight = landing ?: textMatch?.takeIf { it.position.chapterIndex == pageUi.chapterIndex }?.selection
    val scope = rememberCoroutineScope()
    val jumpBackHint by viewModel.jumpBackHint.collectAsStateWithLifecycle()
    var requestedFootnote by remember(pageUi.chapterIndex, pageUi.pageInChapter) {
        mutableStateOf<PageAnnotationHit.Footnote?>(null)
    }
    var activeFootnote by remember(pageUi.chapterIndex, pageUi.pageInChapter) {
        mutableStateOf<ActiveFootnote?>(null)
    }
    LaunchedEffect(requestedFootnote) {
        val hit = requestedFootnote ?: return@LaunchedEffect
        activeFootnote = hit.openFootnote(
            resolve = viewModel::resolveFootnote,
            onJump = { viewModel.jumpToInternalLink(it, pageUi.chapterTitle) },
            onFailure = { viewModel.showMessage("无法读取该条注释内容") },
        )
        requestedFootnote = null
    }
    val onAnnotationTap: (PageAnnotationHit) -> Boolean = { hit ->
        when (hit) {
            is PageAnnotationHit.Footnote -> {
                requestedFootnote = hit
                true
            }
            is PageAnnotationHit.Link -> {
                requestedFootnote = null
                activeFootnote = null
                (hit.link.target as? LinkTarget.Internal)?.let {
                    viewModel.jumpToInternalLink(it, pageUi.chapterTitle)
                }
                true
            }
        }
    }
    val density = LocalDensity.current
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val keyBus = koinInject<KeyEventBus>()
    val flipController = remember { FlipController() }
    val requestReaderFlip = rememberUpdatedState<(FlipDirection) -> Unit> {
        flipController.requestFlip(it)
    }
    val appPrefs = koinInject<moe.hoshikuze.reader.data.prefs.AppPrefs>()
    val themeConfig = appPrefs.themeState.collectAsStateWithLifecycle().value
        ?: moe.hoshikuze.reader.ui.theme.ThemeConfig()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val effectiveDark = when (themeConfig.mode) {
        moe.hoshikuze.reader.ui.theme.ThemeMode.LIGHT -> false
        moe.hoshikuze.reader.ui.theme.ThemeMode.DARK -> true
        moe.hoshikuze.reader.ui.theme.ThemeMode.SYSTEM -> systemDark
    }
    LaunchedEffect(effectiveDark) { viewModel.setDarkActive(effectiveDark) }
    val view = LocalView.current
    val windowSize = LocalWindowInfo.current.containerSize
    val windowDp = rememberWindowSizeDp()
    val dualPage = isLandscapeWindow(windowDp) && session.settings.flipAnimation != FlipAnimation.SCROLL
    val rootInsets = remember(view, windowSize) { ViewCompat.getRootWindowInsets(view) }
    val seed = rootInsets?.getInsets(WindowInsetsCompat.Type.displayCutout())
    val live = WindowInsets.displayCutout
    val layoutDirection = LocalLayoutDirection.current
    val l = live.getLeft(density, layoutDirection)
    val t = live.getTop(density)
    val r = live.getRight(density, layoutDirection)
    val b = live.getBottom(density)
    val cutout = if (l == 0 && t == 0 && r == 0 && b == 0 && seed != null) {
        IntInsets(seed.left, seed.top, seed.right, seed.bottom)
    } else {
        IntInsets(l, t, r, b)
    }
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.getTop(density).takeIf { it > 0 }
        ?: rootInsets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0
    val statusArea = remember(view, windowSize, cutout, statusBarTop) {
        val displayCutout = ViewCompat.getRootWindowInsets(view)?.displayCutout
        ReaderStatusArea(
            statusBarTop,
            displayCutout?.boundingRects.orEmpty().map { IntRect(it.left, it.top, it.right, it.bottom) },
            displayCutout?.waterfallInsets?.top ?: 0,
        )
    }
    val viewport = IntSize(windowSize.width, windowSize.height)
    val infoLineHeight = pageInfoTextStyle().lineHeight
    val s = session.settings
    val spec = remember(
        viewport, dualPage, s.fontSizeSp, s.titleScale, s.fontId, s.lineSpacingMult, s.paragraphSpacingEm,
        s.marginHorizontalDp, s.marginVerticalDp, s.firstLineIndentEm, s.justify, s.letterSpacingEm,
        s.bodyFontWeight, s.showImages, s.showStatusBar, s.usesRaisedHeader,
        s.hasVisibleHeader, s.hasVisibleFooter,
        s.effectiveHeaderTopSpacingDp, s.effectiveTitleTopSpacingDp,
        density, cutout, infoLineHeight, statusArea, layoutDirection,
    ) {
        if (viewport.width <= 0 || viewport.height <= 0) null
        else buildLayoutSpec(
            if (dualPage) IntSize(viewport.width / 2, viewport.height) else viewport,
            session.settings, density, cutout, infoLineHeight,
            statusArea, layoutDirection,
        )
    }
    val layout = pageUi.layout ?: spec
    val fontRegistry = koinInject<ReaderFontStore>().registry
    LaunchedEffect(spec) {
        val settled = spec ?: return@LaunchedEffect
        val facade = ComposeTextMeasureFacade(fontFamilyResolver, density, fontRegistry)
        viewModel.onLayoutReady(facade, settled)
    }
    LaunchedEffect(Unit) {
        keyBus.flipEvents.collect {
            requestReaderFlip.value(it)
        }
    }
    DisposableEffect(Unit) {
        onDispose { keyBus.volumeFlipEnabled = false }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.onReaderStarted()
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushProgress()
                viewModel.onReaderStopped()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.flushProgress()
            viewModel.onReaderStopped()
        }
    }
    var anchor by remember { mutableStateOf<TextSelection?>(null) }
    var scrollSelectionTarget by remember { mutableStateOf<ScrollSelectionTarget?>(null) }
    fun updateSelection(updated: TextSelection?) {
        selection = updated
    }
    fun clearSelection() {
        updateSelection(null)
        anchor = null
        scrollSelectionTarget = null
    }
    LaunchedEffect(
        pageUi.page?.spec, spec, session.settings.flipAnimation, session.settings.simplifyChinese,
        session.textSelectionEnabled, overlay.menuVisible,
    ) {
        clearSelection()
    }
    val scrollTarget = scrollSelectionTarget
    val scrollPageSpec = scrollTarget?.page
    val currentPage = pageUi.page
    val previousPage = pageUi.prevPage
    val nextPage = pageUi.nextPage
    val selectionPage = if (scrollPageSpec == null) currentPage else when (scrollPageSpec) {
        currentPage?.spec -> currentPage
        previousPage?.spec -> previousPage
        nextPage?.spec -> nextPage
        pageUi.afterNextPage?.spec -> pageUi.afterNextPage
        else -> null
    }
    LaunchedEffect(scrollPageSpec, selectionPage?.spec) {
        if (scrollPageSpec != null && selectionPage == null) clearSelection()
    }
    val selectionHandles = remember(selectionPage, layout, selection, scrollTarget?.offsetY) {
        val selected = selection
        if (selectionPage == null || layout == null || selected == null) emptyMap()
        else SelectionEnd.entries.mapNotNull { edge ->
            val position = selectionPage.selectionHandlePosition(selected, edge, layout) ?: return@mapNotNull null
            if (scrollTarget == null) return@mapNotNull edge to position
            val shifted = position.anchor + Offset(0f, scrollTarget.offsetY)
            val lineCenterY = position.lineCenterY + scrollTarget.offsetY
            val lineTop = lineCenterY - (shifted.y - lineCenterY)
            val contentBottom = scrollContentBottom(layout)
            if (shifted.y <= scrollContentTop(layout) || lineTop >= contentBottom) return@mapNotNull null
            edge to position.copy(anchor = Offset(shifted.x, minOf(shifted.y, contentBottom)), lineCenterY = lineCenterY)
        }.toMap()
    }
    val selectionHandlesLatest = rememberUpdatedState(selectionHandles)
    var viewingImage by remember { mutableStateOf<String?>(null) }
    var quickAdjust by remember { mutableStateOf<QuickAdjust?>(null) }
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val volumeFlip = session.settings.volumeKeyFlip &&
        session.settings.flipAnimation != FlipAnimation.SCROLL &&
        !overlay.menuVisible &&
        !overlay.readerSheetOpen &&
        pageUi.error == null &&
        !pageUi.loading &&
        spec != null &&
        selection == null &&
        viewingImage == null
    LaunchedEffect(volumeFlip) { keyBus.volumeFlipEnabled = volumeFlip }
    BackHandler(
        enabled = !overlay.readerSheetOpen && !showTextSearch &&
            (activeFootnote != null || overlay.menuVisible || selection != null),
    ) {
        when {
            activeFootnote != null -> activeFootnote = null
            selection != null -> clearSelection()
            overlay.menuVisible -> viewModel.toggleMenu()
            else -> Unit
        }
    }
    val activity = LocalActivity.current
    BrightnessEffect((activity as? MainActivity)?.readerBrightness, session.settings.brightnessOverride)
    KeepScreenOnEffect(activity, session.settings.keepScreenOn)
    ReaderSystemBarsEffect(
        activity,
        showNavigationBar = showOverlayBars,
        showStatusBar = session.settings.showStatusBar || (showOverlayBars && !session.settings.usesRaisedHeader),
        lightPaper = !session.settings.theme.isDark,
        lightApp = lightApp,
    )
    val paper = LocalOverlayPageColor.current
    val pageBackdrop = LocalOverlayBackdrop.current
    var toastVisible by remember { mutableStateOf(false) }
    val modalVisible = showOverlayBars || menuSheetOpen || overlay.readerSheetOpen
    val paperAccessible = !modalVisible && selection == null && activeFootnote == null && viewingImage == null
    val footerHint = readerFooterHint(
        available = paperAccessible && bookmarks.notice == null,
        searchResult = onSearchResultPage && !pageUi.loading,
        jumpBack = jumpBackHint != null && !onSearchResultPage,
        atBookEnd = pageUi.atBookEnd,
    )
    val recordPage = if (pageBackdrop == null) false else {
        val visible = modalVisible || selection != null || activeFootnote != null ||
            footerHint != null || bookmarks.notice != null || quickAdjust != null || toastVisible
        var lingering by remember { mutableStateOf(false) }
        LaunchedEffect(visible) {
            if (visible) {
                lingering = true
            } else if (lingering) {
                delay(PAGE_GLASS_LINGER_MS)
                lingering = false
            }
        }
        visible || lingering
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(paper)
    ) {
        var firstContentShown by remember { mutableStateOf(false) }
        var splashVisible by remember { mutableStateOf(false) }
        LaunchedEffect(pageUi.loading, layout) {
            if (!pageUi.loading && layout != null) firstContentShown = true
        }
        LaunchedEffect(Unit) {
            delay(Motion.READER_SPLASH_DELAY_MS)
            if (firstContentShown) return@LaunchedEffect
            splashVisible = true
            delay(Motion.READER_SPLASH_MIN_MS)
            snapshotFlow { firstContentShown }.first { it }
            splashVisible = false
        }
        val quickHandler = rememberUpdatedState(
            QuickAdjustHandler(
                fontSize = { session.settings.fontSizeSp },
                onFontSize = { sp ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    viewModel.previewSettings(session.settings.copy(fontSizeSp = sp))
                },
                onFinish = { viewModel.commitSettings() },
                onHud = { quickAdjust = it },
            ),
        )
        val quickAdjustEnabled = paperAccessible &&
            pageUi.error == null &&
            !pageUi.loading &&
            layout != null
        val onImageTap: (PageItem.ImageBox) -> Boolean = { box ->
            if (box.failed) {
                viewModel.retryImage(box)
                true
            } else {
                false
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .recordGlassBackdrop(pageBackdrop.takeIf { recordPage })
                .quickAdjustGestures(
                    enabled = quickAdjustEnabled,
                    pinch = session.settings.pinchFontSize,
                    handler = quickHandler,
                ),
        ) {
            when {
                pageUi.error != null -> {
                    ErrorState(
                        title = "章节加载失败",
                        message = checkNotNull(pageUi.error),
                        onRetry = viewModel::retry,
                        tertiaryLabel = "返回书架",
                        onTertiary = onExit,
                    )
                }
                (pageUi.loading && !scrollTransitionLoading) || layout == null -> {
                    if (firstContentShown) {
                        DelayedChapterSpinner(Color(session.settings.theme.textColor), Modifier.align(Alignment.Center))
                    } else AnimatedVisibility(
                        visible = splashVisible,
                        modifier = Modifier.align(Alignment.Center),
                        enter = scrimEnter(),
                        exit = scrimExit(),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BookCover(
                                coverModel = session.coverPath,
                                modifier = Modifier.size(
                                    Dimens.readerSplashCoverWidth,
                                    Dimens.readerSplashCoverHeight,
                                ),
                            )
                            Spacer(Modifier.height(Dimens.gapXL))
                            AppLoadingIndicator(color = Color(session.settings.theme.textColor))
                        }
                    }
                }
                session.settings.flipAnimation == FlipAnimation.SCROLL -> {
                    val layoutLatest = rememberUpdatedState(layout)
                    val selectionPageLatest = rememberUpdatedState(selectionPage)
                    Box(
                        Modifier.fillMaxSize().dragSelectionHandles(selectionHandlesLatest) { edge, position ->
                            val selected = selection ?: return@dragSelectionHandles
                            val target = scrollSelectionTarget ?: return@dragSelectionHandles
                            val page = selectionPageLatest.value ?: return@dragSelectionHandles
                            val activeLayout = layoutLatest.value
                            val y = position.y.coerceIn(scrollContentTop(activeLayout), scrollContentBottom(activeLayout))
                            updateSelection(page.moveSelectionEnd(selected, edge, position.x, y - target.offsetY, activeLayout))
                        },
                    ) {
                        ScrollPageReader(
                            scrollState = scrollState,
                            onTrace = viewModel::traceInteraction,
                            highlight = readingHighlight,
                            showBookTextColor = session.settings.showBookTextColor,
                            selectedPage = scrollPageSpec,
                            textSelection = selection,
                            onTextSelection = if (!session.textSelectionEnabled || overlay.menuVisible) null else { page, offsetY, selected ->
                                if (selection == null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scrollSelectionTarget = ScrollSelectionTarget(page, offsetY)
                                }
                                updateSelection(selected)
                            },
                            onClearSelection = ::clearSelection,
                            current = pageUi.page,
                            prev = pageUi.prevPage,
                            next = pageUi.nextPage,
                            afterNext = pageUi.afterNextPage,
                            layout = layout,
                            theme = session.settings.theme,
                            hasPrev = pageUi.hasPrev,
                            hasNext = pageUi.hasNext,
                            gesturesEnabled = !menuSheetOpen && !showTextSearch &&
                                !overlay.readerSheetOpen,
                            waitingForPage = scrollTransitionLoading,
                            tapZones = TapZones.DEFAULT,
                            onFlip = { viewModel.flip(it) },
                            onCenterTap = { viewModel.toggleMenu() },
                            onScroll = {
                                if (overlay.menuVisible) viewModel.dismissMenu()
                            },
                            onImageTap = onImageTap.takeUnless { overlay.menuVisible },
                            onAnnotationTap = onAnnotationTap.takeUnless { overlay.menuVisible || activeFootnote != null },
                            onImageLongPress = if (!session.settings.showImages || overlay.menuVisible) null else { box ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewingImage = box.resourceId
                            },
                        )
                        PageInfoBar(pageUi, session, layout, showRaisedHeader, menuProgress)
                        SelectionHandles(selectionHandles, Color(session.settings.theme.textColor), Modifier.matchParentSize())
                    }
                }
                dualPage -> {
                    val gesturesEnabled = !overlay.menuVisible && !overlay.readerSheetOpen &&
                        !menuSheetOpen && !showTextSearch
                    Box(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                PageCanvas(
                                    page = pageUi.page,
                                    layout = layout,
                                    theme = session.settings.theme,
                                    modifier = Modifier.fillMaxSize(),
                                    selection = readingHighlight,
                                    showBookTextColor = session.settings.showBookTextColor,
                                )
                                PageInfoBar(
                                    pageUi,
                                    session,
                                    layout,
                                    showRaisedHeader,
                                    menuProgress,
                                    showSystemInfo = false,
                                )
                            }
                            val rightPage = pageUi.nextPage
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                if (rightPage != null) {
                                    PageCanvas(
                                        page = rightPage,
                                        layout = layout,
                                        theme = session.settings.theme,
                                        modifier = Modifier.fillMaxSize(),
                                        showBookTextColor = session.settings.showBookTextColor,
                                    )
                                    PageInfoBar(
                                        pageUi,
                                        session,
                                        layout,
                                        showRaisedHeader,
                                        menuProgress,
                                        pageLabelOverride = "${rightPage.spec.pageIndexInChapter + 1} / ${pageUi.pageCount}",
                                    )
                                }
                            }
                        }
                        Box(
                            Modifier
                                .matchParentSize()
                                .pointerInput(gesturesEnabled) {
                                    if (!gesturesEnabled) return@pointerInput
                                    detectTapGestures { offset ->
                                        val w = size.width.toFloat()
                                        when {
                                            offset.x < w / 3f -> viewModelFlipSpread(viewModel, FlipDirection.BACKWARD)
                                            offset.x > w * 2f / 3f -> viewModelFlipSpread(viewModel, FlipDirection.FORWARD)
                                            else -> viewModel.toggleMenu()
                                        }
                                    }
                                },
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .pointerInput(gesturesEnabled, density) {
                                    if (!gesturesEnabled) return@pointerInput
                                    val threshold = 48.dp.toPx()
                                    var total = 0f
                                    detectHorizontalDragGestures(
                                        onDragStart = { total = 0f },
                                        onDragEnd = {
                                            if (total <= -threshold) viewModelFlipSpread(viewModel, FlipDirection.FORWARD)
                                            else if (total >= threshold) viewModelFlipSpread(viewModel, FlipDirection.BACKWARD)
                                        },
                                        onDragCancel = { total = 0f },
                                    ) { change, amount ->
                                        change.consume()
                                        total += amount
                                    }
                                },
                        )
                    }
                }
                else -> {
                    val page = pageUi.page
                    val pageLatest = rememberUpdatedState(page)
                    val layoutLatest = rememberUpdatedState(layout)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .dragSelectionHandles(selectionHandlesLatest) { edge, position ->
                                val selected = selection ?: return@dragSelectionHandles
                                val currentPage = pageLatest.value ?: return@dragSelectionHandles
                                updateSelection(currentPage.moveSelectionEnd(
                                    selected, edge, position.x, position.y, layoutLatest.value,
                                ))
                            }
                            .pointerInput(session.textSelectionEnabled, session.settings.showImages) {
                                val selectText = session.textSelectionEnabled
                                val viewImages = session.settings.showImages
                                if (!selectText && !viewImages) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { pos ->
                                        anchor = null
                                        val p = pageLatest.value ?: return@detectDragGesturesAfterLongPress
                                        if (viewImages) {
                                            val image = p.imageAt(pos.x, pos.y, layoutLatest.value)
                                            if (image != null && !image.failed) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewingImage = image.resourceId
                                                return@detectDragGesturesAfterLongPress
                                            }
                                        }
                                        if (!selectText) return@detectDragGesturesAfterLongPress
                                        val sel = p.selectWordAt(pos.x, pos.y, layoutLatest.value)
                                        if (sel != null && !sel.isEmpty) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            anchor = sel
                                            updateSelection(sel)
                                        }
                                    },
                                    onDragEnd = { anchor = null },
                                    onDragCancel = { anchor = null },
                                    onDrag = { change, _ ->
                                        val a = anchor ?: return@detectDragGesturesAfterLongPress
                                        val p = pageLatest.value ?: return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        updateSelection(p.extendSelection(
                                            a, change.position.x, change.position.y, layoutLatest.value,
                                        ))
                                    },
                                )
                            }
                            .pointerInput(selection != null) {
                                if (selection == null) return@pointerInput
                                detectTapGestures { clearSelection() }
                            }
                    ) {
                        PageFlipContainer(
                            onTrace = viewModel::traceInteraction,
                            current = pageUi.page,
                            prev = pageUi.prevPage,
                            next = pageUi.nextPage,
                            layout = layout,
                            theme = session.settings.theme,
                            animation = session.settings.flipAnimation,
                            pageTurnDirection = session.settings.pageTurnDirection,
                            animationsEnabled = animationsEnabled(),
                            gesturesEnabled = !overlay.menuVisible &&
                                !overlay.readerSheetOpen &&
                                selection == null,
                            canFlip = { dir ->
                                if (dir == FlipDirection.FORWARD) pageUi.hasNext else pageUi.hasPrev
                            },
                            onCommit = { viewModel.flip(it) },
                            onCenterTap = { viewModel.toggleMenu() },
                            controller = flipController,
                            tapZones = TapZones.DEFAULT,
                            selection = selection,
                            highlight = readingHighlight,
                            showBookTextColor = session.settings.showBookTextColor,
                            onImageTap = onImageTap,
                            onAnnotationTap = onAnnotationTap.takeUnless { overlay.menuVisible || activeFootnote != null },
                        )
                        PageInfoBar(pageUi, session, layout, showRaisedHeader, menuProgress)
                        SelectionHandles(selectionHandles, Color(session.settings.theme.textColor), Modifier.matchParentSize())
                    }
                }
            }
            if (scrollTransitionLoading && layout != null && pageUi.error == null) {
                DelayedChapterSpinner(Color(session.settings.theme.textColor), Modifier.align(Alignment.Center))
            }
        }
        val hintBottom = maxOf(
            layout?.let { with(density) { (it.marginBottomPx + it.footerHeightPx).toDp() } } ?: Dimens.touchTarget,
            sheetBottomInset(),
        )
        val lastViewed = remember { mutableStateOf("") }
        viewingImage?.let { lastViewed.value = it }
        AnimatedVisibility(
            visible = viewingImage != null,
            enter = scrimEnter(),
            exit = scrimExit(),
            modifier = Modifier.fillMaxSize(),
        ) {
            ReaderImageViewer(
                resourceId = lastViewed.value,
                load = { w, h -> viewModel.loadViewerImage(lastViewed.value, w, h) },
                onDismiss = { viewingImage = null },
            )
        }
        if (pageUi.atBookEnd) {
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(1500)
                viewModel.clearBookEnd()
            }
        }
        QuickAdjustOverlay(quickAdjust)
        AnimatedVisibility(
            visible = footerHint == ReaderFooterHint.BOOK_END,
            enter = bottomBarEnter(),
            exit = bottomBarExit(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = Dimens.screenPadding)
                .padding(bottom = hintBottom + Dimens.gapS),
        ) {
            ReaderFloatingSurface(
                cornerRadius = AppShapes.radiusExtraLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    "已经是最后一页了",
                    style = MiuixTheme.textStyles.body2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Dimens.gapL, vertical = Dimens.gapM),
                )
            }
        }
        val lastSearchPosition = remember { mutableStateOf("") }
        searchDestination?.let {
            lastSearchPosition.value = "第${it.matchNumber}/${it.totalMatches}处"
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = hintBottom)) {
            CompositionLocalProvider(LocalBarBackdrop provides pageBackdrop) {
                FloatingGlassBar(visible = footerHint == ReaderFooterHint.SEARCH, onHeightChange = {}) {
                    val scheme = MiuixTheme.colorScheme
                    Text(
                        lastSearchPosition.value,
                        color = scheme.onSurface,
                        style = MiuixTheme.textStyles.footnote1,
                        modifier = Modifier.padding(start = Dimens.gapM, end = Dimens.gapS),
                    )
                    AppTextButton(
                        "返回结果",
                        onClick = { showTextSearch = true },
                        contentColor = scheme.primary,
                    )
                }
            }
        }
        val lastJumpLabel = remember { mutableStateOf("") }
        jumpBackHint?.let { lastJumpLabel.value = it.fromLabel }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = hintBottom)) {
            CompositionLocalProvider(LocalBarBackdrop provides pageBackdrop) {
                FloatingGlassBar(visible = footerHint == ReaderFooterHint.JUMP, onHeightChange = {}) {
                    val scheme = MiuixTheme.colorScheme
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "已从「${lastJumpLabel.value}」跳转",
                            color = scheme.onSurface,
                            style = MiuixTheme.textStyles.footnote1,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = Dimens.gapM, end = Dimens.gapXS).weight(1f, fill = false),
                        )
                        AppTextButton(
                            "返回原处",
                            onClick = viewModel::returnFromJump,
                            contentColor = scheme.primary,
                        )
                        AppIconButton(onClick = viewModel::dismissJumpBack) {
                            Icon(AppIcons.Close, contentDescription = "关闭跳转提示", tint = scheme.onSurface)
                        }
                    }
                }
            }
        }
        activeFootnote?.let { note ->
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(note) { detectTapGestures { activeFootnote = null } },
            ) {
                ReaderFootnoteCard(
                    footnote = note,
                    onCopy = { copied ->
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("footnote", copied)))
                            viewModel.showMessage("已复制注释")
                            activeFootnote = null
                        }
                    },
                    onJump = note.fallbackTarget?.let { target ->
                        {
                            activeFootnote = null
                            viewModel.jumpToInternalLink(target, pageUi.chapterTitle)
                        }
                    },
                    onDismiss = { activeFootnote = null },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        ReaderTextSearchSheet(
            visible = showTextSearch,
            viewModel = viewModel,
            onDismiss = { showTextSearch = false },
            onOpenMatch = {
                showTextSearch = false
                viewModel.dismissMenu()
                viewModel.openTextMatch(it)
            },
        )
        if (paperAccessible) {
            ReaderBookmarkSnackbar(
                bookmarks,
                Modifier.align(Alignment.BottomCenter).padding(bottom = hintBottom),
            )
        }
        var barSelection by remember { mutableStateOf<TextSelection?>(null) }
        var barAlignment by remember { mutableStateOf<Alignment>(Alignment.BottomCenter) }
        val toolbarAlignment = remember(selectionHandles, hintBottom, density) {
            selectionToolbarAlignment(selectionHandles.values, hintBottom + Dimens.gapS, density)
        }
        LaunchedEffect(selection) {
            if (selection != null) {
                barSelection = selection
                barAlignment = toolbarAlignment
            }
        }
        val activeBarSelection = selection ?: barSelection
        if (activeBarSelection != null) {
            ReaderSelectionBar(
                selectedText = activeBarSelection.text,
                visible = selection != null,
                onBookmark = {
                    selectionPage?.let { viewModel.addBookmark(it, activeBarSelection) }
                    clearSelection()
                },
                onStepBoundary = step@{ edge, forward ->
                    val active = selection ?: return@step false
                    val updated = selectionPage?.stepSelectionEnd(active, edge, forward) ?: return@step false
                    if (updated == active) return@step false
                    updateSelection(updated)
                    true
                },
                onCopy = {
                    scope.launch {
                        val text = selectionPage?.readableSelectionText(activeBarSelection) ?: activeBarSelection.text
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("selection", text)))
                        clearSelection()
                    }
                },
                modifier = Modifier.align(if (selection != null) toolbarAlignment else barAlignment),
                pageBackdrop = pageBackdrop,
            )
        }
        var toastText by remember { mutableStateOf("") }
        var toastSeq by remember { mutableIntStateOf(0) }
        LaunchedEffect(viewModel) {
            viewModel.messages.collectLatest { msg ->
                toastText = msg
                toastSeq++
                toastVisible = true
                delay(READER_TOAST_MS)
                toastVisible = false
            }
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .then(if (overlay.menuVisible) Modifier.windowInsetsPadding(readerMenuTopInsets()) else Modifier)
                .padding(horizontal = Dimens.screenPadding)
                .padding(top = if (overlay.menuVisible) Dimens.toolbarHeight + Dimens.gapS else Dimens.touchTarget)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            AnimatedVisibility(
                visible = toastVisible && quickAdjust !is QuickAdjust.FontSize,
                enter = scrimEnter(),
                exit = scrimExit(),
            ) {
                key(toastSeq) {
                    ReaderFloatingSurface(AppShapes.radiusExtraLarge) {
                        Text(
                            toastText,
                            style = MiuixTheme.textStyles.body1,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = Dimens.gapL, vertical = Dimens.gapS),
                        )
                    }
                }
            }
        }
        ReaderMenu(
            bookmarks = bookmarks,
            visible = overlay.menuVisible,
            chapterHandoff = menuProgress.takeIf { layout?.raisedHeader != null },
            session = session,
            overlay = overlay,
            pageUi = pageUi,
            toc = viewModel.toc,
            onExit = onExit,
            onGotoChapter = viewModel::jumpFromReaderMenu,
            onGotoTocEntry = viewModel::jumpFromToc,
            onShowTextSearch = {
                showTextSearch = true
            },
            onSeekPercent = { viewModel.seekToPercent(it) },
            onUpdateSettings = { viewModel.updateSettings(it) },
            onPreviewSettings = { viewModel.previewSettings(it) },
            onCommitSettings = { viewModel.commitSettings() },
            onResetSettings = viewModel::resetReaderSettings,
            onSelectPaper = viewModel::selectPaper,
            onPaperColorChange = viewModel::updatePaperColor,
            onSetTextSelection = { viewModel.setTextSelectionEnabled(it) },
            onSetSimplifiedChinese = viewModel::setBookSimplifiedChinese,
            orientation = orientation,
            typography = rememberTypographyActions(viewModel),
            onDismiss = { viewModel.toggleMenu() },
            onSwipePage = { dir ->
                viewModel.dismissMenu()
                requestReaderFlip.value(dir)
            },
            onReaderSheetOpen = { menuSheetOpen = it },
            pageBackdrop = pageBackdrop,
        )
    }
}
internal data class IntInsets(val left: Int, val top: Int, val right: Int, val bottom: Int)
internal data class ReaderStatusArea(
    val heightPx: Int,
    val cutoutBounds: List<IntRect> = emptyList(),
    val waterfallTopPx: Int = 0,
)
internal fun buildLayoutSpec(
    viewport: IntSize,
    settings: ReaderSettings,
    density: Density,
    cutout: IntInsets,
    infoLineHeight: TextUnit,
    statusArea: ReaderStatusArea = ReaderStatusArea(0),
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
): LayoutSpec = with(density) {
    val fontSizePx = settings.fontSizeSp.sp.toPx()
    val infoLinePx = if (infoLineHeight.isSp) infoLineHeight.toPx() else 18.dp.toPx()
    val leftMargin = settings.marginHorizontalDp.dp.toPx() + cutout.left
    val rightMargin = settings.marginHorizontalDp.dp.toPx() + cutout.right
    val raisedHeader = if (settings.usesRaisedHeader) {
        raisedReaderHeader(
            viewportWidthPx = viewport.width,
            leftMarginPx = leftMargin,
            rightMarginPx = rightMargin,
            cutoutTopPx = cutout.top,
            statusArea = statusArea,
            layoutDirection = layoutDirection,
            lineHeightPx = infoLinePx,
        )
    } else null
    val preferredTop = (settings.effectiveHeaderTopSpacingDp.dp.toPx() + cutout.top).coerceAtLeast(0f)
    val marginTop = when {
        raisedHeader != null -> maxOf(preferredTop, cutout.top.toFloat(), raisedHeader.topPx + infoLinePx + Dimens.gapS.toPx())
        settings.showStatusBar || settings.hasVisibleHeader -> maxOf(preferredTop, cutout.top.toFloat(), statusArea.heightPx.toFloat())
        else -> preferredTop
    }
    LayoutSpec(
        viewportWidthPx = viewport.width,
        viewportHeightPx = viewport.height,
        marginLeftPx = leftMargin,
        marginRightPx = rightMargin,
        marginTopPx = marginTop,
        marginBottomPx = settings.marginVerticalDp.coerceAtLeast(0f).dp.toPx() + cutout.bottom,
        headerHeightPx = if (settings.hasVisibleHeader && raisedHeader == null) maxOf(26.dp.toPx(), infoLinePx + Dimens.gapS.toPx()) else 0f,
        footerHeightPx = if (settings.hasVisibleFooter) maxOf(18.dp.toPx(), infoLinePx) else 0f,
        fontSizePx = fontSizePx,
        lineHeightPx = fontSizePx * settings.lineSpacingMult,
        paragraphSpacingPx = fontSizePx * settings.paragraphSpacingEm,
        titleFontScale = settings.titleScale,
        titleTopSpacingPx = settings.effectiveTitleTopSpacingDp.dp.toPx(),
        firstLineIndentEm = settings.firstLineIndentEm,
        fontId = settings.fontId,
        justify = settings.justify,
        letterSpacingEm = settings.letterSpacingEm,
        bodyFontWeight = settings.bodyFontWeight,
        showImages = settings.showImages,
        density = density.density,
        raisedHeader = raisedHeader,
    )
}
@Composable
private fun DelayedChapterSpinner(color: Color, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(Motion.READER_SPLASH_DELAY_MS)
        visible = true
    }
    if (visible) AppLoadingIndicator(modifier = modifier, color = color)
}
private fun Density.raisedReaderHeader(
    viewportWidthPx: Int,
    leftMarginPx: Float,
    rightMarginPx: Float,
    cutoutTopPx: Int,
    statusArea: ReaderStatusArea,
    layoutDirection: LayoutDirection,
    lineHeightPx: Float,
): RaisedReaderHeader? {
    if (statusArea.heightPx <= 0) return null
    val availableHeight = maxOf(statusArea.heightPx, cutoutTopPx) - statusArea.waterfallTopPx
    if (availableHeight < lineHeightPx) return null
    if (cutoutTopPx > statusArea.waterfallTopPx && statusArea.cutoutBounds.none { it.top < cutoutTopPx && it.bottom > 0 }) {
        return null
    }
    val top = statusArea.waterfallTopPx + (availableHeight - lineHeightPx) / 2f
    val right = viewportWidthPx - rightMarginPx
    val clearancePx = Dimens.gapS.toPx()
    val obstacles = statusArea.cutoutBounds.filter {
        it.top < top + lineHeightPx && it.bottom > top &&
            it.left - clearancePx < right && it.right + clearancePx > leftMarginPx
    }
    val minWidth = maxOf((Dimens.touchTarget * 2).toPx(), lineHeightPx * 4)
    if (obstacles.isEmpty()) {
        if (right - leftMarginPx < minWidth) return null
        return RaisedReaderHeader(top, leftMarginPx, rightMarginPx)
    }
    val physicalLeftStart = leftMarginPx
    val physicalLeftEnd = obstacles.minOf { it.left - clearancePx }
    val physicalRightStart = obstacles.maxOf { it.right + clearancePx }
    val physicalRightEnd = right
    val startSpan = if (layoutDirection == LayoutDirection.Rtl) {
        physicalRightStart to physicalRightEnd
    } else {
        physicalLeftStart to physicalLeftEnd
    }
    if (startSpan.second - startSpan.first < minWidth) return null
    return RaisedReaderHeader(
        topPx = top,
        leftInsetPx = startSpan.first,
        rightInsetPx = viewportWidthPx - startSpan.second,
    )
}
@Composable
private fun BrightnessEffect(windowBrightness: ReaderWindowBrightness?, brightness: Float?) {
    if (windowBrightness == null) return
    val reader = remember(windowBrightness) { Any() }
    DisposableEffect(windowBrightness, reader) {
        windowBrightness.attach(reader)
        onDispose { windowBrightness.detach(reader) }
    }
    SideEffect { windowBrightness.update(reader, brightness) }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun readerMenuTopInsets(): WindowInsets =
    WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
@Composable
internal fun ReaderSystemBarsEffect(
    activity: Activity?,
    showNavigationBar: Boolean,
    showStatusBar: Boolean,
    lightPaper: Boolean,
    lightApp: Boolean,
) {
    val window = activity?.window ?: return
    val controller = remember(window) { WindowInsetsControllerCompat(window, window.decorView) }
    val latestLightApp by rememberUpdatedState(lightApp)
    val systemBars = WindowInsetsCompat.Type.systemBars()
    val statusBar = WindowInsetsCompat.Type.statusBars()
    val navigationBar = WindowInsetsCompat.Type.navigationBars()
    DisposableEffect(controller) {
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.systemBarsBehavior = previousBehavior
            controller.isAppearanceLightStatusBars = latestLightApp
            controller.isAppearanceLightNavigationBars = latestLightApp
            controller.show(systemBars)
        }
    }
    SideEffect {
        if (controller.isAppearanceLightStatusBars != lightPaper) controller.isAppearanceLightStatusBars = lightPaper
        if (controller.isAppearanceLightNavigationBars != lightPaper) controller.isAppearanceLightNavigationBars = lightPaper
    }
    LaunchedEffect(controller, showStatusBar) {
        if (showStatusBar) controller.show(statusBar) else controller.hide(statusBar)
    }
    LaunchedEffect(controller, showNavigationBar) {
        if (showNavigationBar) controller.show(navigationBar) else controller.hide(navigationBar)
    }
}
@Composable
private fun KeepScreenOnEffect(activity: Activity?, keepOn: Boolean) {
    DisposableEffect(activity, keepOn) {
        val window = activity?.window
        if (keepOn) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

private fun viewModelFlipSpread(viewModel: ReaderViewModel, direction: FlipDirection) {
    val before = viewModel.page.value.page?.spec ?: return
    viewModel.flip(direction)
    val after = viewModel.page.value.page?.spec ?: return
    if (after.chapterIndex == before.chapterIndex && after.pageIndexInChapter != before.pageIndexInChapter) viewModel.flip(direction)
}
