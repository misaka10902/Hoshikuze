package moe.hoshikuze.reader.ui.components
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import moe.hoshikuze.reader.ui.theme.AppThemes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class SheetCardTest {
    private fun contrast(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance()) + 0.05f
        val l2 = minOf(a.luminance(), b.luminance()) + 0.05f
        return l1 / l2
    }
    private fun over(fg: Color, bg: Color): Color = Color(
        red = fg.red * fg.alpha + bg.red * (1 - fg.alpha),
        green = fg.green * fg.alpha + bg.green * (1 - fg.alpha),
        blue = fg.blue * fg.alpha + bg.blue * (1 - fg.alpha),
    )
    @Test
    fun `实色卡片按实际底色计算强调色`() {
        for (card in listOf(Color.Black, Color.White)) {
            assertTrue(contrast(cardAccentColor(card, card), card) >= 4.5f)
            val contrasting = if (card == Color.Black) Color.White else Color.Black
            assertEquals(contrasting, cardAccentColor(contrasting, card))
        }
    }
    @Test
    fun `全局 sheet 卡片统一为半透明 surfaceContainer`() {
        (AppThemes.lightPresets + AppThemes.darkPresets).forEach { preset ->
            val s = preset.scheme
            val card = sheetCardColor(s)
            assertEquals(s.surfaceContainer.copy(alpha = SheetCardAlpha), card, preset.id)
            assertTrue(card.alpha < 1f, preset.id)
            assertTrue(
                contrast(over(s.onSurface, s.background), over(card, s.background)) >= 4.5f,
                "${preset.id} 卡上的正文对比不足",
            )
        }
    }
}
