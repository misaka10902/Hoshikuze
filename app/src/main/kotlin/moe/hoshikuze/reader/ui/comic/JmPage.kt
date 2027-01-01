package moe.hoshikuze.reader.ui.comic

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceResponse
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import moe.hoshikuze.reader.data.prefs.AppPrefs
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun isJmSource(): Boolean =
    koinInject<AppPrefs>().comicSourceState.collectAsStateWithLifecycle().value == "jm"

private const val JM_HOME = "https://18comic.vip/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun JmPage(query: String, active: Boolean, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var browser by remember { mutableStateOf<WebView?>(null) }
    var canBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        if (query.isNotEmpty()) delay(450)
        target = if (query.isEmpty()) JM_HOME else
            JM_HOME + "search/photos?search_query=" + Uri.encode(query)
    }
    BackHandler(active && canBack) { browser?.goBack() }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Text("返回", Modifier.clickable(enabled = canBack) { browser?.goBack() }.padding(10.dp))
            Text("浏览器打开", Modifier.clickable {
                val current = browser?.url?.takeIf {
                    val uri = Uri.parse(it)
                    uri.scheme == "https" && uri.host == "18comic.vip" &&
                        !it.contains("__cf") && !it.contains("cdn-cgi/")
                } ?: target
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(current))
                intent.putExtras(android.os.Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
                try {
                    context.startActivity(intent)
                } catch (_: android.content.ActivityNotFoundException) {
                    android.widget.Toast.makeText(context, "未找到浏览器", android.widget.Toast.LENGTH_SHORT).show()
                }
            }.padding(10.dp))
            Text(if (loading) "停止" else "刷新", Modifier.clickable {
                if (loading) browser?.stopLoading() else browser?.reload()
            }.padding(10.dp))
        }
        Text(if (verifying) "JM 站点验证 · 可用浏览器打开" else "JM · 18comic.vip",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), maxLines = 1)
        if (target.isNotEmpty()) key(target) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = { context ->
                    WebView(context).apply {
                        android.util.Log.d("JmRender", "created")
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                if (!request.isForMainFrame) return false
                                val uri = request.url
                                val host = uri.host.orEmpty()
                                return uri.scheme != "https" || (host != "18comic.vip" && !host.endsWith(".18comic.vip"))
                            }
                            override fun onReceivedHttpError(
                                view: WebView, request: WebResourceRequest, response: WebResourceResponse,
                            ) {
                                if (request.isForMainFrame && response.responseHeaders?.any {
                                        it.key.equals("cf-mitigated", true) && it.value.equals("challenge", true)
                                    } == true) verifying = true
                            }
                            override fun onPageStarted(view: WebView, url: String, icon: Bitmap?) {
                                android.util.Log.d("JmRender", "started")
                                loading = true
                                verifying = false
                            }
                            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                                canBack = view.canGoBack()
                            }
                            override fun onPageFinished(view: WebView, url: String) {
                                if (view.url != url) return
                                android.util.Log.d("JmRender", "finished")
                                loading = false
                                val title = view.title.orEmpty()
                                if (title.startsWith("Just a moment") || title.startsWith("请稍候") ||
                                    title.startsWith("請稍候")) verifying = true
                                canBack = view.canGoBack()
                            }
                        }
                        verifying = false
                        browser = this
                        canBack = false
                        loadUrl(target)
                    }
                },
                onRelease = { view ->
                    if (browser === view) browser = null
                    view.stopLoading()
                    view.webViewClient = WebViewClient()
                    view.destroy()
                },
            )
        }
    }
}
