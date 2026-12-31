package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Immutable
data class SquircleCorners(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
) {
    val isSquare: Boolean
        get() = topStart == 0.dp && topEnd == 0.dp && bottomEnd == 0.dp && bottomStart == 0.dp
    companion object {
        fun all(radius: Dp) = SquircleCorners(radius, radius, radius, radius)
        val Square = all(0.dp)
    }
}
@Composable
fun Modifier.squircleSurface(color: Color, corners: SquircleCorners): Modifier =
    if (corners.isSquare) {
        this.background(color)
    } else {
        this.squircleSurface(color, corners.topStart, corners.topEnd, corners.bottomEnd, corners.bottomStart)
    }
fun squircleShape(radius: Dp): Shape = squircleShape(radius, radius, radius, radius)
fun squircleShape(
    topStart: Dp,
    topEnd: Dp,
    bottomEnd: Dp,
    bottomStart: Dp,
): Shape = SquircleShape(
    topStart = CornerSize(topStart),
    topEnd = CornerSize(topEnd),
    bottomEnd = CornerSize(bottomEnd),
    bottomStart = CornerSize(bottomStart),
)
private class SquircleShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {
    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize,
    ): CornerBasedShape = SquircleShape(topStart, topEnd, bottomEnd, bottomStart)
    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline = Outline.Generic(
        Path().apply {
            addSquircleRect(
                width = size.width,
                height = size.height,
                topLeft = if (layoutDirection == LayoutDirection.Ltr) topStart else topEnd,
                topRight = if (layoutDirection == LayoutDirection.Ltr) topEnd else topStart,
                bottomRight = if (layoutDirection == LayoutDirection.Ltr) bottomEnd else bottomStart,
                bottomLeft = if (layoutDirection == LayoutDirection.Ltr) bottomStart else bottomEnd,
            )
        },
    )
    override fun equals(other: Any?): Boolean = other is SquircleShape &&
        other.topStart == topStart &&
        other.topEnd == topEnd &&
        other.bottomEnd == bottomEnd &&
        other.bottomStart == bottomStart
    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        return result
    }
}
@Composable
fun AppSurface(
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surfaceContainer,
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier
                .semantics(mergeDescendants = false) { isTraversalGroup = true }
                .squircleSurface(color, cornerRadius)
                .then(
                    if (borderColor != null) Modifier.squircleBorder(Dimens.strokeThin, borderColor, cornerRadius)
                    else Modifier,
                ),
            propagateMinConstraints = true,
        ) {
            content()
        }
    }
}
