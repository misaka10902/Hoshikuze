package moe.hoshikuze.reader.ui.reader
import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.ui.components.AppDropdownMenu
import moe.hoshikuze.reader.ui.components.AppIconButton
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.AppMenuItem
import moe.hoshikuze.reader.ui.components.AppPopupAnchorBox
import moe.hoshikuze.reader.ui.components.ContentListDefaults
import moe.hoshikuze.reader.ui.components.ContentListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.formatRelativeTime
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.theme.AppTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal class BookmarkListState {
    val list = LazyListState()
    var readingOrder by mutableStateOf(false)
}
internal fun shownBookmarks(
    items: List<BookmarkEntity>,
    readingOrder: Boolean,
): List<BookmarkEntity> {
    if (!readingOrder) return items
    return items.sortedWith(
        compareBy({ if (it.chapterIndex < 0) Int.MAX_VALUE else it.chapterIndex }, { it.charOffset }, { it.endOffset }),
    )
}
@OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)
@Composable
internal fun ReaderBookmarkList(
    bookmarks: ReaderBookmarksUi,
    state: BookmarkListState,
    topPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val shown = remember(bookmarks.items, state.readingOrder) {
        shownBookmarks(bookmarks.items, state.readingOrder)
    }
    val added = bookmarks.notice?.added?.id
    LaunchedEffect(added, added != null && bookmarks.items.any { it.id == added }) {
        if (added == null) return@LaunchedEffect
        val target = shown.indexOfFirst { it.id == added }
        if (target >= 0) state.list.requestScrollToItem(target)
    }
    val density = LocalDensity.current
    val inset = LocalSheetContentBottomInset.current
    var noticeHeight by remember { mutableStateOf(0.dp) }
    val noticeVisible = bookmarks.notice != null || noticeHeight > Dimens.gapS
    val bottom = if (noticeVisible) inset + noticeHeight + Dimens.gapS else inset
    val motionOn = animationsEnabled()
    val motion = AppTheme.motionScheme
    val placeholder = topPadding + Dimens.sheetPlaceholderHeight + bottom
    Box(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .then(if (shown.isEmpty()) Modifier.height(placeholder) else Modifier),
    ) {
        LazyColumn(
            state = state.list,
            modifier = Modifier
                .fillMaxWidth()
                .pageScroll()
                .verticalScrollBar(
                    state = state.list,
                    trackPadding = PaddingValues(top = topPadding, bottom = bottom),
                    interactive = false,
                ),
            contentPadding = PaddingValues(top = topPadding, bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
            overscrollEffect = null,
        ) {
            itemsIndexed(shown, key = { _, item -> item.id }) { _, item ->
                Box(
                    Modifier.animateItem(
                        fadeInSpec = if (motionOn) motion.defaultEffectsSpec() else null,
                        placementSpec = if (motionOn) motion.defaultSpatialSpec() else null,
                        fadeOutSpec = if (motionOn) motion.fastEffectsSpec() else null,
                    ),
                ) {
                    ReaderGroup { BookmarkItem(item, bookmarks) }
                }
            }
        }
        AnimatedVisibility(
            visible = shown.isEmpty(),
            enter = fadeIn(if (motionOn) tween(220) else tween(0)),
            exit = fadeOut(if (motionOn) tween(140) else tween(0)),
            modifier = Modifier.matchParentSize(),
        ) {
            EmptyState(
                EmptyStateKind.Bookmarks,
                modifier = Modifier.fillMaxSize().padding(top = topPadding, bottom = inset),
            )
        }
        ReaderBookmarkSnackbar(
            bookmarks,
            Modifier.align(Alignment.BottomCenter).padding(bottom = inset)
                .onSizeChanged { noticeHeight = with(density) { it.height.toDp() } },
        )
    }
}
@Composable
private fun BookmarkItem(item: BookmarkEntity, bookmarks: ReaderBookmarksUi) {
    val colors = MiuixTheme.colorScheme
    val available = item.chapterIndex >= 0
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showMore by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf(false) }
    ContentListItem(
        onClick = { bookmarks.onOpen(item) },
        enabled = available,
        contentPadding = PaddingValues(start = Dimens.listHorizontal, top = Dimens.gapL, bottom = Dimens.gapL),
        leadingContent = {
            Icon(
                AppIcons.Bookmark,
                null,
                Modifier.size(25.dp),
                tint = if (available) LocalContentColor.current else colors.onSurfaceContainerVariant,
            )
        },
        trailingContent = {
            AppPopupAnchorBox {
                AppIconButton(onClick = { showMore = true }, contentColor = colors.onSurfaceContainerVariant) {
                    Icon(AppIcons.More, contentDescription = "更多书签操作")
                }
                AppDropdownMenu(
                    expanded = showMore,
                    onDismissRequest = { showMore = false },
                    items = listOf(
                        AppMenuItem("复制摘录", onClick = {
                            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("书签", item.excerpt))) }
                        }),
                        AppMenuItem("删除书签", onClick = { pendingDelete = true }),
                    ),
                    onDismissFinished = {
                        if (pendingDelete) {
                            pendingDelete = false
                            bookmarks.onDelete(item)
                        }
                    },
                )
            }
        },
        supportingContent = {
            val chapter = if (available) item.chapterTitle else "章节已失效 | ${item.chapterTitle}"
            Text(
                "$chapter | ${formatRelativeTime(item.createdAt)}",
                modifier = Modifier.padding(top = Dimens.gapXS),
                style = ContentListDefaults.overlineStyle,
                color = colors.onSurfaceContainerVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Text(
            item.excerpt,
            style = ContentListDefaults.titleStyle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
