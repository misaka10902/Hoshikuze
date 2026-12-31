package moe.hoshikuze.reader.ui.nav
import top.yukonga.miuix.kmp.nav.core.NavKey
import kotlinx.serialization.Serializable
@Serializable
sealed interface HoshikuzeRoute : NavKey
@Serializable
data object BookshelfRoute : HoshikuzeRoute
@Serializable
sealed interface MineRoute : HoshikuzeRoute
@Serializable
sealed interface MineDetailRoute : MineRoute
@Serializable
data object ReadingHistoryRoute : MineDetailRoute
@Serializable
data object ReadingStatsRoute : MineDetailRoute
@Serializable
data object LocalDownloadsRoute : MineDetailRoute
@Serializable
data class BookDetailRoute(val bookId: String) : HoshikuzeRoute
@Serializable
data class ReaderRoute(val bookId: String) : HoshikuzeRoute
@Serializable
data object SettingsRoute : HoshikuzeRoute
@Serializable
data class ComicDetailRoute(val comicId: String) : HoshikuzeRoute
@Serializable
data class ComicReaderRoute(val comicId: String, val chapterId: String) : HoshikuzeRoute
@Serializable
data class DiscoverCategoryRoute(val theme: String, val name: String, val top: Boolean = false) : HoshikuzeRoute
@Serializable
data class ComicAuthorRoute(val name: String, val pathWord: String) : HoshikuzeRoute
internal fun NavKey?.diagnosticName(): String = when (this) {
    is BookshelfRoute -> "bookshelf"
    is ReadingHistoryRoute -> "reading_history"
    is ReadingStatsRoute -> "reading_stats"
    is LocalDownloadsRoute -> "local_downloads"
    is BookDetailRoute -> "book_detail"
    is ReaderRoute -> "reader"
    is SettingsRoute -> "settings"
    is ComicDetailRoute -> "comic_detail"
    is ComicReaderRoute -> "comic_reader"
    is DiscoverCategoryRoute -> "discover_category"
    is ComicAuthorRoute -> "comic_author"
    null -> "none"
    else -> "unknown"
}
