package moe.hoshikuze.reader.data.prefs
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import moe.hoshikuze.reader.reader.api.FlipAnimation
import moe.hoshikuze.reader.reader.api.PageTurnDirection
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.api.ReaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
private val Context.readerDataStore by preferencesDataStore(
    name = "reader_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
@Serializable
internal data class BookLayout(
    val enabled: Boolean,
    val scheme: LayoutScheme,
    val updatedAt: Long = 0,
    val useDefaultTitleSpacing: Boolean = false,
    val useDefaultHeaderSpacing: Boolean = false,
) {
    fun applyTo(settings: ReaderSettings): ReaderSettings {
        val applied = scheme.applyTo(settings)
        return applied.copy(
            titleTopSpacingDp = applied.titleTopSpacingDp.takeUnless { useDefaultTitleSpacing },
            headerTopSpacingDp = applied.headerTopSpacingDp.takeUnless { useDefaultHeaderSpacing },
        )
    }
    companion object {
        fun capture(enabled: Boolean, settings: ReaderSettings, updatedAt: Long = 0) = BookLayout(
            enabled = enabled,
            scheme = LayoutScheme.capture("", settings.copy(raiseHeader = false)),
            updatedAt = updatedAt,
            useDefaultTitleSpacing = settings.titleTopSpacingDp == null,
            useDefaultHeaderSpacing = settings.headerTopSpacingDp == null,
        )
    }
}
private const val BOOK_LAYOUT_PREFIX = "book_layout_"
private fun bookLayoutKey(bookId: String) = stringPreferencesKey(BOOK_LAYOUT_PREFIX + bookId)
private fun decodeBookLayout(raw: String): BookLayout? = runCatching { Json.decodeFromString<BookLayout>(raw) }.getOrNull()
internal enum class BookTocRule { ORIGINAL, GROUP_VOLUMES, HIDE_VOLUME }
private fun bookSimplifiedChineseKey(bookId: String) = booleanPreferencesKey("book_simplified_chinese_$bookId")
class ReaderPrefs internal constructor(
    private val store: DataStore<Preferences>,
    initiallyDark: Boolean,
    private val fontAvailable: (String) -> Boolean,
    scope: CoroutineScope,
) {
    constructor(context: Context, fontAvailable: (String) -> Boolean = { true }) : this(
        context.readerDataStore,
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES,
        fontAvailable,
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
    internal object Keys {
        val FONT_SIZE = floatPreferencesKey("font_size_sp")
        val TITLE_SCALE = floatPreferencesKey("title_scale")
        val TITLE_TOP_SPACING = floatPreferencesKey("title_top_spacing")
        val HEADER_TOP_SPACING = floatPreferencesKey("header_top_spacing")
        val HEADER_TOP_OFFSET = floatPreferencesKey("header_top_offset")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val PARA_SPACING = floatPreferencesKey("para_spacing")
        val MARGIN_H = floatPreferencesKey("margin_h")
        val MARGIN_V = floatPreferencesKey("margin_v")
        val THEME = stringPreferencesKey("theme")
        val CUSTOM_BG = longPreferencesKey("theme_custom_bg")
        val CUSTOM_TEXT = longPreferencesKey("theme_custom_text")
        val THEME_DAY = stringPreferencesKey("theme_day")
        val THEME_NIGHT = stringPreferencesKey("theme_night")
        val CUSTOM_DAY_BG = longPreferencesKey("custom_day_bg")
        val CUSTOM_DAY_TEXT = longPreferencesKey("custom_day_text")
        val CUSTOM_NIGHT_BG = longPreferencesKey("custom_night_bg")
        val CUSTOM_NIGHT_TEXT = longPreferencesKey("custom_night_text")
        val FLIP = stringPreferencesKey("flip")
        val FLIP_DIR = stringPreferencesKey("flip_dir")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val SCREEN_ORIENTATION = stringPreferencesKey("screen_orientation")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHOW_BOOK_TEXT_COLOR = booleanPreferencesKey("show_book_text_color")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_bar")
        val PINCH_FONT_SIZE = booleanPreferencesKey("pinch_font_size")
        val VOLUME_KEY_FLIP = booleanPreferencesKey("volume_key_flip")
        val SHOW_IMAGES = booleanPreferencesKey("show_images")
        val LOCAL_SHOW_IMAGES = booleanPreferencesKey("local_show_images")
        val FONT_ID = stringPreferencesKey("font_id")
        val BODY_FONT_WEIGHT = intPreferencesKey("body_font_weight")
        val FIRST_LINE_INDENT = floatPreferencesKey("first_line_indent")
        val JUSTIFY = booleanPreferencesKey("justify")
        val LETTER_SPACING = floatPreferencesKey("letter_spacing")
        val BOOK_LAYOUTS_CHANGED_AT = longPreferencesKey("book_layouts_changed_at")
        val UPDATED_AT = longPreferencesKey("updated_at")
    }
    private val darkActive = MutableStateFlow(initiallyDark)
    fun setDarkActive(dark: Boolean) { darkActive.value = dark }
    internal val screenOrientation: StateFlow<ReaderOrientation> = store.data.map { prefs ->
        ReaderOrientation.entries.firstOrNull { it.name == prefs[Keys.SCREEN_ORIENTATION] }
            ?: ReaderOrientation.SYSTEM
    }.stateIn(scope, SharingStarted.Eagerly, ReaderOrientation.SYSTEM)
    internal suspend fun setScreenOrientation(orientation: ReaderOrientation) {
        store.edit { it[Keys.SCREEN_ORIENTATION] = orientation.name }
    }
    val settings: StateFlow<ReaderSettings> = combine(store.data, darkActive) { p, dark ->
        readSettings(p, dark)
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        ReaderSettings(theme = if (initiallyDark) ReaderTheme.NIGHT else ReaderTheme.PAPER),
    )
    private fun readSettings(p: Preferences, dark: Boolean): ReaderSettings {
        val customPaper = ReaderPaperPrefs.custom(p, dark)
        val paperPresets = ReaderPaperPrefs.presets(p)
        val headerSpacing = p[Keys.HEADER_TOP_SPACING]
        return ReaderSettings(
            fontSizeSp = p[Keys.FONT_SIZE] ?: 18f,
            titleScale = p[Keys.TITLE_SCALE] ?: 1.4f,
            titleTopSpacingDp = p[Keys.TITLE_TOP_SPACING],
            headerTopSpacingDp = if (headerSpacing == 0f) p[Keys.HEADER_TOP_OFFSET] ?: 0f else headerSpacing,
            fontId = p[Keys.FONT_ID] ?: ReaderSettings.FONT_SYSTEM,
            bodyFontWeight = p[Keys.BODY_FONT_WEIGHT]?.takeIf { it in ReaderSettings.BODY_FONT_WEIGHTS }
                ?: ReaderSettings.FONT_WEIGHT_NORMAL,
            lineSpacingMult = p[Keys.LINE_SPACING] ?: 1.6f,
            paragraphSpacingEm = p[Keys.PARA_SPACING] ?: 0.6f,
            marginHorizontalDp = p[Keys.MARGIN_H] ?: 24f,
            marginVerticalDp = p[Keys.MARGIN_V] ?: 28f,
            firstLineIndentEm = p[Keys.FIRST_LINE_INDENT] ?: ReaderSettings.DEFAULT_FIRST_LINE_INDENT_EM,
            justify = p[Keys.JUSTIFY] ?: true,
            letterSpacingEm = p[Keys.LETTER_SPACING] ?: 0f,
            theme = ReaderPaperPrefs.active(p, dark, customPaper, paperPresets),
            customPaper = customPaper,
            paperPresets = paperPresets,
            flipAnimation = p[Keys.FLIP]?.let {
                runCatching { FlipAnimation.valueOf(it) }.getOrNull().takeIf { it != FlipAnimation.SLIDE }
            } ?: FlipAnimation.COVER,
            pageTurnDirection = p[Keys.FLIP_DIR]?.let { runCatching { PageTurnDirection.valueOf(it) }.getOrNull() }
                ?: PageTurnDirection.LEFT_TO_RIGHT,
            brightnessOverride = p[Keys.BRIGHTNESS]?.takeIf { it >= 0f },
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: true,
            showBookTextColor = p[Keys.SHOW_BOOK_TEXT_COLOR] ?: true,
            showStatusBar = p[Keys.SHOW_STATUS_BAR] ?: false,
            volumeKeyFlip = p[Keys.VOLUME_KEY_FLIP] ?: true,
            pinchFontSize = p[Keys.PINCH_FONT_SIZE] ?: true,
            showImages = p[Keys.SHOW_IMAGES] ?: false,
            localShowImages = p[Keys.LOCAL_SHOW_IMAGES] ?: true,
        )
    }
    suspend fun update(settings: ReaderSettings, localBook: Boolean = false, bookId: String? = null) {
        store.edit { p ->
            val dark = darkActive.value
            val sharedBefore = readSettings(p, dark)
            writeScopedTypography(p, settings, bookId)
            p[Keys.FLIP] = settings.flipAnimation.name
            p[Keys.FLIP_DIR] = settings.pageTurnDirection.name
            p[Keys.BRIGHTNESS] = settings.brightnessOverride ?: -1f
            p[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            p[Keys.SHOW_BOOK_TEXT_COLOR] = settings.showBookTextColor
            p[Keys.SHOW_STATUS_BAR] = settings.showStatusBar
            p[Keys.VOLUME_KEY_FLIP] = settings.volumeKeyFlip
            p[Keys.PINCH_FONT_SIZE] = settings.pinchFontSize
            if (localBook) p[Keys.LOCAL_SHOW_IMAGES] = settings.showImages
            else p[Keys.SHOW_IMAGES] = settings.showImages
            if (readSettings(p, dark) != sharedBefore) {
                p[Keys.UPDATED_AT] = maxOf(System.currentTimeMillis(), (p[Keys.UPDATED_AT] ?: 0L) + 1)
            }
        }
    }
    suspend fun adjustTypography(bookId: String? = null, change: ReaderSettings.() -> ReaderSettings) {
        store.edit { p ->
            val shared = readSettings(p, darkActive.value)
            val before = bookId?.let { applyBookLayout(shared, readBookLayout(p, it)) } ?: shared
            val after = before.change()
            if (before == after) return@edit
            writeScopedTypography(p, after, bookId)
            if (bookId == null || readBookLayout(p, bookId)?.enabled != true || before.raiseHeader != after.raiseHeader) {
                p[Keys.UPDATED_AT] = maxOf(System.currentTimeMillis(), (p[Keys.UPDATED_AT] ?: 0L) + 1)
            }
        }
    }
    internal fun bookLayout(bookId: String) = store.data.map { readBookLayout(it, bookId) }
    internal fun bookSimplifiedChinese(bookId: String) =
        store.data.map { it[bookSimplifiedChineseKey(bookId)] == true }.distinctUntilChanged()
    internal suspend fun setBookSimplifiedChinese(bookId: String, enabled: Boolean) {
        val key = bookSimplifiedChineseKey(bookId)
        store.edit { prefs ->
            if (enabled) prefs[key] = true else prefs.remove(key)
        }
    }
    internal suspend fun setBookLayoutEnabled(bookId: String, enabled: Boolean) {
        store.edit { p ->
            val previous = readBookLayout(p, bookId)
            if ((previous?.enabled ?: false) == enabled) return@edit
            val layout = previous?.copy(enabled = enabled)
                ?: BookLayout.capture(enabled, readSettings(p, darkActive.value))
            saveBookLayout(p, bookId, layout)
        }
    }
    internal fun applyBookLayout(shared: ReaderSettings, layout: BookLayout?): ReaderSettings {
        if (layout?.enabled != true) return shared
        return layout.applyTo(shared).let { settings ->
            if (fontAvailable(settings.fontId)) settings else settings.copy(fontId = shared.fontId)
        }
    }
    private fun writeScopedTypography(p: MutablePreferences, settings: ReaderSettings, bookId: String?) {
        val layout = bookId?.let { readBookLayout(p, it) }
        if (bookId != null && layout?.enabled == true) {
            val previous = applyBookLayout(readSettings(p, darkActive.value), layout)
            val fontId = if (settings.fontId == previous.fontId) layout.scheme.fontId else settings.fontId
            val updated = BookLayout.capture(layout.enabled, settings.copy(fontId = fontId), layout.updatedAt)
            if (layout != updated) saveBookLayout(p, bookId, updated)
        } else {
            writeTypography(p, settings)
        }
    }
    private fun readBookLayout(p: Preferences, bookId: String): BookLayout? =
        p[bookLayoutKey(bookId)]?.let(::decodeBookLayout)
    private fun saveBookLayout(p: MutablePreferences, bookId: String, layout: BookLayout) {
        val stamp = maxOf(System.currentTimeMillis(), layout.updatedAt + 1, (p[Keys.BOOK_LAYOUTS_CHANGED_AT] ?: 0L) + 1)
        p[bookLayoutKey(bookId)] = Json.encodeToString(layout.copy(updatedAt = stamp))
        p[Keys.BOOK_LAYOUTS_CHANGED_AT] = stamp
    }
    private fun writeTypography(p: MutablePreferences, settings: ReaderSettings) {
        p[Keys.FONT_SIZE] = settings.fontSizeSp
        p[Keys.TITLE_SCALE] = settings.titleScale
        settings.titleTopSpacingDp?.let { p[Keys.TITLE_TOP_SPACING] = it }
            ?: p.remove(Keys.TITLE_TOP_SPACING)
        writeHeaderTopSpacing(p, settings.headerTopSpacingDp)
        p[Keys.FONT_ID] = settings.fontId
        p[Keys.BODY_FONT_WEIGHT] = settings.bodyFontWeight
        p[Keys.LINE_SPACING] = settings.lineSpacingMult
        p[Keys.PARA_SPACING] = settings.paragraphSpacingEm
        p[Keys.MARGIN_H] = settings.marginHorizontalDp
        p[Keys.MARGIN_V] = settings.marginVerticalDp
        p[Keys.FIRST_LINE_INDENT] = settings.firstLineIndentEm
        p[Keys.JUSTIFY] = settings.justify
        p[Keys.LETTER_SPACING] = settings.letterSpacingEm
    }
    suspend fun selectPaper(themeId: String) {
        val dark = darkActive.value
        store.edit { p ->
            ReaderPaperPrefs.select(p, dark, themeId)
            p[Keys.UPDATED_AT] = maxOf(System.currentTimeMillis(), (p[Keys.UPDATED_AT] ?: 0L) + 1)
        }
    }
    suspend fun savePaperColor(theme: ReaderTheme) {
        val dark = darkActive.value
        store.edit { p ->
            if (theme.id == ReaderTheme.CUSTOM_ID) ReaderPaperPrefs.saveCustom(p, dark, theme)
            else ReaderPaperPrefs.savePreset(p, theme)
            p[Keys.UPDATED_AT] = maxOf(System.currentTimeMillis(), (p[Keys.UPDATED_AT] ?: 0L) + 1)
        }
    }
    suspend fun resetReaderSettings(bookId: String? = null) {
        val bookKeys = listOfNotNull(bookId?.let(::bookLayoutKey), bookId?.let(::bookSimplifiedChineseKey))
        store.edit { p ->
            val removable = p.asMap().keys.filter { key ->
                key in bookKeys || key.name in RESETTABLE_SETTING_KEYS || key.name.startsWith("paper_")
            }
            removable.forEach { p.remove(it) }
            val now = System.currentTimeMillis()
            p[Keys.UPDATED_AT] = maxOf(now, (p[Keys.UPDATED_AT] ?: 0L) + 1)
            p[Keys.BOOK_LAYOUTS_CHANGED_AT] = maxOf(now, (p[Keys.BOOK_LAYOUTS_CHANGED_AT] ?: 0L) + 1)
        }
    }
}
private val RESETTABLE_SETTING_KEYS: Set<String> = with(ReaderPrefs.Keys) {
    listOf(
        FONT_SIZE, TITLE_SCALE, TITLE_TOP_SPACING, HEADER_TOP_SPACING, HEADER_TOP_OFFSET,
        LINE_SPACING, PARA_SPACING, MARGIN_H, MARGIN_V,
        THEME, CUSTOM_BG, CUSTOM_TEXT, THEME_DAY, THEME_NIGHT,
        CUSTOM_DAY_BG, CUSTOM_DAY_TEXT, CUSTOM_NIGHT_BG, CUSTOM_NIGHT_TEXT,
        FLIP, FLIP_DIR, BRIGHTNESS, SCREEN_ORIENTATION,
        KEEP_SCREEN_ON, SHOW_BOOK_TEXT_COLOR, SHOW_STATUS_BAR, PINCH_FONT_SIZE,
        VOLUME_KEY_FLIP, SHOW_IMAGES, LOCAL_SHOW_IMAGES, FONT_ID,
        BODY_FONT_WEIGHT, FIRST_LINE_INDENT, JUSTIFY, LETTER_SPACING,
    ).map { it.name }.toSet()
}
private fun writeHeaderTopSpacing(p: MutablePreferences, spacing: Float?) {
    val keys = ReaderPrefs.Keys
    if (spacing == null) {
        p.remove(keys.HEADER_TOP_SPACING)
        p.remove(keys.HEADER_TOP_OFFSET)
    } else {
        p[keys.HEADER_TOP_SPACING] = spacing.coerceAtLeast(0f)
        p[keys.HEADER_TOP_OFFSET] = spacing.coerceAtMost(0f)
    }
}
internal object ReaderPaperPrefs {
    private val keys = ReaderPrefs.Keys
    private val presetBackgroundKeys = ReaderTheme.ALL.associate { it.id to longPreferencesKey("paper_${it.id}_bg") }
    private val presetTextKeys = ReaderTheme.ALL.associate { it.id to longPreferencesKey("paper_${it.id}_text") }
    private val presetColorKeys = presetBackgroundKeys.values + presetTextKeys.values
    fun presets(p: Preferences): Map<String, ReaderTheme> = buildMap {
        for (preset in ReaderTheme.ALL) {
            val background = p[presetBackgroundKeys.getValue(preset.id)]
            val textColor = p[presetTextKeys.getValue(preset.id)]
            if (background == null && textColor == null) continue
            val paper = background ?: preset.background
            put(preset.id, if (textColor == null) preset.withPaperBackground(paper) else preset.withPaperColors(paper, textColor))
        }
    }
    fun custom(p: Preferences, dark: Boolean): ReaderTheme {
        val bg = if (dark) p[keys.CUSTOM_NIGHT_BG] else p[keys.CUSTOM_DAY_BG] ?: p[keys.CUSTOM_BG]
        val text = if (dark) p[keys.CUSTOM_NIGHT_TEXT] else p[keys.CUSTOM_DAY_TEXT] ?: p[keys.CUSTOM_TEXT]
        return if (bg != null && text != null) ReaderTheme.custom(bg, text) else ReaderTheme.DEFAULT_CUSTOM
    }
    fun active(
        p: Preferences,
        dark: Boolean,
        custom: ReaderTheme = custom(p, dark),
        presets: Map<String, ReaderTheme> = presets(p),
    ): ReaderTheme {
        val id = if (dark) p[keys.THEME_NIGHT] else p[keys.THEME_DAY] ?: p[keys.THEME]
        if (id == ReaderTheme.CUSTOM_ID) return custom
        val preset = ReaderTheme.ALL.firstOrNull { it.id == id } ?: if (dark) ReaderTheme.NIGHT else ReaderTheme.PAPER
        return presets[preset.id] ?: preset
    }
    fun select(p: MutablePreferences, dark: Boolean, themeId: String) {
        if (themeId == ReaderTheme.CUSTOM_ID) saveCustom(p, dark, custom(p, dark))
        p[if (dark) keys.THEME_NIGHT else keys.THEME_DAY] = themeId
    }
    fun saveCustom(p: MutablePreferences, dark: Boolean, theme: ReaderTheme) {
        p[if (dark) keys.CUSTOM_NIGHT_BG else keys.CUSTOM_DAY_BG] = theme.background
        p[if (dark) keys.CUSTOM_NIGHT_TEXT else keys.CUSTOM_DAY_TEXT] = theme.textColor
    }
    fun savePreset(p: MutablePreferences, theme: ReaderTheme) {
        val preset = theme.basePaperPreset ?: return
        val backgroundKey = presetBackgroundKeys.getValue(theme.id)
        val textKey = presetTextKeys.getValue(theme.id)
        if (theme.background == preset.background) p.remove(backgroundKey)
        else p[backgroundKey] = theme.background
        if (theme.textColor == preset.withPaperBackground(theme.background).textColor) p.remove(textKey)
        else p[textKey] = theme.textColor
    }
}
