package moe.hoshikuze.reader.reader.flip
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import moe.hoshikuze.reader.reader.api.FlipDirection
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.accessibleText
internal fun Modifier.readerPageSemantics(
    page: RenderablePage?,
    canFlip: (FlipDirection) -> Boolean,
    onFlip: (FlipDirection) -> Unit,
    onMenu: () -> Unit,
): Modifier = semantics {
    page?.let { contentDescription = it.accessibleText() }
    onClick(label = "打开菜单") {
        onMenu()
        true
    }
    customActions = buildList {
        if (canFlip(FlipDirection.FORWARD)) {
            add(CustomAccessibilityAction("下一页") { onFlip(FlipDirection.FORWARD); true })
        }
        if (canFlip(FlipDirection.BACKWARD)) {
            add(CustomAccessibilityAction("上一页") { onFlip(FlipDirection.BACKWARD); true })
        }
    }
}
