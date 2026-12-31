package moe.hoshikuze.reader.data.db.entity
import androidx.room3.Entity
@Entity(tableName = "reading_stat", primaryKeys = ["deviceId", "day", "bookId"])
data class ReadingStatEntity(
    val deviceId: String,
    val day: Long,
    val bookId: String,
    val millis: Long,
    val updatedAt: Long,
)
