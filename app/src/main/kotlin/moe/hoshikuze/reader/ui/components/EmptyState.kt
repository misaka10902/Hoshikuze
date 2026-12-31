package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.hoshikuze.reader.data.comic.RiskControlMessage
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
object EmptyStateSpec {
    val IconSize = 56.dp
    val IconSpacing = 14.dp
    val TextSize = 17.sp
    val TextWeight = FontWeight.Normal
    const val TextAlpha = 0.7f
}
enum class EmptyStateKind(val icon: ImageVector, val text: String) {
    Bookmarks(AppIcons.BookmarkFill, "没有书签"),
    ShelfEmpty(AppIcons.RecentTasks, "书架空空如也"),
    WatchedFoldersEmpty(AppIcons.FolderFill, "未设置自动扫描目录"),
    GroupsEmpty(AppIcons.Stitching, "没有分组"),
    BookNotFound(AppIcons.Book, "书籍不存在"),
    NoContent(AppIcons.Profile, "暂无内容"),
    NoCategories(AppIcons.Stitching, "暂无分类"),
    NoDownloads(AppIcons.FileDownloads, "还没有下载过书籍"),
    NoReadingHistory(AppIcons.Activity, "没有阅读记录"),
    NoChapters(AppIcons.Clipboard, "章节为空"),
    SearchNotFound(AppIcons.Search, "没有找到相关书籍"),
    SearchPrompt(AppIcons.Search, "请输入想搜索的文字"),
    SearchResultEmpty(AppIcons.Search, "搜索结果为空"),
    RiskControlled(AppIcons.BrowsingHistory, RiskControlMessage),
    LoadFailed(AppIcons.Report, "加载失败"),
}
internal fun emptyStateForError(error: String?, fallback: EmptyStateKind): EmptyStateKind = when {
    error == null -> fallback
    error == RiskControlMessage -> EmptyStateKind.RiskControlled
    error.contains("不存在") || error.contains("下架") -> EmptyStateKind.BookNotFound
    else -> EmptyStateKind.LoadFailed
}
@Composable
fun EmptyState(kind: EmptyStateKind, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val fill = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        Box(fill, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    kind.icon,
                    contentDescription = null,
                    Modifier.size(EmptyStateSpec.IconSize),
                    tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
                Spacer(Modifier.height(EmptyStateSpec.IconSpacing))
                Text(
                    kind.text,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = EmptyStateSpec.TextAlpha),
                    fontSize = EmptyStateSpec.TextSize,
                    fontWeight = EmptyStateSpec.TextWeight,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
