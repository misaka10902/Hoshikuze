package moe.hoshikuze.reader.ui.comic
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicChapter
import moe.hoshikuze.reader.data.comic.ComicDetail
import moe.hoshikuze.reader.data.comic.ComicDownloadManager
import moe.hoshikuze.reader.data.comic.ComicDownloadTask
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicReadingProgress
import moe.hoshikuze.reader.data.comic.ComicRepository
data class ComicDetailUiState(
    val detail: ComicDetail? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val onShelf: Boolean = false,
    val progress: ComicReadingProgress? = null,
    val tasks: Map<String, ComicDownloadTask> = emptyMap(),
)
class ComicDetailViewModel(
    private val comicId: String,
    private val repo: ComicRepository,
    private val library: ComicLibrary,
    private val downloads: ComicDownloadManager,
) : ViewModel() {
    private val _state = MutableStateFlow(ComicDetailUiState())
    val state: StateFlow<ComicDetailUiState> = _state.asStateFlow()
    init {
        load()
        viewModelScope.launch {
            library.shelf.collect { items ->
                _state.update { it.copy(onShelf = items.any { item -> item.id == comicId }) }
            }
        }
        viewModelScope.launch {
            library.progress.collect { items ->
                _state.update { it.copy(progress = items.firstOrNull { item -> item.comicId == comicId }) }
            }
        }
        viewModelScope.launch {
            downloads.tasks.collect { tasks ->
                _state.update { it.copy(tasks = tasks) }
            }
        }
    }
    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val result = repo.detail(comicId)
                result.fold(
                    onSuccess = { detail ->
                        library.refreshShelf(detail)
                        _state.update { it.copy(detail = detail, loading = false) }
                    },
                    onFailure = { error ->
                        _state.update { it.copy(loading = false, error = error.message ?: "加载失败") }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
            }
        }
    }
    fun toggleShelf() {
        _state.value.detail?.let(library::toggleShelf)
    }
    fun download(chapters: List<ComicChapter>) {
        _state.value.detail?.let { downloads.enqueue(chapters, it) }
    }
    fun isDownloaded(chapterId: String): Boolean = downloads.isDownloaded(chapterId)
}
