package com.example.finalsranktracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// ─────────────────────────────────────────────────────────────
// Dernière mise à jour du jeu, lue sur le site officiel
// (Squarespace renvoie la liste des articles en JSON avec ?format=json).
// Ce n'est pas une API officielle : en cas d'échec, la carte ne s'affiche simplement pas.
// ─────────────────────────────────────────────────────────────
private const val PATCH_SITE = "https://www.reachthefinals.com"
private const val PATCH_FEED = "$PATCH_SITE/patchnotes?format=json"
private const val KEY_PATCH_CACHE = "patch_summary_cache"
private const val KEY_PATCH_CACHE_TIME = "patch_summary_cache_time"
private const val PATCH_REFRESH_MS = 6 * 60 * 60 * 1000L

internal data class PatchHighlight(val tag: String, val title: String, val blurb: String?)
internal data class PatchSummary(val title: String, val date: Long, val url: String, val highlights: List<PatchHighlight>)

private fun cleanText(html: String): String = html
    .replace(Regex("<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"")
    .replace("&rsquo;", "’").replace("&lsquo;", "‘").replace("&ldquo;", "“").replace("&rdquo;", "”")
    .replace(Regex("\\s+"), " ").trim()

// Garde la 1re phrase, coupée proprement si elle est trop longue
private fun firstSentence(text: String, max: Int = 140): String {
    val end = Regex("[.!?](\\s|$)").find(text, minOf(30, text.length))?.range?.first?.plus(1) ?: text.length
    val s = text.substring(0, end).trim()
    return if (s.length <= max) s else s.take(max).substringBeforeLast(' ') + "…"
}

internal fun parsePatchBody(body: String): List<PatchHighlight> {
    val clean = body
        .replace(Regex("<style[\\s\\S]*?</style>"), "")
        .replace(Regex("<script[\\s\\S]*?</script>"), "")
        .replace(Regex("<!--[\\s\\S]*?-->"), "")
    val blocks = Regex("<(h[1-4]|p|li)[^>]*>([\\s\\S]*?)</\\1>").findAll(clean)
        .map { cleanText(it.groupValues[2]) }
        .filter { it.length > 2 }
        .toList()

    // Titres de section du type "STORE | GLADIUS OPERANDI SET"
    val section = Regex("^([A-Z0-9][A-Z0-9 '’&!.\\-]{1,24})\\s*\\|\\s*(.{2,60})$")
    val result = mutableListOf<PatchHighlight>()
    blocks.forEachIndexed { i, line ->
        val m = section.matchEntire(line) ?: return@forEachIndexed
        val blurb = blocks.drop(i + 1).take(3).firstOrNull { it.length > 40 && section.matchEntire(it) == null }
        result += PatchHighlight(m.groupValues[1].trim(), m.groupValues[2].trim(), blurb?.let { firstSentence(it) })
    }
    return result.take(4)
}

internal fun parsePatchFeed(json: String): PatchSummary? {
    val items = JSONObject(json).optJSONArray("items") ?: return null
    if (items.length() == 0) return null
    // On privilégie la dernière vraie mise à jour ("Update 12.6.0", "SEASON 12…")
    var chosen: JSONObject? = null
    for (i in 0 until items.length()) {
        val it = items.getJSONObject(i)
        if (Regex("(?i)\\b(update|season)\\b").containsMatchIn(it.optString("title"))) { chosen = it; break }
    }
    val item = chosen ?: items.getJSONObject(0)
    val path = item.optString("fullUrl", "/patchnotes")
    return PatchSummary(
        title = cleanText(item.optString("title")),
        date = item.optLong("publishOn", 0L),
        url = if (path.startsWith("http")) path else PATCH_SITE + path,
        highlights = parsePatchBody(item.optString("body"))
    )
}

private fun PatchSummary.toJson() = JSONObject().apply {
    put("title", title); put("date", date); put("url", url)
    put("highlights", JSONArray().apply {
        highlights.forEach { h -> put(JSONObject().apply { put("tag", h.tag); put("title", h.title); put("blurb", h.blurb ?: "") }) }
    })
}

private fun patchFromJson(o: JSONObject): PatchSummary {
    val arr = o.optJSONArray("highlights") ?: JSONArray()
    return PatchSummary(
        o.optString("title"), o.optLong("date"), o.optString("url"),
        (0 until arr.length()).map { arr.getJSONObject(it) }.map { PatchHighlight(it.optString("tag"), it.optString("title"), it.optString("blurb").ifBlank { null }) }
    )
}

internal fun loadCachedPatch(c: Context): PatchSummary? = try {
    c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_PATCH_CACHE, null)?.let { patchFromJson(JSONObject(it)) }
} catch (e: Exception) { null }

// À appeler hors du thread principal. Renvoie le cache si le réseau échoue.
internal fun fetchLatestPatch(c: Context, force: Boolean = false): PatchSummary? {
    val prefs = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val cached = loadCachedPatch(c)
    if (!force && cached != null && System.currentTimeMillis() - prefs.getLong(KEY_PATCH_CACHE_TIME, 0L) < PATCH_REFRESH_MS) return cached
    var conn: HttpURLConnection? = null
    return try {
        conn = (URL(PATCH_FEED).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) FinalsRankTracker")
        }
        if (conn.responseCode != 200) return cached
        val summary = parsePatchFeed(conn.inputStream.bufferedReader().readText()) ?: return cached
        prefs.edit().putString(KEY_PATCH_CACHE, summary.toJson().toString()).putLong(KEY_PATCH_CACHE_TIME, System.currentTimeMillis()).apply()
        summary
    } catch (e: Exception) {
        cached
    } finally { conn?.disconnect() }
}
