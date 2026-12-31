package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun ColorSwatchChoice(
    bg: Color,
    accent: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val outline = if (selected) scheme.primary else scheme.dividerLine
    val strokeWidth = if (selected) Dimens.strokeThick else Dimens.strokeThin
    val check = if (selected) rememberVectorPainter(AppIcons.Ok) else null
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val pressTint = scheme.onSurface.copy(alpha = 0.08f)
    SwatchLabel(
        label = label,
        selected = selected,
        color = if (selected) scheme.primary else scheme.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .widthIn(min = Dimens.swatch)
            .sinkOnPress(press)
            .drawWithCache {
                val radius = Dimens.swatch.roundToPx() / 2f
                val center = Offset(size.width / 2f, radius)
                val stroke = ceil(strokeWidth.toPx()).coerceAtMost(radius)
                val border = Stroke(stroke)
                val dotRadius = Dimens.iconSm.toPx() / 2f
                val checkRadius = dotRadius - Dimens.gapXS.toPx()
                val badgeInset = radius - dotRadius
                val badge = Offset(
                    if (layoutDirection == LayoutDirection.Ltr) center.x + badgeInset else center.x - badgeInset,
                    center.y + badgeInset,
                )
                val tint = ColorFilter.tint(scheme.onPrimary)
                onDrawWithContent {
                    drawCircle(bg, radius, center)
                    drawCircle(accent, dotRadius, center)
                    if (pressed) drawCircle(pressTint, radius, center)
                    drawCircle(outline, radius - stroke / 2f, center, style = border)
                    if (check != null) {
                        drawCircle(scheme.primary, dotRadius, badge)
                        translate(badge.x - checkRadius, badge.y - checkRadius) {
                            with(check) {
                                draw(Size(checkRadius * 2f, checkRadius * 2f), colorFilter = tint)
                            }
                        }
                    }
                    drawContent()
                }
            }
            .selectable(
                selected = selected,
                interactionSource = press,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(top = Dimens.swatch + Dimens.gapXS),
    )
}
@Composable
private fun SwatchLabel(
    label: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier.padding(top = Dimens.gapXS),
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    Text(
        label,
        modifier,
        style = MiuixTheme.textStyles.footnote2,
        color = color,
        fontWeight = if (selected) FontWeight.Medium else null,
        textAlign = textAlign,
    )
}
