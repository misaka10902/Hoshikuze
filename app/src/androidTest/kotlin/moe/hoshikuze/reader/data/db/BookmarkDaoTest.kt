package moe.hoshikuze.reader.data.db
import androidx.room3.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import moe.hoshikuze.reader.core.model.BookParserRegistry
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.data.repo.BookRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class BookmarkDaoTest {
    private val book = BookEntity("book", BookType.LOCAL_TXT, "河岸来信", addedAt = 1L, updatedAt = 1L)
    private val page = BookmarkEntity(
        bookId = book.id, chapterIndex = 4, chapterTitle = "渡口的灯",
        charOffset = 32, endOffset = 32, excerpt = "春水一涨，就接他回家。", createdAt = 10L,
    )
    @Test
    fun sameOffsetCanHoldPageAndExcerptButRepeatedSavesKeepOriginalIdentity() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, HoshikuzeDb::class.java).build()
        try {
            db.bookDao().upsert(book)
            val dao = db.bookmarkDao()
            val excerpt = page.copy(id = "quote", endOffset = 42, createdAt = 20L)
            assertTrue(dao.insert(page) > 0)
            assertTrue(dao.insert(excerpt) > 0)
            assertEquals(-1L, dao.insert(page.copy(id = "repeat", excerpt = "重新排版后", createdAt = 30L)))
            assertEquals(-1L, dao.insert(excerpt.copy(id = "repeatQuote")))
            assertEquals(listOf(excerpt, page), dao.observeByBook(book.id).first())
            assertEquals(0, dao.delete("other", excerpt.id))
            assertEquals(1, dao.delete(book.id, excerpt.id))
            assertEquals(listOf(page), dao.observeByBook(book.id).first())
            assertTrue(dao.insert(excerpt) > 0)
            assertEquals(listOf(excerpt, page), dao.observeByBook(book.id).first())
        } finally {
            db.close()
        }
    }
    @Test
    fun removingFromShelfKeepsMarksButDeletingTheBookClearsThem() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, HoshikuzeDb::class.java).build()
        try {
            val books = BookRepository(
                context, db, db.bookDao(), db.chapterDao(), BookParserRegistry(emptyList()),
            )
            val dao = db.bookmarkDao()
            db.bookDao().upsert(book)
            dao.insert(page)
            books.removeFromShelf(listOf(book.id))
            assertEquals(listOf(page), dao.observeByBook(book.id).first())
            books.deleteBook(book.id)
            assertTrue(dao.observeByBook(book.id).first().isEmpty())
        } finally {
            db.close()
        }
    }
}
