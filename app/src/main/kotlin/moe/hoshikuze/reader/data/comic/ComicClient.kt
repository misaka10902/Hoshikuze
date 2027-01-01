package moe.hoshikuze.reader.data.comic
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.random.Random
internal const val CopyMangaVersion = "2026.12.25"
internal const val CopyMangaUserAgent = "COPY/3.0.6"
private const val CopyMangaOrigin = "https://www.copy5000.com"
private const val RemoteDomainsUrl = "https://raw.githubusercontent.com/m18850428017-hash/CoComic/main/domains.json"
internal val CopyMangaImageHeaders = mapOf(
    "User-Agent" to CopyMangaUserAgent,
    "Referer" to "$CopyMangaOrigin/",
    "Origin" to CopyMangaOrigin,
)
internal fun ImageRequest.Builder.applyComicHeaders(headers: Map<String, String>?) {
    if (headers.isNullOrEmpty()) return
    httpHeaders(NetworkHeaders.Builder().apply {
        headers.forEach { (key, value) -> add(key, value) }
    }.build())
}
internal const val RiskControlMessage = "暂时遇到风控，请稍后再试"
class CopyMangaException(
    val code: Int,
    message: String,
    private val flaggedRiskControlled: Boolean = false,
) : Exception(message) {
    val riskControlled: Boolean
        get() {
            if (flaggedRiskControlled) return true
            if (code != 210) return false
            val text = message.orEmpty()
            return listOf("破解", "最新APP", "風控", "风控", "访问限制", "訪問限制", "请求限制", "請求限制", "操作限制", "限制访问", "限制訪問")
                .any(text::contains)
        }
}
internal fun CopyMangaException.cleanMessage(): String {
    val raw = message.orEmpty().trim()
    val stripped = raw.removePrefix("Error:").trim().trim('"')
    return stripped.ifBlank { raw }
}
internal val CopyMangaJson = Json { ignoreUnknownKeys = true; isLenient = true }
internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal fun JsonObject.obj(key: String): JsonObject? = this[key].obj()
internal fun JsonObject.arr(key: String): JsonArray? = this[key].arr()
internal fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
internal fun JsonObject.str(vararg keys: String): String? {
    for (key in keys) {
        val value = this[key]?.text()
        if (!value.isNullOrBlank()) return value
    }
    return null
}
internal fun JsonObject.int(vararg keys: String): Int? {
    for (key in keys) {
        val p = this[key] as? JsonPrimitive ?: continue
        if (p is JsonNull) continue
        p.intOrNull?.let { return it }
        p.content.toIntOrNull()?.let { return it }
        p.content.toDoubleOrNull()?.let { return it.toInt() }
    }
    return null
}
internal fun JsonObject.bool(vararg keys: String): Boolean? {
    for (key in keys) {
        val p = this[key] as? JsonPrimitive ?: continue
        if (p is JsonNull) continue
        p.booleanOrNull?.let { return it }
        if (p.content == "1") return true
        if (p.content == "0") return false
    }
    return null
}
internal fun stripHtml(text: String?): String {
    if (text.isNullOrBlank()) return ""
    return text
        .replace(Regex("""(?i)<br\s*/?>|</p>|</div>|</h\d>"""), "\n")
        .replace(Regex("""<[^>]+>"""), "")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&amp;", "&")
        .trim()
}
internal fun percentEncodeValue(value: String): String {
    val bytes = value.encodeToByteArray()
    val out = StringBuilder(bytes.size * 3)
    for (b in bytes) {
        val c = b.toInt() and 0xFF
        if ((c in 'a'.code..'z'.code) || (c in 'A'.code..'Z'.code) || (c in '0'.code..'9'.code) ||
            c == '-'.code || c == '.'.code || c == '_'.code || c == '~'.code
        ) out.append(c.toChar())
        else {
            out.append('%')
            out.append("0123456789ABCDEF"[c ushr 4])
            out.append("0123456789ABCDEF"[c and 0x0F])
        }
    }
    return out.toString()
}
data class ComicLineHost(val host: String, val available: Boolean)
class ComicClient(context: Context) {
    private val prefs = context.getSharedPreferences("copy_source_state", Context.MODE_PRIVATE)
    private val rateMutex = Mutex()
    private var lastRequestAt = 0L
    @Volatile private var pauseUntil = 0L
    private val hostLock = Any()
    private val badUntil = mutableMapOf<String, Long>()
    private val deviceId: String = prefs.getString(KEY_DEVICE, null)?.takeIf { it.isNotBlank() } ?: generateDeviceId().also {
        prefs.edit().putString(KEY_DEVICE, it).apply()
    }
    private var manualHost: String? = prefs.getString(KEY_MANUAL, null)?.takeIf { it.isNotBlank() }
    private var hosts: List<String> = loadHosts()
    private var currentHost: String = prefs.getString(KEY_CURRENT, null)?.takeIf { it in hosts }
        ?: hosts.firstOrNull() ?: BuiltInHosts.first()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()
    private val configClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()
    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { launchRemoteRefresh() }
    }
    private fun loadHosts(): List<String> {
        val saved = prefs.getString(KEY_HOSTS, null)
            ?.split(',')
            ?.map(::normalizeHost)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        return (saved + BuiltInHosts).distinct()
    }
    private fun normalizeHost(raw: String): String = raw.trim()
        .removePrefix("https://").removePrefix("http://").trimEnd('/')
        .substringBefore('/')
    private fun generateDeviceId(): String {
        val chars = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        return buildString { repeat(20) { append(chars[Random.nextInt(chars.length)]) } }
    }
    private suspend fun launchRemoteRefresh() {
        try {
            val request = Request.Builder().url(RemoteDomainsUrl)
                .header("User-Agent", "Hoshikuze").get().build()
            val root = configClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return
                CopyMangaJson.parseToJsonElement(response.body.string()).obj()
            } ?: return
            val remote = root.arr("api")
                ?.mapNotNull { it.text()?.let(::normalizeHost)?.takeIf(String::isNotBlank) }
                .orEmpty()
            if (remote.isEmpty()) return
            synchronized(hostLock) {
                hosts = (remote + BuiltInHosts).distinct()
                prefs.edit().putString(KEY_HOSTS, hosts.joinToString(",")).apply()
            }
        } catch (_: Throwable) {
        }
    }
    private fun candidates(): List<String> = synchronized(hostLock) {
        manualHost?.let { return@synchronized listOf(it) }
        val now = System.currentTimeMillis()
        val active = hosts.filter { (badUntil[it] ?: 0L) <= now }
        val ordered = (listOf(currentHost) + active).filter { it in hosts }.distinct()
        if (ordered.isNotEmpty()) ordered else hosts
    }
    private fun markHostOk(host: String) = synchronized(hostLock) {
        currentHost = host
        badUntil.remove(host)
        prefs.edit().putString(KEY_CURRENT, host).apply()
    }
    private fun markHostBad(host: String, cooldownMillis: Long) = synchronized(hostLock) {
        badUntil[host] = System.currentTimeMillis() + cooldownMillis
    }
    suspend fun api(
        method: String = "GET",
        path: String,
        query: Map<String, String> = emptyMap(),
        form: Map<String, String>? = null,
    ): JsonElement = withContext(Dispatchers.Default) {
        val candidates = candidates()
        var lastError: CopyMangaException? = null
        for ((index, host) in candidates.withIndex()) {
            try {
                val result = apiOnHost(host, method, path, query, form)
                markHostOk(host)
                return@withContext result
            } catch (error: CopyMangaException) {
                lastError = error
                if (error.riskControlled || error.code == 429 || error.code == 403) {
                    if (pauseUntil <= System.currentTimeMillis()) pauseUntil = System.currentTimeMillis() + 60000L
                    throw error
                }
                if (error.code >= 500) {
                    markHostBad(host, 60_000L)
                    if (index == candidates.lastIndex) throw error
                } else throw error
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                lastError = CopyMangaException(-1, "网络请求失败：${error.message ?: "请检查网络"}")
                markHostBad(host, 60_000L)
                if (index == candidates.lastIndex) throw lastError
            }
        }
        throw lastError ?: CopyMangaException(-1, "没有可用线路")
    }
    private suspend fun apiOnHost(
        host: String,
        method: String,
        path: String,
        query: Map<String, String>,
        form: Map<String, String>?,
    ): JsonElement {
        val params = LinkedHashMap<String, String>()
        params["platform"] = "1"
        params.putAll(query.filterValues { it.isNotEmpty() })
        val queryString = params.entries.joinToString("&") {
            "${percentEncodeValue(it.key)}=${percentEncodeValue(it.value)}"
        }
        val url = "https://$host$path" + if (queryString.isNotEmpty()) "?$queryString" else ""
        val builder = Request.Builder().url(url)
            .header("User-Agent", CopyMangaUserAgent)
            .header("Version", CopyMangaVersion)
            .header("platform", "1")
            .header("webp", "1")
            .header("device", deviceId)
            .header("Accept", "application/json")
            .header("Origin", CopyMangaOrigin)
            .header("Referer", "$CopyMangaOrigin/")
        if (form != null) {
            val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
            if (method.equals("GET", ignoreCase = true)) builder.get() else builder.method(method, body)
        } else if (!method.equals("GET", ignoreCase = true)) {
            builder.method(method, FormBody.Builder().build())
        }
        val request = builder.build()
        val response = withContext(Dispatchers.IO) {
            rateMutex.withLock {
                if (System.currentTimeMillis() < pauseUntil) throw CopyMangaException(429,"请求已暂停，请稍后重试")
                val interval = if (path in setOf("/api/v3/comics","/api/v3/ranks")) 1000L else MinRequestIntervalMillis
                val wait = interval - (System.currentTimeMillis() - lastRequestAt)
                if (wait > 0) delay(wait)
                lastRequestAt = System.currentTimeMillis()
                httpClient.newCall(request).execute().also { response ->
                    if (response.code == 429 || response.code == 403) {
                        pauseUntil = retryDeadline(response.header("Retry-After"))
                    }
                }
            }
        }
        return response.use {
            val bodyText = it.body.string()
            if (!it.isSuccessful) throw CopyMangaException(it.code, "HTTP ${it.code}")
            val root = runCatching { CopyMangaJson.parseToJsonElement(bodyText).obj() }.getOrNull()
                ?: throw CopyMangaException(-1, "服务器返回了无法解析的内容")
            val code = root.int("code") ?: -1
            if (code != 200) throw CopyMangaException(code, root.str("message").orEmpty().ifBlank { "请求失败（$code）" })
            root["results"] ?: JsonNull
        }
    }
    fun hosts(): List<String> = synchronized(hostLock) { hosts.toList() }
    fun currentHost(): String? = synchronized(hostLock) { manualHost ?: currentHost }
    fun manualHost(): String? = synchronized(hostLock) { manualHost }
    fun useApiHost(host: String?) {
        synchronized(hostLock) {
            val normalized = host?.trim()?.takeIf { it.isNotBlank() }?.let(::normalizeHost)
            manualHost = normalized
            if (normalized != null) {
                currentHost = normalized
                prefs.edit().putString(KEY_CURRENT, normalized).apply()
            }
            prefs.edit().putString(KEY_MANUAL, normalized).apply()
        }
    }
    fun apiHostsState(): List<ComicLineHost> {
        val now = System.currentTimeMillis()
        return synchronized(hostLock) {
            hosts.map { ComicLineHost(it, (badUntil[it] ?: 0L) <= now) }
        }
    }
    private companion object {
        const val KEY_DEVICE = "copy.device"
        const val KEY_HOSTS = "copy.hosts"
        const val KEY_CURRENT = "copy.current_host"
        const val KEY_MANUAL = "copy.manual_host"
        const val MinRequestIntervalMillis = 350L
        val BuiltInHosts = listOf(
            "api.copy5000.com",
            "api.copy4000.com",
            "api.copy2000.online",
            "api.copy3000.com",
            "api.copy202601.com",
            "api.mangacopy.com",
            "api.copy-manga.com",
            "api.copymanga.fun",
        )
    }
}
