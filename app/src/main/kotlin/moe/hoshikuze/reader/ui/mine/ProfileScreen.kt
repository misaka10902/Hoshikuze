package moe.hoshikuze.reader.ui.mine
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.settingsPageColor
import org.koin.compose.viewmodel.koinViewModel
private data class ProfileEntry(
    val heading: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val actionLabel: String,
    val actionEnabled: Boolean,
    val onAction: () -> Unit,
)
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenDownloads: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    viewModel: ProfileViewModel = koinViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        bottomBar = bottomBar,
        topBar = {
            AppTopBar(
                title = "我的",
                scrollBehavior = topBarScroll,
                containerColor = pageColor,
            ) {
                TopBarGlassAction(
                    symbol = TopBarSymbols.Settings,
                    description = "设置",
                    onClick = onOpenSettings,
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding.horizontalOnly())
                .pageScroll()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
        ) {
            val data = ui
            if (data == null) {
                LoadingState()
            } else {
                val entries = listOf(
                    ProfileEntry(
                        heading = "历史记录",
                        icon = AppIcons.Activity,
                        title = if (data.onlineHistoryCount > 0) "看过${data.onlineHistoryCount}本在线书籍" else "还没看过在线书籍",
                        subtitle = "管理在线浏览过的书籍",
                        actionLabel = "查看历史",
                        actionEnabled = data.onlineHistoryCount > 0,
                        onAction = onOpenHistory,
                    ),
                    ProfileEntry(
                        heading = "阅读时长",
                        icon = AppIcons.Book,
                        title = "今天读了${data.todayMinutes}分钟",
                        subtitle = "你已经连续阅读了${data.streakDays}天",
                        actionLabel = "查看详细数据",
                        actionEnabled = true,
                        onAction = onOpenStats,
                    ),
                    ProfileEntry(
                        heading = "本地下载",
                        icon = AppIcons.FileDownloads,
                        title = if (data.downloadedCount > 0) "已下载${data.downloadedCount}本书籍" else "还没有下载过书籍",
                        subtitle = "管理已下载的本地书籍",
                        actionLabel = "查看下载",
                        actionEnabled = data.downloadedCount > 0,
                        onAction = onOpenDownloads,
                    ),
                )
                entries.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(Modifier.height(ProfileSectionSpacing))
                    ProfileSectionHeading(entry.heading)
                    ProfileInfoCard(
                        icon = entry.icon,
                        title = entry.title,
                        subtitle = entry.subtitle,
                        actionLabel = entry.actionLabel,
                        actionEnabled = entry.actionEnabled,
                        onAction = entry.onAction,
                    )
                }
            }
        }
    }
}
