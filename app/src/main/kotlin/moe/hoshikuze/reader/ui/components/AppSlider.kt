package moe.hoshikuze.reader.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color? = null,
    inactiveColor: Color? = null,
    label: String? = null,
    height: Dp = SliderDefaults.MinHeight,
    hapticEffect: SliderDefaults.SliderHapticEffect = SliderDefaults.DefaultHapticEffect,
    showKeyPoints: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val colors = if (activeColor == null && inactiveColor == null) {
        SliderDefaults.sliderColors()
    } else {
        SliderDefaults.sliderColors(
            foregroundColor = activeColor ?: scheme.primary,
            backgroundColor = inactiveColor ?: scheme.sliderBackground,
        )
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = if (label != null) modifier.semantics { contentDescription = label } else modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        height = height,
        colors = colors,
        hapticEffect = hapticEffect,
        showKeyPoints = showKeyPoints,
    )
}
