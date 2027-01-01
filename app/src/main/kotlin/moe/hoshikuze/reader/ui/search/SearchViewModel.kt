package moe.hoshikuze.reader.ui.search
import moe.hoshikuze.reader.data.comic.ComicSource
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.hoshikuze.reader.data.comic.ComicCard
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.ui.bookshelf.revealsHiddenBook
import moe.hoshikuze.reader.ui.bookshelf.visibleSearchHistory
import moe.hoshikuze.reader.ui.components.MessageBus
data class SearchUiState(
    val query: String = "",
    val history: List<String> = emptyList(),
)
data class ComicSearchState(
    val source: ComicSource = ComicSource.COPY,
    val keyword: String = "",
    val comics: List<ComicCard> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)
class SearchViewModel(
    private val bookRepo: BookRepository,
    private val appPrefs: AppPrefs,
    private val comicRepo: ComicRepository,
) : ViewModel() {
    private val _comicSearch = MutableStateFlow(ComicSearchState())
    val comicSearch: StateFlow<ComicSearchState> = _comicSearch.asStateFlow()
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private val shelfBooks = bookRepo.books.shareIn(
        viewModelScope, SharingStarted.Lazily, replay = 1,
    )
    val shelfResults = combine(
        shelfBooks.map(::ShelfSearchIndex),
        _state.map { it.query }.distinctUntilChanged().map(::normalizeSearchMatch).distinctUntilChanged(),
    ) { index, keyword ->
        ShelfSearchResults(keyword, index.search(keyword))
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)
    val messages = MessageBus()
    private val queryState = mutableStateOf("")
    val query: String get() = queryState.value
    init {
        val booksAndLock = combine(shelfBooks, appPrefs.hiddenRequireAuth.distinctUntilChanged()) { books, locked ->
            books to locked
        }
        viewModelScope.launch {
            var checkedShelf: Pair<List<BookEntity>, Boolean>? = null
            combine(appPrefs.searchHistory, booksAndLock) { list, shelf -> list to shelf }
                .collect { (list, shelf) ->
                    val (books, locked) = shelf
                    val visible = if (locked && list.isNotEmpty()) {
                        if (checkedShelf !== shelf) {
                            _state.value = _state.value.copy(history = emptyList())
                        }
                        withContext(Dispatchers.Default) { visibleSearchHistory(list, books) }
                    } else list
                    checkedShelf = shelf
                    _state.value = _state.value.copy(history = visible)
                }
        }
    }
    val preferredSource = appPrefs.comicSourceState
    private val results = mutableMapOf<ComicSource, ComicSearchState>()
    private var comicJob: kotlinx.coroutines.Job? = null
    fun setQuery(q: String) {
        if (q == query) return
        queryState.value = q
        _state.value = _state.value.copy(query = q)
        comicJob?.cancel()
        results.clear()
        _comicSearch.value = ComicSearchState()
    }
    fun selectSource(source: ComicSource?) {
        comicJob?.cancel()
        val keyword = normalizeSearchMatch(query)
        if (keyword.isEmpty() || source == null) return
        results[source]?.let {
            _comicSearch.value = it
            return
        }
        _comicSearch.value = ComicSearchState(source = source, keyword = keyword, loading = true)
        comicJob = viewModelScope.launch {
            delay(320L)
            val result = comicRepo.search(keyword, source)
            if (isActive) {
                _comicSearch.value = result.fold(
                    onSuccess = { ComicSearchState(source = source, keyword = keyword, comics = it).also { value -> results[source] = value } },
                    onFailure = { ComicSearchState(source = source, keyword = keyword, error = it.message ?: "搜索失败") },
                )
            }
        }
    }
    fun searchFromHistory(keyword: String) = setQuery(keyword)
    fun removeHistory(keyword: String) {
        viewModelScope.launch { appPrefs.removeSearchHistory(keyword) }
    }
    fun clearHistory() {
        viewModelScope.launch { appPrefs.clearSearchHistory() }
    }
    fun reset() {
        results.clear()
        comicJob?.cancel()
        _comicSearch.value = ComicSearchState()
        _state.value = _state.value.copy(query = "")
        queryState.value = ""
    }
    fun recordHistory(keyword: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val locked = appPrefs.hiddenRequireAuth.first()
            if (!locked || !revealsHiddenBook(keyword, bookRepo.books.first(), locked)) {
                appPrefs.addSearchHistory(keyword)
            }
        }
    }
}
