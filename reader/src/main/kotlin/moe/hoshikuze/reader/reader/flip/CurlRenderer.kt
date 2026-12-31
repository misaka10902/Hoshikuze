package moe.hoshikuze.reader.reader.flip
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
internal const val CURL_BACK_INK_ALPHA = 13
class CurlRenderer(private val width: Float, private val height: Float) {
    private val touch = PointF()
    private var cornerX = 0f
    private var cornerY = 0f
    private var isRtOrLb = false
    private var degrees = 0f
    private var touchToCornerDis = 0f
    private val maxLength = hypot(width.toDouble(), height.toDouble()).toFloat()
    private val bezierStart1 = PointF()
    private val bezierControl1 = PointF()
    private val bezierVertex1 = PointF()
    private val bezierEnd1 = PointF()
    private val bezierStart2 = PointF()
    private val bezierControl2 = PointF()
    private val bezierVertex2 = PointF()
    private val bezierEnd2 = PointF()
    private val pathFront = Path()
    private val pathUnder = Path()
    private val pathBack = Path()
    private val pathTmp = Path()
    private val frontBoundary = RectF()
    private var hasFrontBoundary = false
    private val backMatrix = Matrix()
    private val backClipBounds = Rect()
    private val matrixArray = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f)
    private var paperColor = 0xFFF5EFDC.toInt()
    private val backShadowLR = grad(GradientDrawable.Orientation.LEFT_RIGHT, 0xFF111111.toInt(), 0x00111111)
    private val backShadowRL = grad(GradientDrawable.Orientation.RIGHT_LEFT, 0xFF111111.toInt(), 0x00111111)
    private val folderShadowLR = grad(GradientDrawable.Orientation.LEFT_RIGHT, 0x00333333, 0xB0333333.toInt())
    private val folderShadowRL = grad(GradientDrawable.Orientation.RIGHT_LEFT, 0x00333333, 0xB0333333.toInt())
    private val frontShadowVLR = grad(GradientDrawable.Orientation.LEFT_RIGHT, 0x81111111.toInt(), 0x00111111)
    private val frontShadowVRL = grad(GradientDrawable.Orientation.RIGHT_LEFT, 0x81111111.toInt(), 0x00111111)
    private val frontShadowHTB = grad(GradientDrawable.Orientation.TOP_BOTTOM, 0x81111111.toInt(), 0x00111111)
    private val frontShadowHBT = grad(GradientDrawable.Orientation.BOTTOM_TOP, 0x81111111.toInt(), 0x00111111)
    private fun grad(o: GradientDrawable.Orientation, vararg colors: Int) =
        GradientDrawable(o, colors).apply {
            gradientType = GradientDrawable.LINEAR_GRADIENT
            setBounds(0, 0, 1, 1)
        }
    private fun GradientDrawable.drawStretched(canvas: Canvas, left: Int, top: Int, right: Int, bottom: Int) {
        if (left >= right || top >= bottom) return
        val x = left.toFloat()
        val y = top.toFloat()
        if (canvas.quickReject(x, y, right.toFloat(), bottom.toFloat())) return
        canvas.translate(x, y)
        canvas.scale((right - left).toFloat(), (bottom - top).toFloat())
        draw(canvas)
    }
    fun draw(
        canvas: Canvas,
        touchX: Float,
        touchY: Float,
        cornerBottom: Boolean,
        paperColor: Int,
        drawFront: () -> Unit,
        drawUnder: () -> Unit,
        drawBack: (() -> Unit)? = null,
    ) {
        if (touchX >= width) {
            canvas.drawColor(paperColor)
            drawFront()
            return
        }
        this.paperColor = paperColor
        cornerX = width
        cornerY = if (cornerBottom) height else 0f
        isRtOrLb = cornerY == 0f
        touch.x = touchX.coerceIn(forwardCurlEndX(width), width - 1.5f)
        touch.y = touchY.coerceIn(1f, height - 1f)
        calcPoints()
        buildPaths()
        hasFrontBoundary = locateFrontBoundary()
        touchToCornerDis = hypot((touch.x - cornerX).toDouble(), (touch.y - cornerY).toDouble()).toFloat()
        degrees = Math.toDegrees(
            atan2((bezierControl1.x - cornerX).toDouble(), (bezierControl2.y - cornerY).toDouble())
        ).toFloat()
        val shadowBottom = curlShadowBottom(width, height, bezierStart1.x, bezierStart1.y, degrees, maxLength)
        canvas.drawColor(paperColor)
        drawPageRegion(canvas, front = true, drawFront)
        drawNextPageAreaAndShadow(canvas, drawUnder, shadowBottom)
        drawCurrentPageShadow(canvas)
        drawCurrentBackArea(canvas, drawFront, drawBack, shadowBottom)
    }
    private fun locateFrontBoundary(): Boolean {
        if (abs(touch.y - cornerY) > 3f) return false
        val bottomCurl = cornerY == height
        val top = if (bottomCurl) 0f else ceil(touch.y) + 1f
        val bottom = if (bottomCurl) floor(touch.y) - 1f else height
        val farArcOutside = if (bottomCurl) bezierEnd2.y <= -1f else bezierEnd2.y >= height + 1f
        if (top >= bottom || !farArcOutside) return false
        val slope = (bezierEnd2.x - touch.x) / (bezierEnd2.y - touch.y)
        val topX = touch.x + (top - touch.y) * slope
        val bottomX = touch.x + (bottom - touch.y) * slope
        val left = (floor(min(topX, bottomX)) - 1f).coerceIn(0f, width)
        val right = (ceil(max(topX, bottomX)) + 1f).coerceIn(0f, width)
        if (right - left > width / 4f) return false
        frontBoundary.set(left, top, right, bottom)
        return true
    }
    private fun drawPageRegion(canvas: Canvas, front: Boolean, draw: () -> Unit) {
        fun drawClippedPath() {
            if (front) canvas.clipOutPath(pathFront) else canvas.clipPath(pathFront)
            draw()
        }
        if (!hasFrontBoundary) {
            canvas.save()
            drawClippedPath()
            canvas.restore()
            return
        }
        val edge = frontBoundary
        canvas.drawInRect(if (front) 0f else edge.right, edge.top, if (front) edge.left else width, edge.bottom, draw)
        canvas.drawInRect(edge.left, edge.top, edge.right, edge.bottom) { drawClippedPath() }
        val bottomCurl = cornerY == height
        val top = if (bottomCurl) edge.bottom else 0f
        val bottom = if (bottomCurl) height else edge.top
        canvas.drawInRect(0f, top, width, bottom) { drawClippedPath() }
    }
    private inline fun Canvas.drawInRect(left: Float, top: Float, right: Float, bottom: Float, draw: () -> Unit) {
        if (left >= right || top >= bottom) return
        save()
        if (clipRect(left, top, right, bottom)) draw()
        restore()
    }
    private fun drawNextPageAreaAndShadow(
        canvas: Canvas,
        drawUnder: () -> Unit,
        shadowBottom: Int,
    ) {
        if (hasFrontBoundary) drawPageRegion(canvas, front = false, drawUnder)
        canvas.save()
        canvas.clipPath(pathFront)
        if (!hasFrontBoundary) drawUnder()
        canvas.clipPath(pathUnder)
        canvas.rotate(degrees, bezierStart1.x, bezierStart1.y)
        val w = (touchToCornerDis / 4f)
        val (drawable, left, right) = if (isRtOrLb) {
            Triple(backShadowLR, bezierStart1.x.toInt(), (bezierStart1.x + w).toInt())
        } else {
            Triple(backShadowRL, (bezierStart1.x - w).toInt(), bezierStart1.x.toInt())
        }
        drawable.drawStretched(canvas, left, bezierStart1.y.toInt(), right, shadowBottom)
        canvas.restore()
    }
    private fun drawCurrentPageShadow(canvas: Canvas) {
        val angle = if (isRtOrLb) {
            Math.PI / 4 - atan2((bezierControl1.y - touch.y).toDouble(), (touch.x - bezierControl1.x).toDouble())
        } else {
            Math.PI / 4 - atan2((touch.y - bezierControl1.y).toDouble(), (touch.x - bezierControl1.x).toDouble())
        }
        val d1 = 25f * 1.414f * cos(angle).toFloat()
        val d2 = 25f * 1.414f * sin(angle).toFloat()
        val x = touch.x + d1
        val y = if (isRtOrLb) touch.y + d2 else touch.y - d2
        canvas.save()
        canvas.clipOutPath(pathFront)
        pathTmp.rewind()
        pathTmp.moveTo(x, y)
        pathTmp.lineTo(touch.x, touch.y)
        pathTmp.lineTo(bezierControl1.x, bezierControl1.y)
        pathTmp.lineTo(bezierStart1.x, bezierStart1.y)
        pathTmp.close()
        canvas.save()
        canvas.clipPath(pathTmp)
        val (d1lx, d1rx, d1drawable) = if (isRtOrLb) {
            Triple(bezierControl1.x.toInt(), (bezierControl1.x + 25).toInt(), frontShadowVLR)
        } else {
            Triple((bezierControl1.x - 25).toInt(), (bezierControl1.x + 1).toInt(), frontShadowVRL)
        }
        var rot = Math.toDegrees(
            atan2((touch.x - bezierControl1.x).toDouble(), (bezierControl1.y - touch.y).toDouble())
        ).toFloat()
        canvas.rotate(rot, bezierControl1.x, bezierControl1.y)
        d1drawable.drawStretched(canvas, d1lx, (bezierControl1.y - maxLength).toInt(), d1rx, bezierControl1.y.toInt())
        canvas.restore()
        pathTmp.rewind()
        pathTmp.moveTo(x, y)
        pathTmp.lineTo(touch.x, touch.y)
        pathTmp.lineTo(bezierControl2.x, bezierControl2.y)
        pathTmp.lineTo(bezierStart2.x, bezierStart2.y)
        pathTmp.close()
        canvas.save()
        canvas.clipPath(pathTmp)
        val (d2lx, d2rx, d2drawable) = if (isRtOrLb) {
            Triple(bezierControl2.y.toInt(), (bezierControl2.y + 25).toInt(), frontShadowHTB)
        } else {
            Triple((bezierControl2.y - 25).toInt(), (bezierControl2.y + 1).toInt(), frontShadowHBT)
        }
        rot = Math.toDegrees(
            atan2((bezierControl2.y - touch.y).toDouble(), (bezierControl2.x - touch.x).toDouble())
        ).toFloat()
        canvas.rotate(rot, bezierControl2.x, bezierControl2.y)
        val temp = if (bezierControl2.y < 0) (bezierControl2.y - height).toDouble() else bezierControl2.y.toDouble()
        val hmg = hypot(bezierControl2.x.toDouble(), temp).toFloat()
        if (hmg > maxLength) {
            d2drawable.drawStretched(
                canvas,
                (bezierControl2.x - 25 - hmg).toInt(), d2lx,
                (bezierControl2.x + maxLength - hmg).toInt(), d2rx,
            )
        } else {
            d2drawable.drawStretched(canvas, (bezierControl2.x - maxLength).toInt(), d2lx, bezierControl2.x.toInt(), d2rx)
        }
        canvas.restore()
        canvas.restore()
    }
    private fun drawCurrentBackArea(
        canvas: Canvas,
        drawFront: () -> Unit,
        drawBack: (() -> Unit)?,
        shadowBottom: Int,
    ) {
        if (canvas.quickReject(pathBack)) return
        val i = (bezierStart1.x + bezierControl1.x) / 2f
        val f1 = abs(i - bezierControl1.x)
        val i1 = (bezierStart2.y + bezierControl2.y) / 2f
        val f2 = abs(i1 - bezierControl2.y)
        val f3 = min(f1, f2)
        canvas.save()
        canvas.clipPath(pathFront)
        canvas.clipPath(pathBack)
        val dis = hypot((cornerX - bezierControl1.x).toDouble(), (bezierControl2.y - cornerY).toDouble()).toFloat()
        val f8 = (cornerX - bezierControl1.x) / dis
        val f9 = (bezierControl2.y - cornerY) / dis
        matrixArray[0] = 1 - 2 * f9 * f9
        matrixArray[1] = 2 * f8 * f9
        matrixArray[3] = matrixArray[1]
        matrixArray[4] = 1 - 2 * f8 * f8
        backMatrix.reset()
        backMatrix.setValues(matrixArray)
        backMatrix.preTranslate(-bezierControl1.x, -bezierControl1.y)
        backMatrix.postTranslate(bezierControl1.x, bezierControl1.y)
        canvas.drawColor(paperColor)
        if (drawBack != null) {
            canvas.save()
            canvas.concat(backMatrix)
            drawBack()
            canvas.restore()
        } else if (canvas.getClipBounds(backClipBounds)) {
            canvas.saveLayerAlpha(
                backClipBounds.left.toFloat(), backClipBounds.top.toFloat(),
                backClipBounds.right.toFloat(), backClipBounds.bottom.toFloat(), CURL_BACK_INK_ALPHA,
            )
            canvas.concat(backMatrix)
            drawFront()
            canvas.restore()
        }
        canvas.rotate(degrees, bezierStart1.x, bezierStart1.y)
        val (drawable, left, right) = if (isRtOrLb) {
            Triple(folderShadowLR, (bezierStart1.x - 1).toInt(), (bezierStart1.x + f3 + 1).toInt())
        } else {
            Triple(folderShadowRL, (bezierStart1.x - f3 - 1).toInt(), (bezierStart1.x + 1).toInt())
        }
        drawable.drawStretched(canvas, left, bezierStart1.y.toInt(), right, shadowBottom)
        canvas.restore()
    }
    private fun calcPoints() {
        calcControlPoints()
        if (touch.x > 0f && bezierStart1.x < 0f) {
            val oldDx = cornerX - touch.x
            val correctedX = curlCorrectedTouchX(width, touch.x, bezierStart1.x)
            touch.y = cornerY + (touch.y - cornerY) * (cornerX - correctedX) / oldDx
            touch.x = correctedX
            calcControlPoints()
        }
        bezierStart2.x = cornerX
        bezierStart2.y = bezierControl2.y - (cornerY - bezierControl2.y) / 2f
        bezierEnd1.set((touch.x + bezierControl1.x) / 2f, (touch.y + bezierControl1.y) / 2f)
        bezierEnd2.set((touch.x + bezierControl2.x) / 2f, (touch.y + bezierControl2.y) / 2f)
        bezierVertex1.x = (bezierStart1.x + 2 * bezierControl1.x + bezierEnd1.x) / 4f
        bezierVertex1.y = (2 * bezierControl1.y + bezierStart1.y + bezierEnd1.y) / 4f
        bezierVertex2.x = (bezierStart2.x + 2 * bezierControl2.x + bezierEnd2.x) / 4f
        bezierVertex2.y = (2 * bezierControl2.y + bezierStart2.y + bezierEnd2.y) / 4f
    }
    private fun calcControlPoints() {
        val midX = (touch.x + cornerX) / 2f
        val midY = (touch.y + cornerY) / 2f
        val dx = cornerX - midX
        val dy = cornerY - midY
        bezierControl1.set(midX - dy * dy / dx, cornerY)
        bezierControl2.set(cornerX, midY - dx * dx / (if (abs(dy) < 0.1f) 0.1f else dy))
        bezierStart1.set(bezierControl1.x - (cornerX - bezierControl1.x) / 2f, cornerY)
    }
    private fun buildPaths() {
        pathFront.rewind()
        pathFront.moveTo(bezierStart1.x, bezierStart1.y)
        pathFront.quadTo(bezierControl1.x, bezierControl1.y, bezierEnd1.x, bezierEnd1.y)
        pathFront.lineTo(touch.x, touch.y)
        pathFront.lineTo(bezierEnd2.x, bezierEnd2.y)
        pathFront.quadTo(bezierControl2.x, bezierControl2.y, bezierStart2.x, bezierStart2.y)
        pathFront.lineTo(cornerX, cornerY)
        pathFront.close()
        pathUnder.rewind()
        pathUnder.moveTo(bezierStart1.x, bezierStart1.y)
        pathUnder.lineTo(bezierVertex1.x, bezierVertex1.y)
        pathUnder.lineTo(bezierVertex2.x, bezierVertex2.y)
        pathUnder.lineTo(bezierStart2.x, bezierStart2.y)
        pathUnder.lineTo(cornerX, cornerY)
        pathUnder.close()
        pathBack.rewind()
        pathBack.moveTo(bezierVertex2.x, bezierVertex2.y)
        pathBack.lineTo(bezierVertex1.x, bezierVertex1.y)
        pathBack.lineTo(bezierEnd1.x, bezierEnd1.y)
        pathBack.lineTo(touch.x, touch.y)
        pathBack.lineTo(bezierEnd2.x, bezierEnd2.y)
        pathBack.close()
    }
}
internal fun forwardCurlEndX(width: Float): Float = -width * 1.5f
internal fun curlCorrectedTouchX(width: Float, touchX: Float, foldStartX: Float): Float {
    val correction = (touchX / (width / 4f)).coerceIn(0f, 1f)
    val correctedX = width - width * (width - touchX) / (width - foldStartX)
    return touchX + (correctedX - touchX) * correction
}
internal fun curlShadowBottom(
    width: Float,
    height: Float,
    pivotX: Float,
    pivotY: Float,
    degrees: Float,
    pageDiagonal: Float,
): Int {
    val radians = Math.toRadians(degrees.toDouble())
    val xProjection = -sin(radians)
    val yProjection = cos(radians)
    val farX = if (xProjection >= 0) width else 0f
    val farY = if (yProjection >= 0) height else 0f
    val farthestY = pivotY + (farX - pivotX) * xProjection + (farY - pivotY) * yProjection
    return maxOf((pivotY + pageDiagonal).toInt(), ceil(farthestY).toInt())
}
