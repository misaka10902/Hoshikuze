package moe.hoshikuze.reader.ui.reader
import moe.hoshikuze.reader.core.util.VolumeChapterTitle
import moe.hoshikuze.reader.data.prefs.BookTocRule
internal data class TocVolume(val firstChapter: Int, val title: VolumeChapterTitle)
internal data class TocDisplayRow(val item: TocItem, val title: String, val volumeHeading: String?)
internal fun tocChapterPercent(index: Int, chapterCount: Int): Int {
    if (chapterCount <= 0) return 0
    return ((index + 1L).coerceIn(0L, chapterCount.toLong()) * 100 / chapterCount).toInt()
}
internal fun tocVolumes(titles: List<String>): List<TocVolume?> {
    var previous: String? = null
    var start = 0
    return titles.mapIndexed { index, title ->
        val parts = VolumeChapterTitle.parse(title)
        val volume = parts?.volume
        if (previous != volume) start = index
        previous = volume
        parts?.let { TocVolume(start, it) }
    }
}
internal fun displayToc(
    toc: List<TocItem>,
    volumes: List<TocVolume?>,
    rule: BookTocRule,
    reversed: Boolean = false,
    query: String = "",
    titles: List<String>? = null,
    simplifiedQuery: String = query,
    currentKey: Int? = null,
): List<TocDisplayRow> = if (query.isEmpty() && rule == BookTocRule.ORIGINAL) {
    object : AbstractList<TocDisplayRow>() {
        override val size: Int get() = toc.size
        override fun get(index: Int): TocDisplayRow {
            val source = if (reversed) toc.lastIndex - index else index
            val item = toc[source]
            return TocDisplayRow(item, titles?.get(source) ?: item.title, null)
        }
    }
} else buildList {
    val indices = if (reversed) toc.indices.reversed() else toc.indices
    val matchedTargets = if (query.isNotEmpty()) HashMap<Pair<Int, String?>, Int>() else null
    val alternative = simplifiedQuery.takeIf { it.isNotEmpty() && it != query }
    var previousVolume: Int? = null
    for (index in indices) {
        val item = toc[index]
        val fullTitle = titles?.get(index) ?: item.title
        val volume = if (rule == BookTocRule.ORIGINAL) null else volumes.getOrNull(index)
        val title = volume?.title?.chapter ?: fullTitle
        if (query.isNotEmpty() && !fullTitle.contains(query, ignoreCase = true) &&
            (alternative == null || !fullTitle.contains(alternative, ignoreCase = true))
        ) continue
        if (matchedTargets != null) {
            val target = item.index to item.anchor
            val previous = matchedTargets[target]
            matchedTargets[target] = previous ?: size
            if (previous != null) {
                val row = get(previous)
                if (currentKey != null && item.key == currentKey && row.item.key != currentKey) set(previous, row.copy(item = item))
                continue
            }
        }
        val heading = volume?.title?.volume.takeIf {
            rule == BookTocRule.GROUP_VOLUMES && volume?.firstChapter != previousVolume
        }
        add(TocDisplayRow(item, title, heading))
        previousVolume = volume?.firstChapter
    }
}
