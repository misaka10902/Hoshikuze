package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
class ReaderBookmarkListTest {
    private val page = BookmarkEntity(
        id = "page", bookId = "river", chapterIndex = 4, chapterTitle = "第五章 渡口的灯",
        charOffset = 32, endOffset = 32, excerpt = "雨停的时候，河对岸亮起了一盏灯。", createdAt = 100L,
    )
    private val line = page.copy(id = "line", charOffset = 345, endOffset = 358, excerpt = "“春水一涨，就接他回家。”", createdAt = 200L)
    private val other = page.copy(id = "other", chapterIndex = 1, chapterTitle = "第二章 Station", excerpt = "The train.", createdAt = 300L)
    private val items = listOf(other, line, page)
    @Test fun `keeps creation order`() {
        assertSame(items, shownBookmarks(items, false))
    }
    @Test fun `reading order uses current chapter and original character offsets with stale chapters last`() {
        val missing = line.copy(id = "missing", chapterIndex = -1)
        val sameStart = line.copy(id = "start", charOffset = page.charOffset)
        val all = listOf(missing, sameStart) + items
        assertEquals(listOf(other, page, sameStart, line, missing), shownBookmarks(all, true))
        assertEquals(listOf(missing, sameStart) + items, all)
    }
}
