package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.InlineImage
import moe.hoshikuze.reader.reader.measure.InlineImagePlacement
import moe.hoshikuze.reader.reader.measure.InlineImageSpan
import moe.hoshikuze.reader.reader.measure.MeasuredParagraph
import moe.hoshikuze.reader.reader.measure.ResolvedTextStyle
import moe.hoshikuze.reader.reader.measure.TextMeasureFacade
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.imageAt
import moe.hoshikuze.reader.reader.render.loneImageShift
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
class PaginatorImageTest {
    private fun spec(showImages: Boolean = true, density: Float = 1f) = LayoutSpec(
        viewportWidthPx = 300,
        viewportHeightPx = 400,
        marginLeftPx = 0f, marginTopPx = 0f, marginRightPx = 0f, marginBottomPx = 0f,
        headerHeightPx = 0f, footerHeightPx = 0f,
        fontSizePx = 20f,
        lineHeightPx = 40f,
        paragraphSpacingPx = 0f,
        titleFontScale = 1f,
        firstLineIndentEm = 0f,
        showImages = showImages,
        density = density,
    )
    private val paginator = Paginator(FakeTextMeasureFacade())
    private fun cjk(n: Int) = "字".repeat(n)
    private val pic = ContentElement.Image("https://ex.com/a.jpg")
    private fun paginate(
        content: List<ContentElement>,
        spec: LayoutSpec = spec(),
        info: (ContentElement.Image) -> ImageInfo? = { ImageInfo.Sized(600, 400) },
    ) = paginator.paginate(0, "", ChapterContent(content), spec, images = info).chapter
    @Test
    fun `开关关着不排图、也不问尺寸，偏移和只有字时一样`() {
        var asked = false
        val chapter = paginate(
            listOf(ContentElement.Paragraph(cjk(15)), pic, ContentElement.Paragraph(cjk(15))),
            spec(showImages = false),
        ) { asked = true; ImageInfo.Sized(600, 400) }
        assertFalse(asked)
        val page = chapter.pages.single()
        assertTrue(page.items.all { it is PageItem.TextSlice })
        assertEquals(30, page.endCharOffset)
        assertEquals(30, chapter.totalChars)
    }
    @Test
    fun `开没开图、收没收图，字的偏移都一样`() {
        val text = listOf(ContentElement.Paragraph(cjk(15 * 9)), ContentElement.Paragraph(cjk(15 * 12)))
        val withPic = listOf(text[0], pic, text[1])
        val old = paginate(text, spec(showImages = false))
        val off = paginate(withPic, spec(showImages = false))
        val on = paginate(withPic)
        assertEquals(old.totalChars, off.totalChars)
        assertEquals(old.totalChars, on.totalChars)
        assertEquals(old.pages.map { it.startCharOffset }, off.pages.map { it.startCharOffset })
        assertEquals(135, on.pages[1].startCharOffset)
        assertEquals(old.pages.last().endCharOffset, on.pages.last().endCharOffset)
    }
    @Test
    fun `比正文宽的图按比例缩到正文宽，排在两段之间`() {
        val page = paginate(listOf(ContentElement.Paragraph(cjk(15)), pic, ContentElement.Paragraph(cjk(15))))
            .pages.single()
        val image = page.items[1] as PageItem.ImageBox
        assertEquals(300f, image.width)
        assertEquals(200f, image.height)
        assertEquals(40f, image.top)
        assertEquals(240f, (page.items[2] as PageItem.TextSlice).yTopInPage)
    }
    @Test
    fun `小图按原图一像素 1dp 的大小居中，不放大`() {
        val image = paginate(listOf(pic), spec(density = 2f)) { ImageInfo.Sized(50, 40) }
            .pages.single().items.single() as PageItem.ImageBox
        assertEquals(100f, image.width)
        assertEquals(80f, image.height)
        assertEquals(100f, image.left)
    }
    @Test
    fun `比一个字还小的图不排`() {
        val page = paginate(listOf(ContentElement.Paragraph(cjk(15)), pic)) { ImageInfo.Sized(24, 24) }.pages.single()
        assertTrue(page.items.none { it is PageItem.ImageBox })
        assertEquals(15, page.endCharOffset)
    }
    @Test
    fun `比一屏还高的图按一屏封顶、等比缩`() {
        val image = paginate(listOf(pic)) { ImageInfo.Sized(300, 1000) }.pages.single().items.single() as PageItem.ImageBox
        assertEquals(400f, image.height)
        assertEquals(120f, image.width)
    }
    @Test
    fun `放不下的图整张挪到下一页`() {
        val chapter = paginate(listOf(ContentElement.Paragraph(cjk(15 * 8)), pic, ContentElement.Paragraph(cjk(15))))
        assertEquals(2, chapter.pages.size)
        assertTrue(chapter.pages[0].items.all { it is PageItem.TextSlice })
        val moved = chapter.pages[1].items.first() as PageItem.ImageBox
        assertEquals(0f, moved.top)
        assertEquals(chapter.pages[0].endCharOffset, chapter.pages[1].startCharOffset)
        assertEquals(120, chapter.pages[1].startCharOffset)
    }
    @Test
    fun `没取到的图排一条整宽的提示，字量好了`() {
        val result = paginator.paginate(
            0, "", ChapterContent(listOf(ContentElement.Paragraph(cjk(15)), pic)), spec(density = 2f),
            images = { ImageInfo.Failed },
        )
        val row = result.chapter.pages.single().items[1] as PageItem.ImageBox
        assertTrue(row.failed)
        assertEquals(300f, row.width)
        assertEquals(96f, row.height)
        assertEquals(IMAGE_FAILED_LABEL, assertNotNull(result.measured[row.elementIndex]).text)
    }
    @Test
    fun `在线图片失败后原位可重试，文字位置和阅读偏移保持稳定`() {
        val layout = spec()
        val result = paginator.paginate(
            0, "", ChapterContent(listOf(ContentElement.Paragraph(cjk(15)), pic, ContentElement.Paragraph(cjk(15)))),
            layout, images = { ImageInfo.Reserved(illustrationOnly = false) },
        )
        val page = result.chapter.pages.single()
        val image = page.items[1] as PageItem.ImageBox
        val x = image.left + image.width / 2
        val y = image.top + image.height / 2
        val pending = RenderablePage(page, result.measured)
        val failed = RenderablePage(page, result.measured, failedImages = setOf(image.elementIndex))
        assertFalse(assertNotNull(pending.imageAt(x, y, layout)).failed)
        assertTrue(assertNotNull(failed.imageAt(x, y, layout)).failed)
        assertEquals(image.top + image.height, (page.items[2] as PageItem.TextSlice).yTopInPage)
        assertEquals(30, result.chapter.totalChars)
        assertEquals(IMAGE_FAILED_LABEL, assertNotNull(result.measured[image.elementIndex]).text)
    }
    @Test
    fun `在线行内图片留出字宽并按图片独立重试`() {
        val fake = FakeTextMeasureFacade()
        val paginator = Paginator(object : TextMeasureFacade by fake {
            override fun measureParagraph(
                text: String, style: ResolvedTextStyle, widthPx: Int, inlineImages: List<InlineImageSpan>,
            ): MeasuredParagraph {
                val measured = fake.measureParagraph(text, style, widthPx)
                return object : MeasuredParagraph by measured {
                    override val inlineImages = inlineImages.map { span ->
                        InlineImagePlacement(span, line = 0, left = span.offset * style.fontSizePx, top = 0f)
                    }
                }
            }
        })
        val second = ContentElement.Image("https://ex.com/b.jpg")
        val content = ChapterContent(listOf(ContentElement.Paragraph("甲乙丙", inlineImages = listOf(
            InlineImage(1, pic, spaceBefore = true), InlineImage(2, second),
        ))))
        val layout = spec()
        val result = paginator.paginate(0, "", content, layout, images = { ImageInfo.Reserved(false) })
        val page = result.chapter.pages.single()
        val boxes = page.items.filterIsInstance<PageItem.ImageBox>()
        assertEquals(listOf(pic.resourceId, second.resourceId), boxes.map { it.resourceId })
        assertTrue(boxes.all { it.width == 20f && it.height == 20f && it.bitmapKey < 0 })
        assertEquals(3, page.endCharOffset)
        assertEquals(3, result.chapter.totalChars)
        val failed = RenderablePage(page, result.measured, failedImages = setOf(boxes.first().bitmapKey))
        assertTrue(assertNotNull(failed.imageAt(25f, 5f, layout)).failed)
        assertFalse(assertNotNull(failed.imageAt(45f, 5f, layout)).failed)
        val hidden = paginator.paginate(0, "", content, spec(showImages = false), images = { error("图片已隐藏") })
        assertTrue(hidden.chapter.pages.single().items.none { it is PageItem.ImageBox })
        assertEquals(result.chapter.totalChars, hidden.chapter.totalChars)
    }
    @Test
    fun `whole-page artwork fits on the first page and keeps chapter offsets`() {
        val title = "内容介绍"
        val content = ChapterContent(listOf(pic.copy(isPageArtwork = true)), anchors = mapOf("intro" to 0))
        val result = paginator.paginate(0, title, content, spec(), images = { ImageInfo.Sized(300, 1000) })
        val page = result.chapter.pages.single()
        val artwork = page.items.single() as PageItem.ImageBox
        assertEquals(120f, artwork.width)
        assertEquals(400f, artwork.height)
        assertEquals(0, page.startCharOffset)
        assertEquals(title.length, page.endCharOffset)
        assertEquals(title.length, result.chapter.anchorOffsets["intro"])
        assertEquals(title, result.chapter.title)
    }
    @Test
    fun `whole-page artwork leaves the chapter title visible when images are disabled`() {
        val title = "内容介绍"
        val content = ChapterContent(listOf(pic.copy(isPageArtwork = true)))
        val result = paginator.paginate(0, title, content, spec(showImages = false), images = { error("图片已隐藏") })
        val page = result.chapter.pages.single()
        assertTrue((page.items.single() as PageItem.TextSlice).isTitle)
        assertEquals(title.length, page.endCharOffset)
    }
    @Test
    fun `页上只有一张图时上下居中，命中测试跟着画的位置走`() {
        val result = paginator.paginate(0, "", ChapterContent(listOf(pic)), spec(), images = { ImageInfo.Sized(600, 400) })
        val page = RenderablePage(result.chapter.pages.single(), result.measured)
        assertEquals(100f, page.loneImageShift(spec()))
        assertNotNull(page.imageAt(150f, 150f, spec()))
        assertNull(page.imageAt(150f, 50f, spec()))
    }
    @Test
    fun `图和字在同一页时不居中`() {
        val result = paginator.paginate(
            0, "", ChapterContent(listOf(ContentElement.Paragraph(cjk(15)), pic)), spec(),
            images = { ImageInfo.Sized(600, 400) },
        )
        val page = RenderablePage(result.chapter.pages.single(), result.measured)
        assertEquals(0f, page.loneImageShift(spec()))
        assertNull(page.imageAt(150f, 20f, spec()))
        assertNotNull(page.imageAt(150f, 100f, spec()))
    }
}
