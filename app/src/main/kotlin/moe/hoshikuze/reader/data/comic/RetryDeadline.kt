package moe.hoshikuze.reader.data.comic

internal fun retryDeadline(header: String?, now: Long = System.currentTimeMillis()): Long {
    val seconds = header?.trim()?.toLongOrNull()
    val deadline = when {
        seconds != null -> now + seconds.coerceIn(0L, (Long.MAX_VALUE - now) / 1000L) * 1000L
        header != null -> runCatching {
            java.time.ZonedDateTime.parse(header, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant().toEpochMilli()
        }.getOrNull()
        else -> null
    }
    return maxOf(now + 60000L, deadline ?: 0L)
}
