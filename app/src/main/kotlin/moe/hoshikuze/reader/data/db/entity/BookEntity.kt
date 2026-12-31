package moe.hoshikuze.reader.data.db.entity
import androidx.room3.Entity
import androidx.room3.PrimaryKey
object BookType {
    const val LOCAL_TXT = 0
    const val LOCAL_EPUB = 1
}
@Entity(tableName = "book")
data class BookEntity(
    @PrimaryKey val id: String,
    val type: Int,
    val title: String,
    val author: String = "",
    val coverPath: String? = null,
    val intro: String? = null,
    val localPath: String? = null,
    val localFileHash: String? = null,
    val totalChapters: Int = 0,
    val readChapterIndex: Int = 0,
    val readCharOffset: Int = 0,
    val readAt: Long = 0,
    val openedAt: Long = 0,
    val addedAt: Long,
    val updatedAt: Long,
    val groupName: String = "",
    val hidden: Boolean = false,
    val deleted: Boolean = false,
    val inShelf: Boolean = true,
    val removedFromShelf: Boolean = false,
    val customCoverPath: String? = null,
    val customTitle: String? = null,
) {
    val displayTitle: String get() = customTitle ?: title
    val displayCoverPath: String? get() = customCoverPath ?: coverPath
}
internal fun BookEntity.hasSameReadingSource(other: BookEntity): Boolean =
    type == other.type && localPath == other.localPath
data class StatsBook(
    val id: String,
    val title: String,
    val author: String,
    val hidden: Boolean,
    val coverPath: String? = null,
)
