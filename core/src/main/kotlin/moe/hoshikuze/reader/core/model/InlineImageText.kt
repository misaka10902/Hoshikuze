package moe.hoshikuze.reader.core.model
fun ContentElement.Paragraph.inlineImageSpaceOffsets(): List<Int> =
    text.inlineImageSpaceOffsets(inlineImages.asSequence().filter { it.spaceBefore || it.spaceAfter }.map(InlineImage::offset))
fun String.inlineImageSpaceOffsets(offsets: Sequence<Int>): List<Int> =
    offsets.filter { it > 0 && it < length && !this[it - 1].isWhitespace() && !this[it].isWhitespace() }
        .distinct().sorted().toList()
fun String.withInlineImageSpaces(offsets: List<Int>, start: Int = 0, end: Int = length): String {
    if (offsets.isEmpty()) return substring(start, end)
    return buildString {
        var previous = start
        for (offset in offsets) {
            if (offset <= previous || offset >= end) continue
            append(this@withInlineImageSpaces, previous, offset)
            append(' ')
            previous = offset
        }
        append(this@withInlineImageSpaces, previous, end)
    }
}
