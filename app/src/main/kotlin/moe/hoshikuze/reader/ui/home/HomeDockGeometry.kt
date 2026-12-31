package moe.hoshikuze.reader.ui.home
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
internal object HomeDockGeometry {
    val MaxCapsuleWidth = 320.dp
    val MaxItemWidth = 78.dp
    val ReferenceContentPadding = 6.dp
    fun tabWidth(itemCount: Int): Dp {
        require(itemCount > 0) { "itemCount must be positive" }
        val capsuleWidth = minOf(MaxCapsuleWidth, MaxItemWidth * itemCount)
        return (capsuleWidth - ReferenceContentPadding * 2) / itemCount
    }
    fun barWidth(itemCount: Int): Dp =
        tabWidth(itemCount) * itemCount + GlassNavigationBarDefaults.ContentPaddingHorizontal * 2
    fun groupWidth(itemCount: Int, actionSize: Dp): Dp =
        barWidth(itemCount) + GlassNavigationBarDefaults.ActionSpacing + actionSize
}
