package moe.hoshikuze.reader.data.prefs
import moe.hoshikuze.reader.data.comic.ComicSource
import moe.hoshikuze.reader.data.comic.SourceSelection
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import moe.hoshikuze.reader.ui.bookshelf.BookshelfLayout
import moe.hoshikuze.reader.ui.theme.AppThemes
import moe.hoshikuze.reader.ui.theme.ThemeConfig
import moe.hoshikuze.reader.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
private val Context.appDataStore by preferencesDataStore(
    name = "app_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)
class AppPrefs(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    internal object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_LIGHT = stringPreferencesKey("theme_light")
        val THEME_DARK = stringPreferencesKey("theme_dark")
        val TEXT_SELECTION = booleanPreferencesKey("text_selection_enabled")
        val BOOKSHELF_LAYOUT = stringPreferencesKey("bookshelf_layout")
        val HIDDEN_REQUIRE_AUTH = booleanPreferencesKey("hidden_require_auth")
        val PREDICTIVE_BACK = booleanPreferencesKey("predictive_back")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val ENABLED_SOURCES = stringSetPreferencesKey("enabled_comic_sources")
        val COMIC_SOURCE = stringPreferencesKey("comic_source")
        val DEVICE_ID = stringPreferencesKey("local_device_id")
        val UPDATED_AT = longPreferencesKey("settings_updated_at")
    }
    private suspend fun editTouched(block: (MutablePreferences) -> Unit) {
        context.appDataStore.edit { p ->
            block(p)
            p[Keys.UPDATED_AT] = maxOf(System.currentTimeMillis(), (p[Keys.UPDATED_AT] ?: 0L) + 1)
        }
    }
    private fun resolveThemeConfig(p: Preferences): ThemeConfig {
        return ThemeConfig(
            mode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            lightPreset = p[Keys.THEME_LIGHT] ?: AppThemes.HYPEROS,
            darkPreset = p[Keys.THEME_DARK] ?: AppThemes.HYPEROS,
        )
    }
    val textSelectionEnabled: Flow<Boolean> = context.appDataStore.data.map { p ->
        p[Keys.TEXT_SELECTION] ?: true
    }
    suspend fun setTextSelectionEnabled(on: Boolean) {
        editTouched { it[Keys.TEXT_SELECTION] = on }
    }
    val searchHistory: Flow<List<String>> = context.appDataStore.data
        .map { p -> p[Keys.SEARCH_HISTORY] }
        .distinctUntilChanged()
        .map(::decodeSearchHistory)
    suspend fun addSearchHistory(keyword: String) {
        context.appDataStore.edit { p ->
            val next = pushSearchHistory(decodeSearchHistory(p[Keys.SEARCH_HISTORY]), keyword)
            p[Keys.SEARCH_HISTORY] = next.joinToString("\n")
        }
    }
    suspend fun removeSearchHistory(keyword: String) {
        context.appDataStore.edit { p ->
            val next = decodeSearchHistory(p[Keys.SEARCH_HISTORY]) - keyword
            if (next.isEmpty()) p.remove(Keys.SEARCH_HISTORY)
            else p[Keys.SEARCH_HISTORY] = next.joinToString("\n")
        }
    }
    suspend fun clearSearchHistory() {
        context.appDataStore.edit { it.remove(Keys.SEARCH_HISTORY) }
    }
    val bookshelfLayout: Flow<BookshelfLayout> = context.appDataStore.data.map { p ->
        p[Keys.BOOKSHELF_LAYOUT]
            ?.let { runCatching { BookshelfLayout.valueOf(it) }.getOrNull() }
            ?: BookshelfLayout.GRID
    }
    suspend fun setBookshelfLayout(layout: BookshelfLayout) {
        editTouched { it[Keys.BOOKSHELF_LAYOUT] = layout.name }
    }
    val hiddenRequireAuth: Flow<Boolean> = context.appDataStore.data.map { p ->
        p[Keys.HIDDEN_REQUIRE_AUTH] ?: false
    }
    suspend fun setHiddenRequireAuth(on: Boolean) {
        context.appDataStore.edit { it[Keys.HIDDEN_REQUIRE_AUTH] = on }
    }
    val predictiveBack: Flow<Boolean> = context.appDataStore.data.map { p ->
        p[Keys.PREDICTIVE_BACK] ?: false
    }
    suspend fun setPredictiveBack(on: Boolean) {
        editTouched { it[Keys.PREDICTIVE_BACK] = on }
    }
    private fun selection(p: Preferences) =
        SourceSelection.restore(p[Keys.ENABLED_SOURCES], p[Keys.COMIC_SOURCE])
    private val sourceSelection = context.appDataStore.data.map(::selection).distinctUntilChanged()
    val enabledSourcesState = sourceSelection.map { it.enabled }.warm()
    val comicSource = sourceSelection.map { it.active }
    suspend fun setComicSource(source: ComicSource) {
        editTouched { p ->
            if (source in selection(p).enabled) p[Keys.COMIC_SOURCE] = source.id
        }
    }
    suspend fun toggleComicSource(source: ComicSource) {
        editTouched { p ->
            val next = selection(p).toggle(source)
            p[Keys.ENABLED_SOURCES] = next.enabled.map { it.id }.toSet()
            p[Keys.COMIC_SOURCE] = next.active.id
        }
    }
    suspend fun localDeviceId(): String {
        val existing = context.appDataStore.data.first()[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = java.util.UUID.randomUUID().toString()
        context.appDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }
    val themeConfig: Flow<ThemeConfig> = context.appDataStore.data.map(::resolveThemeConfig)
    val themeState: StateFlow<ThemeConfig?> = themeConfig
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)
    suspend fun setThemeConfig(config: ThemeConfig) {
        editTouched { p ->
            p[Keys.THEME_MODE] = config.mode.name
            p[Keys.THEME_LIGHT] = config.lightPreset
            p[Keys.THEME_DARK] = config.darkPreset
        }
    }
    private fun <T> Flow<T>.warm(): StateFlow<T?> = stateIn(scope, SharingStarted.Eagerly, null)
    val bookshelfLayoutState: StateFlow<BookshelfLayout?> = bookshelfLayout.warm()
    val predictiveBackState: StateFlow<Boolean?> = predictiveBack.warm()
    val comicSourceState: StateFlow<ComicSource?> = comicSource.warm()
    companion object {
        const val SEARCH_HISTORY_MAX = 20
    }
}
private fun decodeSearchHistory(raw: String?): List<String> =
    raw?.split('\n')?.filter { it.isNotBlank() }.orEmpty()
fun normalizeSearchKeyword(raw: String): String = raw.trim().replace(WHITESPACE_RUN, " ")
private val WHITESPACE_RUN = Regex("\\s+")
internal fun pushSearchHistory(
    history: List<String>,
    keyword: String,
    max: Int = AppPrefs.SEARCH_HISTORY_MAX,
): List<String> {
    val k = normalizeSearchKeyword(keyword)
    if (k.isEmpty()) return history
    return (listOf(k) + history.filter { it != k }).take(max)
}
