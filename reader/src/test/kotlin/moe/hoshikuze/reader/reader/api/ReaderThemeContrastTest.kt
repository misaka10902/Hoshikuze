package moe.hoshikuze.reader.reader.api
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class ReaderThemeContrastTest {
    private fun contrast(t: ReaderTheme) =
        ReaderTheme.contrastRatio(t.background, t.textColor)
    @Test
    fun `所有主题的正文对比度达到 AAA`() {
        val failures = ReaderTheme.ALL.filter { contrast(it) < 7.0 }
            .map { "${it.label}(${it.id}) = %.2f:1".format(contrast(it)) }
        assertTrue(
            failures.isEmpty(),
            "这些主题的正文对比度不到 7:1（AAA），读久了眼睛疼：\n  " + failures.joinToString("\n  "),
        )
    }
    @Test
    fun `标题对比度不低于正文`() {
        ReaderTheme.ALL.forEach { t ->
            val title = ReaderTheme.contrastRatio(t.background, t.titleColor)
            assertTrue(
                title >= contrast(t) - 0.01,
                "${t.label} 的标题(%.2f:1)比正文(%.2f:1)还淡".format(title, contrast(t)),
            )
        }
    }
    @Test
    fun `页眉页脚弱于正文但够小字的 AA`() {
        ReaderTheme.ALL.forEach { t ->
            val footer = ReaderTheme.contrastRatio(t.background, t.footerColor)
            assertTrue(
                footer >= ReaderTheme.MIN_SMALL_TEXT_CONTRAST,
                "${t.label} 的页脚只有 %.2f:1，小字看不清".format(footer),
            )
            assertTrue(footer <= contrast(t), "${t.label} 的页脚比正文还抢眼")
        }
    }
    @Test
    fun `面板次要文字够 AA 且弱于正文`() {
        ReaderTheme.ALL.forEach { t ->
            val secondary = ReaderTheme.contrastRatio(t.background, t.secondaryTextColor)
            assertTrue(
                secondary >= ReaderTheme.MIN_SMALL_TEXT_CONTRAST,
                "${t.label} 的次要文字只有 %.2f:1".format(secondary),
            )
            assertTrue(secondary < contrast(t), "${t.label} 的次要文字和正文一样重，分不出主次")
        }
    }
    @Test
    fun `够线的主题次要文字不变`() {
        val t = ReaderTheme.PAPER
        assertEquals(0xFF726A5CL, t.secondaryTextColor)
    }
    @Test
    fun `自定义主题的页脚也守住小字下限`() {
        val t = ReaderTheme.custom(0xFFF2E8D5, 0xFF4A3F30)
        val footer = ReaderTheme.contrastRatio(t.background, t.footerColor)
        assertTrue(footer >= ReaderTheme.MIN_SMALL_TEXT_CONTRAST, "自定义页脚只有 %.2f:1".format(footer))
        assertTrue(footer < ReaderTheme.contrastRatio(t.background, t.textColor))
    }
    @Test
    fun `字色本身不够线时页脚只能退回字色`() {
        val t = ReaderTheme.custom(0xFF777777, 0xFF555555)
        assertEquals(t.textColor, t.footerColor)
    }
    @Test
    fun `isDark 标记与实际亮度一致`() {
        ReaderTheme.ALL.forEach { t ->
            val dark = ReaderTheme.relLuminance(t.background) < 0.5
            assertEquals(dark, t.isDark, "${t.label} 的 isDark 标反了")
        }
    }
    @Test
    fun `id 不重复 —— 重复的话按 id 存取会认错主题`() {
        val ids = ReaderTheme.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size, "有重复 id: $ids")
    }
    @Test
    fun `自定义主题按纸色亮度自动判定明暗`() {
        assertTrue(ReaderTheme.custom(0xFF101010, 0xFFCCCCCC).isDark)
        assertTrue(!ReaderTheme.custom(0xFFF0F0F0, 0xFF222222).isDark)
    }
    @Test
    fun `调整默认纸色后保留预设名称并保证文字可读`() {
        val warmer = ReaderTheme.PAPER.withPaperBackground(0xFFF2E8D5L)
        assertEquals(ReaderTheme.PAPER.textColor, warmer.textColor)
        val darkPaper = ReaderTheme.PAPER.withPaperBackground(0xFF242424L)
        assertEquals(ReaderTheme.PAPER.id, darkPaper.id)
        assertEquals(ReaderTheme.PAPER.label, darkPaper.label)
        assertTrue(darkPaper.isDark)
        for (color in listOf(darkPaper.textColor, darkPaper.titleColor, darkPaper.footerColor)) {
            assertTrue(ReaderTheme.contrastRatio(darkPaper.background, color) >= ReaderTheme.MIN_SMALL_TEXT_CONTRAST)
        }
    }
    @Test
    fun `自定义主题的页脚弱于正文、标题强于正文`() {
        val t = ReaderTheme.custom(0xFFF5EFDC, 0xFF3A3226)
        assertTrue(
            ReaderTheme.contrastRatio(t.background, t.footerColor) <
                ReaderTheme.contrastRatio(t.background, t.textColor)
        )
        assertTrue(
            ReaderTheme.contrastRatio(t.background, t.titleColor) >=
                ReaderTheme.contrastRatio(t.background, t.textColor)
        )
    }
}
