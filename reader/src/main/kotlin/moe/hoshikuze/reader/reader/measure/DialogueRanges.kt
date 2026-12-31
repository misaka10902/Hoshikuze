package moe.hoshikuze.reader.reader.measure
internal fun dialogueRanges(text: String): List<IntRange> {
    val openings = ArrayDeque<Int>()
    val ranges = mutableListOf<IntRange>()
    var lastContent = -1
    var escaped = false
    for ((index, char) in text.withIndex()) {
        if (escaped) {
            escaped = false
            if (!char.isWhitespace()) lastContent = index
            continue
        }
        val expected = when (char) {
            '“', '「', '『' -> {
                openings.addLast(index)
                continue
            }
            '”' -> '“'
            '」' -> '「'
            '』' -> '『'
            '"' -> '"'
            else -> {
                escaped = char == '\\'
                if (!char.isWhitespace()) lastContent = index
                continue
            }
        }
        if (openings.isEmpty() || text[openings.last()] != expected) {
            if (char == '"') openings.addLast(index)
            continue
        }
        val start = openings.removeLast()
        if (lastContent <= start) continue
        while (ranges.isNotEmpty() && ranges.last().first > start) ranges.removeAt(ranges.lastIndex)
        ranges.add(start..index)
    }
    return if (ranges.isEmpty()) emptyList() else ranges
}
