package moe.hoshikuze.reader.ui.components
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
data class SelectionAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)
internal fun List<SelectionAction>.toNavigationItems(): List<GlassNavigationItem> = map {
    GlassNavigationItem(icon = it.icon, label = it.label, contentDescription = it.label)
}
