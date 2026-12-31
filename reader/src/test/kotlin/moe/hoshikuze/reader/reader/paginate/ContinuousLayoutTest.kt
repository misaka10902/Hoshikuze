package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class ContinuousLayoutTest {
    private fun spec(viewportH: Int) = LayoutSpec(
        viewportWidthPx = 300,
        viewportHeightPx = viewportH,
        marginLeftPx = 0f, marginTopPx = 0f, marginRightPx = 0f, marginBottomPx = 0f,
        headerHeightPx = 0f, footerHeightPx = 0f,
        fontSizePx = 20f,
        lineHeightPx = 40f,
        paragraphSpacingPx = 10f,
        titleFontScale = 1f,
        firstLineIndentEm = 0f,
    )
    private val paginator = Paginator(FakeTextMeasureFacade())
    @Test
    fun `无限高视口把整章排成一页`() {
        val content = ChapterContent(
            (1..12).map { ContentElement.Paragraph("字".repeat(60)) },
        )
        val paged = paginator.paginate(0, "第一章", content, spec(400))
        assertTrue(paged.chapter.pages.size > 1, "常规视口应该分成多页")
        val tall = paginator.paginate(0, "第一章", content, spec(2_000_000))
        assertEquals(1, tall.chapter.pages.size, "无限高视口应该只有一页")
        val items = tall.chapter.pages[0].items.filterIsInstance<PageItem.TextSlice>()
        assertEquals(13, items.size)
        assertEquals((0..12).toList(), items.map { it.elementIndex })
    }
    @Test
    fun `元素的 y 偏移单调递增，且段间距被算进去`() {
        val content = ChapterContent(listOf(
            ContentElement.Paragraph("字".repeat(15)),
            ContentElement.Paragraph("字".repeat(15)),
        ))
        val page = paginator.paginate(0, "", content, spec(2_000_000)).chapter.pages[0]
        val items = page.items.filterIsInstance<PageItem.TextSlice>()
        assertEquals(2, items.size, "标题为空时不占元素")
        val gap = items[1].yTopInPage - (items[0].yTopInPage + items[0].height)
        assertEquals(10f, gap, "两段之间应该正好是一个段间距")
    }
}
