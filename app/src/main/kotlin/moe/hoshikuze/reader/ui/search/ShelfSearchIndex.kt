package moe.hoshikuze.reader.ui.search
import moe.hoshikuze.reader.data.db.entity.BookEntity
data class ShelfSearchResults(val keyword: String, val books: List<BookEntity>)
internal class ShelfSearchIndex(books: List<BookEntity>) {
    private data class Entry(
        val book: BookEntity,
        val title: String,
        val customTitle: String,
        val author: String,
    ) {
        fun match(keyword: String): SearchMatch = when {
            keyword == title || keyword == customTitle -> SearchMatch.EXACT_TITLE
            keyword == author -> SearchMatch.EXACT_AUTHOR
            keyword in title || keyword in customTitle -> SearchMatch.PARTIAL_TITLE
            keyword in author -> SearchMatch.PARTIAL_AUTHOR
            else -> SearchMatch.NONE
        }
    }
    private val entries = books.mapNotNull { book ->
        if (!book.inShelf || book.deleted || book.hidden) return@mapNotNull null
        Entry(
            book = book,
            title = normalizeSearchMatch(book.title),
            customTitle = book.customTitle?.let(::normalizeSearchMatch).orEmpty(),
            author = normalizeSearchAuthor(book.author),
        )
    }
    fun search(normalizedKeyword: String): List<BookEntity> {
        if (normalizedKeyword.isEmpty()) return emptyList()
        return entries.mapNotNull { entry ->
            val match = entry.match(normalizedKeyword)
            if (match == SearchMatch.NONE) null else match to entry.book
        }.sortedBy { it.first }.map { it.second }
    }
}
