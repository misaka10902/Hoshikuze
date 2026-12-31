package moe.hoshikuze.reader.core.parser.html
import moe.hoshikuze.reader.core.model.ContentElement
import org.jsoup.Jsoup
import kotlin.test.Test
import kotlin.test.assertEquals
class HtmlToElementsTest {
    private fun paragraphs(html: String): List<String> =
        HtmlToElements().convert(Jsoup.parse(html).body())
            .filterIsInstance<ContentElement.Paragraph>()
            .map { it.text }
    @Test
    fun `原始换行加全角缩进的源应按段切分`() {
        val paras = paragraphs(
            "<div id=\"content\">\n" +
                "　　一拳碰撞，火星四溅！\n" +
                "　　火神闷哼一声，倒飞了出去。\n" +
                "　　他的嘴角，溢出鲜血。\n" +
                "</div>",
        )
        assertEquals(
            listOf("一拳碰撞，火星四溅！", "火神闷哼一声，倒飞了出去。", "他的嘴角，溢出鲜血。"),
            paras,
        )
    }
    @Test
    fun `被 pretty-print 压扁的换行加缩进同样分段`() {
        val paras = paragraphs("<div id=\"BookText\">　　一拳碰撞，火星四溅！ 　　火神闷哼一声。 　　他的嘴角，溢出鲜血。</div>")
        assertEquals(listOf("一拳碰撞，火星四溅！", "火神闷哼一声。", "他的嘴角，溢出鲜血。"), paras)
    }
    @Test
    fun `空格后跟单个全角空格不分段`() {
        assertEquals(listOf("他说： 　好。"), paragraphs("<div>他说： 　好。</div>"))
    }
    @Test
    fun `单个全角空格缩进也算段首`() {
        val paras = paragraphs("<div>\n　第一段\n　第二段\n</div>")
        assertEquals(listOf("第一段", "第二段"), paras)
    }
    @Test
    fun `纯源码折行不该被当成分段`() {
        val paras = paragraphs("<p>\n  第一行接着\n  第二行是同一段\n</p>")
        assertEquals(listOf("第一行接着 第二行是同一段"), paras)
    }
    @Test
    fun `p 标签分段的源保持原样`() {
        val paras = paragraphs("<div>\n  <p>　　第一段</p>\n  <p>　　第二段</p>\n</div>")
        assertEquals(listOf("第一段", "第二段"), paras)
    }
    @Test
    fun `img 和 svg image 直接抹掉`() {
        val els = HtmlToElements().convert(
            Jsoup.parse(
                "<p>前段</p><img src=\"/a.jpg\" alt=\"插图\"><p>后段</p>" +
                    "<svg><image href=\"/b.png\"/></svg>",
            ).body(),
        )
        assertEquals(emptyList(), els.filterIsInstance<ContentElement.Image>())
        assertEquals(listOf("前段", "后段"), els.filterIsInstance<ContentElement.Paragraph>().map { it.text })
    }
    private fun bookImages(html: String) =
        HtmlToElements(keepImages = true, keepBlocks = false, resolveImage = { img ->
            img.attr("src").ifBlank { img.attr("xlink:href") }.ifBlank { img.attr("href") }
                .takeIf { it.isNotBlank() }?.let { "zip:$it" }
        }).convert(Jsoup.parse(html).body())
    @Test
    fun `书里的 img 与 svg 包着的 image 都收，地址交给解析器`() {
        val els = bookImages(
            "<p>前段</p><img src=\"../Images/1.jpg\" alt=\"插图一\"><p>中段</p>" +
                "<div><svg viewBox=\"0 0 600 800\"><image width=\"600\" height=\"800\" xlink:href=\"../Images/2.jpg\"/></svg></div>" +
                "<p>后段</p>",
        )
        assertEquals(
            listOf(
                ContentElement.Paragraph("前段"),
                ContentElement.Image("zip:../Images/1.jpg", "插图一"),
                ContentElement.Paragraph("中段"),
                ContentElement.Image("zip:../Images/2.jpg"),
                ContentElement.Paragraph("后段"),
            ),
            els,
        )
    }
    @Test
    fun `书里认不出的图不收，表情图仍换回字`() {
        val els = HtmlToElements(keepImages = true, keepBlocks = false, resolveImage = { null }).convert(
            Jsoup.parse(
                "<p>前文<img src=\"x.jpg\"/>后文</p>" +
                    "<p>赞<img class=\"emoji\" alt=\"👍\" src=\"https://twemoji.maxcdn.com/72x72/1f44d.png\"/>好</p>",
            ).body(),
        )
        assertEquals(
            listOf(
                ContentElement.Paragraph("前文"),
                ContentElement.Paragraph("后文"),
                ContentElement.Paragraph("赞👍好"),
            ),
            els,
        )
    }
    @Test
    fun `段内 img 切开前后文本`() {
        val paras = paragraphs("<p>前文<img src=\"x.jpg\"/>后文</p>")
        assertEquals(listOf("前文", "后文"), paras)
    }
    @Test
    fun `br 分段的源保持原样`() {
        val paras = paragraphs("<div>　　第一段<br /><br />　　第二段<br /></div>")
        assertEquals(listOf("第一段", "第二段"), paras)
    }
    private fun withImages(html: String, base: String = "https://site.com/post/1") =
        HtmlToElements(keepImages = true).convert(Jsoup.parse(html, base).body())
    @Test
    fun `网页留图，相对地址按页面补全，图注自成一段`() {
        val els = withImages(
            "<p>前文</p><figure><img src=\"/img/a.png\" alt=\"示意\"/><figcaption>图注</figcaption></figure>后文",
        )
        assertEquals(
            listOf(
                ContentElement.Paragraph("前文"),
                ContentElement.Image("https://site.com/img/a.png", "示意"),
                ContentElement.Paragraph("图注"),
                ContentElement.Paragraph("后文"),
            ),
            els,
        )
    }
    @Test
    fun `懒加载的图取真地址，src 是真图时用 src`() {
        val els = withImages(
            "<img src=\"data:image/gif;base64,R0lGOD\" data-src=\"https://cdn.com/1.jpg\"/>" +
                "<img src=\"/static/loading.gif\" data-original=\"https://cdn.com/2.jpg\"/>" +
                "<img src=\"https://cdn.com/3.png?w=1120\" data-original=\"https://cdn.com/3.png\"/>" +
                "<img src=\"https://cdn.com/lazy-cat.jpg\"/>",
        )
        assertEquals(
            listOf("https://cdn.com/1.jpg", "https://cdn.com/2.jpg", "https://cdn.com/3.png?w=1120", "https://cdn.com/lazy-cat.jpg"),
            els.filterIsInstance<ContentElement.Image>().map { it.resourceId },
        )
    }
    @Test
    fun `统计像素和只有占位的图不要`() {
        val els = withImages(
            "<p>正文</p><img src=\"https://feeds.example.com/~r/x\" width=\"1\" height=\"1\"/><img src=\"data:image/png;base64,AAAA\"/>",
        )
        assertEquals(listOf(ContentElement.Paragraph("正文")), els)
    }
    private fun wpSmiley(code: String, emoji: String) =
        "<img src=\"https://s.w.org/images/core/emoji/17.0.2/72x72/$code.png\" alt=\"$emoji\" " +
            "class=\"wp-smiley\" style=\"height: 1em; max-height: 1em;\" />"
    @Test
    fun `WordPress 表情图换回文字，留在原来那一段里`() {
        val els = withImages(
            "<div class=\"editor-image-source\">图｜官方博客${wpSmiley("1f517", "🔗")} https://blog.google/a/</div>",
        )
        assertEquals(listOf(ContentElement.Paragraph("图｜官方博客🔗 https://blog.google/a/")), els)
    }
    @Test
    fun `段首的表情图成为这一段的第一个字`() {
        val els = withImages(
            "<p><span style=\"display: inline-block; width: 30px;\">${wpSmiley("1f6a8", "🚨")}</span>Anthropic 启动上市路演</p>" +
                "<p>${wpSmiley("1f4bb", "💻")}华为小折叠电脑亮相</p>",
        )
        assertEquals(
            listOf(
                ContentElement.Paragraph("🚨Anthropic 启动上市路演"),
                ContentElement.Paragraph("💻华为小折叠电脑亮相"),
            ),
            els,
        )
    }
    @Test
    fun `不收图时表情图也不切段`() {
        assertEquals(
            listOf("他笑了😀然后走了"),
            paragraphs("<p>他笑了${wpSmiley("1f600", "😀")}然后走了</p>"),
        )
    }
    @Test
    fun `其他站点的表情图同样认得，没写 alt 的直接去掉`() {
        val els = withImages(
            "<p>赞<img class=\"emoji\" draggable=\"false\" alt=\"👍\" src=\"https://twemoji.maxcdn.com/v/latest/72x72/1f44d.png\"/>" +
                "好<img src=\"https://github.githubassets.com/images/icons/emoji/unicode/1f389.png\"/>的</p>",
        )
        assertEquals(listOf(ContentElement.Paragraph("赞👍好的")), els)
    }
    @Test
    fun `小标题里的表情图保留成文字`() {
        val els = withImages("<h3>${wpSmiley("1f4a1", "💡")} 今日看点</h3>")
        assertEquals(listOf(ContentElement.Heading(3, "💡 今日看点")), els)
    }
    @Test
    fun `普通插图不受表情规则影响`() {
        val els = withImages("<p>前文<img src=\"https://cdn.com/smile.jpg\" alt=\"一张笑脸照片\"/>后文</p>")
        assertEquals(
            listOf(
                ContentElement.Paragraph("前文"),
                ContentElement.Image("https://cdn.com/smile.jpg", "一张笑脸照片"),
                ContentElement.Paragraph("后文"),
            ),
            els,
        )
    }
}
