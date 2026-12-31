package moe.hoshikuze.reader.data.db.entity
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.util.UUID
@Entity(
    tableName = "bookmark",
    indices = [
        Index(value = ["bookId", "createdAt"]),
        Index(
            value = ["bookId", "chapterIndex", "charOffset", "endOffset"],
            name = "index_bookmark_anchor",
            unique = true,
        ),
    ],
)
data class BookmarkEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val bookId: String,
    val chapterIndex: Int,
    val chapterTitle: String,
    val charOffset: Int,
    val endOffset: Int,
    val excerpt: String,
    val createdAt: Long = System.currentTimeMillis(),
)
