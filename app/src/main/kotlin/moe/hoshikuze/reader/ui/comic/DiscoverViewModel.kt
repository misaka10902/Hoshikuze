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
    val jm: Boolean = false,
    val section: String = "rec",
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
    private val cached = mutableMapOf<String, List<ComicCard>>()
    init {
        viewModelScope.launch {
            repo.source.distinctUntilChanged().collect {
                homeJob?.cancel()
                categoriesJob?.cancel()
                cached.clear()
                _state.value = DiscoverUiState(jm = it == "jm")
                load()
                loadCategories()
            }
        }
    }
    fun select(section: String, refresh: Boolean = false) {
        homeJob?.cancel()
        val current = _state.value
        val cards = cached[section]
        val fetch = section != "category" && (refresh || cards == null)
        _state.value = current.copy(section = section, comics = cards.orEmpty(), loading = fetch, error = null)
        if (!fetch) return
        homeJob = viewModelScope.launch {
            repo.homeSections(section).fold(
                onSuccess = { sections ->
                    sections.forEach { block -> cached[block.id] = block.comics.distinctBy { it.id } }
                    _state.value = _state.value.copy(comics = cached[section].orEmpty(), loading = false)
                },
                onFailure = { _state.value = _state.value.copy(loading = false, error = it.message) },
            )
        }
    }
    fun load() = select(_state.value.section, refresh = true)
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
