package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.textOrNull
import moe.hoshikuze.reader.core.parser.epub.EpubParser
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempFile
import org.junit.Assert.assertEquals
import org.junit.Test
class ReaderBookFormatOffsetsTest {
    @Test
    fun `ruby positions return to base characters and the following paragraph still round trips`() {
        val title = "第一章"
        val sentence = "<ruby>春<rt>chūn</rt></ruby><ruby>𠀀<rt>xī</rt></ruby>"
        val content = epubChapter(title, "<h2>$sentence</h2><p>${sentence.repeat(160)}</p><p>译文</p>")
        val offsets = bookFormatOffsets(title, content)
        val plain = "春𠀀"
        val legacy = "春chūn𠀀xī"
        assertEquals(plain.repeat(161) + "译文", content.elements.joinToString("") { it.textOrNull.orEmpty() })
        repeat(161) { index ->
            val old = title.length + index * legacy.length
            val now = title.length + index * plain.length
            assertEquals(now, offsets.toDisplay(old + 2))
            assertEquals(now + 1, offsets.toDisplay(old + legacy.lastIndex))
            assertEquals(old, offsets.toOriginal(now))
            assertEquals(old + 5, offsets.toOriginal(now + 1))
        }
        val end = title.length + 161 * legacy.length
        assertEquals(title.length + 161 * plain.length, offsets.toDisplay(end))
        assertEquals(end + 2, offsets.toOriginal(offsets.toDisplay(end + 2)))
        assertEquals(Int.MAX_VALUE, offsets.toOriginal(Int.MAX_VALUE))
    }
    @Test
    fun `numbered short code lines keep their legacy offsets`() {
        val title = "示例"
        assertShortCodeOffsets(title, numberedChapter(title), "pass", 100)
    }
    @Test
    fun `adjacent short table captions do not absorb saved positions in cells`() {
        val title = "示例"
        val chapter = epubChapter(title, """
            <table><caption>表一</caption><tr><td>东南</td><td>西北</td></tr></table>
            <table><caption>表二</caption><tr><td>上下</td><td>左右</td></tr></table>
        """.trimIndent())
        val original = "东南西北上下左右"
        val display = "表一东南西北表二上下左右"
        val offsets = bookFormatOffsets(title, chapter)
        assertEquals(original, checkNotNull(chapter.legacyElements).joinToString("") { it.textOrNull.orEmpty() })
        assertEquals(display, chapter.elements.joinToString("") { it.textOrNull.orEmpty() })
        for ((index, char) in original.withIndex()) {
            val saved = title.length + index
            val rendered = title.length + display.indexOf(char)
            assertEquals(char.toString(), rendered, offsets.toDisplay(saved))
            assertEquals(char.toString(), saved, offsets.toOriginal(rendered))
        }
    }
    @Test
    fun `an added caption and simplified characters still resolve saved reading offsets`() {
        val title = "𠮷章"
        val caption = "表一．运行结果"
        val cell = "測試𠮷\n轉換結果很長"
        val ending = "下一節的正文用來校對位置。"
        val content = ChapterContent(
            listOf(ContentElement.Paragraph(caption), ContentElement.TableCell(cell, 0, 1), ContentElement.Paragraph(ending)),
            legacyElements = listOf(ContentElement.Paragraph("測試𠮷"), ContentElement.Paragraph("轉換結果很長"), ContentElement.Paragraph(ending)),
        )
        val text = simplifyReaderChapter(title, content, {
            it.replace("𠮷", "吉").replace("測試", "测试").replace("轉換", "转换").replace("節", "节")
        })
        val legacy = title + "測試𠮷轉換結果很長" + ending
        val expected = text.title + caption + "测试吉\n转换結果很長" + ending.replace("節", "节")
        val match = readerTextMatches(text.content, 0, text.title, "转换", limit = 1).single()
        assertEquals(expected.indexOf("测试"), text.offsets.toDisplay(legacy.indexOf("測試")))
        assertEquals(expected.indexOf("转换"), text.offsets.toDisplay(legacy.indexOf("轉換")))
        assertEquals(legacy.indexOf("轉換"), text.offsets.toOriginal(match.position.charOffset))
    }
    private fun numberedChapter(title: String): ChapterContent {
        val numbered = (1..100).joinToString("\n") { """<span class="lineno">$it</span>pass""" }
        return epubChapter(title, "<p>前文</p><pre><code>$numbered</code></pre><p>回到正文。</p>")
    }
    private fun epubChapter(title: String, body: String): ChapterContent {
        val input = createTempFile(suffix = ".epub").toFile()
        return try {
            val entries = mapOf(
                "mimetype" to "application/epub+zip",
                "META-INF/container.xml" to """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles><rootfile full-path="book.opf"/></rootfiles></container>""",
                "book.opf" to """<package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>$title</dc:title></metadata>
                    <manifest><item id="ch" href="chapter.xhtml" media-type="application/xhtml+xml"/></manifest>
                    <spine><itemref idref="ch"/></spine></package>""",
                "chapter.xhtml" to "<html><body>$body</body></html>",
            )
            ZipOutputStream(input.outputStream()).use { zip ->
                for ((name, text) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(text.toByteArray())
                    zip.closeEntry()
                }
            }
            EpubParser().open(input).use { it.loadChapter(0) }
        } finally {
            input.delete()
        }
    }
    private fun assertShortCodeOffsets(title: String, chapter: ChapterContent, token: String, numberedLines: Int) {
        val original = title + checkNotNull(chapter.legacyElements).joinToString("") { it.textOrNull.orEmpty() }
        val display = title + chapter.elements.joinToString("") { it.textOrNull.orEmpty() }
        val legacyLines = Regex("""(\d*)$token""").findAll(original).toList()
        val displayLines = Regex(token).findAll(display).toList()
        assertEquals(100, legacyLines.size)
        assertEquals(100, displayLines.size)
        assertEquals(numberedLines, legacyLines.count { it.groupValues[1].isNotEmpty() })
        val offsets = bookFormatOffsets(title, chapter)
        for ((index, legacyLine) in legacyLines.withIndex()) {
            val saved = legacyLine.range.first + legacyLine.groupValues[1].length + 1
            val rendered = displayLines[index].range.first + 1
            assertEquals("line ${index + 1} ($token)", rendered, offsets.toDisplay(saved))
            assertEquals("line ${index + 1} ($token)", saved, offsets.toOriginal(rendered))
        }
        assertEquals(display.indexOf("回到正文"), offsets.toDisplay(original.indexOf("回到正文")))
        assertEquals(original.indexOf("回到正文"), offsets.toOriginal(display.indexOf("回到正文")))
    }
}
