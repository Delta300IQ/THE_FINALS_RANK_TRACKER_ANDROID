package com.example.finalsranktracker

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────
// Statistiques : le graphique d'abord, puis une question par section
// (activité et comparaison de saisons : StatsSections.kt)
// ─────────────────────────────────────────────────────────────
private const val KEY_SHOW_FORECAST = "show_forecast"
private val PRIORITY_TAGS = setOf("SoloQ", "DuoQ", "Trio", "Seed 1/2", "Seed 3/5", "Seed 6/8")

@Composable
internal fun TabStats(
    entries: List<RankEntry>, allSeasons: Map<Int, List<RankEntry>>, season: Int, hiddenTags: Set<String>, profile: PlayerProfile?,
    chartType: ChartType, s: Strings, onHiddenTagsChange: (Set<String>) -> Unit, onEditMatch: (Int) -> Unit, onAddMatch: () -> Unit, onImport: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Ui.screenH).padding(top = Ui.sm, bottom = Ui.xl)) {
        if (entries.isEmpty()) {
            EmptyState(R.drawable.namatama_analytics, s.emptyStats, null, s, onAddMatch, onImport)
        } else {
            val deltas = remember(entries) { entries.map { it.rank }.zipWithNext { a, b -> b - a } }
            Panel(padding = Ui.md) { ChartSection(entries, allSeasons[season - 1], season, profile, chartType, s, onEditMatch) }
            if (entries.size >= 2) ProgressSection(entries, s)
            if (deltas.any { it != 0 }) ResultsSection(deltas, s)
            if (entries.size >= 2) {
                TagSection(entries, hiddenTags, s, onHiddenTagsChange)
                TimeSection(entries, s)
                Section(s.activity) { CalendarHeatmap(entries, s) }
            }
            CompareSection(entries, season, allSeasons, s)
        }
    }
}

@Composable
private fun Section(title: String, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(Ui.gap))
    Panel(padding = Ui.md) {
        SectionTitle(title, trailing = trailing)
        Spacer(Modifier.height(Ui.sm))
        content()
    }
}

// ── Graphique ───────────────────────────────────────────────
@Composable
private fun ChartSection(
    entries: List<RankEntry>, previous: List<RankEntry>?, season: Int, profile: PlayerProfile?,
    chartType: ChartType, s: Strings, onEditMatch: (Int) -> Unit
) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var showForecast by remember { mutableStateOf(prefs.getBoolean(KEY_SHOW_FORECAST, true)) }
    var period by rememberSaveable { mutableStateOf(ChartPeriod.ALL) }
    var selected by remember(entries.size) { mutableStateOf<Int?>(null) }

    // Prédiction : saison en cours uniquement, calculée hors du thread principal
    val rank = entries.last().rank
    val history = remember(entries, previous, season) { if (isOngoing(season)) buildMatchHistory(entries, previous) else null }
    val computed by produceState<RsForecast?>(null, history, rank) {
        value = if (history != null) withContext(Dispatchers.Default) { forecastRs(history, rank, loadRsCurve(ctx)) } else null
    }
    // Elle prolonge seulement la vue « Saison » : les autres ne finissent pas forcément au dernier match
    val forecast = computed.takeIf { showForecast && period == ChartPeriod.ALL }

    val points = remember(period, entries) {
        val now = System.currentTimeMillis()
        val from = when (period) {
            ChartPeriod.WEEK -> now - 7L * 86_400_000
            ChartPeriod.MONTH -> now - 30L * 86_400_000
            ChartPeriod.ALL -> Long.MIN_VALUE
        }
        entries.mapIndexed { i, e -> ChartPoint(i, e.rank, e.timestamp) }.filter { it.timestamp >= from }
    }
    // À l'ouverture : toute la saison, estimation comprise, jusqu'à 95 créneaux
    val slots = points.size + if (showForecast && history != null && period == ChartPeriod.ALL) 20 else 0
    var zoom by remember(season, period, slots) { mutableFloatStateOf(20f / slots.coerceIn(10, 95)) }
    val minZoom = 20f / slots.coerceAtLeast(160)
    val zoomBy = { f: Float -> zoom = (zoom * f).coerceIn(minZoom, 2f) }

    // Ruby : scores actuels du 250e, 100e, 50e, 10e et n°1 sur l'axe (classement de la saison en cours)
    val board = rubyBoard
    val places = remember(board, season, s) {
        if (board == null || season != CURRENT_SEASON) emptyList()
        else GOAL_PLACES.filter { it <= board.size }.map { board[it - 1] to s.placeGoalName(it) }
    }
    ChartReadout(entries, points, selected, forecast, profile, s, onEdit = onEditMatch) { selected = null }
    if (points.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) { Text(s.noDataPeriod, style = Ui.body, color = Tone.soft) }
    } else {
        PerformanceChart(
            points, chartType, selected, zoom, s, onSelect = { selected = if (selected == it) null else it },
            onPinch = zoomBy, forecast = forecast, places = places
        )
    }
    Spacer(Modifier.height(Ui.sm))
    val periods: @Composable (Modifier) -> Unit = { m ->
        Segmented(
            listOf(ChartPeriod.WEEK to s.periodWeek, ChartPeriod.MONTH to s.periodMonth, ChartPeriod.ALL to s.periodAll), period, m
        ) { period = it; selected = null }
    }
    BoxWithConstraints {
        // Petit écran ou grande police : la période prend toute la ligne, le zoom passe dessous
        val narrow = maxWidth / LocalDensity.current.fontScale < 280.dp
        Column {
            if (narrow) periods(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (!narrow) { periods(Modifier.weight(1f)); Spacer(Modifier.width(Ui.xs)) }
                IconTile(Glyph.minus, s.zoomOut, enabled = zoom > minZoom) { zoomBy(1 / 1.5f) }
                IconTile(Icons.Filled.Add, s.zoomIn, enabled = zoom < 2f) { zoomBy(1.5f) }
            }
        }
    }
    if (isOngoing(season) && period == ChartPeriod.ALL) {
        val locked = history == null
        var explain by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 56.dp).then(
                    if (locked) Modifier else Modifier.toggleable(showForecast, role = Role.Switch) {
                        showForecast = it
                        selected = null
                        prefs.edit().putBoolean(KEY_SHOW_FORECAST, it).apply()
                    }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(vertical = Ui.sm)) {
                    Text(s.forecastToggle, style = Ui.body, color = if (locked) Tone.soft else Tone.text)
                    Text(if (locked) s.forecastNotEnough else s.forecastCaption, style = Ui.caption, color = Tone.soft)
                }
                if (!locked) {
                    Spacer(Modifier.width(Ui.sm))
                    AppSwitch(showForecast)
                }
            }
            if (!locked) IconTile(Icons.Filled.Info, s.forecastHow, tint = if (explain) Tone.text else Tone.soft) { explain = !explain }
        }
        if (explain && !locked) Text(s.forecastHint, style = Ui.read, color = Tone.soft, modifier = Modifier.padding(bottom = Ui.sm))
    }
}

/** Zone de lecture au-dessus du graphique : repères de la saison, ou détail du match touché. Hauteur stable, la page ne saute pas. */
@Composable
private fun ChartReadout(
    entries: List<RankEntry>, points: List<ChartPoint>, selected: Int?, forecast: RsForecast?, profile: PlayerProfile?, s: Strings,
    onEdit: (Int) -> Unit, onClose: () -> Unit
) {
    val peak = entries.maxOf { it.rank }
    val low = entries.minOf { it.rank }
    val k = if (selected != null) selected - points.size else -1
    Box(Modifier.fillMaxWidth().heightIn(min = 96.dp)) {
        if (selected != null && forecast != null && k in 0 until forecast.horizon) Row {
            Column(Modifier.weight(1f)) {
                Text(if (k == 0) s.forecastNext else s.forecastIn.format(k + 1), style = Ui.label, color = Tone.gold)
                FitText(s.forecastRange.format(formatNum(forecast.p10[k]), formatNum(forecast.p90[k])), Ui.figure, Tone.text)
                Text(s.forecastLikely.format(formatNum(forecast.median[k])), style = Ui.label, color = Tone.soft)
            }
            IconTile(Icons.Filled.Close, s.close, tint = Tone.soft, onClick = onClose)
        } else if (selected != null && selected in points.indices) Row {
            val p = points[selected]
            val before = entries.getOrNull(p.absoluteIndex - 1)?.rank
            val tags = entries.getOrNull(p.absoluteIndex)?.notes.orEmpty()
            Column(Modifier.weight(1f)) {
                Text(s.matchN.format(p.absoluteIndex + 1) + " · " + formatDateTime(p.timestamp, s.isEnglish), style = Ui.label, color = Tone.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatNum(p.rank) + " RS", style = Ui.figure, color = Tone.text, maxLines = 1)
                    if (before != null) {
                        Spacer(Modifier.width(Ui.md))
                        Delta(p.rank - before, Ui.heading)
                    }
                }
                Text(signed(p.rank - low) + " " + s.vsLowest + " · " + signed(p.rank - peak) + " " + s.vsHighest, style = Ui.caption, color = Tone.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (tags.isNotEmpty()) Text(tagLine(tags, s), style = Ui.caption, color = Tone.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconTile(Icons.Filled.Edit, s.editMatch) { onEdit(p.absoluteIndex) }
            IconTile(Icons.Filled.Close, s.close, tint = Tone.soft, onClick = onClose)
        } else Row(horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
            val rankOf = { v: Int -> getLocalizedRankName(rankNameFor(v), s.isEnglish) }
            Figure(s.best, formatNum(peak), Modifier.weight(1f), note = rankOf(peak))
            Figure(s.worst, formatNum(low), Modifier.weight(1f), note = rankOf(low))
            Figure(s.matches, formatNum(entries.size), Modifier.weight(1f))
        }
    }
}

internal fun tagLine(notes: List<String>, s: Strings) = notes.map { translateTag(it, s.isEnglish) }.sortedWith(TAG_COMPARATOR).joinToString(" · ")

// ── Bilan : gains et pertes face à face ───────────────
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultsSection(deltas: List<Int>, s: Strings) {
    val gains = deltas.filter { it > 0 }
    val losses = deltas.filter { it < 0 }
    val rate = (gains.size * 100f / (gains.size + losses.size)).roundToInt()
    Section(s.resultsTitle) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row {
                Text(percent(rate), style = Ui.figure, color = Tone.text, modifier = Modifier.alignByBaseline())
                Text("  " + s.winRateSentence, style = Ui.body, color = Tone.soft, modifier = Modifier.alignByBaseline())
            }
            Text(s.perMatch.format(signed(deltas.average().roundToInt())), style = Ui.label, color = Tone.soft, modifier = Modifier.align(Alignment.CenterVertically))
        }
        Spacer(Modifier.height(Ui.sm))
        Row(Modifier.fillMaxWidth().height(10.dp).clip(Ui.radius), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (gains.isNotEmpty()) Box(Modifier.weight(gains.size.toFloat()).fillMaxHeight().background(Tone.gain))
            if (losses.isNotEmpty()) Box(Modifier.weight(losses.size.toFloat()).fillMaxHeight().background(Tone.lossFill))
        }
        Spacer(Modifier.height(Ui.sm))
        val avg = { l: List<Int> -> if (l.isNotEmpty()) signed(l.average().roundToInt()) else "—" }
        val streak = { n: Int -> if (n > 0) "×$n" else "—" }
        VersusRow("", s.gainsWord, s.lossesWord, header = true)
        VersusRow(s.matches, "${gains.size}", "${losses.size}")
        VersusRow(s.avgRs, avg(gains), avg(losses))
        VersusRow(s.biggest, gains.maxOrNull()?.let(::signed) ?: "—", losses.minOrNull()?.let(::signed) ?: "—")
        VersusRow(s.longestStreakLabel, streak(longestStreak(deltas) { it > 0 }), streak(longestStreak(deltas) { it < 0 }))
    }
}

@Composable
private fun VersusRow(label: String, gain: String, loss: String, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = if (header) 28.dp else 36.dp), verticalAlignment = Alignment.CenterVertically) {
        val style = if (header) Ui.label else Ui.number
        Text(label, style = Ui.body, color = Tone.soft, modifier = Modifier.weight(1.3f))
        Text(gain, style = style, color = Tone.gain, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text(loss, style = style, color = Tone.loss, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    Rule()
}

// ── Progression par période ─────────────────────────────────
@Composable
private fun ProgressSection(entries: List<RankEntry>, s: Strings) {
    val values = remember(entries) {
        fun today() = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val monday = today().apply { add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7)) }
        val firstOfMonth = today().apply { set(Calendar.DAY_OF_MONTH, 1) }
        listOf(today(), monday, firstOfMonth).map { getProgressForPeriod(entries, it.timeInMillis) } + (entries.last().rank - entries.first().rank)
    }
    Section(s.progressTitle) {
        Column(Modifier.fillMaxWidth().background(Tone.bar, Ui.radius).padding(horizontal = Ui.md, vertical = Ui.xs)) {
            listOf(s.progressTodayLabel, s.progressWeekLabel, s.progressMonthLabel, s.progressSeasonLabel).forEachIndexed { i, label ->
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = Ui.body, color = Tone.text, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(Ui.sm))
                    Text(values[i]?.let(::signed) ?: "—", style = Ui.number, color = Tone.of(values[i]))
                }
            }
        }
    }
}

// ── Tags ────────────────────────────────────────────────────
@Composable
private fun TagSection(entries: List<RankEntry>, hiddenTags: Set<String>, s: Strings, onHiddenTagsChange: (Set<String>) -> Unit) {
    val stats = remember(entries, s) { calculateStatsByTag(entries, s.isEnglish).entries.sortedByDescending { (it.value.first ?: 0.0) + (it.value.second ?: 0.0) } }
    if (stats.isEmpty()) return
    val counts = remember(entries, s) { countMatchesByTag(entries, s.isEnglish) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    // Aucun choix enregistré : seuls file et seed sont affichés
    val hidden = if (hiddenTags.isEmpty()) stats.map { normalizeTagToEn(it.key) }.filterNot { it in PRIORITY_TAGS }.toSet() else hiddenTags
    Section(s.avgStatsByTag, trailing = {
        IconTile(if (editing) Icons.Filled.Check else Icons.Filled.Edit, if (editing) s.close else s.chooseVisibleTags, tint = if (editing) Tone.gold else Tone.soft) { editing = !editing }
    }) {
        if (!editing) TagRow("", s.matches, s.avgGain, s.avgLoss, header = true)
        stats.forEach { (tag, pair) ->
            val en = normalizeTagToEn(tag)
            val isHidden = en in hidden
            if (editing) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Ui.touch).toggleable(!isHidden, role = Role.Switch) { show ->
                        // Le marqueur vide distingue « tout afficher » de « aucun choix enregistré »
                        onHiddenTagsChange((if (show) hidden - en else hidden + en).ifEmpty { setOf("") })
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tag, style = Ui.body, color = if (isHidden) Tone.soft else Tone.text, modifier = Modifier.weight(1f))
                    AppSwitch(!isHidden)
                }
                Rule()
            } else if (!isHidden || showAll) {
                TagRow(tag, "${counts[tag] ?: 0}", pair.first?.let { signed(it.roundToInt()) } ?: "—", pair.second?.let { signed(it.roundToInt()) } ?: "—")
            }
        }
        if (!editing && stats.any { normalizeTagToEn(it.key) in hidden }) {
            TextAction(if (showAll) s.hideHiddenTags else s.showHiddenTags, color = Tone.soft) { showAll = !showAll }
        }
    }
}

@Composable
private fun TagRow(tag: String, count: String, gain: String, loss: String, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = if (header) 28.dp else 36.dp), verticalAlignment = Alignment.CenterVertically) {
        val style = if (header) Ui.label else Ui.number
        Text(tag, style = Ui.body, color = Tone.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.35f))
        Box(Modifier.weight(0.6f), contentAlignment = Alignment.CenterEnd) { FitText(count, style, Tone.soft) }
        Text(gain, style = style, color = if (header) Tone.soft else Tone.gain, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
        Text(loss, style = style, color = if (header) Tone.soft else Tone.loss, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
    }
    Rule()
}

// ── Créneaux ────────────────────────────────────────────────
@Composable
private fun TimeSection(entries: List<RankEntry>, s: Strings) {
    val byDay = remember(entries) { averageDeltaByDayOfWeek(entries) }
    val byHour = remember(entries) { averageDeltaByHourBucket(entries) }
    if (byDay.all { it == null } && byHour.all { it == null }) return
    Section(s.performanceByTimeTitle) {
        Text(s.perSlotCaption, style = Ui.caption, color = Tone.soft)
        Spacer(Modifier.height(Ui.md))
        SlotBars(if (s.isEnglish) DAY_LABELS_EN else DAY_LABELS_FR, byDay)
        Spacer(Modifier.height(Ui.xl))
        SlotBars(if (s.isEnglish) HOUR_BUCKET_LABELS_EN else HOUR_BUCKET_LABELS_FR, byHour)
    }
}

@Composable
private fun SlotBars(labels: List<String>, values: List<Double?>) {
    // La ligne zéro se place selon les valeurs : pas de moitié vide quand tous les créneaux sont gagnants
    val best = values.filterNotNull().maxOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val worst = -(values.filterNotNull().minOrNull()?.coerceAtMost(0.0) ?: 0.0)
    val span = (best + worst).coerceAtLeast(1.0)
    val shown = labels.indices.map { i -> values.getOrNull(i)?.let { signed(it.roundToInt()) } ?: "—" }
    val widest = shown.maxBy { it.length }
    Row(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            val v = values.getOrNull(i)
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(64.dp).drawBehind {
                    val least = 2.dp.toPx() // Une moyenne presque nulle reste visible
                    val room = size.height - 2 * least
                    val zero = least + room * (best / span).toFloat()
                    drawLine(Tone.control, Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
                    if (v != null) {
                        val h = (room * abs(v) / span).toFloat().coerceAtLeast(least)
                        val w = minOf(size.width * 0.5f, 28.dp.toPx())
                        val round = CornerRadius(minOf(4.dp.toPx(), h)) // Arrondi du côté libre, à plat sur la ligne zéro
                        val up = v >= 0
                        drawPath(Path().apply {
                            addRoundRect(RoundRect(
                                Rect(Offset((size.width - w) / 2, if (up) zero - h else zero), Size(w, h)),
                                topLeft = if (up) round else CornerRadius.Zero, topRight = if (up) round else CornerRadius.Zero,
                                bottomLeft = if (up) CornerRadius.Zero else round, bottomRight = if (up) CornerRadius.Zero else round
                            ))
                        }, Tone.fill(if (up) 1 else -1))
                    }
                })
                FitText(shown[i], Ui.label, Tone.of(v?.roundToInt()), Modifier.padding(horizontal = 2.dp), like = widest)
                Text(label, style = Ui.caption, color = Tone.soft, maxLines = 1, softWrap = false)
            }
        }
    }
}
