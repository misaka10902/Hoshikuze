package moe.hoshikuze.reader.data.db.entity
object ShelfGroups {
    fun names(value: String): List<String> = when {
        value.isBlank() -> emptyList()
        '\n' !in value -> listOf(value.trim())
        else -> value.lineSequence().map(String::trim).filter(String::isNotEmpty).distinct().toList()
    }
    fun encode(names: Iterable<String>): String = names.asSequence()
        .map { it.replace('\n', ' ').replace('\r', ' ').trim() }
        .filter(String::isNotEmpty).distinct().joinToString("\n")
    fun edit(value: String, changes: Map<String, Boolean>): String = encode(
        names(value).filter { changes[it] != false } + changes.filterValues { it }.keys,
    )
}
