package com.example.finalsranktracker

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// ─────────────────────────────────────────────────────────────
// Historique : une ligne par match, groupées par jour
// ─────────────────────────────────────────────────────────────
internal enum class HistoryDateFilter { ALL, TODAY, THIS_WEEK, THIS_MONTH, CUSTOM_RANGE }

internal data class HistoryFilter(
    val sort: HistorySortMode = HistorySortMode.NEWEST_FIRST, val period: HistoryDateFilter = HistoryDateFilter.ALL,
    val from: Long? = null, val to: Long? = null, val tags: Set<String> = emptySet()
) {
    val count get() = tags.size + (if (period != HistoryDateFilter.ALL) 1 else 0) + (if (sort != HistorySortMode.NEWEST_FIRST) 1 else 0)
}

private val filterSaver = listSaver<HistoryFilter, Any?>(
    save = { listOf(it.sort.name, it.period.name, it.from, it.to) + it.tags },
    restore = { v ->
        HistoryFilter(HistorySortMode.valueOf(v[0] as String), HistoryDateFilter.valueOf(v[1] as String), v[2] as Long?, v[3] as Long?, v.drop(4).map { it as String }.toSet())
    }
)

/** Un match prêt à afficher, avec ce qu'il a changé. */
internal class HistoryRow(val index: Int, val entry: RankEntry, val delta: Int?, val day: Int, val newRank: String?, val isPeak: Boolean)

private fun dayStart(daysAgo: Int = 0) = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -daysAgo)
}.timeInMillis

internal fun historyRows(entries: List<RankEntry>, f: HistoryFilter, isEnglish: Boolean): List<HistoryRow> {
    val peak = entries.maxOfOrNull { it.rank }
    val peakIndex = if (entries.size > 1) entries.indexOfFirst { it.rank == peak } else -1
    val cal = Calendar.getInstance()
    val range = when (f.period) {
        HistoryDateFilter.ALL -> Long.MIN_VALUE..Long.MAX_VALUE
        HistoryDateFilter.TODAY -> dayStart()..Long.MAX_VALUE
        HistoryDateFilter.THIS_WEEK -> dayStart(6)..Long.MAX_VALUE
        HistoryDateFilter.THIS_MONTH -> dayStart(29)..Long.MAX_VALUE
        HistoryDateFilter.CUSTOM_RANGE -> (f.from ?: Long.MIN_VALUE)..(f.to ?: Long.MAX_VALUE)
    }
    val rows = entries.mapIndexedNotNull { i, e ->
        if (e.timestamp !in range || (f.tags.isNotEmpty() && e.notes.none { translateTag(it, isEnglish) in f.tags })) return@mapIndexedNotNull null
        val before = entries.getOrNull(i - 1)?.rank
        val name = rankNameFor(e.rank)
        cal.timeInMillis = e.timestamp
        HistoryRow(
            i, e, before?.let { e.rank - it }, cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR),
            newRank = name.takeIf { before != null && rankNameFor(before) != name }, isPeak = i == peakIndex
        )
    }
    return when (f.sort) {
        HistorySortMode.OLDEST_FIRST -> rows
        HistorySortMode.NEWEST_FIRST -> rows.asReversed()
        HistorySortMode.GAIN_ASC -> rows.sortedBy { it.delta ?: 0 }
        HistorySortMode.GAIN_DESC -> rows.sortedByDescending { it.delta ?: 0 }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TabHistory(
    entries: List<RankEntry>, customTags: List<String>, s: Strings,
    onAddMatch: () -> Unit, onImport: () -> Unit, onEdit: (Int) -> Unit, onDelete: (Int) -> Unit
) {
    if (entries.isEmpty()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Ui.screenH).padding(top = Ui.xs)) {
            EmptyState(R.drawable.namatama_history, s.emptyHistory, null, s, onAddMatch, onImport)
        }
        return
    }
    var filter by rememberSaveable(stateSaver = filterSaver) { mutableStateOf(HistoryFilter()) }
    var showSheet by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<Int?>(null) }
    var toDelete by remember { mutableStateOf<Int?>(null) }

    val rows = remember(entries, filter, s) { historyRows(entries, filter, s.isEnglish) }
    val byDay = filter.sort == HistorySortMode.NEWEST_FIRST || filter.sort == HistorySortMode.OLDEST_FIRST
    val groups = remember(rows, byDay) { if (byDay) rows.groupBy { it.day }.toList() else emptyList() }
    val low = remember(entries) { entries.minOf { it.rank } }
    val peak = remember(entries) { entries.maxOf { it.rank } }
    val locale = if (s.isEnglish) Locale.US else Locale.FRANCE
    val dayName = remember(locale) { SimpleDateFormat(if (s.isEnglish) "EEE, MMM d" else "EEE d MMM", locale) }
    val time = remember(locale) { SimpleDateFormat("HH:mm", locale) } // 24 h dans les deux langues
    val line: @Composable (HistoryRow) -> Unit = { row ->
        MatchRow(
            row, (if (byDay) time else dayName).format(Date(row.entry.timestamp)), expanded == row.index, low, peak, s,
            onToggle = { expanded = if (expanded == row.index) null else row.index }, onEdit = { onEdit(row.index) }, onDelete = { toDelete = row.index }
        )
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Ui.screenH), contentPadding = PaddingValues(top = Ui.xs, bottom = Ui.xl)) {
        item(key = "barre") {
            val tint = if (filter.count > 0) Tone.gold else Tone.text
            Row(Modifier.fillMaxWidth().panel().padding(start = Ui.lg, end = Ui.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(formatNum(rows.size) + " " + s.matches.lowercase(), style = Ui.body, color = Tone.soft, modifier = Modifier.weight(1f))
                Row(Modifier.heightIn(min = Ui.touch).clickable(role = Role.Button) { showSheet = true }.padding(horizontal = Ui.sm), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Glyph.tune, null, tint = tint, modifier = Modifier.size(20.dp))
                    Text("  " + s.sortFilter + if (filter.count > 0) " (${filter.count})" else "", style = Ui.body, color = tint)
                }
            }
        }
        if (filter.count > 0) item(key = "filtres") { ActiveFilters(filter, s) { filter = it } }
        if (rows.isEmpty()) item(key = "vide") {
            Column(Modifier.padding(top = Ui.gap).fillMaxWidth().panel().padding(Ui.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.noMatchForFilter, style = Ui.heading, color = Tone.text)
                TextAction(s.resetFilters) { filter = HistoryFilter() }
            }
        }
        // Un jour = une carte : son en-tête reste collé en haut tant que ses matchs défilent
        if (byDay) groups.forEach { (day, list) ->
            item(key = "avant$day", contentType = "espace") { Spacer(Modifier.height(Ui.gap)) }
            stickyHeader(key = "jour$day", contentType = "jour") { DayHeader(dayName.format(Date(list.first().entry.timestamp)), list, s) }
            items(list, key = { it.index }, contentType = { "match" }) { line(it) }
        } else {
            if (rows.isNotEmpty()) item(key = "avant") { Spacer(Modifier.height(Ui.gap)) }
            items(rows, key = { it.index }, contentType = { "match" }) { line(it) }
        }
    }

    if (showSheet) FilterSheet(entries, filter, customTags, s, onChange = { filter = it }) { showSheet = false }
    toDelete?.let { i ->
        val e = entries.getOrNull(i)
        AppDialog(
            title = s.deleteConfirm, confirm = s.deleteWord, dismiss = s.cancelWord, danger = true,
            message = if (e != null) s.matchN.format(i + 1) + " · " + formatNum(e.rank) + " RS\n" + formatDateTime(e.timestamp, s.isEnglish) else null,
            onConfirm = { toDelete = null; expanded = null; onDelete(i) }, onDismiss = { toDelete = null }
        )
    }
}

@Composable
private fun DayHeader(date: String, rows: List<HistoryRow>, s: Strings) {
    val deltas = rows.mapNotNull { it.delta }
    val top = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
    Row(
        Modifier.fillMaxWidth().background(Tone.bar, top).semantics(mergeDescendants = true) { heading() }.heightIn(min = 44.dp).padding(horizontal = Ui.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(date.replaceFirstChar { it.uppercase() }, style = Ui.heading, color = Tone.text, modifier = Modifier.weight(1f))
        if (deltas.isNotEmpty()) {
            val gains = deltas.count { it > 0 }
            val losses = deltas.count { it < 0 }
            GainLoss(gains, losses, s.gains(gains) + ", " + s.losses(losses))
            Spacer(Modifier.width(Ui.md))
            Delta(deltas.sum())
        }
    }
}

@Composable
private fun MatchRow(
    row: HistoryRow, whenText: String, open: Boolean, low: Int, peak: Int, s: Strings,
    onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit
) {
    val e = row.entry
    Column(Modifier.fillMaxWidth().background(if (open) Tone.bar else Tone.panel)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = s.details, role = Role.Button, onClick = onToggle)
                .heightIn(min = 60.dp).padding(horizontal = Ui.md, vertical = Ui.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.widthIn(min = 92.dp)) {
                if (row.delta != null) Delta(row.delta, Ui.heading) else Text(s.start, style = Ui.label, color = Tone.soft)
            }
            Column(Modifier.weight(1f)) {
                Text(formatNum(e.rank) + " RS", style = Ui.number, color = Tone.text)
                // Ce que le match a changé passe avant les tags
                if (row.newRank != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Emblem(rankLogoForTier(row.newRank), 20.dp)
                    Spacer(Modifier.width(Ui.xs))
                    Text((if ((row.delta ?: 0) > 0) s.promotion else s.demotion).format(getLocalizedRankName(row.newRank, s.isEnglish)), style = Ui.label, color = Tone.text)
                }
                if (row.isPeak) Text(s.seasonRecord, style = Ui.label, color = Tone.gold)
                if (e.notes.isNotEmpty() && !open) Text(tagLine(e.notes, s), style = Ui.caption, color = Tone.soft)
            }
            Spacer(Modifier.width(Ui.sm))
            Column(horizontalAlignment = Alignment.End) {
                Text(whenText, style = Ui.label, color = Tone.soft)
                Text("#${row.index + 1}", style = Ui.caption, color = Tone.soft)
            }
        }
        if (open) Column(Modifier.padding(horizontal = Ui.md).padding(bottom = Ui.md)) {
            Text(formatDateTime(e.timestamp, s.isEnglish), style = Ui.label, color = Tone.soft)
            if (e.notes.isNotEmpty()) Text(tagLine(e.notes, s), style = Ui.body, color = Tone.text)
            Spacer(Modifier.height(Ui.xs))
            Text(signed(e.rank - low) + " " + s.vsLowest, style = Ui.label, color = Tone.soft)
            Text(signed(e.rank - peak) + " " + s.vsHighest, style = Ui.label, color = Tone.soft)
            Spacer(Modifier.height(Ui.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
                SecondaryButton(s.editDesc, Modifier.weight(1f), icon = Icons.Filled.Edit, onClick = onEdit)
                SecondaryButton(s.deleteWord, Modifier.weight(1f), icon = Icons.Filled.Delete, color = Tone.loss, onClick = onDelete)
            }
        }
        Rule()
    }
}

// ── Tri et filtres ──────────────────────────────────────────
private fun sortName(m: HistorySortMode, s: Strings) = when (m) {
    HistorySortMode.NEWEST_FIRST -> s.sortNewestFirst
    HistorySortMode.OLDEST_FIRST -> s.sortOldestFirst
    HistorySortMode.GAIN_DESC -> s.sortGainDesc
    HistorySortMode.GAIN_ASC -> s.sortGainAsc
}

private fun periodName(f: HistoryFilter, s: Strings): String = when (f.period) {
    HistoryDateFilter.ALL -> s.allTime
    HistoryDateFilter.TODAY -> s.today
    HistoryDateFilter.THIS_WEEK -> s.periodWeek
    HistoryDateFilter.THIS_MONTH -> s.periodMonth
    HistoryDateFilter.CUSTOM_RANGE -> {
        val d = SimpleDateFormat(if (s.isEnglish) "MMM d" else "d MMM", if (s.isEnglish) Locale.US else Locale.FRANCE)
        listOfNotNull(f.from, f.to).joinToString(" → ") { d.format(Date(it)) }
    }
}

@Composable
private fun ActiveFilters(f: HistoryFilter, s: Strings, onChange: (HistoryFilter) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = Ui.xs).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        val x = Icons.Filled.Close
        if (f.sort != HistorySortMode.NEWEST_FIRST) Chip(sortName(f.sort, s), false, icon = x, role = Role.Button) { onChange(f.copy(sort = HistorySortMode.NEWEST_FIRST)) }
        if (f.period != HistoryDateFilter.ALL) Chip(periodName(f, s), false, icon = x, role = Role.Button) { onChange(f.copy(period = HistoryDateFilter.ALL, from = null, to = null)) }
        f.tags.forEach { t -> Chip(t, false, icon = x, role = Role.Button) { onChange(f.copy(tags = f.tags - t)) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(entries: List<RankEntry>, f: HistoryFilter, customTags: List<String>, s: Strings, onChange: (HistoryFilter) -> Unit, onDismiss: () -> Unit) {
    var showDates by remember { mutableStateOf(false) }
    val defaults = if (s.isEnglish) DEFAULT_TAGS_EN else DEFAULT_TAGS_FR
    val extra = remember(entries, customTags, s) { (entries.flatMap { it.notes }.map { translateTag(it, s.isEnglish) } + customTags).distinct().filterNot { it in defaults }.sorted() }
    AppSheet(s.sortFilter, onDismiss, action = { if (f.count > 0) TextAction(s.resetFilters, color = Tone.soft) { onChange(HistoryFilter()) } }) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text(s.sortLabel, style = Ui.label, color = Tone.soft)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
                listOf(HistorySortMode.NEWEST_FIRST, HistorySortMode.OLDEST_FIRST, HistorySortMode.GAIN_DESC, HistorySortMode.GAIN_ASC).forEach { m ->
                    Chip(sortName(m, s), f.sort == m, role = Role.RadioButton) { onChange(f.copy(sort = m)) }
                }
            }
            Spacer(Modifier.height(Ui.md))
            Text(s.byDate, style = Ui.label, color = Tone.soft)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
                listOf(HistoryDateFilter.ALL to s.allTime, HistoryDateFilter.TODAY to s.today, HistoryDateFilter.THIS_WEEK to s.periodWeek, HistoryDateFilter.THIS_MONTH to s.periodMonth).forEach { (p, label) ->
                    Chip(label, f.period == p, role = Role.RadioButton) { onChange(f.copy(period = p, from = null, to = null)) }
                }
                val custom = f.period == HistoryDateFilter.CUSTOM_RANGE
                Chip(if (custom) periodName(f, s) else s.custom, custom, role = Role.Button) { showDates = true }
            }
            Spacer(Modifier.height(Ui.md))
            Text(s.byTag, style = Ui.label, color = Tone.soft)
            TagPicker(f.tags, extra, s, showImportTag = true, onToggle = { t -> onChange(f.copy(tags = if (t in f.tags) f.tags - t else f.tags + t)) })
        }
        Spacer(Modifier.height(Ui.md))
        // Le résultat se lit sur le bouton, avant même de fermer la feuille
        val n = remember(entries, f, s) { historyRows(entries, f, s.isEnglish).size }
        PrimaryButton(s.showResults.format(formatNum(n)), Modifier.fillMaxWidth(), onClick = onDismiss)
    }
    if (showDates) DateRangeDialog(f, s, onDismiss = { showDates = false }) { from, to ->
        onChange(f.copy(period = HistoryDateFilter.CUSTOM_RANGE, from = from, to = to))
        showDates = false
    }
}

/** Le calendrier Material compte les jours en UTC : conversion vers le début ou la fin du jour local. */
internal fun utcDayToLocal(utc: Long, endOfDay: Boolean): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return Calendar.getInstance().apply {
        clear()
        set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
        if (endOfDay) { add(Calendar.DAY_OF_YEAR, 1); add(Calendar.MILLISECOND, -1) }
    }.timeInMillis
}

private fun localDayToUtc(local: Long): Long {
    val l = Calendar.getInstance().apply { timeInMillis = local }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(l.get(Calendar.YEAR), l.get(Calendar.MONTH), l.get(Calendar.DAY_OF_MONTH)) }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeDialog(f: HistoryFilter, s: Strings, onDismiss: () -> Unit, onPick: (Long, Long) -> Unit) {
    val state = rememberDateRangePickerState(initialSelectedStartDateMillis = f.from?.let(::localDayToUtc), initialSelectedEndDateMillis = f.to?.let(::localDayToUtc))
    val start = state.selectedStartDateMillis
    val colors = DatePickerDefaults.colors(
        containerColor = Tone.panel, dayInSelectionRangeContainerColor = Tone.raised, dayInSelectionRangeContentColor = Tone.text,
        selectedDayContainerColor = Tone.active, selectedDayContentColor = Tone.ink, todayDateBorderColor = Tone.gold, todayContentColor = Tone.gold
    )
    DatePickerDialog(
        onDismissRequest = onDismiss, shape = Ui.radius, colors = colors, tonalElevation = 0.dp,
        confirmButton = {
            TextAction(s.applyWord, enabled = start != null) {
                if (start != null) onPick(utcDayToLocal(start, false), utcDayToLocal(state.selectedEndDateMillis ?: start, true))
            }
        },
        dismissButton = { TextAction(s.cancelWord, color = Tone.soft, onClick = onDismiss) }
    ) {
        DateRangePicker(
            state, Modifier.weight(1f), showModeToggle = false, headline = null, colors = colors,
            title = { Text(s.selectDates, style = Ui.heading, color = Tone.text, modifier = Modifier.padding(Ui.lg)) }
        )
    }
}
