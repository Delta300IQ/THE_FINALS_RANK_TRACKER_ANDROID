package com.example.finalsranktracker

import android.content.Context
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class AppTab { HOME, STATS, HISTORY }
internal enum class ChartType { CANDLESTICK, STRAIGHT_LINE, CURVED_LINE }
internal enum class HistorySortMode { OLDEST_FIRST, NEWEST_FIRST, GAIN_ASC, GAIN_DESC }
internal enum class ChartPeriod { WEEK, MONTH, ALL }

// Saison en cours de THE FINALS : seule valeur à changer à chaque nouvelle saison.
// (Sert de saison par défaut et de repli si l'import ne peut pas détecter la saison.)
internal const val CURRENT_SEASON = 12

// Les données "entries_json" des toutes premières versions de l'app dataient de la saison 11.
private const val LEGACY_DATA_SEASON = 11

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

// Textes de l'app : res/values/strings.xml (anglais) et res/values-fr/strings.xml (français)
internal class Strings(r: android.content.res.Resources) {
    val eyebrow: String = r.getString(R.string.eyebrow)
    val title: String = r.getString(R.string.title)
    val statsTitle: String = r.getString(R.string.statsTitle)
    val historyTitle: String = r.getString(R.string.historyTitle)
    val currentRankLabel: String = r.getString(R.string.currentRankLabel)
    val nextRankPrefix: String = r.getString(R.string.nextRankPrefix)
    val rubyMax: String = r.getString(R.string.rubyMax)
    val best: String = r.getString(R.string.best)
    val worst: String = r.getString(R.string.worst)
    val matches: String = r.getString(R.string.matches)
    val detailedStats: String = r.getString(R.string.detailedStats)
    val avgProgress: String = r.getString(R.string.avgProgress)
    val avgGain: String = r.getString(R.string.avgGain)
    val avgLoss: String = r.getString(R.string.avgLoss)
    val biggestGain: String = r.getString(R.string.biggestGain)
    val biggestLoss: String = r.getString(R.string.biggestLoss)
    val emptyState: String = r.getString(R.string.emptyState)
    val emptyStats: String = r.getString(R.string.emptyStats)
    val emptyHistory: String = r.getString(R.string.emptyHistory)
    val emptyDashboardInfo: String = r.getString(R.string.emptyDashboardInfo)
    val noDataPeriod: String = r.getString(R.string.noDataPeriod)
    val zoomOut: String = r.getString(R.string.zoomOut)
    val zoomIn: String = r.getString(R.string.zoomIn)
    val periodWeek: String = r.getString(R.string.periodWeek)
    val periodMonth: String = r.getString(R.string.periodMonth)
    val periodAll: String = r.getString(R.string.periodAll)
    val vsPrevious: String = r.getString(R.string.vsPrevious)
    val vsLowest: String = r.getString(R.string.vsLowest)
    val vsHighest: String = r.getString(R.string.vsHighest)
    val recordedAt: String = r.getString(R.string.recordedAt)
    val startingRankPlaceholder: String = r.getString(R.string.startingRankPlaceholder)
    val newRankPlaceholder: String = r.getString(R.string.newRankPlaceholder)
    val startButton: String = r.getString(R.string.startButton)
    val saveButton: String = r.getString(R.string.saveButton)
    val undoLast: String = r.getString(R.string.undoLast)
    val historyShow: String = r.getString(R.string.historyShow)
    val historyHide: String = r.getString(R.string.historyHide)
    val deleteConfirm: String = r.getString(R.string.deleteConfirm)
    val confirmWord: String = r.getString(R.string.confirmWord)
    val cancelWord: String = r.getString(R.string.cancelWord)
    val resetAll: String = r.getString(R.string.resetAll)
    val confirmResetAll: String = r.getString(R.string.confirmResetAll)
    val season: String = r.getString(R.string.season)
    val darkModeLabel: String = r.getString(R.string.darkModeLabel)
    val lightModeLabel: String = r.getString(R.string.lightModeLabel)
    val exportButton: String = r.getString(R.string.exportButton)
    val exportedToClipboard: String = r.getString(R.string.exportedToClipboard)
    val importButton: String = r.getString(R.string.importButton)
    val importConfirmQuestion: String = r.getString(R.string.importConfirmQuestion)
    val importFoundPrefix: String = r.getString(R.string.importFoundPrefix)
    val importSeasonsWord: String = r.getString(R.string.importSeasonsWord)
    val importMatchesWord: String = r.getString(R.string.importMatchesWord)
    val importErrorMsg: String = r.getString(R.string.importErrorMsg)
    val importSuccessMsg: String = r.getString(R.string.importSuccessMsg)
    val footer: String = r.getString(R.string.footer)
    val rsRemaining: String = r.getString(R.string.rsRemaining)
    val selectTags: String = r.getString(R.string.selectTags)
    val avgStatsByTag: String = r.getString(R.string.avgStatsByTag)
    val exportJsonButton: String = r.getString(R.string.exportJsonButton)
    val importJsonButton: String = r.getString(R.string.importJsonButton)
    val exportedToJson: String = r.getString(R.string.exportedToJson)
    val importJsonErrorMsg: String = r.getString(R.string.importJsonErrorMsg)
    val winStreakLabel: String = r.getString(R.string.winStreakLabel)
    val undoConfirmMsg: String = r.getString(R.string.undoConfirmMsg)
    val top10kLabel: String = r.getString(R.string.top10kLabel)
    val bestWinStreakLabel: String = r.getString(R.string.bestWinStreakLabel)
    val bestLoseStreakLabel: String = r.getString(R.string.bestLoseStreakLabel)
    val winRateLabel: String = r.getString(R.string.winRateLabel)
    val patchNotesLabel: String = r.getString(R.string.patchNotesLabel)
    val invalidScoreMsg: String = r.getString(R.string.invalidScoreMsg)
    val typoDetectedMsg: String = r.getString(R.string.typoDetectedMsg)
    val rankSavedMsg: String = r.getString(R.string.rankSavedMsg)
    val progressTodayLabel: String = r.getString(R.string.progressTodayLabel)
    val progressWeekLabel: String = r.getString(R.string.progressWeekLabel)
    val progressMonthLabel: String = r.getString(R.string.progressMonthLabel)
    val progressSeasonLabel: String = r.getString(R.string.progressSeasonLabel)
    val rankGoalTitle: String = r.getString(R.string.rankGoalTitle)
    val rankGoalPlaceholder: String = r.getString(R.string.rankGoalPlaceholder)
    val rankGoalSet: String = r.getString(R.string.rankGoalSet)
    val rankGoalReached: String = r.getString(R.string.rankGoalReached)
    val rankGoalNotEnoughData: String = r.getString(R.string.rankGoalNotEnoughData)
    val rankGoalEstimatePrefix: String = r.getString(R.string.rankGoalEstimatePrefix)
    val rankGoalEstimateSuffix: String = r.getString(R.string.rankGoalEstimateSuffix)
    val sortLabel: String = r.getString(R.string.sortLabel)
    val filterLabel: String = r.getString(R.string.filterLabel)
    val sortOldestFirst: String = r.getString(R.string.sortOldestFirst)
    val sortNewestFirst: String = r.getString(R.string.sortNewestFirst)
    val sortGainAsc: String = r.getString(R.string.sortGainAsc)
    val sortGainDesc: String = r.getString(R.string.sortGainDesc)
    val filterAll: String = r.getString(R.string.filterAll)
    val noMatchForFilter: String = r.getString(R.string.noMatchForFilter)
    val rankGoalAlreadyMax: String = r.getString(R.string.rankGoalAlreadyMax)
    val previousSeasonDesc: String = r.getString(R.string.previousSeasonDesc)
    val nextSeasonDesc: String = r.getString(R.string.nextSeasonDesc)
    val closeDesc: String = r.getString(R.string.closeDesc)
    val editDesc: String = r.getString(R.string.editDesc)
    val removeDesc: String = r.getString(R.string.removeDesc)
    val compareSeasonsLabel: String = r.getString(R.string.compareSeasonsLabel)
    val compareSeasonsPrompt: String = r.getString(R.string.compareSeasonsPrompt)
    val compareSeasonsNoOthers: String = r.getString(R.string.compareSeasonsNoOthers)
    val performanceByTimeTitle: String = r.getString(R.string.performanceByTimeTitle)
    val dayOfWeekLabel: String = r.getString(R.string.dayOfWeekLabel)
    val timeOfDayLabel: String = r.getString(R.string.timeOfDayLabel)
    val exportReminderMessage: String = r.getString(R.string.exportReminderMessage)
    val exportReminderDismiss: String = r.getString(R.string.exportReminderDismiss)
    val addTagTitle: String = r.getString(R.string.addTagTitle)
    val addTagPlaceholder: String = r.getString(R.string.addTagPlaceholder)
    val addWord: String = r.getString(R.string.addWord)
    val deleteTagTitle: String = r.getString(R.string.deleteTagTitle)
    val deleteTagDesc: String = r.getString(R.string.deleteTagDesc)
    val showHiddenTags: String = r.getString(R.string.showHiddenTags)
    val hideHiddenTags: String = r.getString(R.string.hideHiddenTags)
    val hideWord: String = r.getString(R.string.hideWord)
    val showWord: String = r.getString(R.string.showWord)
    val tabHome: String = r.getString(R.string.tabHome)
    val tabStats: String = r.getString(R.string.tabStats)
    val tabHistory: String = r.getString(R.string.tabHistory)
    val recentMatches: String = r.getString(R.string.recentMatches)
    val addMatchTitle: String = r.getString(R.string.addMatchTitle)
    val showAllMatches: String = r.getString(R.string.showAllMatches)
    val showLessMatches: String = r.getString(R.string.showLessMatches)
    val importWebButton: String = r.getString(R.string.importWebButton)
    val importWebTitle1: String = r.getString(R.string.importWebTitle1)
    val importWebTitle2: String = r.getString(R.string.importWebTitle2)
    val importWebDesc: String = r.getString(R.string.importWebDesc)
    val importWebPlaceholder: String = r.getString(R.string.importWebPlaceholder)
    val importWebLoading: String = r.getString(R.string.importWebLoading)
    val importWebNotFound: String = r.getString(R.string.importWebNotFound)
    val importWebConfirm: String = r.getString(R.string.importWebConfirm)
    val searchWord: String = r.getString(R.string.searchWord)
    val clipboardMenu: String = r.getString(R.string.clipboardMenu)
    val jsonFileMenu: String = r.getString(R.string.jsonFileMenu)
    val settingsTitle: String = r.getString(R.string.settingsTitle)
    val appearanceLabel: String = r.getString(R.string.appearanceLabel)
    val languageLabel: String = r.getString(R.string.languageLabel)
    val disableSplashLabel: String = r.getString(R.string.disableSplashLabel)
    val autoUpdateLabel: String = r.getString(R.string.autoUpdateLabel)
    val chartTypeLabel: String = r.getString(R.string.chartTypeLabel)
    val chartCandle: String = r.getString(R.string.chartCandle)
    val chartLine: String = r.getString(R.string.chartLine)
    val chartCurve: String = r.getString(R.string.chartCurve)
    val updateAvailableTitle: String = r.getString(R.string.updateAvailableTitle)
    val updateAvailableDesc: String = r.getString(R.string.updateAvailableDesc)
    val btnUpdate: String = r.getString(R.string.btnUpdate)
    val btnLater: String = r.getString(R.string.btnLater)
    val emptyHomeImportBtn: String = r.getString(R.string.emptyHomeImportBtn)
    val topWorldPrefix: String = r.getString(R.string.topWorldPrefix)
    val compTableRank: String = r.getString(R.string.compTableRank)
    val compTableWinrate: String = r.getString(R.string.compTableWinrate)
    val compTableAvgMatch: String = r.getString(R.string.compTableAvgMatch)
    val compTableGainLoss: String = r.getString(R.string.compTableGainLoss)
    val compTableStreaks: String = r.getString(R.string.compTableStreaks)
    val compTableCount: String = r.getString(R.string.compTableCount)
    val autoUpdateBtnDialog: String = r.getString(R.string.autoUpdateBtnDialog)
    val disclaimerTitle: String = r.getString(R.string.disclaimerTitle)
    val disclaimerDesc: String = r.getString(R.string.disclaimerDesc)
    val disclaimerBtn: String = r.getString(R.string.disclaimerBtn)
    val back: String = r.getString(R.string.back)
    val profile: String = r.getString(R.string.profile)
    val playerName: String = r.getString(R.string.playerName)
    val notSet: String = r.getString(R.string.notSet)
    val display: String = r.getString(R.string.display)
    val autoUpdate: String = r.getString(R.string.autoUpdate)
    val checking: String = r.getString(R.string.checking)
    val appIsUpTo: String = r.getString(R.string.appIsUpTo)
    val checkForUpdates: String = r.getString(R.string.checkForUpdates)
    val previousSeason: String = r.getString(R.string.previousSeason)
    val live: String = r.getString(R.string.live)
    val nextSeason: String = r.getString(R.string.nextSeason)
    val syncFromLeaderboardTop: String = r.getString(R.string.syncFromLeaderboardTop)
    val orEnterYourScore: String = r.getString(R.string.orEnterYourScore)
    val lastSaved: String = r.getString(R.string.lastSaved)
    val mmDdYyyyHh: String = r.getString(R.string.mmDdYyyyHh)
    val theFinalsRankTracker: String = r.getString(R.string.theFinalsRankTracker)
    val exportedOn: String = r.getString(R.string.exportedOn)
    val season2: String = r.getString(R.string.season2)
    val noDataN: String = r.getString(R.string.noDataN)
    val editMatch: String = r.getString(R.string.editMatch)
    val close: String = r.getString(R.string.close)
    val details: String = r.getString(R.string.details)
    val start: String = r.getString(R.string.start)
    val deleteMatch: String = r.getString(R.string.deleteMatch)
    val byDate: String = r.getString(R.string.byDate)
    val allTime: String = r.getString(R.string.allTime)
    val today: String = r.getString(R.string.today)
    val thisWeek: String = r.getString(R.string.thisWeek)
    val thisMonth: String = r.getString(R.string.thisMonth)
    val custom: String = r.getString(R.string.custom)
    val byTag: String = r.getString(R.string.byTag)
    val yourData: String = r.getString(R.string.yourData)
    val player: String = r.getString(R.string.player)
    val selectDates: String = r.getString(R.string.selectDates)
    val noMatchThisSeason: String = r.getString(R.string.noMatchThisSeason)
    val addYourCurrentRank: String = r.getString(R.string.addYourCurrentRank)
    val tiltWarning: String = r.getString(R.string.tiltWarning)
    val lossesInARow: String = r.getString(R.string.lossesInARow)
    val pickATargetRank: String = r.getString(R.string.pickATargetRank)
    val today2: String = r.getString(R.string.today2)
    val matchesToGo: String = r.getString(R.string.matchesToGo)
    val changeGoal: String = r.getString(R.string.changeGoal)
    val removeGoal: String = r.getString(R.string.removeGoal)
    val last10Matches: String = r.getString(R.string.last10Matches)
    val playOneMoreMatch: String = r.getString(R.string.playOneMoreMatch)
    val lastMatch: String = r.getString(R.string.lastMatch)
    val winStreak: String = r.getString(R.string.winStreak)
    val chooseVisibleTags: String = r.getString(R.string.chooseVisibleTags)
    val activity: String = r.getString(R.string.activity)
    val eeeeMmmmDdYyyy: String = r.getString(R.string.eeeeMmmmDdYyyy)
    val matches2: String = r.getString(R.string.matches2)
    val progress: String = r.getString(R.string.progress)
    val none: String = r.getString(R.string.none)
    val seasonWrapped: String = r.getString(R.string.seasonWrapped)
    val player2: String = r.getString(R.string.player2)
    val matches3: String = r.getString(R.string.matches3)
    val progress2: String = r.getString(R.string.progress2)
    val bestStreak: String = r.getString(R.string.bestStreak)
    val topTag: String = r.getString(R.string.topTag)
    val sessionLive: String = r.getString(R.string.sessionLive)
    val sessionLast: String = r.getString(R.string.sessionLast)
    val sessionMatches: String = r.getString(R.string.sessionMatches)
    val sessionRecord: String = r.getString(R.string.sessionRecord)
    val sessionNotifTitle: String = r.getString(R.string.sessionNotifTitle)
    val sessionNotifText: String = r.getString(R.string.sessionNotifText)
    val whenMorning: String = r.getString(R.string.whenMorning)
    val whenAfternoon: String = r.getString(R.string.whenAfternoon)
    val whenEvening: String = r.getString(R.string.whenEvening)
    val whenNight: String = r.getString(R.string.whenNight)
    val whenYMorning: String = r.getString(R.string.whenYMorning)
    val whenYAfternoon: String = r.getString(R.string.whenYAfternoon)
    val whenYEvening: String = r.getString(R.string.whenYEvening)
    val whenEarlier: String = r.getString(R.string.whenEarlier)
    val seasonEndNotifTitle: String = r.getString(R.string.seasonEndNotifTitle)
    val seasonEndNotifText: String = r.getString(R.string.seasonEndNotifText)
    val seasonEndNotifTextDone: String = r.getString(R.string.seasonEndNotifTextDone)
    val seasonEndsIn: String = r.getString(R.string.seasonEndsIn)
    val notifSection: String = r.getString(R.string.notifSection)
    val notifSessionLabel: String = r.getString(R.string.notifSessionLabel)
    val notifSessionDesc: String = r.getString(R.string.notifSessionDesc)
    val notifSeasonLabel: String = r.getString(R.string.notifSeasonLabel)
    val notifSeasonDesc: String = r.getString(R.string.notifSeasonDesc)
    val notifDenied: String = r.getString(R.string.notifDenied)
    val backupSection: String = r.getString(R.string.backupSection)
    val backupLabel: String = r.getString(R.string.backupLabel)
    val backupChooseFolder: String = r.getString(R.string.backupChooseFolder)
    val backupFolder: String = r.getString(R.string.backupFolder)
    val backupLast: String = r.getString(R.string.backupLast)
    val backupNever: String = r.getString(R.string.backupNever)
    val backupNow: String = r.getString(R.string.backupNow)
    val backupDone: String = r.getString(R.string.backupDone)
    val backupFailed: String = r.getString(R.string.backupFailed)
    val backupChannel: String = r.getString(R.string.backupChannel)
    val remindersChannel: String = r.getString(R.string.remindersChannel)
    val sessionOneMatch: String = r.getString(R.string.sessionOneMatch)
    val patchCardTitle: String = r.getString(R.string.patchCardTitle)
    val patchEnglishOnly: String = r.getString(R.string.patchEnglishOnly)
    val patchReadFull: String = r.getString(R.string.patchReadFull)
    val patchNoHighlights: String = r.getString(R.string.patchNoHighlights)
    val newsTitle: String = r.getString(R.string.newsTitle)
    val newsPrevious: String = r.getString(R.string.newsPrevious)
    val newsLoadMore: String = r.getString(R.string.newsLoadMore)
    val newsError: String = r.getString(R.string.newsError)
    val newsNoSummary: String = r.getString(R.string.newsNoSummary)
    val newsSeeAll: String = r.getString(R.string.newsSeeAll)
    val newsCardLatest: String = r.getString(R.string.newsCardLatest)
    val newsRefreshFailed: String = r.getString(R.string.newsRefreshFailed)
    val newsUpToDate: String = r.getString(R.string.newsUpToDate)
    val newsNew: String = r.getString(R.string.newsNew)
    val compTableFinal: String = r.getString(R.string.compTableFinal)
    val compTableNet: String = r.getString(R.string.compTableNet)
    val compXAxis: String = r.getString(R.string.compXAxis)
}

private var stringsEn: Strings? = null
private var stringsFr: Strings? = null

// À appeler avant tout accès aux textes (Activity, Worker, Receiver)
internal fun initStrings(context: Context) {
    if (stringsEn != null) return
    val app = context.applicationContext
    fun res(locale: java.util.Locale): android.content.res.Resources {
        val cfg = android.content.res.Configuration(app.resources.configuration)
        cfg.setLocale(locale)
        return app.createConfigurationContext(cfg).resources
    }
    stringsEn = Strings(res(java.util.Locale.ENGLISH))
    stringsFr = Strings(res(java.util.Locale.FRENCH))
}

internal fun stringsFor(isEnglish: Boolean): Strings =
    (if (isEnglish) stringsEn else stringsFr) ?: error("initStrings() non appelé")

internal val FR: Strings get() = stringsFor(false)
internal val EN: Strings get() = stringsFor(true)


@Keep internal data class RankEntry(val rank: Int, val timestamp: Long, val notes: List<String> = emptyList())
@Keep internal data class ChartPoint(val absoluteIndex: Int, val rank: Int, val timestamp: Long)
@Keep internal data class PlayerProfile(val name: String, val globalRank: Int?, val rankChange: Int?)
@Keep internal data class ParsedDavG25Data(
    val success: Boolean, val error: String?, val name: String?,
    val globalRank: Int?, val rankChange: Int?, val seasons: Map<Int, List<RankEntry>>,
    // Saisons passées pour lesquelles on n'a que le score final (1 seul point, pas d'historique)
    val finalOnlySeasons: Set<Int> = emptySet()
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

internal fun longestStreak(deltas: List<Int>, predicate: (Int) -> Boolean): Int {
    var max = 0
    var curr = 0
    deltas.forEach {
        if (predicate(it)) {
            curr++
            max = maxOf(max, curr)
        } else {
            curr = 0
        }
    }
    return max
}

internal fun getRankDifficultyMultiplier(rank: Int): Double {
    return when {
        rank >= 50000 -> 0.15
        rank >= 47500 -> 0.30
        rank >= 45000 -> 0.40
        rank >= 42500 -> 0.50
        rank >= 40000 -> 0.60
        rank >= 37500 -> 0.70
        rank >= 35000 -> 0.75
        rank >= 32500 -> 0.80
        rank >= 30000 -> 0.90
        rank >= 20000 -> 1.00
        else -> 1.20
    }
}

internal fun estimateProgressRate(entries: List<RankEntry>, maxWindow: Int = 10): Double? {
    if (entries.size < 2) return null
    val w = entries.takeLast(maxWindow)
    val n = w.size
    val xm = (n - 1) / 2.0
    val ym = w.map { it.rank.toDouble() }.average()
    var num = 0.0
    var den = 0.0
    w.forEachIndexed { i, e ->
        val dx = i - xm
        num += dx * (e.rank - ym)
        den += dx * dx
    }
    return if (den != 0.0) num / den else null
}

internal fun estimateMatchesToGoal(entries: List<RankEntry>, currentRank: Int, goalValue: Int): Int? {
    if (entries.size < 2) return null
    val recentEntries = entries.takeLast(20)
    if (recentEntries.size < 2) return null

    val deltas = recentEntries.map { it.rank }.zipWithNext { a, b -> b - a }
    val gains = deltas.filter { it > 0 }
    val losses = deltas.filter { it < 0 }
    if (gains.isEmpty()) return null

    val avgGain = gains.average()
    val avgLoss = if (losses.isNotEmpty()) losses.average() else 0.0
    val realWinRate = gains.size.toDouble() / deltas.size
    val optimisticWinRate = minOf(0.95, realWinRate + 0.04)
    val lossRate = 1.0 - optimisticWinRate
    val momentum = estimateProgressRate(recentEntries, 10) ?: 0.0

    var expectedRsAtCurrentRank = (optimisticWinRate * avgGain) + (lossRate * avgLoss)
    if (momentum > 0) {
        expectedRsAtCurrentRank = (expectedRsAtCurrentRank * 0.6) + (momentum * 0.4)
    }
    if (expectedRsAtCurrentRank <= 1.0) {
        expectedRsAtCurrentRank = maxOf(avgGain * 0.15, 8.0)
    }

    val currentMultiplier = getRankDifficultyMultiplier(currentRank)
    val baseRawExpectedRs = expectedRsAtCurrentRank / currentMultiplier

    var currentSimulatedRank = currentRank.toDouble()
    var matches = 0
    val safeMaxMatches = 3000

    while (currentSimulatedRank < goalValue && matches < safeMaxMatches) {
        val multiplier = getRankDifficultyMultiplier(currentSimulatedRank.toInt())
        val gainForThisMatch = baseRawExpectedRs * multiplier
        if (gainForThisMatch <= 0.1) return null
        currentSimulatedRank += gainForThisMatch
        matches++
    }
    return if (matches >= safeMaxMatches) null else matches
}

internal fun calculateStatsByTag(entries: List<RankEntry>, isEnglish: Boolean): Map<String, Pair<Double?, Double?>> {
    if (entries.size < 2) return emptyMap()
    val gains = mutableMapOf<String, MutableList<Int>>()
    val losses = mutableMapOf<String, MutableList<Int>>()

    for (i in 1 until entries.size) {
        val delta = entries[i].rank - entries[i - 1].rank
        entries[i].notes.forEach { raw ->
            val tag = translateTag(raw, isEnglish)
            if (delta > 0) {
                gains.getOrPut(tag) { mutableListOf() }.add(delta)
            } else if (delta < 0) {
                losses.getOrPut(tag) { mutableListOf() }.add(abs(delta))
            }
        }
    }
    val allKeys = (gains.keys + losses.keys).toSet()
    return allKeys.associateWith { key ->
        Pair(gains[key]?.average(), losses[key]?.average()?.let { -it })
    }
}

internal fun countMatchesByTag(entries: List<RankEntry>, isEnglish: Boolean): Map<String, Int> {
    val map = mutableMapOf<String, Int>()
    entries.forEach { e ->
        e.notes.forEach { raw ->
            val tag = translateTag(raw, isEnglish)
            map[tag] = (map[tag] ?: 0) + 1
        }
    }
    return map
}

internal fun averageDeltaByDayOfWeek(entries: List<RankEntry>): List<Double?> {
    val sums = DoubleArray(7)
    val counts = IntArray(7)
    for (i in 1 until entries.size) {
        val delta = (entries[i].rank - entries[i - 1].rank).toDouble()
        val dayOfWeek = java.util.Calendar.getInstance().apply { timeInMillis = entries[i].timestamp }.get(java.util.Calendar.DAY_OF_WEEK)
        val day = (dayOfWeek + 5) % 7
        sums[day] += delta
        counts[day] += 1
    }
    return (0..6).map { if (counts[it] > 0) sums[it] / counts[it] else null }
}

internal fun averageDeltaByHourBucket(entries: List<RankEntry>): List<Double?> {
    val sums = DoubleArray(HOUR_BUCKETS.size)
    val counts = IntArray(HOUR_BUCKETS.size)
    for (i in 1 until entries.size) {
        val delta = (entries[i].rank - entries[i - 1].rank).toDouble()
        val hr = java.util.Calendar.getInstance().apply { timeInMillis = entries[i].timestamp }.get(java.util.Calendar.HOUR_OF_DAY)
        val b = HOUR_BUCKETS.indexOfFirst { hr in it }
        if (b >= 0) {
            sums[b] += delta
            counts[b] += 1
        }
    }
    return HOUR_BUCKETS.indices.map { if (counts[it] > 0) sums[it] / counts[it] else null }
}

internal fun getProgressForPeriod(entries: List<RankEntry>, startMs: Long): Int? {
    if (entries.isEmpty()) return null
    val pe = entries.filter { it.timestamp >= startMs }
    if (pe.isEmpty()) return null
    val start = entries.lastOrNull { it.timestamp < startMs }?.rank ?: pe.first().rank
    return pe.last().rank - start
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

// Préférences
internal const val PREFS_NAME = "finals_rank_tracker"
internal const val KEY_SEASONS = "seasons_json_v2"
internal const val KEY_SEASONS_BACKUP = "seasons_json_backup"
internal const val KEY_ENTRIES_LEGACY = "entries_json"
internal const val KEY_DARK_MODE = "dark_mode"
internal const val KEY_LANGUAGE = "is_english"
internal const val KEY_SELECTED_SEASON = "selected_season"
internal const val KEY_RANK_GOALS = "rank_goals_v1"
internal const val KEY_CUSTOM_TAGS = "custom_tags"
internal const val KEY_HIDDEN_STATS_TAGS = "hidden_stats_tags"
internal const val KEY_LAST_EXPORT_TIMESTAMP = "last_export_timestamp"
internal const val KEY_EXPORT_REMINDER_DISMISS_TIMESTAMP = "export_reminder_dismiss_timestamp"
internal const val KEY_PLAYER_PROFILE = "player_profile_v2"
internal const val KEY_DISABLE_SPLASH = "disable_splash"
internal const val KEY_AUTO_UPDATE = "auto_update_startup"
internal const val KEY_CHART_TYPE = "chart_type"
internal const val KEY_LAST_GITHUB_CHECK = "last_github_check"
internal const val KEY_SNOOZE_GITHUB = "snooze_github"

internal fun loadPlayerProfile(context: Context): PlayerProfile? {
    val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_PLAYER_PROFILE, null) ?: return null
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
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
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

internal fun loadDisableSplash(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_DISABLE_SPLASH, false)
internal fun saveDisableSplash(context: Context, b: Boolean) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_DISABLE_SPLASH, b).apply()
internal fun loadAutoUpdate(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_UPDATE, false)
internal fun saveAutoUpdate(context: Context, b: Boolean) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_UPDATE, b).apply()
internal fun loadChartType(context: Context): ChartType {
    val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_CHART_TYPE, ChartType.CANDLESTICK.name)
    return ChartType.valueOf(name!!)
}
internal fun saveChartType(context: Context, t: ChartType) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_CHART_TYPE, t.name).apply()
internal fun loadLastGithubCheck(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_LAST_GITHUB_CHECK, 0L)
internal fun saveLastGithubCheck(context: Context, t: Long) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putLong(KEY_LAST_GITHUB_CHECK, t).apply()
internal fun loadSnoozeGithub(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_SNOOZE_GITHUB, 0L)
internal fun saveSnoozeGithub(context: Context, t: Long) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putLong(KEY_SNOOZE_GITHUB, t).apply()
internal fun loadLastExportTimestamp(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_LAST_EXPORT_TIMESTAMP, 0L)
internal fun saveLastExportTimestamp(context: Context, ts: Long) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putLong(KEY_LAST_EXPORT_TIMESTAMP, ts).apply()

internal fun loadCustomTags(context: Context): List<String> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val json = prefs.getString(KEY_CUSTOM_TAGS, "[]")
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }
    } catch (e: Exception) { emptyList() }
}

internal fun saveCustomTags(context: Context, tags: List<String>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val arr = JSONArray()
    tags.forEach { arr.put(it) }
    prefs.edit().putString(KEY_CUSTOM_TAGS, arr.toString()).apply()
}

// Always store hidden tags in English to be language-independent
internal fun normalizeTagToEn(tag: String): String = translateTag(tag, toEnglish = true)

internal fun loadHiddenStatsTags(context: Context): Set<String> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getStringSet(KEY_HIDDEN_STATS_TAGS, emptySet()) ?: emptySet()
    // Migrate any FR tags stored previously to EN
    return raw.map { normalizeTagToEn(it) }.toSet()
}

internal fun saveHiddenStatsTags(context: Context, tags: Set<String>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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

    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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

internal fun saveAllSeasons(context: Context, seasons: Map<Int, List<RankEntry>>) {
    writeAllSeasons(context, seasons)
    onSeasonsSaved(context, seasons)
}

private fun writeAllSeasons(context: Context, seasons: Map<Int, List<RankEntry>>) {
    val jsonStr = buildAllSeasonsJson(seasons)
    if (parseAllSeasonsJson(jsonStr) == null) return

    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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

internal fun loadDarkMode(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_DARK_MODE, true)
internal fun saveDarkMode(context: Context, isDark: Boolean) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK_MODE, isDark).apply()
internal fun loadLanguage(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_LANGUAGE, java.util.Locale.getDefault().language != "fr")
internal fun saveLanguage(context: Context, isEnglish: Boolean) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_LANGUAGE, isEnglish).apply()
internal fun loadSelectedSeason(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_SELECTED_SEASON, CURRENT_SEASON)
internal fun saveSelectedSeason(context: Context, s: Int) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putInt(KEY_SELECTED_SEASON, s).apply()

internal fun loadRankGoals(context: Context): Map<Int, Int> {
    val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_RANK_GOALS, null) ?: return emptyMap()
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
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY_RANK_GOALS, obj.toString()).apply()
}

// Format des nombres selon la langue choisie dans l'app (mis à jour par setNumberLocale)
private val numberFormatFr: NumberFormat = NumberFormat.getNumberInstance(Locale.FRANCE)
private val numberFormatEn: NumberFormat = NumberFormat.getNumberInstance(Locale.US)
@Volatile private var useEnglishNumbers = false

internal fun setNumberLocale(isEnglish: Boolean) { useEnglishNumbers = isEnglish }

internal fun formatNum(n: Int?): String {
    if (n == null) return "—"
    val fmt = if (useEnglishNumbers) numberFormatEn else numberFormatFr
    return synchronized(fmt) { fmt.format(n.toLong()) }
}

internal fun formatSigned(n: Int?): String {
    if (n == null) return "—"
    return (if (n >= 0) "+" else "") + formatNum(n)
}

internal fun formatDateTime(timestamp: Long, isEnglish: Boolean): String {
    val pattern = stringsFor(isEnglish).mmDdYyyyHh
    val locale = if (isEnglish) Locale.US else Locale.FRANCE
    val sdf = SimpleDateFormat(pattern, locale)
    return sdf.format(Date(timestamp))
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

internal fun buildExportText(allSeasons: Map<Int, List<RankEntry>>, isEnglish: Boolean): String {
    val sb = StringBuilder()
    sb.append(stringsFor(isEnglish).theFinalsRankTracker)
    sb.append(stringsFor(isEnglish).exportedOn)
    sb.append(formatDateTime(System.currentTimeMillis(), isEnglish))
    sb.append("\n\n")
    allSeasons.toSortedMap().forEach { (season, list) ->
        sb.append("=== ")
        sb.append(stringsFor(isEnglish).season2)
        sb.append(season)
        sb.append(" ===\n")
        if (list.isEmpty()) {
            sb.append(stringsFor(isEnglish).noDataN)
        } else {
            list.forEachIndexed { idx, entry ->
                val delta = if (idx > 0) entry.rank - list[idx - 1].rank else null
                val deltaStr = if (delta != null) " [" + (if (delta >= 0) "+" else "") + delta + "]" else ""
                val translatedTags = entry.notes.map { translateTag(it, isEnglish) }
                val notesStr = if (translatedTags.isNotEmpty()) " {" + translatedTags.joinToString(",") + "}" else ""
                sb.append("Match ")
                sb.append(idx + 1)
                sb.append(" - ")
                sb.append(formatDateTime(entry.timestamp, isEnglish))
                sb.append(" - ")
                sb.append(entry.rank)
                sb.append(" RS")
                sb.append(deltaStr)
                sb.append(notesStr)
                sb.append("\n")
            }
        }
        sb.append("\n")
    }
    return sb.toString()
}

internal val SEASON_HEADER_REGEX = Regex("""===\s*(?:Saison|Season)\s+(\d+)\s*===""")
internal val MATCH_LINE_REGEX = Regex("""Match\s+\d+\s*-\s*(.+?)\s*-\s*(\d+)\s*RS(?:\s*\[[+-]?\d+\])?(?:\s*\{(.*?)\})?""")

internal fun parseImportDateTime(text: String): Long? {
    val candidates = listOf(
        "dd/MM/yyyy HH:mm" to Locale.FRANCE,
        "MM/dd/yyyy hh:mm a" to Locale.US
    )
    for ((pattern, locale) in candidates) {
        try {
            val sdf = SimpleDateFormat(pattern, locale)
            sdf.isLenient = false
            val date = sdf.parse(text.trim())
            if (date != null) return date.time
        } catch (e: Exception) { }
    }
    return null
}

internal fun parseImportText(text: String): Map<Int, List<RankEntry>>? {
    val result = mutableMapOf<Int, MutableList<RankEntry>>()
    var currentSeason: Int? = null
    var foundAny = false

    text.lines().forEach { rawLine ->
        val line = rawLine.trim()
        val seasonMatch = SEASON_HEADER_REGEX.find(line)
        if (seasonMatch != null) {
            val season = seasonMatch.groupValues[1].toIntOrNull()
            if (season != null) {
                currentSeason = season
                if (!result.containsKey(season)) {
                    result[season] = mutableListOf()
                }
            }
            return@forEach
        }

        val activeSeason = currentSeason
        if (activeSeason != null) {
            val matchLine = MATCH_LINE_REGEX.find(line)
            if (matchLine != null) {
                val dateStr = matchLine.groupValues[1]
                val rankStr = matchLine.groupValues[2]
                val notesRaw = if (matchLine.groupValues.size > 3) matchLine.groupValues[3] else ""
                val rank = rankStr.toIntOrNull()
                val timestamp = parseImportDateTime(dateStr)

                val notes = if (notesRaw.isNotEmpty()) {
                    notesRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                } else {
                    emptyList()
                }

                if (rank != null && timestamp != null) {
                    result.getOrPut(activeSeason) { mutableListOf() }.add(RankEntry(rank, timestamp, notes))
                    foundAny = true
                }
            }
        }
    }

    if (!foundAny) return null
    return result.mapValues { it.value.toList() }
}

internal fun exportDatabaseToJson(
    allSeasons: Map<Int, List<RankEntry>>,
    profile: PlayerProfile?,
    goals: Map<Int, Int>,
    customTags: List<String>
): String {
    val root = JSONObject()
    
    val seasonsObj = JSONObject()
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
        seasonsObj.put(season.toString(), arr)
    }
    root.put("seasons", seasonsObj)
    
    if (profile != null) {
        val pObj = JSONObject()
        pObj.put("name", profile.name)
        profile.globalRank?.let { pObj.put("globalRank", it) }
        profile.rankChange?.let { pObj.put("rankChange", it) }
        root.put("profile", pObj)
    }
    
    val goalsObj = JSONObject()
    goals.forEach { (s, g) -> goalsObj.put(s.toString(), g) }
    root.put("goals", goalsObj)
    
    val tagsArr = JSONArray()
    customTags.forEach { tagsArr.put(it) }
    root.put("customTags", tagsArr)
    
    return root.toString(4)
}

internal data class ParsedDatabase(
    val seasons: Map<Int, List<RankEntry>>,
    val profile: PlayerProfile?,
    val goals: Map<Int, Int>,
    val customTags: List<String>
)

internal fun importDatabaseFromJson(jsonStr: String): ParsedDatabase? {
    try {
        val root = JSONObject(jsonStr)
        
        val seasonsResult = mutableMapOf<Int, List<RankEntry>>()
        if (root.has("seasons")) {
            val sObj = root.getJSONObject("seasons")
            val keys = sObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val season = k.toIntOrNull()
                if (season != null) {
                    val arr = sObj.getJSONArray(k)
                    val list = (0 until arr.length()).map { i ->
                        val item = arr.getJSONObject(i)
                        val notes = if (item.has("notes")) {
                            val notesArr = item.getJSONArray("notes")
                            (0 until notesArr.length()).map { notesArr.getString(it) }
                        } else {
                            emptyList()
                        }
                        RankEntry(item.getInt("rank"), item.getLong("ts"), notes)
                    }
                    seasonsResult[season] = list
                }
            }
        }
        
        var profile: PlayerProfile? = null
        if (root.has("profile")) {
            val pObj = root.getJSONObject("profile")
            profile = PlayerProfile(
                name = pObj.getString("name"),
                globalRank = if (pObj.has("globalRank")) pObj.getInt("globalRank") else null,
                rankChange = if (pObj.has("rankChange")) pObj.getInt("rankChange") else null
            )
        }
        
        val goals = mutableMapOf<Int, Int>()
        if (root.has("goals")) {
            val gObj = root.getJSONObject("goals")
            val keys = gObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toIntOrNull()?.let { goals[it] = gObj.getInt(k) }
            }
        }
        
        val tags = mutableListOf<String>()
        if (root.has("customTags")) {
            val tArr = root.getJSONArray("customTags")
            for (i in 0 until tArr.length()) {
                tags.add(tArr.getString(i))
            }
        }
        
        return ParsedDatabase(seasonsResult, profile, goals, tags)
    } catch (e: Exception) {
        return null
    }
}