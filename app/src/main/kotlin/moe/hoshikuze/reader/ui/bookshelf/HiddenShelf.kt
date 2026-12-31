package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.ui.search.normalizeSearchAuthor
import moe.hoshikuze.reader.ui.search.normalizeSearchMatch
private fun hiddenSearchTerms(books: List<BookEntity>) = sequence {
    for (book in books) {
        if (!book.hidden) continue
        yield(normalizeSearchMatch(book.title))
        book.customTitle?.let { yield(normalizeSearchMatch(it)) }
        if (book.author.isNotBlank()) {
            yield(normalizeSearchAuthor(book.author))
            if (book.author.trimStart().startsWith("作者")) yield(normalizeSearchMatch(book.author))
        }
    }
}.filter { it.isNotEmpty() }
private fun String.overlaps(keyword: String) = contains(keyword) || keyword.contains(this)
internal fun visibleSearchHistory(history: List<String>, books: List<BookEntity>): List<String> {
    val hidden = hiddenSearchTerms(books).toList()
    if (hidden.isEmpty()) return history
    return history.filterNot { keyword ->
        val k = normalizeSearchMatch(keyword)
        k.isNotEmpty() && hidden.any { it.overlaps(k) }
    }
}
internal fun revealsHiddenBook(
    keyword: String,
    books: List<BookEntity>,
    hiddenLocked: Boolean,
): Boolean {
    if (!hiddenLocked) return false
    val k = normalizeSearchMatch(keyword)
    return k.isNotEmpty() && hiddenSearchTerms(books).any { it.overlaps(k) }
}
