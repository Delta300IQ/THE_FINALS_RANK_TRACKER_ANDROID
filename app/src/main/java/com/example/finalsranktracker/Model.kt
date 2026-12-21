package com.example.finalsranktracker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

internal enum class AppTab { HOME, STATS, HISTORY }
internal enum class ChartType { CANDLESTICK, STRAIGHT_LINE, CURVED_LINE }
internal enum class HistorySortMode { OLDEST_FIRST, NEWEST_FIRST, GAIN_ASC, GAIN_DESC }
internal enum class ChartPeriod { WEEK, MONTH, ALL }

// Saison en cours de THE FINALS : seule valeur à changer à chaque nouvelle saison.
// (Sert de saison par défaut et de repli si l'import ne peut pas détecter la saison.)
internal const val CURRENT_SEASON = 12

private val LEAGUE_TIERS = listOf(
    0 to "Bronze 4", 2500 to "Bronze 3", 5000 to "Bronze 2", 7500 to "Bronze 1",
    10000 to "Silver 4", 12500 to "Silver 3", 15000 to "Silver 2", 17500 to "Silver 1",
    20000 to "Gold 4", 22500 to "Gold 3", 25000 to "Gold 2", 27500 to "Gold 1",
    30000 to "Platinum 4", 32500 to "Platinum 3", 35000 to "Platinum 2", 37500 to "Platinum 1",
    40000 to "Diamond 4", 42500 to "Diamond 3", 45000 to "Diamond 2", 47500 to "Diamond 1"
)

/** Une saison future compte comme ouverte : elle peut commencer avant la mise à jour de l'app. */
internal fun isOngoing(season: Int) = season >= CURRENT_SEASON

// Ruby n'a pas de score fixe : ce sont les 500 premiers du classement. [RANK_TIERS] suit donc le RS du 500e joueur
// (refreshRubyRs), et l'ancienne valeur fixe ne sert plus que de repli tant que le classement n'a jamais été lu.
// Un score au moins égal à celui du 500e place forcément dans les 500 premiers : il suffit pour être Ruby.
internal const val RUBY_PLACES = 500
internal const val RUBY_FALLBACK = 55_000
internal var RANK_TIERS by mutableStateOf(LEAGUE_TIERS + (RUBY_FALLBACK to "Ruby"))
    private set

/** Ignoré sous Diamant I : en début de saison, le 500e joueur n'a pas encore un score de Ruby. */
internal fun setRubyRs(rs: Int) {
    if (rs <= LEAGUE_TIERS.last().first) return
    RANK_TIERS = LEAGUE_TIERS + (rs to "Ruby")
    rubyKnown = true
}

/** Faux tant que le seuil affiché n'est qu'une estimation. */
internal var rubyKnown by mutableStateOf(false)
    private set
internal val rubyRs: Int get() = RANK_TIERS.last().first

/** Scores du n°1 au 500e, du plus haut au plus bas, lus avec le seuil ; null tant que le classement n'a pas été lu. */
internal var rubyBoard by mutableStateOf<List<Int>?>(null)
    private set

internal fun useRubyBoard(board: List<Int>) {
    if (board.isNotEmpty()) rubyBoard = board
}

/** Un joueur Ruby dans le top 500 : sa place (1 à 500), les RS qui le séparent du n°1, et la jauge (0 au 500e, 1 au n°1). */
internal data class RubyStanding(val place: Int, val toTop: Int, val fraction: Float)

/**
 * La place du profil importé si elle est dans les 500 (c'est elle que montre l'accueil), sinon celle que donne le score
 * parmi les 500 premiers du classement. Null tant que le classement n'a pas été lu.
 */
internal fun rubyStanding(rs: Int, knownPlace: Int?, board: List<Int>? = rubyBoard): RubyStanding? {
    if (board.isNullOrEmpty()) return null
    val place = (knownPlace?.takeIf { it in 1..RUBY_PLACES } ?: (1 + board.count { it > rs })).coerceIn(1, RUBY_PLACES)
    return RubyStanding(place, (board.first() - rs).coerceAtLeast(0), (RUBY_PLACES - place) / (RUBY_PLACES - 1f))
}

/** Relevés du classement des 7 derniers jours : montée des places, pour les objectifs de place. */
internal var rubyTrack by mutableStateOf<List<BoardSnapshot>>(emptyList())
    private set

internal fun useRubyTrack(track: List<BoardSnapshot>) { rubyTrack = track }

/** Un objectif Ruby est enregistré avec la valeur de repli, comme dans les versions précédentes, puis suit le classement. */
internal fun goalToSave(threshold: Int) = if (threshold == rubyRs) RUBY_FALLBACK else threshold

/** Objectif de place (joueur Ruby) : enregistré en négatif parmi les objectifs de rang, -100 pour le top 100. */
internal fun placeGoalValue(place: Int) = -place
internal fun goalPlaceOf(saved: Int?) = saved?.takeIf { it < 0 }?.let { -it }

/**
 * RS visé aujourd'hui. Un objectif de place suit le score de cette place : null tant que le classement n'a pas été lu,
 * et pour une saison passée (le classement lu est celui de la saison en cours).
 */
internal fun goalRs(saved: Int, season: Int, board: List<Int>? = rubyBoard): Int? = when {
    saved < 0 -> if (isOngoing(season)) board?.getOrNull(-saved - 1) else null
    saved == RUBY_FALLBACK && isOngoing(season) -> rubyRs
    else -> saved
}
/** Rang visé. La valeur de repli reste « Ruby » même si le seuil actuel est plus haut (objectif d'une saison passée). */
internal fun goalTier(rs: Int) = if (rs == RUBY_FALLBACK) "Ruby" else RANK_TIERS.lastOrNull { rs >= it.first }?.second ?: rankNameFor(rs)

internal val DAY_LABELS_FR = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
internal val DAY_LABELS_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
internal val HOUR_BUCKETS = listOf(0..5, 6..11, 12..17, 18..23)
internal val HOUR_BUCKET_LABELS_FR = listOf("Nuit", "Matin", "Aprem", "Soir")
internal val HOUR_BUCKET_LABELS_EN = listOf("Night", "Morning", "Afternoon", "Evening")

internal val DEFAULT_TAGS_FR = listOf(
    "SoloQ", "DuoQ", "Trio", "Seed 1/2", "Seed 3/5", "Seed 6/8", "J'ai bien joué",
    "J'ai mal joué", "Bons teammates", "Mauvais teammates", "Coup de chance",
    "Pas de chance", "Niveau trop élevé", "Leaderboard Import"
)
internal val DEFAULT_TAGS_EN = listOf(
    "SoloQ", "DuoQ", "Trio", "Seed 1/2", "Seed 3/5", "Seed 6/8", "I played well",
    "I played poorly", "Good teammates", "Bad teammates", "Lucky",
    "Unlucky", "Skill level too high", "Leaderboard Import"
)

internal val TAG_GROUPS_FR = listOf(
    listOf("SoloQ", "DuoQ", "Trio"),
    listOf("Seed 1/2", "Seed 3/5", "Seed 6/8"),
    listOf("Pas de chance", "Coup de chance"),
    listOf("J'ai mal joué", "J'ai bien joué")
)

internal val TAG_GROUPS_EN = listOf(
    listOf("SoloQ", "DuoQ", "Trio"),
    listOf("Seed 1/2", "Seed 3/5", "Seed 6/8"),
    listOf("Unlucky", "Lucky"),
    listOf("I played poorly", "I played well")
)

internal val TAG_COMPARATOR = Comparator<String> { a, b ->
    val queueTags = listOf("SoloQ", "DuoQ", "Trio")
    val seedTags = listOf("Seed 1/2", "Seed 3/5", "Seed 6/8")

    val aQueue = queueTags.indexOf(a)
    val bQueue = queueTags.indexOf(b)
    if (aQueue != -1 && bQueue == -1) return@Comparator -1
    if (aQueue == -1 && bQueue != -1) return@Comparator 1
    if (aQueue != -1 && bQueue != -1) return@Comparator aQueue.compareTo(bQueue)

    val aSeed = seedTags.indexOf(a)
    val bSeed = seedTags.indexOf(b)
    if (aSeed != -1 && bSeed == -1) return@Comparator -1
    if (aSeed == -1 && bSeed != -1) return@Comparator 1
    if (aSeed != -1 && bSeed != -1) return@Comparator aSeed.compareTo(bSeed)

    a.compareTo(b, ignoreCase = true)
}

internal fun getTagGroups(isEnglish: Boolean) = if (isEnglish) TAG_GROUPS_EN else TAG_GROUPS_FR

internal fun translateTag(tag: String, toEnglish: Boolean): String {
    val idxFr = DEFAULT_TAGS_FR.indexOf(tag)
    if (idxFr != -1) return if (toEnglish) DEFAULT_TAGS_EN[idxFr] else DEFAULT_TAGS_FR[idxFr]
    val idxEn = DEFAULT_TAGS_EN.indexOf(tag)
    if (idxEn != -1) return if (toEnglish) DEFAULT_TAGS_EN[idxEn] else DEFAULT_TAGS_FR[idxEn]
    return tag
}

internal fun rankNameFor(rs: Int): String = RANK_TIERS.lastOrNull { rs >= it.first }?.second ?: "Bronze 4"

internal fun getLocalizedRankName(rawName: String, isEnglish: Boolean): String {
    if (rawName == "Ruby") return "Ruby"
    val parts = rawName.split(" ")
    if (parts.size < 2) return rawName
    val roman = when (parts[1]) {
        "4" -> "IV"
        "3" -> "III"
        "2" -> "II"
        "1" -> "I"
        else -> parts[1]
    }
    val base = if (isEnglish) {
        parts[0]
    } else {
        when (parts[0]) {
            "Bronze" -> "Bronze"
            "Silver" -> "Argent"
            "Gold" -> "Or"
            "Platinum" -> "Platine"
            "Diamond" -> "Diamant"
            else -> parts[0]
        }
    }
    return "$base $roman"
}

internal fun rankLogoResFor(rs: Int): Int = rankLogoForTier(rankNameFor(rs))

// Logo d'un palier par son nom ("Gold 2", "Ruby"…), sans condition de classement (utile pour les objectifs)
internal fun rankLogoForTier(name: String): Int {
    return when (name) {
        "Bronze 4" -> R.drawable.ic_bronze_4
        "Bronze 3" -> R.drawable.ic_bronze_3
        "Bronze 2" -> R.drawable.ic_bronze_2
        "Bronze 1" -> R.drawable.ic_bronze_1
        "Silver 4" -> R.drawable.ic_silver_4
        "Silver 3" -> R.drawable.ic_silver_3
        "Silver 2" -> R.drawable.ic_silver_2
        "Silver 1" -> R.drawable.ic_silver_1
        "Gold 4" -> R.drawable.ic_gold_4
        "Gold 3" -> R.drawable.ic_gold_3
        "Gold 2" -> R.drawable.ic_gold_2
        "Gold 1" -> R.drawable.ic_gold_1
        "Platinum 4" -> R.drawable.ic_platinum_4
        "Platinum 3" -> R.drawable.ic_platinum_3
        "Platinum 2" -> R.drawable.ic_platinum_2
        "Platinum 1" -> R.drawable.ic_platinum_1
        "Diamond 4" -> R.drawable.ic_diamond_4
        "Diamond 3" -> R.drawable.ic_diamond_3
        "Diamond 2" -> R.drawable.ic_diamond_2
        "Diamond 1" -> R.drawable.ic_diamond_1
        "Ruby" -> R.drawable.ic_ruby
        else -> R.drawable.ic_bronze_4
    }
}


/** Diamant I compris : la dernière marche mène au score du 500e joueur. */
internal fun getProgressToNextRank(rs: Int): Triple<Int, Int, String>? {
    val idx = RANK_TIERS.indexOfLast { rs >= it.first }
    if (idx == -1 || idx + 1 >= RANK_TIERS.size) return null
    val current = RANK_TIERS[idx]
    val next = RANK_TIERS[idx + 1]

    val pct = (((rs - current.first).toFloat() / (next.first - current.first)) * 100).roundToInt().coerceIn(0, 100)
    return Triple(pct, next.first - rs, next.second)
}

// Vérification de mise à jour GitHub dynamique
internal suspend fun checkGithubUpdate(): String? = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
    try {
        val currentVersion = BuildConfig.VERSION_NAME.replace("v", "")

        val url = URL("https://api.github.com/repos/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases/latest")
        conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("User-Agent", "FinalsRankTracker")
        conn.setRequestProperty("Accept", "application/vnd.github+json")

        if (conn.responseCode == 200) {
            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            val githubVersion = json.getString("tag_name").replace("v", "").trim()

            val vLocal = currentVersion.split(".").map { it.toIntOrNull() ?: 0 }
            val vGithub = githubVersion.split(".").map { it.toIntOrNull() ?: 0 }

            for (i in 0 until maxOf(vLocal.size, vGithub.size)) {
                val numLocal = vLocal.getOrElse(i) { 0 }
                val numGithub = vGithub.getOrElse(i) { 0 }
                if (numGithub > numLocal) return@withContext githubVersion
                if (numGithub < numLocal) return@withContext null
            }
        }
    } catch (e: Exception) {
        // Pas de réseau / timeout : on ignore silencieusement
    } finally {
        conn?.disconnect()
    }
    return@withContext null
}

// Always store hidden tags in English to be language-independent
internal fun normalizeTagToEn(tag: String): String = translateTag(tag, toEnglish = true)
