package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.data.db.dao.BookmarkDao
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
@OptIn(ExperimentalCoroutinesApi::class)
class ReaderBookmarksTest {
    private val page = BookmarkEntity(
        id = "page", bookId = "river", chapterIndex = 1, chapterTitle = "渡口",
        charOffset = 32, endOffset = 32, excerpt = "春水一涨，就接他回家。", createdAt = 10L,
    )
    private val quote = page.copy(id = "quote", endOffset = 42, createdAt = 20L)
    private val dao = MemoryBookmarks()
    private val session = MutableStateFlow(ReaderSessionUi(chapterCount = 3))
    private fun TestScope.controller() = ReaderBookmarks(page.bookId, dao, backgroundScope, session)
    private suspend fun ReaderBookmarks.awaitItems(vararg expected: BookmarkEntity) {
        items.first { it == expected.toList() }
    }
    @Test fun `rapid duplicate saves preserve the first undo and a selection at the same start`() = runTest(timeout = 10.seconds) {
        val marks = controller()
        marks.add(quote)
        marks.awaitItems(quote)
        marks.add(page)
        marks.add(page.copy(id = "repeat", createdAt = 30L))
        marks.awaitItems(quote, page)
        runCurrent()
        val notice = assertNotNull(marks.notice.value)
        assertEquals(page, notice.added)
        assertEquals(listOf(quote, page), dao.rows.value)
        marks.undo(notice)
        marks.awaitItems(quote)
        assertNull(marks.notice.value)
        assertEquals(listOf(quote), dao.rows.value)
    }
    @Test fun `stale snackbar callbacks cannot dismiss or undo a newer operation`() = runTest(timeout = 10.seconds) {
        val marks = controller()
        marks.add(page)
        marks.awaitItems(page)
        val old = assertNotNull(marks.notice.value)
        marks.add(quote)
        marks.awaitItems(quote, page)
        val current = assertNotNull(marks.notice.value)
        marks.dismiss(old)
        marks.undo(old)
        runCurrent()
        assertSame(current, marks.notice.value)
        assertEquals(listOf(quote, page), dao.rows.value)
        marks.dismiss(current)
        marks.undo(current)
        runCurrent()
        assertNull(marks.notice.value)
        assertEquals(listOf(quote, page), dao.rows.value)
    }
    @Test fun `out of range chapter is deduplicated by resolved position but undo restores the stored row`() =
        runTest(timeout = 10.seconds) {
            dao.insert(quote)
            val marks = controller()
            marks.awaitItems(quote)
            session.value = ReaderSessionUi(chapterCount = 1)
            val missing = quote.copy(chapterIndex = -1)
            marks.awaitItems(missing)
            marks.add(missing.copy(id = "repeat"))
            runCurrent()
            assertEquals("已有这条书签", marks.notice.value?.message)
            assertEquals(listOf(quote), dao.rows.value)
            marks.delete(missing)
            marks.awaitItems()
            val deleted = assertNotNull(marks.notice.value)
            assertEquals(quote, deleted.deleted)
            marks.undo(deleted)
            marks.awaitItems(missing)
            assertEquals(listOf(quote), dao.rows.value)
            assertNull(marks.notice.value)
            session.value = ReaderSessionUi(chapterCount = 3)
            marks.awaitItems(quote)
        }
    private class MemoryBookmarks : BookmarkDao {
        val rows = MutableStateFlow(emptyList<BookmarkEntity>())
        override fun observeByBook(bookId: String) = rows.map { all -> all.filter { it.bookId == bookId } }
        override suspend fun getByBook(bookId: String) = rows.value.filter { it.bookId == bookId }
        override suspend fun insert(bookmark: BookmarkEntity): Long {
            val conflict = rows.value.any {
                it.id == bookmark.id || (it.bookId == bookmark.bookId && it.chapterIndex == bookmark.chapterIndex &&
                    it.charOffset == bookmark.charOffset && it.endOffset == bookmark.endOffset)
            }
            if (conflict) return -1L
            rows.value = (rows.value + bookmark).sortedByDescending { it.createdAt }
            return rows.value.size.toLong()
        }
        override suspend fun delete(bookId: String, id: String): Int {
            val before = rows.value
            rows.value = before.filterNot { it.bookId == bookId && it.id == id }
            return before.size - rows.value.size
        }
        override suspend fun deleteByBook(bookId: String) {
            rows.value = rows.value.filterNot { it.bookId == bookId }
        }
    }
}
