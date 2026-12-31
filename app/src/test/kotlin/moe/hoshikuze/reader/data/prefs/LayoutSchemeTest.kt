package moe.hoshikuze.reader.data.prefs
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.api.ReaderTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
class LayoutSchemeTest {
    private val tight = ReaderSettings(
        fontSizeSp = 16.5f, lineSpacingMult = 1.45f, paragraphSpacingEm = 0.3f, letterSpacingEm = 0.06f,
        firstLineIndentEm = 0f, justify = false, marginHorizontalDp = 16f, fontId = "file:霞鹜文楷.ttf",
        bodyFontWeight = ReaderSettings.FONT_WEIGHT_BOLD,
    )
    @Test
    fun `存下来再套回去是同一份排版`() {
        val scheme = LayoutScheme.capture("紧凑", tight)
        val applied = scheme.applyTo(ReaderSettings())
        assertTrue(scheme.matches(applied))
        assertEquals(tight.fontId, applied.fontId)
        assertEquals(tight.letterSpacingEm, applied.letterSpacingEm)
        assertEquals(tight.justify, applied.justify)
        assertEquals(tight.bodyFontWeight, applied.bodyFontWeight)
    }
    @Test
    fun `套方案不动纸色和翻页这些非排版设置`() {
        val base = ReaderSettings(
            theme = ReaderTheme.KRAFT, flipAnimation = FlipAnimation.SLIDE, keepScreenOn = false,
        )
        val applied = LayoutScheme.capture("紧凑", tight).applyTo(base)
        assertEquals(ReaderTheme.KRAFT, applied.theme)
        assertEquals(FlipAnimation.SLIDE, applied.flipAnimation)
        assertFalse(applied.keepScreenOn)
    }
    @Test
    fun `换了纸色仍算同一套方案，改了字号就不算`() {
        val scheme = LayoutScheme.capture("紧凑", tight)
        assertTrue(scheme.matches(tight.copy(theme = ReaderTheme.NIGHT)))
        assertFalse(scheme.matches(tight.copy(fontSizeSp = 17f)))
        assertFalse(scheme.matches(tight.copy(justify = true)))
        assertFalse(scheme.matches(tight.copy(bodyFontWeight = ReaderSettings.FONT_WEIGHT_NORMAL)))
    }
    @Test
    fun `单书排版恢复默认间距后随页眉位置重新计算`() {
        val defaults = ReaderSettings()
        val raised = defaults.copy(raiseHeader = true)
        val custom = BookLayout.capture(true, raised.copy(headerTopSpacingDp = -8f, titleTopSpacingDp = 0f))
        val reset = BookLayout.capture(
            true,
            custom.applyTo(raised).copy(
                headerTopSpacingDp = defaults.headerTopSpacingDp,
                titleTopSpacingDp = defaults.titleTopSpacingDp,
            ),
        )
        val reopened = Json.decodeFromString<BookLayout>(Json.encodeToString(reset))
        val regular = reopened.applyTo(defaults)
        val raisedAgain = reopened.applyTo(raised)
        assertNull(regular.headerTopSpacingDp)
        assertNull(regular.titleTopSpacingDp)
        assertEquals(12f, regular.effectiveHeaderTopSpacingDp)
        assertEquals(12f, regular.effectiveTitleTopSpacingDp)
        assertEquals(8f, raisedAgain.effectiveHeaderTopSpacingDp)
        assertEquals(0f, raisedAgain.effectiveTitleTopSpacingDp)
        assertEquals(-8f, custom.applyTo(defaults).headerTopSpacingDp)
        assertEquals(0f, custom.applyTo(defaults).titleTopSpacingDp)
    }
    @Test
    fun `旧的单书配置仍保留显式间距`() {
        val layout = Json.decodeFromString<BookLayout>(
            """{"enabled":true,"scheme":{"name":"","headerTopSpacingDp":0,"headerTopOffsetDp":-6,"titleTopSpacingDp":12}}""",
        )
        val applied = layout.applyTo(ReaderSettings(raiseHeader = true))
        assertEquals(-6f, applied.headerTopSpacingDp)
        assertEquals(12f, applied.titleTopSpacingDp)
    }
}
