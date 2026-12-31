package moe.hoshikuze.reader.ui.components
internal fun String.compactWhitespace(): String = trim().replace(WHITESPACE, " ")
private val WHITESPACE = Regex("[\\s\\u3000]+")
