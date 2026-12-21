package com.example.finalsranktracker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil

// ─────────────────────────────────────────────────────────────
// Préférences
// ─────────────────────────────────────────────────────────────
internal const val KEY_NOTIF_SESSION = "notif_session"
internal const val KEY_NOTIF_SEASON = "notif_season_end"
internal const val KEY_BACKUP_TREE = "backup_tree_uri"
internal const val KEY_LAST_AUTO_BACKUP = "last_auto_backup"
private const val KEY_SEASON_REMINDER_SENT = "season_reminder_sent"   // "saison:palier"
private const val KEY_SEASON_END_REMOTE = "season_end_remote"         // "saison:yyyy-MM-dd"

private fun prefs(c: Context) = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

internal fun loadNotifSession(c: Context) = prefs(c).getBoolean(KEY_NOTIF_SESSION, false)
internal fun saveNotifSession(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_NOTIF_SESSION, v).apply()
internal fun loadNotifSeason(c: Context) = prefs(c).getBoolean(KEY_NOTIF_SEASON, false)
internal fun saveNotifSeason(c: Context, v: Boolean) = prefs(c).edit().putBoolean(KEY_NOTIF_SEASON, v).apply()
internal fun loadBackupTree(c: Context): Uri? = prefs(c).getString(KEY_BACKUP_TREE, null)?.let(Uri::parse)
internal fun saveBackupTree(c: Context, uri: Uri?) = prefs(c).edit().putString(KEY_BACKUP_TREE, uri?.toString()).apply()
internal fun loadLastAutoBackup(c: Context) = prefs(c).getLong(KEY_LAST_AUTO_BACKUP, 0L)

// ─────────────────────────────────────────────────────────────
// Sessions de jeu : matchs espacés de moins d'une heure
// ─────────────────────────────────────────────────────────────
internal const val SESSION_GAP_MS = 60 * 60 * 1000L

internal data class GameSession(
    val matches: Int, val net: Int, val gains: Int, val losses: Int,
    val start: Long, val end: Long, val endRank: Int
)

// Dernière session : le 1er relevé de la saison est le rang de départ, pas un match
internal fun lastSession(entries: List<RankEntry>): GameSession? {
    val e = entries.sortedBy { it.timestamp }
    if (e.size < 2) return null
    var s = e.lastIndex
    while (s >= 2 && e[s].timestamp - e[s - 1].timestamp <= SESSION_GAP_MS) s--
    val deltas = (s..e.lastIndex).map { e[it].rank - e[it - 1].rank }
    return GameSession(
        matches = deltas.size, net = e.last().rank - e[s - 1].rank,
        gains = deltas.count { it > 0 }, losses = deltas.count { it < 0 },
        start = e[s].timestamp, end = e.last().timestamp, endRank = e.last().rank
    )
}

internal fun signedRs(n: Int) = (if (n > 0) "+" else if (n < 0) "−" else "") + formatNum(abs(n))

// "ce soir", "hier après-midi"… selon l'heure de début de la session
internal fun sessionWhen(start: Long, now: Long, s: Strings): String {
    val cal = Calendar.getInstance().apply { timeInMillis = start }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    fun dayIndex(t: Long) = Calendar.getInstance().run {
        timeInMillis = t
        get(Calendar.YEAR) * 400 + get(Calendar.DAY_OF_YEAR)
    }
    return when (dayIndex(now) - dayIndex(start)) {
        0 -> when (hour) { in 5..11 -> s.whenMorning; in 12..17 -> s.whenAfternoon; in 18..23 -> s.whenEvening; else -> s.whenNight }
        1 -> when (hour) { in 5..11 -> s.whenYMorning; in 12..17 -> s.whenYAfternoon; in 18..23 -> s.whenYEvening; else -> s.whenNight }
        else -> s.whenEarlier
    }
}

// ─────────────────────────────────────────────────────────────
// Fin de saison
// Embark n'annonce pas toujours la date à l'avance : valeur de secours (non officielle)
// remplacée par season.json du dépôt GitHub dès qu'il existe.
// ─────────────────────────────────────────────────────────────
private val SEASON_END_FALLBACK = mapOf(12 to "2027-02-04")
private const val SEASON_JSON_URL = "https://raw.githubusercontent.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/%s/season.json"

private fun parseDay(day: String): Long? = try {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(day)?.time?.plus(TimeUnit.HOURS.toMillis(17))
} catch (e: Exception) { null }

internal fun seasonEndMillis(c: Context, season: Int): Long? {
    val remote = prefs(c).getString(KEY_SEASON_END_REMOTE, null)?.split(":")
    if (remote != null && remote.size == 2 && remote[0].toIntOrNull() == season) parseDay(remote[1])?.let { return it }
    return SEASON_END_FALLBACK[season]?.let(::parseDay)
}

internal fun daysUntilSeasonEnd(c: Context, season: Int = CURRENT_SEASON, now: Long = System.currentTimeMillis()): Int? {
    val end = seasonEndMillis(c, season) ?: return null
    val days = ceil((end - now) / 86_400_000.0).toInt()
    return if (days > 0) days else null
}

private fun refreshSeasonEnd(c: Context) {
    for (branch in listOf("main", "master")) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(SEASON_JSON_URL.format(branch)).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000
            }
            if (conn.responseCode != 200) continue
            val o = JSONObject(conn.inputStream.bufferedReader().readText())
            val season = o.optInt("season", -1)
            val end = o.optString("end", "")
            // Courbe gain/perte selon le RS pour la prédiction (mise à jour chaque saison sans nouvelle version)
            o.optJSONArray("rsCurve")?.toString()?.takeIf { RsCurve.parse(it) != null }?.let { prefs(c).edit().putString(KEY_RS_CURVE_REMOTE, it).apply() }
            if (season > 0 && parseDay(end) != null) {
                prefs(c).edit().putString(KEY_SEASON_END_REMOTE, "$season:$end").apply()
                return
            }
        } catch (e: Exception) {
        } finally { conn?.disconnect() }
    }
}

private fun checkSeasonEnd(c: Context, s: Strings, isEnglish: Boolean) {
    val days = daysUntilSeasonEnd(c) ?: return
    val threshold = listOf(1, 3, 7, 14).firstOrNull { days <= it } ?: return
    val sent = prefs(c).getString(KEY_SEASON_REMINDER_SENT, "")!!.split(":")
    if (sent.size == 2 && sent[0].toIntOrNull() == CURRENT_SEASON && (sent[1].toIntOrNull() ?: 99) <= threshold) return

    val rank = loadAllSeasons(c)[CURRENT_SEASON]?.maxByOrNull { it.timestamp }?.rank ?: return
    val saved = loadRankGoals(c)[CURRENT_SEASON]
    val goal = saved?.let { goalRs(it, CURRENT_SEASON) }?.takeIf { it > rank }
    val target = if (goal != null) goal to (goalPlaceOf(saved)?.let(s::placeGoalName) ?: getLocalizedRankName(goalTier(goal), isEnglish))
                 else RANK_TIERS.firstOrNull { it.first > rank && it.second != "Ruby" }?.let { it.first to getLocalizedRankName(it.second, isEnglish) }
    val text = if (target != null)
        s.seasonEndNotifText.format(formatNum(target.first - rank), target.second, days)
    else
        s.seasonEndNotifTextDone.format(days, getLocalizedRankName(rankNameFor(rank), isEnglish))
    if (postNotification(c, 2001, CH_REMINDERS, s.seasonEndNotifTitle.format(CURRENT_SEASON, days), text)) {
        prefs(c).edit().putString(KEY_SEASON_REMINDER_SENT, "$CURRENT_SEASON:$threshold").apply()
    }
}

// ─────────────────────────────────────────────────────────────
// Notifications
// ─────────────────────────────────────────────────────────────
private const val CH_REMINDERS = "reminders"
private const val CH_BACKUP = "backups"

internal fun canPostNotifications(c: Context) =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun ensureChannels(c: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val s = stringsFor(loadLanguage(c))
    val nm = c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CH_REMINDERS, s.remindersChannel, NotificationManager.IMPORTANCE_DEFAULT))
    nm.createNotificationChannel(NotificationChannel(CH_BACKUP, s.backupChannel, NotificationManager.IMPORTANCE_LOW))
}

private fun postNotification(c: Context, id: Int, channel: String, title: String, text: String): Boolean {
    if (!canPostNotifications(c)) return false
    ensureChannels(c)
    val open = PendingIntent.getActivity(
        c, id, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
    val n = NotificationCompat.Builder(c, channel)
        .setSmallIcon(R.drawable.ic_stat_rank)
        .setColor(0xFFF7BB2A.toInt())
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    return try { NotificationManagerCompat.from(c).notify(id, n); true } catch (e: SecurityException) { false }
}

// ─────────────────────────────────────────────────────────────
// Sauvegarde automatique (dossier choisi via le sélecteur Android)
// ─────────────────────────────────────────────────────────────
private const val BACKUP_PREFIX = "THE_FINALS_backup_"
private const val BACKUP_KEEP = 4

internal fun backupFolderName(c: Context, tree: Uri): String? = try {
    val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    c.contentResolver.query(doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} catch (e: Exception) { null }

internal fun runAutoBackup(c: Context): Boolean {
    val tree = loadBackupTree(c) ?: return false
    return try {
        val json = buildAllSeasonsJson(loadAllSeasons(c))
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
        val name = BACKUP_PREFIX + SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date()) + ".json"
        val doc = DocumentsContract.createDocument(c.contentResolver, parent, "application/json", name) ?: return false
        c.contentResolver.openOutputStream(doc, "w")?.use { it.write(json.toByteArray()) } ?: return false

        // On ne garde que les 4 dernières sauvegardes (1 mois) de l'app (les autres fichiers du dossier ne sont jamais touchés)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val ours = mutableListOf<Pair<String, String>>()
        c.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            while (it.moveToNext()) {
                val n = it.getString(1) ?: continue
                if (n.startsWith(BACKUP_PREFIX)) ours += it.getString(0) to n
            }
        }
        ours.sortedByDescending { it.second }.drop(BACKUP_KEEP).forEach {
            try { DocumentsContract.deleteDocument(c.contentResolver, DocumentsContract.buildDocumentUriUsingTree(tree, it.first)) } catch (e: Exception) {}
        }
        prefs(c).edit().putLong(KEY_LAST_AUTO_BACKUP, System.currentTimeMillis()).apply()
        true
    } catch (e: Exception) { false }
}

// ─────────────────────────────────────────────────────────────
// Tâches de fond (WorkManager)
// ─────────────────────────────────────────────────────────────
internal fun scheduleBackgroundWork(c: Context) {
    WorkManager.getInstance(c).enqueueUniquePeriodicWork(
        "daily_tasks", ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<DailyWorker>(1, TimeUnit.DAYS).build()
    )
}

// Appelé à chaque sauvegarde : relance le minuteur "fin de session" si le dernier match est récent
internal fun onSeasonsSaved(c: Context, seasons: Map<Int, List<RankEntry>>) {
    if (!loadNotifSession(c)) return
    val last = seasons[CURRENT_SEASON]?.maxOfOrNull { it.timestamp } ?: return
    if (System.currentTimeMillis() - last > SESSION_GAP_MS) return
    try {
        WorkManager.getInstance(c).enqueueUniqueWork(
            "session_recap", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SessionRecapWorker>().setInitialDelay(SESSION_GAP_MS, TimeUnit.MILLISECONDS).build()
        )
    } catch (e: Exception) {}
}

class SessionRecapWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val c = applicationContext
        initStrings(c)
        if (!loadNotifSession(c)) return@withContext Result.success()
        val isEnglish = loadLanguage(c)
        setNumberLocale(isEnglish)
        val s = stringsFor(isEnglish)
        val session = loadAllSeasons(c)[CURRENT_SEASON]?.let(::lastSession) ?: return@withContext Result.success()
        val now = System.currentTimeMillis()
        // Un match plus récent a reprogrammé un autre bilan, ou la session est trop ancienne
        if (now - session.end < SESSION_GAP_MS - TimeUnit.MINUTES.toMillis(5) || now - session.end > TimeUnit.HOURS.toMillis(8)) return@withContext Result.success()
        if (session.matches < 2) return@withContext Result.success()
        val text = s.sessionNotifText.format(
            signedRs(session.net), session.matches, sessionWhen(session.start, now, s),
            s.gains(session.gains) + " · " + s.losses(session.losses),
            getLocalizedRankName(rankNameFor(session.endRank), isEnglish)
        )
        postNotification(c, 1001, CH_REMINDERS, s.sessionNotifTitle, text)
        Result.success()
    }
}

class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val c = applicationContext
        initStrings(c)
        val isEnglish = loadLanguage(c)
        setNumberLocale(isEnglish)
        if (loadNotifSeason(c)) {
            refreshSeasonEnd(c)
            if (loadRankGoals(c)[CURRENT_SEASON].let { it == RUBY_FALLBACK || goalPlaceOf(it) != null }) refreshRubyRs(c)
            checkSeasonEnd(c, stringsFor(isEnglish), isEnglish)
        }
        if (loadBackupTree(c) != null && System.currentTimeMillis() - loadLastAutoBackup(c) >= TimeUnit.DAYS.toMillis(7) - TimeUnit.HOURS.toMillis(2)) {
            if (!runAutoBackup(c)) {
                val s = stringsFor(isEnglish)
                postNotification(c, 3001, CH_BACKUP, s.backupSection, s.backupFailed)
            }
        }
        Result.success()
    }
}
