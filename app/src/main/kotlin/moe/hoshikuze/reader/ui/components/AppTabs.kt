package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.glass.GlassTabColors
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
@Composable
fun AppTextTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    enabled: Boolean = true,
    colors: GlassTabColors = GlassTabRowDefaults.primaryColors(),
) {
    GlassTabRow(
        tabs = labels,
        selectedIndex = selectedIndex,
        onSelect = { if (enabled) onSelect(it) },
        backdrop = null,
        modifier = (if (fillWidth) modifier.fillMaxWidth() else modifier).appTabRowWidth(),
        height = GlassTabRowDefaults.NeutralHeight,
        tabGap = GlassTabRowDefaults.TabGap,
        colors = colors,
    )
}
