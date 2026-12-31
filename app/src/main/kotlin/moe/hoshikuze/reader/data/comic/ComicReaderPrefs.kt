package moe.hoshikuze.reader.data.comic
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
enum class ComicPageMode(val label: String) {
    SCROLL("上下滚动"),
    LTR("向左翻页"),
    RTL("向右翻页"),
}
enum class ComicImageQuality(val label: String, val scale: Float) {
    HIGH("高", 1f),
    MEDIUM("中", 0.75f),
    LOW("低", 0.5f),
}
enum class ComicBackground(val label: String) {
    FOLLOW("跟随应用设置"),
    LIGHT("浅色"),
    DARK("深色"),
}
data class ComicReaderSettings(
    val pageMode: ComicPageMode = ComicPageMode.SCROLL,
    val imageQuality: ComicImageQuality = ComicImageQuality.HIGH,
    val background: ComicBackground = ComicBackground.FOLLOW,
    val continuousReading: Boolean = true,
    val preloadChapters: Int = 0,
    val showStatus: Boolean = true,
)
class ComicReaderPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("copy_reader_prefs", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ComicReaderSettings> = _settings.asStateFlow()
    private fun load(): ComicReaderSettings = ComicReaderSettings(
        pageMode = runCatching {
            prefs.getString(KEY_MODE, null)?.let {
                if (it == "PAGED") ComicPageMode.LTR else ComicPageMode.valueOf(it)
            }
        }.getOrDefault(ComicPageMode.SCROLL) ?: ComicPageMode.SCROLL,
        imageQuality = runCatching { ComicImageQuality.valueOf(prefs.getString(KEY_QUALITY, null) ?: "") }.getOrDefault(ComicImageQuality.HIGH),
        background = runCatching { ComicBackground.valueOf(prefs.getString(KEY_BACKGROUND, null) ?: "") }.getOrDefault(ComicBackground.FOLLOW),
        continuousReading = prefs.getBoolean(KEY_CONTINUOUS, true),
        preloadChapters = prefs.getInt(KEY_PRELOAD, 0),
        showStatus = prefs.getBoolean(KEY_SHOW_STATUS, true),
    )
    fun update(transform: (ComicReaderSettings) -> ComicReaderSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString(KEY_MODE, next.pageMode.name)
            .putString(KEY_QUALITY, next.imageQuality.name)
            .putString(KEY_BACKGROUND, next.background.name)
            .putBoolean(KEY_CONTINUOUS, next.continuousReading)
            .putInt(KEY_PRELOAD, next.preloadChapters)
            .putBoolean(KEY_SHOW_STATUS, next.showStatus)
            .apply()
    }
    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_QUALITY = "quality"
        const val KEY_BACKGROUND = "background"
        const val KEY_CONTINUOUS = "continuous"
        const val KEY_PRELOAD = "preload_chapters"
        const val KEY_SHOW_STATUS = "show_status"
    }
}
