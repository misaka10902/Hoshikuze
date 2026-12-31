package moe.hoshikuze.reader.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
@Composable
internal fun TocOrderButton(reversed: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    SectionActionButton(
        text = if (reversed) "倒序" else "正序",
        onClick = onToggle,
        modifier = modifier.semantics { stateDescription = if (reversed) "倒序" else "正序" },
    )
}
