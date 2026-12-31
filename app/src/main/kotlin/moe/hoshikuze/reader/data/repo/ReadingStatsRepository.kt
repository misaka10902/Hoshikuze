package moe.hoshikuze.reader.data.repo
import androidx.room3.withWriteTransaction
import moe.hoshikuze.reader.data.db.HoshikuzeDb
import moe.hoshikuze.reader.data.db.dao.ReadingStatDao
import moe.hoshikuze.reader.data.db.entity.ReadingStatEntity
import moe.hoshikuze.reader.data.prefs.AppPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
class ReadingStatsRepository(
    private val db: HoshikuzeDb,
    private val dao: ReadingStatDao,
    private val prefs: AppPrefs,
) {
    suspend fun record(
        bookId: String,
        millis: Long,
        at: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ) {
        if (millis <= 0) return
        withContext(Dispatchers.IO) {
            val device = prefs.localDeviceId()
            val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()
            db.withWriteTransaction {
                val current = dao.get(device, day, bookId)
                dao.upsert(ReadingStatEntity(device, day, bookId, (current?.millis ?: 0) + millis, at))
            }
        }
    }
    fun observeAll(): Flow<List<ReadingStatEntity>> = dao.observeAll()
}
class ReadingClock(
    private val now: () -> Long = System::currentTimeMillis,
    private val idleCapMs: Long = IDLE_CAP_MS,
) {
    private var lastActiveAt = STOPPED
    private var pending = 0L
    fun start() {
        lastActiveAt = now()
    }
    fun touch() {
        val t = now()
        if (lastActiveAt != STOPPED) pending += (t - lastActiveAt).coerceIn(0, idleCapMs)
        lastActiveAt = t
    }
    fun stop() {
        if (lastActiveAt != STOPPED) touch()
        lastActiveAt = STOPPED
    }
    fun drain(): Long = pending.also { pending = 0 }
    val pendingMillis: Long get() = pending
    companion object {
        private const val STOPPED = -1L
        const val IDLE_CAP_MS = 3 * 60_000L
        const val FLUSH_EVERY_MS = 60_000L
    }
}
