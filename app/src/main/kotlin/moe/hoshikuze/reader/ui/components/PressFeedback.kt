package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.utils.SinkFeedback
import top.yukonga.miuix.kmp.utils.TiltFeedback
import top.yukonga.miuix.kmp.utils.pressable
fun Modifier.sinkOnPress(interactionSource: MutableInteractionSource): Modifier =
    pressable(interactionSource = interactionSource, indication = SinkFeedback(), delay = null)
fun Modifier.tiltOnPress(interactionSource: MutableInteractionSource): Modifier =
    pressable(interactionSource = interactionSource, indication = TiltFeedback(), delay = null)
