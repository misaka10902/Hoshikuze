package moe.hoshikuze.reader.data.db.dao
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow
@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmark WHERE bookId = :bookId ORDER BY createdAt DESC, id DESC")
    fun observeByBook(bookId: String): Flow<List<BookmarkEntity>>
    @Query("SELECT * FROM bookmark WHERE bookId = :bookId")
    suspend fun getByBook(bookId: String): List<BookmarkEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(bookmark: BookmarkEntity): Long
    @Query("DELETE FROM bookmark WHERE bookId = :bookId AND id = :id")
    suspend fun delete(bookId: String, id: String): Int
    @Query("DELETE FROM bookmark WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: String)
}
