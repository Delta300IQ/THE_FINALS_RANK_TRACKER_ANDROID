package com.example.finalsranktracker

import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
import com.example.finalsranktracker.ui.PrimaryButton
import com.example.finalsranktracker.ui.Ui
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Saisie d'un match (feuille du bouton +)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun InputSection(
    currentSeasonEntries: List<RankEntry>, customTags: List<String>, tagGroups: List<List<String>>,
    isEnglish: Boolean, palette: Palette, s: Strings, playerProfile: PlayerProfile?,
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
