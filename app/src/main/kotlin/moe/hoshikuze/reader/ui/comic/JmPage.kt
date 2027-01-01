package moe.hoshikuze.reader.ui.comic

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Text

// Keep the verification and its original navigation in a single browser session.
internal object JmSession {
    private val gate = Mutex()
    @Volatile private var pauseUntil = 0L
    private var nextList = 0L
    private val queue = kotlinx.coroutines.channels.Channel<Request>()
    class Request(val path: String, val result: CompletableDeferred<JSONObject>)
    suspend fun read(path: String): JSONObject = gate.withLock {
        require(path.startsWith("/") && !path.startsWith("//"))
        if (System.currentTimeMillis() < pauseUntil) error("JM 请求已暂停，请稍后重试")
        if (path.startsWith("/albums")) {
            delay((nextList - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            nextList = android.os.SystemClock.elapsedRealtime() + 1000L
        }
        val reply = CompletableDeferred<JSONObject>()
        try {
            withTimeoutOrNull(180000) {
                queue.send(Request(path, reply))
                reply.await()
            } ?: error("JM 加载超时，请重试")
        } finally { reply.cancel() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    fun Host() {
        val context = LocalContext.current
        var verify by remember { mutableStateOf<WebView?>(null) }
        var current by remember { mutableStateOf<Request?>(null) }
        LaunchedEffect(context) {
            for (req in queue) {
                if (!req.result.isActive) continue
                current = req
                val web = WebView(context)
                try {
                    web.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkImage = true
                    }
                    var failure: String? = null
                    web.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, r: WebResourceRequest): Boolean =
                            r.isForMainFrame && (r.url.scheme != "https" || r.url.host != "18comic.vip")
                        override fun onReceivedError(view: WebView, r: WebResourceRequest, e: WebResourceError) {
                            if (r.isForMainFrame) failure = "JM 网络错误 " + e.errorCode
                        }
                        override fun onReceivedHttpError(view: WebView, r: WebResourceRequest, response: WebResourceResponse) {
                            if (r.isForMainFrame && response.statusCode == 429 && current === req) {
                                pauseUntil = moe.hoshikuze.reader.data.comic.retryDeadline(
                                    response.responseHeaders?.entries?.firstOrNull { it.key.equals("Retry-After", true) }?.value)
                                failure = "JM 请求过于频繁，请稍后重试"
                                return
                            }
                            if (r.isForMainFrame && response.responseHeaders?.any {
                                it.key.equals("cf-mitigated", true) && it.value.equals("challenge", true)
                            } == true && current === req) {
                                view.settings.blockNetworkImage = false
                                verify = view
                            }
                        }
                    }
                    web.loadUrl("https://18comic.vip" + req.path)
                    var ticks = 0
                    while (req.result.isActive) {
                        delay(400)
                        failure?.let { error(it) }
                        if (verify == null && ++ticks > 80) error("JM 请求超时")
                        if (Uri.parse(web.url.orEmpty()).host != "18comic.vip") continue
                        val js = CompletableDeferred<String>()
                        web.evaluateJavascript(moe.hoshikuze.reader.data.comic.JM_EXTRACT) { js.complete(it ?: "null") }
                        val data = withTimeoutOrNull(3000) { js.await() } ?: continue
                        if (!data.startsWith("{")) continue
                        val obj = JSONObject(data)
                        if (obj.optBoolean("challenge")) {
                            web.settings.blockNetworkImage = false
                            verify = web
                            continue
                        }
                        if (!obj.optBoolean("ready")) continue
                        android.util.Log.i("JmNative", "cards=" + obj.optJSONArray("cards")?.length() +
                            " chapters=" + obj.optJSONArray("chapters")?.length() +
                            " pages=" + obj.optJSONArray("pages")?.length())
                        req.result.complete(obj)
                    }
                } catch (e: Exception) {
                    req.result.completeExceptionally(e)
                    if (e is CancellationException) throw e
                } finally {
                    current = null
                    verify = null
                    web.stopLoading()
                    web.webViewClient = WebViewClient()
                    (web.parent as? android.view.ViewGroup)?.removeView(web)
                    web.destroy()
                }
            }
        }
        verify?.let { view ->
            val cancel = { current?.result?.completeExceptionally(IllegalStateException("已取消 JM 验证")); Unit }
            Dialog(onDismissRequest = cancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Column(Modifier.fillMaxSize().systemBarsPadding().background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        Text("JM 站点验证", Modifier.padding(12.dp))
                        Text("刷新", Modifier.clickable { view.reload() }.padding(12.dp))
                        Text("取消", Modifier.clickable { cancel() }.padding(12.dp))
                    }
                    AndroidView(factory = { ctx -> android.widget.FrameLayout(ctx).apply { addView(view) } }, modifier = Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}
