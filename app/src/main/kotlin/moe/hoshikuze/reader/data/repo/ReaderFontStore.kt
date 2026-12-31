package moe.hoshikuze.reader.data.repo
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.measure.FileFontRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
data class UserFont(val id: String, val label: String, val sizeBytes: Long)
enum class FontImportStage { READING, VALIDATING }
class ReaderFontStore(context: Context) {
    private val resolver = context.contentResolver
    val dir: File = File(context.filesDir, FONTS_DIR)
    val registry = FileFontRegistry(dir)
    private val scanMutex = Mutex()
    private val importMutex = Mutex()
    private val _fonts = MutableStateFlow<List<UserFont>>(emptyList())
    val fonts: StateFlow<List<UserFont>> = _fonts.asStateFlow()
    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { refresh() }
    }
    fun isAvailable(fontId: String): Boolean = fontFileAvailable(dir, fontId)
    private suspend fun refresh() = scanMutex.withLock { _fonts.value = scan() }
    suspend fun import(uri: Uri, onStage: (FontImportStage) -> Unit = {}): Result<UserFont> =
        importMutex.withLock { withContext(Dispatchers.IO) { readFont(uri, onStage) } }
    private suspend fun readFont(uri: Uri, onStage: (FontImportStage) -> Unit): Result<UserFont> {
        var temp: File? = null
        return try {
            dir.mkdirs()
            val (displayName, size) = queryFileInfo(uri)
            val ext = displayName.substringAfterLast('.', "").lowercase()
            if (ext !in FONT_EXTENSIONS) error("只支持 TTF / OTF 字体文件")
            if (size != null && size > MAX_FONT_BYTES) throw fontTooLarge(MAX_FONT_BYTES)
            onStage(FontImportStage.READING)
            val tmp = File.createTempFile("font", ".tmp", dir)
            temp = tmp
            resolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    copyFontBytes(input, out, MAX_FONT_BYTES)
                }
            } ?: error("无法读取所选文件")
            onStage(FontImportStage.VALIDATING)
            if (!isParsableFont(tmp)) error("这不是能用的字体文件")
            currentCoroutineContext().ensureActive()
            val dest = uniqueFile(sanitize(displayName.substringBeforeLast('.')), ext)
            if (!tmp.renameTo(dest)) throw IOException("保存字体失败")
            temp = null
            val font = dest.toUserFont()
            refresh()
            Result.success(font)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            temp?.delete()
        }
    }
    suspend fun delete(font: UserFont) = importMutex.withLock {
        withContext(Dispatchers.IO + NonCancellable) {
            registry.evictAfterDelete(font.id) { deleteFontFile(dir, font.id) }
            refresh()
        }
    }
    private fun scan(): List<UserFont> =
        dir.listFiles { f -> f.isFile && f.extension.lowercase() in FONT_EXTENSIONS }
            .orEmpty()
            .sortedBy { it.name.lowercase() }
            .map { it.toUserFont() }
    private fun File.toUserFont() = UserFont(
        id = ReaderSettings.FONT_FILE_PREFIX + name,
        label = nameWithoutExtension,
        sizeBytes = length(),
    )
    private fun uniqueFile(base: String, ext: String): File {
        var f = File(dir, "$base.$ext")
        var n = 2
        while (f.exists()) f = File(dir, "$base ($n).$ext").also { n++ }
        return f
    }
    private fun isParsableFont(file: File): Boolean = try {
        android.graphics.fonts.Font.Builder(file).build()
        true
    } catch (_: Exception) {
        false
    }
    private fun queryFileInfo(uri: Uri): Pair<String, Long?> =
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val name = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val size = cursor.getColumnIndex(OpenableColumns.SIZE)
            val displayName = if (name >= 0) cursor.getString(name) else null
            val byteCount = if (size >= 0 && !cursor.isNull(size)) cursor.getLong(size) else null
            (displayName ?: "font.ttf") to byteCount
        } ?: ("font.ttf" to null)
    internal companion object {
        private const val FONTS_DIR = "fonts"
        const val MAX_FONT_BYTES = 100L * 1024 * 1024
        fun sanitize(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().ifBlank { "字体" }.take(60)
    }
}
internal suspend fun copyFontBytes(input: java.io.InputStream, output: java.io.OutputStream, limit: Long) {
    require(limit >= 0)
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var copied = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val remaining = limit - copied
        val read = input.read(buffer, 0, if (remaining >= buffer.size) buffer.size else (remaining + 1).toInt())
        if (read < 0) return
        if (read.toLong() > remaining) throw fontTooLarge(limit)
        output.write(buffer, 0, read)
        copied += read
    }
}
private fun fontTooLarge(limit: Long) =
    IOException("字体文件超过 ${limit / 1024 / 1024}MiB导入上限，请选择较小的 TTF 或 OTF 文件。")
internal fun fontFileAvailable(dir: File, fontId: String): Boolean {
    if (!ReaderSettings.isFileFont(fontId)) return true
    return localFontFile(dir, fontId)?.isFile == true
}
internal fun deleteFontFile(dir: File, fontId: String) {
    val file = localFontFile(dir, fontId) ?: throw IOException("字体文件路径无效")
    if (!deleteOwnedFile(file.path, dir) && !Files.notExists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
        throw IOException("无法删除字体文件")
    }
}
private val FONT_EXTENSIONS = setOf("ttf", "otf")
private fun localFontFile(dir: File, fontId: String): File? {
    if (!ReaderSettings.isFileFont(fontId)) return null
    val name = fontId.removePrefix(ReaderSettings.FONT_FILE_PREFIX)
    val file = File(dir, name)
    if (file.name != name || file.extension.lowercase() !in FONT_EXTENSIONS) return null
    return file.takeIf {
        runCatching { it.canonicalFile == File(dir.canonicalFile, name) }.getOrDefault(false)
    }
}
