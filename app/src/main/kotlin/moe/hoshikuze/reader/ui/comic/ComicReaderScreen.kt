package moe.hoshikuze.reader.ui.comic
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import kotlinx.coroutines.ensureActive
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Dimension
import moe.hoshikuze.reader.data.comic.ComicBackground
import moe.hoshikuze.reader.data.comic.ComicImageQuality
import moe.hoshikuze.reader.data.comic.ComicPageMode
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicReaderPrefs
import moe.hoshikuze.reader.data.comic.ComicReaderSettings
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.data.comic.applyComicHeaders
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppLoadingIndicator
import moe.hoshikuze.reader.ui.components.AppSlider
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdrop
import moe.hoshikuze.reader.ui.components.LocalOverlayBackdropRegistry
import moe.hoshikuze.reader.ui.components.LocalOverlayPageColor
import moe.hoshikuze.reader.ui.components.PickerOption
import moe.hoshikuze.reader.ui.components.SettingGroup
import moe.hoshikuze.reader.ui.components.SettingGroupPosition
import moe.hoshikuze.reader.ui.components.SpinnerSettingRow
import moe.hoshikuze.reader.ui.components.SwitchRow
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.rememberGlassBackdrop
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.components.isLandscapeWindow
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.reader.BatteryIcon
import moe.hoshikuze.reader.ui.reader.BatteryState
import moe.hoshikuze.reader.ui.reader.batteryState
import moe.hoshikuze.reader.ui.reader.currentTime
import moe.hoshikuze.reader.ui.reader.pageInfoTextStyle
import moe.hoshikuze.reader.ui.reader.ReaderBottomBar
import moe.hoshikuze.reader.ui.reader.ReaderMenuLayer
import moe.hoshikuze.reader.ui.reader.ReaderSystemBarsEffect
import moe.hoshikuze.reader.ui.reader.ReaderTopBar
import moe.hoshikuze.reader.ui.reader.rememberReaderExitAction
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
private data class ComicPageItem(val chapterId: String, val chapterIndex: Int, val index: Int, val url: String)
@Composable
fun ComicReaderScreen(
    comicId: String,
    chapterId: String,
    prefs: ComicReaderPrefs,
    onExit: () -> Unit,
    viewModel: ComicReaderViewModel = koinViewModel { parametersOf(comicId, chapterId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val library = org.koin.compose.koinInject<ComicLibrary>()
    val progress by library.progress.collectAsStateWithLifecycle()
    val resumePage = progress.firstOrNull { it.comicId == comicId && it.chapterId == chapterId }?.page ?: 0
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStarted() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStopped() }
    val settings by prefs.settings.collectAsStateWithLifecycle()
    val background = when (settings.background) {
        ComicBackground.FOLLOW -> settingsPageColor()
        ComicBackground.LIGHT -> ComicBackgroundLight
        ComicBackground.DARK -> Color.Black
    }
    val lightBackground = isLightColor(background)
    val ink = if (lightBackground) DarkInk else Color.White
    var menuVisible by remember { mutableStateOf(false) }
    ReaderSystemBarsEffect(
        activity = LocalActivity.current,
        showNavigationBar = menuVisible,
        showStatusBar = menuVisible,
        lightPaper = lightBackground,
        lightApp = MiuixTheme.colorScheme.surface.luminance() > 0.5f,
    )
    val backdrop = rememberGlassBackdrop(background)
    val firstSectionId = state.sections.firstOrNull()?.chapterId
    val listState = key(state.loadGeneration, firstSectionId) {
        rememberLazyListState(initialFirstVisibleItemIndex = initialPageOf(state, resumePage))
    }
    var showSettings by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }
    var seekPage by remember { mutableIntStateOf(-1) }
    val windowSize = rememberWindowSizeDp()
    val landscape = isLandscapeWindow(windowSize)
    val effectivePageMode = if (landscape && settings.pageMode == ComicPageMode.SCROLL) {
        ComicPageMode.LTR
    } else {
        settings.pageMode
    }
    val paged = effectivePageMode != ComicPageMode.SCROLL
    val dualPage = paged && landscape && windowSize.width >= 600.dp
    val pagedPageCount by rememberUpdatedState(if (dualPage) (state.pageCount + 1) / 2 else state.pageCount)
    val pagerState = key(state.loadGeneration, firstSectionId) {
        val initial = initialPageOf(state, resumePage).let { if (dualPage) it / 2 else it }
        rememberPagerState(initialPage = initial, pageCount = { pagedPageCount })
    }
    val pages = remember(state.sections) {
        state.sections.flatMap { section ->
            section.urls.mapIndexed { index, url -> ComicPageItem(section.chapterId, section.chapterIndex, index, url) }
        }
    }
    val scrollPage by remember(listState, pages.size) {
        derivedStateOf {
            val info = listState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val visible = info.visibleItemsInfo.firstOrNull { it.offset <= center && it.offset + it.size > center }
            (visible?.index ?: listState.firstVisibleItemIndex).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        }
    }
    val currentPage = if (paged) {
        val raw = if (dualPage) pagerState.currentPage * 2 else pagerState.currentPage
        raw.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    } else scrollPage
    val viewMode = effectivePageMode to dualPage
    var previousViewMode by remember { mutableStateOf(viewMode) }
    var settledPage by remember { mutableIntStateOf(-1) }
    var restorePage by remember { mutableStateOf<Int?>(null) }
    if (previousViewMode != viewMode) {
        restorePage = settledPage.takeIf { it >= 0 }
        previousViewMode = viewMode
    }
    if (restorePage == null && !state.loading && currentPage != settledPage) {
        settledPage = currentPage
    }
    LaunchedEffect(state.loadGeneration) {
        restorePage = null
        settledPage = -1
        previousViewMode = viewMode
    }
    LaunchedEffect(restorePage, viewMode, pages.size, state.loading) {
        val target = restorePage ?: return@LaunchedEffect
        if (state.loading || pages.isEmpty()) return@LaunchedEffect
        val clamped = target.coerceIn(0, pages.lastIndex)
        if (paged) {
            pagerState.scrollToPage(if (dualPage) clamped / 2 else clamped)
        } else {
            listState.scrollToItem(clamped)
        }
        settledPage = clamped
        restorePage = null
    }
    val currentSectionIndex = state.sections.indexOfFirst { it.chapterId == pages.getOrNull(currentPage)?.chapterId }
        .coerceAtLeast(0)
    val currentSection = state.sections.getOrNull(currentSectionIndex)
    val sectionStart = state.sections.take(currentSectionIndex).sumOf { it.urls.size }
    val sectionPageCount = currentSection?.urls?.size ?: 0
    val localPage = (currentPage - sectionStart).coerceIn(0, (sectionPageCount - 1).coerceAtLeast(0))
    val chapterIndex = state.chapters.indexOfFirst { it.id == (state.visibleChapterId ?: state.currentChapterId) }
    val chapter = state.chapters.getOrNull(chapterIndex)
    val chapterTitle = chapter?.let { it.name.ifBlank { "第${it.number + 1}话" } }.orEmpty()
    val exit = rememberReaderExitAction(
        visible = menuVisible,
        hideMenu = { menuVisible = false },
        onExit = onExit,
    )
    BackHandler(enabled = menuVisible) { menuVisible = false }
    LaunchedEffect(seekPage, paged, dualPage) {
        val target = seekPage
        if (target in pages.indices) {
            if (paged) pagerState.scrollToPage(if (dualPage) target / 2 else target) else listState.scrollToItem(target)
            seekPage = -1
        }
    }
    LaunchedEffect(settings.continuousReading) {
        viewModel.setContinuousReading(settings.continuousReading)
    }
    val preloadContext = LocalContext.current
    val preloadWindowWidth = LocalWindowInfo.current.containerSize.width
    LaunchedEffect(
        state.visibleChapterId,
        state.chapters,
        settings.preloadChapters,
        settings.imageQuality,
        preloadWindowWidth,
    ) {
        val count = settings.preloadChapters.coerceIn(0, 3)
        if (count <= 0) return@LaunchedEffect
        val anchor = state.visibleChapterId ?: state.currentChapterId ?: return@LaunchedEffect
        val index = state.chapters.indexOfFirst { it.id == anchor }
        if (index < 0) return@LaunchedEffect
        val targets = state.chapters.drop(index + 1).take(count)
        if (targets.isEmpty()) return@LaunchedEffect
        val loader = SingletonImageLoader.get(preloadContext)
        val width = (preloadWindowWidth * settings.imageQuality.scale).toInt().coerceAtLeast(1)
        for (chapter in targets) {
            ensureActive()
            val urls = viewModel.preloadChapterUrls(chapter.id)
            for (url in urls) {
                ensureActive()
                loader.enqueue(
                    ImageRequest.Builder(preloadContext)
                        .data(url)
                        .apply { applyComicHeaders(CopyMangaImageHeaders) }
                        .size(Dimension(width), Dimension.Undefined)
                        .build(),
                )
            }
        }
    }
    LaunchedEffect(currentPage, pages, state.loading, restorePage) {
        if (state.loading || restorePage != null) return@LaunchedEffect
        val page = pages.getOrNull(currentPage) ?: return@LaunchedEffect
        viewModel.recordProgress(page.chapterId, page.index)
        viewModel.onPageVisible(page.chapterId)
    }
    CompositionLocalProvider(
        LocalOverlayBackdrop provides backdrop,
        LocalOverlayPageColor provides background,
        LocalOverlayBackdropRegistry provides null,
    ) {
        Scaffold(Modifier.fillMaxSize(), containerColor = Color.Transparent) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(background)
                    .pointerInput(menuVisible) {
                        if (!menuVisible) detectTapGestures { menuVisible = true }
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                ) {
                    when {
                        state.loading -> ComicPageStatus(
                            message = null,
                            loading = true,
                            ink = ink,
                            modifier = Modifier.fillMaxSize(),
                        )
                        state.error != null && pages.isEmpty() -> ComicPageStatus(
                            message = state.error ?: "加载失败",
                            loading = false,
                            ink = ink,
                            onRetry = { viewModel.loadChapter(state.currentChapterId ?: chapterId) },
                            modifier = Modifier.fillMaxSize(),
                        )
                        paged -> HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 1,
                            reverseLayout = effectivePageMode == ComicPageMode.RTL,
                        ) { index ->
                            if (dualPage) {
                                val first = pages.getOrNull(index * 2)
                                val second = pages.getOrNull(index * 2 + 1)
                                val rightToLeft = effectivePageMode == ComicPageMode.RTL
                                val left = if (rightToLeft) second else first
                                val right = if (rightToLeft) first else second
                                ZoomablePage(pageKey = "spread:$index", modifier = Modifier.fillMaxSize()) {
                                    Row(Modifier.fillMaxSize()) {
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            left?.let { ComicDualPageImage(it, settings.imageQuality, ink, Modifier.fillMaxSize()) }
                                        }
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            right?.let { ComicDualPageImage(it, settings.imageQuality, ink, Modifier.fillMaxSize()) }
                                        }
                                    }
                                }
                            } else {
                                val page = pages.getOrNull(index) ?: return@HorizontalPager
                                ZoomablePage(pageKey = page.url, modifier = Modifier.fillMaxSize()) {
                                    ComicPageImage(page = page, quality = settings.imageQuality, ink = ink)
                                }
                            }
                        }
                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            overscrollEffect = null,
                        ) {
                            itemsIndexed(pages, key = { _, p -> "${p.chapterId}:${p.url}" }) { _, page ->
                                ComicPageImage(page = page, quality = settings.imageQuality, ink = ink)
                            }
                        }
                    }
                }
                ReaderMenuLayer(
                    visible = menuVisible,
                    onDismiss = { menuVisible = false },
                    onSwipePage = null,
                    swipeEnabled = menuVisible,
                    topBar = { motion ->
                        ReaderTopBar(
                            title = state.comicTitle,
                            subtitle = chapterTitle,
                            onBack = exit,
                            modifier = motion,
                            backdrop = backdrop,
                            actions = { bars ->
                                TopBarGlassAction(
                                    symbol = TopBarSymbols.ListView,
                                    description = "目录",
                                    onClick = { showToc = true },
                                    tint = bars.onSurface,
                                )
                                TopBarGlassAction(
                                    symbol = TopBarSymbols.Tune,
                                    description = "阅读设置",
                                    onClick = { showSettings = true },
                                    tint = bars.onSurface,
                                )
                            },
                        )
                    },
                    bottomBar = { motion ->
                        ReaderBottomBar(modifier = motion, backdrop = backdrop) { bars ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.toolbarHeight)
                                    .padding(horizontal = Dimens.gapXS),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val previousChapter = state.chapters.getOrNull(chapterIndex - 1)
                                val nextChapter = state.chapters.getOrNull(chapterIndex + 1)
                                AppIconButton(
                                    onClick = { previousChapter?.let { viewModel.loadChapter(it.id) } },
                                    enabled = previousChapter != null && !state.loading,
                                ) {
                                    Icon(AppIcons.ChevronBackward, contentDescription = "上一章")
                                }
                                if (state.loading || sectionPageCount == 0) {
                                    Box(Modifier.weight(1f))
                                } else if (sectionPageCount == 1) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        Text(
                                            "本章1页",
                                            style = MiuixTheme.textStyles.body2,
                                            color = bars.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                } else {
                                    AppSlider(
                                        value = localPage.toFloat(),
                                        onValueChange = { seekPage = sectionStart + it.toInt() },
                                        valueRange = 0f..(sectionPageCount - 1).toFloat(),
                                        activeColor = bars.primary,
                                        height = Dimens.sliderCompact,
                                        modifier = Modifier.weight(1f).padding(horizontal = Dimens.gapXS),
                                    )
                                }
                                AppIconButton(
                                    onClick = { nextChapter?.let { viewModel.loadChapter(it.id) } },
                                    enabled = nextChapter != null && !state.loading,
                                ) {
                                    Icon(AppIcons.ChevronForward, contentDescription = "下一章")
                                }
                            }
                        }
                    },
                )
                ComicStatusCapsule(
                    visible = !menuVisible && settings.showStatus && sectionPageCount > 0,
                    page = localPage + 1,
                    pageCount = sectionPageCount,
                    lightBackground = lightBackground,
                    backdrop = backdrop,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = Dimens.gapM, bottom = Dimens.gapS),
                )
                if (showSettings) {
                    ComicSettingsSheet(
                        settings = settings.copy(pageMode = effectivePageMode),
                        onChange = prefs::update,
                        onDismiss = { showSettings = false },
                    )
                }
                if (showToc) {
                    ComicTocSheet(
                        chapters = state.chapters,
                        currentChapterId = state.visibleChapterId ?: state.currentChapterId,
                        onDismiss = { showToc = false },
                        onSelect = { chapter -> viewModel.loadChapter(chapter.id) },
                    )
                }
            }
        }
    }
}
@Composable
private fun ComicStatusCapsule(
    visible: Boolean,
    page: Int,
    pageCount: Int,
    lightBackground: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var time by remember { mutableStateOf(currentTime()) }
    var battery by remember(context) { mutableStateOf<BatteryState?>(null) }
    DisposableEffect(context, visible) {
        if (!visible) return@DisposableEffect onDispose {}
        time = currentTime()
        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                time = currentTime()
            }
        }
        ContextCompat.registerReceiver(
            context,
            timeReceiver,
            IntentFilter(Intent.ACTION_TIME_TICK),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                battery = batteryState(intent) ?: battery
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        battery = batteryState(sticky)
        onDispose {
            context.unregisterReceiver(timeReceiver)
            context.unregisterReceiver(batteryReceiver)
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val capsuleBackground = if (lightBackground) Color.White.copy(alpha = 0.6f) else Color.Black.copy(alpha = 0.55f)
        val capsuleInk = if (lightBackground) DarkInk else Color.White
        val capsuleStyle = pageInfoTextStyle()
        val batterySize = with(LocalDensity.current) { capsuleStyle.lineHeight.toDp() }
        val capsuleSurface = if (backdrop != null) {
            Modifier.glass(
                backdrop = backdrop,
                shape = GlassShape(50.dp),
                style = GlassDefaults.style(!lightBackground),
                material = GlassMaterials.puredThinGlass(!lightBackground),
                shading = false,
            )
        } else {
            Modifier.clip(RoundedCornerShape(50)).background(capsuleBackground)
        }
        Row(
            modifier = capsuleSurface
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            Text(time, style = capsuleStyle, color = capsuleInk, maxLines = 1)
            battery?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS)) {
                    BatteryIcon(it, capsuleInk, batterySize)
                    Text("${it.percent}%", style = capsuleStyle, color = capsuleInk, maxLines = 1)
                }
            }
            Text("$page/$pageCount", style = capsuleStyle, color = capsuleInk, maxLines = 1)
        }
    }
}
@Composable
private fun ComicDualPageImage(
    page: ComicPageItem,
    quality: ComicImageQuality,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    var retry by remember(page.url) { mutableIntStateOf(0) }
    var retrying by remember(page.url) { mutableStateOf(false) }
    val targetWidth = with(density) { (screenWidth.value * 0.5f * quality.scale * density.density).toInt() }
    val request = remember(page.url, targetWidth, retry) {
        ImageRequest.Builder(context)
            .data(page.url)
            .apply { applyComicHeaders(CopyMangaImageHeaders) }
            .size(Dimension(targetWidth.coerceAtLeast(1)), Dimension.Undefined)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val painterState by painter.state.collectAsStateWithLifecycle()
    LaunchedEffect(painterState) {
        if (painterState is AsyncImagePainter.State.Error || painterState is AsyncImagePainter.State.Success) {
            retrying = false
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        when (painterState) {
            is AsyncImagePainter.State.Success -> Unit
            is AsyncImagePainter.State.Error -> if (retrying) {
                ComicPageStatus(
                    message = null,
                    loading = true,
                    ink = ink,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                ComicPageStatus(
                    message = "加载失败，点击重试",
                    loading = false,
                    ink = ink,
                    onRetry = {
                        retrying = true
                        retry++
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> if (retrying || painterState.painter == null) {
                ComicPageStatus(
                    message = null,
                    loading = true,
                    ink = ink,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
@Composable
private fun ComicPageImage(
    page: ComicPageItem,
    quality: ComicImageQuality,
    ink: Color,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    var retry by remember(page.url) { mutableIntStateOf(0) }
    var retrying by remember(page.url) { mutableStateOf(false) }
    val targetWidth = with(density) { (screenWidth.value * quality.scale * density.density).toInt() }
    val request = remember(page.url, targetWidth, retry) {
        ImageRequest.Builder(context)
            .data(page.url)
            .apply { applyComicHeaders(CopyMangaImageHeaders) }
            .size(Dimension(targetWidth.coerceAtLeast(1)), Dimension.Undefined)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    val painterState by painter.state.collectAsStateWithLifecycle()
    LaunchedEffect(painterState) {
        if (painterState is AsyncImagePainter.State.Error || painterState is AsyncImagePainter.State.Success) {
            retrying = false
        }
    }
    var knownRatio by remember(page.url) { mutableStateOf<Float?>(null) }
    if (painterState is AsyncImagePainter.State.Success) {
        val size = painter.intrinsicSize
        if (size.width > 0f && size.height > 0f) knownRatio = size.width / size.height
    }
    val ratio = knownRatio ?: PlaceholderRatio
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(ratio),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.matchParentSize(),
            )
            when (painterState) {
                is AsyncImagePainter.State.Success -> Unit
                is AsyncImagePainter.State.Error -> if (retrying) {
                    ComicPageStatus(
                        message = null,
                        loading = true,
                        ink = ink,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ComicPageStatus(
                        message = "加载失败，点击重试",
                        loading = false,
                        ink = ink,
                        onRetry = {
                            retrying = true
                            retry++
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> if (retrying || painterState.painter == null) {
                    ComicPageStatus(
                        message = null,
                        loading = true,
                        ink = ink,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
@Composable
private fun ZoomablePage(
    pageKey: Any?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var scale by remember(pageKey) { mutableFloatStateOf(1f) }
    var offset by remember(pageKey) { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .clipToBounds()
            .pointerInput(pageKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isNotEmpty()) {
                            val zoom = if (pressed.size >= 2) {
                                val a = pressed[0]
                                val b = pressed[1]
                                val current = (a.position - b.position).getDistance()
                                val previous = (a.previousPosition - b.previousPosition).getDistance()
                                if (previous > 0f) current / previous else 1f
                            } else {
                                1f
                            }
                            val pan = pressed.fold(Offset.Zero) { acc, change ->
                                acc + (change.position - change.previousPosition)
                            } / pressed.size.toFloat()
                            if (pressed.size >= 2 || scale > 1f) {
                                val nextScale = (scale * zoom).coerceIn(1f, MaxPageZoom)
                                if (nextScale <= 1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = nextScale
                                    val maxX = size.width * (nextScale - 1f) / 2f
                                    val maxY = size.height * (nextScale - 1f) / 2f
                                    offset = Offset(
                                        (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        (offset.y + pan.y).coerceIn(-maxY, maxY),
                                    )
                                }
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
private const val MaxPageZoom = 4f
private fun initialPageOf(state: ComicReaderUiState, resumePage: Int = 0): Int {
    val target = state.currentChapterId ?: return 0
    val start = state.sections.indexOfFirst { it.chapterId == target }
    if (start < 0) return 0
    val base = state.sections.take(start).sumOf { it.urls.size }
    val pageCount = state.sections.getOrNull(start)?.urls?.size ?: 0
    if (pageCount <= 0) return base
    return base + resumePage.coerceIn(0, pageCount - 1)
}
private const val PlaceholderRatio = 0.7f
private val COMIC_PRELOAD_OPTIONS = listOf(0, 1, 2, 3)
private val ComicBackgroundLight = Color(0xFFF4F4F2)
private val DarkInk = Color(0xFF1A1A1A)
private fun isLightColor(color: Color): Boolean =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue > 0.5f
@Composable
private fun ComicPageStatus(
    message: String?,
    loading: Boolean,
    ink: Color,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Box(
        modifier
            .then(if (onRetry != null) Modifier.clickable(onClick = onRetry) else Modifier)
            .padding(Dimens.gapL),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            AppLoadingIndicator(color = ink.copy(alpha = 0.85f))
        } else if (message != null) {
            Text(message, color = ink.copy(alpha = 0.72f))
        }
    }
}
@Composable
private fun ComicSettingsSheet(
    settings: ComicReaderSettings,
    onChange: ((ComicReaderSettings) -> ComicReaderSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss, title = "阅读设置") {
        val landscape = isLandscapeWindow(rememberWindowSizeDp())
        val pageModes = ComicPageMode.entries.filterNot { landscape && it == ComicPageMode.SCROLL }
        SettingGroup {
            SpinnerSettingRow(
                title = "翻页方式",
                options = pageModes.map { PickerOption(it.name, it.label) },
                selectedId = settings.pageMode.name,
                onSelect = { opt ->
                    onChange { it.copy(pageMode = ComicPageMode.valueOf(opt.id)) }
                },
                position = SettingGroupPosition.First,
            )
            SpinnerSettingRow(
                title = "图片质量",
                options = ComicImageQuality.entries.map { PickerOption(it.name, it.label) },
                selectedId = settings.imageQuality.name,
                onSelect = { opt ->
                    onChange { it.copy(imageQuality = ComicImageQuality.valueOf(opt.id)) }
                },
                position = SettingGroupPosition.Middle,
            )
            SpinnerSettingRow(
                title = "背景颜色",
                options = ComicBackground.entries.map { PickerOption(it.name, it.label) },
                selectedId = settings.background.name,
                onSelect = { opt ->
                    onChange { it.copy(background = ComicBackground.valueOf(opt.id)) }
                },
                position = SettingGroupPosition.Middle,
            )
            SpinnerSettingRow(
                title = "预加载章节",
                options = COMIC_PRELOAD_OPTIONS.map { PickerOption(it.toString(), if (it == 0) "关闭" else "${it}章") },
                selectedId = settings.preloadChapters.toString(),
                onSelect = { option -> onChange { it.copy(preloadChapters = option.id.toInt()) } },
                position = SettingGroupPosition.Middle,
                enablePopupBackdrop = false,
            )
            SwitchRow(
                title = "连续阅读",
                checked = settings.continuousReading,
                onCheckedChange = { checked -> onChange { it.copy(continuousReading = checked) } },
                position = SettingGroupPosition.Middle,
            )
            SwitchRow(
                title = "状态信息",
                checked = settings.showStatus,
                onCheckedChange = { checked -> onChange { it.copy(showStatus = checked) } },
                position = SettingGroupPosition.Last,
            )
        }
    }
}
