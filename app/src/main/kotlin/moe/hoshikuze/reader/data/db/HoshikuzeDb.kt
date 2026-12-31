package moe.hoshikuze.reader.data.db
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import moe.hoshikuze.reader.data.db.dao.BookDao
import moe.hoshikuze.reader.data.db.dao.BookmarkDao
import moe.hoshikuze.reader.data.db.dao.ChapterDao
import moe.hoshikuze.reader.data.db.dao.ReadingStatDao
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookmarkEntity
import moe.hoshikuze.reader.data.db.entity.ChapterEntity
import moe.hoshikuze.reader.data.db.entity.ReadingStatEntity
@Database(
    entities = [
        BookEntity::class,
        ChapterEntity::class,
        ReadingStatEntity::class,
        BookmarkEntity::class,
    ],
    version = 32,
    exportSchema = true,
)
abstract class HoshikuzeDb : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun chapterDao(): ChapterDao
    abstract fun readingStatDao(): ReadingStatDao
    companion object {
        val MIGRATION_31_32 = object : Migration(31, 32) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL("DELETE FROM book WHERE type = 3")
                for (table in listOf(
                    "book_source", "book_source_hit", "replace_rule",
                    "rss_source", "rss_article", "source_read_health",
                )) {
                    connection.execSQL("DROP TABLE IF EXISTS $table")
                }
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `book_new` (" +
                        "`id` TEXT NOT NULL, `type` INTEGER NOT NULL, `title` TEXT NOT NULL, `author` TEXT NOT NULL, " +
                        "`coverPath` TEXT, `intro` TEXT, `localPath` TEXT, `localFileHash` TEXT, " +
                        "`totalChapters` INTEGER NOT NULL, `readChapterIndex` INTEGER NOT NULL, `readCharOffset` INTEGER NOT NULL, " +
                        "`readAt` INTEGER NOT NULL, `openedAt` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "`groupName` TEXT NOT NULL, `hidden` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, " +
                        "`inShelf` INTEGER NOT NULL, `removedFromShelf` INTEGER NOT NULL, " +
                        "`customCoverPath` TEXT, `customTitle` TEXT, PRIMARY KEY(`id`))",
                )
                connection.execSQL(
                    "INSERT INTO `book_new` (`id`, `type`, `title`, `author`, `coverPath`, `intro`, `localPath`, `localFileHash`, " +
                        "`totalChapters`, `readChapterIndex`, `readCharOffset`, `readAt`, `openedAt`, `addedAt`, `updatedAt`, " +
                        "`groupName`, `hidden`, `deleted`, `inShelf`, `removedFromShelf`, `customCoverPath`, `customTitle`) " +
                        "SELECT `id`, `type`, `title`, `author`, `coverPath`, `intro`, `localPath`, `localFileHash`, " +
                        "`totalChapters`, `readChapterIndex`, `readCharOffset`, `readAt`, `openedAt`, `addedAt`, `updatedAt`, " +
                        "`groupName`, `hidden`, `deleted`, `inShelf`, `removedFromShelf`, `customCoverPath`, `customTitle` FROM `book`",
                )
                connection.execSQL("DROP TABLE `book`")
                connection.execSQL("ALTER TABLE `book_new` RENAME TO `book`")
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `chapter_new` (" +
                        "`bookId` TEXT NOT NULL, `index` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                        "`start` INTEGER NOT NULL, `end` INTEGER NOT NULL, PRIMARY KEY(`bookId`, `index`))",
                )
                connection.execSQL(
                    "INSERT INTO `chapter_new` (`bookId`, `index`, `title`, `start`, `end`) " +
                        "SELECT `bookId`, `index`, `title`, `start`, `end` FROM `chapter` " +
                        "WHERE `bookId` IN (SELECT `id` FROM `book`)",
                )
                connection.execSQL("DROP TABLE `chapter`")
                connection.execSQL("ALTER TABLE `chapter_new` RENAME TO `chapter`")
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmark_new` (" +
                        "`id` TEXT NOT NULL, `bookId` TEXT NOT NULL, `chapterIndex` INTEGER NOT NULL, " +
                        "`chapterTitle` TEXT NOT NULL, `charOffset` INTEGER NOT NULL, `endOffset` INTEGER NOT NULL, " +
                        "`excerpt` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                connection.execSQL(
                    "INSERT OR IGNORE INTO `bookmark_new` " +
                        "(`id`, `bookId`, `chapterIndex`, `chapterTitle`, `charOffset`, `endOffset`, `excerpt`, `createdAt`) " +
                        "SELECT `id`, `bookId`, `chapterIndex`, `chapterTitle`, `charOffset`, `endOffset`, `excerpt`, `createdAt` " +
                        "FROM `bookmark` WHERE `bookId` IN (SELECT `id` FROM `book`)",
                )
                connection.execSQL("DROP TABLE `bookmark`")
                connection.execSQL("ALTER TABLE `bookmark_new` RENAME TO `bookmark`")
                connection.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmark_anchor` " +
                        "ON `bookmark` (`bookId`, `chapterIndex`, `charOffset`, `endOffset`)",
                )
            }
        }
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_31_32)
    }
}
