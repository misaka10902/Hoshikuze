package moe.hoshikuze.reader.core.util
import kotlin.math.abs
object ChapterOrdinal {
    private val ORDINAL = Regex("第\\s*([${ChapterTitles.CN_DIGITS}]+)\\s*[章节回话]")
    fun of(title: String?): Int? {
        if (title.isNullOrBlank()) return null
        val m = ORDINAL.find(title) ?: return null
        return ChapterTitles.parseNumber(m.groupValues[1])?.takeIf { it > 0 }
    }
    fun gap(candidate: String?, current: String?): Int? {
        val a = of(candidate) ?: return null
        val b = of(current) ?: return null
        val d = a - b
        return d.takeIf { abs(it) <= maxOf(MIN_SLACK, maxOf(a, b) / 5) }
    }
    private const val MIN_SLACK = 30
}
