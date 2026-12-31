package moe.hoshikuze.reader.core.util
internal object ChapterTitles {
    internal const val CN_DIGITS = "0-9０-９零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾佰仟"
    fun parseNumber(raw: String): Int? {
        val s = raw.map { c -> if (c in '０'..'９') '0' + (c - '０') else c }.joinToString("")
        if (s.all { it.isDigit() }) return s.toIntOrNull()
        if (s.none { it in CN_UNIT_VALUES }) {
            return s.map { CN_DIGIT_VALUES[it] ?: return null }.joinToString("").toIntOrNull()
        }
        if (s.any { it in '0'..'9' }) return null
        var total = 0L
        var section = 0L
        var number = 0L
        var pending = false
        for (c in s) {
            val digit = CN_DIGIT_VALUES[c]
            if (digit != null) {
                if (digit == 0) continue
                if (pending) return null
                number = digit.toLong()
                pending = true
                continue
            }
            when (val unit = CN_UNIT_VALUES[c] ?: return null) {
                10_000 -> {
                    section += number
                    total += section * unit
                    section = 0
                }
                else -> section += (if (number == 0L && unit == 10) 1L else number) * unit
            }
            number = 0
            pending = false
        }
        val v = total + section + number
        return if (v > Int.MAX_VALUE) null else v.toInt()
    }
    private val CN_DIGIT_VALUES = mapOf(
        '零' to 0, '〇' to 0,
        '一' to 1, '壹' to 1,
        '二' to 2, '两' to 2, '贰' to 2,
        '三' to 3, '叁' to 3,
        '四' to 4, '肆' to 4,
        '五' to 5, '伍' to 5,
        '六' to 6, '陆' to 6,
        '七' to 7, '柒' to 7,
        '八' to 8, '捌' to 8,
        '九' to 9, '玖' to 9,
    ) + ('0'..'9').associateWith { it - '0' }
    private val CN_UNIT_VALUES = mapOf(
        '十' to 10, '拾' to 10,
        '百' to 100, '佰' to 100,
        '千' to 1000, '仟' to 1000,
        '万' to 10_000,
    )
}
