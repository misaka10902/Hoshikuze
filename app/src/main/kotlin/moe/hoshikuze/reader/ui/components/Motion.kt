package moe.hoshikuze.reader.ui.components
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import moe.hoshikuze.reader.ui.theme.AppMotionScheme
import moe.hoshikuze.reader.ui.theme.AppTheme
object Motion {
    const val READER_ENTER_MS = 200
    const val READER_EXIT_MS = 130
    const val READER_SPLASH_DELAY_MS = 200L
    const val READER_SPLASH_MIN_MS = 200L
    const val PREDICTIVE_BACK_MS = 300
}
@Composable
fun rememberAnimatorDurationScale(): Float {
    val context = LocalContext.current
    val resolver = context.contentResolver
    fun read(): Float =
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    var scale by remember { mutableFloatStateOf(read()) }
    DisposableEffect(resolver) {
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scale = read()
            }
        }
        resolver.registerContentObserver(uri, false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return scale
}
@Composable
fun animationsEnabled(): Boolean = AppTheme.motionScheme !== AppMotionScheme.Instant
@Composable
fun topBarEnter(): EnterTransition = fadeIn() + slideInVertically { -it / 2 }
@Composable
fun topBarExit(): ExitTransition = fadeOut() + slideOutVertically { -it / 2 }
@Composable
fun bottomBarEnter(): EnterTransition = fadeIn() + slideInVertically { it / 2 }
@Composable
fun bottomBarExit(): ExitTransition = fadeOut() + slideOutVertically { it / 2 }
@Composable
fun scrimEnter(): EnterTransition = fadeIn()
@Composable
fun scrimExit(): ExitTransition = fadeOut()
@Composable
fun expandEnter(): EnterTransition {
    val motion = AppTheme.motionScheme
    return expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec())
}
@Composable
fun expandExit(): ExitTransition {
    val motion = AppTheme.motionScheme
    return shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
}
