package moe.hoshikuze.reader.data.db.dao
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import moe.hoshikuze.reader.data.db.entity.ReadingStatEntity
import kotlinx.coroutines.flow.Flow
@Dao
interface ReadingStatDao {
    @Query("SELECT * FROM reading_stat WHERE deviceId = :deviceId AND day = :day AND bookId = :bookId")
    suspend fun get(deviceId: String, day: Long, bookId: String): ReadingStatEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: ReadingStatEntity)
    @Query("SELECT * FROM reading_stat")
    suspend fun getAll(): List<ReadingStatEntity>
    @Query("SELECT * FROM reading_stat")
    fun observeAll(): Flow<List<ReadingStatEntity>>
}
