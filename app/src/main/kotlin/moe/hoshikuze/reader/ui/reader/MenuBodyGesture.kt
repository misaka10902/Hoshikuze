package moe.hoshikuze.reader.ui.reader
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.flip.FLIP_COMMIT_VELOCITY_PX
import moe.hoshikuze.reader.reader.flip.FlipReleaseBeforeSlop
import moe.hoshikuze.reader.reader.flip.classifyReleaseBeforeSlop
import moe.hoshikuze.reader.reader.flip.passedFlipSlop
fun Modifier.menuBodyGesture(
    enabled: Boolean,
    slopPx: Float,
    reverse: Boolean = false,
    onTap: () -> Unit,
    onFlip: (FlipDirection) -> Unit,
): Modifier {
    if (!enabled) return this
    return pointerInput(slopPx, reverse) {
        val mdx = if (reverse) -1f else 1f
        awaitEachGesture {
            val down = awaitFirstDown()
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            var last = down
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed && change.isConsumed) return@awaitEachGesture
                tracker.addPosition(change.uptimeMillis, change.position)
                last = change
                val dy = change.position.y - down.position.y
                val dir = passedFlipSlop(mdx * (change.position.x - down.position.x), dy, slopPx)
                if (dir != null) {
                    change.consume()
                    onFlip(dir)
                    if (change.pressed) {
                        while (true) {
                            val rest = awaitPointerEvent()
                            val leftover = rest.changes.firstOrNull { it.id == down.id } ?: break
                            leftover.consume()
                            if (!leftover.pressed) break
                        }
                    }
                    return@awaitEachGesture
                }
                if (!change.pressed) break
            }
            val dx = last.position.x - down.position.x
            val dy = last.position.y - down.position.y
            val vel = tracker.calculateVelocity()
            val action = classifyReleaseBeforeSlop(mdx * dx, dy, mdx * vel.x, slopPx, FLIP_COMMIT_VELOCITY_PX)
            when (action) {
                is FlipReleaseBeforeSlop.Flick -> onFlip(action.direction)
                FlipReleaseBeforeSlop.Tap -> onTap()
                FlipReleaseBeforeSlop.Ignore -> Unit
            }
        }
    }
}
