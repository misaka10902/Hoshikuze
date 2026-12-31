package moe.hoshikuze.reader.data.repo
import android.icu.text.Transliterator
open class ChineseConverter {
    private val transliterator by lazy { Transliterator.getInstance("Traditional-Simplified") }
    open fun toSimplified(text: String): String = transliterator.transliterate(text)
}
