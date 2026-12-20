package com.example.finalsranktracker

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

internal const val GITHUB_RELEASES_URL = "https://github.com/Delta300IQ/THE_FINALS_RANK_TRACKER_ANDROID/releases"

// ─────────────────────────────────────────────────────────────
// Réglages : le code couleur du jeu, fond rouge et lignes bordeaux
// ─────────────────────────────────────────────────────────────
@Composable
internal fun SettingsScreen(
    s: Strings, profile: PlayerProfile?, splash: Boolean, autoSync: Boolean, chartType: ChartType, season: Int, seasonCount: Int, tools: DataTools,
    onBack: () -> Unit, onEditName: () -> Unit, onSplashChange: (Boolean) -> Unit, onLanguageChange: (Boolean) -> Unit,
    onAutoSyncChange: (Boolean) -> Unit, onChartTypeChange: (ChartType) -> Unit, onUpdateFound: () -> Unit,
    onClearSeason: () -> Unit, onNotice: (Notice) -> Unit
) {
    Column(Modifier.screen().background(redBackground).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Ui.xs), verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.AutoMirrored.Filled.ArrowBack, s.back, onClick = onBack)
            Text(s.settingsTitle.uppercase(), style = Ui.title, color = Tone.text, modifier = Modifier.semantics { heading() })
        }
        Rule(Modifier.padding(horizontal = Ui.screenH), Color.White.copy(alpha = 0.25f))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().readable().padding(horizontal = Ui.screenH).padding(bottom = Ui.xl)) {
            Group(s.profile) {
                LinkSetting(s.playerName, profile?.name?.takeIf { it.isNotBlank() } ?: s.notSet, onClick = onEditName)
                if (profile != null) {
                    Line()
                    ToggleSetting(s.autoUpdateLabel, s.autoUpdateDesc, autoSync, onAutoSyncChange)
                }
            }
            Group(s.display) {
                Column(Modifier.padding(Ui.lg)) {
                    Text(s.languageLabel, style = Ui.body, color = Tone.text)
                    Spacer(Modifier.height(Ui.sm))
                    Segmented(listOf(false to "Français", true to "English"), s.isEnglish, Modifier.fillMaxWidth(), track = Tone.redDeep, onSelect = onLanguageChange)
                    Spacer(Modifier.height(Ui.lg))
                    Text(s.chartTypeLabel, style = Ui.body, color = Tone.text)
                    Spacer(Modifier.height(Ui.sm))
                    ChartStylePicker(chartType, s, onChartTypeChange)
                }
                Line()
                ToggleSetting(s.splashLabel, null, splash, onSplashChange)
            }
            NotificationGroup(s, onNotice)
            DataGroup(s, season, seasonCount, tools, onClearSeason, onNotice)
            AboutGroup(s, onUpdateFound, onNotice)
        }
    }
}

private val redBackground = Brush.linearGradient(listOf(Tone.red, Tone.redEnd), start = Offset.Zero, end = Offset.Infinite)

// ── Lignes ──────────────────────────────────────────────────
@Composable
private fun Line() = Rule(color = Tone.redDeep)

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(Ui.xl))
    SectionTitle(title, color = Tone.text)
    Spacer(Modifier.height(Ui.xs))
    Column(Modifier.fillMaxWidth().panel(Tone.redPanel, edge = Tone.redDeep), content = content)
}

@Composable
private fun LinkSetting(title: String, value: String? = null, icon: ImageVector? = Icons.AutoMirrored.Filled.KeyboardArrowRight, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = Ui.lg, vertical = Ui.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Ui.body, color = Tone.text)
            if (value != null) Text(value, style = Ui.label, color = Tone.redSoft)
        }
        if (icon != null) Icon(icon, null, tint = Tone.redSoft)
    }
}

@Composable
private fun ToggleSetting(title: String, caption: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(horizontal = Ui.lg, vertical = Ui.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = Ui.md)) {
            Text(title, style = Ui.body, color = Tone.text)
            if (caption != null) Text(caption, style = Ui.label, color = Tone.redSoft)
        }
        AppSwitch(checked, red = true)
    }
}

// ── Style du graphique : on choisit sur un aperçu, pas sur un nom ──
private val previewSteps = listOf(0.75f, 0.5f, 0.62f, 0.3f, 0.45f, 0.15f)

@Composable
private fun ChartStylePicker(selected: ChartType, s: Strings, onSelect: (ChartType) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        listOf(ChartType.CURVED_LINE to s.chartCurve, ChartType.STRAIGHT_LINE to s.chartLine, ChartType.CANDLESTICK to s.chartCandle).forEach { (type, label) ->
            val on = type == selected
            val ink = if (on) Tone.ink else Tone.redSoft
            Column(
                Modifier.weight(1f).clip(Ui.radius).background(if (on) Tone.active else Tone.redDeep)
                    .selectable(on, role = Role.RadioButton) { onSelect(type) }.padding(Ui.sm),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(Modifier.fillMaxWidth().height(40.dp)) {
                    val line = 2.dp.toPx()
                    val step = size.width / previewSteps.size
                    val pts = previewSteps.mapIndexed { i, y -> Offset(step * (i + 0.5f), y * size.height) }
                    if (type == ChartType.CANDLESTICK) pts.zipWithNext { a, b ->
                        val top = Offset(b.x - step * 0.78f, minOf(a.y, b.y)) // Recentré : la première marche n'a pas de chandelle
                        val body = Size(step * 0.56f, abs(a.y - b.y))
                        drawRect(ink, top, body, alpha = if (b.y < a.y) 1f else 0.55f)
                    } else {
                        val path = Path()
                        path.moveTo(pts[0].x, pts[0].y)
                        pts.zipWithNext { a, b ->
                            val mid = (a.x + b.x) / 2
                            if (type == ChartType.CURVED_LINE) path.cubicTo(mid, a.y, mid, b.y, b.x, b.y) else path.lineTo(b.x, b.y)
                        }
                        drawPath(path, ink, style = Stroke(line))
                    }
                }
                Spacer(Modifier.height(Ui.xs))
                // Hauteur de ligne fixe : les trois cartes restent égales même si un libellé est réduit
                Box(Modifier.height(with(LocalDensity.current) { Ui.label.lineHeight.toDp() }), contentAlignment = Alignment.Center) {
                    FitText(label, Ui.label, if (on) Tone.ink else Tone.text)
                }
            }
        }
    }
}

// ── Notifications ───────────────────────────────────────────
@Composable
private fun NotificationGroup(s: Strings, onNotice: (Notice) -> Unit) {
    val ctx = LocalContext.current
    var session by remember { mutableStateOf(loadNotifSession(ctx) && canPostNotifications(ctx)) }
    var seasonEnd by remember { mutableStateOf(loadNotifSeason(ctx) && canPostNotifications(ctx)) }
    var pending by remember { mutableStateOf<((Boolean) -> Unit)?>(null) } // Réglage qui attend l'autorisation Android
    val setSession: (Boolean) -> Unit = { session = it; saveNotifSession(ctx, it) }
    val setSeasonEnd: (Boolean) -> Unit = { seasonEnd = it; saveNotifSeason(ctx, it) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.invoke(true) else onNotice(Notice(s.notifDenied, Tone.warn))
        pending = null
    }
    fun change(set: (Boolean) -> Unit, on: Boolean) {
        if (!on || canPostNotifications(ctx)) set(on) else { pending = set; permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    Group(s.notifSection) {
        ToggleSetting(s.notifSessionLabel, s.notifSessionDesc, session) { change(setSession, it) }
        Line()
        ToggleSetting(s.notifSeasonLabel, s.notifSeasonDesc, seasonEnd) { change(setSeasonEnd, it) }
    }
}

// ── Données ─────────────────────────────────────────────────
@Composable
private fun DataGroup(s: Strings, season: Int, seasonCount: Int, tools: DataTools, onClearSeason: () -> Unit, onNotice: (Notice) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tree by remember { mutableStateOf(loadBackupTree(ctx)) }
    var last by remember { mutableLongStateOf(loadLastAutoBackup(ctx)) }
    var confirmClear by remember { mutableStateOf(false) }
    val backupNow: () -> Unit = {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runAutoBackup(ctx) }
            last = loadLastAutoBackup(ctx)
            onNotice(if (ok) Notice(s.backupDone, Tone.gain) else Notice(s.backupFailed, Tone.warn))
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } catch (e: Exception) {}
            saveBackupTree(ctx, uri)
            tree = uri
            backupNow()
        }
    }
    val folderName = remember(tree) { tree?.let { backupFolderName(ctx, it) } }
    Group(s.dataSection) {
        LinkSetting(s.backupLabel, if (tree != null) s.backupFolder.format(folderName ?: "?") else s.backupChooseFolder) { folder.launch(null) }
        if (tree != null) {
            Line()
            LinkSetting(s.backupNow, if (last > 0) s.backupLast.format(formatDateTime(last, s.isEnglish)) else s.backupNever, icon = Icons.Filled.Refresh, onClick = backupNow)
        }
        Line()
        LinkSetting(s.exportButton, s.exportDesc, onClick = tools.export)
        Line()
        LinkSetting(s.importButton, s.importDesc, onClick = tools.importFile)
        Line()
        LinkSetting(s.emptyHomeImportBtn, s.importWebShort, onClick = tools.importWeb)
        if (seasonCount > 0) {
            Line()
            LinkSetting(s.clearSeason.format(season), s.clearSeasonDesc.format(seasonCount), icon = Icons.Filled.Delete) { confirmClear = true }
        }
    }
    if (confirmClear) AppDialog(
        title = s.clearSeason.format(season) + " ?", confirm = s.deleteWord, dismiss = s.cancelWord, danger = true, message = s.clearSeasonAsk.format(seasonCount),
        onConfirm = { confirmClear = false; onClearSeason() }, onDismiss = { confirmClear = false }
    )
}

// ── À propos ────────────────────────────────────────────────
@Composable
private fun AboutGroup(s: Strings, onUpdateFound: () -> Unit, onNotice: (Notice) -> Unit) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    Group(s.aboutSection) {
        LinkSetting(if (checking) s.checking else s.checkForUpdates, s.versionLabel.format(BuildConfig.VERSION_NAME), icon = Icons.Filled.Refresh) {
            if (!checking) {
                checking = true
                scope.launch {
                    if (checkGithubUpdate() != null) onUpdateFound() else onNotice(Notice(s.appIsUpTo, Tone.gain))
                    checking = false
                }
            }
        }
        Line()
        Column(Modifier.padding(Ui.lg)) {
            Text(s.disclaimerTitle, style = Ui.body, color = Tone.text)
            Spacer(Modifier.height(Ui.xs))
            Text(s.disclaimerDesc, style = Ui.read, color = Tone.redSoft)
        }
        Line()
        Row(Modifier.padding(Ui.lg), verticalAlignment = Alignment.CenterVertically) {
            Text(s.footer, style = Ui.label, color = Tone.text, modifier = Modifier.weight(1f))
            Image(painterResource(R.drawable.namatama_feedback), null, Modifier.size(88.dp))
        }
    }
}
