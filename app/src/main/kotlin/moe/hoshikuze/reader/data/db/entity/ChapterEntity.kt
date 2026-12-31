package moe.hoshikuze.reader.data.db.entity
import androidx.room3.Entity
@Entity(tableName = "chapter", primaryKeys = ["bookId", "index"])
data class ChapterEntity(
    val bookId: String,
    val index: Int,
    val title: String,
    val start: Long = -1,
    val end: Long = -1,
)
data class TocRow(
    val index: Int,
    val title: String,
)
data class DetailChapter(val index: Int, val title: String)
