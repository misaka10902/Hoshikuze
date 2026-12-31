package moe.hoshikuze.reader.data.repo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
class ExternalFileTest {
    @Test fun namedBooksKeepTheirFormatAndOriginalTitle() {
        for (extension in listOf("txt", "TXT", "epub", "EPUB")) {
            val name = "河岸.上卷.$extension"
            assertEquals(ExternalFile(name), identifyExternalFile(name, "101", "application/octet-stream"))
            assertEquals(ExternalFile(name), identifyExternalFile(null, "primary:Books/$name", null))
        }
    }
    @Test fun missingExtensionUsesMimeTypeAndCanFallBackToTheProvider() {
        for (type in listOf("text/plain", "text/txt", "application/txt")) {
            assertEquals(ExternalFile("河岸.txt"), identifyExternalFile("河岸", "101", type))
        }
        assertEquals(ExternalFile("导入书籍.epub"), identifyExternalFile(null, "42", "application/epub+zip"))
        assertEquals(ExternalFile("河岸.txt"), identifyExternalFile("河岸", "101", "*/*") { "text/plain" })
        assertNull(identifyExternalFile("河岸", "42", "application/vnd.amazon.ebook"))
        assertNull(identifyExternalFile("河岸.mobi", "42", "application/x-mobipocket-ebook"))
    }
    @Test fun unsupportedAttachmentsDoNotBecomeBooks() {
        assertNull(identifyExternalFile("附件.json", "101", "application/json"))
        assertNull(identifyExternalFile("来源.JSON", "101", "text/plain"))
        assertNull(identifyExternalFile("附件.json.zip", "101", "application/json"))
        assertNull(identifyExternalFile("说明.pdf", "file.txt", "text/plain"))
        assertNull(identifyExternalFile(null, "101", "application/octet-stream"))
        assertNull(identifyExternalFile(null, "附件.bin", "*/*"))
    }
}
