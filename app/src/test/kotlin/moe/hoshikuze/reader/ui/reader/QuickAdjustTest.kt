package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.reader.api.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Test
class QuickAdjustTest {
    @Test
    fun `pinch scales font size and rounds to whole sp`() {
        assertEquals(18, pinchFontSize(18f, 1f))
        assertEquals(27, pinchFontSize(18f, 1.5f))
        assertEquals(19, pinchFontSize(18f, 1.03f))
        assertEquals(16, pinchFontSize(18f, 0.9f))
    }
    @Test
    fun `pinch is clamped to the font size range`() {
        assertEquals(ReaderSettings.FONT_SIZE_MAX.toInt(), pinchFontSize(18f, 3f))
        assertEquals(ReaderSettings.FONT_SIZE_MIN.toInt(), pinchFontSize(18f, 0.1f))
    }
}
