package moe.hoshikuze.reader.ui.reader
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.reader.api.ReaderBookSource
import moe.hoshikuze.reader.reader.paginate.ImageInfo
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.render.RenderablePage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
internal data class ReaderImageKey(val resourceId: String, val width: Int, val height: Int)
internal fun PageItem.ImageBox.imageKey() =
    ReaderImageKey(resourceId, width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1))
internal fun RenderablePage.withImage(key: ReaderImageKey, bitmap: ImageBitmap?, failed: Boolean): RenderablePage {
    var updated: MutableMap<Int, ImageBitmap>? = null
    var failures: MutableSet<Int>? = null
    for (box in spec.items) {
        if (box !is PageItem.ImageBox || box.failed || box.resourceId != key.resourceId || box.imageKey() != key) continue
        val index = box.bitmapKey
        if (bitmap != null && images[index] !== bitmap) {
            (updated ?: images.toMutableMap().also { updated = it })[index] = bitmap
        }
        if ((index in failedImages) != failed && (bitmap != null || index !in images)) {
            val set = failures ?: failedImages.toMutableSet().also { failures = it }
            if (failed) set.add(index) else set.remove(index)
        }
    }
    if (updated == null && failures == null) return this
    return RenderablePage(spec, measured, updated ?: images, header, footer, failures ?: failedImages)
}
internal class ReaderImages {
    private val sizes = ImageMetadata<String, ImageInfo>(512)
    private val undecodable = ImageMetadata<ReaderImageKey, Unit>(128)
    private val permits = Semaphore(MEASURE_PARALLELISM)
    private val bitmaps = object : LruCache<ReaderImageKey, ImageBitmap>(1) {
        override fun sizeOf(key: ReaderImageKey, value: ImageBitmap) = value.asAndroidBitmap().allocationByteCount
    }
    private var hasImages = false
    var visible = false
        set(value) {
            field = value
            if (hasImages) ImageMemory.reading(this, value)
        }
    fun stopCaching() {
        hasImages = false
        ImageMemory.reading(this, active = false)
    }
    fun resizeCache(bytes: Int) {
        bitmaps.resize(bytes.coerceAtLeast(1))
    }
    fun trimCache(critical: Boolean) {
        if (critical) bitmaps.evictAll() else bitmaps.trimToSize(bitmaps.size() / 2)
    }
    suspend fun measure(src: ReaderBookSource, content: ChapterContent): Map<String, ImageInfo> {
        val ids = buildSet {
            for (element in content.elements) {
                when (element) {
                    is ContentElement.Image -> add(element.resourceId)
                    is ContentElement.Paragraph -> element.inlineImages.forEach { add(it.image.resourceId) }
                    else -> Unit
                }
            }
        }
        return measureChapterImages(ids, sizes) { measureOne(src, it) }
    }
    suspend fun retry(src: ReaderBookSource, resourceId: String): Boolean {
        sizes.remove(resourceId)
        val info = measureOne(src, resourceId)
        sizes.put(resourceId, info, failed = info == ImageInfo.Failed)
        return info is ImageInfo.Sized
    }
    fun forgetFailures() {
        sizes.forgetFailures()
        undecodable.forgetFailures()
    }
    private suspend fun measureOne(src: ReaderBookSource, id: String): ImageInfo =
        permits.withPermit {
            val bytes = withTimeoutOrNull(IMAGE_TIMEOUT_MS) { loadBytes(src, id) }
            bytes?.let { withContext(Dispatchers.Default) { boundsOf(it) } } ?: ImageInfo.Failed
        }
    fun bitmap(key: ReaderImageKey): ImageBitmap? = bitmaps.get(key)
    suspend fun decode(
        src: ReaderBookSource,
        key: ReaderImageKey,
        fit: Boolean,
    ): ImageBitmap? {
        if (!hasImages) {
            hasImages = true
            if (visible) ImageMemory.reading(this, active = true)
        }
        bitmaps.get(key)?.let { return it }
        val (resourceId, width, height) = key
        val bytes = withTimeoutOrNull(IMAGE_TIMEOUT_MS) { loadBytes(src, resourceId) }
        val bmp = bytes?.let {
            withContext(Dispatchers.Default) {
                if (fit) decodeFitted(it, width, height) else decodeSampled(it, width, height, exact = true)
            }
        }
        if (bmp == null) {
            undecodable.put(key, Unit, failed = true)
            return null
        }
        return bmp.asImageBitmap().also {
            if (bmp.allocationByteCount <= bitmaps.maxSize()) bitmaps.put(key, it)
        }
    }
    suspend fun decodeForViewer(src: ReaderBookSource, resourceId: String, maxWidth: Int, maxHeight: Int): ImageBitmap? {
        val bytes = loadBytes(src, resourceId) ?: return null
        return withContext(Dispatchers.Default) {
            val bounds = boundsOf(bytes) as? ImageInfo.Sized ?: return@withContext null
            val scale = minOf(1f, maxWidth.toFloat() / bounds.width, maxHeight.toFloat() / bounds.height)
            val w = (bounds.width * scale).toInt().coerceAtLeast(1)
            val h = (bounds.height * scale).toInt().coerceAtLeast(1)
            decodeSampled(bytes, w, h, exact = false)?.asImageBitmap()
        }
    }
    private suspend fun loadBytes(src: ReaderBookSource, id: String): ByteArray? = try {
        src.loadImage(id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
    private companion object {
        const val IMAGE_TIMEOUT_MS = 15_000L
        fun boundsOf(bytes: ByteArray): ImageInfo {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            return if (o.outWidth > 0 && o.outHeight > 0) ImageInfo.Sized(o.outWidth, o.outHeight) else ImageInfo.Failed
        }
        fun decodeFitted(bytes: ByteArray, width: Int, height: Int): Bitmap? {
            val bounds = boundsOf(bytes) as? ImageInfo.Sized ?: return null
            val scale = minOf(1f, width.toFloat() / bounds.width, height.toFloat() / bounds.height)
            return decodeSampled(
                bytes,
                (bounds.width * scale).toInt().coerceAtLeast(1),
                (bounds.height * scale).toInt().coerceAtLeast(1),
                exact = true,
            )
        }
        fun decodeSampled(bytes: ByteArray, width: Int, height: Int, exact: Boolean): Bitmap? = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            when {
                decoded == null -> null
                !exact || (decoded.width == width && decoded.height == height) -> decoded
                else -> Bitmap.createScaledBitmap(decoded, width, height, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            }
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}
