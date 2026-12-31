package moe.hoshikuze.reader.data.db.dao
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import moe.hoshikuze.reader.data.db.entity.StatsBook
import kotlinx.coroutines.flow.Flow
@Dao
interface BookDao {
    @Query("SELECT * FROM book WHERE deleted = 0 AND inShelf = 1 ORDER BY MAX(readAt, openedAt) DESC, addedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>
    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun getById(id: String): BookEntity?
    @Query("SELECT * FROM book WHERE id = :id")
    fun observeById(id: String): Flow<BookEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(book: BookEntity)
    @Update
    suspend fun update(book: BookEntity)
    @Query(
        "UPDATE book SET deleted = 1, inShelf = 0, removedFromShelf = 0, " +
            "readChapterIndex = 0, readCharOffset = 0, readAt = 0, openedAt = 0, " +
            "updatedAt = :now, localPath = NULL, coverPath = NULL, customCoverPath = NULL, customTitle = NULL WHERE id = :id",
    )
    suspend fun softDelete(id: String, now: Long)
    @Query("UPDATE book SET inShelf = 0, removedFromShelf = 1, updatedAt = :now WHERE id = :id AND deleted = 0")
    suspend fun removeFromShelf(id: String, now: Long)
    @Query("DELETE FROM book WHERE id = :id")
    suspend fun hardDelete(id: String)
    @Query("SELECT COUNT(*) FROM book WHERE localPath = :path")
    suspend fun countByLocalPath(path: String): Int
    @Query(
        """
        UPDATE book SET
            readAt = CASE WHEN readChapterIndex != :chapterIndex OR readCharOffset != :charOffset
                THEN :readAt ELSE readAt END,
            readChapterIndex = :chapterIndex,
            readCharOffset = :charOffset
        WHERE id = :id AND (deleted = 0 OR EXISTS (SELECT 1 FROM chapter WHERE bookId = :id))
        """,
    )
    suspend fun updateProgress(id: String, chapterIndex: Int, charOffset: Int, readAt: Long)
    @Query("SELECT * FROM book")
    suspend fun getAll(): List<BookEntity>
    @Query("SELECT * FROM book WHERE deleted = 0 AND inShelf = 1")
    suspend fun getAllVisible(): List<BookEntity>
    @Query(FIND_SHELF_BOOK_ID_SQL)
    suspend fun findShelfBookId(title: String, author: String, includeHidden: Boolean, whitespace: String): String?
    @Query(FIND_LOCAL_BOOKS_SQL)
    suspend fun findLocalBooks(
        title: String, author: String, includeRemoved: Boolean, whitespace: String, includeTxt: Boolean = false,
    ): List<BookEntity>
    @Query("SELECT id, COALESCE(customTitle, title) AS title, author, hidden, COALESCE(customCoverPath, coverPath) AS coverPath FROM book ORDER BY id")
    fun observeStatsBooks(): Flow<List<StatsBook>>
    @Query("UPDATE book SET groupName = :group, updatedAt = :now WHERE id = :id")
    suspend fun setGroup(id: String, group: String, now: Long)
    @Query("UPDATE book SET hidden = :hidden, updatedAt = :now WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean, now: Long)
    @Query("UPDATE book SET openedAt = :now WHERE id = :id AND (deleted = 0 OR EXISTS (SELECT 1 FROM chapter WHERE bookId = :id))")
    suspend fun markOpened(id: String, now: Long)
}
internal const val FIND_LOCAL_BOOKS_SQL = """SELECT * FROM book WHERE deleted = 0 AND type IN (${BookType.LOCAL_TXT}, ${BookType.LOCAL_EPUB})
        AND (inShelf = 1 OR (:includeRemoved AND removedFromShelf = 1))
        AND trim(title, :whitespace) = :title
        AND (trim(author, :whitespace) = :author OR
            (:includeTxt AND type = ${BookType.LOCAL_TXT} AND (:author = '' OR trim(author, :whitespace) = '')))"""
internal const val FIND_SHELF_BOOK_ID_SQL = """SELECT id FROM book WHERE deleted = 0 AND inShelf = 1
        AND (:includeHidden OR hidden = 0)
        AND trim(title, :whitespace) = :title AND trim(author, :whitespace) = :author LIMIT 1"""
