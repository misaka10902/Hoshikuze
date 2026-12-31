package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.reader.paginate.PageItem
import moe.hoshikuze.reader.reader.paginate.Paginator
import moe.hoshikuze.reader.reader.render.RenderablePage
import moe.hoshikuze.reader.reader.render.TextSelection
import moe.hoshikuze.reader.reader.render.readableSelectionText
import kotlin.math.abs
internal fun resolveBookmarks(
    marks: List<BookmarkEntity>,
    chapterCount: Int,
): List<BookmarkEntity> = marks.map { mark ->
    val resolved = mark.chapterIndex.takeIf { it in 0 until chapterCount } ?: -1
    if (resolved == mark.chapterIndex) mark else mark.copy(chapterIndex = resolved)
}
private fun Paginator.Result.textBase(index: Int): Int = if (index == 0) {
    (elementOffsets[1] - chapter.title.length).coerceAtLeast(0)
} else elementOffsets[index]
internal fun Paginator.Result.firstVisibleDisplayOffset(page: RenderablePage, hiddenTopPx: Float): Int? {
    if (!complete || elementOffsets.size < 2 || page.spec.chapterIndex != chapter.chapterIndex) return null
    var titleOffset: Int? = null
    for (item in page.spec.items) {
        if (item !is PageItem.TextSlice || item.yTopInPage + item.height <= hiddenTopPx) continue
        val paragraph = page.measured[item.elementIndex] ?: continue
        val top = item.yTopInPage - paragraph.lineTop(item.startLine)
        for (line in item.lineRange) {
            if (top + paragraph.lineBottom(line) <= hiddenTopPx) continue
            var from = paragraph.lineStartOffset(line)
            val to = minOf(paragraph.lineEndOffset(line), paragraph.text.length)
            while (from < to && paragraph.text[from].isWhitespace()) from++
            if (from >= to) continue
            val offset = textBase(item.elementIndex) + from
            if (item.elementIndex != 0) return offset
            titleOffset = offset
            break
        }
    }
    return titleOffset
}
internal fun Paginator.Result.createBookmark(
    bookId: String,
    page: RenderablePage,
    selection: TextSelection? = null,
    displayOffset: Int? = null,
    chapterTitle: String = chapter.title,
): BookmarkEntity? {
    val spec = page.spec
    if (!complete || elementOffsets.size < 2 || chapter.pages.getOrNull(spec.pageIndexInChapter) != spec) return null
    val start: Int
    val end: Int
    val excerpt: String
    if (selection != null) {
        if (selection.isEmpty || selection.elementIndex > selection.endElementIndex) return null
        val first = measured[selection.elementIndex] ?: return null
        val last = measured[selection.endElementIndex] ?: return null
        if (selection.start !in first.text.indices || selection.end !in 1..last.text.length) return null
        start = textBase(selection.elementIndex) + selection.start
        end = textBase(selection.endElementIndex) + selection.end
        if (start < spec.startCharOffset || end > spec.endCharOffset || start >= end) return null
        excerpt = page.readableSelectionText(selection)
    } else {
        val visible = displayOffset ?: firstVisibleDisplayOffset(page, 0f)
        start = visible ?: spec.startCharOffset
        end = start
        excerpt = when {
            visible != null -> visibleText(page, visible, null)?.text?.trimEnd() ?: return null
            spec.items.any { it is PageItem.ImageBox } -> "图片页"
            else -> return null
        }
    }
    val original = textOffsets.toOriginal(start)
    val originalEnd = textOffsets.toOriginal(end)
    if (chapter.pageIndexFor(textOffsets.toDisplay(original)) != spec.pageIndexInChapter ||
        (selection != null && originalEnd <= original) || excerpt.isBlank()
    ) return null
    return BookmarkEntity(
        bookId = bookId,
        chapterIndex = spec.chapterIndex,
        chapterTitle = chapterTitle,
        charOffset = original,
        endOffset = originalEnd,
        excerpt = excerpt,
    )
}
internal fun Paginator.Result.pageBookmarks(
    page: RenderablePage,
    marks: List<BookmarkEntity>,
    includeSelections: Boolean = false,
    firstVisible: Int? = null,
): List<BookmarkEntity> = marks.filter { mark ->
    if (mark.chapterIndex != page.spec.chapterIndex || mark.chapterIndex != chapter.chapterIndex) return@filter false
    if (!includeSelections && mark.endOffset != mark.charOffset) return@filter false
    val start = textOffsets.toDisplay(mark.charOffset)
    if (chapter.pageIndexFor(start) != page.spec.pageIndexInChapter) return@filter false
    firstVisible == null || start == firstVisible || (includeSelections && start > firstVisible)
}
internal fun Paginator.Result.hasPageBookmark(
    page: RenderablePage,
    marks: List<BookmarkEntity>,
    includeSelections: Boolean = false,
    firstVisible: Int? = null,
): Boolean = pageBookmarks(page, marks, includeSelections, firstVisible).isNotEmpty()
internal fun Paginator.Result.relocateBookmark(mark: BookmarkEntity): BookmarkEntity {
    val text = mark.excerpt
    if (!complete || elementOffsets.size < 2 || mark.chapterIndex != chapter.chapterIndex ||
        mark.endOffset <= mark.charOffset || text.length < 4 || '\n' in text
    ) return mark
    val old = textOffsets.toDisplay(mark.charOffset)
    val page = chapter.pages.getOrNull(chapter.pageIndexFor(old)) ?: return mark
    for (item in page.items) {
        if (item !is PageItem.TextSlice) continue
        val i = item.elementIndex
        if (measured[i]?.text?.regionMatches(old - textBase(i), text, 0, text.length) == true) return mark
    }
    var nearest = old
    var distance = Int.MAX_VALUE
    for ((index, paragraph) in measured) {
        if (index == 0 || elementOffsets[index] == elementOffsets[index + 1]) continue
        val base = elementOffsets[index]
        var at = paragraph.text.indexOf(text)
        while (at != -1) {
            if (abs(base + at - old) < distance) {
                nearest = base + at
                distance = abs(nearest - old)
            }
            at = paragraph.text.indexOf(text, at + 1)
        }
    }
    if (nearest == old) return mark
    return mark.copy(charOffset = textOffsets.toOriginal(nearest), endOffset = textOffsets.toOriginal(nearest + text.length))
}
internal fun Paginator.Result.bookmarkHighlight(page: RenderablePage, mark: BookmarkEntity): TextSelection? {
    if (!complete || elementOffsets.size < 2 || mark.chapterIndex != page.spec.chapterIndex ||
        mark.chapterIndex != chapter.chapterIndex
    ) return null
    val start = textOffsets.toDisplay(mark.charOffset)
    if (start !in page.spec.startCharOffset until page.spec.endCharOffset) return null
    val end = mark.endOffset.takeIf { it > mark.charOffset }?.let(textOffsets::toDisplay)
    return visibleText(page, start, end)
}
private const val PAGE_EXCERPT_LENGTH = 80
private fun Paginator.Result.visibleText(page: RenderablePage, start: Int, end: Int?): TextSelection? {
    var selection: TextSelection? = null
    for (item in page.spec.items) {
        if (item !is PageItem.TextSlice) continue
        val i = item.elementIndex
        val paragraph = page.measured[i] ?: continue
        val base = textBase(i)
        val from = maxOf(paragraph.lineStartOffset(item.startLine), start - base)
        var to = minOf(paragraph.lineEndOffset(item.endLine), paragraph.text.length)
        if (from >= to) continue
        if (end != null) {
            to = minOf(to, end - base)
        } else if (to - from > PAGE_EXCERPT_LENGTH) {
            to = from + PAGE_EXCERPT_LENGTH
            if (paragraph.text[to - 1].isHighSurrogate()) to--
        }
        if (from >= to) break
        selection = selection?.copy(endElementIndex = i, end = to) ?: TextSelection(i, from, to, "")
        if (end == null || base + to >= end) break
    }
    return selection?.let { it.copy(text = page.readableSelectionText(it)) }
}
