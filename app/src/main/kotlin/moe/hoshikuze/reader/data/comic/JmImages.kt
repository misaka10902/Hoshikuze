package moe.hoshikuze.reader.data.comic

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest

// Both Coil and the offline downloader consume the same vertically tiled page format.
internal object JmImages : Interceptor {
    private val pixels = Any()
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val path = req.url.pathSegments
        if (req.url.scheme != "https" || path.size < 3 || path[0] != "media" ||
            path[1] !in setOf("albums", "photos")) return chain.proceed(req)
        val request = req.newBuilder()
            .removeHeader("Origin")
            .header("Referer","https://18comic.vip/")
            .header("User-Agent","Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
            .build()
        val response = chain.proceed(request)
        val id = path[2].toIntOrNull()
        if (!response.isSuccessful || path[1] != "photos" || id == null || id < 220980 ||
            path.size != 4 || path.last().endsWith(".gif",true)) return response
        val file = path.last().substringBeforeLast('.')
        val rows = if (id < 268850) 10 else {
            val digest = MessageDigest.getInstance("MD5").digest(("$id$file").toByteArray())
            val digit = "0123456789abcdef"[digest.last().toInt() and 15]
            2 + 2 * (digit.code % (if (id < 421926) 10 else 8))
        }
        val bytes = response.body.use { it.bytes() }
        val result = synchronized(pixels) { render(bytes, rows) }
        return response.newBuilder().removeHeader("Content-Encoding")
            .header("Content-Length",result.size.toString()).header("Content-Type","image/png")
            .body(result.toResponseBody("image/png".toMediaType())).build()
    }

    private fun render(bytes: ByteArray, rows: Int): ByteArray {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
        if (opts.outWidth <= 0 || opts.outHeight !in rows..65535 || opts.outWidth.toLong()*opts.outHeight > 24000000L)
            throw IOException("JM 图片格式或尺寸异常")
        val original = BitmapFactory.decodeByteArray(bytes,0,bytes.size) ?: throw IOException("JM 图片读取失败")
        val w = original.width
        val h = original.height
        val output = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            var y = 0
            for (i in 0 until rows) {
                val end = (i+1)*(h/rows) + h%rows
                canvas.drawBitmap(original,Rect(0,h-end,w,h-y),Rect(0,y,w,end),null)
                y = end
            }
            return ByteArrayOutputStream().use {
                if (!output.compress(Bitmap.CompressFormat.PNG,100,it)) throw IOException("JM 图片写入失败")
                it.toByteArray()
            }
        } finally {
            original.recycle()
            output.recycle()
        }
    }
}
