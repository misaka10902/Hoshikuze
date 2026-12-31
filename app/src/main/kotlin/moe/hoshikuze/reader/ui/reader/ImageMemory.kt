package moe.hoshikuze.reader.ui.reader
import android.content.ComponentCallbacks2
import coil3.memory.MemoryCache
private const val MIB = 1024 * 1024
internal data class ImageBudget(val covers: Long, val perReader: Int)
internal fun imageBudget(heapBytes: Long, readers: Int, background: Boolean): ImageBudget {
    val covers = (heapBytes / 10).coerceIn(1L, 48L * MIB)
    if (background) return ImageBudget((covers / 4).coerceIn(1L, 4L * MIB), 0)
    if (readers == 0) return ImageBudget(covers, 0)
    val illustrations = minOf(heapBytes / 8, 36L * MIB)
    return ImageBudget((covers / 2).coerceIn(1L, 12L * MIB), (illustrations / readers).toInt())
}
internal object ImageMemory {
    private val heap = Runtime.getRuntime().maxMemory()
    private var coverCache: MemoryCache? = null
    private val readers = mutableSetOf<ReaderImages>()
    private var inBackground = false
    @Synchronized
    fun newCoverCache(): MemoryCache = MemoryCache.Builder()
        .maxSizeBytes(imageBudget(heap, readers.size, inBackground).covers)
        .build()
        .also { coverCache = it }
    @Synchronized
    fun reading(reader: ReaderImages, active: Boolean) {
        if (active) {
            if (!readers.add(reader)) return
        } else {
            if (!readers.remove(reader)) return
            reader.resizeCache(0)
        }
        rebalance()
    }
    @Synchronized
    fun foreground() {
        inBackground = false
        rebalance()
    }
    @Synchronized
    fun background() {
        inBackground = true
        rebalance()
    }
    @Suppress("DEPRECATION")
    @Synchronized
    fun trim(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                coverCache?.clear()
                readers.forEach { it.trimCache(critical = true) }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                coverCache?.trimToSize(imageBudget(heap, readers.size, background = true).covers)
                readers.forEach { it.trimCache(critical = true) }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                coverCache?.let { it.trimToSize(it.size / 2) }
                readers.forEach { it.trimCache(critical = false) }
            }
        }
    }
    private fun rebalance() {
        val budget = imageBudget(heap, readers.size, inBackground)
        coverCache?.maxSize = budget.covers
        readers.forEach { it.resizeCache(budget.perReader) }
    }
}
