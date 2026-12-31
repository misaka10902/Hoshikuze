package moe.hoshikuze.reader.core.parser.txt
import moe.hoshikuze.reader.core.cache.FileBudget
import moe.hoshikuze.reader.core.cache.ReaderFileCaches
import moe.hoshikuze.reader.core.model.BookHandle
import moe.hoshikuze.reader.core.model.BookMetadata
import moe.hoshikuze.reader.core.model.BookParseException
import moe.hoshikuze.reader.core.model.BookParser
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ChapterRef
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.ImageBlob
import moe.hoshikuze.reader.core.model.TocEntry
import moe.hoshikuze.reader.core.util.toHex
import java.io.File
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
class TxtParser(
    private val splitConfig: TxtChapterSplitter.Config = TxtChapterSplitter.Config(),
    private val cacheDir: File? = null,
) : BookParser {
    override fun sniff(file: File): Boolean {
        if (!file.extension.equals("txt", ignoreCase = true)) return false
        return file.isFile && file.length() > 0
    }
    override fun open(file: File): BookHandle {
        val title = file.nameWithoutExtension
        val dir = cacheDir ?: return decode(file).let { (text, splits) -> TxtBookHandle(title, text, splits) }
        val cache = TxtCache(dir, file, splitConfig)
        val pin = ReaderFileCaches.text.pin(cache.keyFile)
        var cached: CachedTxtBookHandle? = null
        try {
            synchronized(pin.lock) {
                val hit = cache.load()
                if (hit != null) {
                    return CachedTxtBookHandle(title, hit.first, hit.second, pin).also { cached = it }
                }
                val (text, splits) = decode(file)
                val body = cache.save(text, splits) ?: return TxtBookHandle(title, text, splits)
                return CachedTxtBookHandle(title, body, splits, pin).also { cached = it }
            }
        } finally {
            if (cached == null) pin.close()
        }
    }
    private fun decode(file: File): Pair<String, List<TxtChapterSplitter.Split>> {
        val text = try {
            readText(file)
        } catch (e: Exception) {
            throw BookParseException.Corrupted("读取文件失败: ${file.name}", e)
        }
        val splits = TxtChapterSplitter.split(text, splitConfig)
        if (splits.isEmpty()) throw BookParseException.Corrupted("空文件: ${file.name}")
        return text to splits
    }
    override fun evictCache(file: File) {
        val cache = TxtCache(cacheDir ?: return, file, splitConfig)
        ReaderFileCaches.text.pin(cache.keyFile).use { pin ->
            synchronized(pin.lock) { cache.evict() }
        }
    }
    private fun readText(file: File): String {
        val head = file.inputStream().use { input ->
            val buf = ByteArray(minOf(file.length(), HEAD_BYTES.toLong()).toInt())
            var n = 0
            while (n < buf.size) {
                val r = input.read(buf, n, buf.size - n)
                if (r < 0) break
                n += r
            }
            if (n == buf.size) buf else buf.copyOf(n)
        }
        val charset = EncodingDetector.detect(head)
        val bom = EncodingDetector.bomLength(head)
        val sampleBytes = head.size - bom
        val ratio = if (sampleBytes > 0) String(head, bom, sampleBytes, charset).length.toDouble() / sampleBytes else 1.0
        val capacity = ((file.length() - bom) * minOf(ratio * 1.02, 1.0)).toLong().coerceIn(16, MAX_CAPACITY)
        val sb = StringBuilder(capacity.toInt())
        file.inputStream().buffered().use { input ->
            var skipped = 0L
            while (skipped < bom) {
                val s = input.skip(bom - skipped)
                if (s <= 0) break
                skipped += s
            }
            InputStreamReader(input, charset).use { reader ->
                val buf = CharArray(64 * 1024)
                while (true) {
                    val r = reader.read(buf)
                    if (r < 0) break
                    sb.append(buf, 0, r)
                }
            }
        }
        return sb.toString()
    }
    private companion object {
        const val HEAD_BYTES = 64 * 1024
        const val MAX_CAPACITY = Int.MAX_VALUE - 16L
    }
}
private fun chapterContent(body: String, title: String): ChapterContent {
    val paragraphs = body.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .filterIndexed { i, line -> !(i == 0 && line == title) }
        .map { ContentElement.Paragraph(it) as ContentElement }
        .toList()
    return ChapterContent(paragraphs)
}
private class TxtBookHandle(
    title: String,
    private val text: String,
    private val splits: List<TxtChapterSplitter.Split>,
) : BookHandle {
    override val metadata = BookMetadata(title = title)
    override val chapters: List<ChapterRef> =
        splits.mapIndexed { i, s -> ChapterRef(i, s.title) }
    override val toc: List<TocEntry> =
        splits.mapIndexed { i, s -> TocEntry(s.title, i, level = s.level) }
    override fun loadChapter(index: Int): ChapterContent {
        val split = splits[index]
        return chapterContent(text.substring(split.start, split.end), split.title)
    }
    override fun loadResource(resourceId: String): ImageBlob? = null
    override fun close() {}
}
private class CachedTxtBookHandle(
    title: String,
    textFile: File,
    private val splits: List<TxtChapterSplitter.Split>,
    private val pin: FileBudget.Pin,
) : BookHandle {
    private val channel: FileChannel = FileChannel.open(textFile.toPath(), StandardOpenOption.READ)
    override val metadata = BookMetadata(title = title)
    override val chapters: List<ChapterRef> =
        splits.mapIndexed { i, s -> ChapterRef(i, s.title) }
    override val toc: List<TocEntry> =
        splits.mapIndexed { i, s -> TocEntry(s.title, i, level = s.level) }
    override fun loadChapter(index: Int): ChapterContent {
        val split = splits[index]
        val buf = ByteBuffer.allocate((split.end - split.start) * 2)
        var pos = split.start * 2L
        while (buf.hasRemaining()) {
            val r = channel.read(buf, pos)
            if (r < 0) break
            pos += r
        }
        buf.flip()
        val body = buf.order(ByteOrder.LITTLE_ENDIAN).asCharBuffer().toString()
        return chapterContent(body, split.title)
    }
    override fun loadResource(resourceId: String): ImageBlob? = null
    override fun close() {
        try {
            channel.close()
        } finally {
            pin.close()
        }
    }
}
internal class TxtCache(
    private val dir: File,
    private val source: File,
    config: TxtChapterSplitter.Config,
) {
    private val key = md5(source.absolutePath)
    val keyFile = File(dir, key)
    private val textFile = File(dir, "$key.u16")
    private val indexFile = File(dir, "$key.idx")
    private val fingerprint = listOf(
        config.customPattern?.pattern.orEmpty(),
        config.maxTitleLength,
        config.fallbackSliceChars,
        config.minMatches,
    ).joinToString(",")
    private fun header(charCount: Long): String =
        listOf(FORMAT, source.length(), source.lastModified(), escape(fingerprint), charCount).joinToString("\t")
    fun load(): Pair<File, List<TxtChapterSplitter.Split>>? = try {
        loadOrNull()
    } catch (_: Exception) {
        null
    }
    private fun loadOrNull(): Pair<File, List<TxtChapterSplitter.Split>>? {
        if (!indexFile.isFile || !textFile.isFile) return null
        val lines = indexFile.readLines(Charsets.UTF_8)
        val head = lines.firstOrNull()?.split('\t') ?: return null
        val chars = head.getOrNull(4)?.toLongOrNull() ?: return null
        if (lines.first() != header(chars)) return null
        if (textFile.length() != chars * 2) return null
        val splits = lines.drop(1).map { line ->
            val parts = line.split('\t', limit = 4)
            TxtChapterSplitter.Split(
                title = unescape(parts[3]),
                start = parts[1].toInt(),
                end = parts[2].toInt(),
                level = parts[0].toInt(),
            )
        }
        if (splits.isEmpty() || splits.any { it.start < 0 || it.end > chars || it.start > it.end }) return null
        ReaderFileCaches.touch(indexFile)
        return textFile to splits
    }
    fun save(text: String, splits: List<TxtChapterSplitter.Split>): File? = try {
        dir.mkdirs()
        writeAtomically(textFile) { out ->
            val buf = ByteBuffer.allocate(CHUNK_CHARS * 2).order(ByteOrder.LITTLE_ENDIAN)
            var i = 0
            while (i < text.length) {
                val j = minOf(text.length, i + CHUNK_CHARS)
                buf.clear()
                buf.asCharBuffer().put(text, i, j)
                out.write(buf.array(), 0, (j - i) * 2)
                i = j
            }
        }
        val index = buildString {
            append(header(text.length.toLong()))
            for (s in splits) {
                append('\n').append(s.level).append('\t').append(s.start).append('\t').append(s.end)
                append('\t').append(escape(s.title))
            }
        }
        writeAtomically(indexFile) { out -> out.write(index.toByteArray(Charsets.UTF_8)) }
        ReaderFileCaches.text.written(textFile.length() + indexFile.length())
        textFile
    } catch (_: Exception) {
        evict()
        null
    }
    fun evict() {
        indexFile.delete()
        textFile.delete()
    }
    private fun writeAtomically(target: File, write: (java.io.OutputStream) -> Unit) {
        val tmp = File.createTempFile("txt", ".part", dir)
        try {
            tmp.outputStream().buffered().use(write)
            if (!tmp.renameTo(target)) {
                target.delete()
                check(tmp.renameTo(target)) { "改名失败: ${target.name}" }
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }
    private companion object {
        const val FORMAT = "TXT1"
        const val CHUNK_CHARS = 64 * 1024
        fun md5(s: String): String =
            MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).toHex()
        fun escape(s: String): String =
            s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")
        fun unescape(s: String): String = buildString(s.length) {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    when (s[i + 1]) {
                        't' -> append('\t')
                        'n' -> append('\n')
                        'r' -> append('\r')
                        else -> append(s[i + 1])
                    }
                    i += 2
                } else {
                    append(c)
                    i++
                }
            }
        }
    }
}
