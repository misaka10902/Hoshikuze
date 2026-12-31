package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.repo.FolderBook
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppDropdownMenu
import moe.hoshikuze.reader.ui.components.AppMenuItem
import moe.hoshikuze.reader.ui.components.CardViewport
import moe.hoshikuze.reader.ui.components.ContentListDefaults
import moe.hoshikuze.reader.ui.components.ContentListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.SectionActionButton
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingGroup
import moe.hoshikuze.reader.ui.components.SettingGroupPosition
import moe.hoshikuze.reader.ui.components.SettingRow
import moe.hoshikuze.reader.ui.components.SwitchRow
import moe.hoshikuze.reader.ui.components.cardMargin
import moe.hoshikuze.reader.ui.components.groupedCardItem
import moe.hoshikuze.reader.ui.components.pageScroll
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Text
@Composable
internal fun ImportBooksMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onManageFolders: () -> Unit,
) {
    AppDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        items = listOf(
            AppMenuItem(
                "选择文件",
                onClick = {
                    onDismiss()
                    onPickFiles()
                },
            ),
            AppMenuItem(
                "选择文件夹",
                onClick = {
                    onDismiss()
                    onPickFolder()
                },
            ),
            AppMenuItem("自动扫描目录", onClick = { onDismiss(); onManageFolders() }),
        ),
    )
}
@Composable
internal fun FolderImportHost(viewModel: BookshelfViewModel) {
    val state by viewModel.folderImport.collectAsStateWithLifecycle()
    state?.let { s ->
        FolderImportSheet(
            state = s,
            onToggle = viewModel::toggleFolderBook,
            onSelectAll = viewModel::setAllFolderBooks,
            onConfirm = viewModel::importFolder,
            onDismiss = viewModel::dismissFolderImport,
        )
    }
}
@Composable
internal fun FolderImportSheet(
    state: FolderImportState,
    onToggle: (Uri) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onConfirm: (FolderImportState.Ready, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "导入文件夹",
        startAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Close,
                description = "关闭",
                onClick = { dismiss() },
            )
        },
    ) {
        when (state) {
            is FolderImportState.Scanning -> LoadingState(
                Modifier.fillMaxWidth().height(Dimens.sheetPlaceholderHeight),
                label = if (state.found == 0) "正在查找…" else "正在查找… 已找到${state.found}本",
            )
            is FolderImportState.Ready -> FolderBookList(
                state, onToggle, onSelectAll,
                onConfirm = { ready, grouped, watch -> dismiss { onConfirm(ready, grouped, watch) } },
            )
        }
    }
}
@Composable
private fun FolderBookList(
    state: FolderImportState.Ready,
    onToggle: (Uri) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onConfirm: (FolderImportState.Ready, Boolean, Boolean) -> Unit,
) {
    var groupByFolder by remember(state.treeUri) { mutableStateOf(state.groupByFolder) }
    var watchRequested by remember(state.treeUri) { mutableStateOf(state.autoScan) }
    val watch = watchRequested && !state.truncated
    val groups = remember(state.books) { state.books.groupBy { it.folder }.toList() }
    val notOnShelf = remember(state.books, state.onShelf) { state.books.count { it.uri !in state.onShelf } }
    val chosen = state.books.filter { it.uri in state.selected }
    Column(Modifier.fillMaxWidth()) {
        SettingGroup {
            SwitchRow(
                title = "按文件夹分组",
                checked = groupByFolder, onCheckedChange = { groupByFolder = it },
                position = SettingGroupPosition.First,
            )
            SwitchRow(
                title = "自动扫描此目录",
                checked = if (state.truncated) state.autoScan else watch,
                onCheckedChange = { watchRequested = it },
                enabled = !state.truncated,
                position = SettingGroupPosition.Last,
            )
        }
        if (state.books.isNotEmpty()) {
            val all = state.books.all { it.uri in state.onShelf || it.uri in state.selected }
            SectionHeader(
                text = "发现${state.books.size}本书籍",
                trailing = if (notOnShelf > 0) {
                    {
                        SectionActionButton(
                            text = if (all) "全不选" else "全选",
                            onClick = { onSelectAll(!all) },
                        )
                    }
                } else null,
            )
            CardViewport(
                modifier = Modifier.fillMaxWidth(),
                clipBottom = true,
            ) {
                val orderedBooks = remember(groups) { groups.flatMap { it.second } }
                LazyColumn(modifier = Modifier.pageScroll(), overscrollEffect = null) {
                    itemsIndexed(orderedBooks, key = { _, b -> b.uri.toString() }) { i, book ->
                        FolderBookRow(
                            book = book,
                            onShelf = book.uri in state.onShelf,
                            checked = book.uri in state.selected,
                            onToggle = { onToggle(book.uri) },
                            modifier = Modifier.groupedCardItem(i, orderedBooks.size),
                        )
                    }
                }
            }
        }
        PrimaryButton(
            text = if (chosen.isEmpty() && watch) "开启自动扫描" else if (chosen.isEmpty()) "导入" else "导入${chosen.size}本",
            onClick = { onConfirm(state, groupByFolder, watch) },
            enabled = chosen.isNotEmpty() || watch,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = cardMargin())
                .padding(top = Dimens.gapM),
        )
    }
}
@Composable
private fun FolderBookRow(
    book: FolderBook,
    onShelf: Boolean,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    ContentListItem(
        checked = checked,
        onCheckedChange = { onToggle() },
        modifier = modifier,
        colors = ContentListDefaults.plainColors(),
        trailingContent = {
            Checkbox(
                state = ToggleableState(checked),
                onClick = null,
                modifier = Modifier.clearAndSetSemantics {},
            )
        },
        supportingContent = {
            Text(
                buildString {
                    if (onShelf) append("已在书架 | ")
                    append(book.format)
                    if (book.size > 0) append(" | ").append(Formatter.formatShortFileSize(context, book.size))
                },
                style = ContentListDefaults.supportingStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            book.name,
            style = ContentListDefaults.titleStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
@Composable
internal fun WatchedFoldersSheet(
    folders: List<moe.hoshikuze.reader.data.repo.WatchedFolder>,
    onToggle: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit,
    onScan: () -> Unit,
    scanning: Boolean,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(onDismissRequest = onDismiss, title = "自动扫描目录") {
        Column(Modifier.fillMaxWidth()) {
            CardViewport(
                modifier = Modifier.fillMaxWidth(),
                clipBottom = true,
            ) {
                LazyColumn(modifier = Modifier.pageScroll(), overscrollEffect = null) {
                    if (folders.isEmpty()) item {
                        EmptyState(
                            EmptyStateKind.WatchedFoldersEmpty,
                            modifier = Modifier.fillMaxWidth().height(Dimens.sheetPlaceholderHeight),
                        )
                    }
                    itemsIndexed(folders, key = { _, folder -> folder.uri }) { _, folder ->
                        SettingGroup {
                            SwitchRow(
                                title = folder.name,
                                subtitle = folder.status,
                                checked = folder.enabled,
                                onCheckedChange = { onToggle(folder.uri, it) },
                                position = SettingGroupPosition.First,
                            )
                            SettingRow(
                                title = "移除目录",
                                subtitle = "已导入的书籍仍会保留",
                                destructive = true,
                                onClick = { onRemove(folder.uri) },
                                position = SettingGroupPosition.Last,
                            )
                        }
                    }
                }
            }
            PrimaryButton(
                text = if (scanning) "正在扫描…" else "立即扫描",
                onClick = onScan,
                enabled = !scanning && folders.any { it.enabled },
                modifier = Modifier.fillMaxWidth().padding(horizontal = cardMargin()).padding(top = Dimens.gapM),
            )
        }
    }
}
