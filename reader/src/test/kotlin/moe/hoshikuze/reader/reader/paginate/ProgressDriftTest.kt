package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class ProgressDriftTest {
    private fun spec(viewportH: Int) = LayoutSpec(
        viewportWidthPx = 300, viewportHeightPx = viewportH,
        marginLeftPx = 0f, marginTopPx = 0f, marginRightPx = 0f, marginBottomPx = 0f,
        headerHeightPx = 0f, footerHeightPx = 0f,
        fontSizePx = 20f, lineHeightPx = 40f, paragraphSpacingPx = 10f,
        titleFontScale = 1f, firstLineIndentEm = 0f,
    )
    private val content = ChapterContent((1..8).map { ContentElement.Paragraph("字".repeat(120)) })
    private fun chapter(viewportH: Int) = Paginator(FakeTextMeasureFacade())
        .paginate(0, "第一章 陨落的天才", content, spec(viewportH)).chapter
    @Test
    fun `同一套分页下，存进去哪一页就读回哪一页`() {
        val ch = chapter(400)
        ch.pages.forEachIndexed { i, p ->
            assertEquals(i, ch.pageIndexFor(p.startCharOffset))
        }
    }
    @Test
    fun `换了视口再吸附到页首，进度会往前退 —— 所以定位时必须保留原始偏移`() {
        val tall = chapter(440)
        val short = chapter(400)
        val target = tall.pages[2].startCharOffset
        val iShort = short.pageIndexFor(target)
        assertTrue(target >= short.pages[iShort].startCharOffset)
        val snapped = short.pages[iShort].startCharOffset
        assertTrue(snapped < target, "本例中吸附确实会让偏移往前退，否则这个测试没意义")
        assertEquals(
            1, tall.pageIndexFor(snapped),
            "吸附后重新定位应当退回第 2 页（这正是那个 bug）",
        )
        assertEquals(2, tall.pageIndexFor(target))
    }
}
