package moe.hoshikuze.reader.reader.render
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.reader.paginate.FakeTextMeasureFacade
import moe.hoshikuze.reader.reader.paginate.LayoutSpec
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.Paginator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
class TextSelectionTest {
    private fun spec(viewportH: Int = 400) = LayoutSpec(
        viewportWidthPx = 300,
        viewportHeightPx = viewportH,
        marginLeftPx = 0f, marginTopPx = 0f, marginRightPx = 0f, marginBottomPx = 0f,
        headerHeightPx = 0f, footerHeightPx = 0f,
        fontSizePx = 20f,
        lineHeightPx = 40f,
        paragraphSpacingPx = 0f,
        titleFontScale = 1f,
        firstLineIndentEm = 0f,
    )
    private val paginator = Paginator(FakeTextMeasureFacade())
    private fun page(text: String, pageIndex: Int = 0, viewportH: Int = 400): RenderablePage {
        val result = paginator.paginate(
            0, "", ChapterContent(listOf(ContentElement.Paragraph(text))), spec(viewportH),
        )
        return RenderablePage(
            spec = result.chapter.pages[pageIndex],
            measured = result.measured,
        )
    }
    @Test
    fun `长按空白处选不中任何东西`() {
        assertNull(page("abc def").selectWordAt(10f, 300f, spec()))
    }
    @Test
    fun `长按选中触点所在的词`() {
        val sel = assertNotNull(page("hello world").selectWordAt(30f, 10f, spec()))
        assertEquals("hello", sel.text)
        assertEquals(1, sel.elementIndex)
    }
    @Test
    fun `触点在第二个词上就选第二个词`() {
        val sel = assertNotNull(page("hello world").selectWordAt(75f, 10f, spec()))
        assertEquals("world", sel.text)
    }
    @Test
    fun `跨页段落的第二页命中的是本页的行，不是段首`() {
        val text = "字".repeat(300)
        val p = page(text, pageIndex = 1)
        val slice = p.spec.items.filterIsInstance<PageItem.TextSlice>().single()
        assertTrue(slice.lineRange.first >= 10, "第二页应从第 11 行起，实际 ${slice.lineRange}")
        val para = assertNotNull(p.measured[slice.elementIndex])
        val expected = para.lineStartOffset(slice.lineRange.first)
        val (element, offset) = assertNotNull(p.offsetAt(0f, 1f, spec()))
        assertEquals(slice.elementIndex, element)
        assertEquals(
            expected, offset,
            "在第二页顶部长按，命中的却是段落第 $offset 个字（应为 $expected）—— 坐标换算漏了跨页偏移",
        )
    }
    @Test
    fun `拖动扩展选区，锚点词始终包含在内`() {
        val p = page("hello world again", viewportH = 400)
        val anchor = assertNotNull(p.selectWordAt(30f, 10f, spec()))
        assertEquals("hello", anchor.text)
        val extended = p.extendSelection(anchor, 75f, 10f, spec())
        assertTrue(extended.text.startsWith("hello"), "锚点词被拖丢了: ${extended.text}")
        assertTrue(extended.text.length > anchor.text.length)
    }
    @Test
    fun `往回拖也从锚点词往前扩，而不是把选区翻过来`() {
        val p = page("hello world again")
        val anchor = assertNotNull(p.selectWordAt(75f, 10f, spec()))
        val extended = p.extendSelection(anchor, 0f, 10f, spec())
        assertEquals(0, extended.start)
        assertTrue(extended.text.endsWith("world"), "选区应从段首延伸到锚点词末尾: ${extended.text}")
    }
    @Test
    fun `分别向内拖两个端点可把整句缩到一个词`() {
        val p = page("前文，词汇仍在。")
        val initial = assertNotNull(p.selectWordAt(70f, 10f, spec()))
        assertEquals("前文，词汇仍在。", initial.text)
        val startMoved = p.moveSelectionEnd(initial, SelectionEnd.START, 60f, 10f, spec())
        assertEquals("词汇仍在。", startMoved.text)
        val word = p.moveSelectionEnd(startMoved, SelectionEnd.END, 100f, 10f, spec())
        assertEquals("词汇", word.text)
        assertEquals(3, word.start)
        assertEquals(5, word.end)
    }
    @Test
    fun `手柄经过表情时保留完整字符并且不能把选区拖空`() {
        val p = page("甲😀乙")
        val initial = assertNotNull(p.selectWordAt(30f, 10f, spec()))
        val startMoved = p.moveSelectionEnd(initial, SelectionEnd.START, 40f, 10f, spec())
        val emoji = p.moveSelectionEnd(startMoved, SelectionEnd.END, 0f, 10f, spec())
        assertEquals("😀", emoji.text)
        assertEquals(emoji, p.moveSelectionEnd(emoji, SelectionEnd.START, 200f, 10f, spec()))
    }
    @Test
    fun `读屏可独立调整端点并保留完整字符`() {
        val p = page("甲😀乙")
        val all = TextSelection(1, 0, 4, "甲😀乙")
        val startMoved = p.stepSelectionEnd(all, SelectionEnd.START, forward = true)
        val emoji = p.stepSelectionEnd(startMoved, SelectionEnd.END, forward = false)
        assertEquals("😀乙", startMoved.text)
        assertEquals(TextSelection(1, 1, 3, "😀"), emoji)
        assertEquals(emoji, p.stepSelectionEnd(emoji, SelectionEnd.START, forward = true))
        assertEquals(emoji, p.stepSelectionEnd(emoji, SelectionEnd.END, forward = false))
        assertEquals(startMoved, p.stepSelectionEnd(emoji, SelectionEnd.END, forward = true))
    }
    @Test
    fun `跨页长段落的选区限制在可见页内`() {
        val p = page("字".repeat(300), pageIndex = 1)
        val selected = assertNotNull(p.selectWordAt(20f, 5f, spec()))
        assertEquals(150, selected.start)
        assertEquals(300, selected.end)
        assertEquals(selected, p.moveSelectionEnd(selected, SelectionEnd.START, 0f, -100f, spec()))
        assertEquals(selected, p.stepSelectionEnd(selected, SelectionEnd.START, forward = false))
        assertEquals(selected, p.stepSelectionEnd(selected, SelectionEnd.END, forward = true))
    }
    private fun twoParagraphs(): RenderablePage {
        val result = paginator.paginate(
            0, "",
            ChapterContent(listOf(ContentElement.Paragraph("hello world"), ContentElement.Paragraph("second para"))),
            spec(),
        )
        return RenderablePage(spec = result.chapter.pages[0], measured = result.measured)
    }
    @Test
    fun `往下拖过段尾接着选下一段，复制出来两段之间是换行`() {
        val p = twoParagraphs()
        val anchor = assertNotNull(p.selectWordAt(30f, 10f, spec()))
        val sel = p.extendSelection(anchor, 35f, 50f, spec())
        assertEquals("hello world\nsec", sel.text)
        assertEquals(TextSelection(1, 0, 3, "hello world\nsec", endElementIndex = 2), sel)
        assertTrue(!sel.isSingleParagraph)
    }
    @Test
    fun `往上拖跨段时锚点词仍在选区末尾`() {
        val p = twoParagraphs()
        val anchor = assertNotNull(p.selectWordAt(75f, 50f, spec()))
        assertEquals("para", anchor.text)
        val sel = p.extendSelection(anchor, 65f, 10f, spec())
        assertEquals(TextSelection(1, 6, 11, "world\nsecond para", endElementIndex = 2), sel)
    }
    @Test
    fun `手指拖到正文下面的空白处，吸到最后一段的段尾`() {
        val p = twoParagraphs()
        val anchor = assertNotNull(p.selectWordAt(30f, 10f, spec()))
        assertEquals("hello world\nsecond para", p.extendSelection(anchor, 10f, 300f, spec()).text)
    }
    @Test
    fun `终点手柄拖回第一段就恢复成单段，压在下一段开头也不多挂一个空段`() {
        val p = twoParagraphs()
        val cross = TextSelection(1, 0, 3, "hello world\nsec", endElementIndex = 2)
        val single = TextSelection(1, 0, 11, "hello world")
        assertEquals(single, p.moveSelectionEnd(cross, SelectionEnd.END, 115f, 10f, spec()))
        val atSeam = p.moveSelectionEnd(cross, SelectionEnd.END, 0f, 50f, spec())
        assertEquals(single, atSeam)
        assertTrue(atSeam.isSingleParagraph)
    }
    @Test
    fun `起点手柄拖进下一段，选区收窄到那一段`() {
        val p = twoParagraphs()
        val cross = TextSelection(1, 6, 6, "world\nsecond", endElementIndex = 2)
        assertEquals(
            TextSelection(2, 3, 6, "ond"),
            p.moveSelectionEnd(cross, SelectionEnd.START, 35f, 50f, spec()),
        )
    }
    @Test
    fun `读屏逐字移动端点可以跨段，退回来还是原来的选区`() {
        val p = twoParagraphs()
        val world = TextSelection(1, 6, 11, "world")
        val crossEnd = p.stepSelectionEnd(world, SelectionEnd.END, forward = true)
        assertEquals(TextSelection(1, 6, 1, "world\ns", endElementIndex = 2), crossEnd)
        assertEquals(world, p.stepSelectionEnd(crossEnd, SelectionEnd.END, forward = false))
        val second = TextSelection(2, 0, 6, "second")
        val crossStart = p.stepSelectionEnd(second, SelectionEnd.START, forward = false)
        assertEquals(TextSelection(1, 10, 6, "d\nsecond", endElementIndex = 2), crossStart)
        assertEquals(second, p.stepSelectionEnd(crossStart, SelectionEnd.START, forward = true))
    }
}
