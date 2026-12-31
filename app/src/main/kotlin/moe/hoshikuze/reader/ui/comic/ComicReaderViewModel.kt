package moe.hoshikuze.reader.ui.comic
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicChapter
import moe.hoshikuze.reader.data.comic.ComicDownloadManager
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.data.repo.ReadingClock
import moe.hoshikuze.reader.data.repo.ReadingStatsRepository
data class ComicPageSection(
    val chapterId: String,
    val chapterIndex: Int,
    val urls: List<String>,
)
data class ComicReaderUiState(
    val comicTitle: String = "",
    val comicAuthor: String = "",
    val comicCoverUrl: String = "",
    val chapters: List<ComicChapter> = emptyList(),
    val sections: List<ComicPageSection> = emptyList(),
    val currentChapterId: String? = null,
    val visibleChapterId: String? = null,
    val continuousReading: Boolean = false,
    val loading: Boolean = true,
    val nextLoading: Boolean = false,
    val error: String? = null,
    val loadGeneration: Int = 0,
) {
    val pageCount: Int get() = sections.sumOf { it.urls.size }
}
class ComicReaderViewModel(
    private val comicId: String,
    private val initialChapterId: String,
    private val repo: ComicRepository,
    private val library: ComicLibrary,
    private val downloads: ComicDownloadManager,
    private val readingStats: ReadingStatsRepository,
) : ViewModel() {
    private val readingClock = ReadingClock()
    private val _state = MutableStateFlow(ComicReaderUiState())
    val state: StateFlow<ComicReaderUiState> = _state.asStateFlow()
    private var generation = 0
    private var appendJob: Job? = null
    private var appendTarget: String? = null
    init {
        viewModelScope.launch {
            try {
                val detail = repo.detail(comicId).getOrThrow()
                _state.update {
                    it.copy(
                        comicTitle = detail.title,
                        comicAuthor = detail.authors.firstOrNull()?.name.orEmpty(),
                        comicCoverUrl = detail.coverUrl,
                        chapters = detail.chapters,
                    )
                }
                loadChapter(initialChapterId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }
    fun loadChapter(chapterId: String) {
        val snap = _state.value
        val index = snap.chapters.indexOfFirst { it.id == chapterId }
        if (index < 0) return
        val sameChapter = chapterId == snap.currentChapterId && chapterId == snap.visibleChapterId
        if (sameChapter && (snap.loading || (snap.error == null && snap.sections.any { it.chapterId == chapterId }))) return
        generation++
        appendJob?.cancel()
        appendTarget = null
        val gen = generation
        val previousChapter = snap.chapters.getOrNull(index - 1)
        _state.update {
            it.copy(
                loading = true,
                error = null,
                sections = emptyList(),
                currentChapterId = chapterId,
                visibleChapterId = chapterId,
                nextLoading = false,
                loadGeneration = it.loadGeneration + 1,
            )
        }
        viewModelScope.launch {
            val previousDeferred = if (snap.continuousReading && previousChapter != null) {
                async {
                    val local = downloads.localUrls(previousChapter.id)
                    if (local != null) {
                        local
                    } else {
                        try {
                            repo.chapterImages(previousChapter.id).getOrThrow().urls
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                }
            } else {
                null
            }
            try {
                val urls = downloads.localUrls(chapterId) ?: repo.chapterImages(chapterId).getOrThrow().urls
                if (gen != generation) {
                    previousDeferred?.cancel()
                    return@launch
                }
                val previousUrls = previousDeferred?.await().orEmpty()
                if (gen != generation) return@launch
                val sections = buildList {
                    if (previousChapter != null && previousUrls.isNotEmpty() && _state.value.continuousReading) {
                        add(ComicPageSection(previousChapter.id, index - 1, previousUrls))
                    }
                    add(ComicPageSection(chapterId, index, urls))
                }
                _state.update {
                    it.copy(
                        sections = sections,
                        currentChapterId = chapterId,
                        loading = false,
                        nextLoading = false,
                        error = null,
                    )
                }
                if (_state.value.continuousReading) {
                    appendNextFor(chapterId)
                }
            } catch (e: CancellationException) {
                previousDeferred?.cancel()
                throw e
            } catch (e: Exception) {
                previousDeferred?.cancel()
                if (gen == generation) {
                    _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
                }
            }
        }
    }
    fun setContinuousReading(enabled: Boolean) {
        val current = _state.value
        val anchor = current.visibleChapterId ?: current.currentChapterId.orEmpty()
        if (current.continuousReading == enabled) {
            if (enabled) appendNextFor(anchor)
            return
        }
        _state.update { it.copy(continuousReading = enabled) }
        if (enabled) appendNextFor(anchor)
    }
    fun onPageVisible(chapterId: String) {
        val current = _state.value
        if (current.loading) return
        if (current.sections.isNotEmpty() && current.sections.none { it.chapterId == chapterId }) return
        if (current.visibleChapterId != chapterId) {
            _state.update { it.copy(visibleChapterId = chapterId) }
        }
        if (current.continuousReading) appendNextFor(chapterId)
    }
    private fun appendNextFor(visibleChapterId: String) {
        val snap = _state.value
        if (!snap.continuousReading || snap.loading) return
        val sections = snap.sections
        val lastSection = sections.lastOrNull() ?: return
        val chapters = snap.chapters
        if (chapters.size <= 1) return
        val lastIndex = chapters.indexOfFirst { it.id == lastSection.chapterId }
        val visibleIndex = chapters.indexOfFirst { it.id == visibleChapterId }
        if (lastIndex < 0 || visibleIndex < 0) return
        if (lastIndex > visibleIndex) return
        val nextChapter = chapters.getOrNull(lastIndex + 1) ?: return
        if (sections.any { it.chapterId == nextChapter.id }) return
        if (appendJob?.isActive == true && appendTarget == nextChapter.id) return
        appendJob?.cancel()
        appendTarget = nextChapter.id
        val gen = generation
        _state.update { it.copy(nextLoading = true) }
        appendJob = viewModelScope.launch {
            try {
                val urls = downloads.localUrls(nextChapter.id) ?: repo.chapterImages(nextChapter.id).getOrThrow().urls
                if (gen != generation) return@launch
                _state.update { cur ->
                    when {
                        gen != generation || !cur.continuousReading -> cur.copy(nextLoading = false)
                        cur.sections.any { it.chapterId == nextChapter.id } -> cur.copy(nextLoading = false)
                        else -> cur.copy(
                            sections = cur.sections + ComicPageSection(nextChapter.id, lastIndex + 1, urls),
                            nextLoading = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == generation) _state.update { it.copy(nextLoading = false) }
            } finally {
                if (appendTarget == nextChapter.id) appendTarget = null
            }
        }
    }
    fun onStarted() {
        readingClock.start()
    }
    fun onStopped() {
        readingClock.stop()
        flushReadingTime()
    }
    private fun flushReadingTime() {
        val millis = readingClock.drain()
        if (millis <= 0) return
        CoroutineScope(Dispatchers.IO + NonCancellable).launch {
            readingStats.record(comicId, millis)
        }
    }
    suspend fun preloadChapterUrls(chapterId: String): List<String> {
        if (downloads.localUrls(chapterId) != null) return emptyList()
        return repo.chapterImages(chapterId).getOrNull()?.urls.orEmpty()
    }
    fun recordProgress(chapterId: String, page: Int) {
        readingClock.touch()
        if (readingClock.pendingMillis >= ReadingClock.FLUSH_EVERY_MS) flushReadingTime()
        val s = _state.value
        val chapter = s.chapters.firstOrNull { it.id == chapterId }
        val pageCount = s.sections.filter { it.chapterId == chapterId }.sumOf { it.urls.size }
        library.recordProgress(
            comicId = comicId,
            chapterId = chapterId,
            page = page,
            title = s.comicTitle,
            author = s.comicAuthor,
            coverUrl = s.comicCoverUrl,
            chapterNumber = chapter?.number,
            chapterName = chapter?.name.orEmpty(),
            pageCount = pageCount,
        )
    }
    override fun onCleared() {
        onStopped()
    }
}
