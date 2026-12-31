package moe.hoshikuze.reader.data.db.dao
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import moe.hoshikuze.reader.data.db.entity.ChapterEntity
import moe.hoshikuze.reader.data.db.entity.DetailChapter
import moe.hoshikuze.reader.data.db.entity.TocRow
import kotlinx.coroutines.flow.Flow
@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapter WHERE bookId = :bookId ORDER BY `index`")
    suspend fun getByBook(bookId: String): List<ChapterEntity>
    @Query("SELECT `index`, title FROM chapter WHERE bookId = :bookId ORDER BY `index`")
    fun observeDetailChapters(bookId: String): Flow<List<DetailChapter>>
    @Query("SELECT `index`, title FROM chapter WHERE bookId = :bookId ORDER BY `index`")
    suspend fun getTocRows(bookId: String): List<TocRow>
    @Query("SELECT * FROM chapter WHERE bookId = :bookId AND `index` = :index")
    suspend fun get(bookId: String, index: Int): ChapterEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chapters: List<ChapterEntity>)
    @Query("DELETE FROM chapter WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: String)
}
