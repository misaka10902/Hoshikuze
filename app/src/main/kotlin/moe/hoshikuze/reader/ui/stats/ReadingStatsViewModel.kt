package moe.hoshikuze.reader.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicReadingProgress
import moe.hoshikuze.reader.data.comic.ComicShelfItem
import moe.hoshikuze.reader.data.comic.CopyMangaImageHeaders
import moe.hoshikuze.reader.data.db.dao.BookDao
import moe.hoshikuze.reader.data.db.entity.StatsBook
import moe.hoshikuze.reader.data.repo.ReadingStatsRepository
import java.time.LocalDate

enum class StatsRange(val label: String) {
    TODAY("今日"),
    WEEK("近7天"),
    MONTH("近30天"),
    ALL("全部"),
}

data class TopBook(
    val title: String,
    val author: String,
    val millis: Long,
    val coverModel: Any? = null,
    val coverHeaders: Map<String, String>? = null,
)

data class ReadingStatsUi(
    val today: LocalDate,
    val summary: ReadingSummary,
    val topBooks: List<TopBook>,
    val range: StatsRange,
    val from: LocalDate,
    val rangeSummary: ReadingSummary,
)

class ReadingStatsViewModel(
    stats: ReadingStatsRepository,
    private val bookDao: BookDao,
    library: ComicLibrary,
) : ViewModel() {
    private val selectedRange = MutableStateFlow(StatsRange.WEEK)
    fun selectRange(range: StatsRange) {
        selectedRange.value = range
    }

    val state: StateFlow<ReadingStatsUi?> = combine(
        stats.observeAll(),
        bookDao.observeStatsBooks().distinctUntilChanged(),
        library.shelf,
        library.progress,
        selectedRange,
    ) { rows, books, shelf, progress, range ->
        val today = LocalDate.now()
        val summary = summarize(rows, today, topN = Int.MAX_VALUE)
        val from = rangeStart(range, rows, today)
        val rangeRows = rows.filter { it.day in from.toEpochDay()..today.toEpochDay() }
        val rangeSummary = summarize(rangeRows, today, topN = Int.MAX_VALUE, rankingStart = from)
        ReadingStatsUi(
            today = today,
            summary = summary,
            topBooks = topBooks(rangeSummary, books, shelf, progress),
            range = range,
            from = from,
            rangeSummary = rangeSummary,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private fun rangeStart(range: StatsRange, rows: List<moe.hoshikuze.reader.data.db.entity.ReadingStatEntity>, today: LocalDate): LocalDate =
    when (range) {
        StatsRange.TODAY -> today
        StatsRange.WEEK -> today.minusDays(6)
        StatsRange.MONTH -> today.minusDays(29)
        StatsRange.ALL -> LocalDate.ofEpochDay(rows.minOfOrNull { it.day } ?: today.toEpochDay())
    }

internal fun topBooks(
    summary: ReadingSummary,
    books: List<StatsBook>,
    shelf: List<ComicShelfItem>,
    progress: List<ComicReadingProgress>,
): List<TopBook> {
    val localById = books.associateBy { it.id }
    val shelfById = shelf.associateBy { it.id }
    val progressById = progress.associateBy { it.comicId }
    return summary.topBooks.asSequence().mapNotNull { (id, millis) ->
        val local = localById[id]
        if (local != null && !local.hidden) {
            return@mapNotNull TopBook(local.title, local.author, millis, local.coverPath)
        }
        val comic = shelfById[id]
        val record = progressById[id]
        val title = comic?.title.orEmpty().ifBlank { record?.title.orEmpty() }.ifBlank { return@mapNotNull null }
        val cover = comic?.coverUrl.orEmpty().ifBlank { record?.coverUrl.orEmpty() }.takeIf { it.isNotBlank() }
        TopBook(
            title = title,
            author = comic?.author.orEmpty().ifBlank { record?.author.orEmpty() },
            millis = millis,
            coverModel = cover,
            coverHeaders = if (cover != null) CopyMangaImageHeaders else null,
        )
    }.take(5).toList()
}
