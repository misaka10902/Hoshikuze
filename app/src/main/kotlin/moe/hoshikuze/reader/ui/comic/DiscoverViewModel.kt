package moe.hoshikuze.reader.ui.comic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import moe.hoshikuze.reader.data.comic.*

data class DiscoverUiState(
    val source: ComicSource = ComicSource.COPY,
    val section: String = "rec",
    val comics: List<ComicCard> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val categories: List<ComicCategory> = emptyList(),
    val draft: Set<String> = emptySet(),
    val applied: Set<String>? = null,
    val more: Boolean = false,
    val paging: Boolean = false,
    val auto: Boolean = true,
    val categoryError: Boolean = false,
)
private data class Branch(val top: String, val theme: String, val page: Int = 1,
    val cards: List<ComicCard> = emptyList(), val done: Boolean = false)
private data class Feed(val branches: List<Branch>, val visible: List<ComicCard> = emptyList())

class DiscoverViewModel(private val repo: ComicRepository) : ViewModel() {
    private val _state = MutableStateFlow(DiscoverUiState())
    val state = _state.asStateFlow()
    private val snapshots = mutableMapOf<ComicSource,DiscoverUiState>()
    private val feeds = mutableMapOf<Pair<ComicSource,String>,Feed>()
    private var job: Job? = null
    private var tags: Job? = null
    init {
        viewModelScope.launch {
            repo.source.distinctUntilChanged().collect { source ->
                job?.cancel()
                tags?.cancel()
                val old = state.value
                if (old.source != source) snapshots[old.source] = old
                _state.value = snapshots[source] ?: DiscoverUiState(source = source)
                select(state.value.section)
                loadCategories()
            }
        }
    }
    private fun loadCategories() {
        tags?.cancel()
        tags = viewModelScope.launch {
            val list = repo.categories(state.value.source)
            ensureActive()
            _state.value = state.value.copy(categories = list.getOrDefault(state.value.categories),
                categoryError = list.isFailure)
        }
    }
    fun toggle(id: String) {
        val s = state.value
        _state.value = s.copy(draft = when {
            id.isEmpty() -> emptySet()
            id in s.draft -> s.draft - id
            else -> s.draft + id
        })
    }
    fun select(section: String, refresh: Boolean = false) {
        job?.cancel()
        val s = state.value
        val category = section == "category"
        if (category && s.categoryError) loadCategories()
        val applied = if (category && refresh) s.draft else s.applied
        val key = s.source to section
        if (refresh) feeds.remove(key)
        val cached = feeds[key]
        val start = cached == null && (!category || applied != null)
        _state.value = s.copy(section = section, applied = applied, comics = cached?.visible.orEmpty(),
            loading = start, paging = false, error = null, auto = cached == null || (cached.visible.isNotEmpty() && cached.branches.size <= 4),
            more = cached?.branches?.any { !it.done } == true)
        if (start) request(false)
    }
    fun load() = select(state.value.section, true)
    fun more() {
        val s = state.value
        if (!s.more || s.loading || s.paging || (s.section == "category" && s.applied != s.draft)) return
        _state.value = s.copy(paging = true, error = null)
        request(true)
    }
    private fun branches(s: DiscoverUiState): List<Branch> {
        if (s.section != "category") return listOf(Branch(if (s.section == "finish") "finish" else "", ""))
        val selected = s.applied.orEmpty()
        val tops = selected.filter { it in listOf("japan","west","korea","finish") }
        val themes = selected - tops.toSet()
        return themes.ifEmpty { setOf("") }.flatMap { theme ->
            tops.ifEmpty { listOf("") }.map { Branch(it,theme) }
        }
    }
    private suspend fun advance(s: DiscoverUiState, feed: Feed): Feed = coroutineScope {
        // Prefer unvisited combinations, then page each active query fairly.
        val batch = feed.branches.indices.filterNot { feed.branches[it].done }
            .sortedBy { feed.branches[it].page }.take(4)
        val next = feed.branches.toMutableList()
        for (i in batch) {
            ensureActive()
            val branch = next[i]
            val page = repo.discoverPage(s.source,s.section,branch.top,branch.theme,branch.page).getOrThrow()
            val cards = (branch.cards + page.comics).distinctBy { it.id }
            next[i] = branch.copy(cards = cards, page = branch.page+1,
                done = cards.size == branch.cards.size || branch.page*21 >= page.total)
        }
        // Region and finished share the same API field. Join cumulative pages by ID.
        val (finished, others) = next.partition { it.top == "finish" }
        val matches = if (finished.isNotEmpty() && others.isNotEmpty()) {
            val ids = others.flatMap { it.cards }.mapTo(hashSetOf()) { it.id }
            finished.flatMap { it.cards }.filter { it.id in ids }
        } else next.flatMap { it.cards }
        Feed(next,(feed.visible + matches).distinctBy { it.id })
    }
    private fun request(append: Boolean) {
        val s = state.value
        val key = s.source to s.section
        job = viewModelScope.launch {
            try {
                val paged = s.section.startsWith("rank") || s.section == "category" ||
                    s.section == "finish" || (s.source == ComicSource.JM && s.section == "new")
                val feed = if (paged) {
                    val old = feeds[key] ?: Feed(branches(s))
                    advance(s,old)
                } else {
                    val sections = repo.homeSections(s.section).getOrThrow()
                    val cards = sections.firstOrNull { it.id == s.section }?.comics.orEmpty()
                    Feed(emptyList(),cards.distinctBy { it.id })
                }
                ensureActive()
                feeds[key] = feed
                _state.value = state.value.copy(comics = feed.visible, loading = false, paging = false,
                    more = feed.branches.any { !it.done }, auto = feed.visible.size > s.comics.size && feed.branches.size <= 4)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = state.value.copy(loading = false, paging = false, more = append,
                    error = e.message ?: "请求失败", auto = false)
            }
        }
    }
}
