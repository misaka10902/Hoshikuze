package moe.hoshikuze.reader.data.prefs
import moe.hoshikuze.reader.reader.api.ReaderSettings
import kotlinx.serialization.Serializable
import kotlin.math.abs
@Serializable
data class LayoutScheme(
    val name: String,
    val fontSizeSp: Float = 18f,
    val fontId: String = ReaderSettings.FONT_SYSTEM,
    val lineSpacingMult: Float = 1.6f,
    val paragraphSpacingEm: Float = 0.6f,
    val letterSpacingEm: Float = 0f,
    val firstLineIndentEm: Float = 2f,
    val justify: Boolean = true,
    val titleScale: Float = 1.4f,
    val titleTopSpacingDp: Float = 24f,
    val headerTopSpacingDp: Float = 24f,
    val marginHorizontalDp: Float = 24f,
    val marginVerticalDp: Float = 28f,
    val bodyFontWeight: Int = ReaderSettings.FONT_WEIGHT_NORMAL,
    val headerTopOffsetDp: Float = 0f,
) {
    private val effectiveHeaderTopSpacingDp: Float
        get() = if (headerTopSpacingDp == 0f) headerTopOffsetDp.coerceAtMost(0f) else headerTopSpacingDp
    fun applyTo(s: ReaderSettings): ReaderSettings = s.copy(
        fontSizeSp = fontSizeSp,
        fontId = fontId,
        bodyFontWeight = bodyFontWeight.takeIf { it in ReaderSettings.BODY_FONT_WEIGHTS }
            ?: ReaderSettings.FONT_WEIGHT_NORMAL,
        lineSpacingMult = lineSpacingMult,
        paragraphSpacingEm = paragraphSpacingEm,
        letterSpacingEm = letterSpacingEm,
        firstLineIndentEm = firstLineIndentEm,
        justify = justify,
        titleScale = titleScale,
        titleTopSpacingDp = titleTopSpacingDp,
        headerTopSpacingDp = effectiveHeaderTopSpacingDp,
        marginHorizontalDp = marginHorizontalDp,
        marginVerticalDp = marginVerticalDp,
    )
    fun matches(s: ReaderSettings): Boolean =
        near(fontSizeSp, s.fontSizeSp) &&
            fontId == s.fontId &&
            bodyFontWeight == s.bodyFontWeight &&
            near(lineSpacingMult, s.lineSpacingMult) &&
            near(paragraphSpacingEm, s.paragraphSpacingEm) &&
            near(letterSpacingEm, s.letterSpacingEm) &&
            near(firstLineIndentEm, s.firstLineIndentEm) &&
            justify == s.justify &&
            near(titleScale, s.titleScale) &&
            near(titleTopSpacingDp, s.effectiveTitleTopSpacingDp) &&
            near(effectiveHeaderTopSpacingDp, s.effectiveHeaderTopSpacingDp) &&
            near(marginHorizontalDp, s.marginHorizontalDp) &&
            near(marginVerticalDp, s.marginVerticalDp)
    companion object {
        const val MAX_NAME_LENGTH = 12
        fun capture(name: String, s: ReaderSettings) = LayoutScheme(
            name = name,
            fontSizeSp = s.fontSizeSp,
            fontId = s.fontId,
            bodyFontWeight = s.bodyFontWeight,
            lineSpacingMult = s.lineSpacingMult,
            paragraphSpacingEm = s.paragraphSpacingEm,
            letterSpacingEm = s.letterSpacingEm,
            firstLineIndentEm = s.firstLineIndentEm,
            justify = s.justify,
            titleScale = s.titleScale,
            titleTopSpacingDp = s.effectiveTitleTopSpacingDp,
            headerTopSpacingDp = s.effectiveHeaderTopSpacingDp.coerceAtLeast(0f),
            headerTopOffsetDp = s.effectiveHeaderTopSpacingDp.coerceAtMost(0f),
            marginHorizontalDp = s.marginHorizontalDp,
            marginVerticalDp = s.marginVerticalDp,
        )
        private fun near(a: Float, b: Float) = abs(a - b) < 0.001f
    }
}
