package com.example.finalsranktracker

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import java.io.File
import kotlin.random.Random

/**
 * Banc d'essai visuel, absent de la version publiée. Il tourne dans l'app ".debug", installée à côté de la vraie :
 * il remplit SON stockage avec des données inventées, jamais celui de l'utilisateur.
 *
 * adb shell am start -S -n com.example.finalsranktracker.debug/com.example.finalsranktracker.DemoActivity \
 *   --es scenario full --ez en false --ei widthDp 320 --ef fontScale 1.3 --ez splash false
 *
 * scenario : full, empty, few, huge, ruby, reached, tilt, extreme
 * widthDp / fontScale : simulent un autre écran sans modifier les réglages du téléphone.
 */
class DemoActivity : ComponentActivity() {
    /** L'écran simulé passe par la configuration Android : il s'applique aussi aux feuilles et aux dialogues. */
    override fun attachBaseContext(base: Context) = super.attachBaseContext(
        if (screen == NONE) base else base.createConfigurationContext(Configuration(base.resources.configuration).apply {
            val px = base.resources.displayMetrics.widthPixels
            if (screen.first > 0) { densityDpi = px * 160 / screen.first; screenWidthDp = screen.first; screenHeightDp = screenHeightDp * base.resources.displayMetrics.densityDpi / densityDpi }
            if (screen.second > 0f) fontScale = screen.second
        })
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        val wanted = intent.getIntExtra("widthDp", 0) to intent.getFloatExtra("fontScale", 0f)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (wanted != screen) { screen = wanted; recreate(); return }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        initStrings(this)
        if (!seeded) {
            seeded = true
            seedDemo(this, intent.getStringExtra("scenario") ?: "full")
            saveLanguage(this, intent.getBooleanExtra("en", false))
            saveDisableSplash(this, !intent.getBooleanExtra("splash", false))
            intent.getStringExtra("chart")?.let { saveChartType(this, ChartType.valueOf(it)) }
        }
        setContent { RankTrackerApp() }
    }

    private companion object {
        val NONE = 0 to 0f
        var screen = NONE // Écran simulé : largeur en dp, échelle de police (0 = celui du téléphone)
        var seeded = false
    }
}

private const val MIN = 60_000L
private const val HOUR = 60 * MIN
private const val DAY = 24 * HOUR

/** Suite de sessions de jeu réalistes : 1 à 6 matchs espacés de 15 à 30 min, jours de repos entre elles. */
private fun demoSeason(seed: Int, count: Int, startRs: Int, end: Long, winRate: Double, gain: Int, loss: Int): List<RankEntry> {
    val r = Random(seed)
    val times = ArrayList<Long>()
    var t = end
    while (times.size < count) {
        repeat(r.nextInt(2, 7)) { if (times.size < count) { times += t; t -= r.nextLong(15, 31) * MIN } }
        t -= r.nextLong(1, 4) * DAY / (if (count > 300) 12 else 1) + r.nextLong(-3, 4) * HOUR / (if (count > 300) 12 else 1)
    }
    times.reverse()
    val tags = listOf(listOf("DuoQ"), listOf("DuoQ", "Seed 3/5"), listOf("SoloQ", "Seed 1/2"), listOf("Trio", "Seed 6/8"), emptyList(), listOf("DuoQ", "Seed 1/2", "J'ai bien joué"), listOf("SoloQ", "Pas de chance"), listOf("Trio", "Bons teammates", "Tournoi"))
    var rs = startRs
    return times.mapIndexed { i, time ->
        if (i > 0) rs += if (r.nextDouble() < winRate) r.nextInt(gain / 3, gain * 5 / 3) else -r.nextInt(loss / 3, loss * 5 / 3)
        rs = rs.coerceAtLeast(0)
        RankEntry(rs, time, if (i == 0) emptyList() else tags[r.nextInt(tags.size)])
    }
}

private fun seedDemo(c: Context, scenario: String) {
    c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    val now = System.currentTimeMillis()
    val full = demoSeason(7, 64, 24_300, now - 12 * MIN, 0.56, 620, 560)
    val past = mapOf(
        10 to demoSeason(3, 48, 18_200, now - 190 * DAY, 0.52, 540, 480),
        11 to demoSeason(5, 86, 21_000, now - 95 * DAY, 0.53, 600, 560)
    )
    fun plus(list: List<RankEntry>, vararg deltas: Int) = deltas.fold(list.map { it.copy(timestamp = it.timestamp - deltas.size * 20 * MIN) }) { acc, d ->
        acc + RankEntry(acc.last().rank + d, acc.last().timestamp + 20 * MIN, listOf("SoloQ"))
    }
    var goal: Int? = 37_500
    var profile: PlayerProfile? = PlayerProfile("Demo#0001", 4_218, 312)
    val seasons: Map<Int, List<RankEntry>> = when (scenario) {
        "empty" -> { goal = null; profile = null; emptyMap() }
        "few" -> { goal = null; profile = null; mapOf(12 to full.takeLast(4)) }
        "huge" -> past + (12 to demoSeason(11, 1200, 12_000, now - 3 * HOUR, 0.515, 420, 400))
        "ruby" -> { profile = PlayerProfile("Demo#0001", 240, -12); goal = null; past + (12 to demoSeason(9, 90, 54_000, now - 5 * HOUR, 0.56, 400, 380)) }
        "reached" -> { goal = 20_000; past + (12 to full) }
        "tilt" -> past + (12 to plus(full, -410, -655, -380, -720))
        "extreme" -> { profile = PlayerProfile("UnPseudoVraimentTresLong#99999", 9_999, -8_421); past + (12 to plus(full, 3_499, -3_499, 3_450, 0)) }
        // "rs:42000" : la saison complète, décalée pour finir à ce score (matière de chaque ligue)
        else -> scenario.removePrefix("rs:").toIntOrNull()?.let { end ->
            goal = null
            past + (12 to full.map { it.copy(rank = (it.rank + end - full.last().rank).coerceAtLeast(0)) })
        } ?: (past + (12 to full))
    }
    File(c.filesDir, "rank_data.json").writeText(buildAllSeasonsJson(seasons))
    File(c.filesDir, "rank_data_backup.json").delete()
    saveCustomTags(c, listOf("Tournoi", "Fatigué"))
    if (profile != null) savePlayerProfile(c, profile)
    if (goal != null) saveRankGoals(c, mapOf(12 to goal))
    saveSelectedSeason(c, 12)
    saveLastGithubCheck(c, now)
}
