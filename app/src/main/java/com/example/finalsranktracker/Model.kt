package com.example.finalsranktracker

import androidx.compose.ui.graphics.Color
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

internal data class Palette(
    val bg: Color, val surface: Color, val surfaceAlt: Color, val border: Color,
    val accent: Color, val accentOn: Color, val cyan: Color, val green: Color,
    val red: Color, val textPrimary: Color, val textMuted: Color,
    // Settings screen — couleurs identiques au jeu The Finals
    val settingsBg: Color, val settingsSectionLabel: Color, val settingsRow: Color
)

internal val DarkPalette = Palette(
    // Fond principal — centre #8A9FB5, bords #525B6A (assombri pour que les titres or restent lisibles, contraste ≥ 3:1) (dégradé radial appliqué dans MainActivity)
    bg = Color(0xFF525B6A),
    surface = Color(0xFF303039),           // Surface de carte sombre
    surfaceAlt = Color(0xFF484D58),        // Surface secondaire
    border = Color(0xFF6B7684),            // Bordure standard
    // Jaune doré #F7BB2A — CTA principal
    accent = Color(0xFFF7BB2A),
    accentOn = Color(0xFF000000),
    // Bleu-gris #808F9F — secondaire/highlight
    cyan = Color(0xFF808F9F),
    green = Color(0xFF4ADE80),
    red = Color(0xFFFF0033),
    textPrimary = Color(0xFFFFFFFF),
    textMuted = Color(0xFFBFC3CB),
    // Settings "Red Alert" — rouge solide #D11E3C, aucune transparence
    settingsBg = Color(0xFFD11E3C),
    settingsSectionLabel = Color(0xFFFFFFFF),   // Toujours blanc dans les settings
    settingsRow = Color(0xFF651C2B)             // Couleur des lignes de settings
)

internal val RANK_TIERS = listOf(
    0 to "Bronze 4", 2500 to "Bronze 3", 5000 to "Bronze 2", 7500 to "Bronze 1",
    10000 to "Silver 4", 12500 to "Silver 3", 15000 to "Silver 2", 17500 to "Silver 1",
    20000 to "Gold 4", 22500 to "Gold 3", 25000 to "Gold 2", 27500 to "Gold 1",
    30000 to "Platinum 4", 32500 to "Platinum 3", 35000 to "Platinum 2", 37500 to "Platinum 1",
    40000 to "Diamond 4", 42500 to "Diamond 3", 45000 to "Diamond 2", 47500 to "Diamond 1", 55000 to "Ruby"
)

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

internal fun rankNameFor(rs: Int, globalRank: Int? = null): String {
    val base = RANK_TIERS.lastOrNull { rs >= it.first }?.second ?: "Bronze 4"
    if (base == "Ruby") {
        return if (globalRank != null && globalRank <= 500) "Ruby" else "Diamond 1"
    }
    return base
}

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

internal fun rankLogoResFor(rs: Int, globalRank: Int? = null): Int = rankLogoForTier(rankNameFor(rs, globalRank))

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

// Couleurs de chaque rang, mesurées sur les logos (tons clair / moyen du métal)
internal data class RankColors(val light: Color, val base: Color) {
    val textBrush get() = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(light, base))
    val barBrush get() = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(base, light))
}

internal fun rankColorsFor(rankName: String): RankColors = when (rankName.substringBefore(" ")) {
    "Bronze" -> RankColors(Color(0xFFE3CEB7), Color(0xFFB98A68))
    "Silver" -> RankColors(Color(0xFFEEF1F3), Color(0xFFB4B7BD))
    "Gold" -> RankColors(Color(0xFFF0E3B4), Color(0xFFC9A455))
    "Platinum" -> RankColors(Color(0xFFF2F0EC), Color(0xFFB3AEA6))
    "Diamond" -> RankColors(Color(0xFFDDEFFA), Color(0xFF7FB3DA))
    "Ruby" -> RankColors(Color(0xFFF08B9C), Color(0xFFC8283F))
    else -> RankColors(Color.White, Color(0xFFBFC3CB))
}

internal fun getProgressToNextRank(rs: Int, globalRank: Int? = null): Triple<Int, Int, String>? {
    val currentName = rankNameFor(rs, globalRank)
    if (currentName == "Ruby") return null
    val idx = RANK_TIERS.indexOfLast { rs >= it.first }
    if (idx == -1 || idx + 1 >= RANK_TIERS.size) return null
    val current = RANK_TIERS[idx]
    val next = RANK_TIERS[idx + 1]

    if (next.second == "Ruby" && (globalRank == null || globalRank > 500)) return null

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
