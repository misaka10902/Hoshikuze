package moe.hoshikuze.reader.ui.reader
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.reader.flip.ScrollPageState
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.ui.theme.AppTheme
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
internal data class ReaderBookmarksUi(
    val items: List<BookmarkEntity>,
    val hasBookmark: Boolean,
    val pageSaved: Boolean,
    val canAdd: Boolean,
    val onAdd: () -> Unit,
    val onRemove: () -> Unit,
    val onOpen: (BookmarkEntity) -> Unit,
    val onDelete: (BookmarkEntity) -> Unit,
    val notice: BookmarkNotice?,
    val onUndo: (BookmarkNotice) -> Unit,
    val onNoticeDismiss: (BookmarkNotice) -> Unit,
)
@Composable
internal fun rememberReaderBookmarks(
    vm: ReaderViewModel,
    pageUi: ReaderPageUi,
    overlay: ReaderOverlayUi,
    scroll: ScrollPageState,
): ReaderBookmarksUi {
    val items by vm.bookmarks.items.collectAsStateWithLifecycle()
    val notice by vm.bookmarks.notice.collectAsStateWithLifecycle()
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(notice) {
        val active = notice ?: return@LaunchedEffect
        val timeout = accessibility?.calculateRecommendedTimeoutMillis(
            4_000L, containsText = true, containsControls = true,
        ) ?: 4_000L
        delay(timeout)
        vm.bookmarks.dismiss(active)
    }
    val hiddenTop = if (overlay.menuVisible) scroll.hiddenTopPx else 0f
    return remember(vm, pageUi.page, pageUi.nextPage, pageUi.loading, overlay.menuVisible,
        hiddenTop, items, notice) {
        val current = pageUi.page
        val firstVisible = if (hiddenTop > 0 && current != null) {
            vm.bookmarkLayout(current)?.firstVisibleDisplayOffset(current, hiddenTop)
        } else null
        val pastText = hiddenTop > 0 && firstVisible == null
        val page = if (pastText) pageUi.nextPage ?: current else current
        val layout = if (overlay.menuVisible && page != null) vm.bookmarkLayout(page) else null
        val enabled = layout != null && page != null && !pageUi.loading
        val pageMarks = if (layout != null && page != null) {
            layout.pageBookmarks(page, items, includeSelections = true, firstVisible = firstVisible)
        } else emptyList()
        ReaderBookmarksUi(
            items = items,
            hasBookmark = pageMarks.isNotEmpty(),
            pageSaved = page != null && layout?.hasPageBookmark(page, items, firstVisible = firstVisible) == true,
            canAdd = enabled,
            onAdd = { if (enabled) vm.addBookmark(page, hiddenTopPx = if (pastText) 0f else hiddenTop) },
            onRemove = { if (enabled) pageMarks.forEach(vm.bookmarks::delete) },
            onOpen = vm::openBookmark,
            onDelete = vm.bookmarks::delete,
            notice = notice,
            onUndo = vm.bookmarks::undo,
            onNoticeDismiss = vm.bookmarks::dismiss,
        )
    }
}
@Composable
internal fun ReaderBookmarkSnackbar(bookmarks: ReaderBookmarksUi, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val latest by rememberUpdatedState(bookmarks)
    val notice = bookmarks.notice
    LaunchedEffect(notice) {
        host.newestSnackbarData()?.dismiss()
        if (notice == null) return@LaunchedEffect
        val action = if (notice.added != null || notice.deleted != null) "撤销" else null
        when (host.showSnackbar(notice.message, action)) {
            SnackbarResult.ActionPerformed -> latest.onUndo(notice)
            SnackbarResult.Dismissed -> latest.onNoticeDismiss(notice)
        }
    }
    SnackbarHost(state = host, modifier = modifier)
}
@Composable
internal fun bookmarkHighlight(
    vm: ReaderViewModel,
    page: PageSpec?,
    scroll: ScrollPageState,
    tint: Color,
): TextSelection? {
    val landing by vm.bookmarkLanding.collectAsStateWithLifecycle()
    val target = landing ?: return null
    val opacity = remember(target) { Animatable(.20f) }
    val fadeSpec = AppTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(target, page) {
        if (page == target.page) {
            scroll.resetOffset()
            delay(1_500)
            opacity.animateTo(0f, fadeSpec)
            vm.clearBookmarkLanding(target)
        }
    }
    return remember(target, page, tint) {
        if (page == target.page) target.selection?.copy(highlightTint = { tint.copy(alpha = opacity.value) }) else null
    }
}
