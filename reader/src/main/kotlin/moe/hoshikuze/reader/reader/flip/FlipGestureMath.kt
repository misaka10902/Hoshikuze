package moe.hoshikuze.reader.reader.flip
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.api.TapAction
import moe.hoshikuze.reader.reader.api.TapZones
import kotlin.math.abs
const val FLIP_COMMIT_VELOCITY_PX = 700f
const val FLIP_COMMIT_DISTANCE_FRACTION = 8f
const val FLIP_SLOP_DP = 10f
const val FLIP_FLICK_MAX_MS = 220L
sealed class FlipReleaseBeforeSlop {
    data object Tap : FlipReleaseBeforeSlop()
    data class Flick(val direction: FlipDirection) : FlipReleaseBeforeSlop()
    data object Ignore : FlipReleaseBeforeSlop()
}
fun passedFlipSlop(dx: Float, dy: Float, slop: Float): FlipDirection? {
    if (abs(dx) < slop) return null
    if (abs(dy) > abs(dx) * 2f) return null
    return if (dx < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD
}
fun classifyReleaseBeforeSlop(
    dx: Float,
    dy: Float,
    velocityX: Float,
    slop: Float,
    flickVelocity: Float,
): FlipReleaseBeforeSlop {
    if (abs(dy) > slop && abs(dy) > abs(dx) * 2f) return FlipReleaseBeforeSlop.Ignore
    if (abs(velocityX) >= flickVelocity) {
        if (abs(dx) >= 1f && ((dx < 0f) != (velocityX < 0f))) {
            return FlipReleaseBeforeSlop.Tap
        }
        return FlipReleaseBeforeSlop.Flick(
            if (velocityX < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD,
        )
    }
    if (abs(dx) >= slop) {
        return FlipReleaseBeforeSlop.Flick(
            if (dx < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD,
        )
    }
    return FlipReleaseBeforeSlop.Tap
}
fun passedScrollSlop(dx: Float, dy: Float, slop: Float): FlipDirection? {
    if (abs(dy) < slop) return null
    if (abs(dx) > abs(dy) * 2f) return null
    return if (dy < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD
}
fun classifyReleaseBeforeSlopVertical(
    dx: Float,
    dy: Float,
    velocityY: Float,
    slop: Float,
    flickVelocity: Float,
): FlipReleaseBeforeSlop {
    if (abs(dx) > slop && abs(dx) > abs(dy) * 2f) return FlipReleaseBeforeSlop.Ignore
    if (abs(velocityY) >= flickVelocity) {
        if (abs(dy) >= 1f && ((dy < 0f) != (velocityY < 0f))) {
            return FlipReleaseBeforeSlop.Tap
        }
        return FlipReleaseBeforeSlop.Flick(
            if (velocityY < 0f) FlipDirection.FORWARD else FlipDirection.BACKWARD,
        )
    }
    return FlipReleaseBeforeSlop.Tap
}
fun tapAction(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    zones: TapZones,
    enabled: Boolean = true,
): TapAction = if (enabled) zones.actionAt(x, y, width, height) else TapAction.MENU
inline fun TapAction.dispatch(onMenu: () -> Unit, onFlip: (FlipDirection) -> Unit) {
    when (this) {
        TapAction.PREV -> onFlip(FlipDirection.BACKWARD)
        TapAction.NEXT -> onFlip(FlipDirection.FORWARD)
        TapAction.MENU -> onMenu()
        TapAction.NONE -> Unit
    }
}
data class CurlGrip(
    val cornerBottom: Boolean,
    val pinTouchY: Boolean,
)
fun curlGrip(direction: FlipDirection, downY: Float, height: Float): CurlGrip {
    val backward = direction == FlipDirection.BACKWARD
    val middleBand = downY > height / 3f && downY < height * 2f / 3f
    return CurlGrip(
        cornerBottom = backward || downY > height / 2f,
        pinTouchY = backward || middleBand,
    )
}
fun seedFlipOffset(dx: Float, direction: FlipDirection, width: Float): Float {
    val w = width.coerceAtLeast(1f)
    val range = if (direction == FlipDirection.FORWARD) -w..0f else 0f..w
    return dx.coerceIn(range)
}
fun shouldCommitHorizontalFlip(
    offset: Float,
    velocityX: Float,
    width: Float,
    direction: FlipDirection,
    elapsedMs: Long = Long.MAX_VALUE,
): Boolean {
    val w = width.coerceAtLeast(1f)
    val directional = when (direction) {
        FlipDirection.FORWARD -> offset < 0f
        FlipDirection.BACKWARD -> offset > 0f
    }
    if (elapsedMs <= FLIP_FLICK_MAX_MS && directional) return true
    return when (direction) {
        FlipDirection.FORWARD ->
            offset < -w / FLIP_COMMIT_DISTANCE_FRACTION || velocityX < -FLIP_COMMIT_VELOCITY_PX
        FlipDirection.BACKWARD ->
            offset > w / FLIP_COMMIT_DISTANCE_FRACTION || velocityX > FLIP_COMMIT_VELOCITY_PX
    }
}
