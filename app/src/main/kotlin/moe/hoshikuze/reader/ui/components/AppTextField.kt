package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .distinctUntilChanged()
            .collect { text ->
                if (text != currentValue) currentOnChange(text)
            }
    }
    LaunchedEffect(currentValue) {
        if (state.text.toString() != currentValue) {
            state.edit { replace(0, length, currentValue) }
        }
    }
    return state
}
@Composable
fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    onDone: (() -> Unit)? = null,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions? = null,
) {
    val scheme = MiuixTheme.colorScheme
    val state = rememberSyncedTextFieldState(value, onValueChange)
    val resolvedKeyboardOptions = when {
        keyboardOptions != null && onDone != null && keyboardOptions.imeAction == ImeAction.Unspecified ->
            keyboardOptions.copy(imeAction = ImeAction.Done)
        keyboardOptions != null -> keyboardOptions
        onDone != null -> KeyboardOptions(imeAction = ImeAction.Done)
        else -> KeyboardOptions.Default
    }
    GlassTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (value.isEmpty() && placeholder.isNotBlank()) contentDescription = placeholder },
        label = placeholder,
        useLabelAsPlaceholder = true,
        enabled = enabled,
        readOnly = readOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = resolvedKeyboardOptions,
        onKeyboardAction = { onDone?.invoke() },
        leadingIcon = if (label == null) null else {
            {
                Text(
                    label,
                    style = MiuixTheme.textStyles.body2,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    modifier = Modifier.padding(start = Dimens.gapXS),
                )
            }
        },
    )
}
