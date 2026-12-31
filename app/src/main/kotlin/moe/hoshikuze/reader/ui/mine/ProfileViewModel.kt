package moe.hoshikuze.reader.ui.mine
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import moe.hoshikuze.reader.data.comic.ComicDownloadManager
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.repo.ReadingStatsRepository
import moe.hoshikuze.reader.ui.stats.summarize
import java.time.LocalDate
data class ProfileUi(
    val onlineHistoryCount: Int,
    val todayMinutes: Int,
    val streakDays: Int,
    val downloadedCount: Int,
)
class ProfileViewModel(
    stats: ReadingStatsRepository,
    library: ComicLibrary,
    downloads: ComicDownloadManager,
) : ViewModel() {
    val ui: StateFlow<ProfileUi?> = combine(
        stats.observeAll().map { summarize(it, LocalDate.now()) },
        library.progress,
        downloads.books,
    ) { summary, progress, books ->
        ProfileUi(
            onlineHistoryCount = progress.map { it.comicId }.distinct().size,
            todayMinutes = (summary.todayMillis / 60_000L).toInt(),
            streakDays = summary.streakDays,
            downloadedCount = books.size,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
