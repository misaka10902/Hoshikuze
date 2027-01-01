package moe.hoshikuze.reader.data.comic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
data class ComicCard(
    val id: String,
    val title: String,
    val author: String,
    val coverUrl: String,
)
data class ComicHomeSection(
    val id: String,
    val title: String,
    val comics: List<ComicCard>,
)
data class ComicAuthor(
    val name: String,
    val pathWord: String,
)
data class ComicChapter(
    val id: String,
    val number: Int,
    val name: String,
)
data class ComicDetail(
    val id: String,
    val uuid: String = "",
    val title: String,
    val authors: List<ComicAuthor>,
    val description: String,
    val coverUrl: String,
    val tags: List<String>,
    val chapters: List<ComicChapter>,
    val updatedAt: String = "",
)
data class ComicChapterImages(
    val chapterId: String,
    val urls: List<String>,
)
data class ComicComment(
    val id: String,
    val userName: String,
    val avatarUrl: String,
    val content: String,
    val createAt: String,
    val replyCount: Int,
    val parentUserName: String?,
)
data class ComicCommentPage(
    val comments: List<ComicComment>,
    val total: Int,
    val nextOffset: Int,
)
data class ComicCategory(
    val name: String,
    val pathWord: String,
    val count: Int,
    val top: Boolean = false,
)
data class ComicCategoryPage(
    val comics: List<ComicCard>,
    val total: Int,
)
class ComicRepository(val client: ComicClient, prefs: moe.hoshikuze.reader.data.prefs.AppPrefs) {
    val source = prefs.comicSource
    private val chapterCache = mutableMapOf<String, ComicChapterImages>()
    private suspend fun <T> call(block: suspend () -> T): Result<T> = withContext(Dispatchers.Default) {
        try {
            Result.success(block())
        } catch (error: CancellationException) {
            throw error
        } catch (error: CopyMangaException) {
            Result.failure(CopyMangaException(error.code, copyMessage(error), error.riskControlled))
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }
    private fun copyMessage(error: CopyMangaException): String {
        val message = error.cleanMessage()
        return when {
            error.riskControlled -> RiskControlMessage
            else -> message.ifBlank { "请求失败" }
        }
    }
    private fun parseAuthors(comic: JsonObject): List<ComicAuthor> =
        comic.arr("author")?.mapNotNull { element ->
            when (element) {
                is JsonObject -> element.str("name")?.takeIf { it.isNotBlank() }?.let {
                    ComicAuthor(it, element.str("path_word").orEmpty())
                }
                else -> element.text()?.takeIf { it.isNotBlank() }?.let { ComicAuthor(it, "") }
            }
        }.orEmpty()
    private fun parseAuthor(comic: JsonObject): String {
        val authors = comic.arr("author")?.mapNotNull { element ->
            when (element) {
                is JsonObject -> element.str("name")
                else -> element.text()
            }
        }.orEmpty()
        return authors.joinToString(" / ").ifBlank { comic.str("author_alias").orEmpty() }
    }
    private fun parseCard(comic: JsonObject): ComicCard? {
        val id = comic.str("path_word", "uuid") ?: return null
        return ComicCard(
            id = id,
            title = stripHtml(comic.str("name")).ifBlank { "未命名" },
            author = parseAuthor(comic),
            coverUrl = comic.str("cover").orEmpty(),
        )
    }
    private fun parseWrappedCard(element: JsonObject?): ComicCard? {
        if (element == null) return null
        return parseCard(element.obj("comic") ?: element)
    }
    private fun parseCards(root: JsonObject?): List<ComicCard> {
        if (root == null) return emptyList()
        val list = root.arr("list") ?: root.arr("comics") ?: root.arr("results") ?: JsonArray(emptyList())
        return list.mapNotNull { parseWrappedCard(it as? JsonObject) }
    }
    private fun parseCardArray(root: JsonObject?, key: String): List<ComicCard> =
        root?.arr(key)?.mapNotNull { parseWrappedCard(it as? JsonObject) }.orEmpty()
    suspend fun discoverPage(source: ComicSource, section: String, top: String, theme: String, page: Int): Result<ComicCategoryPage> = call {
        when (source) {
            ComicSource.JM -> return@call JmSource.browse(section, theme.removePrefix("jm-cat-"), page)
            ComicSource.COPY -> Unit
        }
        val rank = section.startsWith("rank")
        val offset = (page - 1) * 21
        val params = buildMap {
            put("limit", "21")
            put("offset", offset.toString())
            if (rank) {
                put("date_type", section.removePrefix("rank").lowercase())
            } else {
                put("ordering", "-datetime_updated")
                put("free_type", "0")
                if (top.isNotEmpty()) put("top", top)
                if (theme.isNotEmpty()) put("theme", theme)
            }
        }
        val data = client.api("GET", if (rank) "/api/v3/ranks" else "/api/v3/comics", query = params).obj()
            ?: error("栏目数据异常")
        val cards = parseCards(data)
        ComicCategoryPage(cards, if (data.arr("list")?.size == 21) data.int("total") ?: (offset+22) else offset+cards.size)
    }
    suspend fun homeSections(section: String = "rec"): Result<List<ComicHomeSection>> = call {
        when (source.first()) {
            ComicSource.JM -> return@call JmSource.home(section)
            ComicSource.COPY -> Unit
        }
        val results = client.api("GET", "/api/v3/h5/homeIndex").obj() ?: JsonObject(emptyMap())
        buildList {
            (results.obj("recComics")?.arr("list") ?: results.arr("recComics"))?.let { addSection("rec", "推荐", it) }
            results.arr("hotComics")?.let { addSection("hot", "热门更新", it) }
            results.arr("newComics")?.let { addSection("new", "最新上架", it) }
            results.obj("finishComics")?.arr("list")?.let { addSection("finish", "完结漫画", it) }
            (results.obj("rankDayComics")?.arr("list") ?: results.arr("rankDayComics"))?.let { addSection("rankDay", "日榜", it) }
            (results.obj("rankWeekComics")?.arr("list") ?: results.arr("rankWeekComics"))?.let { addSection("rankWeek", "周榜", it) }
            (results.obj("rankMonthComics")?.arr("list") ?: results.arr("rankMonthComics"))?.let { addSection("rankMonth", "月榜", it) }
        }
    }
    private fun MutableList<ComicHomeSection>.addSection(id: String, title: String, arr: JsonArray) {
        val cards = arr.mapNotNull { parseWrappedCard(it as? JsonObject) }
        if (cards.isNotEmpty()) add(ComicHomeSection(id, title, cards))
    }
    suspend fun categories(source: ComicSource): Result<List<ComicCategory>> = call {
        when (source) {
            ComicSource.JM -> return@call JmSource.categories
            ComicSource.COPY -> Unit
        }
        val results = client.api(
            "GET",
            "/api/v3/h5/filter/comic/tags",
            query = mapOf("type" to "1"),
        ).obj()
        fun parse(listKey: String, top: Boolean): List<ComicCategory> = results?.arr(listKey)?.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val name = item.str("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val pathWord = item.str("path_word")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ComicCategory(name, pathWord, item.int("count") ?: 0, top)
        }.orEmpty()
        (parse("top", true) + parse("theme", false)).distinctBy { it.pathWord }
    }
    suspend fun categoryComics(theme: String, top: Boolean = false, page: Int = 1): Result<ComicCategoryPage> = call {
        if (theme.startsWith("jm-cat-")) return@call JmSource.category(theme.removePrefix("jm-cat-"), page)
        if (theme.startsWith("jm-")) return@call JmSource.search(theme.drop(3), page)
        val offset = (page.coerceAtLeast(1) - 1) * 21
        val query = buildMap {
            put("limit", "21")
            put("offset", offset.toString())
            put("free_type", "0")
            put("ordering", "-datetime_updated")
            put(if (top) "top" else "theme", theme)
        }
        val results = client.api(
            "GET",
            "/api/v3/comics",
            query = query,
        ).obj() ?: throw CopyMangaException(-1, "分类数据异常")
        val comics = parseCards(results)
        ComicCategoryPage(comics, results.int("total") ?: comics.size)
    }
    suspend fun authorComics(author: ComicAuthor, page: Int = 1): Result<ComicCategoryPage> = call {
        if (author.pathWord.startsWith("jm-")) return@call JmSource.search(author.name, page)
        val offset = (page.coerceAtLeast(1) - 1) * 21
        val root = if (author.pathWord.isNotBlank()) {
            client.api(
                "GET",
                "/api/v3/comics",
                query = mapOf(
                    "limit" to "21",
                    "offset" to offset.toString(),
                    "free_type" to "0",
                    "ordering" to "-datetime_updated",
                    "author" to author.pathWord,
                ),
            ).obj()
        } else {
            client.api(
                "GET",
                "/api/v3/search/comic",
                query = mapOf("q" to author.name, "limit" to "21", "offset" to offset.toString()),
            ).obj()
        }
        val comics = parseCards(root)
        ComicCategoryPage(comics, root?.int("total") ?: comics.size)
    }
    suspend fun search(query: String, source: ComicSource, page: Int = 1): Result<List<ComicCard>> = call {
        when (source) {
            ComicSource.JM -> return@call JmSource.search(query, page).comics
            ComicSource.COPY -> Unit
        }
        val offset = (page.coerceAtLeast(1) - 1) * 21
        val root = client.api(
            "GET",
            "/api/v3/search/comic",
            query = mapOf("q" to query, "limit" to "21", "offset" to offset.toString()),
        ).obj()
        parseCards(root)
    }
    suspend fun detail(pathWord: String): Result<ComicDetail> = call {
        if (pathWord.matches(Regex("jm-[0-9]+"))) return@call JmSource.detail(pathWord)
        val root = client.api("GET", "/api/v3/comic2/${percentEncodeValue(pathWord)}").obj()
            ?: throw CopyMangaException(-1, "漫画详情数据异常")
        val results = root.obj("results") ?: root
        val comic = results.obj("comic") ?: throw CopyMangaException(-1, "漫画不存在或已下架")
        val id = comic.str("path_word") ?: pathWord
        val chapters = loadChapters(id, results.obj("groups"))
        ComicDetail(
            id = id,
            uuid = comic.str("uuid") ?: results.str("uuid").orEmpty(),
            title = stripHtml(comic.str("name")).ifBlank { "未命名" },
            authors = parseAuthors(comic),
            description = stripHtml(comic.str("brief")),
            coverUrl = comic.str("cover").orEmpty(),
            tags = comic.arr("theme")?.mapNotNull { (it as? JsonObject)?.str("name") }.orEmpty(),
            chapters = chapters,
            updatedAt = comic.str("datetime_updated")
                ?: results.str("datetime_updated")
                ?: comic.str("datetime_created")
                ?: results.str("datetime_created").orEmpty(),
        )
    }
    private suspend fun loadChapters(pathWord: String, groups: JsonObject?): List<ComicChapter> {
        val groupKey = when {
            groups == null -> "default"
            groups.containsKey("default") -> "default"
            else -> groups.keys.firstOrNull() ?: "default"
        }
        val chapters = mutableListOf<ComicChapter>()
        var offset = 0
        var total = Int.MAX_VALUE
        var pages = 0
        while (offset < total && pages < 30) {
            pages++
            val res = client.api(
                "GET",
                "/api/v3/comic/${percentEncodeValue(pathWord)}/group/${percentEncodeValue(groupKey)}/chapters",
                query = mapOf("limit" to "100", "offset" to offset.toString()),
            ).obj() ?: break
            val list = res.arr("list") ?: break
            total = res.int("total") ?: list.size
            for (item in list) {
                val chapter = item as? JsonObject ?: continue
                val uuid = chapter.str("uuid") ?: continue
                val index = chapter.int("index") ?: chapters.size
                val name = stripHtml(chapter.str("name")).orEmpty()
                chapters += ComicChapter("$pathWord|$uuid", index, name)
            }
            if (list.size < 100) break
            offset += list.size
        }
        return chapters
    }
    suspend fun chapterImages(chapterId: String): Result<ComicChapterImages> = call {
        if (chapterId.matches(Regex("jm-[0-9]+"))) return@call JmSource.chapter(chapterId)
        chapterCache[chapterId]?.let { return@call it }
        val separator = chapterId.indexOf('|')
        if (separator <= 0) throw CopyMangaException(-1, "章节编号无效")
        val pathWord = chapterId.substring(0, separator)
        val uuid = chapterId.substring(separator + 1)
        val root = client.api(
            "GET",
            "/api/v3/comic/${percentEncodeValue(pathWord)}/chapter2/${percentEncodeValue(uuid)}",
        ).obj() ?: throw CopyMangaException(-1, "章节数据异常")
        val results = root.obj("results") ?: root
        if (results.bool("is_lock") == true) throw CopyMangaException(403, "该章节需要登录、付费或暂时不可用")
        val chapter = results.obj("chapter") ?: throw CopyMangaException(-1, "章节不存在")
        val contents = chapter.arr("contents")?.mapNotNull { (it as? JsonObject)?.str("url") }.orEmpty()
        if (contents.isEmpty()) throw CopyMangaException(403, "该章节暂时没有可显示的图片")
        val words = chapter.arr("words")?.mapNotNull { it.text()?.toIntOrNull() }
        val ordered = if (words != null && words.size == contents.size) {
            val result = arrayOfNulls<String>(contents.size)
            for (i in words.indices) {
                val target = words[i]
                if (target in result.indices) result[target] = contents[i]
            }
            result.filterNotNull().toList().ifEmpty { contents }
        } else contents
        ComicChapterImages(chapterId, ordered).also { chapterCache[chapterId] = it }
    }
    suspend fun comments(
        comicId: String,
        offset: Int = 0,
        limit: Int = 20,
        replyId: String? = null,
    ): Result<ComicCommentPage> = call {
        val query = buildMap {
            put("comic_id", comicId)
            put("limit", limit.toString())
            put("offset", offset.toString())
            if (!replyId.isNullOrBlank()) put("reply_id", replyId)
        }
        val results = client.api("GET", "/api/v3/comments", query = query).obj()
            ?: throw CopyMangaException(-1, "评论数据异常")
        val comments = results.arr("list")?.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val content = stripHtml(item.str("comment"))
            if (content.isBlank()) return@mapNotNull null
            val id = item.str("id") ?: item.int("id")?.toString() ?: return@mapNotNull null
            ComicComment(
                id = id,
                userName = item.str("user_name").orEmpty().ifBlank { "匿名用户" },
                avatarUrl = item.str("user_avatar").orEmpty(),
                content = content,
                createAt = item.str("create_at").orEmpty(),
                replyCount = item.int("count") ?: 0,
                parentUserName = item.str("parent_user_name"),
            )
        }.orEmpty()
        val total = results.int("total") ?: comments.size
        val nextOffset = results.int("offset")?.plus(results.int("limit") ?: comments.size) ?: (offset + comments.size)
        ComicCommentPage(comments, total, nextOffset)
    }
    fun apiHostsState(): List<ComicLineHost> = client.apiHostsState()
    fun currentHost(): String? = client.currentHost()
    fun manualHost(): String? = client.manualHost()
    fun useApiHost(host: String?) = client.useApiHost(host)
}
