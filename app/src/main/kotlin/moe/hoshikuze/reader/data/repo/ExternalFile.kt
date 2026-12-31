package moe.hoshikuze.reader.data.repo
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
internal data class ExternalFile(val displayName: String)
internal fun ContentResolver.queryDisplayName(uri: Uri): String? =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
    }
internal suspend fun ContentResolver.resolveExternalFile(uri: Uri, mimeType: String?): ExternalFile? =
    withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT)
        val name = try {
            queryDisplayName(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            throw e
        } catch (_: Exception) {
            null
        }
        identifyExternalFile(name, uri.lastPathSegment, mimeType) { getType(uri) }
    }
internal fun identifyExternalFile(
    displayName: String?,
    lastPathSegment: String?,
    mimeType: String?,
    providerType: () -> String? = { null },
): ExternalFile? {
    val name = displayName?.trim()?.takeIf { it.isNotEmpty() }
    val pathName = lastPathSegment?.substringAfterLast('/')?.trim()
    for (candidate in listOfNotNull(name, pathName)) {
        val ext = candidate.substringAfterLast('.', "").lowercase()
        if (localBookTypeForExtension(ext) != null) return ExternalFile(candidate)
        if (ext.isNotEmpty()) return null
    }
    val inferred = extensionForMimeType(mimeType) ?: extensionForMimeType(providerType()) ?: return null
    return ExternalFile("${name ?: "导入书籍"}.$inferred")
}
private fun extensionForMimeType(mimeType: String?): String? {
    val lower = mimeType?.substringBefore(';')?.trim()?.lowercase() ?: return null
    return when (lower) {
        "application/epub+zip" -> "epub"
        "application/txt", "text/txt", "text/plain" -> "txt"
        else -> null
    }
}
