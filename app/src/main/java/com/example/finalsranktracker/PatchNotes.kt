package com.example.finalsranktracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// ─────────────────────────────────────────────────────────────
// Actus et patch notes, lues sur le site officiel
// (Squarespace renvoie la liste des articles en JSON avec ?format=json, 9 par page).
// Ce n'est pas une API officielle : en cas d'échec, l'app garde le lien vers le site.
// ─────────────────────────────────────────────────────────────
internal const val NEWS_SITE = "https://www.reachthefinals.com"
private const val NEWS_FEED = "$NEWS_SITE/patchnotes"
private const val NEWS_CACHE_FILE = "news_cache_v3.json"
private const val KEY_NEWS_CACHE_TIME = "news_cache_time"
private const val NEWS_REFRESH_MS = 15 * 60 * 1000L // au plus une vérification toutes les 15 min

// Une section de l'article : "STORE | GLADIUS OPERANDI SET" + 1re phrase + ses images/GIF
internal data class NewsSection(val tag: String, val title: String, val blurb: String?, val images: List<String>) {
    val image get() = images.firstOrNull()
}

internal data class NewsArticle(
    val title: String, val date: Long, val url: String, val thumb: String?, val sections: List<NewsSection>
) {
    val isUpdate get() = Regex("(?i)\\b(update|season)\\b").containsMatchIn(title)
    val highlights get() = sections.filter { it.tag.isNotEmpty() }
}

internal data class NewsPage(val articles: List<NewsArticle>, val nextOffset: Long?)

private fun cleanText(html: String): String = html
    .replace(Regex("<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"")
    .replace("&rsquo;", "’").replace("&lsquo;", "‘").replace("&ldquo;", "“").replace("&rdquo;", "”")
    .replace(Regex("\\s+"), " ").trim()

// 1re phrase (au moins ~30 caractères), coupée proprement si trop longue
private fun firstSentence(text: String, max: Int = 160): String {
    val end = Regex("[.!?](\\s|$)").find(text, minOf(30, text.length))?.range?.first?.plus(1) ?: text.length
    val s = text.substring(0, end).trim()
    return if (s.length <= max) s else s.take(max).substringBeforeLast(' ') + "…"
}

// Images Squarespace : version redimensionnée (plus légère). Les GIF sont laissés tels quels pour rester animés.
private fun sizedImage(url: String?, width: Int = 1000): String? {
    if (url.isNullOrBlank()) return null
    if (url.startsWith(NEWS_VIDEO_PREFIX)) return url
    val u = if (url.startsWith("//")) "https:$url" else url
    val isGif = u.substringBefore('?').endsWith(".gif", ignoreCase = true)
    return if (!isGif && u.contains("squarespace-cdn.com") && !u.contains("?")) "$u?format=${width}w" else u
}

// Les "GIF" du site sont souvent des vidéos Squarespace muettes en boucle (flux HLS).
// Stockées dans la liste des médias sous la forme "video:<url du playlist.m3u8>|<ratio largeur/hauteur>".
internal const val NEWS_VIDEO_PREFIX = "video:"

private fun parseNewsVideo(attr: String): String? = try {
    val raw = attr.substringAfter('"').substringBeforeLast('"').replace("&quot;", "\"").replace("&amp;", "&")
    val o = JSONObject(raw)
    val base = o.optString("alexandriaUrl").substringBefore("/{variant}")
    val ratio = o.optDouble("aspectRatio", 16.0 / 9.0)
    if (base.startsWith("http")) "$NEWS_VIDEO_PREFIX$base/playlist.m3u8|$ratio" else null
} catch (e: Exception) { null }

// Renvoie (url du flux, ratio) si le média est une vidéo
internal fun newsVideoParts(media: String): Pair<String, Float>? {
    if (!media.startsWith(NEWS_VIDEO_PREFIX)) return null
    val body = media.removePrefix(NEWS_VIDEO_PREFIX)
    return body.substringBeforeLast('|') to (body.substringAfterLast('|').toFloatOrNull() ?: (16f / 9f))
}

private val SECTION = Regex("^([A-Z0-9][A-Z0-9 '’&!.\\-]{1,24})\\s*\\|\\s*(.{2,70})$")
private val DATE_LINE = Regex("^\\d{4}\\.\\d{1,2}\\.\\d{1,2}$")
private const val MAX_MEDIA_PER_SECTION = 4

internal fun parseNewsBody(body: String): List<NewsSection> {
    val clean = body
        .replace(Regex("<style[\\s\\S]*?</style>"), "")
        .replace(Regex("<script[\\s\\S]*?</script>"), "")
        .replace(Regex("<!--[\\s\\S]*?-->"), "")
        .replace(Regex("<noscript[\\s\\S]*?</noscript>"), "")

    // Jetons dans l'ordre du document : images (dont GIF), vidéos en boucle et blocs de texte
    data class Tok(val image: String? = null, val tagName: String = "", val text: String = "")
    val toks = Regex("data-config-video=\"[^\"]*\"|<img\\b[^>]*>|<(h[1-4]|p|li)[^>]*>([\\s\\S]*?)</\\1>").findAll(clean).mapNotNull { m ->
        if (m.value.startsWith("data-config-video")) {
            parseNewsVideo(m.value)?.let { Tok(image = it) }
        } else if (m.value.startsWith("<img")) {
            val src = Regex("data-src=\"([^\"]+)\"").find(m.value)?.groupValues?.get(1)
                ?: Regex("\\ssrc=\"([^\"]+)\"").find(m.value)?.groupValues?.get(1)
            if (src == null || src.startsWith("data:")) null else Tok(image = src)
        } else {
            val text = cleanText(m.groupValues[2])
            if (text.length <= 2 || DATE_LINE.matches(text)) null else Tok(tagName = m.groupValues[1], text = text)
        }
    }.toList()

    // Articles avec "STORE | …" : ce sont les sections. Sinon on découpe sur les intertitres h2/h3.
    val usesPipes = toks.any { it.image == null && SECTION.matchEntire(it.text) != null }
    fun sectionStart(t: Tok): Pair<String, String>? {
        if (t.image != null) return null
        SECTION.matchEntire(t.text)?.let { return it.groupValues[1].trim() to it.groupValues[2].trim() }
        if (!usesPipes && (t.tagName == "h2" || t.tagName == "h3") && t.text.length <= 70) return "" to t.text
        return null
    }

    data class Mut(val tag: String, val title: String, var blurb: String? = null, val images: MutableList<String> = mutableListOf())
    val intro = Mut("", "")
    var introTitle: String? = null
    val sections = mutableListOf<Mut>()
    for (t in toks) {
        val current = sections.lastOrNull() ?: intro
        if (t.image != null) {
            if (current.images.size < MAX_MEDIA_PER_SECTION && t.image !in current.images) current.images += t.image
            continue
        }
        val start = sectionStart(t)
        when {
            start != null -> sections += Mut(start.first, start.second)
            sections.isNotEmpty() -> { if (current.blurb == null && t.text.length > 40) current.blurb = firstSentence(t.text) }
            introTitle == null && t.text.length <= 60 && t.text == t.text.uppercase() -> introTitle = t.text
            intro.blurb == null && t.text.length > 40 -> intro.blurb = firstSentence(t.text, 220)
        }
    }
    val result = mutableListOf<NewsSection>()
    if (introTitle != null || intro.blurb != null || intro.images.isNotEmpty())
        result += NewsSection("", introTitle ?: "", intro.blurb, intro.images.mapNotNull { sizedImage(it) })
    sections.take(16).forEach { result += NewsSection(it.tag, it.title, it.blurb, it.images.mapNotNull { img -> sizedImage(img) }) }
    return result
}

internal fun parseNewsPage(json: String): NewsPage {
    val root = JSONObject(json)
    val items = root.optJSONArray("items") ?: JSONArray()
    val articles = (0 until items.length()).map { items.getJSONObject(it) }.map { item ->
        val path = item.optString("fullUrl", "/patchnotes")
        NewsArticle(
            title = cleanText(item.optString("title")),
            date = item.optLong("publishOn", 0L),
            // On n'ouvre que des pages du site officiel
            url = if (path.startsWith("/")) NEWS_SITE + path else if (path.startsWith(NEWS_SITE)) path else "$NEWS_SITE/patchnotes",
            thumb = sizedImage(item.optString("assetUrl").ifBlank { null }, 750),
            sections = parseNewsBody(item.optString("body"))
        )
    }
    val pag = root.optJSONObject("pagination")
    val next = if (pag != null && pag.optBoolean("nextPage")) pag.optLong("nextPageOffset").takeIf { it > 0 } else null
    return NewsPage(articles, next)
}

// ── Cache (1re page seulement, pour l'accueil et le hors-ligne) ──
private fun NewsArticle.toJson() = JSONObject().apply {
    put("title", title); put("date", date); put("url", url); put("thumb", thumb ?: "")
    put("sections", JSONArray().apply {
        sections.forEach { s -> put(JSONObject().apply { put("tag", s.tag); put("title", s.title); put("blurb", s.blurb ?: ""); put("images", JSONArray(s.images)) }) }
    })
}

private fun articleFromJson(o: JSONObject): NewsArticle {
    val arr = o.optJSONArray("sections") ?: JSONArray()
    return NewsArticle(
        o.optString("title"), o.optLong("date"), o.optString("url"), o.optString("thumb").ifBlank { null },
        (0 until arr.length()).map { arr.getJSONObject(it) }.map {
            val imgs = it.optJSONArray("images")?.let { a -> (0 until a.length()).map { i -> a.getString(i) } } ?: listOfNotNull(it.optString("image").ifBlank { null })
            NewsSection(it.optString("tag"), it.optString("title"), it.optString("blurb").ifBlank { null }, imgs)
        }
    )
}

internal fun loadCachedNews(c: Context): NewsPage? = try {
    val f = File(c.filesDir, NEWS_CACHE_FILE)
    if (!f.exists()) null else {
        val o = JSONObject(f.readText())
        val arr = o.getJSONArray("articles")
        NewsPage((0 until arr.length()).map { articleFromJson(arr.getJSONObject(it)) }, o.optLong("next").takeIf { it > 0 })
    }
} catch (e: Exception) { null }

private fun saveCachedNews(c: Context, page: NewsPage) {
    try {
        val o = JSONObject().apply {
            put("articles", JSONArray().apply { page.articles.forEach { put(it.toJson()) } })
            put("next", page.nextOffset ?: 0L)
        }
        File(c.filesDir, NEWS_CACHE_FILE).writeText(o.toString())
        c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putLong(KEY_NEWS_CACHE_TIME, System.currentTimeMillis()).apply()
    } catch (e: Exception) {}
}

// Réseau — à appeler hors du thread principal
internal fun fetchNewsPage(offset: Long? = null): NewsPage? {
    var conn: HttpURLConnection? = null
    return try {
        val url = NEWS_FEED + "?format=json" + (offset?.let { "&offset=$it" } ?: "")
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 20_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) FinalsRankTracker")
        }
        if (conn.responseCode != 200) null else parseNewsPage(conn.inputStream.bufferedReader().readText())
    } catch (e: Exception) { null } finally { conn?.disconnect() }
}

// 1re page avec cache de 15 min ; renvoie le cache si le réseau échoue
internal fun refreshNews(c: Context, force: Boolean = false): NewsPage? {
    val cached = loadCachedNews(c)
    val age = System.currentTimeMillis() - c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_NEWS_CACHE_TIME, 0L)
    if (!force && cached != null && age in 0 until NEWS_REFRESH_MS) return cached
    return pullNews(c) ?: cached
}

// Rafraîchissement demandé (tirer vers le bas) : null si le réseau échoue
internal fun pullNews(c: Context): NewsPage? {
    // Page vide (site modifié ou en panne) : on garde l'ancien cache plutôt que de tout effacer
    val fresh = fetchNewsPage()?.takeIf { it.articles.isNotEmpty() } ?: return null
    saveCachedNews(c, fresh)
    // Nouvelle liste : on supprime les images et vidéos des articles qui n'en font plus partie
    try { NewsMedia.prune(c, fresh) } catch (e: Exception) {}
    return fresh
}
