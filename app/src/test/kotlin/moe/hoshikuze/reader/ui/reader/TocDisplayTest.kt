package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.core.util.VolumeChapterTitle
import moe.hoshikuze.reader.data.prefs.BookTocRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
class TocDisplayTest {
    @Test fun `fast scroll uses book chapters even for sparse and multi anchor EPUB catalogs`() {
        val sparse = List(100) { TocItem(it * 3, "原文 $it", key = it) }
        val rows = displayToc(sparse, emptyList(), BookTocRule.ORIGINAL, reversed = true)
        assertEquals(99, tocChapterPercent(rows.first().item.index, 300))
        val sections = List(200) { TocItem(it / 2, "分节 $it", key = it) }
        assertEquals(100, tocChapterPercent(sections.last().index, 100))
        assertEquals(100, tocChapterPercent(100, 100))
        assertEquals(0, tocChapterPercent(-1, 100))
        assertEquals(0, tocChapterPercent(0, 0))
    }
    @Test fun `current chapter fits even when fewer than four rows are available`() {
        assertEquals(-144, tocScrollOffset(420, 48))
        assertEquals(-24, tocScrollOffset(96, 48))
        assertEquals(0, tocScrollOffset(48, 48))
        assertEquals(0, tocScrollOffset(-8, 48))
    }
    @Test fun `original long catalog reads only the requested rows and keeps reverse title mapping`() {
        var reads = 0
        val entries = object : AbstractList<TocItem>() {
            override val size = 10_000
            override fun get(index: Int): TocItem {
                reads++
                return TocItem(index, "章$index", key = index + 1)
            }
        }
        val titles = List(entries.size) { "第${it}章" }
        val rows = displayToc(entries, emptyList(), BookTocRule.ORIGINAL, reversed = true, titles = titles)
        assertEquals(entries.size, rows.size)
        assertEquals(0, reads)
        val first = rows.first()
        assertEquals("第9999章", first.title)
        assertEquals(10_000, first.item.key)
        assertEquals(0, rows.last().item.index)
        assertEquals(2, reads)
    }
    @Test fun `long local catalog indexes duplicate names only once across searches`() {
        val chapters = List(10_000) { TocItem(it, "章名 $it", key = it) }
        var reads = 0
        val entries = object : AbstractList<TocItem>() {
            override val size = chapters.size
            override fun get(index: Int): TocItem {
                reads++
                return chapters[index]
            }
        }
        fun search(query: String) = displayToc(entries, emptyList(), BookTocRule.ORIGINAL, query = query)
        assertEquals(0, search("无匹配").size)
        assertEquals(entries.size, reads)
        assertSame(chapters[9999], search("9999").single().item)
        assertEquals(2 * entries.size, reads)
        assertSame(chapters[8888], search("8888").single().item)
        assertEquals(3 * entries.size, reads)
    }
    @Test fun `selection keeps the first tied anchor and the raw index when the list is reversed`() {
        val entries = listOf(
            TocItem(4, "章首", key = 30),
            TocItem(4, "甲", anchor = "a", key = 40),
            TocItem(4, "重复甲", anchor = "a", key = 50),
            TocItem(4, "乙", anchor = "b", key = 60),
            TocItem(5, "下一章", anchor = "a", key = 70),
        )
        val position = TocReadingPosition(5, mapOf("a" to 3, "b" to 3), jumpedAnchor = null)
        val index = currentTocIndex(entries, 4, position)
        assertEquals(1, index)
        assertEquals(index, currentTocIndex(entries, 4, position.copy(jumpedAnchor = "a")))
        assertEquals(3, currentTocIndex(entries, 4, position.copy(jumpedAnchor = "b")))
        assertEquals(0, currentTocIndex(entries, 4, position.copy(elementIndex = 0)))
        assertEquals(-1, currentTocIndex(entries, 6, position))
        val reversed = displayToc(entries, emptyList(), BookTocRule.ORIGINAL, reversed = true)
        assertSame(entries[index], reversed[entries.lastIndex - index].item)
    }
    @Test fun `grouped views keep chapter identity and reverse both levels`() {
        val toc = listOf(
            TocItem(0, "第一卷 七玄门风云 第一章 山边小村"),
            TocItem(1, "第一卷 七玄门风云 第二章 青牛镇", anchor = "town", key = 7),
            TocItem(2, "第２卷：初入江湖 · 第3回 炼骨崖"),
        )
        val volumes = tocVolumes(toc.map(TocItem::title))
        val grouped = displayToc(toc, volumes, BookTocRule.GROUP_VOLUMES, reversed = true)
        assertEquals(listOf("第3回 炼骨崖", "第二章 青牛镇", "第一章 山边小村"), grouped.map { it.title })
        assertEquals(listOf("第２卷：初入江湖", "第一卷 七玄门风云", null), grouped.map { it.volumeHeading })
        assertSame(toc[1], grouped[1].item)
        assertSame(toc[0], grouped[2].item)
    }
    @Test fun `search includes original title and keeps separate runs of the same volume`() {
        val toc = tocOf("第一卷 北城 第1章 茶馆", "后记", "第一卷 北城 第2章 渡口", "第二卷 南城 第3章 街巷")
        val volumes = tocVolumes(toc.map(TocItem::title))
        val grouped = displayToc(toc, volumes, BookTocRule.GROUP_VOLUMES, query = "北城")
        assertEquals(listOf("第一卷 北城", "第一卷 北城"), grouped.map { it.volumeHeading })
        val hidden = displayToc(toc, volumes, BookTocRule.HIDE_VOLUME, query = "北城")
        assertEquals(listOf("第1章 茶馆", "第2章 渡口"), hidden.map { it.title })
        assertEquals(listOf(null, null), hidden.map { it.volumeHeading })
        assertEquals(listOf("第2章 渡口"), displayToc(toc, volumes, BookTocRule.HIDE_VOLUME, query = "渡口").map { it.title })
    }
    @Test fun `search shows a repeated EPUB anchor once and keeps the original catalog`() {
        val first = TocItem(3, "家宴", anchor = "dinner", key = 10)
        val duplicate = first.copy(key = 11)
        val toc = listOf(first, duplicate)
        val matches = displayToc(toc, emptyList(), BookTocRule.ORIGINAL, query = "家宴")
        assertSame(first, matches.single().item)
        assertEquals(toc, displayToc(toc, emptyList(), BookTocRule.ORIGINAL).map { it.item })
    }
    @Test fun `search keeps identical titles for distinct chapters or anchors`() {
        val first = TocItem(3, "家宴", key = 10)
        val duplicate = first.copy(key = 11)
        val section = first.copy(anchor = "dinner", key = 12)
        val nextChapter = section.copy(index = 4, key = 13)
        val toc = listOf(first, duplicate, section, nextChapter)
        val matches = displayToc(toc, emptyList(), BookTocRule.ORIGINAL, query = "家宴")
        assertEquals(listOf(first, section, nextChapter), matches.map { it.item })
    }
    @Test fun `current chapter wins when a repeated EPUB anchor is matched in reverse`() {
        val first = TocItem(3, "家宴", anchor = "dinner", key = 10)
        val duplicate = first.copy(key = 11)
        val toc = listOf(first, duplicate)
        val matches = displayToc(toc, emptyList(), BookTocRule.ORIGINAL, reversed = true, query = "家宴")
        val current = displayToc(toc, emptyList(), BookTocRule.ORIGINAL, reversed = true, query = "家宴", currentKey = first.key)
        assertSame(duplicate, matches.single().item)
        assertSame(first, current.single().item)
    }
    @Test fun `skipping a repeated target keeps the next matching volume heading`() {
        val first = TocItem(3, "第一卷 北城 第1章 家宴", key = 10)
        val duplicate = first.copy(title = "第二卷 南城 第1章 家宴", key = 11)
        val nextChapter = TocItem(4, "第二卷 南城 第2章 家宴", key = 12)
        val toc = listOf(first, duplicate, nextChapter)
        val volumes = tocVolumes(toc.map(TocItem::title))
        val matches = displayToc(toc, volumes, BookTocRule.GROUP_VOLUMES, query = "家宴")
        assertEquals(listOf(first, nextChapter), matches.map { it.item })
        assertEquals(listOf("第一卷 北城", "第二卷 南城"), matches.map { it.volumeHeading })
    }
    @Test fun `ambiguous titles and structured editions keep original text`() {
        val toc = tocOf("楔子", "第一卷 番外", "第一卷 卷名 第一章 原文提到 第二章", "第一卷 章名第一章 看不清分界")
        val volumes = tocVolumes(toc.map(TocItem::title))
        val grouped = displayToc(toc, volumes, BookTocRule.GROUP_VOLUMES)
        assertEquals(toc.map { it.title }, grouped.map { it.title })
        grouped.forEach { assertNull(it.volumeHeading) }
        val nested = TocItem(0, "第一卷第一章 渡船靠岸", anchor = "begin", depth = 1)
        val unchanged = displayToc(listOf(nested), emptyList(), BookTocRule.GROUP_VOLUMES).single()
        assertSame(nested, unchanged.item)
        assertEquals(nested.title, unchanged.title)
        assertNull(unchanged.volumeHeading)
    }
    private fun tocOf(vararg titles: String) = titles.mapIndexed { index, title -> TocItem(index, title) }
    @Test fun `simplified titles drive search and preview while navigation retains the original entry`() {
        val chapter = TocItem(4, "第一卷 風雲 第三章 燈臺", anchor = "燈臺", depth = 1, key = 16)
        val toc = listOf(chapter)
        val titles = listOf("第一卷 风云 第三章 灯台")
        val plain = displayToc(toc, emptyList(), BookTocRule.ORIGINAL, query = "灯台", titles = titles).single()
        assertEquals(titles.single(), plain.title)
        assertSame(chapter, plain.item)
        assertEquals(chapter.title, displayToc(toc, emptyList(), BookTocRule.ORIGINAL).single().title)
        val volumes = tocVolumes(titles)
        val grouped = displayToc(toc, volumes, BookTocRule.GROUP_VOLUMES, query = "风云", titles = titles)
        assertEquals("第一卷 风云", grouped.single().volumeHeading)
        assertEquals("第三章 灯台", grouped.single().title)
    }
    @Test fun `search matches the literal and simplified query against visible chapter titles`() {
        val toc = tocOf("第一章 著作", "第二章 看著", "第三章 尾聲")
        val titles = listOf("第一章 著作", "第二章 看着", "第三章 尾声")
        val matches = displayToc(
            toc, emptyList(), BookTocRule.ORIGINAL, query = "著", titles = titles, simplifiedQuery = "着",
        )
        assertEquals(titles.take(2), matches.map { it.title })
    }
    @Test fun `traditional and simplified volume titles split at the same chapter ordinal`() {
        val original = "第一卷 風雨 第一節 起點"
        val simplified = "第一卷 风雨 第一节 起点"
        val toc = tocOf(original)
        for ((fullTitle, shortTitle) in listOf(original to "第一節 起點", simplified to "第一节 起点")) {
            val titles = listOf(fullTitle)
            assertEquals(shortTitle, VolumeChapterTitle.parse(fullTitle)?.chapter)
            assertEquals(shortTitle, displayToc(toc, tocVolumes(titles), BookTocRule.HIDE_VOLUME, titles = titles).single().title)
        }
    }
}
