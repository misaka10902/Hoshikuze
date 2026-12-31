package moe.hoshikuze.reader.ui.stats
import moe.hoshikuze.reader.data.comic.ComicShelfItem
import moe.hoshikuze.reader.data.db.entity.StatsBook
import kotlin.test.Test
import kotlin.test.assertEquals
class TopBooksTest {
    @Test fun `hidden and missing books do not consume top five or reduce total reading time`() {
        val summary = ReadingSummary(totalMillis = 999999, topBooks = (0..12).map { "b$it" to (10000L - it) })
        val books = (0..12).filter { it != 2 }.map { StatsBook("b$it", "书$it", "作者", it < 5) }
        assertEquals(listOf("书5", "书6", "书7", "书8", "书9"), topBooks(summary, books, emptyList(), emptyList()).map { it.title })
        assertEquals(999999L, summary.totalMillis)
        assertEquals(10000L - 5, topBooks(summary, books, emptyList(), emptyList()).first().millis)
        assertEquals(listOf("书6", "书7", "书8", "书9", "书10"), topBooks(summary, books.map {
            if (it.id == "b5") it.copy(hidden = true) else it
        }, emptyList(), emptyList()).map { it.title })
    }
    @Test fun `online comics are ranked with cover`() {
        val summary = ReadingSummary(topBooks = listOf("c1" to 300_000L, "b1" to 200_000L))
        val books = listOf(StatsBook("b1", "本地书", "本地作者", false, "/cover.png"))
        val shelf = listOf(ComicShelfItem("c1", "在线漫画", "在线作者", "https://cover"))
        val ranked = topBooks(summary, books, shelf, emptyList())
        assertEquals(listOf("在线漫画" to 300_000L, "本地书" to 200_000L), ranked.map { it.title to it.millis })
        assertEquals("https://cover", ranked.first().coverModel)
        assertEquals("/cover.png", ranked[1].coverModel)
    }
}
