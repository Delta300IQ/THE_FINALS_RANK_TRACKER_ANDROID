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
private const val NEWS_CACHE_FILE = "news_cache.json"
private const val KEY_NEWS_CACHE_TIME = "news_cache_time"
private const val NEWS_REFRESH_MS = 6 * 60 * 60 * 1000L

// Une section de l'article : "STORE | GLADIUS OPERANDI SET" + 1re phrase + 1re image
internal data class NewsSection(val tag: String, val title: String, val blurb: String?, val image: String?)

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

// Images Squarespace : on demande une version redimensionnée (plus légère)
private fun sizedImage(url: String?, width: Int = 1000): String? {
    if (url.isNullOrBlank()) return null
    val u = if (url.startsWith("//")) "https:$url" else url
    return if (u.contains("squarespace-cdn.com") && !u.contains("?")) "$u?format=${width}w" else u
}

private val SECTION = Regex("^([A-Z0-9][A-Z0-9 '’&!.\\-]{1,24})\\s*\\|\\s*(.{2,70})$")
private val DATE_LINE = Regex("^\\d{4}\\.\\d{1,2}\\.\\d{1,2}$")

internal fun parseNewsBody(body: String): List<NewsSection> {
    val clean = body
        .replace(Regex("<style[\\s\\S]*?</style>"), "")
        .replace(Regex("<script[\\s\\S]*?</script>"), "")
        .replace(Regex("<!--[\\s\\S]*?-->"), "")
        .replace(Regex("<noscript[\\s\\S]*?</noscript>"), "")

    var introTitle: String? = null
    var introBlurb: String? = null
    var introImage: String? = null
    data class Mut(val tag: String, val title: String, var blurb: String? = null, var image: String? = null)
    val sections = mutableListOf<Mut>()

    val token = Regex("<img\\b[^>]*>|<(h[1-4]|p|li)[^>]*>([\\s\\S]*?)</\\1>")
    for (m in token.findAll(clean)) {
        if (m.value.startsWith("<img")) {
            val src = Regex("data-src=\"([^\"]+)\"").find(m.value)?.groupValues?.get(1)
                ?: Regex("\\ssrc=\"([^\"]+)\"").find(m.value)?.groupValues?.get(1)
            if (src == null || src.startsWith("data:")) continue
            val current = sections.lastOrNull()
            if (current != null) { if (current.image == null) current.image = src }
            else if (introImage == null) introImage = src
            continue
        }
        val text = cleanText(m.groupValues[2])
        if (text.length <= 2 || DATE_LINE.matches(text)) continue
        val sec = SECTION.matchEntire(text)
        when {
            sec != null -> sections += Mut(sec.groupValues[1].trim(), sec.groupValues[2].trim())
            sections.isNotEmpty() -> { val c = sections.last(); if (c.blurb == null && text.length > 40) c.blurb = firstSentence(text) }
            introTitle == null && text.length <= 60 && text == text.uppercase() -> introTitle = text
            introBlurb == null && text.length > 40 -> introBlurb = firstSentence(text, 220)
        }
    }
    val result = mutableListOf<NewsSection>()
    if (introTitle != null || introBlurb != null) result += NewsSection("", introTitle ?: "", introBlurb, sizedImage(introImage))
    sections.take(16).forEach { result += NewsSection(it.tag, it.title, it.blurb, sizedImage(it.image)) }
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
            url = if (path.startsWith("http")) path else NEWS_SITE + path,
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
        sections.forEach { s -> put(JSONObject().apply { put("tag", s.tag); put("title", s.title); put("blurb", s.blurb ?: ""); put("image", s.image ?: "") }) }
    })
}

private fun articleFromJson(o: JSONObject): NewsArticle {
    val arr = o.optJSONArray("sections") ?: JSONArray()
    return NewsArticle(
        o.optString("title"), o.optLong("date"), o.optString("url"), o.optString("thumb").ifBlank { null },
        (0 until arr.length()).map { arr.getJSONObject(it) }.map {
            NewsSection(it.optString("tag"), it.optString("title"), it.optString("blurb").ifBlank { null }, it.optString("image").ifBlank { null })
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

// 1re page avec cache de 6 h ; renvoie le cache si le réseau échoue
internal fun refreshNews(c: Context, force: Boolean = false): NewsPage? {
    val cached = loadCachedNews(c)
    val age = System.currentTimeMillis() - c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_NEWS_CACHE_TIME, 0L)
    if (!force && cached != null && age < NEWS_REFRESH_MS) return cached
    val fresh = fetchNewsPage() ?: return cached
    saveCachedNews(c, fresh)
    return fresh
}
