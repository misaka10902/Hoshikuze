package moe.hoshikuze.reader.ui.theme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import moe.hoshikuze.reader.ui.components.rememberAnimatorDurationScale
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("日间"),
    DARK("夜间"),
}
data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val lightPreset: String = AppThemes.HYPEROS,
    val darkPreset: String = AppThemes.HYPEROS,
)
class ThemePreset(
    val id: String,
    val label: String,
    val previewBg: Color,
    val previewAccent: Color,
    val dark: Boolean,
    val seed: Color?,
    val paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
) {
    val scheme: Colors by lazy { AppThemes.presetScheme(this) }
}
object AppThemes {
    const val HYPEROS = "hyperos"
    const val LIGHT_PAPER = "paper"
    const val LIGHT_WHITE = "white"
    const val LIGHT_BAMBOO = "bamboo"
    const val LIGHT_KRAFT = "kraft"
    const val LIGHT_MIST = "mist"
    const val DARK_WARM = "warm"
    const val DARK_BLACK = "black"
    const val DARK_INKBLUE = "inkblue"
    const val DARK_MOSS = "moss"
    const val DARK_PLUM = "plum"
    const val DYNAMIC = "dynamic"
    val lightPresets: List<ThemePreset> by lazy {
        listOf(
            ThemePreset(HYPEROS, "默认", Color(0xFFFFFFFF), Color(0xFF3482FF), dark = false, seed = null),
            ThemePreset(LIGHT_PAPER, "暖纸", Color(0xFFFFFBEB), Color(0xFF92400E), dark = false, seed = Color(0xFF92400E)),
            ThemePreset(LIGHT_WHITE, "净白", Color(0xFFFFFFFF), Color(0xFF2B3A55), dark = false, seed = Color(0xFF2B3A55)),
            ThemePreset(LIGHT_BAMBOO, "青竹", Color(0xFFF2F7EE), Color(0xFF3E6B4F), dark = false, seed = Color(0xFF3E6B4F)),
            ThemePreset(LIGHT_KRAFT, "牛皮", Color(0xFFF7EEDD), Color(0xFF7C4A21), dark = false, seed = Color(0xFF7C4A21)),
            ThemePreset(
                LIGHT_MIST, "晨雾", Color(0xFFF4F6F8), Color(0xFF4A5A6A), dark = false,
                seed = Color(0xFF4A5A6A), paletteStyle = ThemePaletteStyle.Neutral,
            ),
        )
    }
    val darkPresets: List<ThemePreset> by lazy {
        listOf(
            ThemePreset(HYPEROS, "默认", Color(0xFF000000), Color(0xFF277AF7), dark = true, seed = null),
            ThemePreset(DARK_WARM, "暖黑", Color(0xFF17140F), Color(0xFFE8A33D), dark = true, seed = Color(0xFFE8A33D)),
            ThemePreset(
                DARK_BLACK, "纯黑", Color(0xFF000000), Color(0xFF9E9E9E), dark = true,
                seed = Color(0xFF9E9E9E), paletteStyle = ThemePaletteStyle.Neutral,
            ),
            ThemePreset(DARK_INKBLUE, "墨蓝", Color(0xFF10151F), Color(0xFF7C9CD0), dark = true, seed = Color(0xFF7C9CD0)),
            ThemePreset(DARK_MOSS, "苔绿", Color(0xFF10170F), Color(0xFF7FB086), dark = true, seed = Color(0xFF7FB086)),
            ThemePreset(DARK_PLUM, "紫檀", Color(0xFF17111A), Color(0xFFB593C9), dark = true, seed = Color(0xFFB593C9)),
        )
    }
    fun isDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    fun presetFor(config: ThemeConfig, dark: Boolean): ThemePreset {
        val id = if (dark) config.darkPreset else config.lightPreset
        val presets = if (dark) darkPresets else lightPresets
        return presets.firstOrNull { it.id == id && it.id != DYNAMIC } ?: presets.first()
    }
    fun resolve(
        config: ThemeConfig,
        systemDark: Boolean,
        dynamicScheme: ((dark: Boolean) -> Colors)? = null,
    ): Pair<Colors, Boolean> {
        val dark = isDark(config.mode, systemDark)
        val id = if (dark) config.darkPreset else config.lightPreset
        if (id == DYNAMIC && dynamicScheme != null) return dynamicScheme(dark) to dark
        return presetFor(config, dark).scheme to dark
    }
    internal fun presetScheme(preset: ThemePreset): Colors {
        val seed = preset.seed ?: return hyperOsScheme(preset.dark)
        val generated = dynamicScheme(seed, preset.dark, preset.paletteStyle)
        return paperScheme(generated, preset.previewBg, preset.dark)
    }
    internal fun dynamicScheme(
        seed: Color,
        dark: Boolean,
        paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    ): Colors {
        val method = colorsFromSeedMethod ?: return if (dark) darkColorScheme() else lightColorScheme()
        return runCatching {
            method.invoke(null, seed.value.toLong(), ThemeColorSpec.Spec2021, paletteStyle, dark) as Colors
        }.getOrElse { if (dark) darkColorScheme() else lightColorScheme() }
    }
    private val colorsFromSeedMethod by lazy {
        runCatching {
            Class.forName("top.yukonga.miuix.kmp.theme.ThemeControllerKt")
                .declaredMethods
                .first { it.name.startsWith("colorsFromSeed") && it.parameterTypes.size == 4 }
                .apply { isAccessible = true }
        }.getOrNull()
    }
    private fun hyperOsScheme(dark: Boolean): Colors {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        val primary = if (dark) lerp(base.primary, Color.White, 0.25f) else base.primary
        val background = if (dark) base.surface else base.surfaceContainer
        val onBg = if (background.luminance() > 0.5f) Color(0xFF1C1917) else Color(0xFFE7E1D7)
        val sectionTitle = readableOn(readableOn(base.onBackgroundVariant, base.surface), base.surfaceContainer)
        return base.copy(
            primaryContainer = lerp(primary, background, 0.80f),
            onPrimaryContainer = lerp(primary, onBg, 0.65f),
            onBackgroundVariant = sectionTitle,
            onTertiaryContainer = readableOn(base.onTertiaryContainer, base.tertiaryContainer),
        )
    }
    internal fun paperScheme(generated: Colors, background: Color, dark: Boolean): Colors {
        val lightPaper = background.luminance() > 0.5f
        val onBg = if (lightPaper) Color(0xFF1C1917) else Color(0xFFE7E1D7)
        fun step(t: Float) = mixSrgb(background, onBg, t)
        val page = if (dark) background else step(0.04f)
        val card = if (dark) step(0.10f) else background
        fun onCard(t: Float) = mixSrgb(card, onBg, t)
        val summary = lerp(onBg, background, 0.25f)
        val textSecondary = lerp(onBg, background, 0.15f)
        val actions = lerp(onBg, background, 0.55f)
        val placeholder = lerp(onBg, background, 0.42f)
        val disabledText = lerp(onBg, background, 0.6f)
        val primary = readableOn(generated.primary, card)
        val onPrimary = bestForeground(primary)
        val error = readableOn(generated.error, card)
        val onError = bestForeground(error)
        val softAccent = mixSrgb(card, primary, if (dark) 0.22f else 0.12f)
        val switchTrackOff = if (dark) onCard(0.22f) else onCard(0.10f)
        val buttonBg = if (dark) onCard(0.14f) else onCard(0.06f)
        val fieldBg = if (dark) onCard(0.14f) else onCard(0.06f)
        val disabledPrimary = mixSrgb(page, primary, 0.38f)
        val disabledPrimaryButton = mixSrgb(card, primary, 0.38f)
        val disabledSecondary = mixSrgb(card, switchTrackOff, 0.5f)
        val disabledSecondaryVariant = mixSrgb(card, buttonBg, 0.6f)
        return Colors(
            primary = primary,
            onPrimary = onPrimary,
            primaryVariant = primary,
            onPrimaryVariant = lerp(primary, background, 0.55f),
            error = error,
            onError = onError,
            errorContainer = mixSrgb(card, error, 0.12f),
            onErrorContainer = lerp(error, onBg, 0.5f),
            disabledPrimary = disabledPrimary,
            disabledOnPrimary = mixSrgb(disabledPrimary, onPrimary, 0.38f),
            disabledPrimaryButton = disabledPrimaryButton,
            disabledOnPrimaryButton = mixSrgb(disabledPrimaryButton, onPrimary, 0.6f),
            disabledPrimarySlider = mixSrgb(card, primary, 0.38f),
            primaryContainer = generated.primaryContainer,
            onPrimaryContainer = generated.onPrimaryContainer,
            secondary = switchTrackOff,
            onSecondary = if (dark) onBg else Color.White,
            secondaryVariant = buttonBg,
            onSecondaryVariant = lerp(onBg, background, 0.08f),
            disabledSecondary = disabledSecondary,
            disabledOnSecondary = mixSrgb(disabledSecondary, onBg, 0.38f),
            disabledSecondaryVariant = disabledSecondaryVariant,
            disabledOnSecondaryVariant = mixSrgb(disabledSecondaryVariant, onBg, 0.38f),
            secondaryContainer = fieldBg,
            onSecondaryContainer = placeholder,
            secondaryContainerVariant = if (dark) onCard(0.18f) else onCard(0.06f),
            onSecondaryContainerVariant = placeholder,
            tertiaryContainer = generated.tertiaryContainer,
            onTertiaryContainer = readableOn(generated.onTertiaryContainer, generated.tertiaryContainer),
            tertiaryContainerVariant = generated.tertiaryContainerVariant,
            background = card,
            onBackground = onBg,
            onBackgroundVariant = summary,
            surface = page,
            onSurface = onBg,
            surfaceVariant = card,
            onSurfaceSecondary = textSecondary,
            onSurfaceVariantSummary = summary,
            onSurfaceVariantActions = actions,
            disabledOnSurface = disabledText,
            surfaceContainer = card,
            onSurfaceContainer = onBg,
            onSurfaceContainerVariant = summary,
            surfaceContainerHigh = if (dark) step(0.14f) else step(0.10f),
            onSurfaceContainerHigh = placeholder,
            surfaceContainerHighest = if (dark) onCard(0.12f) else onCard(0.13f),
            onSurfaceContainerHighest = onBg,
            outline = if (dark) onCard(0.14f) else onCard(0.15f),
            dividerLine = onCard(0.10f),
            windowDimming = Color.Black.copy(alpha = if (dark) 0.6f else 0.3f),
            sliderKeyPoint = primary.copy(alpha = 0.3f),
            sliderKeyPointForeground = primary,
            sliderBackground = if (dark) onCard(0.15f) else onCard(0.08f),
        )
    }
    private fun bestForeground(bg: Color): Color {
        val black = Color(0xFF1C1917)
        return if (contrast(black, bg) >= contrast(Color.White, bg)) black else Color.White
    }
    fun readableOn(color: Color, on: Color, minRatio: Float = 4.5f): Color {
        val target = if (contrast(Color.Black, on) >= contrast(Color.White, on)) Color.Black else Color.White
        var t = 0f
        var c = color
        while (contrast(c, on) < minRatio && t < 1f) {
            t = (t + 0.05f).coerceAtMost(1f)
            c = mixSrgb(color, target, t)
        }
        return c
    }
    private fun mixSrgb(from: Color, to: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        return Color(
            red = from.red + (to.red - from.red) * t,
            green = from.green + (to.green - from.green) * t,
            blue = from.blue + (to.blue - from.blue) * t,
            alpha = from.alpha + (to.alpha - from.alpha) * t,
        )
    }
    internal fun contrast(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance()) + 0.05f
        val l2 = minOf(a.luminance(), b.luminance()) + 0.05f
        return l1 / l2
    }
}
@Composable
fun rememberResolvedScheme(config: ThemeConfig, systemDark: Boolean): Pair<Colors, Boolean> {
    val dark = AppThemes.isDark(config.mode, systemDark)
    val presetId = if (dark) config.darkPreset else config.lightPreset
    if (presetId == AppThemes.DYNAMIC) {
        return rememberWallpaperColors(dark) to dark
    }
    val preset = AppThemes.presetFor(config, dark)
    val seed = preset.seed
    val colors = if (seed == null) {
        val hyper = remember(dark) { AppThemes.presetScheme(if (dark) AppThemes.darkPresets.first() else AppThemes.lightPresets.first()) }
        hyper
    } else {
        val generated = rememberSeedColors(seed, dark, preset.paletteStyle)
        remember(generated, preset) { AppThemes.paperScheme(generated, preset.previewBg, dark) }
    }
    return colors to dark
}
@Composable
internal fun rememberSeedColors(
    seed: Color,
    dark: Boolean,
    paletteStyle: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
): Colors {
    val controller = remember(seed, dark, paletteStyle) {
        ThemeController(
            colorSchemeMode = if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
            keyColor = seed,
            colorSpec = ThemeColorSpec.Spec2021,
            paletteStyle = paletteStyle,
        )
    }
    return controller.currentColors()
}
@Composable
internal fun rememberWallpaperColors(dark: Boolean): Colors {
    val controller = remember(dark) {
        ThemeController(if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight)
    }
    return controller.currentColors()
}
@Composable
fun HoshikuzeTheme(
    config: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val (targetScheme, dark) = rememberResolvedScheme(config, systemDark)
    var displayColors by remember { mutableStateOf(targetScheme) }
    LaunchedEffect(targetScheme, dark) {
        val start = displayColors
        if (start == targetScheme) return@LaunchedEffect
        val anim = Animatable(0f)
        anim.animateTo(1f, tween(ThemeColorTransitionMs, easing = FastOutSlowInEasing)) {
            displayColors = lerpColors(start, targetScheme, value)
        }
    }
    val presetId = if (dark) config.darkPreset else config.lightPreset
    val dynamic = presetId != AppThemes.HYPEROS
    val mode = when {
        dynamic && dark -> ColorSchemeMode.MonetDark
        dynamic -> ColorSchemeMode.MonetLight
        dark -> ColorSchemeMode.Dark
        else -> ColorSchemeMode.Light
    }
    val controller = remember(mode) { ThemeController(mode) }
    val motion = if (rememberAnimatorDurationScale() == 0f) AppMotionScheme.Instant else AppMotionScheme.Default
    MiuixTheme(controller = controller) {
        MiuixTheme(colors = displayColors) {
            CompositionLocalProvider(
                LocalContentColor provides displayColors.onBackground,
                LocalMotionScheme provides motion,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = displayColors.surface,
                    contentColor = displayColors.onSurface,
                    content = content,
                )
            }
        }
    }
}
private const val ThemeColorTransitionMs = 360
internal fun lerpColors(from: Colors, to: Colors, fraction: Float): Colors {
    val f = fraction.coerceIn(0f, 1f)
    fun c(a: Color, b: Color) = lerp(a, b, f)
    return from.copy(
        primary = c(from.primary, to.primary),
        onPrimary = c(from.onPrimary, to.onPrimary),
        primaryVariant = c(from.primaryVariant, to.primaryVariant),
        onPrimaryVariant = c(from.onPrimaryVariant, to.onPrimaryVariant),
        error = c(from.error, to.error),
        onError = c(from.onError, to.onError),
        errorContainer = c(from.errorContainer, to.errorContainer),
        onErrorContainer = c(from.onErrorContainer, to.onErrorContainer),
        disabledPrimary = c(from.disabledPrimary, to.disabledPrimary),
        disabledOnPrimary = c(from.disabledOnPrimary, to.disabledOnPrimary),
        disabledPrimaryButton = c(from.disabledPrimaryButton, to.disabledPrimaryButton),
        disabledOnPrimaryButton = c(from.disabledOnPrimaryButton, to.disabledOnPrimaryButton),
        disabledPrimarySlider = c(from.disabledPrimarySlider, to.disabledPrimarySlider),
        primaryContainer = c(from.primaryContainer, to.primaryContainer),
        onPrimaryContainer = c(from.onPrimaryContainer, to.onPrimaryContainer),
        secondary = c(from.secondary, to.secondary),
        onSecondary = c(from.onSecondary, to.onSecondary),
        secondaryVariant = c(from.secondaryVariant, to.secondaryVariant),
        onSecondaryVariant = c(from.onSecondaryVariant, to.onSecondaryVariant),
        disabledSecondary = c(from.disabledSecondary, to.disabledSecondary),
        disabledOnSecondary = c(from.disabledOnSecondary, to.disabledOnSecondary),
        disabledSecondaryVariant = c(from.disabledSecondaryVariant, to.disabledSecondaryVariant),
        disabledOnSecondaryVariant = c(from.disabledOnSecondaryVariant, to.disabledOnSecondaryVariant),
        secondaryContainer = c(from.secondaryContainer, to.secondaryContainer),
        onSecondaryContainer = c(from.onSecondaryContainer, to.onSecondaryContainer),
        secondaryContainerVariant = c(from.secondaryContainerVariant, to.secondaryContainerVariant),
        onSecondaryContainerVariant = c(from.onSecondaryContainerVariant, to.onSecondaryContainerVariant),
        tertiaryContainer = c(from.tertiaryContainer, to.tertiaryContainer),
        onTertiaryContainer = c(from.onTertiaryContainer, to.onTertiaryContainer),
        tertiaryContainerVariant = c(from.tertiaryContainerVariant, to.tertiaryContainerVariant),
        background = c(from.background, to.background),
        onBackground = c(from.onBackground, to.onBackground),
        onBackgroundVariant = c(from.onBackgroundVariant, to.onBackgroundVariant),
        surface = c(from.surface, to.surface),
        onSurface = c(from.onSurface, to.onSurface),
        surfaceVariant = c(from.surfaceVariant, to.surfaceVariant),
        onSurfaceSecondary = c(from.onSurfaceSecondary, to.onSurfaceSecondary),
        onSurfaceVariantSummary = c(from.onSurfaceVariantSummary, to.onSurfaceVariantSummary),
        onSurfaceVariantActions = c(from.onSurfaceVariantActions, to.onSurfaceVariantActions),
        disabledOnSurface = c(from.disabledOnSurface, to.disabledOnSurface),
        surfaceContainer = c(from.surfaceContainer, to.surfaceContainer),
        onSurfaceContainer = c(from.onSurfaceContainer, to.onSurfaceContainer),
        onSurfaceContainerVariant = c(from.onSurfaceContainerVariant, to.onSurfaceContainerVariant),
        surfaceContainerHigh = c(from.surfaceContainerHigh, to.surfaceContainerHigh),
        onSurfaceContainerHigh = c(from.onSurfaceContainerHigh, to.onSurfaceContainerHigh),
        surfaceContainerHighest = c(from.surfaceContainerHighest, to.surfaceContainerHighest),
        onSurfaceContainerHighest = c(from.onSurfaceContainerHighest, to.onSurfaceContainerHighest),
        outline = c(from.outline, to.outline),
        dividerLine = c(from.dividerLine, to.dividerLine),
        windowDimming = c(from.windowDimming, to.windowDimming),
        sliderKeyPoint = c(from.sliderKeyPoint, to.sliderKeyPoint),
        sliderKeyPointForeground = c(from.sliderKeyPointForeground, to.sliderKeyPointForeground),
        sliderBackground = c(from.sliderBackground, to.sliderBackground),
    )
}
