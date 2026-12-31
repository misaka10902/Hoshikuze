package moe.hoshikuze.reader.ui.reader
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import moe.hoshikuze.reader.reader.render.SelectionEnd
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.SelectionAction
import moe.hoshikuze.reader.ui.components.toNavigationItems
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassActionBar
@Composable
internal fun ReaderSelectionBar(
    selectedText: String,
    visible: Boolean,
    onCopy: () -> Unit,
    onBookmark: () -> Unit,
    onStepBoundary: (SelectionEnd, Boolean) -> Boolean,
    modifier: Modifier = Modifier,
    pageBackdrop: LayerBackdrop? = null,
) {
    val actions = remember(onCopy, onBookmark) {
        listOf(
            SelectionAction("复制", AppIcons.Copy, onClick = onCopy),
            SelectionAction("书签", AppIcons.AddBookmark, onClick = onBookmark),
        )
    }
    val items = remember(actions) { actions.toNavigationItems() }
    val currentActions by rememberUpdatedState(actions)
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            withFrameNanos { }
            presented = true
        } else {
            presented = false
        }
    }
    GlassActionBar(
        items = items,
        onAction = { currentActions[it].onClick() },
        backdrop = pageBackdrop,
        modifier = modifier
            .windowInsetsPadding(
                WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal),
            )
            .semantics {
                stateDescription = "已选择：$selectedText"
                customActions = listOf(
                    CustomAccessibilityAction("起点向前移动一个字符") { onStepBoundary(SelectionEnd.START, false) },
                    CustomAccessibilityAction("起点向后移动一个字符") { onStepBoundary(SelectionEnd.START, true) },
                    CustomAccessibilityAction("终点向前移动一个字符") { onStepBoundary(SelectionEnd.END, false) },
                    CustomAccessibilityAction("终点向后移动一个字符") { onStepBoundary(SelectionEnd.END, true) },
                )
            },
        visible = presented,
        defaultWindowInsetsPadding = false,
    )
}
