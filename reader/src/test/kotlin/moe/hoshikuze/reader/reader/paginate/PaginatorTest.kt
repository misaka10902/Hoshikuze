package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.FootnoteBody
import moe.hoshikuze.reader.core.model.FootnoteRef
import moe.hoshikuze.reader.reader.flip.scrollPageHeight
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.reader.render.extendSelection
import moe.hoshikuze.reader.reader.render.offsetAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class PaginatorTest {
    private fun spec(
        viewportH: Int = 400,
        paragraphSpacing: Float = 0f,
    ) = LayoutSpec(
        viewportWidthPx = 300,
        viewportHeightPx = viewportH,
        marginLeftPx = 0f, marginTopPx = 0f, marginRightPx = 0f, marginBottomPx = 0f,
        headerHeightPx = 0f, footerHeightPx = 0f,
        fontSizePx = 20f,
        lineHeightPx = 40f,
        paragraphSpacingPx = paragraphSpacing,
        titleFontScale = 1f,
        firstLineIndentEm = 0f,
    )
    private val paginator = Paginator(FakeTextMeasureFacade())
    private fun cjk(n: Int) = "字".repeat(n)
    @Test
    fun `early and complete pagination carry only their own footnotes through repagination`() {
        fun chapter(note: String): ChapterContent = ChapterContent(
            listOf(ContentElement.Paragraph(cjk(400), footnotes = listOf(FootnoteRef(1, 2, "n")))),
            footnotes = mapOf("n" to FootnoteBody(paragraphs = listOf(note))),
        )
        val first = chapter("初次排版")
        var preview: Paginator.Result? = null
        val result = paginator.paginate(0, "", first, spec(), onPartial = { preview = it })
        assertEquals(first.footnotes, checkNotNull(preview).footnotes)
        assertEquals(first.footnotes, result.footnotes)
        val neighbor = paginator.paginate(1, "", chapter("下一章"), spec())
        assertEquals(listOf("下一章"), neighbor.footnotes.getValue("n").paragraphs)
        val reloaded = paginator.paginate(0, "", chapter("回翻重排"), spec())
        assertEquals(listOf("回翻重排"), reloaded.footnotes.getValue("n").paragraphs)
        assertEquals(first.footnotes, result.footnotes)
        assertTrue(paginator.paginate(0, "", ChapterContent(first.elements), spec()).footnotes.isEmpty())
    }
    @Test
    fun `anchors within a long paragraph use the page containing their character`() {
        val content = ChapterContent(
            elements = listOf(ContentElement.Paragraph(cjk(350))),
            anchors = mapOf("top" to 0, "boundary" to 0, "end" to 0),
            anchorOffsets = mapOf("boundary" to 150, "end" to 345),
        )
        val chapter = paginator.paginate(0, "", content, spec()).chapter
        assertEquals(0, chapter.pageIndexForAnchor("top"))
        assertEquals(1, chapter.pageIndexForAnchor("boundary"))
        assertEquals(2, chapter.pageIndexForAnchor("end"))
    }
    @Test
    fun `table row stays together and hit testing finds the right column`() {
        val rows = listOf(
            ContentElement.TableCell("规则", 0, 3, isHeader = true),
            ContentElement.TableCell("egg", 1, 3, isHeader = true),
            ContentElement.TableCell("Go", 2, 3, isHeader = true),
            ContentElement.TableCell("遮蔽", 0, 3),
            ContentElement.TableCell("禁止\n(E106)", 1, 3),
            ContentElement.TableCell("允许", 2, 3),
        )
        val layout = spec(viewportH = 100)
        val result = paginator.paginate(0, "", ChapterContent(rows, mapOf("error" to 4)), layout)
        val pages = result.chapter.pages
        assertEquals(2, pages.size)
        assertEquals(1, result.chapter.pageIndexForAnchor("error"))
        assertEquals(pages[0].endCharOffset, pages[1].startCharOffset)
        val page = RenderablePage(pages[1], result.measured)
        val cells = page.spec.items.filterIsInstance<PageItem.TextSlice>()
        assertEquals(listOf(4, 5, 6), cells.map { it.elementIndex })
        assertEquals(listOf(0f, 100f, 200f), cells.map { it.tableCell?.left })
        assertEquals(1, cells.map { it.yTopInPage }.distinct().size)
        assertEquals(2, result.measured.getValue(5).lineCount)
        assertEquals(5 to 0, page.offsetAt(cells[1].textLeft, 15f, layout))
        assertEquals(cells[1].tableCell?.height, scrollPageHeight(page))
    }
    @Test
    fun `dragging through a short cell stays in that column and adjacent tables have spacing`() {
        val rows = listOf(
            ContentElement.TableCell("甲\n乙\n丙", 0, 2, startsTable = true),
            ContentElement.TableCell("结果", 1, 2),
            ContentElement.TableCell("标题", 0, 2, isHeader = true, startsTable = true),
            ContentElement.TableCell("说明", 1, 2, isHeader = true),
        )
        val layout = spec(paragraphSpacing = 12f)
        val result = paginator.paginate(0, "", ChapterContent(rows), layout)
        val page = RenderablePage(result.chapter.pages.single(), result.measured)
        val cells = page.spec.items.filterIsInstance<PageItem.TextSlice>()
        val firstBox = checkNotNull(cells.first().tableCell)
        assertEquals(firstBox.height + 12f, cells[2].yTopInPage - firstBox.padding, 0.01f)
        val selection = page.extendSelection(TextSelection(1, 0, 1, "甲"), 153f, 90f, layout)
        assertEquals(2, selection.endElementIndex)
        assertEquals("甲\n乙\n丙\n结果", selection.text)
    }
    @Test
    fun `an oversize table row keeps all its text and anchors in fallback pagination`() {
        val longCell = cjk(255)
        val rows = listOf(
            ContentElement.TableCell(longCell, 0, 2, startsTable = true),
            ContentElement.TableCell("结尾", 1, 2),
        )
        val content = ChapterContent(rows, anchors = mapOf("ending" to 1))
        val result = paginator.paginate(0, "", content, spec(viewportH = 90))
        val pages = result.chapter.pages
        assertTrue(pages.size > 1)
        assertTrue(pages.flatMap { it.items }.filterIsInstance<PageItem.TextSlice>().all { it.tableCell == null })
        assertTrue(pages.zipWithNext().all { (prev, next) -> prev.endCharOffset == next.startCharOffset })
        assertEquals(pages.lastIndex, result.chapter.pageIndexForAnchor("ending"))
        assertEquals(longCell.length, result.chapter.anchorOffsets.getValue("ending"))
        assertEquals(longCell.length + 2, result.chapter.totalChars)
    }
    @Test
    fun `code wraps across pages with its line breaks and indentation intact`() {
        val code = "fn main() {\n    const x = 1\n\n}"
        val result = paginator.paginate(0, "", ChapterContent(listOf(ContentElement.Code(code))), spec(viewportH = 90))
        assertEquals(code, result.measured.getValue(1).text)
        val pages = result.chapter.pages
        assertEquals(listOf(0..1, 2..3), pages.map { (it.items.single() as PageItem.TextSlice).lineRange })
        assertEquals(code.indexOf("\n\n") + 1, pages[1].startCharOffset)
        assertEquals(code.length, result.chapter.totalChars)
    }
    @Test
    fun `single short paragraph fits one page`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(30))))
        val result = paginator.paginate(0, "", content, spec())
        assertEquals(1, result.chapter.pages.size)
        val slice = result.chapter.pages[0].items.single() as PageItem.TextSlice
        assertEquals(0..1, slice.lineRange)
    }
    @Test
    fun `long paragraph splits across pages at line boundary`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(300))))
        val result = paginator.paginate(0, "", content, spec())
        assertEquals(2, result.chapter.pages.size)
        val p0 = result.chapter.pages[0].items.single() as PageItem.TextSlice
        val p1 = result.chapter.pages[1].items.single() as PageItem.TextSlice
        assertEquals(0..9, p0.lineRange)
        assertEquals(10..19, p1.lineRange)
        assertEquals(result.chapter.pages[0].endCharOffset, result.chapter.pages[1].startCharOffset)
    }
    @Test
    fun `title occupies first page with body`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(15))))
        val result = paginator.paginate(0, "第一章 测试", content, spec())
        val items = result.chapter.pages[0].items
        assertEquals(2, items.size)
        assertTrue((items[0] as PageItem.TextSlice).isTitle)
        assertTrue(!(items[1] as PageItem.TextSlice).isTitle)
    }
    @Test
    fun `shortened chapter title keeps original reading and anchor offsets`() {
        val title = "第一卷 ${cjk(70)} 第一章 渡船靠岸"
        val displayTitle = "第一章 渡船靠岸"
        val body = cjk(150)
        val content = ChapterContent(listOf(ContentElement.Paragraph(body)), anchors = mapOf("body" to 0))
        val full = paginator.paginate(0, title, content, spec(viewportH = 160))
        val short = paginator.paginate(0, title, content, spec(viewportH = 160), displayTitle = displayTitle)
        assertEquals(displayTitle, short.chapter.title)
        assertTrue(short.chapter.pages.size < full.chapter.pages.size)
        assertEquals(full.chapter.totalChars, short.chapter.totalChars)
        assertEquals(title.length, short.elementOffsets[1])
        assertEquals(full.chapter.anchorOffsets, short.chapter.anchorOffsets)
        assertEquals(0, short.chapter.pages.first().startCharOffset)
        val savedOffset = title.length + 80
        val restored = short.chapter.pages[short.chapter.pageIndexFor(savedOffset)]
        assertTrue(savedOffset in restored.startCharOffset until restored.endCharOffset)
    }
    @Test
    fun `标题上间距在章首页生效并挤占正文行数`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(150))))
        val result = paginator.paginate(0, "第一章", content, spec().copy(titleTopSpacingPx = 80f))
        val items = result.chapter.pages[0].items
        val title = items[0] as PageItem.TextSlice
        val body = items[1] as PageItem.TextSlice
        assertEquals(80f, title.yTopInPage)
        assertEquals(0..6, body.lineRange)
        assertEquals(2, result.chapter.pages.size)
    }
    @Test
    fun `heading keeps with next - pushed when fewer than two body lines fit below it`() {
        val content = ChapterContent(
            listOf(
                ContentElement.Paragraph(cjk(120)),
                ContentElement.Heading(level = 2, text = "第二节"),
                ContentElement.Paragraph(cjk(30)),
            )
        )
        val result = paginator.paginate(0, "", content, spec())
        assertEquals(2, result.chapter.pages.size)
        val p1 = result.chapter.pages[1].items
        assertTrue((p1[0] as PageItem.TextSlice).isTitle, "标题应开在第二页页首")
        assertTrue(!(p1[1] as PageItem.TextSlice).isTitle, "正文紧随其后")
        assertEquals(0f, (p1[0] as PageItem.TextSlice).yTopInPage)
    }
    @Test
    fun `heading stays when two body lines fit below it`() {
        val content = ChapterContent(
            listOf(
                ContentElement.Paragraph(cjk(75)),
                ContentElement.Heading(level = 2, text = "第二节"),
                ContentElement.Paragraph(cjk(30)),
            )
        )
        val result = paginator.paginate(0, "", content, spec())
        assertEquals(1, result.chapter.pages.size)
    }
    @Test
    fun `image never splits - pushed to next page`() {
        val content = ChapterContent(
            listOf(
                ContentElement.Paragraph(cjk(135)),
                ContentElement.Image("img:1"),
            )
        )
        val result = paginator.paginate(
            0, "", content, spec().copy(showImages = true),
            images = { ImageInfo.Sized(600, 450) },
        )
        assertEquals(2, result.chapter.pages.size)
        assertTrue(result.chapter.pages[1].items.single() is PageItem.ImageBox)
    }
    @Test
    fun `pageIndexFor locates by char offset after repagination`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(300))))
        val small = paginator.paginate(0, "", content, spec()).chapter
        val big = paginator.paginate(0, "", content, spec(viewportH = 200)).chapter
        val offset = small.pages[1].startCharOffset
        val pageInBig = big.pageIndexFor(offset)
        assertTrue(big.pages[pageInBig].startCharOffset <= offset)
        assertTrue(offset < big.pages[pageInBig].endCharOffset)
    }
    @Test
    fun `empty chapter yields single blank page`() {
        val result = paginator.paginate(3, "", ChapterContent(emptyList()), spec())
        assertEquals(1, result.chapter.pages.size)
        assertEquals(3, result.chapter.pages[0].chapterIndex)
    }
    @Test
    fun `paragraph spacing not applied at page top`() {
        val paras = List(10) { ContentElement.Paragraph(cjk(15)) }
        val result = paginator.paginate(0, "", ChapterContent(paras), spec(paragraphSpacing = 20f))
        val firstPageFirst = result.chapter.pages[1].items.first() as PageItem.TextSlice
        assertEquals(0f, firstPageFirst.yTopInPage)
    }
    @Test
    fun `段尾断页时记下页尾段距，供滚动模式拼页补回`() {
        val paras = listOf(ContentElement.Paragraph(cjk(150)), ContentElement.Paragraph(cjk(15)))
        val result = paginator.paginate(0, "", ChapterContent(paras), spec(paragraphSpacing = 20f))
        assertEquals(2, result.chapter.pages.size)
        assertEquals(20f, result.chapter.pages[0].trailingGapPx)
        assertEquals(0f, (result.chapter.pages[1].items.first() as PageItem.TextSlice).yTopInPage)
    }
    @Test
    fun `段中断页没有页尾段距`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(300))))
        val result = paginator.paginate(0, "", content, spec(paragraphSpacing = 20f))
        assertEquals(2, result.chapter.pages.size)
        assertEquals(0f, result.chapter.pages[0].trailingGapPx)
    }
    @Test
    fun `章末一页不留页尾段距`() {
        val paras = List(3) { ContentElement.Paragraph(cjk(15)) }
        val result = paginator.paginate(0, "", ChapterContent(paras), spec(paragraphSpacing = 20f))
        assertEquals(0f, result.chapter.pages.last().trailingGapPx)
    }
    @Test
    fun `长章先回调覆盖目标偏移的页，再返回完整结果`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(300))))
        var partial: Paginator.Result? = null
        val result = paginator.paginate(
            0, "", content, spec(),
            notifyAfterChar = 0,
            onPartial = { if (partial == null) partial = it },
        )
        val first = partial
        assertTrue(first != null, "应先出第一页")
        checkNotNull(first)
        assertEquals(false, first.complete)
        assertEquals(1, first.chapter.pages.size)
        assertEquals(true, result.complete)
        assertEquals(2, result.chapter.pages.size)
    }
    @Test
    fun `目标落在跨页长段里时，中途结果定位到目标所在的那一页`() {
        val content = ChapterContent(listOf(ContentElement.Paragraph(cjk(450))))
        var partial: Paginator.Result? = null
        paginator.paginate(
            0, "", content, spec(),
            notifyAfterChar = 160,
            onPartial = { if (partial == null) partial = it },
        )
        val first = checkNotNull(partial) { "应先回调一次" }
        assertEquals(1, first.chapter.pageIndexFor(160))
    }
}
