package com.example.finalsranktracker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────
// Import et export des données, appelables depuis n'importe quel écran
// ─────────────────────────────────────────────────────────────
internal class DataTools(val export: () -> Unit, val importFile: () -> Unit, val importWeb: () -> Unit)

@Composable
internal fun rememberDataTools(
    allSeasons: Map<Int, List<RankEntry>>, s: Strings, onReplaceAll: (Map<Int, List<RankEntry>>) -> Unit,
    onProfile: (PlayerProfile) -> Unit, onNotice: (Notice) -> Unit
): DataTools {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Map<Int, List<RankEntry>>?>(null) }
    var showWeb by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(buildAllSeasonsJson(allSeasons).toByteArray()) } != null
        } catch (e: Exception) { false }
        if (ok) saveLastExportTimestamp(ctx, System.currentTimeMillis())
        onNotice(if (ok) Notice(s.exportDone) else Notice(s.exportFailed, Tone.warn))
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val parsed = try {
            ctx.contentResolver.openInputStream(uri)?.use { parseAllSeasonsJson(String(it.readBytes())) }
        } catch (e: Exception) { null }
        if (parsed.isNullOrEmpty()) onNotice(Notice(s.importErrorMsg, Tone.warn)) else pending = parsed
    }

    pending?.let { data ->
        val now = allSeasons.values.sumOf { it.size }
        AppDialog(
            title = if (now > 0) s.importConfirmQuestion else s.importButton, confirm = if (now > 0) s.replaceWord else s.importWord, dismiss = s.cancelWord, danger = now > 0,
            message = s.importSummary.format(data.size, data.values.sumOf { it.size }) + if (now > 0) "\n" + s.importReplaces.format(now) else "",
            onConfirm = { pending = null; onReplaceAll(data); onNotice(Notice(s.importSuccessMsg, Tone.gain, s.undoWord) { onReplaceAll(allSeasons) }) }, onDismiss = { pending = null }
        )
    }
    if (showWeb) WebImportDialog(allSeasons, s, onDismiss = { showWeb = false }) { merged, profile ->
        showWeb = false
        onReplaceAll(merged); onProfile(profile); onNotice(Notice(s.importSuccessMsg, Tone.gain))
    }
    return DataTools({ exporter.launch("finals_rank_tracker_export.json") }, { importer.launch(arrayOf("*/*")) }, { showWeb = true })
}

/** Pseudo tel quel, ou extrait d'un lien du classement. */
private fun playerFromInput(input: String): String {
    if (!input.contains("davg25.com") && !input.startsWith("http")) return input
    val m = Regex("""[?&]id=([^&]+)""").find(input) ?: Regex(""".*/(?:api|player|player-stats)/([^/?]+)""").find(input)
    return if (m != null) Uri.decode(m.groupValues[1]) else input
}

@Composable
private fun WebImportDialog(allSeasons: Map<Int, List<RankEntry>>, s: Strings, onDismiss: () -> Unit, onImport: (Map<Int, List<RankEntry>>, PlayerProfile) -> Unit) {
    var input by remember { mutableStateOf("") }
    var player by remember { mutableStateOf<String?>(null) } // recherche en cours
    var found by remember { mutableStateOf<ParsedDavG25Data?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun search() { if (input.isNotBlank()) { error = null; player = playerFromInput(input.trim()) } }

    // Sans réponse au bout de 25 s (page + 2 requêtes) : c'est la connexion ou le site, pas le pseudo
    LaunchedEffect(player) { if (player != null) { delay(25_000); player = null; error = s.syncFailed } }

    val data = found
    AppDialog(
        title = s.emptyHomeImportBtn,
        confirm = if (data != null) s.importWord else s.searchWord, dismiss = s.cancelWord,
        confirmEnabled = data != null || (player == null && input.isNotBlank()),
        onConfirm = { if (data != null) onImport(mergeImportedSeasons(allSeasons, data), PlayerProfile(data.name ?: input.trim(), data.globalRank, data.rankChange)) else search() },
        onDismiss = onDismiss
    ) {
        when {
            data != null -> {
                Text(data.name ?: input.trim(), style = Ui.heading, color = Tone.text)
                Text(s.importSummary.format(data.seasons.size, data.seasons.values.sumOf { it.size }), style = Ui.body, color = Tone.text)
                Spacer(Modifier.height(Ui.sm))
                Text(s.importWebConfirm, style = Ui.read, color = Tone.soft)
            }
            player != null -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Ui.lg)) {
                    CircularProgressIndicator(color = Tone.gold, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(Ui.lg))
                    Text(s.importWebLoading, style = Ui.body, color = Tone.text)
                }
                // WebView invisible partagée avec la synchronisation automatique
                DavG25ImportWebView(player!!) { r ->
                    if (player != null) {
                        player = null
                        if (r.success) found = r else error = if (r.error == DAVG25_NOT_FOUND) s.importWebNotFound else s.syncFailed
                    }
                }
            }
            else -> {
                Text(s.importWebDesc, style = Ui.read, color = Tone.soft)
                Spacer(Modifier.height(Ui.md))
                AppField(
                    input, { input = it }, placeholder = s.importWebPlaceholder, label = s.importWebLabel, isError = error != null,
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search),
                    actions = KeyboardActions(onSearch = { search() })
                )
                error?.let { Spacer(Modifier.height(Ui.sm)); Text(it, style = Ui.label, color = Tone.warn) }
            }
        }
    }
}
