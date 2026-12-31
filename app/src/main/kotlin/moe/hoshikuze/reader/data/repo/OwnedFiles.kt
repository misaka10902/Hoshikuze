package moe.hoshikuze.reader.data.repo
import moe.hoshikuze.reader.data.db.entity.BookEntity
import moe.hoshikuze.reader.data.db.entity.BookType
import java.io.File
import java.security.MessageDigest
internal fun deleteOwnedFile(path: String?, vararg roots: File): Boolean {
    if (path.isNullOrBlank()) return false
    val target = runCatching { File(path).canonicalFile }.getOrNull() ?: return false
    val owned = roots.any { root ->
        val r = runCatching { root.canonicalFile }.getOrNull() ?: return@any false
        target != r && target.toPath().startsWith(r.toPath())
    }
    return owned && target.isFile && target.delete()
}
internal fun BookEntity.canBackUpFile(): Boolean =
    inShelf && !deleted && !hidden && type in BookType.LOCAL_TXT..BookType.LOCAL_EPUB
internal class HiddenBookFileException : IllegalStateException("隐藏书籍的原文件不可还原")
internal fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
