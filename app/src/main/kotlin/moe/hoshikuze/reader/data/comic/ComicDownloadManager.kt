package moe.hoshikuze.reader.data.comic
import android.content.Context
import android.net.Uri
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
enum class ComicDownloadState { QUEUED, RUNNING, PAUSED, DONE, FAILED }
data class ComicDownloadTask(
    val chapterId: String,
    val done: Int = 0,
    val total: Int = 0,
    val state: ComicDownloadState = ComicDownloadState.QUEUED,
    val error: String? = null,
)
@Serializable
data class ComicDownloadRecord(
    val comicId: String,
    val title: String,
    val chapterId: String,
    val chapterNumber: Int = 0,
    val author: String = "",
    val coverUrl: String = "",
    val updatedAt: Long = 0L,
)
data class ComicDownloadedBook(
    val comicId: String,
    val title: String,
    val author: String,
    val coverUrl: String,
    val chapterCount: Int,
    val doneCount: Int,
    val runningCount: Int,
    val pausedCount: Int,
    val failed: Boolean,
    val bytes: Long,
) {
    val waiting: Boolean get() = runningCount > 0
    val allDone: Boolean get() = doneCount >= chapterCount && chapterCount > 0
}
class ComicDownloadManager(
    context: Context,
    private val repo: ComicRepository,
) {
    private val root = File(context.filesDir, ROOT_DIR)
    private val catalogPrefs = context.getSharedPreferences(CATALOG_PREFS, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queue = Channel<ComicChapter>(Channel.UNLIMITED)
    private val _tasks = MutableStateFlow<Map<String, ComicDownloadTask>>(emptyMap())
    val tasks: StateFlow<Map<String, ComicDownloadTask>> = _tasks.asStateFlow()
    private val _records = MutableStateFlow(readRecords())
    private val _paused = MutableStateFlow<Set<String>>(emptySet())
    val books: StateFlow<List<ComicDownloadedBook>> = combine(_records, _tasks) { records, tasks ->
        records.groupBy { it.comicId }.mapNotNull { (comicId, items) ->
            val first = items.first()
            var done = 0
            var running = 0
            var paused = 0
            var failed = false
            var bytes = 0L
            for (item in items) {
                val task = tasks[item.chapterId]
                when {
                    isDownloaded(item.chapterId) -> {
                        done++
                        bytes += chapterBytes(item.chapterId)
                    }
                    task?.state == ComicDownloadState.DONE -> {
                        done++
                        bytes += chapterBytes(item.chapterId)
                    }
                    task?.state == ComicDownloadState.QUEUED || task?.state == ComicDownloadState.RUNNING -> running++
                    task?.state == ComicDownloadState.PAUSED -> paused++
                    task?.state == ComicDownloadState.FAILED -> failed = true
                }
            }
            if (done == 0 && running == 0 && paused == 0 && !failed) return@mapNotNull null
            ComicDownloadedBook(
                comicId = comicId,
                title = first.title,
                author = first.author,
                coverUrl = first.coverUrl,
                chapterCount = items.size,
                doneCount = done,
                runningCount = running,
                pausedCount = paused,
                failed = failed,
                bytes = bytes,
            )
        }.sortedByDescending { it.chapterCount }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, emptyList())
    private val http = OkHttpClient.Builder()
        .addInterceptor(JmImages)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()
    init {
        scope.launch {
            for (chapter in queue) download(chapter)
        }
    }
    fun enqueue(chapters: List<ComicChapter>, detail: ComicDetail) {
        val now = System.currentTimeMillis()
        val entries = chapters.map { chapter ->
            ComicDownloadRecord(
                comicId = detail.id,
                title = detail.title,
                chapterId = chapter.id,
                chapterNumber = chapter.number,
                author = detail.authors.firstOrNull()?.name.orEmpty(),
                coverUrl = detail.coverUrl,
                updatedAt = now,
            )
        }
        writeRecords(entries + _records.value.filterNot { it.chapterId in chapters.map(ComicChapter::id).toSet() })
        _paused.update { it - detail.id }
        val current = _tasks.value
        val pending = chapters.filter { chapter ->
            val task = current[chapter.id]
            !isDownloaded(chapter.id) && task?.state != ComicDownloadState.QUEUED && task?.state != ComicDownloadState.RUNNING
        }
        if (pending.isEmpty()) return
        _tasks.update { map ->
            map + pending.associate { it.id to ComicDownloadTask(it.id, state = ComicDownloadState.QUEUED) }
        }
        pending.forEach { queue.trySend(it) }
    }
    fun pauseComic(comicId: String) {
        val ids = _records.value.filter { it.comicId == comicId }.mapTo(HashSet()) { it.chapterId }
        _paused.update { it + comicId }
        _tasks.update { map ->
            map.mapValues { (id, task) ->
                if (id in ids && (task.state == ComicDownloadState.QUEUED || task.state == ComicDownloadState.RUNNING)) {
                    task.copy(state = ComicDownloadState.PAUSED)
                } else task
            }
        }
    }
    fun resumeComic(comicId: String) {
        val records = _records.value.filter { it.comicId == comicId }
        _paused.update { it - comicId }
        val pending = records.filterNot { isDownloaded(it.chapterId) || _tasks.value[it.chapterId]?.state == ComicDownloadState.DONE }
        if (pending.isEmpty()) return
        _tasks.update { map ->
            map + pending.associate { it.chapterId to ComicDownloadTask(it.chapterId, state = ComicDownloadState.QUEUED) }
        }
        pending.forEach { record ->
            queue.trySend(ComicChapter(record.chapterId, record.chapterNumber, ""))
        }
    }
    fun deleteComic(comicId: String) {
        val ids = _records.value.filter { it.comicId == comicId }.mapTo(HashSet()) { it.chapterId }
        writeRecords(_records.value.filterNot { it.comicId == comicId })
        _tasks.update { map -> map.filterKeys { it !in ids } }
        ids.forEach { chapterDir(it).deleteRecursively() }
    }
    fun isDownloaded(chapterId: String): Boolean = localUrls(chapterId) != null
    fun localUrls(chapterId: String): List<String>? {
        val dir = chapterDir(chapterId)
        val index = File(dir, INDEX_FILE)
        if (!index.isFile) return null
        val names = runCatching {
            JsonFormat.decodeFromString(ListSerializer(String.serializer()), index.readText())
        }.getOrNull() ?: return null
        if (names.isEmpty()) return null
        val files = names.map { File(dir, it) }
        if (files.any { !it.isFile }) return null
        return files.map { Uri.fromFile(it).toString() }
    }
    private fun chapterBytes(chapterId: String): Long =
        chapterDir(chapterId).walkTopDown().filter { it.isFile }.sumOf { it.length() }
    private fun comicIdOf(chapterId: String): String? =
        _records.value.firstOrNull { it.chapterId == chapterId }?.comicId
    private suspend fun download(chapter: ComicChapter) {
        val comicId = comicIdOf(chapter.id)
        if (comicId != null && comicId in _paused.value) {
            update(chapter.id) { it.copy(state = ComicDownloadState.PAUSED) }
            return
        }
        val target = chapterDir(chapter.id)
        val temp = File(target.parentFile, target.name + TEMP_SUFFIX)
        try {
            update(chapter.id) { it.copy(state = ComicDownloadState.RUNNING, error = null) }
            temp.deleteRecursively()
            temp.mkdirs()
            val urls = repo.chapterImages(chapter.id).getOrThrow().urls
            update(chapter.id) { it.copy(total = urls.size, done = 0) }
            val cursor = AtomicInteger(0)
            val finished = AtomicInteger(0)
            coroutineScope {
                repeat(minOf(PAGE_CONCURRENCY, urls.size)) {
                    launch(Dispatchers.IO) {
                        while (true) {
                            if (comicId != null && comicId in _paused.value) break
                            val index = cursor.getAndIncrement()
                            if (index >= urls.size) break
                            val bytes = fetch(urls[index])
                            File(temp, pageName(index)).writeBytes(bytes)
                            val done = finished.incrementAndGet()
                            update(chapter.id) { it.copy(done = done) }
                        }
                    }
                }
            }
            if (comicId != null && comicId in _paused.value) {
                temp.deleteRecursively()
                update(chapter.id) { it.copy(state = ComicDownloadState.PAUSED) }
                return
            }
            val names = urls.indices.map(::pageName)
            File(temp, INDEX_FILE).writeText(
                JsonFormat.encodeToString(ListSerializer(String.serializer()), names),
            )
            target.deleteRecursively()
            if (!temp.renameTo(target)) {
                temp.copyRecursively(target, overwrite = true)
                temp.deleteRecursively()
            }
            update(chapter.id) {
                it.copy(state = ComicDownloadState.DONE, done = urls.size, total = urls.size)
            }
        } catch (e: CancellationException) {
            temp.deleteRecursively()
            throw e
        } catch (e: Exception) {
            temp.deleteRecursively()
            update(chapter.id) {
                it.copy(state = ComicDownloadState.FAILED, error = e.message ?: "下载失败")
            }
        }
    }
    private suspend fun fetch(url: String): ByteArray {
        var last: Throwable? = null
        repeat(RETRY_COUNT) { attempt ->
            try {
                val builder = Request.Builder().url(url).get()
                CopyMangaImageHeaders.forEach { (key, value) -> builder.header(key, value) }
                http.newCall(builder.build()).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                    return response.body.bytes()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                last = e
                if (attempt < RETRY_COUNT - 1) delay(RETRY_DELAY_MILLIS)
            }
        }
        throw last ?: IllegalStateException("下载失败")
    }
    private fun update(chapterId: String, transform: (ComicDownloadTask) -> ComicDownloadTask) {
        _tasks.update { map ->
            val task = map[chapterId] ?: ComicDownloadTask(chapterId)
            map + (chapterId to transform(task))
        }
    }
    private fun readRecords(): List<ComicDownloadRecord> =
        catalogPrefs.getString(KEY_RECORDS, null)?.let { raw ->
            runCatching { JsonFormat.decodeFromString(ListSerializer(ComicDownloadRecord.serializer()), raw) }.getOrNull()
        }.orEmpty()
    private fun writeRecords(records: List<ComicDownloadRecord>) {
        _records.value = records
        catalogPrefs.edit().putString(KEY_RECORDS, JsonFormat.encodeToString(ListSerializer(ComicDownloadRecord.serializer()), records)).apply()
    }
    private fun chapterDir(chapterId: String): File = File(root, hash(chapterId))
    private fun pageName(index: Int): String = (index + 1).toString().padStart(4, '0') + PAGE_SUFFIX
    private fun hash(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
        return bytes.take(16).joinToString("") { "%02x".format(it) }
    }
    private companion object {
        const val ROOT_DIR = "comic_downloads"
        const val CATALOG_PREFS = "comic_download_catalog"
        const val KEY_RECORDS = "records"
        const val INDEX_FILE = "index.json"
        const val TEMP_SUFFIX = ".tmp"
        const val PAGE_SUFFIX = ".img"
        const val PAGE_CONCURRENCY = 3
        const val RETRY_COUNT = 3
        const val RETRY_DELAY_MILLIS = 800L
        val JsonFormat = Json { ignoreUnknownKeys = true }
    }
}
