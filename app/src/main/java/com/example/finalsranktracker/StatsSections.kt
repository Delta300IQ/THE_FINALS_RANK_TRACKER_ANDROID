package com.example.finalsranktracker

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.finalsranktracker.ui.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

// ── Activité : une case par jour ────────────────────────────
private class DayStat(val net: Int, val matches: Int)

private fun epochDay(t: Long) = (t + TimeZone.getDefault().getOffset(t)).floorDiv(86_400_000L)

@Composable
internal fun CalendarHeatmap(entries: List<RankEntry>, s: Strings) {
    val locale = if (s.isEnglish) Locale.US else Locale.FRANCE
    val days = remember(entries) {
        (1 until entries.size).groupBy { epochDay(entries[it].timestamp) }
            .mapValues { (_, idx) -> DayStat(idx.sumOf { entries[it].rank - entries[it - 1].rank }, idx.size) }
    }
    val top = remember(days) { days.values.maxOfOrNull { abs(it.net) }?.coerceAtLeast(1) ?: 1 }
    val months = remember(entries) {
        val first = Calendar.getInstance().apply { timeInMillis = entries.first().timestamp }
        val cal = Calendar.getInstance().apply { clear(); set(first.get(Calendar.YEAR), first.get(Calendar.MONTH), 1) }
        buildList {
            while (cal.timeInMillis <= entries.last().timestamp) {
                add(cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH))
                cal.add(Calendar.MONTH, 1)
            }
        }
    }
    var picked by remember(entries) { mutableStateOf<Pair<Long, Long>?>(null) } // numéro du jour, date à afficher
    val longDate = remember(locale) { SimpleDateFormat(if (s.isEnglish) "EEEE, MMMM d" else "EEEE d MMMM", locale) }
    val monthName = remember(locale) { SimpleDateFormat("MMMM yyyy", locale) }
    val cell = 26.dp // Case de 22 dp et 2 dp de marge tactile tout autour
    val head = 24.dp
    val square = RoundedCornerShape(3.dp)

    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = head + 4.dp)) { // 4 dp : marge intérieure du cadre des mois
            (if (s.isEnglish) DAY_LABELS_EN else DAY_LABELS_FR).forEach {
                Box(Modifier.height(cell).padding(end = Ui.sm), contentAlignment = Alignment.CenterStart) { Text(it, style = Ui.caption, color = Tone.soft) }
            }
        }
        // Le mois le plus récent d'abord ; la colonne des jours reste visible
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState(Int.MAX_VALUE)), horizontalArrangement = Arrangement.spacedBy(Ui.md)) {
            months.forEach { (year, month) ->
                val first = remember(year, month) { Calendar.getInstance().apply { clear(); set(year, month, 1) } }
                val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // 0 = lundi
                val count = first.getActualMaximum(Calendar.DAY_OF_MONTH)
                Column {
                    Text(monthName.format(first.time).uppercase(), style = Ui.caption.copy(fontWeight = FontWeight.Bold), color = Tone.soft, maxLines = 1, modifier = Modifier.height(head))
                    Row(Modifier.background(Tone.raised.copy(alpha = 0.2f), Ui.radius).border(1.dp, Tone.edge.copy(alpha = 0.5f), Ui.radius).padding(4.dp)) {
                        repeat((count + offset + 6) / 7) { week ->
                            Column {
                                repeat(7) { d ->
                                    val dom = week * 7 + d - offset + 1
                                    val millis = remember(year, month, dom) { Calendar.getInstance().apply { clear(); set(year, month, dom, 12, 0) }.timeInMillis }
                                    val key = epochDay(millis)
                                    // Case pâle hors du mois : la grille reste rectangulaire
                                    if (dom !in 1..count) Box(Modifier.size(cell).padding(2.dp).background(Tone.raised.copy(alpha = 0.2f), square)) else {
                                        val day = days[key]
                                        val on = picked?.first == key
                                        val label = longDate.format(Date(millis)) + " : " + (if (day == null) s.legendNone else "${day.matches} ${s.matches}, ${signed(day.net)} RS")
                                        val fill = if (day == null || day.net == 0) Tone.raised else Tone.fill(day.net).copy(alpha = 0.2f + 0.8f * abs(day.net) / top)
                                        Box(
                                            Modifier.size(cell)
                                                .semantics { contentDescription = label; this.selected = on }
                                                .clickable(role = Role.Button) { picked = if (on) null else key to millis }
                                                .padding(2.dp).background(fill, square)
                                                .then(if (on) Modifier.border(1.5.dp, Tone.active, square) else Modifier)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // Détail du jour touché
    picked?.let { (key, millis) ->
        val day = days[key]
        Spacer(Modifier.height(Ui.md))
        Row(Modifier.fillMaxWidth().background(Tone.bar, Ui.radius).padding(Ui.md), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(longDate.format(Date(millis)).replaceFirstChar { it.uppercase() }, style = Ui.body, color = Tone.text)
                Text(if (day == null) s.legendNone else "${day.matches} " + s.matches.lowercase(), style = Ui.label, color = Tone.soft)
            }
            if (day != null) Delta(day.net)
        }
    }
}

// ── Comparaison de saisons, repliée par défaut ──────────────
private val intSetSaver = listSaver<Set<Int>, Int>(save = { it.toList() }, restore = { it.toSet() })

@Composable
internal fun CompareSection(entries: List<RankEntry>, season: Int, allSeasons: Map<Int, List<RankEntry>>, s: Strings) {
    var open by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable(stateSaver = intSetSaver) { mutableStateOf(emptySet()) }
    val others = allSeasons.filter { it.key != season && it.value.isNotEmpty() }.keys.sorted()
    Spacer(Modifier.height(Ui.gap))
    Column(Modifier.fillMaxWidth().panel().padding(horizontal = Ui.md)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) {
                open = !open
                if (open && picked.isEmpty()) picked = others.takeLast(1).toSet() // Saison la plus récente déjà choisie
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionTitle(s.compareTitle, Modifier.weight(1f))
            Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = Tone.soft)
        }
        if (open) {
            if (others.isEmpty()) Text(s.compareSeasonsNoOthers, style = Ui.read, color = Tone.soft)
            else CompareBody(entries, season, others, picked.filter { it in others }.toSet(), allSeasons, s) { picked = it }
            Spacer(Modifier.height(Ui.md))
        }
    }
}

@Composable
private fun CompareBody(entries: List<RankEntry>, season: Int, others: List<Int>, shown: Set<Int>, allSeasons: Map<Int, List<RankEntry>>, s: Strings, onPick: (Set<Int>) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        others.forEach { n -> Chip(s.season + " $n", n in shown) { onPick(if (n in shown) shown - n else shown + n) } }
    }
    if (shown.isEmpty()) {
        Text(s.compareSeasonsPrompt, style = Ui.read, color = Tone.soft, modifier = Modifier.padding(vertical = Ui.sm))
        return
    }
    val compare = shown.sorted().associateWith { allSeasons.getValue(it) }
    Spacer(Modifier.height(Ui.md))
    SeasonComparisonChart(entries, compare, s)
    Text(s.compXAxis, style = Ui.caption, color = Tone.soft, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(Ui.md))
    ComparisonTable(entries, season, compare, s)
}

private class SeasonStats(entries: List<RankEntry>) {
    private val deltas = entries.map { it.rank }.zipWithNext { a, b -> b - a }
    private val gains = deltas.filter { it > 0 }
    private val losses = deltas.filter { it < 0 }
    private fun mean(l: List<Int>) = if (l.isNotEmpty()) l.average().roundToInt() else null
    val last = entries.lastOrNull()?.rank
    val net = if (entries.size >= 2) entries.last().rank - entries.first().rank else null
    val peak = entries.maxOfOrNull { it.rank }
    val low = entries.minOfOrNull { it.rank }
    val rate = if (gains.size + losses.size > 0) (gains.size * 100f / (gains.size + losses.size)).roundToInt() else null
    val perMatch = mean(deltas)
    val averageGain = mean(gains)
    val averageLoss = mean(losses)
    val bestStreak = longestStreak(deltas) { it > 0 }
    val worstStreak = longestStreak(deltas) { it < 0 }
    val count = entries.size
}

private val labelWidth = 120.dp
private val columnWidth = 84.dp

@Composable
private fun ComparisonTable(base: List<RankEntry>, season: Int, compare: Map<Int, List<RankEntry>>, s: Strings) {
    val cols = remember(base, compare) { listOf(SeasonStats(base)) + compare.values.map { SeasonStats(it) } }
    val colors = compareColorsFor(compare.keys)
    val scroll = rememberScrollState() // Commun à toutes les lignes : les colonnes défilent ensemble
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(labelWidth))
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            SeasonHead(season, Tone.gold, 3f, null)
            compare.keys.forEachIndexed { i, k -> SeasonHead(k, colors.getValue(k), 2f, compareDashFor(i)) }
        }
    }
    Rule()
    val num = { v: Int -> formatNum(v) }
    val times = { v: Int -> "×$v" }
    CompareRow(s.compTableFinal, cols.map { it.last }, scroll, num)
    CompareRow(s.compTableNet, cols.map { it.net }, scroll, ::signed)
    CompareRow(s.best, cols.map { it.peak }, scroll, num)
    CompareRow(s.worst, cols.map { it.low }, scroll, num)
    CompareRow(s.winRateLabel, cols.map { it.rate }, scroll, ::percent)
    CompareRow(s.compTableAvgMatch, cols.map { it.perMatch }, scroll, ::signed)
    CompareRow(s.avgGain, cols.map { it.averageGain }, scroll, ::signed)
    CompareRow(s.avgLoss, cols.map { it.averageLoss }, scroll, ::signed)
    CompareRow(s.bestWinStreakLabel, cols.map { it.bestStreak }, scroll, times)
    CompareRow(s.bestLoseStreakLabel, cols.map { it.worstStreak }, scroll, times, lowerIsBetter = true)
    CompareRow(s.matches, cols.map { it.count }, scroll, num, ranked = false)
    Text(s.compBestNote, style = Ui.caption, color = Tone.soft, modifier = Modifier.padding(top = Ui.sm))
}

/** En-tête de colonne : sert aussi de légende (même couleur et même trait que la courbe). */
@Composable
private fun SeasonHead(season: Int, color: Color, width: Float, dash: FloatArray?) {
    Row(Modifier.width(columnWidth), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 24.dp, height = 4.dp).drawBehind {
            val mid = size.height / 2
            drawLine(color, Offset(0f, mid), Offset(size.width, mid), width.dp.toPx(), pathEffect = dash?.let { d -> PathEffect.dashPathEffect(FloatArray(d.size) { d[it].dp.toPx() }) })
        })
        Text("  S$season", style = Ui.number, color = color)
    }
}

@Composable
private fun CompareRow(label: String, values: List<Int?>, scroll: ScrollState, format: (Int) -> String, lowerIsBetter: Boolean = false, ranked: Boolean = true) {
    val known = values.filterNotNull()
    val best = if (lowerIsBetter) known.minOrNull() else known.maxOrNull()
    val comparable = ranked && known.distinct().size > 1
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Ui.label, color = Tone.soft, modifier = Modifier.width(labelWidth))
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            values.forEach { v ->
                val wins = comparable && v == best
                // Meilleure valeur de la ligne : graisse et couleur, les autres restent en retrait
                Box(Modifier.width(columnWidth), contentAlignment = Alignment.CenterEnd) {
                    Text(
                        v?.let(format) ?: "—", style = if (wins) Ui.number else Ui.body.copy(fontWeight = FontWeight.Normal),
                        color = if (wins) Tone.ink else Tone.text, maxLines = 1, softWrap = false,
                        modifier = if (wins) Modifier.background(Tone.active, Ui.radius).padding(horizontal = 6.dp) else Modifier
                    )
                }
            }
        }
    }
    Rule()
}
