package moe.hoshikuze.reader.ui.bookshelf
import androidx.compose.runtime.Composable
import moe.hoshikuze.reader.ui.components.AppAlertDialog
@Composable
internal fun RemoveFromShelfDialog(
    titles: List<String>,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
) {
    if (titles.isEmpty()) return
    val target = if (titles.size == 1) "《${titles.first()}》" else "选中的${titles.size}本书"
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = "移出书架",
        text = "是否将${target}移出书架？",
        confirmText = "移出",
        closeOnConfirm = true,
        onConfirm = onRemove,
    )
}
