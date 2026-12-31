package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class BookshelfContentTest {
    @Test
    fun `书架保持数据库最近阅读顺序`() {
        val unread = book("未读", "随笔")
        val recent = book("正在读", "小说", openedAt = 10)
        val snapshot = bookshelfContent(listOf(unread, recent), null, showHidden = false, frozenOrder = null)
        assertEquals(listOf(unread, recent), snapshot.books)
        assertEquals(listOf("小说", "随笔"), snapshot.groups)
    }
    @Test
    fun `收起隐藏区时分组和继续阅读同时恢复到公开书架`() {
        val hidden = book("私密读物", "私密", openedAt = 10, hidden = true)
        val public = book("公开读物", "公开", openedAt = 5)
        val all = listOf(hidden, public)
        val revealed = bookshelfContent(all, "私密", showHidden = true, frozenOrder = null)
        assertEquals(listOf(hidden), revealed.books)
        val collapsed = bookshelfContent(all, "私密", showHidden = false, frozenOrder = null)
        assertEquals(listOf(public), collapsed.books)
        assertEquals(listOf("公开"), collapsed.groups)
        assertNull(collapsed.group)
        assertFalse(collapsed.allHidden)
        assertTrue(bookshelfContent(listOf(hidden), null, showHidden = false, frozenOrder = null).allHidden)
    }
    @Test
    fun `收起隐藏区后批量操作立即排除旧快照里的隐藏书和分组外的书`() {
        val hidden = book("隐藏", "随笔", hidden = true)
        val public = book("公开", "随笔")
        val other = book("其他", "小说")
        val books = listOf(hidden, public, other)
        val selected = books.mapTo(mutableSetOf()) { it.id }
        val old = bookshelfContent(books, "随笔", showHidden = true, frozenOrder = null)
        assertEquals(listOf(hidden, public), old.selectedBooks(selected, showHidden = true))
        assertEquals(listOf(public), old.selectedBooks(selected, showHidden = false))
        assertTrue(old.selectedBooks(setOf(hidden.id), showHidden = false).isEmpty())
    }
    @Test
    fun `阅读退出期间冻结书位保持不变`() {
        val original = book("上一轮在读", "小说", openedAt = 5)
        val opened = book("刚打开", "小说", openedAt = 10)
        val books = listOf(opened, original)
        val frozen = bookshelfContent(books, null, showHidden = false, frozenOrder = listOf(original.id, opened.id))
        assertEquals(listOf(original, opened), frozen.books)
        assertEquals(listOf(opened, original), bookshelfContent(books, null, showHidden = false, frozenOrder = null).books)
    }
    @Test
    fun `冻结五千本书期间改名删书和收起隐藏区仍按原书位排列并在末尾追加新书`() {
        val before = List(5_000) { book("原书$it", "小说", openedAt = 1) }
        val frozen = before.map { it.id }
        val updated = before.drop(1).mapIndexed { i, b ->
            b.copy(title = "新书名$i", hidden = i % 11 == 0)
        }
        val added = listOf(book("新书乙", "小说"), book("新书甲", "小说"))
        val now = listOf(added.first()) + updated.asReversed() + added.last()
        val snapshot = bookshelfContent(now, null, showHidden = false, frozenOrder = frozen)
        val expected = updated.filterNot { it.hidden } + added
        assertEquals(expected, snapshot.books)
    }
    private fun book(title: String, group: String, openedAt: Long = 0, hidden: Boolean = false) = BookEntity(
        id = title,
        type = BookType.LOCAL_TXT,
        title = title,
        author = "",
        addedAt = 0,
        updatedAt = 0,
        groupName = group,
        openedAt = openedAt,
        hidden = hidden,
    )
}
