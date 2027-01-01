package moe.hoshikuze.reader.di
import androidx.room3.Room
import moe.hoshikuze.reader.core.model.BookParserRegistry
import moe.hoshikuze.reader.core.parser.epub.EpubParser
import moe.hoshikuze.reader.core.parser.txt.TxtParser
import moe.hoshikuze.reader.data.comic.ComicClient
import moe.hoshikuze.reader.data.comic.ComicDownloadManager
import moe.hoshikuze.reader.data.comic.ComicLibrary
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.data.comic.ComicReaderPrefs
import moe.hoshikuze.reader.data.db.HoshikuzeDb
import moe.hoshikuze.reader.data.prefs.AppPrefs
import moe.hoshikuze.reader.data.prefs.ReaderPrefs
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.data.repo.ChineseConverter
import moe.hoshikuze.reader.data.repo.LocalFolderLibrary
import moe.hoshikuze.reader.data.repo.LocalFolderScanner
import moe.hoshikuze.reader.data.repo.ReaderFontStore
import moe.hoshikuze.reader.data.repo.ReadingStatsRepository
import moe.hoshikuze.reader.ui.bookshelf.BookshelfViewModel
import moe.hoshikuze.reader.ui.comic.ComicDetailViewModel
import moe.hoshikuze.reader.ui.comic.ComicReaderViewModel
import moe.hoshikuze.reader.ui.comic.ComicPagedSource
import moe.hoshikuze.reader.ui.comic.ComicPagedViewModel
import moe.hoshikuze.reader.ui.comic.DiscoverViewModel
import moe.hoshikuze.reader.ui.detail.BookDetailViewModel
import moe.hoshikuze.reader.ui.reader.ReaderViewModel
import moe.hoshikuze.reader.ui.search.SearchViewModel
import moe.hoshikuze.reader.ui.mine.ComicDownloadsViewModel
import moe.hoshikuze.reader.ui.mine.ProfileViewModel
import moe.hoshikuze.reader.ui.mine.ReadingHistoryViewModel
import moe.hoshikuze.reader.ui.stats.ReadingStatsViewModel
import moe.hoshikuze.reader.util.KeyEventBus
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
val appModule = module {
    single {
        Room.databaseBuilder(androidContext(), HoshikuzeDb::class.java, "hoshikuze.db")
            .addMigrations(*HoshikuzeDb.ALL_MIGRATIONS)
            .fallbackToDestructiveMigration()
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }
    single { get<HoshikuzeDb>().bookDao() }
    single { get<HoshikuzeDb>().bookmarkDao() }
    single { get<HoshikuzeDb>().chapterDao() }
    single { get<HoshikuzeDb>().readingStatDao() }
    single { ReadingStatsRepository(get(), get(), get()) }
    single {
        BookParserRegistry(
            listOf(EpubParser(), TxtParser(cacheDir = java.io.File(androidContext().cacheDir, "txt"))),
        )
    }
    single { ReaderFontStore(androidContext()) }
    single { ChineseConverter() }
    single { ReaderPrefs(androidContext()) { id -> get<ReaderFontStore>().isAvailable(id) } }
    single { AppPrefs(androidContext()) }
    single { ComicClient(androidContext()) }
    single { ComicRepository(get(), get()) }
    single { ComicLibrary(androidContext()) }
    single { ComicDownloadManager(androidContext(), get()) }
    single { ComicReaderPrefs(androidContext()) }
    single { KeyEventBus() }
    single { BookRepository(androidContext(), get(), get(), get(), get()) }
    single { LocalFolderScanner(androidContext()) }
    single { LocalFolderLibrary(androidContext(), get(), get()) }
    viewModel {
        BookshelfViewModel(
            bookRepo = get(),
            appPrefs = get(),
            folderScanner = get(),
            folderLibrary = get(),
            comicLibrary = get(),
        )
    }
    viewModel { (bookId: String) ->
        ReaderViewModel(
            bookId = bookId,
            bookRepo = get(),
            chapterDao = get(),
            readerPrefs = get(),
            appPrefs = get(),
            fontStore = get(),
            readingStats = get(),
            chineseConverter = get(),
            bookmarkDao = get(),
        )
    }
    viewModel { SearchViewModel(get(), get(), get()) }
    viewModel { (bookId: String) -> BookDetailViewModel(bookId, get(), get()) }
    viewModel { (comicId: String) -> ComicDetailViewModel(comicId, get(), get(), get()) }
    viewModel { (comicId: String, chapterId: String) -> ComicReaderViewModel(comicId, chapterId, get(), get(), get(), get()) }
    viewModel { DiscoverViewModel(get()) }
    viewModel { (source: ComicPagedSource) -> ComicPagedViewModel(source) }
    viewModel { ReadingStatsViewModel(get(), get(), get()) }
    viewModel { ProfileViewModel(get(), get(), get()) }
    viewModel { ReadingHistoryViewModel(get()) }
    viewModel { ComicDownloadsViewModel(get()) }
}
