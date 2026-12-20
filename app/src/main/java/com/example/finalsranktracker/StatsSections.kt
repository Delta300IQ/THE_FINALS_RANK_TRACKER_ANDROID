package com.example.finalsranktracker

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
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
    val today = epochDay(System.currentTimeMillis())
    val cell = 28.dp // Case de 24 dp et 2 dp de marge tactile tout autour

    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 24.dp)) {
            (if (s.isEnglish) DAY_LABELS_EN else DAY_LABELS_FR).forEach {
                Box(Modifier.height(cell).padding(end = Ui.sm), contentAlignment = Alignment.CenterStart) { Text(it, style = Ui.caption, color = Tone.soft) }
            }
        }
        // Le mois le plus récent d'abord ; la colonne des jours reste visible
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState(Int.MAX_VALUE)), horizontalArrangement = Arrangement.spacedBy(Ui.lg)) {
            months.forEach { (year, month) ->
                val first = remember(year, month) { Calendar.getInstance().apply { clear(); set(year, month, 1) } }
                val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // 0 = lundi
                val count = first.getActualMaximum(Calendar.DAY_OF_MONTH)
                Column {
                    Text(monthName.format(first.time).replaceFirstChar { it.uppercase() }, style = Ui.label, color = Tone.text, maxLines = 1, modifier = Modifier.height(24.dp))
                    Row {
                        repeat((count + offset + 6) / 7) { week ->
                            Column {
                                repeat(7) { d ->
                                    val dom = week * 7 + d - offset + 1
                                    val millis = remember(year, month, dom) { Calendar.getInstance().apply { clear(); set(year, month, dom, 12, 0) }.timeInMillis }
                                    val key = epochDay(millis)
                                    // Les jours à venir restent vides : ce ne sont pas des jours sans match
                                    if (dom !in 1..count || key > today) Spacer(Modifier.size(cell)) else {
                                        val day = days[key]
                                        val on = picked?.first == key
                                        val label = longDate.format(Date(millis)) + " : " + (if (day == null) s.legendNone else "${day.matches} ${s.matches}, ${signed(day.net)} RS")
                                        val fill = when {
                                            day == null -> Tone.panel
                                            day.net == 0 -> Tone.raised
                                            else -> lerp(Tone.raised, Tone.of(day.net), 0.3f + 0.7f * abs(day.net) / top)
                                        }
                                        Box(
                                            Modifier.size(cell)
                                                .semantics { contentDescription = label; this.selected = on }
                                                .clickable(role = Role.Button) { picked = if (on) null else key to millis }
                                                .padding(2.dp).background(fill, Ui.radius)
                                                .then(if (on) Modifier.border(2.dp, Tone.active, Ui.radius) else Modifier)
                                                .drawBehind { if (day != null && day.net < 0) lossMark() }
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
    Spacer(Modifier.height(Ui.md))
    // Légende, remplacée par le détail du jour touché
    Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.CenterStart) {
        val p = picked
        if (p == null) Row(horizontalArrangement = Arrangement.spacedBy(Ui.lg)) {
            Legend(Tone.gain, s.gainWord)
            Legend(Tone.loss, s.lossWord, loss = true)
            Legend(Tone.panel, s.legendNone)
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            val day = days[p.first]
            Text(
                longDate.format(Date(p.second)).replaceFirstChar { it.uppercase() } + " · " + (if (day == null) s.legendNone else "${day.matches} " + s.matches.lowercase()),
                style = Ui.body, color = Tone.text
            )
            if (day != null) {
                Spacer(Modifier.width(Ui.md))
                Delta(day.net)
            }
        }
    }
}

/** Trait « − » des jours perdants : lisible sans distinguer le rouge du vert. */
private fun DrawScope.lossMark() =
    drawRect(Tone.base, Offset(size.width * 0.28f, size.height / 2 - 1.dp.toPx()), Size(size.width * 0.44f, 2.dp.toPx()))

@Composable
private fun Legend(color: Color, text: String, loss: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp).background(color, Ui.radius).drawBehind { if (loss) lossMark() })
        Spacer(Modifier.width(6.dp))
        Text(text, style = Ui.caption, color = Tone.soft)
    }
}

// ── Comparaison de saisons, repliée par défaut ──────────────
private val intSetSaver = listSaver<Set<Int>, Int>(save = { it.toList() }, restore = { it.toSet() })

@Composable
internal fun CompareSection(entries: List<RankEntry>, season: Int, allSeasons: Map<Int, List<RankEntry>>, s: Strings) {
    var open by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable(stateSaver = intSetSaver) { mutableStateOf(emptySet()) }
    val others = allSeasons.filter { it.key != season && it.value.isNotEmpty() }.keys.sorted()
    Spacer(Modifier.height(Ui.section))
    Rule()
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
    if (!open) {
        Rule()
        return
    }
    if (others.isEmpty()) {
        Text(s.compareSeasonsNoOthers, style = Ui.read, color = Tone.soft)
        return
    }
    val shown = picked.filter { it in others }.toSet()
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        others.forEach { n -> Chip(s.season + " $n", n in shown) { picked = if (n in shown) shown - n else shown + n } }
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
                        v?.let(format) ?: "—", style = if (wins) Ui.number else Ui.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
                        color = if (wins) Tone.ink else Tone.text, maxLines = 1, softWrap = false,
                        modifier = if (wins) Modifier.background(Tone.active, Ui.radius).padding(horizontal = 6.dp) else Modifier
                    )
                }
            }
        }
    }
    Rule()
}
