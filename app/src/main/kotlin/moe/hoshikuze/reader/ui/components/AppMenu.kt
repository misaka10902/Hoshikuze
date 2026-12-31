package moe.hoshikuze.reader.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.basic.DropdownItem
@Immutable
data class AppMenuItem(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val summary: String? = null,
    val selected: Boolean = false,
    val icon: ImageVector? = null,
)
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<AppMenuItem>,
    onDismissFinished: () -> Unit = {},
) {
    if (items.isEmpty()) return
    GlassDropdownPopup(
        show = expanded,
        items = items.map { item ->
            DropdownItem(
                text = item.text,
                enabled = item.enabled,
                onClick = item.onClick,
                summary = item.summary,
                selected = item.selected,
            )
        },
        onDismissRequest = onDismissRequest,
        icons = items.map { it.icon },
        anchorContent = LocalAppPopupAnchor.current?.anchorContent,
        onDismissFinished = onDismissFinished,
    )
}
