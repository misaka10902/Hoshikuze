package moe.hoshikuze.reader.ui.stats
import moe.hoshikuze.reader.data.db.entity.ReadingStatEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
data class ReadingSummary(
    val todayMillis: Long = 0,
    val weekMillis: Long = 0,
    val yearMillis: Long = 0,
    val totalMillis: Long = 0,
    val activeDays: Int = 0,
    val streakDays: Int = 0,
    val daily: Map<Long, Long> = emptyMap(),
    val topBooks: List<Pair<String, Long>> = emptyList(),
) {
    val isEmpty: Boolean get() = totalMillis <= 0
}
internal const val ACTIVE_DAY_MILLIS = 60_000L
fun summarize(
    rows: List<ReadingStatEntity>,
    today: LocalDate,
    topN: Int = 5,
    rankingStart: LocalDate = today.withDayOfYear(1),
): ReadingSummary {
    if (rows.isEmpty()) return ReadingSummary()
    val daily = HashMap<Long, Long>()
    val yearBooks = HashMap<String, Long>()
    val todayDay = today.toEpochDay()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
    val yearStart = today.withDayOfYear(1).toEpochDay()
    val rankingStartDay = rankingStart.toEpochDay()
    var total = 0L
    rows.forEach { r ->
        daily.merge(r.day, r.millis, Long::plus)
        total += r.millis
        if (r.day in rankingStartDay..todayDay) yearBooks.merge(r.bookId, r.millis, Long::plus)
    }
    fun active(day: Long) = (daily[day] ?: 0L) >= ACTIVE_DAY_MILLIS
    var cursor = if (active(todayDay)) todayDay else todayDay - 1
    var streak = 0
    while (active(cursor)) {
        streak++
        cursor--
    }
    return ReadingSummary(
        todayMillis = daily[todayDay] ?: 0L,
        weekMillis = daily.filterKeys { it in weekStart..todayDay }.values.sum(),
        yearMillis = daily.filterKeys { it in yearStart..todayDay }.values.sum(),
        totalMillis = total,
        activeDays = daily.count { it.value >= ACTIVE_DAY_MILLIS },
        streakDays = streak,
        daily = daily,
        topBooks = yearBooks.entries
            .filter { it.value >= ACTIVE_DAY_MILLIS }
            .sortedByDescending { it.value }
            .take(topN)
            .map { it.key to it.value },
    )
}
fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    val hours = minutes / 60
    return when {
        millis <= 0 -> "0分钟"
        minutes < 1 -> "不到1分钟"
        hours < 1 -> "${minutes}分钟"
        hours >= 100 -> "${hours}小时"
        minutes % 60 == 0L -> "${hours}小时"
        else -> "${hours}小时${minutes % 60}分"
    }
}
fun heatLevel(millis: Long): Int {
    val minutes = millis / 60_000
    return when {
        millis < ACTIVE_DAY_MILLIS -> 0
        minutes < 15 -> 1
        minutes < 30 -> 2
        minutes < 60 -> 3
        else -> 4
    }
}
