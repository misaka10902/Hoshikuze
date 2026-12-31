package moe.hoshikuze.reader.core.util
fun ByteArray.toHex(): String = joinToString("") { b -> "%02x".format(b.toInt() and 0xFF) }
