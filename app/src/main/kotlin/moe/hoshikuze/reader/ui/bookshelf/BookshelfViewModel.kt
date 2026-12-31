package moe.hoshikuze.reader.ui.bookshelf
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicShelfItem
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.data.repo.FolderBook
import moe.hoshikuze.reader.data.repo.LocalFolderScanner
import moe.hoshikuze.reader.data.repo.LocalImportResult
import moe.hoshikuze.reader.data.repo.WatchedFolder
import moe.hoshikuze.reader.ui.components.MessageBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.data.repo.LocalFolderLibrary
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
class BookshelfViewModel(
    private val bookRepo: BookRepository,
    private val appPrefs: AppPrefs,
    private val folderScanner: LocalFolderScanner,
    private val folderLibrary: LocalFolderLibrary,
    private val comicLibrary: ComicLibrary,
) : ViewModel() {
    val comics: StateFlow<List<ComicShelfItem>> = comicLibrary.shelf
    companion object {
        const val UNGROUPED = "\u0000ungrouped"
        const val COMIC_SELECTION_PREFIX = "comic:"
    }
    val layout = appPrefs.bookshelfLayoutState
    fun toggleLayout() {
        val next = if ((layout.value ?: BookshelfLayout.GRID) == BookshelfLayout.GRID) BookshelfLayout.LIST else BookshelfLayout.GRID
        viewModelScope.launch { appPrefs.setBookshelfLayout(next) }
    }
    private val shelf: StateFlow<List<BookEntity>?> = bookRepo.books
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val messages = MessageBus()
    private val _group = MutableStateFlow<String?>(null)
    fun setGroup(g: String?) { _group.value = g }
    private val _showHidden = MutableStateFlow(false)
    val showHidden: StateFlow<Boolean> = _showHidden.asStateFlow()
    private val collapseHiddenOnBackground = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) = collapseHiddenAll()
        override fun onStart(owner: LifecycleOwner) { scanWatchedFolders() }
    }
    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(collapseHiddenOnBackground)
    }
    val hiddenRequireAuth: StateFlow<Boolean?> = appPrefs.hiddenRequireAuth
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun openHiddenPanel(): Boolean {
        _showHidden.value = true
        val g = _group.value
        return shelf.value.orEmpty().any { it.hidden && it.inBookshelfGroup(g) }
    }
    fun setHiddenRequireAuth(on: Boolean) {
        viewModelScope.launch { appPrefs.setHiddenRequireAuth(on) }
    }
    fun collapseHiddenAll() {
        _showHidden.value = false
    }
    private val frozenOrder = MutableStateFlow<Lazy<List<String>>?>(null)
    fun freezeShelfOrder(visibleBooks: List<BookEntity>) {
        frozenOrder.value = lazy { visibleBooks.map { it.id } }
    }
    fun releaseShelfOrder() {
        frozenOrder.value = null
    }
    internal val content: StateFlow<BookshelfContent?> =
        combine(shelf, _group, _showHidden, frozenOrder, comics) { list, group, showHidden, frozen, comicItems ->
            list?.let { bookshelfContent(it, group, showHidden, frozen?.value, comicItems) }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()
    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()
    init {
        viewModelScope.launch {
            content.filterNotNull().collect { snapshot ->
                val currentGroup = _group.value
                if (currentGroup != null && currentGroup != UNGROUPED && currentGroup !in snapshot.groups) {
                    _group.compareAndSet(currentGroup, null)
                }
                val allowed = snapshot.books.mapTo(HashSet()) { it.id }
                val comicIds = comics.value.mapTo(HashSet()) { COMIC_SELECTION_PREFIX + it.id }
                _selected.update { sel ->
                    val kept = sel.filterTo(LinkedHashSet()) { it in allowed || it in comicIds }
                    if (kept.size == sel.size) sel else kept
                }
            }
        }
    }
    fun toggleSelect(id: String) {
        _selected.value = _selected.value.let { if (id in it) it - id else it + id }
    }
    fun startSelection(id: String) {
        _editing.value = true
        _selected.value = setOf(id)
    }
    private fun visibleSelectableIds(): Set<String> {
        val ids = content.value?.books.orEmpty().mapTo(LinkedHashSet()) { it.id }
        if (!_showHidden.value) {
            val currentGroup = _group.value
            comics.value.filter { it.inBookshelfGroup(currentGroup) }
                .mapTo(ids) { COMIC_SELECTION_PREFIX + it.id }
        }
        return ids
    }
    fun toggleSelectAll() {
        val ids = visibleSelectableIds()
        _editing.value = true
        _selected.value = if (ids.isNotEmpty() && _selected.value.containsAll(ids)) emptySet() else ids
    }
    fun removeComics(ids: List<String>) {
        ids.forEach(comicLibrary::removeShelf)
    }
    fun clearSelection() {
        _editing.value = false
        _selected.value = emptySet()
    }
    fun editGroups(changes: Map<String, Boolean>) {
        val ids = _selected.value
        if (ids.isEmpty()) return
        val localIds = ids.filterNot { it.startsWith(COMIC_SELECTION_PREFIX) }
        val comicIds = ids.filter { it.startsWith(COMIC_SELECTION_PREFIX) }
            .mapTo(HashSet()) { it.removePrefix(COMIC_SELECTION_PREFIX) }
        viewModelScope.launch {
            if (localIds.isNotEmpty()) bookRepo.editGroups(localIds, changes)
            if (comicIds.isNotEmpty()) comicLibrary.editGroups(comicIds, changes)
            clearSelection()
            messages.emit("已更新分组")
        }
    }
    fun setHiddenSelected(hidden: Boolean) {
        val ids = _selected.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            bookRepo.setHiddenAll(ids, hidden)
            clearSelection()
            messages.emit(
                if (hidden) "已隐藏${ids.size}本。长按顶栏「书架」标题可以找回"
                else "已取消隐藏${ids.size}本"
            )
        }
    }
    fun removeBooks(ids: List<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                bookRepo.removeFromShelf(ids, clearFiles = false)
                clearSelection()
                messages.emit("已移出书架${if (ids.size > 1) "${ids.size}本" else ""}，阅读记录已保留")
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                messages.emit("移出书架失败：${e.message ?: "请重试"}")
            }
        }
    }
    fun deleteBook(id: String) {
        viewModelScope.launch { bookRepo.deleteBook(id) }
    }
    fun setHidden(bookId: String, hidden: Boolean) {
        viewModelScope.launch {
            bookRepo.setHidden(bookId, hidden)
            messages.emit(if (hidden) "已隐藏。长按顶栏「书架」标题可以找回" else "已取消隐藏")
        }
    }
    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()
    fun importBooks(uris: List<Uri>) {
        if (uris.isEmpty() || _importing.value) return
        _importing.value = true
        viewModelScope.launch {
            var added = 0
            var skipped = 0
            var failed = 0
            var error: String? = null
            try {
                for (uri in uris) {
                    try {
                        when (bookRepo.importLocalBook(uri).getOrThrow()) {
                            is LocalImportResult.Added -> added++
                            is LocalImportResult.AlreadyOnShelf -> skipped++
                        }
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) {
                        failed++
                        error = e.message
                    }
                }
            } finally {
                _importing.value = false
            }
            messages.emit(
                when {
                    failed == 0 && skipped == 0 -> "已导入${added}本"
                    failed == 0 && added == 0 -> if (skipped == 1) "这本书已在书架" else "这些书已在书架"
                    failed == 0 -> "已导入${added}本，跳过${skipped}本（已在书架）"
                    added == 0 && skipped == 0 -> "导入失败: $error"
                    else -> "导入${added}本，跳过${skipped}本，失败${failed}本"
                },
            )
        }
    }
    val watchedFolders: StateFlow<List<WatchedFolder>> = folderLibrary.folders
    private var watchedScanJob: Job? = null
    private val _scanningFolders = MutableStateFlow(false)
    val scanningFolders: StateFlow<Boolean> = _scanningFolders.asStateFlow()
    fun scanWatchedFolders(manual: Boolean = false) {
        if (watchedScanJob?.isActive == true) return
        watchedScanJob = viewModelScope.launch {
            _scanningFolders.value = true
            try {
                val results = folderLibrary.scan()
                results.forEach { messages.emit(it) }
                if (manual && results.isEmpty()) messages.emit("扫描完成，没有新书")
                _scanningFolders.value = false
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                messages.emit("扫描目录失败：${e.message?.take(80)}")
                _scanningFolders.value = false
            }
        }
    }
    fun setWatchedFolderEnabled(uri: String, on: Boolean) {
        viewModelScope.launch {
            val result = runCatching { folderLibrary.setEnabled(uri, on) }
            if (result.isSuccess && on) scanWatchedFolders()
            result.exceptionOrNull()?.let { e ->
                if (e is CancellationException) throw e
                messages.emit("保存目录设置失败")
            }
        }
    }
    fun removeWatchedFolder(uri: String) {
        viewModelScope.launch {
            val result = runCatching { folderLibrary.remove(uri) }
            result.exceptionOrNull()?.let { e ->
                if (e is CancellationException) throw e
                messages.emit("移除目录失败")
            }
        }
    }
    private val _folderImport = MutableStateFlow<FolderImportState?>(null)
    val folderImport: StateFlow<FolderImportState?> = _folderImport.asStateFlow()
    fun importFolder(state: FolderImportState.Ready, grouped: Boolean, watch: Boolean) {
        if (_importing.value) return
        _importing.value = true
        viewModelScope.launch {
            try {
                try {
                    val selected = state.books.filter { it.uri in state.selected }
                    val result = folderLibrary.importSelection(
                        state.treeUri, state.folderName, selected, state.books, grouped, watch, state.truncated,
                    )
                    messages.emit("已导入${result.added}本书籍")
                    if (watch) scanWatchedFolders()
                    _importing.value = false
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    messages.emit("导入目录失败：${e.message?.take(80)}")
                    _importing.value = false
                }
            } catch (e: Throwable) {
                _importing.value = false
                throw e
            }
        }
    }
    private var folderScanJob: Job? = null
    fun scanFolder(treeUri: Uri) {
        folderScanJob?.cancel()
        _folderImport.value = FolderImportState.Scanning(0)
        folderScanJob = viewModelScope.launch {
            var lastProgressAt = 0L
            try {
                val scan = folderScanner.scan(treeUri) { found ->
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (lastProgressAt == 0L || now - lastProgressAt >= 100) {
                        lastProgressAt = now
                        _folderImport.update { prev ->
                            if (prev is FolderImportState.Scanning) FolderImportState.Scanning(found) else prev
                        }
                    }
                }
                val onShelf = emptySet<android.net.Uri>()
                val watched = watchedFolders.value.firstOrNull { it.uri == treeUri.toString() }
                val autoScan = watched?.enabled == true
                val groupByFolder = watched?.groupByFolder ?: true
                _folderImport.value = FolderImportState.Ready(
                    treeUri,
                    autoScan,
                    groupByFolder,
                    scan.folderName,
                    scan.books,
                    onShelf,
                    scan.books.mapTo(HashSet()) { it.uri } - onShelf,
                    scan.truncated,
                )
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                _folderImport.value = null
                messages.emit("读取文件夹失败: ${e.message?.take(80) ?: "未知错误"}")
            }
        }
    }
    fun toggleFolderBook(uri: Uri) {
        val s = _folderImport.value as? FolderImportState.Ready ?: return
        _folderImport.value = s.copy(
            selected = if (uri in s.selected) s.selected - uri else s.selected + uri,
        )
    }
    fun setAllFolderBooks(selected: Boolean) {
        val s = _folderImport.value as? FolderImportState.Ready ?: return
        val notOnShelf = s.books.mapTo(HashSet()) { it.uri } - s.onShelf
        _folderImport.value = s.copy(
            selected = if (selected) s.selected + notOnShelf else s.selected - notOnShelf,
        )
    }
    fun dismissFolderImport() {
        folderScanJob?.cancel()
        _folderImport.value = null
    }
}
sealed interface FolderImportState {
    data class Scanning(val found: Int) : FolderImportState
    data class Ready(
        val treeUri: Uri,
        val autoScan: Boolean = false,
        val groupByFolder: Boolean = true,
        val folderName: String,
        val books: List<FolderBook>,
        val onShelf: Set<Uri>,
        val selected: Set<Uri>,
        val truncated: Boolean,
    ) : FolderImportState
}
