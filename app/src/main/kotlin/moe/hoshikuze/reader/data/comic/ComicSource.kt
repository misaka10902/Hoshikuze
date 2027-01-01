package moe.hoshikuze.reader.data.comic

/** Native sources only. IDs are persisted independently of tab order. */
enum class ComicSource(
    val id: String,
    val label: String,
    val shortLabel: String,
    val settingsLabel: String = label,
) {
    COPY("copy", "拷贝漫画", "拷贝"),
    JM("jm", "JM漫画", "JM", "JMComics");

    companion object {
        fun fromId(id: String?): ComicSource = entries.firstOrNull { it.id == id } ?: COPY
    }
}

@ConsistentCopyVisibility
internal data class SourceSelection private constructor(
    val enabled: List<ComicSource>,
    val active: ComicSource,
) {
    fun toggle(source: ComicSource): SourceSelection {
        val next = if (source in enabled) enabled - source else enabled + source
        if (next.isEmpty()) return this
        return restore(next.map { it.id }.toSet(), active.id)
    }

    companion object {
        fun restore(ids: Set<String>?, activeId: String?): SourceSelection {
            // Old installations showed both tabs and used the saved ID only for focus.
            val enabled = ComicSource.entries.filter { ids == null || it.id in ids }
                .ifEmpty { listOf(ComicSource.COPY) }
            return SourceSelection(enabled, enabled.find { it.id == activeId } ?: enabled.first())
        }
    }
}
