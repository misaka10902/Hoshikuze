package moe.hoshikuze.reader.ui.reader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.asParagraph
import moe.hoshikuze.reader.core.model.charLength
import moe.hoshikuze.reader.core.model.textOrNull
import moe.hoshikuze.reader.reader.api.ReadPosition
import moe.hoshikuze.reader.reader.paginate.PageSpec
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.CardViewport
import moe.hoshikuze.reader.ui.components.CompactTextField
import moe.hoshikuze.reader.ui.components.ContentListItem
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.PrimaryButton
import moe.hoshikuze.reader.ui.components.SegmentedChoice
import moe.hoshikuze.reader.ui.components.SquircleCorners
import moe.hoshikuze.reader.ui.components.groupedCardItem
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.components.squircleSurface
import moe.hoshikuze.reader.ui.theme.AppShapes
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal const val MAX_READER_TEXT_MATCHES = 500
internal const val MAX_READER_TEXT_QUERY = 120
data class ReaderTextMatch(
    val position: ReadPosition,
    val chapterTitle: String,
    val selection: TextSelection,
    val excerpt: String,
    val excerptMatchStart: Int,
)
data class ReaderTextSearchState(
    val matches: List<ReaderTextMatch> = emptyList(),
    val active: Boolean = false,
    val limited: Boolean = false,
)
internal data class ReaderTextSearchDestination(
    val match: ReaderTextMatch,
    val charOffset: Int,
    val matchNumber: Int,
    val totalMatches: Int,
) {
    fun isOnPage(page: PageSpec?): Boolean = page != null && page.chapterIndex == match.position.chapterIndex &&
        charOffset in page.startCharOffset until page.endCharOffset
}
internal fun readerTextMatches(
    content: ChapterContent,
    chapterIndex: Int,
    title: String,
    query: String,
    limit: Int,
    simplifiedQuery: String = query,
): List<ReaderTextMatch> {
    if (query.isEmpty() || limit <= 0) return emptyList()
    val matches = ArrayList<ReaderTextMatch>()
    val includeSimplified = simplifiedQuery.isNotEmpty() && !simplifiedQuery.equals(query, ignoreCase = true)
    var offset = title.length
    content.elements.forEachIndexed { index, element ->
        val paragraph = element.asParagraph()
        val text = paragraph.textOrNull
        if (text != null) {
            var literalStart = text.indexOf(query, ignoreCase = true)
            var simplifiedStart = if (includeSimplified) {
                text.indexOf(simplifiedQuery, ignoreCase = true)
            } else -1
            while (literalStart >= 0 || simplifiedStart >= 0) {
                val literalFirst = simplifiedStart < 0 || literalStart in 0..simplifiedStart
                val start = if (literalFirst) literalStart else simplifiedStart
                val end = start + if (literalFirst) query.length else simplifiedQuery.length
                val left = (start - 24).coerceAtLeast(0)
                val right = (end + 40).coerceAtMost(text.length)
                val excerpt = (if (left > 0) "…" else "") + text.substring(left, right) +
                    if (right < text.length) "…" else ""
                matches += ReaderTextMatch(
                    ReadPosition(chapterIndex, offset + start),
                    title,
                    TextSelection(index + 1, start, end, text.substring(start, end)),
                    excerpt,
                    start - left + if (left > 0) 1 else 0,
                )
                if (matches.size == limit) return matches
                if (literalFirst) literalStart = text.indexOf(query, end, ignoreCase = true)
                if (!literalFirst || (simplifiedStart == start && simplifiedQuery.length == end - start)) {
                    simplifiedStart = text.indexOf(simplifiedQuery, end, ignoreCase = true)
                }
            }
        }
        offset += paragraph.charLength
    }
    return matches
}
@Composable
internal fun ReaderTextSearchSheet(
    visible: Boolean,
    viewModel: ReaderViewModel,
    onDismiss: () -> Unit,
    onOpenMatch: (ReaderTextMatch) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var searched by rememberSaveable { mutableStateOf(false) }
    var wholeBook by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    if (!visible) return
    val result by viewModel.textSearch.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val submit: () -> Unit = {
        keyboard?.hide()
        focus.clearFocus()
        searched = true
        viewModel.findText(query, wholeBook)
        scope.launch { listState.scrollToItem(0) }
    }
    val sidePadding = Modifier.padding(horizontal = 12.dp)
    val scheme = MiuixTheme.colorScheme
    AppBottomSheet(onDismissRequest = onDismiss, title = "搜索正文", renderInRootScaffold = false) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = Dimens.gapS),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
        ) {
            CompactTextField(
                value = query,
                onValueChange = {
                    query = it.take(MAX_READER_TEXT_QUERY)
                    searched = false
                    viewModel.clearTextSearch()
                },
                placeholder = "输入要搜索的文字",
                onDone = submit,
                modifier = sidePadding,
            )
            PrimaryButton(
                text = "查找",
                onClick = submit,
                enabled = query.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            SegmentedChoice(
                modifier = sidePadding,
                options = listOf("本章", "整书"),
                selectedIndex = if (wholeBook) 1 else 0,
                onSelect = {
                    if (wholeBook != (it == 1)) {
                        wholeBook = it == 1
                        searched = false
                        viewModel.clearTextSearch()
                    }
                },
            )
            val matches = result.matches
            val highlight = SpanStyle(color = scheme.onPrimaryContainer, background = scheme.primaryContainer)
            CardViewport(Modifier.fillMaxWidth()) {
                if (matches.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().pageScroll(),
                            state = listState,
                            overscrollEffect = null,
                        ) {
                            itemsIndexed(
                                matches,
                                key = { _, match -> "${match.position.chapterIndex}:${match.position.charOffset}" },
                            ) { index, match ->
                                val excerpt = remember(match, highlight) {
                                    buildAnnotatedString {
                                        val start = match.excerptMatchStart
                                        val end = start + match.selection.text.length
                                        append(match.excerpt.substring(0, start))
                                        withStyle(highlight) { append(match.excerpt.substring(start, end)) }
                                        append(match.excerpt.substring(end))
                                    }
                                }
                                ContentListItem(
                                    modifier = Modifier.groupedCardItem(index, matches.size),
                                    onClick = { onOpenMatch(match) },
                                ) {
                                    Column {
                                        Text(match.chapterTitle, style = MiuixTheme.textStyles.footnote1, color = scheme.onSurfaceContainerVariant)
                                        Text(excerpt, style = MiuixTheme.textStyles.body2, color = scheme.onSurfaceContainer)
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.sheetPlaceholderHeight)
                                .squircleSurface(settingsCardColor(), SquircleCorners.all(AppShapes.radiusLarge)),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                result.active -> LoadingState(Modifier.fillMaxWidth())
                                !searched -> EmptyState(
                                    EmptyStateKind.SearchPrompt,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                else -> EmptyState(
                                    EmptyStateKind.SearchResultEmpty,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                    }
                }
            }
        }
    }
}
