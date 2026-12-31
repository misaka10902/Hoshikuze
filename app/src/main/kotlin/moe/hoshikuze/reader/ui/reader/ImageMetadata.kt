package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.reader.paginate.ImageInfo
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
internal class ImageMetadata<K, V>(
    private val capacity: Int,
    private val failureTtlMs: Long = 60_000L,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private class Entry<V>(val value: V, val failedAt: Long?)
    private val entries = LinkedHashMap<K, Entry<V>>(16, 0.75f, true)
    @Synchronized
    operator fun get(key: K): V? {
        val entry = entries[key] ?: return null
        if (entry.failedAt != null && nowMs() - entry.failedAt >= failureTtlMs) {
            entries.remove(key)
            return null
        }
        return entry.value
    }
    @Synchronized
    fun put(key: K, value: V, failed: Boolean) {
        entries[key] = Entry(value, if (failed) nowMs() else null)
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }
    @Synchronized
    fun remove(key: K) {
        entries.remove(key)
    }
    @Synchronized
    fun forgetFailures() {
        entries.values.removeAll { it.failedAt != null }
    }
}
internal const val MEASURE_PARALLELISM = 3
internal suspend fun measureChapterImages(
    ids: Set<String>,
    cache: ImageMetadata<String, ImageInfo>,
    timeoutMs: Long = 20_000L,
    measure: suspend (String) -> ImageInfo,
): Map<String, ImageInfo> {
    if (ids.isEmpty()) return emptyMap()
    val result = ConcurrentHashMap<String, ImageInfo>()
    val missing = ids.filter { id ->
        val cached = cache[id]
        if (cached != null) result[id] = cached
        cached == null
    }
    if (missing.isEmpty()) return result
    val next = AtomicInteger()
    val finished = withTimeoutOrNull(timeoutMs) {
        repeat(minOf(missing.size, MEASURE_PARALLELISM)) {
            launch {
                while (true) {
                    val id = missing.getOrNull(next.getAndIncrement()) ?: break
                    val info = measure(id)
                    cache.put(id, info, failed = info == ImageInfo.Failed)
                    result[id] = info
                }
            }
        }
    }
    if (finished == null) {
        for (id in missing) result.putIfAbsent(id, ImageInfo.Failed)
    }
    return result
}
