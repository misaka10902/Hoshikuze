package moe.hoshikuze.reader.ui.bookshelf
import moe.hoshikuze.reader.data.comic.ComicShelfItem
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.ShelfGroups
internal data class BookshelfContent(
    val allBooks: List<BookEntity>,
    val books: List<BookEntity>,
    val groups: List<String>,
    val group: String?,
    val allHidden: Boolean,
) {
    fun selectedBooks(selected: Set<String>, showHidden: Boolean): List<BookEntity> =
        if (selected.isEmpty()) emptyList() else books.filter { it.id in selected && (showHidden || !it.hidden) }
}
internal fun bookshelfContent(
    allBooks: List<BookEntity>,
    group: String?,
    showHidden: Boolean,
    frozenOrder: List<String>?,
    comics: List<ComicShelfItem> = emptyList(),
): BookshelfContent {
    val accessible = if (showHidden) allBooks else allBooks.filterNot { it.hidden }
    val groups = (accessible.asSequence().flatMap { ShelfGroups.names(it.groupName) } +
        comics.asSequence().flatMap { ShelfGroups.names(it.groupName) })
        .distinct()
        .sorted()
        .toList()
    val activeGroup = group?.takeIf { it == BookshelfViewModel.UNGROUPED || it in groups }
    val visible = if (activeGroup == null) accessible else accessible.filter { it.inBookshelfGroup(activeGroup) }
    val ordered = when {
        frozenOrder == null -> visible
        visible.size == frozenOrder.size && visible.indices.all { visible[it].id == frozenOrder[it] } -> visible
        else -> {
            val remaining = visible.associateByTo(LinkedHashMap<String, BookEntity>(visible.size * 2)) { it.id }
            buildList(visible.size) {
                for (id in frozenOrder) remaining.remove(id)?.let { add(it) }
                addAll(remaining.values)
            }
        }
    }
    return BookshelfContent(
        allBooks = allBooks,
        books = ordered,
        groups = groups,
        group = activeGroup,
        allHidden = allBooks.isNotEmpty() && accessible.isEmpty(),
    )
}
internal fun BookEntity.inBookshelfGroup(group: String?): Boolean = group.inGroup(groupName)
internal fun ComicShelfItem.inBookshelfGroup(group: String?): Boolean = group.inGroup(groupName)
private fun String?.inGroup(groupName: String): Boolean = when (this) {
    null -> true
    BookshelfViewModel.UNGROUPED -> groupName.isBlank()
    else -> this in ShelfGroups.names(groupName)
}
