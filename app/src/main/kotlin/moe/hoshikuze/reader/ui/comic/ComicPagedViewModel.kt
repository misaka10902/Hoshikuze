package moe.hoshikuze.reader.ui.comic
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicCard
import moe.hoshikuze.reader.data.comic.ComicCategoryPage
fun interface ComicPagedSource {
    suspend fun load(page: Int): Result<ComicCategoryPage>
}
data class ComicPagedUiState(
    val comics: List<ComicCard> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val endReached: Boolean = false,
)
class ComicPagedViewModel(
    private val source: ComicPagedSource,
) : ViewModel() {
    private val _state = MutableStateFlow(ComicPagedUiState())
    val state: StateFlow<ComicPagedUiState> = _state.asStateFlow()
    private var page = 0
    init { refresh() }
    fun refresh() {
        page = 0
        _state.value = ComicPagedUiState(loading = true)
        viewModelScope.launch {
            try {
                source.load(1).fold(
                    onSuccess = { first ->
                        page = 1
                        val unique = LinkedHashMap<String, ComicCard>()
                        first.comics.forEach { unique.putIfAbsent(it.id, it) }
                        val total = maxOf(first.total, unique.size)
                        _state.value = ComicPagedUiState(
                            comics = unique.values.toList(),
                            total = total,
                            loading = false,
                            endReached = first.comics.isEmpty() || unique.size >= total,
                        )
                    },
                    onFailure = { _state.value = ComicPagedUiState(loading = false, error = it.message ?: "加载失败") },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ComicPagedUiState(loading = false, error = e.message ?: "加载失败")
            }
        }
    }
    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || current.endReached) return
        _state.value = current.copy(loadingMore = true, loadMoreError = null)
        viewModelScope.launch {
            try {
                val next = page + 1
                source.load(next).fold(
                    onSuccess = { batch ->
                        page = next
                        val merged = LinkedHashMap<String, ComicCard>()
                        current.comics.forEach { merged[it.id] = it }
                        batch.comics.forEach { merged.putIfAbsent(it.id, it) }
                        val total = maxOf(current.total, batch.total, merged.size)
                        _state.value = _state.value.copy(
                            comics = merged.values.toList(),
                            total = total,
                            loadingMore = false,
                            loadMoreError = null,
                            endReached = batch.comics.isEmpty() || merged.size == current.comics.size || merged.size >= total,
                        )
                    },
                    onFailure = {
                        _state.value = _state.value.copy(
                            loadingMore = false,
                            loadMoreError = it.message ?: "加载失败",
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loadingMore = false, loadMoreError = e.message ?: "加载失败")
            }
        }
    }
}
