package moe.hoshikuze.reader.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
@Composable
fun SegmentedChoice(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    GlassTabRow(
        tabs = options,
        selectedIndex = selectedIndex,
        onSelect = { if (enabled) onSelect(it) },
        backdrop = null,
        modifier = modifier.appTabRowWidth(),
        height = if (compact) GlassTabRowDefaults.NeutralHeight else GlassTabRowDefaults.Height,
        tabGap = GlassTabRowDefaults.TabGap,
        colors = GlassTabRowDefaults.primaryColors(),
    )
}
