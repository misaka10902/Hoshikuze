package moe.hoshikuze.reader.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
@Composable
internal fun rememberHapticClick(
    onClick: () -> Unit,
    enabled: Boolean = true,
): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val latestOnClick by rememberUpdatedState(onClick)
    val latestEnabled by rememberUpdatedState(enabled)
    return remember(haptic) {
        {
            if (latestEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                latestOnClick()
            }
        }
    }
}
