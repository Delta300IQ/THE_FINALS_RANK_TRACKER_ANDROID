package com.example.finalsranktracker

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontStyle
import com.example.finalsranktracker.ui.Ui
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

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
                updateAvailableUrl = GITHUB_RELEASES_URL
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
                                    isEnglish = isEnglish, palette = palette, s = s,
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
                                    isEnglish = isEnglish, palette = palette, s = s,
                                    playerProfile = playerProfile, chartType = chartType,
                                    onToggleHideTag = { tag -> val updated = if (hiddenStatsTags.contains(tag)) hiddenStatsTags - tag else hiddenStatsTags + tag; hiddenStatsTags = updated; saveHiddenStatsTags(context, updated) },
                                    onSaveSeason = { persistSeason(it) }, customTags = customTags, tagGroups = tagGroups,
                                    onAddCustomTag = { newTag -> if (!customTags.contains(newTag)) { val updated = customTags + newTag; customTags = updated; saveCustomTags(context, updated) } }
                                )
                                AppTab.HISTORY -> TabHistory(
                                    currentSeasonEntries = entries, allSeasons = allSeasons, selectedSeason = season,
                                    isEnglish = isEnglish, palette = palette, s = s,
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
                        isEnglish = isEnglish, palette = palette, s = s,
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
                SettingsScreen(
                    palette = palette, s = s, isEnglish = isEnglish, playerProfile = playerProfile,
                    disableSplash = disableSplash, autoUpdateStartup = autoUpdateStartup, chartType = chartType,
                    onBack = { showSettings = false },
                    onEditName = { tempUsername = playerProfile?.name ?: ""; showUsernameDialog = true },
                    onDisableSplashChange = { disableSplash = it; saveDisableSplash(context, it) },
                    onLanguageChange = { isEnglish = it; saveLanguage(context, it) },
                    onAutoUpdateChange = { autoUpdateStartup = it; saveAutoUpdate(context, it) },
                    onChartTypeChange = { chartType = it; saveChartType(context, it) },
                    onUpdateFound = { updateAvailableUrl = GITHUB_RELEASES_URL },
                    onShowDisclaimer = { showDisclaimer = true }
                )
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
