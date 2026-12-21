package com.example.finalsranktracker

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Bord à bord : les marges (insets) sont gérées par les barres de l'app, à 3 boutons comme en mode gestes
        val bar = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        super.onCreate(savedInstanceState)
        initStrings(this)
        scheduleBackgroundWork(this)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        setContent { RankTrackerApp() }
    }
}

private fun View.hapticConfirm() =
    performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

private fun View.hapticReject() =
    performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

private const val ADD = -1 // Feuille de saisie ouverte pour un nouveau match

@Composable
fun RankTrackerApp() = FinalsTheme {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val view = LocalView.current

    // ── Données et préférences ──
    var allSeasons by remember { mutableStateOf(loadAllSeasons(context)) }
    var season by remember { mutableIntStateOf(loadSelectedSeason(context)) }
    var isEnglish by remember { mutableStateOf(loadLanguage(context)) }
    var disableSplash by remember { mutableStateOf(loadDisableSplash(context)) }
    var autoSync by remember { mutableStateOf(loadAutoUpdate(context)) }
    var chartType by remember { mutableStateOf(loadChartType(context)) }
    var goals by remember { mutableStateOf(loadRankGoals(context)) }
    var customTags by remember { mutableStateOf(loadCustomTags(context)) }
    var hiddenTags by remember { mutableStateOf(loadHiddenStatsTags(context)) }
    var profile by remember { mutableStateOf(loadPlayerProfile(context)) }
    val player = profile?.takeIf { it.name.isNotBlank() } // Joueur que l'on peut synchroniser

    // ── Navigation ──
    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showSplash by rememberSaveable { mutableStateOf(!disableSplash) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf<Int?>(null) } // ADD ou numéro du match à modifier
    var showNews by rememberSaveable { mutableStateOf(false) }
    var showGoal by rememberSaveable { mutableStateOf(false) }
    var showName by rememberSaveable { mutableStateOf(false) }
    var news by remember { mutableStateOf<NewsPage?>(null) }
    var updateFound by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Notice?>(null) }
    var sync by remember { mutableStateOf(Sync.IDLE) }

    setNumberLocale(isEnglish) // Format des nombres selon la langue de l'app
    val s = if (isEnglish) EN else FR
    val entries = allSeasons[season] ?: emptyList()
    val goal = goals[season]?.let { goalRs(it, season) }

    fun saveAll(next: Map<Int, List<RankEntry>>) {
        allSeasons = next
        saveAllSeasons(context, next)
        notice = null // Une annulation proposée plus tôt ne correspond plus aux données
    }
    /** Enregistre la saison affichée ; undo : propose de revenir à l'état d'avant pendant quelques secondes. */
    fun saveSeason(next: List<RankEntry>, message: String, undo: Boolean) {
        val before = allSeasons
        saveAll(before + (season to next))
        notice = if (undo) Notice(message, action = s.undoWord) { saveAll(before) } else Notice(message)
    }
    fun saveProfile(p: PlayerProfile) { profile = p; savePlayerProfile(context, p) }
    fun saveTags(tags: List<String>) { customTags = tags; saveCustomTags(context, tags) }
    fun saveGoal(threshold: Int?) {
        goals = if (threshold != null) goals + (season to goalToSave(threshold)) else goals - season
        saveRankGoals(context, goals)
        showGoal = false
    }

    val tools = rememberDataTools(allSeasons, s, onReplaceAll = ::saveAll, onProfile = ::saveProfile) { notice = it }

    // Mise à jour GitHub : une fois par jour, 5 s après l'ouverture
    LaunchedEffect(Unit) {
        delay(5000)
        val now = System.currentTimeMillis()
        val day = 24L * 3_600_000
        if (now - loadLastGithubCheck(context) > day && now - loadSnoozeGithub(context) > day) {
            if (checkGithubUpdate() != null) updateFound = true
            saveLastGithubCheck(context, now)
        }
    }
    LaunchedEffect(Unit) { if (autoSync && player != null) sync = Sync.SILENT }
    // Seuil Ruby : lu seulement quand il sert (choix d'un objectif, objectif Ruby, ou joueur au sommet)
    val needsRuby = showGoal || goals[season] == RUBY_FALLBACK || goalPlaceOf(goals[season]) != null || (entries.lastOrNull()?.rank ?: 0) >= 45_000
    LaunchedEffect(needsRuby, showGoal) { if (needsRuby) refreshRubyRs(context) }

    // Retour système : ferme ce qui est ouvert, puis revient à l'accueil, puis quitte
    BackHandler(enabled = !showSplash && (showSettings || showNews || tab != AppTab.HOME)) {
        if (showSettings) showSettings = false else if (showNews) showNews = false else tab = AppTab.HOME
    }

    Box(Modifier.fillMaxSize()) {
        GameBackdrop()
        Column(Modifier.fillMaxSize()) {
            TopBar(season, allSeasons, syncing = sync != Sync.IDLE, s = s, onSeason = { season = it; saveSelectedSeason(context, it) }) { showSettings = true }
            // Chaque onglet garde sa position de défilement et ses filtres
            val kept = rememberSaveableStateHolder()
            AnimatedContent(
                targetState = tab to season, modifier = Modifier.weight(1f).fillMaxWidth(), label = "onglet",
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    val (toTab, toSeason) = targetState
                    val (fromTab, fromSeason) = initialState
                    slidePages(forward = if (toSeason != fromSeason) toSeason > fromSeason else toTab > fromTab)
                }
            ) { (shownTab, shownSeason) ->
                val shown = allSeasons[shownSeason] ?: emptyList()
                val goal = goals[shownSeason]?.let { goalRs(it, shownSeason) }
                kept.SaveableStateProvider("$shownTab$shownSeason") {
                    Box(Modifier.readable()) { when (shownTab) {
                        AppTab.HOME -> TabHome(
                            shown, allSeasons[shownSeason - 1], shownSeason, goal, goalPlaceOf(goals[shownSeason]), profile, news, s,
                            onAddMatch = { sheet = ADD }, onImport = tools.importWeb, onPickGoal = { showGoal = true },
                            onNews = { news = it }, onOpenNews = { showNews = true }
                        )
                        AppTab.STATS -> TabStats(
                            shown, allSeasons, shownSeason, hiddenTags, profile, chartType, s,
                            onHiddenTagsChange = { hiddenTags = it; saveHiddenStatsTags(context, it) }, onEditMatch = { sheet = it },
                            onAddMatch = { sheet = ADD }, onImport = tools.importWeb
                        )
                        AppTab.HISTORY -> TabHistory(
                            shown, customTags, s, onAddMatch = { sheet = ADD }, onImport = tools.importWeb, onEdit = { sheet = it },
                            onDelete = { i -> saveSeason(shown.filterIndexed { k, _ -> k != i }, s.matchDeleted, undo = true); view.hapticReject() }
                        )
                    } }
                }
            }
            if (!showSettings) NoticeHost(notice, { notice = null })
            BottomBar(tab, s, onTab = { tab = it }) { sheet = ADD }
        }

        // Les pages arrivent par la droite et repartent par la droite
        val enter = slideInHorizontally(tween(Ui.SLIDE)) { it }
        val exit = slideOutHorizontally(tween(Ui.SLIDE)) { it }
        AnimatedVisibility(showNews && news != null, enter = enter, exit = exit) {
            news?.let { page -> NewsScreen(page, s, onRefreshed = { news = it }) { showNews = false } }
        }
        AnimatedVisibility(showSettings, enter = enter, exit = exit) {
            Box(Modifier.fillMaxSize()) {
                SettingsScreen(
                    s, profile, splash = !disableSplash, autoSync = autoSync, chartType = chartType, season = season, seasonCount = entries.size, tools = tools,
                    onBack = { showSettings = false }, onEditName = { showName = true },
                    onSplashChange = { disableSplash = !it; saveDisableSplash(context, !it) },
                    onLanguageChange = { isEnglish = it; saveLanguage(context, it) },
                    onAutoSyncChange = { autoSync = it; saveAutoUpdate(context, it) },
                    onChartTypeChange = { chartType = it; saveChartType(context, it) },
                    onUpdateFound = { updateFound = true },
                    onClearSeason = { saveSeason(emptyList(), s.seasonCleared.format(season), undo = true); view.hapticReject() },
                    onNotice = { notice = it }
                )
                NoticeHost(notice, { notice = null }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
        }

        // ── Fenêtres ──
        sheet?.let { target ->
            val index = target.takeIf { it != ADD }
            if (index != null && index !in entries.indices) sheet = null else MatchSheet(
                entries, index, season, customTags, s, canSync = player != null && season == CURRENT_SEASON,
                onDismiss = { sheet = null }, onSync = { sheet = null; sync = Sync.MANUAL },
                onSave = { rank, notes ->
                    if (index != null) saveSeason(entries.toMutableList().also { it[index] = it[index].copy(rank = rank, notes = notes.toList()) }, s.matchEdited, undo = true)
                    else saveSeason(entries + RankEntry(rank, System.currentTimeMillis(), notes.toList()), savedMessage(entries, rank, s), undo = true)
                    view.hapticConfirm()
                    sheet = null
                },
                onAddCustomTag = { if (it !in customTags) saveTags(customTags + it) }, onDeleteCustomTag = { saveTags(customTags - it) }
            )
        }
        if (showGoal) GoalSheet(
            entries.lastOrNull()?.rank, goal, goalPlaceOf(goals[season]), profile?.globalRank?.takeIf { it > 0 && season == CURRENT_SEASON },
            rubyBoard?.takeIf { isOngoing(season) }, s, onSave = ::saveGoal, onClear = { saveGoal(null) }
        ) { showGoal = false }
        if (showName) NameDialog(profile?.name ?: "", s, onDismiss = { showName = false }) {
            saveProfile((profile ?: PlayerProfile("", null, null)).copy(name = it))
            showName = false
        }
        if (updateFound) AppDialog(
            title = s.updateAvailableTitle, message = s.updateAvailableDesc, confirm = s.btnUpdate, dismiss = s.btnLater,
            onConfirm = { updateFound = false; uriHandler.openUri(GITHUB_RELEASES_URL) },
            onDismiss = { updateFound = false; saveSnoozeGithub(context, System.currentTimeMillis()) }
        )

        // ── Synchronisation avec le classement (WebView invisible) ──
        if (sync != Sync.IDLE && player != null) {
            fun finish(result: Notice?) { if (sync == Sync.MANUAL && result != null) notice = result; sync = Sync.IDLE }
            LaunchedEffect(Unit) { delay(30_000); finish(Notice(s.syncFailed, Tone.warn)) } // Le site ne répond pas
            DavG25ImportWebView(player.name) { data ->
                if (sync == Sync.IDLE) return@DavG25ImportWebView
                if (data.success) {
                    val before = allSeasons.values.sumOf { it.size }
                    val merged = mergeImportedSeasons(allSeasons, data)
                    val added = merged.values.sumOf { it.size } - before
                    saveAll(merged)
                    saveProfile(PlayerProfile(data.name ?: player.name, data.globalRank ?: player.globalRank, data.rankChange ?: player.rankChange))
                    finish(Notice(if (added > 0) s.syncDone.format(added) else s.syncNothing, if (added > 0) Tone.gain else Tone.text))
                } else finish(Notice(if (data.error == DAVG25_NOT_FOUND) s.importWebNotFound else s.syncFailed, Tone.warn))
            }
        }

        AnimatedVisibility(showSplash, enter = fadeIn(tween(0)), exit = fadeOut(tween(Ui.NORMAL))) { SplashUI { showSplash = false } }
    }
}

private enum class Sync { IDLE, SILENT, MANUAL } // Au démarrage, un échec ne dérange pas ; demandé à la main, il est expliqué

/** « +320 RS · Platine II » : le résultat, pas seulement « enregistré ». */
private fun savedMessage(before: List<RankEntry>, rank: Int, s: Strings): String {
    val last = before.lastOrNull() ?: return s.startSaved.format(formatNum(rank))
    return s.matchSaved.format(signed(rank - last.rank), getLocalizedRankName(rankNameFor(rank), s.isEnglish))
}

@Composable
private fun NameDialog(current: String, s: Strings, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current) }
    AppDialog(title = s.playerName, confirm = s.saveButton, dismiss = s.cancelWord, message = s.playerNameDesc, onConfirm = { onSave(text.trim()) }, onDismiss = onDismiss) {
        AppField(
            text, { text = it.take(30) }, placeholder = s.playerNameHint,
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            actions = KeyboardActions(onDone = { onSave(text.trim()) })
        )
    }
}
