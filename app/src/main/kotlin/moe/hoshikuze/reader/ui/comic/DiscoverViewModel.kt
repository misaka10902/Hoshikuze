package moe.hoshikuze.reader.ui.comic
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Job
import moe.hoshikuze.reader.data.comic.ComicCard
import moe.hoshikuze.reader.data.comic.ComicCategory
import moe.hoshikuze.reader.data.comic.ComicRepository
data class DiscoverUiState(
    val comics: List<ComicCard> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val categories: List<ComicCategory> = emptyList(),
    val categoriesLoading: Boolean = true,
    val categoriesError: String? = null,
)
class DiscoverViewModel(private val repo: ComicRepository) : ViewModel() {
    private val _state = MutableStateFlow(DiscoverUiState())
    val state: StateFlow<DiscoverUiState> = _state.asStateFlow()
    private var homeJob: Job? = null
    private var categoriesJob: Job? = null
    init {
        viewModelScope.launch {
            repo.source.distinctUntilChanged().collect {
                homeJob?.cancel()
                categoriesJob?.cancel()
                _state.value = DiscoverUiState()
                load()
                loadCategories()
            }
        }
    }
    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            try {
                repo.homeSections().fold(
                    onSuccess = { sections ->
                        val unique = LinkedHashMap<String, ComicCard>()
                        sections.forEach { section ->
                            section.comics.forEach { unique.putIfAbsent(it.id, it) }
                        }
                        _state.value = _state.value.copy(comics = unique.values.toList(), loading = false, error = null)
                    },
                    onFailure = { _state.value = _state.value.copy(loading = false, error = it.message ?: "加载失败") },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.message ?: "加载失败")
            }
        }
    }
    fun loadCategories() {
        _state.value = _state.value.copy(categoriesLoading = true, categoriesError = null)
        categoriesJob?.cancel()
        categoriesJob = viewModelScope.launch {
            try {
                repo.categories().fold(
                    onSuccess = { categories ->
                        _state.value = _state.value.copy(
                            categories = categories,
                            categoriesLoading = false,
                            categoriesError = null,
                        )
                    },
                    onFailure = {
                        _state.value = _state.value.copy(
                            categoriesLoading = false,
                            categoriesError = it.message ?: "加载失败",
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(categoriesLoading = false, categoriesError = e.message ?: "加载失败")
            }
        }
    }
}
