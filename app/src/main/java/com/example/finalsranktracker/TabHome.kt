package com.example.finalsranktracker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.finalsranktracker.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────
// Accueil : où j'en suis, où je vais, comment se passe la session
// ─────────────────────────────────────────────────────────────
private const val FORM_MATCHES = 20

@Composable
internal fun TabHome(
    entries: List<RankEntry>, previousSeasonEntries: List<RankEntry>?, season: Int, goal: Int?, profile: PlayerProfile?, news: NewsPage?, s: Strings,
    onAddMatch: () -> Unit, onImport: () -> Unit, onOpenStats: () -> Unit, onPickGoal: () -> Unit, onNews: (NewsPage) -> Unit, onOpenNews: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Ui.screenH).padding(top = Ui.sm, bottom = Ui.xl)) {
        if (entries.isEmpty()) {
            EmptyState(R.drawable.namatama_dashboard, s.noMatchThisSeason, s.addYourCurrentRank, s, onAddMatch, onImport)
        } else {
            val rank = entries.last().rank
            val deltas = remember(entries) { entries.map { it.rank }.zipWithNext { a, b -> b - a } }
            RankHero(rank, deltas.lastOrNull(), season, profile, s)
            KeyFigures(entries.size, deltas, s)
            if (deltas.isNotEmpty()) RecentForm(deltas.takeLast(FORM_MATCHES), s, onOpenStats)

            val now = System.currentTimeMillis()
            val session = remember(entries) { lastSession(entries) }
            if (session != null && now - session.end < 24 * 3_600_000L) {
                Spacer(Modifier.height(Ui.xl))
                SessionPanel(session, live = now - session.end < SESSION_GAP_MS, now = now, s = s)
            }
            val lossesInARow = deltas.asReversed().takeWhile { it < 0 }.size
            if (lossesInARow >= 3) {
                Spacer(Modifier.height(Ui.sm))
                TiltPanel(lossesInARow, s)
            }
            if (season == CURRENT_SEASON || goal != null) {
                Spacer(Modifier.height(Ui.sm))
                GoalPanel(entries, previousSeasonEntries, season, rank, goal, s, onPickGoal)
            }
        }

        NewsSection(news, s, onNews, onOpenNews)
        Spacer(Modifier.height(Ui.lg))
        Rule()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { uriHandler.openUri(DAVG25_URL) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.top10kLabel, style = Ui.body, color = Tone.text, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Tone.soft)
        }
    }
}

/** Saison sans match, commun aux trois onglets : ce qui manque et les deux façons d'y remédier. */
@Composable
internal fun EmptyState(image: Int, title: String, text: String?, s: Strings, onAddMatch: () -> Unit, onImport: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = Ui.lg), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(image), null, Modifier.size(168.dp))
        Spacer(Modifier.height(Ui.lg))
        Text(title, style = Ui.title, color = Tone.text, textAlign = TextAlign.Center)
        if (text != null) {
            Spacer(Modifier.height(Ui.sm))
            Text(text, style = Ui.read, color = Tone.soft, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(Ui.xl))
        PrimaryButton(s.enterMyScore, Modifier.fillMaxWidth(), onClick = onAddMatch)
        Spacer(Modifier.height(Ui.sm))
        SecondaryButton(s.emptyHomeImportBtn, Modifier.fillMaxWidth(), onClick = onImport)
    }
}

@Composable
private fun RankHero(rank: Int, lastDelta: Int?, season: Int, profile: PlayerProfile?, s: Strings) {
    val globalRank = profile?.globalRank?.takeIf { it > 0 && season == CURRENT_SEASON }
    val rankName = rankNameFor(rank, globalRank)
    val localName = getLocalizedRankName(rankName, s.isEnglish)
    // Le compteur ne défile que si le score change sous les yeux (match ajouté), jamais à l'ouverture
    val shownRank by animateIntAsState(rank, tween(500), label = "rs")

    if (profile != null && profile.name.isNotBlank()) {
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Text(profile.name, style = Ui.body, color = Tone.soft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (globalRank != null) {
                Text("   #" + formatNum(globalRank), style = Ui.number, color = Tone.text, modifier = Modifier.semantics { contentDescription = s.worldRank.format(formatNum(globalRank)) })
                profile.rankChange?.takeIf { it != 0 }?.let { Spacer(Modifier.width(Ui.sm)); Delta(it, Ui.label) }
            }
        }
        Spacer(Modifier.height(Ui.sm))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (season == CURRENT_SEASON) s.currentRankLabel else s.finalRank, style = Ui.label, color = Tone.soft)
            Text(localName.uppercase(), style = Ui.title, color = rankTone(rankName))
            if (rankName == "Ruby" && globalRank != null) {
                // Ruby : le classement mondial fait le rang, pas le RS
                FitText("#" + formatNum(globalRank), Ui.hero, Tone.text)
                Text(formatNum(shownRank) + " RS", style = Ui.number, color = Tone.soft)
            } else Row {
                FitText(formatNum(shownRank), Ui.hero, Tone.text, Modifier.weight(1f, fill = false).alignByBaseline())
                Text(" RS", style = Ui.heading, color = Tone.soft, modifier = Modifier.alignByBaseline())
            }
            if (lastDelta != null) Delta(lastDelta, Ui.number.copy(fontSize = 20.sp), suffix = s.lastMatch)
        }
        Image(painterResource(rankLogoResFor(rank, globalRank)), null, Modifier.size(128.dp))
    }
    getProgressToNextRank(rank, globalRank)?.let { (pct, remaining, next) ->
        Spacer(Modifier.height(Ui.lg))
        LeagueGauge(rankName, pct, s.rsToRank.format(formatNum(remaining), getLocalizedRankName(next, s.isEnglish)))
    }
}

/** Les quatre paliers de la ligue (IV → I) : on voit le palier en cours et ce qui reste avant la ligue suivante. */
@Composable
private fun LeagueGauge(rankName: String, pct: Int, caption: String) {
    val done = 4 - (rankName.substringAfter(" ").toIntOrNull() ?: 4)
    val fill by animateFloatAsState(pct / 100f, tween(500), label = "palier")
    val color = rankTone(rankName)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(4) { i ->
                Box(Modifier.weight(1f).height(10.dp).background(Tone.raised)) {
                    val part = if (i < done) 1f else if (i == done) fill else 0f
                    if (part > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(part).background(color.copy(alpha = if (i < done) 0.55f else 1f)))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(caption, style = Ui.label, color = Tone.text, modifier = Modifier.weight(1f))
            Text(percent(pct), style = Ui.label, color = Tone.soft)
        }
    }
}

@Composable
private fun KeyFigures(matchCount: Int, deltas: List<Int>, s: Strings) {
    // Part des matchs gagnés (RS en hausse), matchs nuls exclus
    val decided = deltas.filter { it != 0 }
    val winRate = if (decided.isNotEmpty()) (decided.count { it > 0 } * 100f / decided.size).roundToInt() else null
    val last = deltas.lastOrNull() ?: 0
    val streak = deltas.asReversed().takeWhile { (it > 0 && last > 0) || (it < 0 && last < 0) }.size
    Spacer(Modifier.height(Ui.lg))
    Rule()
    Row(Modifier.fillMaxWidth().padding(vertical = Ui.md), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        Figure(s.winRateLabel, winRate?.let(::percent) ?: "—", Modifier.weight(1f))
        Figure(s.winStreak, if (streak > 0) "$streak " + (if (last > 0) s.winShort else s.lossShort) else "—", Modifier.weight(1f), color = if (streak >= 3) Tone.of(last) else Tone.text)
        Figure(s.matches, formatNum(matchCount), Modifier.weight(1f))
    }
    Rule()
}

@Composable
private fun RecentForm(deltas: List<Int>, s: Strings, onOpenStats: () -> Unit) {
    val net = deltas.sum()
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = s.tabStats, role = Role.Button, onClick = onOpenStats)
            .semantics(mergeDescendants = true) {}.padding(vertical = Ui.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (deltas.size > 1) s.formTitle.format(deltas.size) else s.lastMatch.replaceFirstChar { it.uppercase() }, style = Ui.body, color = Tone.text, modifier = Modifier.weight(1f))
            Delta(net)
            Text(" RS", style = Ui.label, color = Tone.soft)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Tone.soft)
        }
        Spacer(Modifier.height(Ui.sm))
        FormChart(deltas)
    }
}

@Composable
private fun SessionPanel(session: GameSession, live: Boolean, now: Long, s: Strings) {
    val whenText = sessionWhen(session.start, now, s)
    Row(Modifier.fillMaxWidth().panel().semantics(mergeDescendants = true) {}.padding(Ui.lg), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (live) { Box(Modifier.size(8.dp).background(Tone.gain, CircleShape)); Spacer(Modifier.width(Ui.sm)) }
                Text(if (live) s.sessionLive else s.sessionLast, style = Ui.heading, color = Tone.text)
            }
            Text(if (session.matches == 1) s.sessionOneMatch.format(whenText) else s.sessionMatches.format(session.matches, whenText), style = Ui.label, color = Tone.soft)
        }
        Column(horizontalAlignment = Alignment.End) {
            Delta(session.net, Ui.figure)
            Text(s.sessionRecord.format(session.wins, session.losses), style = Ui.label, color = Tone.soft)
        }
    }
}

@Composable
private fun TiltPanel(losses: Int, s: Strings) {
    Row(Modifier.fillMaxWidth().panel().semantics(mergeDescendants = true) {}.padding(horizontal = Ui.lg, vertical = Ui.md), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.namatama_stop), null, Modifier.size(52.dp))
        Spacer(Modifier.width(Ui.md))
        Column(Modifier.weight(1f)) {
            Text(s.tiltWarning, style = Ui.heading, color = Tone.warn)
            Text(s.lossesInARow.format(losses), style = Ui.label, color = Tone.text)
        }
    }
}

@Composable
private fun GoalPanel(entries: List<RankEntry>, previous: List<RankEntry>?, season: Int, rank: Int, goal: Int?, s: Strings, onPick: () -> Unit) {
    val ctx = LocalContext.current
    // Simulation Monte-Carlo (docs/PREDICTION.md), hors du thread principal
    val history = remember(entries, previous, season) { if (season == CURRENT_SEASON) buildMatchHistory(entries, previous) else null }
    val forecast by produceState<GoalForecast?>(null, history, goal, rank) {
        value = null
        if (history != null && goal != null && goal > rank) value = withContext(Dispatchers.Default) {
            val pace = matchesPerDay(entries)
            val left = daysUntilSeasonEnd(ctx)?.let { d -> pace?.let { (it * d).toInt() } }
            forecastGoal(history, rank, goal, loadRsCurve(ctx), matchesLeft = left)
        }
    }
    Row(
        Modifier.fillMaxWidth().panel().clickable(onClickLabel = if (goal == null) s.rankGoalPlaceholder else s.changeGoal, role = Role.Button, onClick = onPick)
            .padding(horizontal = Ui.lg, vertical = Ui.md).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (goal == null) {
            Text(s.rankGoalPlaceholder, style = Ui.body, color = Tone.gold, modifier = Modifier.weight(1f))
        } else {
            val tier = RANK_TIERS.lastOrNull { goal >= it.first }?.second ?: rankNameFor(goal)
            val reached = rank >= goal
            Image(painterResource(if (reached) R.drawable.namatama_objectif else rankLogoForTier(tier)), null, Modifier.size(56.dp))
            Spacer(Modifier.width(Ui.md))
            Column(Modifier.weight(1f)) {
                Text(s.goalTitle + " · " + getLocalizedRankName(tier, s.isEnglish), style = Ui.heading, color = Tone.text)
                if (reached) Text(s.rankGoalReached, style = Ui.body, color = Tone.gain)
                else {
                    Text(s.goalRemaining.format(formatNum(goal - rank)), style = Ui.body, color = Tone.text)
                    val f = forecast
                    val chance = f?.chanceBeforeSeasonEnd
                    // « Hors de portée » ne s'affiche que si les chances sont vraiment faibles : les deux phrases se contrediraient
                    if (f == null || f.median != null || chance == null || chance < 0.1) Text(
                        when {
                            history == null -> if (season == CURRENT_SEASON) s.forecastNotEnough else s.rankGoalNotEnoughData
                            f == null -> "…"
                            f.median == null -> s.goalUnlikely
                            f.high != null -> s.goalRange.format(f.low ?: f.median, f.median, f.high)
                            else -> s.goalRangeOpen.format(f.median)
                        },
                        style = Ui.label, color = Tone.soft
                    )
                    chance?.let { Text(s.goalChance.format((it * 100).roundToInt()), style = Ui.label, color = Tone.soft) }
                }
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Tone.soft)
    }
}

@Composable
internal fun GoalSheet(rank: Int?, goal: Int?, s: Strings, onSave: (Int) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val tiers = RANK_TIERS.filter { rank == null || it.first > rank }
    AppSheet(s.pickATargetRank, onDismiss, action = { if (goal != null) TextAction(s.removeGoal, color = Tone.loss, onClick = onClear) }) {
        if (tiers.isEmpty()) Text(s.rankGoalAlreadyMax, style = Ui.body, color = Tone.soft, modifier = Modifier.padding(vertical = Ui.lg))
        else LazyColumn {
            items(tiers) { (threshold, name) ->
                val on = threshold == goal
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).background(if (on) Tone.active else androidx.compose.ui.graphics.Color.Transparent, Ui.radius)
                        .clickable(role = Role.Button) { onSave(threshold) }.padding(horizontal = Ui.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(painterResource(rankLogoForTier(name)), null, Modifier.size(40.dp))
                    Spacer(Modifier.width(Ui.md))
                    Text(getLocalizedRankName(name, s.isEnglish), style = Ui.body, color = if (on) Tone.ink else Tone.text, modifier = Modifier.weight(1f))
                    Text(if (rank != null) "+" + formatNum(threshold - rank) + " RS" else formatNum(threshold) + " RS", style = Ui.number, color = if (on) Tone.ink else Tone.soft)
                }
            }
        }
    }
}

// ── Actus : une ligne, en bas. Le détail vit dans son propre écran. ──
@Composable
private fun NewsSection(news: NewsPage?, s: Strings, onNews: (NewsPage) -> Unit, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        // Actus enregistrées d'abord, puis vérification en ligne à chaque retour dans l'app (cache de 15 min)
        if (news == null) withContext(Dispatchers.IO) { loadCachedNews(ctx) }?.let(onNews)
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            withContext(Dispatchers.IO) { refreshNews(ctx) }?.let(onNews)
        }
    }
    val latest = news?.articles?.firstOrNull() ?: return
    Spacer(Modifier.height(Ui.section))
    SectionTitle(s.newsTitle)
    Spacer(Modifier.height(Ui.xs))
    NewsPreview(latest, s, onOpen)
}
