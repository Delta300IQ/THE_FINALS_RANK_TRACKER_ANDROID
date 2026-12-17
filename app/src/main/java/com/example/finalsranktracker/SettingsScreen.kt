package com.example.finalsranktracker

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.semantics.contentDescription
import com.example.finalsranktracker.ui.IconTile
import com.example.finalsranktracker.ui.Ui
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val GITHUB_RELEASES_URL = "https://github.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases"

// ─────────────────────────────────────────────────────────────
// Écran Réglages (style écran de réglages du jeu, fond rouge)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun SettingsScreen(
    palette: Palette, s: Strings, isEnglish: Boolean, playerProfile: PlayerProfile?,
    disableSplash: Boolean, autoUpdateStartup: Boolean, chartType: ChartType,
    onBack: () -> Unit, onEditName: () -> Unit, onDisableSplashChange: (Boolean) -> Unit,
    onLanguageChange: (Boolean) -> Unit, onAutoUpdateChange: (Boolean) -> Unit, onChartTypeChange: (ChartType) -> Unit,
    onUpdateFound: () -> Unit, onShowDisclaimer: () -> Unit
) {
    val context = LocalContext.current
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
                    onClick = onBack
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
            SettingsRow(palette, clickable = onEditName) {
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
                    onCheckedChange = onDisableSplashChange,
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
                        modifier = Modifier.clickable { onLanguageChange(false) }.padding(8.dp)
                    )
                    Text(" / ", color = Color.White.copy(alpha = 0.3f), fontSize = 14.sp)
                    Text(
                        "EN",
                        color = if (isEnglish) Color.White else Color.White.copy(alpha = 0.45f),
                        fontFamily = BarlowCondensed,
                        fontWeight = if (isEnglish) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 16.sp,
                        modifier = Modifier.clickable { onLanguageChange(true) }.padding(8.dp)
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
                        onCheckedChange = onAutoUpdateChange,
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
                    .clickable { onChartTypeChange(t) }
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
                                onUpdateFound()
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
            SettingsRow(palette, clickable = onShowDisclaimer) {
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
