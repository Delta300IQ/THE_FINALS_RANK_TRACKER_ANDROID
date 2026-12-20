package com.example.finalsranktracker

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Saisie et modification d'un match : même feuille, même présentation
// ─────────────────────────────────────────────────────────────
private const val MAX_RS = 85_000
private const val SUSPICIOUS_JUMP = 3_500

private val tagSetSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

@Composable
internal fun MatchSheet(
    entries: List<RankEntry>, editIndex: Int?, season: Int, customTags: List<String>, s: Strings, canSync: Boolean,
    onDismiss: () -> Unit, onSync: () -> Unit, onSave: (Int, Set<String>) -> Unit,
    onAddCustomTag: (String) -> Unit, onDeleteCustomTag: (String) -> Unit
) {
    val edited = editIndex?.let { entries.getOrNull(it) }
    val previous = if (editIndex != null) entries.getOrNull(editIndex - 1) else entries.lastOrNull()
    var input by rememberSaveable { mutableStateOf(edited?.rank?.toString() ?: "") }
    var notes by rememberSaveable(stateSaver = tagSetSaver) { mutableStateOf(edited?.notes?.map { translateTag(it, s.isEnglish) }?.toSet() ?: emptySet()) }
    var confirmJump by remember { mutableStateOf(false) } // 2e appui demandé après un écart inhabituel
    var showTagDialog by remember { mutableStateOf(false) }

    val value = input.toIntOrNull()
    val delta = if (value != null && previous != null) value - previous.rank else null
    val tooHigh = value != null && value > MAX_RS
    val same = editIndex == null && delta == 0
    val jump = editIndex == null && delta != null && abs(delta) > SUSPICIOUS_JUMP
    // L'écart n'est signalé que sur un score complet : « 34 » n'est pas encore « 34 352 »
    val complete = value != null && previous != null && input.length >= previous.rank.toString().length

    fun submit() {
        if (value == null || tooHigh || same) return
        if (jump && !confirmJump) { confirmJump = true; return }
        onSave(value, notes)
    }

    val focus = remember { FocusRequester() }
    AppSheet(
        title = if (editIndex != null) s.editMatchN.format(editIndex + 1) else if (entries.isEmpty()) s.startingRankPlaceholder else s.addMatchTitle,
        onDismiss = onDismiss,
        action = { if (editIndex == null && canSync) TextActionIcon(s.syncShort, onSync) }
    ) {
        // Ajout : clavier ouvert tout de suite, il n'y a qu'un nombre à taper
        if (editIndex == null) LaunchedEffect(Unit) { withFrameNanos { }; focus.requestFocus() }

        if (season != CURRENT_SEASON && editIndex == null) {
            Text(s.addToSeasonWarn.format(season), style = Ui.label, color = Tone.warn)
            Spacer(Modifier.height(Ui.sm))
        }
        AppField(
            value = input, onValueChange = { input = it.filter(Char::isDigit).take(5); confirmJump = false },
            modifier = Modifier.focusRequester(focus), label = s.newRankPlaceholder, suffix = "RS",
            style = Ui.figure.copy(fontSize = Ui.figure.fontSize * 1.2f, lineHeight = Ui.figure.lineHeight * 1.2f),
            isError = tooHigh || same || (jump && complete),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            actions = KeyboardActions(onDone = { submit() })
        )
        // Retour immédiat : l'écart avec le match d'avant et le rang obtenu trahissent une faute de frappe
        Box(Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.CenterStart) {
            when {
                tooHigh -> Text(s.invalidScoreMsg.format(formatNum(MAX_RS)), style = Ui.label, color = Tone.warn)
                same -> Text(s.sameScore, style = Ui.label, color = Tone.warn)
                jump && (complete || confirmJump) -> Text(s.typoDetectedMsg.format(signed(delta!!)), style = Ui.label, color = Tone.warn)
                delta != null && complete -> Delta(delta, suffix = getLocalizedRankName(rankNameFor(value!!), s.isEnglish))
                previous != null -> Text(s.lastSaved + formatNum(previous.rank) + " RS", style = Ui.label, color = Tone.soft)
            }
        }

        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(s.selectTags, style = Ui.label, color = Tone.soft, modifier = Modifier.padding(top = Ui.xs))
            TagPicker(
                selected = notes, customTags = customTags, s = s, showImportTag = notes.any { normalizeTagToEn(it) == IMPORT_TAG },
                onToggle = { tag ->
                    val group = getTagGroups(s.isEnglish).find { tag in it }.orEmpty()
                    notes = if (tag in notes) notes - tag else notes.filterNot { it in group }.toSet() + tag
                },
                onManage = { showTagDialog = true }
            )
        }
        Spacer(Modifier.height(Ui.md))
        PrimaryButton(
            text = if (confirmJump) s.saveAnyway else if (entries.isEmpty()) s.startButton else s.saveButton,
            enabled = value != null && !tooHigh && !same, modifier = Modifier.fillMaxWidth(), onClick = ::submit
        )
    }

    if (showTagDialog) TagDialog(customTags, s, onDismiss = { showTagDialog = false }, onDelete = onDeleteCustomTag) { tag ->
        onAddCustomTag(tag)
        notes = notes + tag
        showTagDialog = false
    }
}

@Composable
private fun TextActionIcon(text: String, onClick: () -> Unit) {
    SecondaryButton(text, icon = Icons.Filled.Refresh, onClick = onClick)
}

internal const val IMPORT_TAG = "Leaderboard Import" // Posé par l'import, sans intérêt à la saisie

/** Tags par groupes : file et seed (un seul choix chacun) sur toute la largeur, puis le reste. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagPicker(selected: Set<String>, customTags: List<String>, s: Strings, showImportTag: Boolean, onToggle: (String) -> Unit, onManage: (() -> Unit)? = null) {
    val tags = if (s.isEnglish) DEFAULT_TAGS_EN else DEFAULT_TAGS_FR
    listOf(tags.subList(0, 3), tags.subList(3, 6)).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
            row.forEach { t -> Chip(t, t in selected, Modifier.weight(1f)) { onToggle(t) } }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        tags.drop(6).filter { showImportTag || normalizeTagToEn(it) != IMPORT_TAG }.forEach { t -> Chip(t, t in selected) { onToggle(t) } }
        customTags.forEach { t -> Chip(t, t in selected, onLongClick = onManage) { onToggle(t) } }
        if (onManage != null) Chip(s.myTags, false, icon = Icons.Filled.Add, role = androidx.compose.ui.semantics.Role.Button, onClick = onManage)
    }
}

/** Création d'un tag et liste des tags personnels, avec une corbeille visible (l'appui long seul ne se devinait pas). */
@Composable
private fun TagDialog(customTags: List<String>, s: Strings, onDismiss: () -> Unit, onDelete: (String) -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AppDialog(
        title = s.myTags, confirm = s.addWord, dismiss = s.close, confirmEnabled = text.isNotBlank(),
        onConfirm = { onAdd(text.trim()) }, onDismiss = onDismiss
    ) {
        AppField(
            text, { text = it.take(24) }, label = s.addTagTitle, placeholder = s.addTagPlaceholder,
            keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { if (text.isNotBlank()) onAdd(text.trim()) })
        )
        if (customTags.isNotEmpty()) {
            Spacer(Modifier.height(Ui.md))
            Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                customTags.forEach { t ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(t, style = Ui.body, color = Tone.text, modifier = Modifier.weight(1f))
                        IconTile(Icons.Filled.Delete, s.deleteTagTitle + " : " + t, tint = Tone.soft) { onDelete(t) }
                    }
                }
            }
        }
    }
}
