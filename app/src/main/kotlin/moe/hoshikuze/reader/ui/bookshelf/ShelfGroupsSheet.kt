package moe.hoshikuze.reader.ui.bookshelf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.hoshikuze.reader.data.db.entity.ShelfGroups
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.CompactTextField
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LocalDialogConfirm
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.cardMargin
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
internal fun ShelfGroupsSheet(
    groupNames: List<String>,
    groups: List<String>,
    onDismiss: () -> Unit,
    onSave: (Map<String, Boolean>) -> Unit,
) {
    val counts = remember(groupNames) { groupNames.flatMap(ShelfGroups::names).groupingBy { it }.eachCount() }
    val changes = remember { mutableStateMapOf<String, Boolean>() }
    var showAddGroup by remember { mutableStateOf(false) }
    val names = groups + changes.keys.filterNot { it in groups }
    val scheme = MiuixTheme.colorScheme
    AppBottomSheet(
        title = "设置分组",
        onDismissRequest = onDismiss,
        startAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Close,
                description = "关闭",
                onClick = { dismiss() },
            )
        },
        endAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Add,
                description = "添加分组",
                onClick = { showAddGroup = true },
            )
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            SheetCard(Modifier.padding(horizontal = 12.dp)) {
                if (names.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(Dimens.sheetPlaceholderHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(EmptyStateKind.GroupsEmpty)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp),
                        overscrollEffect = null,
                    ) {
                        itemsIndexed(names, key = { _, name -> name }) { index, name ->
                            val count = counts[name] ?: 0
                            val mixed = name !in changes && count in 1 until groupNames.size
                            val checked = changes[name] ?: (count == groupNames.size)
                            val state = when {
                                mixed -> ToggleableState.Indeterminate
                                checked -> ToggleableState.On
                                else -> ToggleableState.Off
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .triStateToggleable(
                                        state = state,
                                        role = Role.Checkbox,
                                        onClick = { changes[name] = !checked },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    name,
                                    modifier = Modifier.weight(1f),
                                    color = scheme.onSurface,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Checkbox(
                                    state = state,
                                    onClick = null,
                                    modifier = Modifier.size(24.dp).clearAndSetSemantics {},
                                )
                            }
                        }
                    }
                }
            }
            if (names.isNotEmpty()) {
                PrimaryButton(
                    text = "确定",
                    enabled = groupNames.isNotEmpty() && changes.isNotEmpty(),
                    onClick = {
                        val edits = changes.toMap()
                        dismiss { onSave(edits) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = cardMargin())
                        .padding(top = Dimens.gapM),
                )
            }
        }
    }
    if (showAddGroup) {
        AddGroupDialog(
            onDismiss = { showAddGroup = false },
            onConfirm = { name ->
                changes[name] = true
                showAddGroup = false
            },
        )
    }
}
@Composable
private fun SheetCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .squircleSurface(settingsCardColor(), AppShapes.radiusLarge),
    ) {
        content()
    }
}
@Composable
private fun AddGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = "添加分组",
        confirmText = "确定",
        dismissText = "取消",
        confirmEnabled = name.isNotBlank(),
        closeOnConfirm = true,
        onConfirm = { onConfirm(name.trim()) },
    ) {
        CompactTextField(
            value = name,
            onValueChange = { name = it.replace('\n', ' ').replace('\r', ' ') },
            placeholder = "分组名称",
            onDone = LocalDialogConfirm.current,
        )
    }
}
