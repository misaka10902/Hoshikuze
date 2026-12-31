package moe.hoshikuze.reader.ui.detail
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.core.util.htmlToPlainText
import moe.hoshikuze.reader.data.db.dao.ChapterDao
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.DetailChapter
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.ui.components.MessageBus
data class BookDetailUiState(
    val book: BookEntity? = null,
    val loaded: Boolean = false,
    val chapters: List<DetailChapter> = emptyList(),
    val chaptersLoaded: Boolean = false,
    val missingLocalFile: Boolean = false,
    val plainIntro: String = "",
    val currentChapterPos: Int = -1,
)
internal fun Flow<BookEntity?>.withPlainIntro(
    parse: (String) -> String = String::htmlToPlainText,
): Flow<Pair<BookEntity?, String>> = flow {
    var source: String? = null
    var plain = ""
    collect { book ->
        val intro = book?.intro
        if (intro != source) {
            plain = intro?.let(parse).orEmpty()
            source = intro
        }
        emit(book to plain)
    }
}
class BookDetailViewModel(
    private val bookId: String,
    private val bookRepo: BookRepository,
    private val chapterDao: ChapterDao,
) : ViewModel() {
    private val recoveringFile = MutableStateFlow(false)
    val recovering = recoveringFile.asStateFlow()
    val state: StateFlow<BookDetailUiState> = combine(
        bookRepo.observeBook(bookId).withPlainIntro(),
        chapterDao.observeDetailChapters(bookId)
            .map<List<DetailChapter>, List<DetailChapter>?> { it }.onStart { emit(null) },
    ) { (book, plainIntro), chapters ->
        val chapterList = chapters.orEmpty()
        val missingLocal = if (book != null) bookRepo.needsLocalFile(book) else false
        BookDetailUiState(
            book = book,
            loaded = true,
            chapters = chapterList,
            chaptersLoaded = chapters != null,
            missingLocalFile = missingLocal,
            plainIntro = plainIntro,
            currentChapterPos = if (book != null && book.readAt > 0 && chapters != null) {
                chapterList.indexOfFirst { it.index == book.readChapterIndex }
            } else -1,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), BookDetailUiState())
    val messages = MessageBus()
    init {
        viewModelScope.launch { bookRepo.refreshChapters(bookId) }
    }
    fun recoverLocalFile(uri: Uri) {
        if (recoveringFile.value) return
        recoveringFile.value = true
        viewModelScope.launch {
            try {
                bookRepo.recoverLocalBook(bookId, uri)
                messages.emit("已恢复原文件，阅读进度已保留")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messages.emit(e.message ?: "无法恢复原文件")
            } finally {
                recoveringFile.value = false
            }
        }
    }
    private val _openReader = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openReader: SharedFlow<Unit> = _openReader
    @Suppress("DEPRECATION")
    fun openChapter(chapterIndex: Int) {
        if (state.value.missingLocalFile) return
        viewModelScope.launch(NonCancellable) {
            bookRepo.saveProgress(bookId, chapterIndex, 0)
            _openReader.emit(Unit)
        }
    }
}
