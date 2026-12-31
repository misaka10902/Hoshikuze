package moe.hoshikuze.reader.ui.comic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import moe.hoshikuze.reader.data.comic.ComicComment
import moe.hoshikuze.reader.data.comic.ComicRepository
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.SheetCardAlpha
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.expandEnter
import moe.hoshikuze.reader.ui.components.expandExit
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private const val MAX_COMMENTS = 2000
private val CommentCardShape = RoundedCornerShape(20.dp)
private val CommentStateHeight = 220.dp

private sealed interface CommentPhase {
    data class Loading(val text: String) : CommentPhase
    data class Empty(val icon: ImageVector?, val text: String) : CommentPhase
    data object Content : CommentPhase
}

@Composable
fun ComicCommentsSheet(
    comicId: String,
    onDismiss: () -> Unit,
) {
    val repo = koinInject<ComicRepository>()
    val scheme = MiuixTheme.colorScheme
    val scrollState = rememberScrollState()
    val scrolled by remember {
        derivedStateOf { scrollState.value > 0 }
    }
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<CommentPhase>(CommentPhase.Loading("正在加载评论")) }
    var comments by remember { mutableStateOf<List<ComicComment>>(emptyList()) }
    var offset by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    var expandedReplies by remember { mutableStateOf<Set<String>>(emptySet()) }
    var replies by remember { mutableStateOf<Map<String, List<ComicComment>>>(emptyMap()) }
    var repliesLoading by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(comicId) {
        loading = true
        phase = CommentPhase.Loading("正在加载评论")
        comments = emptyList()
        endReached = false
        expandedReplies = emptySet()
        replies = emptyMap()
        repliesLoading = emptySet()
        offset = 0
        repo.comments(comicId, offset = 0, limit = 20).fold(
            onSuccess = { page ->
                comments = page.comments
                offset = page.nextOffset
                endReached = page.comments.isEmpty() || page.comments.size >= page.total || page.comments.size >= MAX_COMMENTS
                loading = false
                phase = if (page.comments.isEmpty()) {
                    CommentPhase.Empty(AppIcons.MessagesFill, "没有评论")
                } else {
                    CommentPhase.Content
                }
                scrollState.scrollTo(0)
            },
            onFailure = {
                loading = false
                phase = CommentPhase.Empty(AppIcons.MessagesFill, "加载失败")
            },
        )
    }

    val nearBottomThreshold = with(LocalDensity.current) { 240.dp.roundToPx() }
    val nearBottom by remember(scrollState, nearBottomThreshold) {
        derivedStateOf { scrollState.isNearBottom(nearBottomThreshold) }
    }
    LaunchedEffect(nearBottom, comments.size, loading) {
        if (!nearBottom || loading || loadingMore || endReached || comments.isEmpty()) return@LaunchedEffect
        loadingMore = true
        try {
            repo.comments(comicId, offset = offset, limit = 20).fold(
                onSuccess = { page ->
                    val merged = (comments + page.comments).distinctBy { it.id }
                    comments = merged
                    offset = page.nextOffset
                    endReached = page.comments.isEmpty() || merged.size >= page.total || merged.size >= MAX_COMMENTS
                },
                onFailure = { endReached = true },
            )
        } finally {
            loadingMore = false
        }
    }

    fun toggleReplies(comment: ComicComment) {
        if (comment.id in expandedReplies) {
            expandedReplies = expandedReplies - comment.id
            return
        }
        expandedReplies = expandedReplies + comment.id
        if (replies[comment.id] != null || comment.id in repliesLoading) return
        repliesLoading = repliesLoading + comment.id
        scope.launch {
            val collected = mutableListOf<ComicComment>()
            var pageOffset = 0
            var pages = 0
            while (pages < 20) {
                val page = repo.comments(comicId, offset = pageOffset, limit = 10, replyId = comment.id)
                    .getOrNull() ?: break
                collected += page.comments
                if (page.comments.isEmpty() || collected.size >= page.total) break
                pageOffset = page.nextOffset
                pages++
            }
            replies = replies + (comment.id to collected.distinctBy { it.id })
            repliesLoading = repliesLoading - comment.id
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "评论",
        progressiveHeader = true,
        scrollOffset = { if (scrolled) 1f else 0f },
        immersive = true,
        startAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Close,
                description = "关闭",
                onClick = { dismiss() },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                .verticalScroll(scrollState, overscrollEffect = null)
                .padding(top = LocalAppSheetTopInset.current)
                .padding(bottom = LocalSheetContentBottomInset.current),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(CommentCardShape)
                    .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha))
                    .padding(PaddingValues(vertical = 8.dp)),
            ) {
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(animationSpec = tween(220)),
                            initialContentExit = fadeOut(animationSpec = tween(140)),
                            sizeTransform = SizeTransform(
                                clip = true,
                                sizeAnimationSpec = { _, _ -> tween(280, easing = FastOutSlowInEasing) },
                            ),
                        )
                    },
                    label = "commentSheetPhase",
                ) { current ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (current) {
                            is CommentPhase.Loading -> CommentStateBox {
                                CommentRefreshIndicator(current.text)
                            }

                            is CommentPhase.Empty -> CommentStateBox {
                                CommentEmptyState(icon = current.icon, text = current.text)
                            }

                            CommentPhase.Content -> {
                                comments.forEach { comment ->
                                    CommentRow(comment)
                                    if (comment.replyCount > 0) {
                                        val expanded = comment.id in expandedReplies
                                        ReplyToggleRow(
                                            text = if (expanded) "收起" else "${comment.replyCount}条评论",
                                            expanded = expanded,
                                            onClick = { toggleReplies(comment) },
                                        )
                                        AnimatedVisibility(
                                            visible = expanded && replies[comment.id] != null,
                                            enter = expandEnter(),
                                            exit = expandExit(),
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                replies[comment.id].orEmpty().forEach { reply ->
                                                    CommentRow(
                                                        comment = reply,
                                                        modifier = Modifier.padding(start = 14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                                if (!endReached) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .padding(top = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        InfiniteProgressIndicator(
                                            color = scheme.onSurfaceSecondary,
                                            size = 20.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.ScrollState.isNearBottom(threshold: Int): Boolean {
    if (maxValue <= 0) return true
    return value >= maxValue - threshold
}

@Composable
private fun CommentStateBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(CommentStateHeight),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun CommentRefreshIndicator(text: String) {
    val scheme = MiuixTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InfiniteProgressIndicator(
            color = scheme.onSurfaceSecondary,
            size = 24.dp,
            strokeWidth = 2.5.dp,
            orbitingDotSize = 2.5.dp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            color = scheme.onSurfaceSecondary,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun CommentEmptyState(
    icon: ImageVector?,
    text: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) {
            Image(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.disabledOnSecondaryVariant),
            )
            Spacer(Modifier.height(14.dp))
        }
        Text(
            text = text,
            color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.7f),
            fontSize = 17.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CommentRow(
    comment: ComicComment,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val dateText = comment.createAt.take(10)
    val name = if (comment.parentUserName.isNullOrBlank()) {
        comment.userName
    } else {
        "${comment.userName} 回复 ${comment.parentUserName}"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .padding(horizontal = 26.dp, vertical = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = name,
                color = scheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (dateText.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = dateText,
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = comment.content,
            color = scheme.onSurface,
            fontSize = 16.sp,
            lineHeight = 25.sp,
        )
    }
}

@Composable
private fun ReplyToggleRow(
    text: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = press,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = if (expanded) AppIcons.PageUp else AppIcons.PageDown,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = scheme.primary,
        )
        Text(
            text = text,
            color = scheme.primary,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}
