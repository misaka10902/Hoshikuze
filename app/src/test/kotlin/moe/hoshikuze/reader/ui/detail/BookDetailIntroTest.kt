package moe.hoshikuze.reader.ui.detail
import moe.hoshikuze.reader.core.util.htmlToPlainText
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
class BookDetailIntroTest {
    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `简介只在内容变化时重新解析，书籍移除时同步清空`() = runTest {
        val initial = BookEntity(
            id = "book", type = BookType.LOCAL_EPUB, title = "河岸",
            intro = "<p>简介</p>", addedAt = 1, updatedAt = 1,
        )
        val books = MutableStateFlow<BookEntity?>(initial)
        val parsed = mutableListOf<String>()
        var state: Pair<Int?, String>? = null
        books.withPlainIntro {
            parsed += it
            it.htmlToPlainText()
        }.onEach { (book, intro) -> state = book?.readChapterIndex to intro }.launchIn(backgroundScope)
        fun expect(index: Int?, text: String) {
            runCurrent()
            assertEquals(index to text, state)
        }
        expect(0, "简介")
        books.value = initial.copy(readChapterIndex = 3)
        expect(3, "简介")
        books.value = initial.copy(intro = "<b>新简介</b>")
        expect(0, "新简介")
        books.value = null
        expect(null, "")
        assertEquals(listOf("<p>简介</p>", "<b>新简介</b>"), parsed)
    }
}
