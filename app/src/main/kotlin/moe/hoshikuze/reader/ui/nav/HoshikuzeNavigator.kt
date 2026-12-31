package moe.hoshikuze.reader.ui.nav
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey
class HoshikuzeNavigator(private val backStack: NavBackStack) {
    fun back() {
        backStack.removeLastOrNull()
    }
    fun go(key: NavKey) {
        backStack.navigateTo(key)
    }
    fun openBook(bookId: String) {
        if (backStack.lastOrNull() is ReaderRoute) return
        go(ReaderRoute(bookId))
    }
    fun closeBookDetail(bookIds: Set<String>) {
        backStack.closeBookDetail(bookIds)
    }
}
internal fun MutableList<NavKey>.closeBookDetail(bookIds: Set<String>) {
    val top = lastOrNull()
    if (top is BookDetailRoute && top.bookId in bookIds) removeLastOrNull()
}
internal fun MutableList<NavKey>.navigateTo(key: NavKey) {
    when {
        key is BookDetailRoute -> {
            while (lastOrNull() is BookDetailRoute) removeLastOrNull()
            add(key)
        }
        else -> {
            val last = lastOrNull()
            if (last != null && last::class == key::class) {
                if (last == key) return
                removeLastOrNull()
            }
            add(key)
        }
    }
}
