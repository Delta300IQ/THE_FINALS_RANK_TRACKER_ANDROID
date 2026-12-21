package com.example.finalsranktracker

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

import androidx.annotation.Keep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Import depuis davg25 (classement Top 10 000)
// ─────────────────────────────────────────────────────────────
@Keep internal data class RankEntry(val rank: Int, val timestamp: Long, val notes: List<String> = emptyList())
@Keep internal data class ChartPoint(val absoluteIndex: Int, val rank: Int, val timestamp: Long)
@Keep internal data class PlayerProfile(val name: String, val globalRank: Int?, val rankChange: Int?)
@Keep internal data class ParsedDavG25Data(
    val success: Boolean, val error: String?, val name: String?,
    val globalRank: Int?, val rankChange: Int?, val seasons: Map<Int, List<RankEntry>>,
    // Saisons passées pour lesquelles on n'a que le score final (1 seul point, pas d'historique)
    val finalOnlySeasons: Set<Int> = emptySet()
)

// ─── Import DavG25 ───────────────────────────────────────────────────────────
// Format réel de l'API (vérifié le 09/12/2026) :
//  • POST /api/vaiiya/player-overview/ → { stats: {id, rank, rankChange, points, …},
//      history: [ {rank, league, points, timestamp: "…Z", id, leagueName}, … ] }
//    ⚠ le paramètre "season" est ignoré : l'API renvoie toujours la saison EN COURS,
//    dont le numéro est donné par l'en-tête de réponse "X-SeasonId" (ex. "s12").
//  • GET /api/vaiiya/historical-search?query=…&mode=0 → [ { entry: [ { data: {id, points, …},
//      seasonName: "Season 11", isCurrentSeason: false }, … ] } ]
//    → score final de chaque saison passée où le joueur était classé.
// Le script envoie à Kotlin : { success, currentSeason, player: stats,
//    seasons: { "12": [history…] }, finals: { "11": 71710, … } }  ou  { error: "NOT_FOUND" }
internal const val DAVG25_URL = "https://www.davg25.com/app/the-finals-leaderboard-tracker/"
internal const val DAVG25_NOT_FOUND = "NOT_FOUND"
private const val IMPORT_NOTE = "Leaderboard Import"

internal fun buildDavG25ImportScript(playerName: String): String {
    val playerLiteral = JSONObject.quote(playerName) // chaîne JS sûre (guillemets, apostrophes, </script>)
    return """
        (function() {
            if (window.__ftImportStarted) return;
            window.__ftImportStarted = true;
            const API = '/app/the-finals-leaderboard-tracker/api/vaiiya';
            const playerId = $playerLiteral;
            function seasonNum(v) { const m = /(\d+)/.exec(String(v || '')); return m ? parseInt(m[1], 10) : null; }

            async function run() {
                const out = { seasons: {}, finals: {} };
                let current = null;
                let history = null;
                try {
                    const body = JSON.stringify({
                        meta: { id: playerId, range: 15552000, time: Intl.DateTimeFormat().resolvedOptions().timeZone || 'Europe/Paris' },
                        stats: { extended: true, rename: true, latest: false, ban: true },
                        history: { name: true },
                        leagues: { unranked: false, elite: false }
                    });
                    const res = await fetch(API + '/player-overview/?stats=true&history=true&timestamps=true&seasonal=true&leagues=true', {
                        method: 'POST', body: body,
                        headers: { 'Accept': 'application/json', 'Content-Type': 'application/json' }
                    });
                    current = seasonNum(res.headers.get('X-SeasonId'));
                    if (res.ok) {
                        const d = await res.json();
                        if (d && d.stats) out.player = d.stats;
                        if (d && Array.isArray(d.history) && d.history.length > 0) history = d.history;
                    }
                } catch (e) {}

                try {
                    const res = await fetch(API + '/historical-search?query=' + encodeURIComponent(playerId) + '&mode=0', { headers: { 'Accept': 'application/json' } });
                    if (res.ok) {
                        const h = await res.json();
                        const entries = (Array.isArray(h) && h.length > 0 && Array.isArray(h[0].entry)) ? h[0].entry : [];
                        const wanted = playerId.toLowerCase();
                        const samePlayer = entries.some(e => e && e.data && String(e.data.id || '').toLowerCase() === wanted);
                        if (samePlayer) {
                            for (const e of entries) {
                                const n = seasonNum(e.seasonName);
                                if (n == null || !e.data || typeof e.data.points !== 'number') continue;
                                if (e.isCurrentSeason) { if (current == null) current = n; }
                                else out.finals[n] = e.data.points;
                            }
                        }
                    }
                } catch (e) {}

                if (history && current != null) out.seasons[current] = history;
                out.currentSeason = current;
                if (Object.keys(out.seasons).length > 0 || Object.keys(out.finals).length > 0) {
                    out.success = true;
                    window.Android.processJSON(JSON.stringify(out));
                } else {
                    window.Android.processJSON(JSON.stringify({ error: '$DAVG25_NOT_FOUND' }));
                }
            }
            setTimeout(run, 500);
        })();
    """.trimIndent()
}

internal fun parseDavG25JsonMultipleSeasons(jsonStr: String): ParsedDavG25Data {
    try {
        val root = JSONObject(jsonStr)
        if (root.has("error")) {
            return ParsedDavG25Data(false, root.getString("error"), null, null, null, emptyMap())
        }

        val playerObj = root.optJSONObject("player") ?: root.optJSONObject("stats")
        val name = playerObj?.optString("id")?.takeIf { it.isNotBlank() }
            ?: playerObj?.optString("name")?.takeIf { it.isNotBlank() }
        val globalRank = playerObj?.takeIf { it.has("rank") }?.optInt("rank")
        val rankChange = when {
            playerObj == null -> null
            playerObj.has("rankChange") && !playerObj.isNull("rankChange") -> playerObj.optInt("rankChange")
            playerObj.has("change") && !playerObj.isNull("change") -> playerObj.optInt("change")
            else -> null
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val sdfFallback = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

        fun parseTimestamp(dateStr: String): Long? =
            try { sdf.parse(dateStr)?.time } catch (e: Exception) {
                try { sdfFallback.parse(dateStr)?.time } catch (e2: Exception) { null }
            }

        // Éléments d'historique : { points: <RS>, timestamp: "…Z" } ("rank" = position au classement, pas le RS)
        fun parseArray(arr: JSONArray): List<RankEntry> {
            val entries = mutableListOf<RankEntry>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val rs = item.optInt("points", -1)
                if (rs < 0) continue
                val ts = parseTimestamp(item.optString("timestamp")) ?: continue
                entries.add(RankEntry(rank = rs, timestamp = ts, notes = listOf(IMPORT_NOTE)))
            }
            val sorted = entries.distinctBy { it.timestamp }.sortedBy { it.timestamp }
            val filtered = mutableListOf<RankEntry>()
            for (e in sorted) {
                if (filtered.isEmpty() || filtered.last().rank != e.rank) filtered.add(e)
            }
            return filtered
        }

        val currentSeason = root.optInt("currentSeason", -1).takeIf { it > 0 } ?: CURRENT_SEASON
        val resultMap = mutableMapOf<Int, List<RankEntry>>()
        val finalOnly = mutableSetOf<Int>()

        // Historique détaillé : { "seasons": { "12": [...] } }
        root.optJSONObject("seasons")?.let { seasonsObj ->
            for (k in seasonsObj.keys()) {
                val seasonNum = k.toIntOrNull()?.takeIf { it > 0 } ?: continue
                val arr = seasonsObj.optJSONArray(k) ?: continue
                val list = parseArray(arr)
                if (list.isNotEmpty()) resultMap[seasonNum] = list
            }
        }
        // Ancien format saison unique : { "history": [...] }
        if (resultMap.isEmpty()) {
            root.optJSONArray("history")?.let { arr ->
                val list = parseArray(arr)
                if (list.isNotEmpty()) resultMap[currentSeason] = list
            }
        }
        // Scores finaux des saisons passées : { "finals": { "11": 71710 } }
        root.optJSONObject("finals")?.let { finals ->
            val now = System.currentTimeMillis()
            for (k in finals.keys()) {
                val seasonNum = k.toIntOrNull()?.takeIf { it > 0 } ?: continue
                if (resultMap.containsKey(seasonNum)) continue
                val points = finals.optInt(k, -1).takeIf { it >= 0 } ?: continue
                resultMap[seasonNum] = listOf(RankEntry(points, now, listOf(IMPORT_NOTE)))
                finalOnly.add(seasonNum)
            }
        }

        if (resultMap.isEmpty()) {
            return ParsedDavG25Data(false, DAVG25_NOT_FOUND, name, globalRank, rankChange, emptyMap())
        }
        return ParsedDavG25Data(true, null, name, globalRank, rankChange, resultMap, finalOnly)
    } catch (e: Exception) {
        return ParsedDavG25Data(false, e.message, null, null, null, emptyMap())
    }
}

// ─────────────────────────────────────────────────────────────
// Seuil du rang Ruby : RS du 500e joueur
// ─────────────────────────────────────────────────────────────
// GET …/api/vaiiya/leaderboard/ → [ {"id", "rank": 1, "points": 70520, …}, … ] trié par place (vérifié le 20/12/2026),
// lu jusqu'au 500e : son score est le seuil, les 500 scores placent un joueur Ruby dans le top 500.
// avec la saison dans l'en-tête "X-SeasonId". Aucune donnée du joueur n'est envoyée.
private const val RUBY_MAX_AGE = 60 * 60 * 1000L

/** Scores du n°1 au 500e, dans l'ordre du classement. S'arrête au 500e : environ 100 ko lus sur les 2 Mo du classement complet. */
private fun readRubyBoard(json: java.io.Reader): List<Int>? {
    val reader = android.util.JsonReader(json)
    val board = ArrayList<Int>(RUBY_PLACES)
    reader.beginArray()
    while (reader.hasNext()) {
        var place = 0
        var points = 0
        reader.beginObject()
        while (reader.hasNext()) when (reader.nextName()) {
            "rank" -> place = reader.nextInt()
            "points" -> points = reader.nextInt()
            else -> reader.skipValue()
        }
        reader.endObject()
        board += points
        if (place >= RUBY_PLACES) return board.takeIf { place == RUBY_PLACES }
    }
    return null
}

/** Applique le dernier seuil connu, puis le relit s'il a plus d'une heure. Sans réseau, rien ne change. */
internal suspend fun refreshRubyRs(c: Context) = withContext(Dispatchers.IO) {
    val prefs = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val known = prefs.getString(KEY_RUBY_RS, null)?.split(":")?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size == 3 && it[0] == CURRENT_SEASON.toLong() }
    // Scores du top 500 (jauge Ruby) : relus aussi si l'app vient d'une version qui ne les gardait pas
    val board = prefs.getString(KEY_RUBY_BOARD, null)?.split(":")?.takeIf { it.size == 2 && it[0] == "$CURRENT_SEASON" }
        ?.get(1)?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.isNotEmpty() }
    // Relevés des jours passés : montée des places (objectifs de place)
    val track = parseTrack(prefs.getString(KEY_RUBY_TRACK, null), CURRENT_SEASON)
    useRubyTrack(track)
    if (known != null) {
        setRubyRs(known[1].toInt())
        if (board != null) useRubyBoard(board)
        if (board != null && System.currentTimeMillis() - known[2] in 0 until RUBY_MAX_AGE) return@withContext
    }
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(DAVG25_URL + "api/vaiiya/leaderboard/").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 10_000
            setRequestProperty("User-Agent", "FinalsRankTracker")
            setRequestProperty("Accept", "application/json")
        }
        if (conn.responseCode != 200 || conn.getHeaderField("X-SeasonId") != "s$CURRENT_SEASON") return@withContext
        val read = readRubyBoard(conn.inputStream.bufferedReader()) ?: return@withContext
        val rs = read.last()
        val now = System.currentTimeMillis()
        val next = addSnapshot(track, read, now)
        setRubyRs(rs)
        useRubyBoard(read)
        useRubyTrack(next)
        prefs.edit()
            .putString(KEY_RUBY_RS, "$CURRENT_SEASON:$rs:$now")
            .putString(KEY_RUBY_BOARD, "$CURRENT_SEASON:" + read.joinToString(","))
            .putString(KEY_RUBY_TRACK, formatTrack(CURRENT_SEASON, next))
            .apply()
    } catch (e: Exception) {
        // Pas de réseau ou format changé : le dernier seuil connu reste affiché
    } finally { conn?.disconnect() }
}

// Fusion commune (import manuel ET mise à jour auto) des données importées avec les données locales.
internal fun mergeImportedSeasons(
    current: Map<Int, List<RankEntry>>,
    data: ParsedDavG25Data
): Map<Int, List<RankEntry>> {
    val merged = current.toMutableMap()
    val windowMs = 6L * 3600 * 1000 // le site prend des instantanés périodiques
    data.seasons.forEach { (sNum, newEntries) ->
        val existing = merged[sNum] ?: emptyList()
        // Score final seul : uniquement si on n'a rien pour cette saison
        if (sNum in data.finalOnlySeasons) {
            if (existing.isEmpty()) merged[sNum] = newEntries
            return@forEach
        }
        val existingTimestamps = existing.map { it.timestamp }.toSet()
        val newOnly = newEntries.filter { n ->
            n.timestamp !in existingTimestamps &&
                existing.none { abs(it.timestamp - n.timestamp) < windowMs && it.rank == n.rank }
        }
        val combined = (existing + newOnly).sortedBy { it.timestamp }
        // Retire les doublons consécutifs importés, mais garde toujours les entrées déjà présentes
        val filtered = mutableListOf<RankEntry>()
        for (entry in combined) {
            val isExisting = entry.timestamp in existingTimestamps
            if (filtered.isEmpty() || filtered.last().rank != entry.rank || isExisting) filtered.add(entry)
        }
        merged[sNum] = filtered
    }
    return merged
}

// ─────────────────────────────────────────────────────────────
// WebView d'import (invisible) : exécute le script sur davg25 et renvoie le JSON
// ─────────────────────────────────────────────────────────────
// Pont JS → Kotlin (gardé par R8 via proguard-rules.pro : @JavascriptInterface)
internal class DavG25WebInterface(private val onDataReceived: (String) -> Unit) {
    @JavascriptInterface
    fun processJSON(json: String) {
        onDataReceived(json)
    }
}

private fun isDavG25Host(host: String?): Boolean =
    host != null && (host == "davg25.com" || host.endsWith(".davg25.com"))

// WebView invisible unique, utilisée par l'import manuel (Historique) ET la mise à jour auto.
// Charge davg25.com puis exécute buildDavG25ImportScript() dans la page (même origine que l'API).
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
internal fun DavG25ImportWebView(playerName: String, onResult: (ParsedDavG25Data) -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onResult)
    val jsInterface = remember {
        DavG25WebInterface { jsonStr ->
            coroutineScope.launch(Dispatchers.Main) {
                currentOnResult(parseDavG25JsonMultipleSeasons(jsonStr))
            }
        }
    }
    val script = remember(playerName) { buildDavG25ImportScript(playerName) }

    Box(modifier = Modifier.size(1.dp).alpha(0f)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Sécurité : pas d'accès aux fichiers du téléphone ni aux contenus d'autres apps
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                    addJavascriptInterface(jsInterface, "Android")
                    webViewClient = object : WebViewClient() {
                        // Sécurité : la page cachée ne peut pas quitter davg25.com (redirection, pub…)
                        override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean =
                            !isDavG25Host(request?.url?.host)

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            // Le script d'import ne s'exécute que sur davg25.com
                            if (isDavG25Host(android.net.Uri.parse(url ?: "").host)) view?.evaluateJavascript(script, null)
                        }
                    }
                    loadUrl(DAVG25_URL)
                }
            },
            onRelease = { it.destroy() }
        )
    }
}
