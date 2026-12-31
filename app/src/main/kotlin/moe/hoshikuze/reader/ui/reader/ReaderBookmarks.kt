package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.data.db.dao.BookmarkDao
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.render.TextSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
internal class BookmarkNotice(
    val message: String,
    val added: BookmarkEntity? = null,
    val deleted: BookmarkEntity? = null,
)
internal class BookmarkLanding(val page: PageSpec, val selection: TextSelection?)
internal class ReaderBookmarks(
    private val bookId: String,
    private val dao: BookmarkDao,
    private val scope: CoroutineScope,
    session: StateFlow<ReaderSessionUi>,
) {
    private val stored = dao.observeByBook(bookId).stateIn(scope, SharingStarted.Eagerly, emptyList())
    val items = combine(stored, session.map { it.chapterCount }.distinctUntilChanged()) { marks, count ->
        if (marks.isEmpty()) emptyList() else resolveBookmarks(marks, count)
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())
    private val _notice = MutableStateFlow<BookmarkNotice?>(null)
    val notice = _notice.asStateFlow()
    private val writes = Mutex()
    fun dismiss(notice: BookmarkNotice) {
        _notice.compareAndSet(notice, null)
    }
    private fun write(block: suspend () -> Unit) {
        scope.launch {
            writes.withLock {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    _notice.value = BookmarkNotice("书签保存失败，请重试")
                }
            }
        }
    }
    fun add(mark: BookmarkEntity?) {
        if (mark == null) {
            _notice.value = BookmarkNotice("这里暂时无法添加书签")
            return
        }
        if (mark.bookId != bookId) return
        write {
            val duplicate = items.value.firstOrNull {
                it.chapterIndex == mark.chapterIndex && it.charOffset == mark.charOffset && it.endOffset == mark.endOffset
            }
            if (duplicate != null || dao.insert(mark) == -1L) {
                val added = _notice.value?.added
                val repeated = added != null && (added.id == duplicate?.id ||
                    (added.chapterIndex == mark.chapterIndex &&
                        added.charOffset == mark.charOffset && added.endOffset == mark.endOffset))
                if (!repeated) _notice.value = BookmarkNotice("已有这条书签")
            } else {
                _notice.value = BookmarkNotice("已添加书签", added = mark)
            }
        }
    }
    fun delete(mark: BookmarkEntity) {
        if (mark.bookId != bookId) return
        write {
            val original = stored.value.firstOrNull { it.id == mark.id } ?: return@write
            if (dao.delete(bookId, original.id) > 0) {
                _notice.value = BookmarkNotice("已删除书签", deleted = original)
            }
        }
    }
    fun undo(notice: BookmarkNotice) {
        if (!_notice.compareAndSet(notice, null)) return
        write {
            notice.added?.let { dao.delete(bookId, it.id) }
            notice.deleted?.let { dao.insert(it) }
        }
    }
}
