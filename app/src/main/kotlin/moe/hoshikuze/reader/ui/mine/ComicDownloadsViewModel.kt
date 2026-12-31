package moe.hoshikuze.reader.ui.mine
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicDownloadManager
import moe.hoshikuze.reader.data.comic.ComicDownloadedBook
class ComicDownloadsViewModel(
    private val downloads: ComicDownloadManager,
) : ViewModel() {
    val books: StateFlow<List<ComicDownloadedBook>> = downloads.books
    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing.asStateFlow()
    private val _selected = MutableStateFlow<Set<String>>(emptySet())
    val selected: StateFlow<Set<String>> = _selected.asStateFlow()
    fun pause(comicId: String) = downloads.pauseComic(comicId)
    fun resume(comicId: String) = downloads.resumeComic(comicId)
    fun startSelection(id: String) {
        _editing.value = true
        _selected.value = setOf(id)
    }
    fun toggleSelect(id: String) {
        _selected.value = _selected.value.let { if (id in it) it - id else it + id }
    }
    fun clearSelection() {
        _editing.value = false
        _selected.value = emptySet()
    }
    fun deleteSelected() {
        val ids = _selected.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            ids.forEach(downloads::deleteComic)
        }
        clearSelection()
    }
}
