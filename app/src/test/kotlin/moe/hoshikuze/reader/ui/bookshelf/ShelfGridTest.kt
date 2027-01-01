package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.ui.components.Dimens
import kotlin.test.Test
import kotlin.test.assertEquals
class ShelfGridTest {
    private val spacing = 12f
    private fun count(contentWidth: Float) =
        shelfColumnCount(contentWidth, spacing, Dimens.bookshelfGridMin.value)
    @Test
    fun `手机竖屏固定三列`() {
        for (width in 336..416) {
            assertEquals(3, count(width.toFloat()), "内容宽 ${width}dp")
        }
    }
    @Test
    fun `宽屏按最小格宽动态增加列数`() {
        for (width in 312..2400) {
            val adaptive = ((width + spacing) / (Dimens.bookshelfGridMin.value + spacing)).toInt().coerceIn(3, 8)
            assertEquals(adaptive, count(width.toFloat()), "内容宽 ${width}dp")
        }
    }
    @Test
    fun `横屏宽内容多排几本`() {
        assertEquals(7, count(776f))
    }
}
