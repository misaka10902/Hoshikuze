package moe.hoshikuze.reader.ui.search
import moe.hoshikuze.reader.data.prefs.normalizeSearchKeyword
import java.util.Locale
internal fun normalizeSearchMatch(raw: String): String {
    val folded = normalizeSearchKeyword(raw).lowercase(Locale.ROOT)
    val sb = StringBuilder(folded.length)
    for (ch in folded) {
        val c = if (ch in '\uFF01'..'\uFF5E') ch - 0xFEE0 else ch
        when {
            c == '\u3000' -> continue
            c.isLetterOrDigit() || c.isWhitespace() -> sb.append(c)
        }
    }
    return normalizeSearchKeyword(sb.toString())
}
internal fun normalizeSearchAuthor(raw: String): String {
    val normalized = normalizeSearchMatch(raw)
    val stripped = if (normalized.startsWith("作者")) {
        normalized.removePrefix("作者").trimStart(':', '：', '·', '-', ' ')
    } else normalized
    return stripped.trim()
}
internal enum class SearchMatch {
    EXACT_TITLE,
    EXACT_AUTHOR,
    PARTIAL_TITLE,
    PARTIAL_AUTHOR,
    NONE,
}
