package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.glassDialogSurface
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.layout.DialogMotion
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
internal fun requestDialogDismissal(
    dismissEnabled: Boolean,
    confirmLoading: Boolean,
    onDismissWhileLoading: (() -> Unit)?,
): Boolean {
    if (!dismissEnabled) return false
    if (confirmLoading) (onDismissWhileLoading ?: return false).invoke()
    return true
}
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = "取消",
    onDismiss: (() -> Unit)? = onDismissRequest,
    confirmEnabled: Boolean = true,
    confirmLoading: Boolean = false,
    dismissEnabled: Boolean = true,
    text: String? = null,
    scrollable: Boolean = true,
    closeOnConfirm: Boolean = false,
    bodyMaxHeight: Dp = Dimens.dialogBodyMaxHeight,
    onDismissWhileLoading: (() -> Unit)? = null,
    forceWindowDialog: Boolean = false,
    renderInRootScaffold: Boolean = true,
    content: @Composable (ColumnScope.() -> Unit)? = null,
) {
    var show by remember { mutableStateOf(true) }
    var exit by remember { mutableStateOf(DialogExit.Request) }
    val latestRequest by rememberUpdatedState(onDismissRequest)
    val latestCancel by rememberUpdatedState(onDismiss ?: onDismissRequest)
    val latestConfirm by rememberUpdatedState(onConfirm)
    val canConfirm by rememberUpdatedState(confirmEnabled && !confirmLoading)
    val closesOnConfirm by rememberUpdatedState(closeOnConfirm)
    val latestConfirmText by rememberUpdatedState(confirmText)
    val latestDismissText by rememberUpdatedState(dismissText)
    val latestConfirmEnabled by rememberUpdatedState(confirmEnabled)
    val latestConfirmLoading by rememberUpdatedState(confirmLoading)
    val latestDismissEnabled by rememberUpdatedState(dismissEnabled)
    val latestDismissWhileLoading by rememberUpdatedState(onDismissWhileLoading)
    val latestText by rememberUpdatedState(text)
    val latestContent by rememberUpdatedState(content)
    val requestDismiss: () -> Unit = remember {
        {
            if (show && requestDialogDismissal(latestDismissEnabled, latestConfirmLoading, latestDismissWhileLoading)) {
                show = false
            }
        }
    }
    val confirm: () -> Unit = remember {
        {
            when {
                !show || !canConfirm -> Unit
                closesOnConfirm -> {
                    exit = DialogExit.Confirm
                    show = false
                }
                else -> latestConfirm()
            }
        }
    }
    val overlayBackdrop = currentOverlayBackdrop()
    val useOverlay = remember(forceWindowDialog) { !forceWindowDialog && overlayBackdrop != null }
    CompositionLocalProvider(
        LocalOverlayBackdrop provides null,
        LocalOverlayBackdropRegistry provides null,
    ) {
        val onExitFinished = {
            when (exit) {
                DialogExit.Request -> latestRequest()
                DialogExit.Cancel -> latestCancel()
                DialogExit.Confirm -> latestConfirm()
            }
        }
        val onCancelClick = {
            when {
                !show -> Unit
                latestConfirmLoading -> latestCancel()
                else -> {
                    exit = DialogExit.Cancel
                    show = false
                }
            }
        }
        if (useOverlay && overlayBackdrop != null) {
            val scheme = MiuixTheme.colorScheme
            val dialogLayer = remember { CardLayer(color = scheme.surfaceContainer, margin = 0.dp) }
            OverlayDialog(
                show = show,
                modifier = modifier.blockTouchesBelow(),
                title = title,
                titleColor = DialogDefaults.titleColor(),
                backgroundColor = GlassDialogDefaults.containerColor(),
                enableWindowDim = true,
                dimColor = GlassDialogDefaults.ScrimColor,
                renderInRootScaffold = renderInRootScaffold,
                motion = DialogMotion.Glass,
                surface = glassDialogSurface(overlayBackdrop),
                onDismissRequest = requestDismiss,
                onDismissFinished = onExitFinished,
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides DialogDefaults.titleColor(),
                    LocalCardLayer provides dialogLayer,
                    LocalOverlayBackdrop provides null,
                    LocalOverlayBackdropRegistry provides null,
                ) {
                    DialogBodyContent(
                        show = show,
                        text = latestText,
                        scrollable = scrollable,
                        bodyMaxHeight = bodyMaxHeight,
                        confirmText = latestConfirmText,
                        dismissText = latestDismissText,
                        confirmEnabled = latestConfirmEnabled,
                        confirmLoading = latestConfirmLoading,
                        dismissEnabled = latestDismissEnabled,
                        confirm = confirm,
                        onCancelClick = onCancelClick,
                        content = latestContent,
                    )
                }
            }
        } else {
            WindowDialog(
                show = show,
                modifier = modifier,
                title = title,
                backgroundColor = DialogDefaults.backgroundColor(),
                onDismissRequest = requestDismiss,
                onDismissFinished = onExitFinished,
            ) {
                DialogBodyContent(
                    show = show,
                    text = latestText,
                    scrollable = scrollable,
                    bodyMaxHeight = bodyMaxHeight,
                    confirmText = latestConfirmText,
                    dismissText = latestDismissText,
                    confirmEnabled = latestConfirmEnabled,
                    confirmLoading = latestConfirmLoading,
                    dismissEnabled = latestDismissEnabled,
                    confirm = confirm,
                    onCancelClick = onCancelClick,
                    content = latestContent,
                )
            }
        }
    }
}
@Composable
private fun DialogBodyContent(
    show: Boolean,
    text: String?,
    scrollable: Boolean,
    bodyMaxHeight: Dp,
    confirmText: String,
    dismissText: String?,
    confirmEnabled: Boolean,
    confirmLoading: Boolean,
    dismissEnabled: Boolean,
    confirm: () -> Unit,
    onCancelClick: () -> Unit,
    content: @Composable (ColumnScope.() -> Unit)?,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(show) {
        if (!show) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        if (text != null || content != null) {
            val bodyScroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (scrollable) {
                            Modifier.weight(1f, fill = false)
                                .heightIn(max = bodyMaxHeight)
                                .pageScroll()
                                .verticalScroll(bodyScroll, overscrollEffect = null)
                        } else {
                            Modifier
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
            ) {
                if (text != null) {
                    Text(
                        text,
                        modifier = Modifier.fillMaxWidth(),
                        style = MiuixTheme.textStyles.body1,
                        color = DialogDefaults.summaryColor(),
                        textAlign = TextAlign.Center,
                    )
                }
                if (content != null) {
                    CompositionLocalProvider(LocalDialogConfirm provides confirm) { content() }
                }
            }
            Spacer(Modifier.height(Dimens.gapXL))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
        ) {
            if (dismissText != null) {
                SecondaryButton(
                    text = dismissText,
                    onClick = onCancelClick,
                    enabled = dismissEnabled,
                    modifier = Modifier.weight(1f),
                )
            }
            PrimaryButton(
                text = confirmText,
                onClick = confirm,
                enabled = confirmEnabled,
                loading = confirmLoading,
                modifier = if (dismissText != null) Modifier.weight(1f) else Modifier.fillMaxWidth(),
            )
        }
    }
}
private enum class DialogExit { Request, Cancel, Confirm }
val LocalDialogConfirm = staticCompositionLocalOf<() -> Unit> { {} }
