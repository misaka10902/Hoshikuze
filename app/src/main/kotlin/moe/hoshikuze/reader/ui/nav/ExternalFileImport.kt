package moe.hoshikuze.reader.ui.nav
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import moe.hoshikuze.reader.data.repo.BookRepository
import moe.hoshikuze.reader.data.repo.resolveExternalFile
import moe.hoshikuze.reader.ui.components.AppAlertDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
@Composable
internal fun ExternalFileImport(
    request: Intent,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val uri = checkNotNull(request.data)
    val resolver = LocalContext.current.contentResolver
    var name by remember { mutableStateOf<String?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(request) {
        try {
            val file = resolver.resolveExternalFile(uri, request.type)
            if (file == null) failure = "请选择 TXT 或 EPUB 书籍文件。" else name = file.displayName
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failure = "无法读取该文件，请从文件管理器重新打开。"
        }
    }
    if (failure != null) {
        AppAlertDialog(
            title = "无法打开文件",
            text = failure,
            onDismissRequest = onDismiss,
            confirmText = "知道了",
            dismissText = null,
            closeOnConfirm = true,
            onConfirm = onDismiss,
        )
        return
    }
    val displayName = name ?: return
    val books = koinInject<BookRepository>()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    AppAlertDialog(
        title = "导入到书架",
        text = error ?: displayName,
        onDismissRequest = onDismiss,
        confirmText = "导入并阅读",
        confirmLoading = importing,
        onConfirm = {
            if (!importing) {
                importing = true
                error = null
                scope.launch {
                    try {
                        books.importLocalBook(uri, selectedDisplayName = displayName)
                            .onSuccess { onOpen(it.bookId) }
                            .onFailure { error = "导入失败：${it.message ?: "无法读取所选文件"}" }
                    } finally {
                        importing = false
                    }
                }
            }
        },
    )
}
