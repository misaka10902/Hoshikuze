package moe.hoshikuze.reader.ui.reader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import moe.hoshikuze.reader.reader.api.ReaderTheme
import moe.hoshikuze.reader.ui.theme.AppThemes
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
@Composable
fun ReaderThemeScope(theme: ReaderTheme, content: @Composable () -> Unit) {
    val base = MiuixTheme.colorScheme
    val scheme = remember(theme, base.primary) { readerHostColors(theme, base) }
    val lightPaper = scheme.background.luminance() > 0.5f
    val controller = remember(lightPaper) {
        ThemeController(if (lightPaper) ColorSchemeMode.MonetLight else ColorSchemeMode.MonetDark)
    }
    MiuixTheme(controller = controller) {
        MiuixTheme(colors = scheme) {
            CompositionLocalProvider(
                LocalContentColor provides scheme.onSurface,
                content = content,
            )
        }
    }
}
internal fun readerHostColors(theme: ReaderTheme, base: Colors): Colors =
    readerColorScheme(theme, base).readerControls(onCard = false)
internal fun readerColorScheme(theme: ReaderTheme, base: Colors): Colors =
    with(theme) {
        val bg = Color(background)
        val fg = AppThemes.readableOn(Color(textColor), bg)
        val secondaryText = AppThemes.readableOn(Color(secondaryTextColor), bg)
        val lightPaper = bg.luminance() > 0.5f
        val generated = AppThemes.dynamicScheme(paperAccent(bg, base.primary), dark = !lightPaper)
        val accent = AppThemes.readableOn(generated.primary, bg)
        val onAccent = bg
        fun step(amount: Float) = if (lightPaper) bg.darken(amount) else bg.lighten(amount)
        val containerMid = step(if (lightPaper) 0.07f else 0.14f)
        val containerHighest = step(if (lightPaper) 0.16f else 0.26f)
        val overlay = readerOverlayOf(bg)
        val card = readerCardOf(bg)
        val cardText = AppThemes.readableOn(Color(textColor), card)
        val cardSummary = AppThemes.readableOn(Color(secondaryTextColor), card)
        val containerHigh = if (lightPaper) overlay else card
        fun mix(from: Color, to: Color, t: Float) = Color(
            red = from.red + (to.red - from.red) * t,
            green = from.green + (to.green - from.green) * t,
            blue = from.blue + (to.blue - from.blue) * t,
        )
        val softAccent = mix(card, accent, 0.20f)
        val error = if (lightPaper) Color(0xFFDC2626) else Color(0xFFF87171)
        val onError = if (lightPaper) Color.White else Color(0xFF450A0A)
        val switchOff = mix(card, cardText, 0.20f)
        val disabledAccent = mix(card, accent, 0.38f)
        val selection = mix(card, accent, 0.24f)
        base.copy(
            primary = accent,
            onPrimary = onAccent,
            primaryVariant = accent,
            onPrimaryVariant = mix(accent, bg, 0.55f),
            error = error,
            onError = onError,
            errorContainer = mix(card, error, 0.12f),
            onErrorContainer = mix(error, fg, 0.5f),
            disabledPrimary = disabledAccent,
            disabledOnPrimary = mix(disabledAccent, onAccent, 0.38f),
            disabledPrimaryButton = disabledAccent,
            disabledOnPrimaryButton = mix(disabledAccent, onAccent, 0.6f),
            disabledPrimarySlider = disabledAccent,
            primaryContainer = selection,
            onPrimaryContainer = AppThemes.readableOn(fg, selection),
            secondary = switchOff,
            onSecondary = if (lightPaper) Color.White else fg,
            secondaryVariant = containerHighest,
            onSecondaryVariant = AppThemes.readableOn(fg, containerHighest),
            disabledSecondary = mix(card, switchOff, 0.5f),
            disabledOnSecondary = mix(card, fg, 0.38f),
            disabledSecondaryVariant = mix(card, containerHighest, 0.6f),
            disabledOnSecondaryVariant = mix(card, fg, 0.38f),
            secondaryContainer = containerMid,
            onSecondaryContainer = AppThemes.readableOn(secondaryText, containerMid),
            secondaryContainerVariant = containerMid,
            onSecondaryContainerVariant = AppThemes.readableOn(secondaryText, containerMid),
            tertiaryContainer = softAccent,
            onTertiaryContainer = AppThemes.readableOn(accent, softAccent),
            tertiaryContainerVariant = softAccent,
            background = overlay,
            onBackground = AppThemes.readableOn(Color(textColor), overlay),
            onBackgroundVariant = AppThemes.readableOn(Color(secondaryTextColor), overlay),
            surface = bg,
            onSurface = fg,
            surfaceVariant = containerMid,
            onSurfaceSecondary = mix(fg, bg, 0.15f),
            onSurfaceVariantSummary = secondaryText,
            onSurfaceVariantActions = secondaryText,
            disabledOnSurface = mix(fg, bg, 0.6f),
            surfaceContainer = card,
            onSurfaceContainer = cardText,
            onSurfaceContainerVariant = cardSummary,
            surfaceContainerHigh = containerHigh,
            onSurfaceContainerHigh = AppThemes.readableOn(secondaryText, containerHigh),
            surfaceContainerHighest = containerHighest,
            onSurfaceContainerHighest = AppThemes.readableOn(fg, containerHighest),
            outline = fg.copy(alpha = 0.35f),
            dividerLine = fg.copy(alpha = 0.18f),
            windowDimming = Color.Black.copy(alpha = 0.4f),
            sliderKeyPoint = accent.copy(alpha = 0.3f),
            sliderKeyPointForeground = accent,
            sliderBackground = fg.copy(alpha = 0.12f),
        )
    }
internal fun Colors.readerControls(onCard: Boolean): Colors {
    val layer = if (onCard) surfaceContainer else background
    val text = if (onCard) onSurfaceContainer else onBackground
    val summary = if (onCard) onSurfaceContainerVariant else onBackgroundVariant
    val accent = AppThemes.readableOn(primary, layer)
    return copy(
        background = layer,
        onBackground = text,
        onBackgroundVariant = summary,
        onSurface = text,
        onSurfaceVariantSummary = summary,
        onSurfaceVariantActions = summary,
        primary = accent,
        onPrimary = AppThemes.readableOn(onPrimary, accent),
        error = AppThemes.readableOn(error, layer),
        onTertiaryContainer = if (onCard) AppThemes.readableOn(accent, tertiaryContainer) else accent,
    )
}
@Composable
@ReadOnlyComposable
internal fun readerCardColor(): Color = MiuixTheme.colorScheme.surfaceContainer
internal fun readerOverlayOf(paper: Color): Color =
    if (paper.luminance() > 0.5f) paper.darken(READER_OVERLAY_STEP) else paper.lighten(READER_OVERLAY_STEP)
private const val READER_OVERLAY_STEP = 0.10f
internal fun readerCardOf(paper: Color): Color =
    if (paper.luminance() > 0.5f) paper else paper.lighten(0.18f)
internal fun dialogueInk(theme: ReaderTheme, custom: Int?): Color {
    val paper = Color(theme.background)
    if (custom != null) return AppThemes.readableOn(Color(custom), paper)
    val black = AppThemes.contrast(paper, Color.Black)
    val white = AppThemes.contrast(paper, Color.White)
    val darkInk = black >= white
    val minimum = if (maxOf(black, white) >= 7f) 7f else 4.5f
    val blue = AppThemes.readableOn(if (darkInk) Color(0xFF0055EF) else Color(0xFF42C9FF), paper, minimum)
    val body = Color(theme.textColor)
    val distance = inkDistance(blue, body)
    if (distance >= MIN_INK_DISTANCE) return blue
    val warm = AppThemes.readableOn(if (darkInk) Color(0xFFBB0053) else Color(0xFFFFC04A), paper, minimum)
    return if (inkDistance(warm, body) > distance) warm else blue
}
private fun inkDistance(a: Color, b: Color): Float {
    val first = a.convert(ColorSpaces.Oklab)
    val second = b.convert(ColorSpaces.Oklab)
    val dl = first.red - second.red
    val da = first.green - second.green
    val db = first.blue - second.blue
    return dl * dl + da * da + db * db
}
private const val MIN_INK_DISTANCE = 0.15f * 0.15f
internal fun similarDialogueInk(ink: Color, theme: ReaderTheme): Boolean =
    inkDistance(ink, Color(theme.textColor)) < MIN_INK_DISTANCE
internal fun paperAccent(paper: Color, appAccent: Color): Color {
    val max = maxOf(paper.red, paper.green, paper.blue)
    val min = minOf(paper.red, paper.green, paper.blue)
    val saturation = if (max <= 0f) 0f else (max - min) / max
    if (saturation < NEUTRAL_PAPER_SATURATION) return appAccent
    val hue = hueOf(paper.red, paper.green, paper.blue, max, min)
    val accentHue = if (hue in WARM_PAPER_HUES) WARM_ACCENT_HUE else hue
    return if (paper.luminance() > 0.5f) {
        Color.hsv(accentHue, LIGHT_PAPER_ACCENT_SATURATION, LIGHT_PAPER_ACCENT_VALUE)
    } else {
        Color.hsv(accentHue, DARK_PAPER_ACCENT_SATURATION, DARK_PAPER_ACCENT_VALUE)
    }
}
private fun hueOf(r: Float, g: Float, b: Float, max: Float, min: Float): Float {
    val delta = max - min
    if (delta <= 0f) return 0f
    val h = when (max) {
        r -> ((g - b) / delta).mod(6f)
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    }
    return h * 60f
}
private const val NEUTRAL_PAPER_SATURATION = 0.05f
private val WARM_PAPER_HUES = 15f..70f
private const val WARM_ACCENT_HUE = 30f
private const val LIGHT_PAPER_ACCENT_SATURATION = 0.6f
private const val LIGHT_PAPER_ACCENT_VALUE = 0.5f
private const val DARK_PAPER_ACCENT_SATURATION = 0.45f
private const val DARK_PAPER_ACCENT_VALUE = 0.85f
private fun Color.darken(amount: Float): Color =
    Color(
        red = (red * (1 - amount)).coerceIn(0f, 1f),
        green = (green * (1 - amount)).coerceIn(0f, 1f),
        blue = (blue * (1 - amount)).coerceIn(0f, 1f),
        alpha = alpha,
    )
private fun Color.lighten(amount: Float): Color =
    Color(
        red = (red + (1 - red) * amount).coerceIn(0f, 1f),
        green = (green + (1 - green) * amount).coerceIn(0f, 1f),
        blue = (blue + (1 - blue) * amount).coerceIn(0f, 1f),
        alpha = alpha,
    )
