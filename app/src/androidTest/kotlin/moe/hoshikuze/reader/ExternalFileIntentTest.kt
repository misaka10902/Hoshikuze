package moe.hoshikuze.reader
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class ExternalFileIntentTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Suppress("DEPRECATION")
    private fun handlers(path: String, type: String?): List<String> {
        val view = Intent(Intent.ACTION_VIEW)
            .setPackage(context.packageName)
            .setDataAndType(Uri.parse("content://attachments.test/$path"), type)
        return context.packageManager.queryIntentActivities(view, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.exported }
            .map { it.activityInfo.name }
    }
    @Test fun opensLocalBookTypesEvenIfTheUriContainsOnlyAnId() {
        val types = listOf("text/plain", "text/txt", "application/txt", "application/epub+zip")
        for (type in types) {
            assertEquals(type, listOf("${context.packageName}.OpenBook"), handlers("file/123", type))
        }
    }
    @Test fun genericAndMissingTypesUseTheSuffixAndOfferOnlyOneEntry() {
        for (ext in listOf("txt", "epub")) {
            for (type in listOf("application/octet-stream", null)) {
                val expected = listOf("${context.packageName}.OpenBook")
                assertEquals(ext, expected, handlers("Download/book.$ext", type))
                assertEquals(ext, expected, handlers("Download/book.${ext.uppercase()}", type))
                if (Build.VERSION.SDK_INT >= 31) {
                    assertEquals(ext, expected, handlers("Download/book.v2.$ext", type))
                }
            }
        }
        assertEquals(emptyList<String>(), handlers("Download/rules.json", "text/plain"))
        assertEquals(emptyList<String>(), handlers("Download/file.bin", "application/octet-stream"))
        assertEquals(emptyList<String>(), handlers("Download/file.json.zip", null))
        assertEquals(emptyList<String>(), handlers("Download/photo.jpg", "image/jpeg"))
    }
}
