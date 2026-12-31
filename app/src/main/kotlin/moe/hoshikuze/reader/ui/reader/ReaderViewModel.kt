package moe.hoshikuze.reader.ui.reader
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.FootnoteBody
import moe.hoshikuze.reader.core.model.FootnoteRef
import moe.hoshikuze.reader.core.model.LinkTarget
import moe.hoshikuze.reader.core.util.VolumeChapterTitle
import moe.hoshikuze.reader.data.db.dao.BookmarkDao
import moe.hoshikuze.reader.data.db.dao.ChapterDao
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.data.prefs.ReaderPrefs
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.data.repo.ChineseConverter
import moe.hoshikuze.reader.data.repo.FontImportStage
import moe.hoshikuze.reader.data.repo.LocalReaderBookSource
import moe.hoshikuze.reader.data.repo.ReaderFontStore
import moe.hoshikuze.reader.data.repo.ReadingClock
import moe.hoshikuze.reader.data.repo.ReadingStatsRepository
import moe.hoshikuze.reader.data.repo.UserFont
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.ReadPosition
import moe.hoshikuze.reader.reader.api.ReaderBookSource
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.reader.flip.scrollPageHeight
import moe.hoshikuze.reader.reader.measure.TextMeasureFacade
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.paginate.Paginator
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.TextSelection
import androidx.compose.ui.graphics.ImageBitmap
import moe.hoshikuze.reader.ui.components.MessageBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.time.TimeSource
data class TocItem(
    val index: Int,
    val title: String,
    val anchor: String? = null,
    val depth: Int = 0,
    val key: Int = index,
)
data class TocReadingPosition(
    val elementIndex: Int,
    val anchorElements: Map<String, Int>,
    val jumpedAnchor: String?,
)
internal fun Paginator.Result.tocReadingPosition(page: PageSpec, originalOffset: Int, tocAnchor: String?): TocReadingPosition? {
    if (chapter.anchorElements.isEmpty()) return null
    val displayOffset = textOffsets.toDisplay(originalOffset).coerceAtLeast(page.startCharOffset)
    val element = page.items.asSequence().map {
        when (it) {
            is PageItem.TextSlice -> it.elementIndex
            is PageItem.ImageBox -> it.elementIndex
        }
    }.takeWhile { elementOffsets[it] <= displayOffset }.maxByOrNull { elementOffsets[it] }
    return TocReadingPosition((element ?: 0) - 1, chapter.anchorElements, tocAnchor)
}
internal fun currentTocIndex(toc: List<TocItem>, chapterIndex: Int, position: TocReadingPosition?): Int {
    if (position == null) return toc.indexOfFirst { it.index == chapterIndex }
    var first = -1
    var nearest = -1
    var nearestElement = Int.MIN_VALUE
    for ((index, item) in toc.withIndex()) {
        if (item.index != chapterIndex) continue
        if (first < 0) first = index
        val anchor = item.anchor ?: continue
        if (anchor == position.jumpedAnchor) return index
        val element = position.anchorElements[anchor] ?: continue
        if (element <= position.elementIndex && (nearest < 0 || element > nearestElement)) {
            nearest = index
            nearestElement = element
        }
    }
    return if (nearest >= 0) nearest else first
}
data class ReaderUiState(
    val bookTitle: String = "",
    val coverPath: String? = null,
    val chapterTitle: String = "",
    val chapterIndex: Int = 0,
    val chapterCount: Int = 0,
    val pageInChapter: Int = 0,
    val pageCount: Int = 0,
    val page: RenderablePage? = null,
    val prevPage: RenderablePage? = null,
    val nextPage: RenderablePage? = null,
    val afterNextPage: RenderablePage? = null,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val loading: Boolean = true,
    val scrollTransitionLoading: Boolean = false,
    val error: String? = null,
    val toc: List<TocItem> = emptyList(),
    val settings: ReaderSettings = ReaderSettings(),
    val menuVisible: Boolean = false,
    val atBookEnd: Boolean = false,
    val textSelectionEnabled: Boolean = true,
    val readerSheetOpen: Boolean = false,
    val pageLayout: LayoutSpec? = null,
    val tocPosition: TocReadingPosition? = null,
)
data class ReaderPageUi(
    val chapterTitle: String = "",
    val chapterIndex: Int = 0,
    val pageInChapter: Int = 0,
    val pageCount: Int = 0,
    val page: RenderablePage? = null,
    val prevPage: RenderablePage? = null,
    val nextPage: RenderablePage? = null,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val loading: Boolean = true,
    val scrollTransitionLoading: Boolean = false,
    val error: String? = null,
    val atBookEnd: Boolean = false,
    val layout: LayoutSpec? = null,
    val tocPosition: TocReadingPosition? = null,
    val afterNextPage: RenderablePage? = null,
)
data class ReaderSessionUi(
    val bookTitle: String = "",
    val coverPath: String? = null,
    val chapterCount: Int = 0,
    val settings: ReaderSettings = ReaderSettings(),
    val textSelectionEnabled: Boolean = true,
)
data class ReaderOverlayUi(
    val menuVisible: Boolean = false,
    val readerSheetOpen: Boolean = false,
)
private fun ReaderUiState.toPage() = ReaderPageUi(
    chapterTitle, chapterIndex, pageInChapter, pageCount,
    page, prevPage, nextPage, hasPrev, hasNext, loading, scrollTransitionLoading, error, atBookEnd, pageLayout, tocPosition,
    afterNextPage,
)
private fun ReaderUiState.toSession() = ReaderSessionUi(
    bookTitle, coverPath, chapterCount, settings, textSelectionEnabled,
)
private fun ReaderUiState.toOverlay() = ReaderOverlayUi(menuVisible, readerSheetOpen)
internal data class JumpBackHint(
    val fromLabel: String,
    val position: ReadPosition,
)
class ReaderViewModel(
    private val bookId: String,
    private val bookRepo: BookRepository,
    private val chapterDao: ChapterDao,
    private val readerPrefs: ReaderPrefs,
    private val appPrefs: AppPrefs,
    private val fontStore: ReaderFontStore,
    private val readingStats: ReadingStatsRepository,
    private val chineseConverter: ChineseConverter,
    bookmarkDao: BookmarkDao,
) : ViewModel() {
    private val _state = MutableStateFlow(ReaderUiState(settings = readerPrefs.settings.value))
    val page: StateFlow<ReaderPageUi> = _state
        .map { it.toPage() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.toPage())
    val session: StateFlow<ReaderSessionUi> = _state
        .map { it.toSession() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.toSession())
    val overlay: StateFlow<ReaderOverlayUi> = _state
        .map { it.toOverlay() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.toOverlay())
    val toc: StateFlow<List<TocItem>> = _state
        .map { it.toc }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.toc)
    internal val bookmarks = ReaderBookmarks(bookId, bookmarkDao, viewModelScope, session)
    private val _bookmarkLanding = MutableStateFlow<BookmarkLanding?>(null)
    internal val bookmarkLanding = _bookmarkLanding.asStateFlow()
    private val messageBus = MessageBus()
    val messages: Flow<String> = messageBus.messages
    private var book: BookEntity? = null
    private var source: ReaderBookSource? = null
    private var position = ReadPosition(0, 0)
    private var pendingTarget: ReadPosition? = null
    private var sessionReady = false
    private var facade: TextMeasureFacade? = null
    private var spec: LayoutSpec? = null
    private val paginated = java.util.concurrent.ConcurrentHashMap<Int, Paginator.Result>()
    private val _jumpBackHint = MutableStateFlow<JumpBackHint?>(null)
    internal val jumpBackHint: StateFlow<JumpBackHint?> = _jumpBackHint.asStateFlow()
    private val jumpHistory = ArrayDeque<JumpBackHint>()
    private data class RecentChapterCrossing(val from: Int, val to: Int, val at: TimeSource.Monotonic.ValueTimeMark)
    private var recentChapterCrossing: RecentChapterCrossing? = null
    private val engineMutex = Mutex()
    private val measureMutex = Mutex()
    private var navJob: Job? = null
    private var navTarget: ReadPosition? = null
    @Volatile
    private var tocGeneration = 0
    private val readerImages = ReaderImages()
    private val pendingDecodes = LinkedHashSet<ReaderImageKey>()
    private var decodeJob: Job? = null
    private val retryingImages = HashSet<String>()
    private val _textSearch = MutableStateFlow(ReaderTextSearchState())
    val textSearch = _textSearch.asStateFlow()
    private val _textMatch = MutableStateFlow<ReaderTextMatch?>(null)
    val textMatch = _textMatch.asStateFlow()
    private val _textSearchDestination = MutableStateFlow<ReaderTextSearchDestination?>(null)
    internal val textSearchDestination = _textSearchDestination.asStateFlow()
    private var textSearchJob: Job? = null
    private var wholeBookSearchQuery: String? = null
    private var textSearchRevision = 0
    init {
        viewModelScope.launch {
            loadSession()
            combine(
                readerPrefs.settings,
                readerPrefs.bookLayout(bookId),
                readerPrefs.bookSimplifiedChinese(bookId),
            ) { shared, layout, simplify ->
                settingsForBook(readerPrefs.applyBookLayout(shared, layout).copy(simplifyChinese = simplify))
            }.collect { s ->
                val previousSettings = _state.value.settings
                val previous = previousSettings.theme.id
                val conversionChanged = previousSettings.simplifyChinese != s.simplifyChinese
                _state.value = _state.value.copy(settings = s)
                if (conversionChanged) {
                    invalidateTextSearch()
                    neighborJob?.cancel()
                    decodeJob?.cancel()
                    pendingDecodes.clear()
                    navigate(invalidate = true) { pendingTarget ?: position }
                }
                if (s.flipAnimation != previousSettings.flipAnimation) refreshNeighbors()
                if (previous != s.theme.id) {
                }
            }
        }
        viewModelScope.launch {
            appPrefs.textSelectionEnabled.collect { on ->
                _state.value = _state.value.copy(textSelectionEnabled = on)
            }
        }
    }
    private suspend fun loadSession() {
        try {
            sessionReady = false
            invalidateTextSearch()
            decodeJob?.cancel()
            (source as? AutoCloseable)?.close()
            val b = bookRepo.getBook(bookId) ?: error("书籍不存在")
            book = b
            bookRepo.markOpened(bookId)
            position = ReadPosition(b.readChapterIndex, b.readCharOffset)
            pendingTarget = null
            _state.value = _state.value.copy(
                settings = initialSettingsForBook(),
                bookTitle = b.displayTitle,
                coverPath = b.displayCoverPath,
            )
            val src = withContext(Dispatchers.IO) { LocalReaderBookSource(bookRepo.openLocal(b)) }
            source = src
            readerImages.forgetFailures()
            pendingDecodes.clear()
            if (src.chapterCount == 0) error("这本书解析不出任何章节，可能文件已损坏或格式不支持")
            progressHeld = false
            if (position.chapterIndex !in 0 until src.chapterCount) {
                position = ReadPosition(position.chapterIndex.coerceIn(0, src.chapterCount - 1), 0)
            }
            _state.value = _state.value.copy(
                settings = initialSettingsForBook(),
                bookTitle = b.displayTitle,
                coverPath = b.displayCoverPath,
                chapterCount = src.chapterCount,
                chapterIndex = position.chapterIndex,
                toc = src.toc.mapIndexed { key, entry ->
                    TocItem(entry.chapterIndex, entry.title, anchor = entry.anchor, depth = entry.level, key = key)
                },
                error = null,
            )
            sessionReady = true
            if (facade != null && spec != null) {
                navigate(invalidate = true) { position }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = _state.value.copy(loading = false, error = e.message ?: "打开书籍失败")
        }
    }
    fun onLayoutReady(facade: TextMeasureFacade, spec: LayoutSpec) {
        if (this.spec == spec && this.facade != null) return
        decodeJob?.cancel()
        pendingDecodes.clear()
        this.facade = facade
        this.spec = spec
        if (!spec.showImages) {
            readerImages.stopCaching()
        }
        navigate(invalidate = true) { pendingTarget ?: position }
    }
    private fun navigate(
        invalidate: Boolean = false,
        tocAnchor: String? = null,
        bookmark: BookmarkEntity? = null,
        target: suspend () -> ReadPosition,
    ) {
        navJob?.cancel()
        _bookmarkLanding.value = null
        navTarget = null
        if (invalidate) paginated.clear()
        navJob = viewModelScope.launch {
            engineMutex.withLock {
                if (invalidate) paginated.clear()
                showPosition(target(), tocAnchor, bookmark)
            }
        }
    }
    private fun cancelNavigation() {
        navJob?.cancel()
        navJob = null
        navTarget = null
    }
    fun traceInteraction(event: moe.hoshikuze.reader.reader.flip.ReaderTrace) {
        val diagnostics = buildList {
            event.flipId?.let { add("flip_id" to it) }
            event.render?.let { add("render" to it.name) }
            event.reason?.let { add("reason" to it) }
            event.settleMs?.let { add("settle_ms" to it) }
            event.swipe?.let {
                add("swipe_start_px" to "${it.start.x},${it.start.y}")
                add("swipe_end_px" to "${it.end.x},${it.end.y}")
                add("viewport_px" to "${it.viewport.width}x${it.viewport.height}")
                add("swipe_duration_ms" to it.durationMs)
                add("swipe_velocity_x_px_s" to it.velocityX)
            }
            event.curlGrip?.let {
                add("curl_corner" to if (it.cornerBottom) "right_bottom" else "right_top")
                add("curl_pin_y" to it.pinTouchY)
            }
        }
    }
    fun flip(direction: FlipDirection) {
        progressHeld = false
        val s = _state.value
        val result = paginated[s.chapterIndex] ?: return
        val chapter = result.chapter
        when (direction) {
            FlipDirection.FORWARD -> {
                if (s.pageInChapter + 1 < chapter.pages.size) {
                    cancelNavigation()
                    showPage(s.chapterIndex, s.pageInChapter + 1)
                } else if (!result.complete) {
                    return
                } else if (s.chapterIndex + 1 < s.chapterCount) {
                    flipAcrossChapter(s.chapterIndex + 1, forward = true)
                } else {
                    _state.value = s.copy(atBookEnd = true)
                }
            }
            FlipDirection.BACKWARD -> {
                if (s.pageInChapter > 0) {
                    cancelNavigation()
                    showPage(s.chapterIndex, s.pageInChapter - 1)
                } else if (s.chapterIndex > 0) {
                    flipAcrossChapter(s.chapterIndex - 1, forward = false)
                }
            }
        }
    }
    private fun flipAcrossChapter(index: Int, forward: Boolean) {
        val cached = paginated[index]?.takeIf { it.complete && it.chapter.pages.isNotEmpty() }
        if (cached != null) {
            cancelNavigation()
            showPage(index, if (forward) 0 else cached.chapter.pages.lastIndex)
        } else {
            gotoChapter(index, if (forward) 0 else Int.MAX_VALUE, retainScrollPage = true)
        }
    }
    internal fun jumpFromReaderMenu(index: Int) = gotoChapter(index)
    internal fun jumpFromToc(item: TocItem) {
        val anchor = item.anchor ?: return jumpFromReaderMenu(item.index)
        progressHeld = false
        navigate(tocAnchor = anchor) { ReadPosition(item.index, 0) }
    }
    internal fun jumpToInternalLink(target: LinkTarget.Internal, fromLabel: String) {
        val state = _state.value
        if (target.chapterIndex !in 0 until state.chapterCount) {
            messageBus.emit("目标章节不存在")
            return
        }
        val currentPos = currentAnchorPosition()
        val hint = JumpBackHint(fromLabel = fromLabel.ifBlank { "原位置" }, position = currentPos)
        jumpHistory.addLast(hint)
        if (jumpHistory.size > 16) jumpHistory.removeFirst()
        _jumpBackHint.value = hint
        progressHeld = false
        navigate(tocAnchor = target.anchor) { ReadPosition(target.chapterIndex, 0) }
    }
    internal fun returnFromJump() {
        val last = jumpHistory.removeLastOrNull() ?: _jumpBackHint.value ?: return
        _jumpBackHint.value = jumpHistory.lastOrNull()
        progressHeld = false
        navigate { last.position }
    }
    internal fun dismissJumpBack() {
        _jumpBackHint.value = null
    }
    internal fun showMessage(text: String) = messageBus.emit(text)
    internal suspend fun resolveFootnote(chapterIndex: Int, ref: FootnoteRef): FootnoteBody? {
        paginated[chapterIndex]?.footnotes?.get(ref.noteId)?.let { return it }
        return (source as? LocalReaderBookSource)?.resolveFootnote(ref.noteId)
    }
    private fun currentAnchorPosition(): ReadPosition {
        val page = _state.value.page
        val idx = page?.spec?.chapterIndex ?: position.chapterIndex
        val result = paginated[idx]
        val displayOffset = page?.spec?.startCharOffset ?: position.charOffset
        val originalOffset = result?.textOffsets?.toOriginal(displayOffset) ?: displayOffset
        return ReadPosition(idx, originalOffset)
    }
    internal fun addBookmark(page: RenderablePage, selection: TextSelection? = null, hiddenTopPx: Float = 0f) {
        val index = page.spec.chapterIndex
        val result = bookmarkLayout(page)
        val mark = result?.createBookmark(
            bookId, page, selection = selection,
            displayOffset = if (hiddenTopPx > 0) result.firstVisibleDisplayOffset(page, hiddenTopPx) else null,
        )
        bookmarks.add(mark)
    }
    internal fun bookmarkLayout(page: RenderablePage): Paginator.Result? {
        if (!sessionReady) return null
        return paginated[page.spec.chapterIndex]?.takeIf {
            it.complete && it.chapter.pages.getOrNull(page.spec.pageIndexInChapter) == page.spec
        }
    }
    internal fun openBookmark(mark: BookmarkEntity) {
        val state = _state.value
        val target = bookmarks.items.value.firstOrNull { it.id == mark.id }
        if (target == null || target.chapterIndex !in 0 until state.chapterCount) {
            messageBus.emit("找不到书签对应的章节")
            return
        }
        progressHeld = false
        bookmarks.notice.value?.let(bookmarks::dismiss)
        _textMatch.value = null
        _textSearchDestination.value = null
        _state.value = _state.value.copy(loading = paginated[target.chapterIndex] == null, scrollTransitionLoading = false)
        navigate(bookmark = target) { ReadPosition(target.chapterIndex, target.charOffset) }
    }
    internal fun clearBookmarkLanding(landing: BookmarkLanding) {
        _bookmarkLanding.compareAndSet(landing, null)
    }
    private fun shortenChapterTitle(src: ReaderBookSource?): Boolean =
        (src as? LocalReaderBookSource)?.hasNestedToc != true
    fun gotoChapter(index: Int, charOffset: Int = 0) = gotoChapter(index, charOffset, retainScrollPage = false)
    private fun gotoChapter(index: Int, charOffset: Int, retainScrollPage: Boolean) {
        val count = _state.value.chapterCount
        if (index !in 0 until count) return
        progressHeld = false
        val target = ReadPosition(index, charOffset)
        if (navJob?.isActive == true && navTarget == target) return
        val s = _state.value
        val retain = retainScrollPage && s.settings.flipAnimation == FlipAnimation.SCROLL && s.page != null
        _state.value = s.copy(loading = retain || paginated[index] == null, scrollTransitionLoading = retain)
        navigate { target }
        navTarget = target
    }
    fun setReaderSheetOpen(open: Boolean) {
        if (_state.value.readerSheetOpen == open) return
        _state.value = _state.value.copy(readerSheetOpen = open)
    }
    fun seekToPercent(percent: Float) {
        progressHeld = false
        val s = _state.value
        val chapter = paginated[s.chapterIndex]?.chapter ?: return
        val offset = (percent.coerceIn(0f, 1f) * chapter.totalChars).toInt()
        cancelNavigation()
        showPage(s.chapterIndex, chapter.pageIndexFor(offset))
    }
    fun toggleMenu() {
        _state.value = _state.value.copy(menuVisible = !_state.value.menuVisible)
    }
    fun dismissMenu() {
        if (!_state.value.menuVisible) return
        _state.value = _state.value.copy(menuVisible = false)
    }
    fun setDarkActive(dark: Boolean) = readerPrefs.setDarkActive(dark)
    private fun settingsForBook(settings: ReaderSettings): ReaderSettings =
        settings.copy(showImages = settings.localShowImages)
    private suspend fun initialSettingsForBook(): ReaderSettings = settingsForBook(
        readerPrefs.applyBookLayout(readerPrefs.settings.value, readerPrefs.bookLayout(bookId).first())
            .copy(simplifyChinese = readerPrefs.bookSimplifiedChinese(bookId).first()),
    )
    internal fun setBookSimplifiedChinese(enabled: Boolean) {
        viewModelScope.launch {
            try {
                readerPrefs.setBookSimplifiedChinese(bookId, enabled)
            } catch (_: java.io.IOException) {
                messageBus.emit("繁简设置保存失败，请重试")
            }
        }
    }
    private suspend fun persistSettings(settings: ReaderSettings) {
        readerPrefs.update(settings, localBook = true, bookId = bookId)
    }
    fun updateSettings(settings: ReaderSettings) {
        viewModelScope.launch { persistSettings(settings) }
    }
    fun resetReaderSettings() {
        viewModelScope.launch {
            try {
                readerPrefs.resetReaderSettings(bookId)
                appPrefs.setTextSelectionEnabled(true)
                messageBus.emit("已重置阅读设置")
            } catch (_: java.io.IOException) {
                messageBus.emit("阅读设置重置失败")
            }
        }
    }
    fun selectPaper(themeId: String) {
        viewModelScope.launch { readerPrefs.selectPaper(themeId) }
    }
    fun updatePaperColor(theme: ReaderTheme) {
        if (_state.value.settings.theme.id != theme.id) return
        val preset = theme.basePaperPreset
        if (preset == null && theme.id != ReaderTheme.CUSTOM_ID) return
        _state.update { state ->
            val presets = state.settings.paperPresets
            state.copy(settings = state.settings.copy(
                theme = theme,
                paperPresets = when {
                    preset == null -> presets
                    theme == preset -> presets - theme.id
                    else -> presets + (theme.id to theme)
                },
            ))
        }
        viewModelScope.launch { readerPrefs.savePaperColor(theme) }
    }
    fun previewSettings(settings: ReaderSettings) {
        _state.update { it.copy(settings = settings) }
    }
    fun commitSettings() = updateSettings(_state.value.settings)
    val userFonts: StateFlow<List<UserFont>> = fontStore.fonts
    val bookLayoutEnabled = readerPrefs.bookLayout(bookId).map { it?.enabled == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    fun setBookLayoutEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                readerPrefs.setBookLayoutEnabled(bookId, enabled)
            } catch (_: java.io.IOException) {
                messageBus.emit("排版范围保存失败")
            }
        }
    }
    fun adjustTypography(change: ReaderSettings.() -> ReaderSettings) {
        viewModelScope.launch {
            try {
                readerPrefs.adjustTypography(bookId, change)
            } catch (e: CancellationException) {
                throw e
            } catch (_: java.io.IOException) {
                messageBus.emit("排版设置保存失败")
            }
        }
    }
    private val _fontImportStage = MutableStateFlow<FontImportStage?>(null)
    val fontImportStage = _fontImportStage.asStateFlow()
    private val _fontImportError = MutableStateFlow<String?>(null)
    val fontImportError = _fontImportError.asStateFlow()
    fun dismissFontImportError() { _fontImportError.value = null }
    fun importFont(uri: Uri) {
        if (_fontImportStage.value != null) return
        dismissFontImportError()
        _fontImportStage.value = FontImportStage.READING
        viewModelScope.launch {
            try {
                val font = fontStore.import(uri) { _fontImportStage.value = it }.getOrThrow()
                readerPrefs.adjustTypography(bookId) { copy(fontId = font.id) }
                messageBus.emit("已导入字体「${font.label}」")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _fontImportError.value = e.message ?: "无法导入所选字体"
            } finally {
                _fontImportStage.value = null
            }
        }
    }
    fun deleteFont(font: UserFont) {
        viewModelScope.launch {
            try {
                fontStore.delete(font)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                messageBus.emit("删除字体「${font.label}」失败，请重试")
                return@launch
            }
            try {
                readerPrefs.adjustTypography {
                    if (fontId == font.id) copy(fontId = ReaderSettings.FONT_SYSTEM) else this
                }
            } catch (_: java.io.IOException) {
                messageBus.emit("字体「${font.label}」已删除，排版设置保存失败")
                return@launch
            }
            messageBus.emit("已删除字体「${font.label}」")
        }
    }
    fun retry() {
        _state.value = _state.value.copy(error = null, loading = true)
        if (!sessionReady) {
            viewModelScope.launch { loadSession() }
            return
        }
        navigate(invalidate = true) { pendingTarget ?: position }
    }
    fun clearBookEnd() {
        _state.value = _state.value.copy(atBookEnd = false)
    }
    fun clearTextSearch() {
        textSearchJob?.cancel()
        textSearchRevision++
        wholeBookSearchQuery = null
        _textSearch.value = ReaderTextSearchState()
        _textMatch.value = null
        _textSearchDestination.value = null
    }
    private fun invalidateTextSearch() {
        val state = _textSearch.value
        if (!state.active && state.matches.isEmpty()) return
        clearTextSearch()
    }
    fun findText(input: String, wholeBook: Boolean) {
        clearTextSearch()
        val query = input.trim()
        if (query.isEmpty() || query.length > MAX_READER_TEXT_QUERY) return
        searchText(query, wholeBook)
    }
    private fun searchText(query: String, wholeBook: Boolean) {
        if (!sessionReady) return
        val src = source ?: return
        wholeBookSearchQuery = query.takeIf { wholeBook }
        textSearchJob?.cancel()
        val indices = if (wholeBook) 0 until src.chapterCount else _state.value.chapterIndex.let { it..it }
        val simplify = _state.value.settings.simplifyChinese
        textSearchJob = viewModelScope.launch {
            val matches = ArrayList<ReaderTextMatch>()
            var limited = false
            fun snapshot(active: Boolean) = ReaderTextSearchState(
                matches = matches.toList(), active = active, limited = limited,
            )
            _textSearch.value = snapshot(active = true)
            val displayQuery = if (simplify) withContext(Dispatchers.Default) { chineseConverter.toSimplified(query) } else query
            for (index in indices) {
                ensureActive()
                val title = src.chapterTitle(index).orEmpty()
                val found = try {
                    val raw = src.loadChapter(index)
                    withContext(Dispatchers.Default) {
                        val content = prepareChapter(raw, title)
                        val text = chapterText(title, content, simplify)
                        readerTextMatches(
                            text.content, index, text.title, query,
                            limit = MAX_READER_TEXT_MATCHES + 1 - matches.size,
                            simplifiedQuery = displayQuery,
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
                ensureActive()
                matches.addAll(found)
                if (matches.size > MAX_READER_TEXT_MATCHES) {
                    matches.removeAt(matches.lastIndex)
                    limited = true
                    break
                }
                if (found.isNotEmpty() || index % 8 == 0) _textSearch.value = snapshot(active = true)
            }
            _textSearch.value = snapshot(active = false)
        }
    }
    fun openTextMatch(match: ReaderTextMatch) {
        val matches = _textSearch.value.matches
        val index = matches.indexOf(match)
        if (index < 0) return
        val revision = textSearchRevision
        progressHeld = false
        _textMatch.value = null
        _textSearchDestination.value = null
        navigate {
            if (revision != textSearchRevision) return@navigate position
            val result = ensurePaginated(match.position.chapterIndex, userFacing = true, notifyAfterChar = Int.MAX_VALUE)
            if (revision != textSearchRevision) return@navigate position
            val selection = match.selection
            val currentText = result?.measured?.get(selection.elementIndex)?.text
            val start = result?.elementOffsets?.getOrNull(selection.elementIndex)
            if (result != null && start != null &&
                currentText?.regionMatches(selection.start, selection.text, 0, selection.text.length) == true
            ) {
                val destination = match.position.copy(charOffset = start + selection.start)
                val highlight = match.copy(position = destination)
                _textMatch.value = highlight
                _textSearchDestination.value = ReaderTextSearchDestination(
                    match, destination.charOffset, index + 1, matches.size,
                )
                viewModelScope.launch {
                    delay(5_000)
                    if (_textMatch.value === highlight) _textMatch.value = null
                }
                destination.copy(charOffset = result.textOffsets.toOriginal(destination.charOffset))
            } else {
                invalidateTextSearch()
                messageBus.emit("正文已变化，请重新查找")
                position
            }
        }
    }
    fun setTextSelectionEnabled(on: Boolean) {
        viewModelScope.launch { appPrefs.setTextSelectionEnabled(on) }
    }
    fun retryImage(box: PageItem.ImageBox) {
        val src = source ?: return
        val resourceId = box.resourceId
        if (!retryingImages.add(resourceId)) return
        messageBus.emit("正在重新加载图片…")
        viewModelScope.launch {
            try {
                if (readerImages.retry(src, resourceId)) {
                    if (src === source) navigate(invalidate = true) { pendingTarget ?: position }
                } else {
                    messageBus.emit("图片还是没加载出来")
                }
            } finally {
                retryingImages.remove(resourceId)
            }
        }
    }
    suspend fun loadViewerImage(resourceId: String, maxWidth: Int, maxHeight: Int): ImageBitmap? {
        val src = source ?: return null
        return readerImages.decodeForViewer(src, resourceId, maxWidth, maxHeight)
    }
    private fun imagesFor(page: PageSpec): Map<Int, ImageBitmap> {
        val s = _state.value
        val retained = when {
            s.page?.spec === page -> s.page
            s.prevPage?.spec === page -> s.prevPage
            s.nextPage?.spec === page -> s.nextPage
            s.afterNextPage?.spec === page -> s.afterNextPage
            else -> null
        }
        var out: HashMap<Int, ImageBitmap>? = null
        for (item in page.items) {
            if (item !is PageItem.ImageBox || item.failed) continue
            val key = item.imageKey()
            val bmp = retained?.images?.get(item.bitmapKey) ?: readerImages.bitmap(key)
            if (bmp != null) {
                (out ?: HashMap<Int, ImageBitmap>().also { out = it })[item.bitmapKey] = bmp
            } else {
                pendingDecodes.add(key)
            }
        }
        startDecoding()
        return out ?: emptyMap()
    }
    private fun startDecoding() {
        if (!readerImages.visible || pendingDecodes.isEmpty() || decodeJob?.isActive == true) return
        decodeJob = viewModelScope.launch {
            yield()
            while (true) {
                val src = source ?: break
                val key = pendingDecodes.firstOrNull() ?: break
                val bitmap = readerImages.decode(src, key, fit = false)
                ensureActive()
                if (src !== source) break
                pendingDecodes.remove(key)
                updateImage(key, bitmap, failed = false)
            }
        }
    }
    private fun updateImage(key: ReaderImageKey, bitmap: ImageBitmap?, failed: Boolean) {
        _state.update { s ->
            s.copy(
                page = s.page?.withImage(key, bitmap, failed),
                prevPage = s.prevPage?.withImage(key, bitmap, failed),
                nextPage = s.nextPage?.withImage(key, bitmap, failed),
                afterNextPage = s.afterNextPage?.withImage(key, bitmap, failed),
            )
        }
    }
    private suspend fun showPosition(
        target: ReadPosition,
        tocAnchor: String? = null,
        bookmark: BookmarkEntity? = null,
    ) {
        pendingTarget = target
        val src = source
        val startSpec = spec
        val startGen = tocGeneration
        val simplify = _state.value.settings.simplifyChinese
        val shortened = shortenChapterTitle(src)
        val result = ensurePaginated(
            target.chapterIndex,
            userFacing = true,
            notifyAfterChar = if (tocAnchor == null && bookmark == null) target.charOffset else Int.MAX_VALUE,
        ) ?: run {
            if (src != null && source === src && facade != null && spec != null &&
                spec == startSpec && tocGeneration == startGen && shortened == shortenChapterTitle(src) &&
                simplify == _state.value.settings.simplifyChinese && _state.value.error == null
            ) {
                Log.w(TAG, "第${target.chapterIndex}章取不到分页结果，且排版环境已就绪")
                _state.value = _state.value.copy(
                    loading = false,
                    scrollTransitionLoading = false,
                    error = "章节加载失败：第${target.chapterIndex + 1}章读不出来",
                )
            }
            return
        }
        val anchorOffset = tocAnchor?.let(result.chapter.anchorOffsets::get)
        val resolved = bookmark?.let { result.relocateBookmark(it) }
        val offset = resolved?.charOffset ?: anchorOffset?.let(result.textOffsets::toOriginal) ?: target.charOffset
        val pageIdx = when {
            tocAnchor != null -> result.chapter.pageIndexForAnchor(tocAnchor) ?: 0
            offset == Int.MAX_VALUE -> result.chapter.pages.lastIndex
            else -> result.chapter.pageIndexFor(result.textOffsets.toDisplay(offset))
        }
        if (tocAnchor != null && anchorOffset == null) messageBus.emit("无法定位此目录条目，已跳到本章开头")
        showPage(target.chapterIndex, pageIdx, keepOffset = offset, tocAnchor = tocAnchor?.takeIf { anchorOffset != null })
        if (resolved != null) {
            val page = _state.value.page ?: return
            _bookmarkLanding.value = BookmarkLanding(page.spec, result.bookmarkHighlight(page, resolved))
        }
        preloadNeighbors(target.chapterIndex)
    }
    private fun prepareChapter(content: ChapterContent, title: String) =
        prepareReaderChapter(content, title, book?.title.orEmpty())
    private suspend fun chapterText(title: String, content: ChapterContent, simplify: Boolean) =
        readerChapterText(title, content, simplify, chineseConverter)
    private fun renderable(result: Paginator.Result, pageIndex: Int): RenderablePage? {
        val page = result.chapter.pages.getOrNull(pageIndex) ?: return null
        return RenderablePage(
            spec = page,
            measured = result.measured,
            images = imagesFor(page),
            header = result.chapter.title,
            footer = "${pageIndex + 1}/${result.chapter.pages.size}",
            failedImages = emptySet(),
        )
    }
    private data class NeighborPages(
        val prev: RenderablePage? = null,
        val next: RenderablePage? = null,
        val afterNext: RenderablePage? = null,
    )
    private fun neighborPages(chapterIndex: Int, pageIndex: Int): NeighborPages {
        val result = paginated[chapterIndex] ?: return NeighborPages()
        val prev = when {
            pageIndex > 0 -> renderable(result, pageIndex - 1)
            chapterIndex > 0 -> paginated[chapterIndex - 1]?.takeIf { it.complete }
                ?.let { renderable(it, it.chapter.pages.lastIndex) }
            else -> null
        }
        val s = _state.value
        fun after(chapter: Int, page: Int, pages: Paginator.Result): RenderablePage? = when {
            page + 1 < pages.chapter.pages.size -> renderable(pages, page + 1)
            pages.complete && chapter + 1 < s.chapterCount ->
                paginated[chapter + 1]?.takeIf { it.complete }?.let { renderable(it, 0) }
            else -> null
        }
        val next = after(chapterIndex, pageIndex, result)
        val afterNext = if (s.settings.flipAnimation == FlipAnimation.SCROLL && next != null &&
            scrollPageHeight(next) < (spec?.contentHeightPx ?: 0f)
        ) {
            val page = next.spec
            paginated[page.chapterIndex]?.let { after(page.chapterIndex, page.pageIndexInChapter, it) }
        } else null
        return NeighborPages(prev, next, afterNext)
    }
    private fun showPage(chapterIndex: Int, pageIndex: Int, keepOffset: Int? = null, tocAnchor: String? = null) {
        val layout = spec ?: return
        val result = paginated[chapterIndex] ?: return
        if (pageIndex !in result.chapter.pages.indices) return
        val oldPage = _state.value
        if (oldPage.chapterIndex != chapterIndex || oldPage.pageInChapter != pageIndex) {
            decodeJob?.cancel()
            pendingDecodes.clear()
        }
        val page = renderable(result, pageIndex) ?: return
        if (_bookmarkLanding.value?.page != page.spec) _bookmarkLanding.value = null
        val offset = keepOffset
            ?.takeIf { result.textOffsets.toDisplay(it) in page.spec.startCharOffset until page.spec.endCharOffset }
            ?: result.textOffsets.toOriginal(page.spec.startCharOffset)
        position = ReadPosition(chapterIndex, offset)
        pendingTarget = null
        val (prev, next, afterNext) = neighborPages(chapterIndex, pageIndex)
        _state.value = _state.value.copy(
            chapterIndex = chapterIndex,
            chapterTitle = result.chapter.title,
            pageInChapter = pageIndex,
            pageCount = result.chapter.pages.size,
            page = page,
            pageLayout = layout,
            tocPosition = result.tocReadingPosition(page.spec, offset, tocAnchor),
            prevPage = prev,
            nextPage = next,
            afterNextPage = afterNext,
            hasPrev = pageIndex > 0 || chapterIndex > 0,
            hasNext = pageIndex + 1 < result.chapter.pages.size ||
                !result.complete ||
                chapterIndex + 1 < _state.value.chapterCount,
            loading = false,
            scrollTransitionLoading = false,
            error = null,
            atBookEnd = false,
        )
        saveProgress()
        readingClock.touch()
        if (readingClock.pendingMillis >= ReadingClock.FLUSH_EVERY_MS) flushReadingTime()
        if (pageIndex <= 1 || pageIndex >= result.chapter.pages.lastIndex - 1) {
            preloadNeighbors(chapterIndex)
        }
    }
    private fun refreshNeighbors() {
        val s = _state.value
        if (paginated[s.chapterIndex] == null) return
        val (prev, next, afterNext) = neighborPages(s.chapterIndex, s.pageInChapter)
        if (samePage(prev, s.prevPage) && samePage(next, s.nextPage) && samePage(afterNext, s.afterNextPage)) return
        _state.value = s.copy(prevPage = prev, nextPage = next, afterNextPage = afterNext)
    }
    private fun samePage(a: RenderablePage?, b: RenderablePage?): Boolean =
        a === b || (a != null && b != null && a.spec === b.spec && a.measured === b.measured &&
            a.images == b.images && a.failedImages == b.failedImages)
    private suspend fun ensurePaginated(
        chapterIndex: Int,
        userFacing: Boolean = false,
        notifyAfterChar: Int = 0,
    ): Paginator.Result? {
        paginated[chapterIndex]?.let { if (it.complete) return it }
        if (chapterIndex !in 0 until _state.value.chapterCount) return null
        val src = source ?: return null
        val facade = facade ?: return null
        val spec = spec ?: return null
        val gen = tocGeneration
        val shortenTitle = shortenChapterTitle(src)
        val simplify = _state.value.settings.simplifyChinese
        val caller = currentCoroutineContext()[Job]
        return try {
            val title = src.chapterTitle(chapterIndex) ?: ""
            val raw = withContext(Dispatchers.IO) { src.loadChapter(chapterIndex) }
            val text = chapterText(title, prepareChapter(raw, title), simplify)
            val content = text.content
            val displayTitle = if (shortenTitle) VolumeChapterTitle.parse(text.title)?.chapter ?: text.title else text.title
            val displayTarget = text.offsets.toDisplay(notifyAfterChar)
            val imageSizes = if (spec.showImages) readerImages.measure(src, content) else emptyMap()
            fun stale() = spec != this@ReaderViewModel.spec || src !== source || gen != tocGeneration ||
                shortenTitle != shortenChapterTitle(src) || simplify != _state.value.settings.simplifyChinese
            val result = measureMutex.withLock {
                if (stale()) return null
                paginated[chapterIndex]?.let { if (it.complete) return it }
                withContext(Dispatchers.Default) {
                    val job = coroutineContext[Job]
                    Paginator(facade).paginate(
                        chapterIndex, text.title, content, spec,
                        displayTitle = displayTitle,
                        textOffsets = text.offsets,
                        notifyAfterChar = displayTarget,
                        images = { imageSizes[it.resourceId] },
                        isAbandoned = { job?.isActive == false || stale() },
                        onPartial = { partial ->
                            if (stale()) return@paginate
                            paginated[chapterIndex] = partial
                            if (userFacing) {
                                val pageIdx = if (notifyAfterChar == Int.MAX_VALUE) {
                                    partial.chapter.pages.lastIndex
                                } else {
                                    partial.chapter.pageIndexFor(displayTarget)
                                }
                                viewModelScope.launch(Dispatchers.Main) {
                                    if (caller?.isActive == false || stale()) return@launch
                                    showPage(chapterIndex, pageIdx, keepOffset = notifyAfterChar)
                                }
                            }
                        },
                    )
                }
            }
            if (!result.complete || stale()) return null
            paginated[chapterIndex] = result
            trimWindow(position.chapterIndex, alsoKeep = chapterIndex)
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "第 $chapterIndex 章分页失败（userFacing=$userFacing）", e)
            if (userFacing) {
                _state.value = _state.value.copy(
                    loading = false,
                    scrollTransitionLoading = false,
                    error = "章节加载失败: ${e.message}",
                )
            }
            null
        }
    }
    private val neighborJobs = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val neighborScope = CoroutineScope(viewModelScope.coroutineContext + neighborJobs)
    private data class PreloadKey(
        val source: ReaderBookSource,
        val center: Int,
        val spec: LayoutSpec?,
        val tocGeneration: Int,
    )
    private var neighborKey: PreloadKey? = null
    private var neighborJob: Job? = null
    private fun preloadNeighbors(center: Int) {
        val src = source ?: return
        val count = _state.value.chapterCount
        fun needs(i: Int) = i in 0 until count && paginated[i]?.complete != true
        val key = PreloadKey(src, center, spec, tocGeneration)
        if ((needs(center + 1) || needs(center - 1)) &&
            !(key == neighborKey && neighborJob?.isActive == true)
        ) {
            neighborKey = key
            neighborJob = neighborScope.launch {
                ensurePaginated(center + 1)
                refreshNeighbors()
                ensurePaginated(center - 1)
                refreshNeighbors()
            }
        }
    }
    private fun trimWindow(center: Int, alsoKeep: Int = center) {
        val crossing = recentChapterCrossing
        val recentNeighbor = crossing?.takeIf {
            it.to == center && it.at.elapsedNow().inWholeMilliseconds < CHAPTER_CROSSING_GRACE_MS
        }?.let { it.from + (it.from - it.to) }
        paginated.retainChapterWindow(center, alsoKeep, recentNeighbor)
    }
    private var saveProgressJob: Job? = null
    private var progressHeld = false
    private fun saveProgress() {
        if (progressHeld) return
        saveProgressJob?.cancel()
        saveProgressJob = viewModelScope.launch {
            delay(PROGRESS_DEBOUNCE_MS)
            persistProgress()
        }
    }
    private suspend fun persistProgress() {
        if (progressHeld) return
        val p = position
        withContext(Dispatchers.IO + NonCancellable) {
            bookRepo.saveProgress(bookId, p.chapterIndex, p.charOffset)
        }
    }
    fun flushProgress() {
        if (progressHeld) return
        saveProgressJob?.cancel()
        val p = position
        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            bookRepo.saveProgress(bookId, p.chapterIndex, p.charOffset)
        }
    }
    private val readingClock = ReadingClock()
    fun onReaderStarted() {
        readerImages.visible = true
        startDecoding()
        readingClock.start()
    }
    fun onReaderStopped() {
        decodeJob?.cancel()
        readerImages.visible = false
        readingClock.stop()
        flushReadingTime()
    }
    private fun flushReadingTime() {
        val millis = readingClock.drain()
        if (millis <= 0) return
        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            readingStats.record(bookId, millis)
        }
    }
    override fun onCleared() {
        onReaderStopped()
        flushProgress()
        (source as? AutoCloseable)?.close()
    }
    private companion object {
        const val TAG = "ReaderViewModel"
        const val CHAPTER_CROSSING_GRACE_MS = 2_000L
        const val PROGRESS_DEBOUNCE_MS = 400L
    }
}
internal fun MutableMap<Int, Paginator.Result>.retainChapterWindow(center: Int, alsoKeep: Int, recentNeighbor: Int?) {
    keys.retainAll { it in (center - 1)..(center + 1) || it == alsoKeep || it == recentNeighbor }
}
