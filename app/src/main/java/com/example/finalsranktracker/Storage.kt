package com.example.finalsranktracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

// ─────────────────────────────────────────────────────────────
// Stockage local (SharedPreferences) et format JSON des saisons
// ─────────────────────────────────────────────────────────────
// Les données "entries_json" des toutes premières versions de l'app dataient de la saison 11.
private const val LEGACY_DATA_SEASON = 11

// Préférences
internal const val PREFS_NAME = "finals_rank_tracker"
internal const val KEY_SEASONS = "seasons_json_v2"
internal const val KEY_SEASONS_BACKUP = "seasons_json_backup"
internal const val KEY_ENTRIES_LEGACY = "entries_json"
internal const val KEY_LANGUAGE = "is_english"
internal const val KEY_SELECTED_SEASON = "selected_season"
internal const val KEY_RANK_GOALS = "rank_goals_v1"
internal const val KEY_CUSTOM_TAGS = "custom_tags"
internal const val KEY_HIDDEN_STATS_TAGS = "hidden_stats_tags"
internal const val KEY_LAST_EXPORT_TIMESTAMP = "last_export_timestamp"
internal const val KEY_PLAYER_PROFILE = "player_profile_v2"
internal const val KEY_DISABLE_SPLASH = "disable_splash"
internal const val KEY_AUTO_UPDATE = "auto_update_startup"
internal const val KEY_CHART_TYPE = "chart_type"
internal const val KEY_LAST_GITHUB_CHECK = "last_github_check"
internal const val KEY_SNOOZE_GITHUB = "snooze_github"
internal const val KEY_RUBY_RS = "ruby_rs" // "saison:RS du 500e:date de lecture"
internal const val KEY_RUBY_BOARD = "ruby_board" // "saison:RS du n°1,…,RS du 500e", lu en même temps
internal const val KEY_RUBY_TRACK = "ruby_track" // "saison|date:RS du 250e,100e,50e,10e,n°1;…" : 7 jours, un relevé / 2 h au plus

private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

internal fun loadPlayerProfile(context: Context): PlayerProfile? {
    val json = prefs(context).getString(KEY_PLAYER_PROFILE, null) ?: return null
    return try {
        val obj = JSONObject(json)
        PlayerProfile(
            name = obj.getString("name"),
            globalRank = if (obj.has("globalRank")) obj.getInt("globalRank") else null,
            rankChange = if (obj.has("rankChange")) obj.getInt("rankChange") else null
        )
    } catch (e: Exception) { null }
}

internal fun savePlayerProfile(context: Context, profile: PlayerProfile?) {
    val prefs = prefs(context).edit()
    if (profile == null) {
        prefs.remove(KEY_PLAYER_PROFILE).apply()
    } else {
        val obj = JSONObject()
        obj.put("name", profile.name)
        profile.globalRank?.let { obj.put("globalRank", it) }
        profile.rankChange?.let { obj.put("rankChange", it) }
        prefs.putString(KEY_PLAYER_PROFILE, obj.toString()).apply()
    }
}

internal fun loadDisableSplash(context: Context) = prefs(context).getBoolean(KEY_DISABLE_SPLASH, false)
internal fun saveDisableSplash(context: Context, b: Boolean) = prefs(context).edit().putBoolean(KEY_DISABLE_SPLASH, b).apply()
internal fun loadAutoUpdate(context: Context) = prefs(context).getBoolean(KEY_AUTO_UPDATE, false)
internal fun saveAutoUpdate(context: Context, b: Boolean) = prefs(context).edit().putBoolean(KEY_AUTO_UPDATE, b).apply()

internal fun loadChartType(context: Context): ChartType {
    val name = prefs(context).getString(KEY_CHART_TYPE, ChartType.CANDLESTICK.name)
    return ChartType.valueOf(name!!)
}

internal fun saveChartType(context: Context, t: ChartType) = prefs(context).edit().putString(KEY_CHART_TYPE, t.name).apply()
internal fun loadLastGithubCheck(context: Context) = prefs(context).getLong(KEY_LAST_GITHUB_CHECK, 0L)
internal fun saveLastGithubCheck(context: Context, t: Long) = prefs(context).edit().putLong(KEY_LAST_GITHUB_CHECK, t).apply()
internal fun loadSnoozeGithub(context: Context) = prefs(context).getLong(KEY_SNOOZE_GITHUB, 0L)
internal fun saveSnoozeGithub(context: Context, t: Long) = prefs(context).edit().putLong(KEY_SNOOZE_GITHUB, t).apply()
internal fun saveLastExportTimestamp(context: Context, ts: Long) = prefs(context).edit().putLong(KEY_LAST_EXPORT_TIMESTAMP, ts).apply()

internal fun loadCustomTags(context: Context): List<String> {
    val prefs = prefs(context)
    val json = prefs.getString(KEY_CUSTOM_TAGS, "[]")
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Exception) { emptyList() }
}

internal fun saveCustomTags(context: Context, tags: List<String>) {
    val prefs = prefs(context)
    val arr = JSONArray()
    tags.forEach { arr.put(it) }
    prefs.edit().putString(KEY_CUSTOM_TAGS, arr.toString()).apply()
}

internal fun loadHiddenStatsTags(context: Context): Set<String> {
    val prefs = prefs(context)
    val raw = prefs.getStringSet(KEY_HIDDEN_STATS_TAGS, emptySet()) ?: emptySet()
    // Migrate any FR tags stored previously to EN
    return raw.map { normalizeTagToEn(it) }.toSet()
}

internal fun saveHiddenStatsTags(context: Context, tags: Set<String>) {
    val prefs = prefs(context)
    // Always persist in English
    prefs.edit().putStringSet(KEY_HIDDEN_STATS_TAGS, tags.map { normalizeTagToEn(it) }.toSet()).apply()
}

internal fun loadAllSeasons(context: Context): Map<Int, List<RankEntry>> {
    val mainFile = File(context.filesDir, "rank_data.json")
    if (mainFile.exists()) {
        try {
            val parsed = parseAllSeasonsJson(mainFile.readText())
            if (parsed != null) return parsed
        } catch (e: Exception) {}
    }

    val backupFile = File(context.filesDir, "rank_data_backup.json")
    if (backupFile.exists()) {
        try {
            val parsed = parseAllSeasonsJson(backupFile.readText())
            if (parsed != null) return parsed
        } catch (e: Exception) {}
    }

    val prefs = prefs(context)
    val prefsBackup = prefs.getString(KEY_SEASONS_BACKUP, null)
    if (prefsBackup != null) {
        val parsed = parseAllSeasonsJson(prefsBackup)
        if (parsed != null) return parsed
    }

    val prefsLegacy = prefs.getString(KEY_SEASONS, null)
    if (prefsLegacy != null) {
        val parsed = parseAllSeasonsJson(prefsLegacy)
        if (parsed != null) {
            saveAllSeasons(context, parsed)
            return parsed
        }
    }

    val oldJson = prefs.getString(KEY_ENTRIES_LEGACY, null)
    if (oldJson != null) {
        try {
            val arr = JSONArray(oldJson)
            val now = System.currentTimeMillis()
            val migrated = (0 until arr.length()).map { RankEntry(arr.getInt(it), now, emptyList()) }
            val map = mapOf(LEGACY_DATA_SEASON to migrated)
            saveAllSeasons(context, map)
            return map
        } catch (e: Exception) {}
    }
    return emptyMap()
}

// Écritures disque hors du thread principal, une à la fois et dans l'ordre des enregistrements
// (les listes de matchs sont immuables : aucun risque de modification pendant l'écriture).
private val diskWriter = java.util.concurrent.Executors.newSingleThreadExecutor()

internal fun saveAllSeasons(context: Context, seasons: Map<Int, List<RankEntry>>) {
    val app = context.applicationContext
    diskWriter.execute { writeAllSeasons(app, seasons) }
    onSeasonsSaved(context, seasons)
}

private fun writeAllSeasons(context: Context, seasons: Map<Int, List<RankEntry>>) {
    val jsonStr = buildAllSeasonsJson(seasons)
    if (parseAllSeasonsJson(jsonStr) == null) return

    val prefs = prefs(context)
    val mainFile = File(context.filesDir, "rank_data.json")
    val backupFile = File(context.filesDir, "rank_data_backup.json")
    val tempFile = File(context.filesDir, "rank_data_temp.json")

    val currentContent = if (mainFile.exists()) {
        try { mainFile.readText() } catch (e: Exception) { null }
    } else {
        prefs.getString(KEY_SEASONS, null)
    }

    if (currentContent != null) {
        prefs.edit().putString(KEY_SEASONS_BACKUP, currentContent).apply()
        try { backupFile.writeText(currentContent) } catch (e: Exception) {}
    }

    try {
        tempFile.writeText(jsonStr)
        if (tempFile.exists()) {
            tempFile.renameTo(mainFile)
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

internal fun loadLanguage(context: Context) = prefs(context).getBoolean(KEY_LANGUAGE, java.util.Locale.getDefault().language != "fr")
internal fun saveLanguage(context: Context, isEnglish: Boolean) = prefs(context).edit().putBoolean(KEY_LANGUAGE, isEnglish).apply()
internal fun loadSelectedSeason(context: Context) = prefs(context).getInt(KEY_SELECTED_SEASON, CURRENT_SEASON)
internal fun saveSelectedSeason(context: Context, s: Int) = prefs(context).edit().putInt(KEY_SELECTED_SEASON, s).apply()

internal fun loadRankGoals(context: Context): Map<Int, Int> {
    val json = prefs(context).getString(KEY_RANK_GOALS, null) ?: return emptyMap()
    return try {
        val obj = JSONObject(json)
        val res = mutableMapOf<Int, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val s = k.toIntOrNull()
            if (s != null) res[s] = obj.getInt(k)
        }
        res
    } catch (e: Exception) { emptyMap() }
}

internal fun saveRankGoals(context: Context, goals: Map<Int, Int>) {
    val obj = JSONObject()
    goals.forEach { (s, g) -> obj.put(s.toString(), g) }
    prefs(context).edit().putString(KEY_RANK_GOALS, obj.toString()).apply()
}

internal fun buildAllSeasonsJson(allSeasons: Map<Int, List<RankEntry>>): String {
    val obj = JSONObject()
    allSeasons.forEach { (season, list) ->
        val arr = JSONArray()
        list.forEach { entry ->
            val item = JSONObject()
            item.put("rank", entry.rank)
            item.put("ts", entry.timestamp)
            val notesArr = JSONArray()
            entry.notes.forEach { notesArr.put(it) }
            item.put("notes", notesArr)
            arr.put(item)
        }
        obj.put(season.toString(), arr)
    }
    return obj.toString(4)
}

internal fun parseAllSeasonsJson(jsonStr: String): Map<Int, List<RankEntry>>? {
    return try {
        val obj = JSONObject(jsonStr)
        val result = mutableMapOf<Int, List<RankEntry>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val season = k.toIntOrNull()
            if (season != null) {
                val arr = obj.getJSONArray(k)
                val list = (0 until arr.length()).map { i ->
                    val item = arr.getJSONObject(i)
                    val notes = if (item.has("notes")) {
                        val notesArr = item.getJSONArray("notes")
                        (0 until notesArr.length()).map { notesArr.getString(it) }
                    } else {
                        emptyList()
                    }
                    RankEntry(
                        rank = item.getInt("rank"),
                        timestamp = item.getLong("ts"),
                        notes = notes
                    )
                }
                result[season] = list
            }
        }
        result
    } catch (e: Exception) {
        null
    }
}
