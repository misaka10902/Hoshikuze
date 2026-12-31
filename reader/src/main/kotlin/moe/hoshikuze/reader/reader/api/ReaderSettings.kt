package moe.hoshikuze.reader.reader.api
data class ReaderSettings(
    val fontSizeSp: Float = 18f,
    val titleScale: Float = 1.4f,
    val titleTopSpacingDp: Float? = null,
    val headerTopSpacingDp: Float? = null,
    val fontId: String = FONT_SYSTEM,
    val lineSpacingMult: Float = 1.6f,
    val paragraphSpacingEm: Float = 0.6f,
    val marginHorizontalDp: Float = 24f,
    val marginVerticalDp: Float = 28f,
    val firstLineIndentEm: Float = DEFAULT_FIRST_LINE_INDENT_EM,
    val justify: Boolean = true,
    val letterSpacingEm: Float = 0f,
    val theme: ReaderTheme = ReaderTheme.PAPER,
    val flipAnimation: FlipAnimation = FlipAnimation.COVER,
    val pageTurnDirection: PageTurnDirection = PageTurnDirection.LEFT_TO_RIGHT,
    val brightnessOverride: Float? = null,
    val keepScreenOn: Boolean = true,
    val showHeader: Boolean = true,
    val showStatusBar: Boolean = false,
    val showFooter: Boolean = true,
    val volumeKeyFlip: Boolean = true,
    val pinchFontSize: Boolean = true,
    val showImages: Boolean = false,
    val localShowImages: Boolean = true,
    val customPaper: ReaderTheme = ReaderTheme.DEFAULT_CUSTOM,
    val bodyFontWeight: Int = FONT_WEIGHT_NORMAL,
    val raiseHeader: Boolean = false,
    val paperPresets: Map<String, ReaderTheme> = emptyMap(),
    val simplifyChinese: Boolean = false,
    val showBookTextColor: Boolean = true,
) {
    fun paperPreset(preset: ReaderTheme): ReaderTheme = paperPresets[preset.id] ?: preset
    val hasVisibleHeader: Boolean get() = showHeader
    val hasVisibleFooter: Boolean get() = showFooter
    val usesRaisedHeader: Boolean get() = hasVisibleHeader && !showStatusBar && raiseHeader
    val effectiveHeaderTopSpacingDp: Float
        get() = headerTopSpacingDp ?: if (usesRaisedHeader) 8f else 12f
    val effectiveTitleTopSpacingDp: Float
        get() = titleTopSpacingDp ?: if (usesRaisedHeader) 0f else 12f
    companion object {
        const val DEFAULT_FIRST_LINE_INDENT_EM = 0f
        const val FONT_SIZE_MIN = 12f
        const val FONT_SIZE_MAX = 32f
        const val FONT_SIZE_STEP = 0.5f
        const val FONT_WEIGHT_LIGHT = 300
        const val FONT_WEIGHT_NORMAL = 400
        const val FONT_WEIGHT_BOLD = 700
        val BODY_FONT_WEIGHTS = setOf(FONT_WEIGHT_LIGHT, FONT_WEIGHT_NORMAL, FONT_WEIGHT_BOLD)
        const val FONT_SYSTEM = "system"
        const val FONT_SERIF = "serif"
        const val FONT_SANS = "sans"
        const val FONT_MONO = "mono"
        const val FONT_FILE_PREFIX = "file:"
        fun isFileFont(fontId: String): Boolean = fontId.startsWith(FONT_FILE_PREFIX)
        val FONT_PRESETS = listOf(
            FONT_SYSTEM to "默认",
            FONT_SERIF to "衬线",
            FONT_SANS to "无衬线",
            FONT_MONO to "等宽",
        )
    }
}
enum class FlipAnimation(val label: String) {
    CURL("仿真"),
    COVER("覆盖"),
    SLIDE("平移"),
    NONE("无"),
    SCROLL("滚动"),
}
enum class PageTurnDirection(val label: String) {
    LEFT_TO_RIGHT("向左翻页"),
    RIGHT_TO_LEFT("向右翻页"),
}
data class ReaderTheme(
    val id: String,
    val label: String,
    val background: Long,
    val textColor: Long,
    val titleColor: Long,
    val footerColor: Long,
    val isDark: Boolean = false,
) {
    val basePaperPreset: ReaderTheme?
        get() = ALL.firstOrNull { it.id == id }
    fun withPaperColors(background: Long, textColor: Long): ReaderTheme {
        val automatic = withPaperBackground(background)
        return if (automatic.textColor == textColor) automatic
        else custom(background, textColor).copy(id = id, label = label)
    }
    fun withPaperBackground(background: Long): ReaderTheme {
        if (background == this.background) return this
        val black = 0xFF000000L
        val white = 0xFFFFFFFFL
        val fallback = if (contrastRatio(background, black) >= contrastRatio(background, white)) black else white
        fun readable(color: Long, otherwise: Long) =
            if (contrastRatio(background, color) >= MIN_SMALL_TEXT_CONTRAST) color else otherwise
        val ink = readable(textColor, fallback)
        return copy(
            background = background,
            textColor = ink,
            titleColor = readable(titleColor, ink),
            footerColor = readable(footerColor, readableBlend(ink, background, 0.3f)),
            isDark = relLuminance(background) < 0.5,
        )
    }
    val secondaryTextColor: Long
        get() = readableBlend(textColor, background, SECONDARY_TEXT_FADE)
    companion object {
        const val MIN_SMALL_TEXT_CONTRAST = 4.5
        private const val SECONDARY_TEXT_FADE = 0.3f
        val PAPER = ReaderTheme("paper", "暖纸", 0xFFF5EFDC, 0xFF3A3226, 0xFF2A2418, 0xFF736A56)
        val WHITE = ReaderTheme("white", "净白", 0xFFFFFFFF, 0xFF212121, 0xFF111111, 0xFF757575)
        val RICE = ReaderTheme("rice", "宣纸", 0xFFF2E8D5, 0xFF4A3F30, 0xFF362D20, 0xFF716651)
        val KRAFT = ReaderTheme("kraft", "牛皮", 0xFFE4D3B0, 0xFF413425, 0xFF2E2417, 0xFF675943)
        val GREEN = ReaderTheme("green", "青竹", 0xFFCCE8CF, 0xFF2E4033, 0xFF1F2E23, 0xFF506856)
        val STONE = ReaderTheme("stone", "灰岩", 0xFFE9E7E2, 0xFF33302B, 0xFF23211D, 0xFF696660)
        val IVORY = ReaderTheme("ivory", "象牙", 0xFFEEECDF, 0xFF3C3A2E, 0xFF323026, 0xFF6B695D)
        val NIGHT = ReaderTheme("night", "夜色", 0xFF121212, 0xFFA3A3A3, 0xFFC4C4C4, 0xFF7E7E7E, isDark = true)
        val CHARCOAL = ReaderTheme("charcoal", "深灰", 0xFF1E1E1E, 0xFFB5AFA4, 0xFFD0CABE, 0xFF8B867D, isDark = true)
        val INKBLUE = ReaderTheme("inkblue", "墨蓝", 0xFF10151F, 0xFF8CA6C9, 0xFFA9BEDA, 0xFF6D829F, isDark = true)
        val OLED = ReaderTheme("oled", "纯黑", 0xFF000000, 0xFF999999, 0xFFBBBBBB, 0xFF767676, isDark = true)
        val OBSIDIAN = ReaderTheme("obsidian", "曜石", 0xFF1C1C1C, 0xFFE9E9E9, 0xFFECECEC, 0xFF8D8D8D, isDark = true)
        val LIGHT = listOf(PAPER, RICE, KRAFT, GREEN, STONE, IVORY, WHITE)
        val DARK = listOf(NIGHT, CHARCOAL, INKBLUE, OBSIDIAN, OLED)
        val ALL = LIGHT + DARK
        const val CUSTOM_ID = "custom"
        val DEFAULT_CUSTOM = custom(PAPER.background, PAPER.textColor)
        fun custom(background: Long, textColor: Long): ReaderTheme {
            val dark = relLuminance(background) < 0.5
            return ReaderTheme(
                id = CUSTOM_ID,
                label = "我的配色",
                background = background,
                textColor = textColor,
                titleColor = blend(textColor, if (dark) 0xFFFFFFFF else 0xFF000000, 0.18f),
                footerColor = readableBlend(textColor, background, 0.45f),
                isDark = dark,
            )
        }
        internal fun relLuminance(argb: Long): Double {
            fun channel(c: Int): Double {
                val s = c / 255.0
                return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
            }
            val r = ((argb shr 16) and 0xFF).toInt()
            val g = ((argb shr 8) and 0xFF).toInt()
            val b = (argb and 0xFF).toInt()
            return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
        }
        fun contrastRatio(bg: Long, fg: Long): Double {
            val a = relLuminance(bg)
            val b = relLuminance(fg)
            return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
        }
        private fun blend(from: Long, to: Long, t: Float): Long {
            fun mix(shift: Int): Long {
                val a = (from shr shift) and 0xFF
                val b = (to shr shift) and 0xFF
                return (a + ((b - a) * t).toLong()).coerceIn(0, 255) shl shift
            }
            return 0xFF000000L or mix(16) or mix(8) or mix(0)
        }
        internal fun readableBlend(
            fg: Long,
            bg: Long,
            fade: Float,
            minRatio: Double = MIN_SMALL_TEXT_CONTRAST,
        ): Long {
            var t = fade
            while (t > 0f) {
                val c = blend(fg, bg, t)
                if (contrastRatio(bg, c) >= minRatio) return c
                t -= 0.01f
            }
            return 0xFF000000L or (fg and 0xFFFFFF)
        }
    }
}
