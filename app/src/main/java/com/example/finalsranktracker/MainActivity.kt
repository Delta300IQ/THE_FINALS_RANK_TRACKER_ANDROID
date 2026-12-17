package com.example.finalsranktracker

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import com.example.finalsranktracker.ui.IconTile
import com.example.finalsranktracker.ui.PrimaryButton
import com.example.finalsranktracker.ui.Ui
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

// Barlow Condensed — ajouter dans app/src/main/res/font/ :
// barlow_condensed_bold.ttf, barlow_condensed_semibold.ttf, barlow_condensed_regular.ttf
// puis dans themes.xml ou directement via FontFamily ci-dessous.
// Si les fichiers ne sont pas encore ajoutés, remplacer BarlowCondensed par FontFamily.Default.
internal val BarlowCondensed = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(R.font.barlow_condensed_regular, FontWeight.Normal)
)

// Design plat The Finals — surface sombre
internal fun Modifier.finalsCard(
    palette: Palette,
    cornerRadius: androidx.compose.ui.unit.Dp = 4.dp,
    baseColor: Color? = null,
    accentColor: Color? = null
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = baseColor ?: palette.surface
    val borderColor = accentColor ?: palette.border
    return this
        .background(bg, shape)
        .border(1.dp, borderColor, shape)
}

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Affichage bord à bord avec barres système sombres et lisibles.
        // Les marges (insets) sont gérées dans RankTrackerApp pour que la barre d'onglets
        // reste au-dessus de la barre de navigation Android, à 3 boutons comme en mode gestes.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.argb(0xE6, 0x14, 0x18, 0x1E))
        )
        super.onCreate(savedInstanceState)
        initStrings(this)
        scheduleBackgroundWork(this)

        // Lock en Portrait
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        setContent {
            RankTrackerApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankTrackerApp() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var currentTab by remember { mutableStateOf(AppTab.HOME) }

    var allSeasons by remember { mutableStateOf(loadAllSeasons(context)) }
    var selectedSeason by remember { mutableStateOf(loadSelectedSeason(context)) }
    var isDarkMode by remember { mutableStateOf(true) }   // Mode sombre forcé — toujours actif
    var isEnglish by remember { mutableStateOf(loadLanguage(context)) }
    var disableSplash by remember { mutableStateOf(loadDisableSplash(context)) }
    var autoUpdateStartup by remember { mutableStateOf(loadAutoUpdate(context)) }
    var chartType by remember { mutableStateOf(loadChartType(context)) }

    var rankGoals by remember { mutableStateOf(loadRankGoals(context)) }
    var customTags by remember { mutableStateOf(loadCustomTags(context)) }
    var hiddenStatsTags by remember { mutableStateOf(loadHiddenStatsTags(context)) }
    var playerProfile by remember { mutableStateOf(loadPlayerProfile(context)) }

    var showSplash by remember { mutableStateOf(!disableSplash) }
    var showSettings by remember { mutableStateOf(false) }
    var updateAvailableUrl by remember { mutableStateOf<String?>(null) }
    var autoUpdateInProgress by remember { mutableStateOf(false) }

    val palette = DarkPalette // Thème unique (pas de mode clair)
    setNumberLocale(isEnglish) // Format des nombres selon la langue de l'app
    val s = if (isEnglish) EN else FR
    val tagGroups = getTagGroups(isEnglish)

    val hapticView = androidx.compose.ui.platform.LocalView.current
    fun persistSeason(next: List<RankEntry>) {
        val updated = allSeasons.toMutableMap()
        updated[selectedSeason] = next
        allSeasons = updated
        saveAllSeasons(context, updated)
    }

    val currentSeasonEntries = allSeasons[selectedSeason] ?: emptyList()
    val currentRank = currentSeasonEntries.lastOrNull()?.rank

    val animatedRankScore by animateIntAsState(targetValue = currentRank ?: 0, animationSpec = tween(1000, easing = FastOutSlowInEasing), label = "RSScore")
    val rankName = rankNameFor(currentRank ?: 0, playerProfile?.globalRank)

    // Couleur du rang = couleur du logo (dégradé clair → métal)
    val rankColors = rankColorsFor(rankName)
    val animatedRankBrush = rankColors.textBrush



    var showBottomSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val fabInteractionSource = remember { MutableInteractionSource() }
    val isFabPressed by fabInteractionSource.collectIsPressedAsState()
    val fabClickScale by animateFloatAsState(targetValue = if (isFabPressed) 0.92f else 1f, label = "FabPress")

    // Bouton retour système (3 boutons ou geste) : ferme d'abord ce qui est ouvert, puis revient à l'accueil
    BackHandler(enabled = !showSettings && !showSplash && currentTab != AppTab.HOME) {
        currentTab = AppTab.HOME
    }

    var editingDialogIndex by remember { mutableStateOf<Int?>(null) }
    var tagToDelete by remember { mutableStateOf<String?>(null) }
    var showDisclaimer by remember { mutableStateOf(false) }
    var showUsernameDialog by remember { mutableStateOf(false) }
    var tempUsername by remember { mutableStateOf("") }

    // GitHub Update Check (1 fois par jour avec 5 sec de délai)
    LaunchedEffect(Unit) {
        delay(5000)
        val lastCheck = loadLastGithubCheck(context)
        val snoozed = loadSnoozeGithub(context)
        val now = System.currentTimeMillis()

        if (now - lastCheck > 24L * 3600 * 1000 && now - snoozed > 24L * 3600 * 1000) {
            val latestVer = checkGithubUpdate()
            if (latestVer != null) {
                updateAvailableUrl = "https://github.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases"
            }
            saveLastGithubCheck(context, now)
        }
    }

    // Auto-update Start
    LaunchedEffect(Unit) {
        if (autoUpdateStartup && playerProfile != null) {
            autoUpdateInProgress = true
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = palette.accent, background = palette.bg, surface = palette.surface)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF8A9FB5), Color(0xFF525B6A)),
                        radius = 1200f // Dégradé ajusté pour voir les bords sombres
                    )
                )
        ) {
            AnimatedVisibility(visible = !showSplash, enter = fadeIn(tween(600)), exit = fadeOut()) {
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        // Barre d'onglets style THE FINALS : onglet actif = bloc blanc, texte noir italique.
                        // navigationBarsPadding() la place AU-DESSUS des boutons Android (3 boutons) ou de la barre de geste.
                        val tabs = listOf(AppTab.HOME to s.tabHome, AppTab.STATS to s.tabStats, AppTab.HISTORY to s.tabHistory)
                        Column(modifier = Modifier.fillMaxWidth().background(Ui.ink)) {
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Ui.line))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = Ui.sm, vertical = Ui.sm),
                                horizontalArrangement = Arrangement.spacedBy(Ui.xs)
                            ) {
                                tabs.forEach { (tab, label) ->
                                    val isSelected = currentTab == tab
                                    val bg by animateColorAsState(if (isSelected) Color.White else Color.Transparent, tween(180), label = "TabBg")
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(Ui.touch)
                                            .background(bg, Ui.radius)
                                            .clickable(role = Role.Tab) { currentTab = tab },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label.uppercase(),
                                            // Libellé d'onglet : suit la police système jusqu'à +15 %, au-delà il déborderait
                                            style = Ui.label.copy(fontSize = (16f * minOf(LocalDensity.current.fontScale, 1.15f) / LocalDensity.current.fontScale).sp, fontStyle = FontStyle.Italic),
                                            color = if (isSelected) Color.Black else Ui.idle,
                                            maxLines = 1, softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        // Action principale : ajouter un match. Libellé visible tant que la saison est vide.
                        val isEmptySeason = currentSeasonEntries.isEmpty()
                        Row(
                            modifier = Modifier
                                .scale(fabClickScale)
                                .height(56.dp)
                                .then(if (isEmptySeason) Modifier else Modifier.width(56.dp))
                                .background(palette.accent, Ui.cut)
                                .clickable(
                                    interactionSource = fabInteractionSource,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = s.addMatchTitle,
                                    onClick = { showBottomSheet = true }
                                )
                                .padding(horizontal = if (isEmptySeason) 18.dp else 0.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Add, contentDescription = s.addMatchTitle, tint = Color.Black, modifier = Modifier.size(28.dp))
                            if (isEmptySeason) {
                                Spacer(Modifier.width(Ui.sm))
                                Text(s.addMatchTitle.uppercase(), style = Ui.label.copy(fontSize = 16.sp, fontStyle = FontStyle.Italic), color = Color.Black)
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = Ui.screenH)) {
                        Spacer(modifier = Modifier.height(Ui.md))
                        val currentHeaderTitle = when(currentTab) {
                            AppTab.HOME -> s.title
                            AppTab.STATS -> s.statsTitle
                            AppTab.HISTORY -> s.historyTitle
                        }
                        HeaderSection(s.eyebrow, currentHeaderTitle, playerProfile, palette, settingsLabel = s.settingsTitle) {
                            showSettings = true
                        }
                        Spacer(modifier = Modifier.height(Ui.md))
                        val maxSeason = maxOf(CURRENT_SEASON, allSeasons.keys.maxOrNull() ?: CURRENT_SEASON)
                        SeasonLanguageSelector(selectedSeason, isEnglish, s.season, palette, maxSeason = maxSeason,
                            onPreviousSeason = { if (selectedSeason > 1) { selectedSeason -= 1; saveSelectedSeason(context, selectedSeason) } },
                            onNextSeason = { if (selectedSeason < maxSeason) { selectedSeason += 1; saveSelectedSeason(context, selectedSeason) } },
                            onToggleLanguage = { isEnglish = it; saveLanguage(context, isEnglish) }
                        )
                        Spacer(modifier = Modifier.height(Ui.md))

                        AnimatedContent(
                            targetState = Triple(currentTab, selectedSeason, isEnglish),
                            transitionSpec = {
                                val direction = if (targetState.second != initialState.second) {
                                    if (targetState.second > initialState.second) 1 else -1
                                } else {
                                    if (targetState.first.ordinal > initialState.first.ordinal) 1 else -1
                                }
                                slideInHorizontally(tween(260)) { width -> direction * width / 4 } + fadeIn(tween(260)) togetherWith
                                        slideOutHorizontally(tween(200)) { width -> -direction * width / 4 } + fadeOut(tween(200))
                            }, label = "tab_anim"
                        ) { target ->
                            val (tab, season, _) = target
                            val entries = allSeasons[season] ?: emptyList()
                            val rank = entries.lastOrNull()?.rank

                            when (tab) {
                                AppTab.HOME -> TabHome(
                                    currentSeasonEntries = entries, previousSeasonEntries = allSeasons[season - 1], currentRank = rank, animatedRankScore = animatedRankScore,
                                    animatedRankBrush = animatedRankBrush, rankGoals = rankGoals, selectedSeason = season,
                                    isEnglish = isEnglish, isDarkMode = isDarkMode, palette = palette, s = s,
                                    playerProfile = playerProfile,
                                    onSaveGoal = { threshold -> val updated = rankGoals.toMutableMap(); updated[season] = threshold; rankGoals = updated; saveRankGoals(context, updated) },
                                    onClearGoal = { val updated = rankGoals.toMutableMap(); updated.remove(season); rankGoals = updated; saveRankGoals(context, updated) },
                                    onEditClick = { editingDialogIndex = it },
                                    onDeleteClick = { idx -> persistSeason(entries.filterIndexed { i, _ -> i != idx }); hapticView.hapticReject() },
                                    onNavigateToHistory = { currentTab = AppTab.HISTORY }
                                )
                                AppTab.STATS -> TabStats(
                                    currentSeasonEntries = entries, currentRank = rank, animatedRankBrush = animatedRankBrush,
                                    allSeasons = allSeasons, selectedSeason = season, hiddenStatsTags = hiddenStatsTags,
                                    isEnglish = isEnglish, isDarkMode = isDarkMode, palette = palette, s = s,
                                    playerProfile = playerProfile, chartType = chartType,
                                    onToggleHideTag = { tag -> val updated = if (hiddenStatsTags.contains(tag)) hiddenStatsTags - tag else hiddenStatsTags + tag; hiddenStatsTags = updated; saveHiddenStatsTags(context, updated) },
                                    onSaveSeason = { persistSeason(it) }, customTags = customTags, tagGroups = tagGroups,
                                    onAddCustomTag = { newTag -> if (!customTags.contains(newTag)) { val updated = customTags + newTag; customTags = updated; saveCustomTags(context, updated) } }
                                )
                                AppTab.HISTORY -> TabHistory(
                                    currentSeasonEntries = entries, allSeasons = allSeasons, selectedSeason = season,
                                    isEnglish = isEnglish, isDarkMode = isDarkMode, palette = palette, s = s,
                                    customTags = customTags, tagGroups = tagGroups,
                                    playerProfile = playerProfile,
                                    onSavePlayerProfile = { p -> playerProfile = p; savePlayerProfile(context, p) },
                                    onSaveSeason = { persistSeason(it) },
                                    onSaveAllSeasons = { allSeasons = it; saveAllSeasons(context, it) },
                                    onAddCustomTag = { newTag -> if (!customTags.contains(newTag)) { val updated = customTags + newTag; customTags = updated; saveCustomTags(context, updated) } },
                                    onDeleteCustomTag = { tag -> val updated = customTags - tag; customTags = updated; saveCustomTags(context, updated) },
                                    onEditClick = { editingDialogIndex = it },
                                    onDeleteClick = { idx -> persistSeason(entries.filterIndexed { i, _ -> i != idx }); hapticView.hapticReject() }
                                )
                            }
                        }
                    }
                }
            }

            if (showBottomSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showBottomSheet = false },
                    sheetState = sheetState,
                    containerColor = palette.surface
                ) {
                    InputSection(
                        currentSeasonEntries = currentSeasonEntries, customTags = customTags, tagGroups = tagGroups,
                        isEnglish = isEnglish, isDarkMode = isDarkMode, palette = palette, s = s,
                        playerProfile = playerProfile,
                        onTriggerAutoUpdate = {
                            showBottomSheet = false
                            autoUpdateInProgress = true
                        },
                        onSave = { parsed, notes ->
                            persistSeason(currentSeasonEntries + RankEntry(parsed, System.currentTimeMillis(), notes.toList()))
                            hapticView.hapticConfirm()
                            showBottomSheet = false
                        },
                        onAddCustomTag = { newTag -> if (!customTags.contains(newTag)) { val updated = customTags + newTag; customTags = updated; saveCustomTags(context, updated) } },
                        onLongClickCustomTag = { tagToDelete = it }
                    )
                }
            }

            if (editingDialogIndex != null) {
                val idx = editingDialogIndex!!
                val entryToEdit = currentSeasonEntries.getOrNull(idx)
                if (entryToEdit != null) {
                    ChartEditMatchDialog(
                        idx = idx, initialRank = entryToEdit.rank.toString(), initialNotes = entryToEdit.notes.toSet(),
                        customTags = customTags, tagGroups = tagGroups, palette = palette, s = s, isEnglish = isEnglish,
                        onSave = { parsed, notes ->
                            val next = currentSeasonEntries.toMutableList()
                            next[idx] = next[idx].copy(rank = parsed, notes = notes.toList())
                            persistSeason(next)
                            hapticView.hapticConfirm()
                            editingDialogIndex = null
                        },
                        onDismiss = { editingDialogIndex = null },
                        onAddCustomTag = { newTag -> if (!customTags.contains(newTag)) { val updated = customTags + newTag; customTags = updated; saveCustomTags(context, updated) } },
                        onLongClickCustomTag = { tagToDelete = it }
                    )
                } else editingDialogIndex = null
            }

            if (tagToDelete != null) {
                AlertDialog(
                    onDismissRequest = { tagToDelete = null }, containerColor = palette.surface,
                    title = { Text(s.deleteTagTitle, color = palette.textPrimary) },
                    text = { Text("${s.deleteTagDesc}\n\"$tagToDelete\"", color = palette.textMuted) },
                    confirmButton = { TextButton(onClick = { val updated = customTags - tagToDelete!!; customTags = updated; saveCustomTags(context, updated); tagToDelete = null }) { Text(s.confirmWord, color = palette.red) } },
                    dismissButton = { TextButton(onClick = { tagToDelete = null }) { Text(s.cancelWord, color = palette.textMuted) } }
                )
            }

            if (updateAvailableUrl != null) {
                AlertDialog(
                    onDismissRequest = { updateAvailableUrl = null },
                    containerColor = palette.surface,
                    title = { Text(s.updateAvailableTitle, color = palette.accent, fontWeight = FontWeight.Bold) },
                    text = { Text(s.updateAvailableDesc, color = palette.textPrimary) },
                    confirmButton = {
                        Button(
                            onClick = {
                                uriHandler.openUri(updateAvailableUrl!!)
                                updateAvailableUrl = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                        ) {
                            Text(s.btnUpdate)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            saveSnoozeGithub(context, System.currentTimeMillis())
                            updateAvailableUrl = null
                        }) {
                            Text(s.btnLater, color = palette.textMuted)
                        }
                    }
                )
            }

            if (showDisclaimer) {
                AlertDialog(
                    onDismissRequest = { showDisclaimer = false },
                    containerColor = palette.surface,
                    title = { Text(s.disclaimerTitle, color = palette.accent, fontWeight = FontWeight.Bold, fontFamily = BarlowCondensed, fontSize = 20.sp) },
                    text = { Text(s.disclaimerDesc, color = palette.textPrimary, fontSize = 14.sp) },
                    confirmButton = {
                        TextButton(onClick = { showDisclaimer = false }) { Text(s.disclaimerBtn, color = palette.accent, fontWeight = FontWeight.Bold) }
                    }
                )
            }

            // Settings overlay — style The Finals Settings screen
            BackHandler(enabled = showSettings) {
                showSettings = false
            }
            AnimatedVisibility(
                visible = showSettings,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(colors = listOf(Color(0xFFD21F3C), Color(0xFFBE2E34)), start = Offset.Zero, end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)))
                ) {
                    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
                        Spacer(modifier = Modifier.height(Ui.md))

                        // En-tête style jeu : retour à gauche (zone 48 dp), titre italique
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Ui.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconTile(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringsFor(isEnglish).back,
                                bordered = false,
                                onClick = { showSettings = false }
                            )
                            Spacer(Modifier.width(Ui.xs))
                            Text(
                                text = s.settingsTitle.uppercase(),
                                style = Ui.title.copy(fontSize = 36.sp, lineHeight = 38.sp),
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        // Ligne décorative sous le titre
                        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(1.dp).background(Color.White.copy(alpha = 0.25f)))
                        Spacer(modifier = Modifier.height(24.dp))

                        // Section PROFILE
                        SettingsSectionLabel(stringsFor(isEnglish).profile, palette)
                        Spacer(modifier = Modifier.height(4.dp))
                        SettingsRow(palette, clickable = {
                            tempUsername = playerProfile?.name ?: ""
                            showUsernameDialog = true
                        }) {
                            Text(stringsFor(isEnglish).playerName, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(text = playerProfile?.name ?: stringsFor(isEnglish).notSet, color = palette.textMuted, fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.height(20.dp))

                        // Section APPARENCE — sans mode sombre
                        SettingsSectionLabel(stringsFor(isEnglish).display, palette)
                        Spacer(modifier = Modifier.height(4.dp))

                        SettingsRow(palette) {
                            Text(s.disableSplashLabel, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Switch(
                                checked = disableSplash,
                                onCheckedChange = { disableSplash = it; saveDisableSplash(context, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF9A6D78),
                                    uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                    uncheckedTrackColor = Color(0xFF491B26)
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Section LANGUE
                        SettingsSectionLabel(s.languageLabel.uppercase(), palette)
                        Spacer(modifier = Modifier.height(4.dp))

                        SettingsRow(palette) {
                            Text(s.languageLabel, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "FR",
                                    color = if (!isEnglish) Color.White else Color.White.copy(alpha = 0.45f),
                                    fontFamily = BarlowCondensed,
                                    fontWeight = if (!isEnglish) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 16.sp,
                                    modifier = Modifier.clickable { isEnglish = false; saveLanguage(context, false) }.padding(8.dp)
                                )
                                Text(" / ", color = Color.White.copy(alpha = 0.3f), fontSize = 14.sp)
                                Text(
                                    "EN",
                                    color = if (isEnglish) Color.White else Color.White.copy(alpha = 0.45f),
                                    fontFamily = BarlowCondensed,
                                    fontWeight = if (isEnglish) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 16.sp,
                                    modifier = Modifier.clickable { isEnglish = true; saveLanguage(context, true) }.padding(8.dp)
                                )
                            }
                        }

                        if (playerProfile != null) {
                            Spacer(modifier = Modifier.height(20.dp))
                            SettingsSectionLabel(stringsFor(isEnglish).autoUpdate, palette)
                            Spacer(modifier = Modifier.height(4.dp))
                            SettingsRow(palette) {
                                Text(s.autoUpdateLabel, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = autoUpdateStartup,
                                    onCheckedChange = { autoUpdateStartup = it; saveAutoUpdate(context, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Color(0xFF9A6D78),
                                        uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                                        uncheckedTrackColor = Color(0xFF491B26)
                                    )
                                )
                            }
                        }

                        // Section NOTIFICATIONS
                        val st = stringsFor(isEnglish)
                        var notifSession by remember { mutableStateOf(loadNotifSession(context) && canPostNotifications(context)) }
                        var notifSeason by remember { mutableStateOf(loadNotifSeason(context) && canPostNotifications(context)) }
                        var pendingNotif by remember { mutableStateOf<String?>(null) }
                        val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                            if (granted) {
                                if (pendingNotif == "session") { notifSession = true; saveNotifSession(context, true) }
                                if (pendingNotif == "season") { notifSeason = true; saveNotifSeason(context, true) }
                            } else {
                                android.widget.Toast.makeText(context, st.notifDenied, android.widget.Toast.LENGTH_LONG).show()
                            }
                            pendingNotif = null
                        }
                        fun enableNotif(kind: String, apply: () -> Unit) {
                            if (canPostNotifications(context)) apply()
                            else { pendingNotif = kind; notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        SettingsSectionLabel(st.notifSection, palette)
                        Spacer(modifier = Modifier.height(4.dp))
                        SettingsToggleRow(palette, st.notifSessionLabel, st.notifSessionDesc, notifSession) { on ->
                            if (on) enableNotif("session") { notifSession = true; saveNotifSession(context, true) }
                            else { notifSession = false; saveNotifSession(context, false) }
                        }
                        SettingsToggleRow(palette, st.notifSeasonLabel, st.notifSeasonDesc, notifSeason) { on ->
                            if (on) enableNotif("season") { notifSeason = true; saveNotifSeason(context, true) }
                            else { notifSeason = false; saveNotifSeason(context, false) }
                        }

                        // Section SAUVEGARDE AUTO
                        var backupTree by remember { mutableStateOf(loadBackupTree(context)) }
                        var lastBackup by remember { mutableStateOf(loadLastAutoBackup(context)) }
                        val backupScope = rememberCoroutineScope()
                        fun backupNow() {
                            backupScope.launch(Dispatchers.IO) {
                                val ok = runAutoBackup(context)
                                kotlinx.coroutines.withContext(Dispatchers.Main) {
                                    lastBackup = loadLastAutoBackup(context)
                                    android.widget.Toast.makeText(context, if (ok) st.backupDone else st.backupFailed, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                            if (uri != null) {
                                try {
                                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                                } catch (e: Exception) {}
                                saveBackupTree(context, uri)
                                backupTree = uri
                                backupNow()
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        SettingsSectionLabel(st.backupSection, palette)
                        Spacer(modifier = Modifier.height(4.dp))
                        val folderName = remember(backupTree) { backupTree?.let { backupFolderName(context, it) } }
                        SettingsRow(palette, clickable = { folderLauncher.launch(null) }) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.backupLabel, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (backupTree != null) st.backupFolder.format(folderName ?: "?") else st.backupChooseFolder,
                                    color = Color.White.copy(alpha = 0.75f), fontFamily = BarlowCondensed, fontSize = 14.sp
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                        }
                        if (backupTree != null) {
                            SettingsRow(palette, clickable = { backupNow() }) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.backupNow, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (lastBackup > 0) st.backupLast.format(formatDateTime(lastBackup, isEnglish)) else st.backupNever,
                                        color = Color.White.copy(alpha = 0.75f), fontFamily = BarlowCondensed, fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Section STYLE DE GRAPHIQUE
                        SettingsSectionLabel(s.chartTypeLabel.uppercase(), palette)
                        Spacer(modifier = Modifier.height(4.dp))

                        listOf(
                            ChartType.CANDLESTICK to s.chartCandle,
                            ChartType.STRAIGHT_LINE to s.chartLine,
                            ChartType.CURVED_LINE to s.chartCurve
                        ).forEach { (t, label) ->
                            val isSelected = chartType == t
                            val rowModifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) Color.White else Color(0xFF651C2B))
                                .clickable { chartType = t; saveChartType(context, t) }
                                .padding(horizontal = 20.dp, vertical = 14.dp)

                            Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    label,
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontFamily = BarlowCondensed,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF491B26)))
                        }

                        Spacer(modifier = Modifier.height(30.dp))

                        val updateScope = rememberCoroutineScope()
                        var isCheckingUpdate by remember { mutableStateOf(false) }
                        var showUpToDateMsg by remember { mutableStateOf(false) }
                        
                        SettingsRow(palette, clickable = {
                            if (!isCheckingUpdate) {
                                isCheckingUpdate = true
                                updateScope.launch(Dispatchers.IO) {
                                    val latestVer = checkGithubUpdate()
                                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                                        if (latestVer != null) {
                                            updateAvailableUrl = "https://github.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases"
                                        } else {
                                            showUpToDateMsg = true
                                        }
                                        isCheckingUpdate = false
                                    }
                                    if (latestVer == null) {
                                        delay(3000)
                                        showUpToDateMsg = false
                                    }
                                }
                            }
                        }) {
                            Text(
                                if (isCheckingUpdate) (stringsFor(isEnglish).checking)
                                else if (showUpToDateMsg) (stringsFor(isEnglish).appIsUpTo)
                                else (stringsFor(isEnglish).checkForUpdates),
                                color = if (showUpToDateMsg) palette.green else Color.White,
                                fontFamily = BarlowCondensed,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(30.dp))
                        SettingsRow(palette, clickable = { showDisclaimer = true }) {
                            Text(s.disclaimerTitle, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(30.dp))
                        Text(
                            text = s.footer,
                            color = Color.White, // Blanc pur
                            fontFamily = BarlowCondensed,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(8.dp)
                        )
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.namatama_feedback),
                                contentDescription = "Mascot",
                                modifier = Modifier.size(120.dp).alpha(0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }


            if (autoUpdateInProgress && playerProfile != null) {
                // Sécurité : abandon silencieux si le site ne répond pas
                LaunchedEffect(Unit) {
                    delay(30_000)
                    autoUpdateInProgress = false
                }
                DavG25ImportWebView(playerProfile!!.name) { data ->
                    if (!autoUpdateInProgress) return@DavG25ImportWebView
                    if (data.success) {
                        val merged = mergeImportedSeasons(allSeasons, data)
                        allSeasons = merged
                        saveAllSeasons(context, merged)

                        val updatedProfile = PlayerProfile(
                            data.name ?: playerProfile!!.name,
                            data.globalRank ?: playerProfile!!.globalRank,
                            data.rankChange ?: playerProfile!!.rankChange
                        )
                        playerProfile = updatedProfile
                        savePlayerProfile(context, updatedProfile)
                    }
                    autoUpdateInProgress = false
                }
            }

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.95f, animationSpec = tween(200))
            ) {
                SplashUI(palette, isEnglish, currentRank, animatedRankBrush) { showSplash = false }
            }

            if (showUsernameDialog) {
                AlertDialog(
                    onDismissRequest = { showUsernameDialog = false },
                    containerColor = palette.surface,
                    title = { Text(stringsFor(isEnglish).playerName, color = palette.textPrimary) },
                    text = {
                        OutlinedTextField(
                            value = tempUsername,
                            onValueChange = { if (it.length <= 30) tempUsername = it },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.border
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val p = playerProfile ?: PlayerProfile(name = "", globalRank = null, rankChange = null)
                            val newP = p.copy(name = tempUsername.trim())
                            playerProfile = newP
                            savePlayerProfile(context, newP)
                            showUsernameDialog = false
                        }) { Text(s.confirmWord, color = palette.accent) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showUsernameDialog = false }) { Text(s.cancelWord, color = palette.textMuted) }
                    }
                )
            }
        }
    }
}

@Composable
internal fun SettingsSectionLabel(text: String, palette: Palette) {
    // Label de section simple, blanc pur, plus grand, sans fond rouge foncé
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            text = text,
            color = Color.White,
            fontFamily = BarlowCondensed,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            letterSpacing = 1.sp
        )
    }
}

@Composable
internal fun SettingsRow(
    palette: Palette,
    clickable: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .background(Color(0xFF651C2B))   // Couleur de ligne settings exacte, sans transparence
        .then(if (clickable != null) Modifier.clickable { clickable() } else Modifier)
        .padding(horizontal = 20.dp, vertical = 14.dp)
    Row(
        modifier = baseModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF491B26)))
}

@Composable
internal fun SettingsToggleRow(palette: Palette, title: String, description: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingsRow(palette, clickable = { onChange(!checked) }) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (description != null) Text(description, color = Color.White.copy(alpha = 0.75f), fontFamily = BarlowCondensed, fontSize = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF9A6D78),
                uncheckedThumbColor = Color.White.copy(alpha = 0.5f),
                uncheckedTrackColor = Color(0xFF491B26)
            )
        )
    }
}

@Composable
internal fun HeaderSection(eyebrow: String, title: String, playerProfile: PlayerProfile?, palette: Palette, settingsLabel: String, onSettingsClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f)) {
            // Ligne du haut : pseudo + place au classement (ou l'accroche si pas de profil)
            val hasName = playerProfile != null && playerProfile.name.isNotBlank()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (hasName) playerProfile!!.name.uppercase() else eyebrow.uppercase(),
                    style = Ui.caption.copy(letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = Color.White, maxLines = 1
                )
                val globalRank = playerProfile?.globalRank
                if (hasName && globalRank != null && globalRank > 0) {
                    Spacer(Modifier.width(Ui.sm))
                    Text(text = "#${formatNum(globalRank)}", style = Ui.number.copy(fontSize = 14.sp), color = Color.White.copy(alpha = 0.8f))
                    val change = playerProfile.rankChange
                    if (change != null && change != 0) {
                        Text(text = (if (change > 0) " ▲" else " ▼") + abs(change), style = Ui.number.copy(fontSize = 13.sp), color = if (change > 0) palette.green else palette.red)
                    }
                }
            }
            Text(text = title.uppercase(), style = Ui.title, color = palette.accent)
        }
        IconTile(icon = Icons.Filled.Settings, contentDescription = settingsLabel, onClick = onSettingsClick)
    }
}

@Composable
internal fun SeasonLanguageSelector(selectedSeason: Int, isEnglish: Boolean, seasonLabel: String, palette: Palette, maxSeason: Int, onPreviousSeason: () -> Unit, onNextSeason: () -> Unit, onToggleLanguage: (Boolean) -> Unit) {
    // Sélecteur de saison pleine largeur : flèches de 48 dp, saison en cours signalée
    Row(
        modifier = Modifier.fillMaxWidth().background(Ui.ink.copy(alpha = 0.85f), Ui.radius),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = stringsFor(isEnglish).previousSeason,
            tint = palette.accent, enabled = selectedSeason > 1, bordered = false, onClick = onPreviousSeason
        )
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(text = "$seasonLabel $selectedSeason".uppercase(), style = Ui.label.copy(fontSize = 17.sp, fontStyle = FontStyle.Italic), color = Color.White)
            if (selectedSeason == CURRENT_SEASON) {
                // Jours restants avant la fin de saison (date de season.json) ; « LIVE » si la date est inconnue
                val ctx = LocalContext.current
                val daysLeft = remember(selectedSeason) { daysUntilSeasonEnd(ctx) }
                val str = stringsFor(isEnglish)
                val urgent = daysLeft != null && daysLeft <= 7
                Spacer(Modifier.width(Ui.sm))
                Text(
                    text = when (daysLeft) { null -> str.live; 1 -> str.daysLeftOne; else -> str.daysLeftMany.format(daysLeft) },
                    style = Ui.caption.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp),
                    color = if (urgent) Color.White else Color.Black,
                    modifier = Modifier
                        .background(if (urgent) palette.red else palette.accent, Ui.radius)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                        .then(if (daysLeft != null) Modifier.semantics { contentDescription = str.seasonEndsIn.format(daysLeft) } else Modifier)
                )
            }
        }
        IconTile(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringsFor(isEnglish).nextSeason,
            tint = palette.accent, enabled = selectedSeason < maxSeason, bordered = false, onClick = onNextSeason
        )
    }
}

@Composable
internal fun InputSection(
    currentSeasonEntries: List<RankEntry>, customTags: List<String>, tagGroups: List<List<String>>,
    isEnglish: Boolean, isDarkMode: Boolean, palette: Palette, s: Strings, playerProfile: PlayerProfile?,
    onTriggerAutoUpdate: () -> Unit, onSave: (Int, Set<String>) -> Unit, onAddCustomTag: (String) -> Unit, onLongClickCustomTag: (String) -> Unit
) {
    var inputValue by remember { mutableStateOf("") }
    var selectedNotes by remember { mutableStateOf(setOf<String>()) }
    var showInvalidScoreMsg by remember { mutableStateOf(false) }
    var showTypoErrorMsg by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val saveButtonScale = remember { Animatable(1f) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp).imePadding()) {
        Text(s.addMatchTitle.uppercase(), style = Ui.title.copy(fontSize = 26.sp), color = palette.textPrimary)
        if (playerProfile != null && playerProfile.name.isNotBlank()) {
            Spacer(modifier = Modifier.height(Ui.md))
            com.example.finalsranktracker.ui.SecondaryButton(
                text = stringsFor(isEnglish).syncFromLeaderboardTop,
                icon = Icons.Filled.Refresh,
                textColor = palette.accent,
                modifier = Modifier.fillMaxWidth(),
                onClick = onTriggerAutoUpdate
            )
            Spacer(modifier = Modifier.height(Ui.sm))
            Text(stringsFor(isEnglish).orEnterYourScore, style = Ui.caption, color = palette.textMuted)
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = inputValue,
            onValueChange = { inputValue = it.filter { c -> c.isDigit() } },
            placeholder = { Text(if (currentSeasonEntries.isEmpty()) s.startingRankPlaceholder else s.newRankPlaceholder, style = Ui.body) },
            label = { Text("RS", style = Ui.caption) },
            textStyle = Ui.display.copy(fontSize = 32.sp, lineHeight = 36.sp, color = palette.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = Ui.radius,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent, unfocusedBorderColor = palette.border,
                focusedLabelColor = palette.accent, cursorColor = palette.accent
            ),
            modifier = Modifier.fillMaxWidth()
        )
        val lastRankHint = currentSeasonEntries.lastOrNull()?.rank
        if (lastRankHint != null) {
            Spacer(modifier = Modifier.height(Ui.xs))
            Text((stringsFor(isEnglish).lastSaved) + formatNum(lastRankHint) + " RS", style = Ui.caption, color = palette.textMuted)
        }
        if (showInvalidScoreMsg) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(s.invalidScoreMsg, style = Ui.caption, color = palette.red)
        }
        if (showTypoErrorMsg) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(s.typoDetectedMsg, style = Ui.caption, color = palette.red)
        }

        if (inputValue.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(s.selectTags.uppercase(), style = Ui.label, color = palette.textMuted)
            Spacer(modifier = Modifier.height(8.dp))
            TagChipsSelector(
                tags = if (isEnglish) DEFAULT_TAGS_EN else DEFAULT_TAGS_FR,
                selected = selectedNotes, customTags = customTags, tagGroups = tagGroups, palette = palette,
                chipFontSize = 14.sp,
                onToggle = { tag ->
                    val isSelected = selectedNotes.contains(tag)
                    selectedNotes = if (isSelected) selectedNotes - tag else {
                        val inGroup = tagGroups.find { it.contains(tag) }
                        if (inGroup != null) selectedNotes.filter { !inGroup.contains(it) }.toSet() + tag else selectedNotes + tag
                    }
                },
                onAddClick = { showAddDialog = true },
                onLongClickCustomTag = onLongClickCustomTag
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        PrimaryButton(
            text = if (currentSeasonEntries.isEmpty()) s.startButton else s.saveButton,
            accent = palette.accent,
            enabled = inputValue.toIntOrNull() != null,
            modifier = Modifier.fillMaxWidth().scale(saveButtonScale.value),
            onClick = {
                val parsed = inputValue.toIntOrNull()
                if (parsed != null) {
                    val lastRank = currentSeasonEntries.lastOrNull()?.rank
                    if (parsed > 85000) { showInvalidScoreMsg = true; showTypoErrorMsg = false }
                    else if (lastRank != null && abs(parsed - lastRank) > 3500) { showTypoErrorMsg = true; showInvalidScoreMsg = false }
                    else if (lastRank != null && parsed == lastRank) { inputValue = "" }
                    else {
                        coroutineScope.launch {
                            saveButtonScale.snapTo(0.95f)
                            saveButtonScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                        onSave(parsed, selectedNotes)
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(32.dp))
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = palette.surface, titleContentColor = palette.textPrimary, textContentColor = palette.textMuted,
            title = { Text(s.addTagTitle) },
            text = {
                OutlinedTextField(
                    value = newTagText, onValueChange = { newTagText = it },
                    placeholder = { Text(s.addTagPlaceholder) }, singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newTagText.isNotBlank()) onAddCustomTag(newTagText.trim())
                    newTagText = ""
                    showAddDialog = false
                }) { Text(s.addWord, color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false; newTagText = "" }) { Text(s.cancelWord, color = palette.textMuted) }
            }
        )
    }
}