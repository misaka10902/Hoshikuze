package moe.hoshikuze.reader.ui.theme
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
object AppTheme {
    val motionScheme: AppMotionScheme
        @Composable @ReadOnlyComposable
        get() = LocalMotionScheme.current
}
object AppShapes {
    val radiusExtraSmall: Dp = 4.dp
    val radiusSmall: Dp = 8.dp
    val radiusMedium: Dp = 12.dp
    val radiusLarge: Dp = 16.dp
    val radiusExtraLarge: Dp = 28.dp
    val extraSmall: RoundedCornerShape = RoundedCornerShape(radiusExtraSmall)
    val small: RoundedCornerShape = RoundedCornerShape(radiusSmall)
    val large: RoundedCornerShape = RoundedCornerShape(radiusLarge)
}
@Stable
interface AppMotionScheme {
    fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T>
    fun <T> fastSpatialSpec(): FiniteAnimationSpec<T>
    fun <T> slowSpatialSpec(): FiniteAnimationSpec<T>
    fun <T> linearSpatialSpec(): FiniteAnimationSpec<T>
    fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T>
    fun <T> fastEffectsSpec(): FiniteAnimationSpec<T>
    fun <T> slowEffectsSpec(): FiniteAnimationSpec<T>
    companion object {
        val Default: AppMotionScheme = object : AppMotionScheme {
            override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(0.9f, 700f)
            override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(0.9f, 1400f)
            override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(0.9f, 300f)
            override fun <T> linearSpatialSpec(): FiniteAnimationSpec<T> = tween(120, easing = LinearEasing)
            override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(Spring.DampingRatioNoBouncy, 1600f)
            override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(Spring.DampingRatioNoBouncy, 3800f)
            override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(Spring.DampingRatioNoBouncy, 800f)
        }
        val Instant: AppMotionScheme = object : AppMotionScheme {
            override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> linearSpatialSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(0)
            override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(0)
        }
    }
}
internal val LocalMotionScheme = staticCompositionLocalOf { AppMotionScheme.Default }
