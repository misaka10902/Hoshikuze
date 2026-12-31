package moe.hoshikuze.reader.core.cache
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.util.PriorityQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
private const val MIB = 1024L * 1024
private const val LOW_SPACE_BYTES = 256 * MIB
private const val TOUCH_INTERVAL_MS = 60 * 60 * 1000L
object ReaderFileCaches {
    data class Usage(val bytes: Long, val files: Int)
    data class Snapshot(val text: Usage)
    internal val text = FileBudget(128 * MIB, 512, batch = 8, paired = true)
    fun stats(cacheDir: File) = Snapshot(text.stats(cacheDir.resolve("txt")))
    fun trim(cacheDir: File) {
        text.trim(cacheDir.resolve("txt"))
    }
    suspend fun maintain(cacheDir: File) = coroutineScope {
        launch { text.maintain(cacheDir.resolve("txt")) }
    }
    internal fun touch(file: File) {
        val now = System.currentTimeMillis()
        if (now - file.lastModified() >= TOUCH_INTERVAL_MS) file.setLastModified(now)
    }
}
internal class FileBudget(
    private val bytes: Long,
    private val files: Int,
    private val batch: Int,
    private val paired: Boolean = false,
) {
    internal class Slot(var references: Int = 0, var retry: Boolean = false)
    private val active = mutableMapOf<File, Slot>()
    private val work = Channel<Unit>(Channel.CONFLATED)
    private var writes = 0
    private var growth = 0L
    inner class Pin(private val key: File, val lock: Slot) : Closeable {
        private val closed = AtomicBoolean()
        override fun close() {
            if (!closed.compareAndSet(false, true)) return
            synchronized(active) {
                if (--lock.references == 0) {
                    active.remove(key)
                    if (lock.retry) work.trySend(Unit)
                }
            }
        }
    }
    fun pin(key: File): Pin = synchronized(active) {
        val slot = active.getOrPut(key) { Slot() }
        slot.references++
        Pin(key, slot)
    }
    @Synchronized
    fun written(size: Long) {
        growth += size
        if (++writes >= batch || growth >= 8 * MIB) {
            writes = 0
            growth = 0
            work.trySend(Unit)
        }
    }
    suspend fun maintain(dir: File) {
        trim(dir)
        for (signal in work) {
            delay(3000)
            work.tryReceive()
            trim(dir)
        }
    }
    fun stats(dir: File): ReaderFileCaches.Usage {
        var count = 0
        var sum = 0L
        visit(dir) {
            count += it.count
            sum += it.bytes
        }
        return ReaderFileCaches.Usage(sum, count)
    }
    private val sweeping = AtomicBoolean()
    fun trim(dir: File, usableSpace: Long = dir.usableSpace) {
        if (!sweeping.compareAndSet(false, true)) {
            work.trySend(Unit)
            return
        }
        try {
            val divisor = if (usableSpace < LOW_SPACE_BYTES) 4 else 1
            val byteLimit = bytes / divisor
            val fileLimit = files / divisor
            val recent = PriorityQueue(compareBy<Entry> { it.touched }.thenBy { it.key.name })
            var total = 0L
            var count = 0
            visit(dir) { entry ->
                if (entry.bytes > byteLimit || paired && entry.count != 2) {
                    removeIfIdle(entry)
                    return@visit
                }
                recent.add(entry)
                total += entry.bytes
                count += entry.count
                while (total > byteLimit || count > fileLimit) {
                    val victim = recent.remove()
                    total -= victim.bytes
                    count -= victim.count
                    removeIfIdle(victim)
                }
            }
        } finally {
            sweeping.set(false)
        }
    }
    private data class Entry(
        val key: File,
        val first: File,
        val second: File?,
        val bytes: Long = first.length() + (second?.length() ?: 0),
        val touched: Long = maxOf(first.lastModified(), second?.lastModified() ?: 0),
    ) {
        val count get() = if (second == null) 1 else 2
    }
    private inline fun visit(dir: File, consume: (Entry) -> Unit) {
        if (!dir.isDirectory || Files.isSymbolicLink(dir.toPath())) return
        try {
            Files.newDirectoryStream(dir.toPath()).use { stream ->
                for (path in stream) {
                    val file = path.toFile()
                    val name = file.name
                    val key = if (paired) name.substringBeforeLast('.') else name
                    if (key.length != (if (paired) 32 else 64) || key.any { it !in '0'..'9' && it !in 'a'..'f' }) continue
                    if (!file.isFile || Files.isSymbolicLink(path)) continue
                    if (!paired) {
                        consume(Entry(file, file, null))
                        continue
                    }
                    val index = File(dir, "$key.idx")
                    val body = File(dir, "$key.u16")
                    if (file == body && !index.exists()) {
                        consume(Entry(File(dir, key), body, null))
                    } else if (file == index && !Files.isSymbolicLink(body.toPath())) {
                        consume(Entry(File(dir, key), index, body.takeIf { it.isFile }))
                    }
                }
            }
        } catch (_: IOException) {
        } catch (_: DirectoryIteratorException) {
        }
    }
    private fun removeIfIdle(entry: Entry): Unit = synchronized(active) {
        val slot = active[entry.key]
        if (slot != null) {
            slot.retry = true
            return@synchronized
        }
        if (paired && entry.second == null) {
            val ext = if (entry.first.extension == "idx") "u16" else "idx"
            if (File(entry.key.path + "." + ext).exists()) return@synchronized
        }
        if (entry != Entry(entry.key, entry.first, entry.second)) return@synchronized
        if (entry.first.delete()) entry.second?.delete()
    }
}
