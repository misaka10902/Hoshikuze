package moe.hoshikuze.reader.ui.mine

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicReadingProgress
class ReadingHistoryViewModel(
    private val library: ComicLibrary,
) : ViewModel() {
    val records: StateFlow<List<ComicReadingProgress>> = library.progress
    fun remove(comicId: String) = library.removeProgress(comicId)
    fun clear() = library.clearProgress()
}
