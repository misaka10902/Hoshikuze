package moe.hoshikuze.reader.reader.paginate
class ChapterTextOffsets private constructor(
    private val changes: List<Change>,
    private val next: ChapterTextOffsets?,
) {
    constructor(changes: List<Change>) : this(changes, null)
    data class Change(
        val originalStart: Int, val originalEnd: Int, val displayStart: Int, val displayEnd: Int,
        val removedAnchor: Int = displayStart,
    )
    fun toDisplay(original: Int): Int {
        val offset = map(original, toDisplay = true)
        return next?.toDisplay(offset) ?: offset
    }
    fun toOriginal(display: Int): Int = map(next?.toOriginal(display) ?: display, toDisplay = false)
    fun then(displayOffsets: ChapterTextOffsets): ChapterTextOffsets = when {
        this === Identity -> displayOffsets
        displayOffsets === Identity -> this
        else -> ChapterTextOffsets(changes, next?.then(displayOffsets) ?: displayOffsets)
    }
    private fun map(offset: Int, toDisplay: Boolean): Int {
        if (offset == Int.MAX_VALUE) return offset
        var low = 0
        var high = changes.size
        while (low < high) {
            val mid = (low + high) ushr 1
            val change = changes[mid]
            val start = if (toDisplay) change.originalStart else change.displayStart
            if (start <= offset) low = mid + 1 else high = mid
        }
        if (low == 0) return offset
        val change = changes[low - 1]
        val fromEnd = if (toDisplay) change.originalEnd else change.displayEnd
        val toEnd = if (toDisplay) change.displayEnd else change.originalEnd
        if (offset >= fromEnd) return offset + (toEnd - fromEnd)
        if (toDisplay && change.displayStart == change.displayEnd) return change.removedAnchor
        val fromStart = if (toDisplay) change.originalStart else change.displayStart
        val toStart = if (toDisplay) change.displayStart else change.originalStart
        return toStart + (offset - fromStart).coerceAtMost((toEnd - toStart - 1).coerceAtLeast(0))
    }
    companion object {
        val Identity = ChapterTextOffsets(emptyList())
    }
}
