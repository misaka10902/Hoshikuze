package moe.hoshikuze.reader.util
import moe.hoshikuze.reader.reader.api.FlipDirection
import kotlinx.coroutines.flow.MutableSharedFlow
class KeyEventBus {
    @Volatile
    var volumeFlipEnabled: Boolean = false
    val flipEvents = MutableSharedFlow<FlipDirection>(extraBufferCapacity = 4)
    fun onVolumeKey(isVolumeUp: Boolean): Boolean {
        if (!volumeFlipEnabled) return false
        flipEvents.tryEmit(if (isVolumeUp) FlipDirection.BACKWARD else FlipDirection.FORWARD)
        return true
    }
}
