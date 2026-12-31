package moe.hoshikuze.reader.reader.paginate
sealed interface ImageInfo {
    data class Sized(val width: Int, val height: Int) : ImageInfo
    data class Reserved(val illustrationOnly: Boolean) : ImageInfo
    data object Failed : ImageInfo
}
data class ImageSize(val width: Float, val height: Float)
fun fitImage(info: ImageInfo.Sized, spec: LayoutSpec): ImageSize? {
    if (info.width <= 0 || info.height <= 0) return null
    val w = info.width * spec.density
    val h = info.height * spec.density
    val tiny = spec.fontSizePx * TINY_EM
    if (w <= tiny && h <= tiny) return null
    val maxW = spec.contentWidthPx.toFloat()
    val maxH = spec.contentHeightPx
    if (maxW <= 0f || maxH <= 0f) return null
    var scale = 1f
    if (w * scale > maxW) scale = maxW / w
    if (h * scale > maxH) scale = maxH / h
    return ImageSize((w * scale).coerceAtLeast(1f), (h * scale).coerceAtLeast(1f))
}
internal const val TINY_EM = 1.5f
const val IMAGE_FAILED_LABEL = "图片没加载出来 | 点按重试"
internal const val IMAGE_FAILED_MIN_DP = 48f
internal const val IMAGE_FAILED_TEXT_SCALE = 0.8f
