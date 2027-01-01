package moe.hoshikuze.reader.data.comic

import android.net.Uri
import moe.hoshikuze.reader.ui.comic.JmSession
import org.json.JSONObject

internal val JM_EXTRACT = """
(function(){
 const all=(s,e=document)=>Array.from(e.querySelectorAll(s)), one=(s,e=document)=>e.querySelector(s);
 const txt=e=>e?.textContent?.trim()||'';
 if(one('#challenge-running,#challenge-form,#cf-challenge-running,script[src*="/cdn-cgi/challenge-platform/"]') &&
    !one('#book-name,a[href*="/album/"],img[id^="album_photo"]') ||
    /Just a moment|请稍候|請稍候|Checking your browser/i.test(document.title)) return {challenge:true};
 if(document.readyState==='loading' || !document.body) return null;
 const url=v=>{try{return v?new URL(v,document.baseURI).href:''}catch{return ''}};
 const image=e=>url(e?.getAttribute('data-original')||e?.getAttribute('data-src')||e?.getAttribute('src'));
 const cards=[];
 for(const a of all('a[href*="/album/"]')){
   const id=a.pathname.match(/\/album\/(\d+)/)?.[1]; if(!id) continue;
   const box=a.closest('.well,.thumb-overlay-albums,.video-item,.album-item,.col-xs-6,.col-sm-3')||a.parentElement;
   const img=one('img',a)||one('img',box);
   const cover=image(img);
   const title=a.title||img?.title||img?.alt||txt(one('.title-truncate,.video-title,.title',box))||txt(a);
   if(cover && title) cards.push({id,title,cover,author:txt(one('.author a,[itemprop="author"]',box))});
 }
 const name=txt(one('#book-name'))||one('meta[property="og:title"]')?.content||'';
 const list=s=>all(s).map(txt).filter(Boolean);
 const episodes=all('.episode a[href*="/photo/"],.episode [data-album],.episode-list a[href*="/photo/"],a[data-album][href*="/photo/"]');
 const chapters=episodes.map(e=>({id:e.href?.match(/\/photo\/(\d+)/)?.[1]||e.dataset.album,title:txt(e).split('\n')[0]})).filter(e=>e.id);
 const first=one('a[href*="/photo/"]')?.href.match(/\/photo\/(\d+)/)?.[1];
 if(!chapters.length && first) chapters.push({id:first,title:name});
 const pages=all('img[id^="album_photo"],img[data-original*="/media/photos/"],img[data-src*="/media/photos/"]').map(image).filter(x=>x.includes('/media/photos/'));
 const album=location.pathname.match(/\/album\/(\d+)/)?.[1]||'';
 const cover=url(one('meta[property="og:image"]')?.content)||image(one('img[src*="/media/albums/"]'));
 return {ready:!!(cards.length||pages.length||album&&name||document.readyState==='complete'&&document.title),
 cards,album,name,cover,chapters,pages,authors:list('[itemprop="author"] a,.author a,#author a'),
 tags:list('[itemprop="genre"] a,.tag-block a,#tags a'), description:txt(one('[itemprop="description"],.description'))||one('meta[name="description"]')?.content||'',
 next:!!one('a[rel="next"],.pagination .next:not(.disabled) a') ||
 all('.pagination a[href],a.page-link[href]').some(a=>Number(new URL(a.href).searchParams.get('page'))>Number(new URL(location.href).searchParams.get('page')||1))};
})()
""".trimIndent()

internal object JmSource {
    private fun JSONObject.items(key: String) = optJSONArray(key)?.let { arr ->
        List(arr.length()) { arr.optJSONObject(it) ?: JSONObject() }
    }.orEmpty()
    private fun JSONObject.strings(key: String) = optJSONArray(key)?.let { arr ->
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }.distinct()
    }.orEmpty()
    private fun String.numeric() = isNotEmpty() && all { it in '0'..'9' }
    private fun JSONObject.cards(): List<ComicCard> {
        val album = optString("album")
        if (album.numeric() && optString("name").isNotEmpty())
            return listOf(ComicCard("jm-$album", getString("name"), strings("authors").joinToString(), optString("cover")))
        return items("cards").filter { it.optString("id").numeric() }.map {
            ComicCard("jm-" + it.getString("id"), it.optString("title"), it.optString("author"), it.optString("cover"))
        }.distinctBy { it.id }
    }
    suspend fun browse(section: String, genre: String, page: Int): ComicCategoryPage {
        require(genre.isEmpty() || genre in genres)
        val time = when (section) {
            "rankDay" -> "t"
            "rankWeek" -> "w"
            "rankMonth" -> "m"
            else -> "a"
        }
        val order = if (section.startsWith("rank")) "mv" else "mr"
        val path = if (genre.isEmpty()) "/albums" else "/albums/$genre"
        val data = JmSession.read("$path?o=$order&t=$time&page=$page")
        val cards = data.cards()
        val more = cards.isNotEmpty() && data.optBoolean("next")
        return ComicCategoryPage(cards, if (more) Int.MAX_VALUE else 0)
    }
    suspend fun home(section: String): List<ComicHomeSection> {
        val path = when (section) {
            "new" -> "/albums?o=mr&t=a&page=1"
            "rankDay" -> "/albums?o=mv&t=t&page=1"
            "rankWeek" -> "/albums?o=mv&t=w&page=1"
            "rankMonth" -> "/albums?o=mv&t=m&page=1"
            "weekly" -> "/week?type=manga"
            else -> "/"
        }
        val comics = JmSession.read(path).cards()
        check(comics.isNotEmpty()) { "未读取到 JM 栏目，请刷新" }
        return listOf(ComicHomeSection(section, "JM", comics))
    }
    private val genres = mapOf("doujin" to "同人志", "single" to "单行本", "short" to "短篇",
        "hanman" to "韩漫", "meiman" to "美漫", "3D" to "3D", "another" to "其他")
    val categories = genres.map { ComicCategory(it.value,"jm-cat-"+it.key,0) }
    suspend fun category(slug: String, page: Int): ComicCategoryPage {
        require(slug in genres)
        val data = JmSession.read("/albums/$slug?page=$page&o=mr&t=a")
        val cards = data.cards()
        return ComicCategoryPage(cards, page * cards.size + if (data.optBoolean("next")) 1 else 0)
    }
    suspend fun search(query: String, page: Int): ComicCategoryPage {
        val code = query.trim().removePrefix("JM").removePrefix("jm")
        val path = if (code.numeric() && query.trim().startsWith("JM",true)) "/album/$code"
            else "/search/photos?search_query=" + Uri.encode(query) + "&page=$page"
        val data = JmSession.read(path)
        val cards = data.cards()
        return ComicCategoryPage(cards, page * cards.size + if (data.optBoolean("next")) 1 else 0)
    }
    suspend fun detail(id: String): ComicDetail {
        val num = id.removePrefix("jm-")
        require(num.numeric())
        val data = JmSession.read("/album/$num")
        check(data.optString("album") == num && data.optString("name").isNotBlank()) { "JM 未返回漫画详情" }
        val chapters = data.items("chapters").filter { it.optString("id").numeric() }
            .distinctBy { it.getString("id") }.mapIndexed { i, c ->
                ComicChapter("jm-" + c.getString("id"),i,c.optString("title").ifBlank { "第"+(i+1)+"话" })
            }
        return ComicDetail(id,id,data.getString("name"),data.strings("authors").map { ComicAuthor(it,"jm-$it") },
            data.optString("description"),data.optString("cover"),data.strings("tags"),
            chapters.ifEmpty { listOf(ComicChapter(id,0,"正文")) })
    }
    suspend fun chapter(id: String): ComicChapterImages {
        val num = id.removePrefix("jm-")
        require(num.numeric())
        val pages = JmSession.read("/photo/$num").strings("pages").filter {
            it.startsWith("https://") && Uri.parse(it).path?.contains("/media/photos/$num/")==true
        }
        check(pages.isNotEmpty()) { "JM 未返回可阅读的图片" }
        return ComicChapterImages(id,pages)
    }
}
