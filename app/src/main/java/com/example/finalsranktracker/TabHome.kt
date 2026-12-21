package com.example.finalsranktracker

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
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

@Composable
internal fun TabHome(
    entries: List<RankEntry>, previousSeasonEntries: List<RankEntry>?, season: Int, goal: Int?, goalPlace: Int?, profile: PlayerProfile?, news: NewsPage?, s: Strings,
    onAddMatch: () -> Unit, onImport: () -> Unit, onPickGoal: () -> Unit, onNews: (NewsPage) -> Unit, onOpenNews: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Ui.screenH).padding(top = Ui.sm, bottom = Ui.xl)) {
        if (entries.isEmpty()) {
            EmptyState(R.drawable.namatama_dashboard, s.noMatchThisSeason, s.addYourCurrentRank, s, onAddMatch, onImport)
        } else {
            val rank = entries.last().rank
            val deltas = remember(entries) { entries.map { it.rank }.zipWithNext { a, b -> b - a } }
            Panel {
                RankHero(rank, deltas.lastOrNull(), season, profile, s)
                KeyFigures(entries.size, deltas, isOngoing(season), s)
            }

            val now = System.currentTimeMillis()
            val session = remember(entries) { lastSession(entries) }
            if (session != null && now - session.end < 24 * 3_600_000L) {
                Spacer(Modifier.height(Ui.gap))
                SessionPanel(session, live = now - session.end < SESSION_GAP_MS, now = now, s = s)
            }
            val lossesInARow = deltas.asReversed().takeWhile { it < 0 }.size
            if (lossesInARow >= 3) {
                Spacer(Modifier.height(Ui.gap))
                TiltPanel(lossesInARow, s)
            }
            if (isOngoing(season) || goal != null) {
                Spacer(Modifier.height(Ui.gap))
                GoalPanel(entries, previousSeasonEntries, season, rank, goal, goalPlace, profile?.globalRank?.takeIf { it > 0 && season == CURRENT_SEASON }, s, onPickGoal)
            }
        }

        NewsSection(news, s, onNews, onOpenNews)
        Spacer(Modifier.height(Ui.gap))
        Row(
            Modifier.fillMaxWidth().panel().clickable(role = Role.Button) { uriHandler.openUri(DAVG25_URL) }.heightIn(min = 56.dp).padding(horizontal = Ui.lg),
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
    Column(Modifier.fillMaxWidth().panel().padding(Ui.lg), horizontalAlignment = Alignment.CenterHorizontally) {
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
    val rankName = rankNameFor(rank)
    val localName = getLocalizedRankName(rankName, s.isEnglish)
    // Nom, score et jauge sont faits de la matière du rang ; un reflet les traverse de temps en temps
    val material = rankMaterial(rankName)
    val glint = rememberGlint(rankName)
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
            // Nom du rang plus grand que les titres ; un nom long se réduit pour tenir à côté du logo
            FitText(
                localName.uppercase(), Ui.title.copy(fontSize = 36.sp, lineHeight = 40.sp), Tone.text,
                Modifier.rankSheen(material, localName) { glintAt(glint.value, 0f) }.padding(end = Ui.sm), brush = material.face // Marge : l'italique déborde
            )
            if (rankName == "Ruby" && globalRank != null && globalRank <= RUBY_PLACES) {
                // Ruby : la place au classement mondial passe devant le RS (si le profil importé la donne dans les 500)
                FitText("#" + formatNum(globalRank), Ui.hero, Tone.text, Modifier.rankSheen(material, "#$globalRank") { glintAt(glint.value, 0.15f) }, brush = material.face)
                Text(formatNum(shownRank) + " RS", style = Ui.number, color = Tone.soft)
            } else Row {
                FitText(
                    formatNum(shownRank), Ui.hero, Tone.text, Modifier.weight(1f, fill = false).alignByBaseline().rankSheen(material, formatNum(shownRank)) { glintAt(glint.value, 0.15f) },
                    brush = material.face
                )
                Text(
                    "RS", style = Ui.heading.copy(brush = material.face),
                    modifier = Modifier.alignByBaseline().padding(start = 6.dp).rankSheen(material, "RS") { glintAt(glint.value, 0.3f) }
                )
            }
            if (lastDelta != null) Delta(lastDelta, Ui.heading, suffix = s.lastMatch)
        }
        Emblem(rankLogoResFor(rank), 128.dp)
    }
    getProgressToNextRank(rank)?.let { (pct, remaining, next) ->
        Spacer(Modifier.height(Ui.lg))
        LeagueGauge(rankName, pct, s.rsToRank.format(formatNum(remaining), getLocalizedRankName(next, s.isEnglish)), material) { glintAt(glint.value, 0.45f) }
    }
    // Ruby : où le joueur se trouve dans le top 500, du 500e au n°1 (classement de la saison en cours seulement)
    if (rankName == "Ruby" && season == CURRENT_SEASON) rubyStanding(rank, globalRank)?.let {
        Spacer(Modifier.height(Ui.lg))
        RubyGauge(it, s, material) { glintAt(glint.value, 0.45f) }
    }
}

/** Les quatre paliers de la ligue (IV → I) : on voit le palier en cours et ce qui reste avant la ligue suivante. */
@Composable
private fun LeagueGauge(rankName: String, pct: Int, caption: String, material: RankMaterial, glint: () -> Float) =
    Gauge(4, 4 - (rankName.substringAfter(" ").toIntOrNull() ?: 4), pct / 100f, caption, percent(pct), material, glint)

/** Ruby : une seule jauge, du 500e à gauche au n°1 à droite. Au 500e, un éclat reste visible. */
@Composable
private fun RubyGauge(st: RubyStanding, s: Strings, material: RankMaterial, glint: () -> Float) = Gauge(
    1, 0, st.fraction.coerceAtLeast(0.02f), if (st.place == 1) s.rubyTop else s.rubyToTop.format(formatNum(st.toTop)),
    s.rubyPlace.format(formatNum(st.place)), material, glint
)

/** Jauge creusée dans la carte : [segments] paliers, les [done] premiers pleins, le suivant rempli à [target]. */
@Composable
private fun Gauge(segments: Int, done: Int, target: Float, caption: String, right: String, material: RankMaterial, glint: () -> Float) {
    val fill by animateFloatAsState(target, tween(500), label = "jauge")
    var px by remember { mutableStateOf(IntSize.Zero) }
    val gap = if (segments > 1) with(LocalDensity.current) { 3.dp.toPx() } else 0f
    val corner = with(LocalDensity.current) { 4.dp.toPx() }
    val carved = rememberCarvedBar(material, px, segments, gap, corner)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Canvas(Modifier.fillMaxWidth().height(12.dp).onSizeChanged { px = it }) {
            val w = (size.width - (segments - 1) * gap) / segments
            val groove = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.45f to Color.Transparent, 1f to Color.White.copy(alpha = 0.06f))
            val t = glint()
            repeat(segments) { i ->
                val left = i * (w + gap)
                val part = if (i < done) 1f else if (i == done) fill else 0f
                clipPath(Path().apply { addRoundRect(RoundRect(left, 0f, left + w, size.height, CornerRadius(corner))) }) {
                    // Rainure creusée dans la carte, puis le palier taillé dans la matière du rang ; les paliers passés restent plus discrets
                    drawRect(Tone.bar, Offset(left, 0f), Size(w, size.height))
                    drawRect(groove, Offset(left, 0f), Size(w, size.height))
                    if (part > 0f) clipRect(left, 0f, left + w * part, size.height) {
                        val a = if (i < done) 0.6f else 1f
                        if (carved != null) drawImage(carved, alpha = a)
                        else {
                            drawRect(material.bar, Offset(left, 0f), Size(w * part, size.height), alpha = a)
                            drawGrain(material, Offset(left, 0f), Size(w * part, size.height), alpha = 0.45f * a)
                        }
                        // Bout du remplissage : l'arête qui tombe dans la rainure
                        if (part < 1f) {
                            val end = left + w * part
                            val edge = 3.dp.toPx()
                            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f), startX = end - edge, endX = end), Offset(end - edge, 0f), Size(edge, size.height))
                        }
                        drawGlint(t, material.shine * a, band = 48.dp.toPx(), width = size.width)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(caption, style = Ui.label, color = Tone.text, modifier = Modifier.weight(1f))
            Text(right, style = Ui.label, color = Tone.soft)
        }
    }
}

@Composable
private fun KeyFigures(matchCount: Int, deltas: List<Int>, ongoing: Boolean, s: Strings) {
    // Part des matchs avec un gain de RS, matchs nuls exclus
    val decided = deltas.filter { it != 0 }
    val winRate = if (decided.isNotEmpty()) (decided.count { it > 0 } * 100f / decided.size).roundToInt() else null
    val last = deltas.lastOrNull() ?: 0
    val streak = deltas.asReversed().takeWhile { (it > 0 && last > 0) || (it < 0 && last < 0) }.size
    Spacer(Modifier.height(Ui.lg))
    Rule()
    Row(Modifier.fillMaxWidth().padding(top = Ui.md), horizontalArrangement = Arrangement.spacedBy(Ui.sm)) {
        Figure(s.winRateLabel, winRate?.let(::percent) ?: "—", Modifier.weight(1f))
        Figure(if (ongoing) s.winStreak else s.lastStreak, if (streak == 0) "—" else if (last > 0) s.gains(streak) else s.losses(streak), Modifier.weight(1f), color = if (streak >= 3) Tone.of(last) else Tone.text)
        Figure(s.matches, formatNum(matchCount), Modifier.weight(1f))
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
        Spacer(Modifier.width(Ui.md))
        Column(horizontalAlignment = Alignment.End) {
            Delta(session.net, Ui.figure)
            Text(s.gains(session.gains) + " · " + s.losses(session.losses), style = Ui.label, color = Tone.soft)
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
private fun GoalPanel(
    entries: List<RankEntry>, previous: List<RankEntry>?, season: Int, rank: Int, goal: Int?, goalPlace: Int?, globalRank: Int?,
    s: Strings, onPick: () -> Unit
) {
    val ctx = LocalContext.current
    // Simulation Monte-Carlo (docs/PREDICTION.md), hors du thread principal
    val history = remember(entries, previous, season) { if (isOngoing(season)) buildMatchHistory(entries, previous) else null }
    // Objectif de place : le score visé monte chaque jour avec le classement
    val track = rubyTrack
    val risePerDay = remember(goalPlace, track) { goalPlace?.let { placeRisePerDay(it, track) } }
    val pace = remember(entries) { matchesPerDay(entries) }
    val forecast by produceState<GoalForecast?>(null, history, goal, rank, risePerDay) {
        value = null
        if (history != null && goal != null && goal > rank) value = withContext(Dispatchers.Default) {
            val left = daysUntilSeasonEnd(ctx, season)?.let { d -> pace?.let { (it * d).toInt() } }
            // Montée du classement ramenée à un match, au rythme de jeu du joueur
            val rise = if (risePerDay != null && pace != null) risePerDay / pace else 0.0
            forecastGoal(history, rank, goal, loadRsCurve(ctx), matchesLeft = left, rise = rise)
        }
    }
    Row(
        Modifier.fillMaxWidth().panel().clickable(onClickLabel = if (goal == null && goalPlace == null) s.rankGoalPlaceholder else s.changeGoal, role = Role.Button, onClick = onPick)
            .padding(horizontal = Ui.lg, vertical = Ui.md).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (goal == null && goalPlace == null) {
            Text(s.rankGoalPlaceholder, style = Ui.heading, color = Tone.gold, modifier = Modifier.weight(1f))
        } else {
            val tier = goal?.takeIf { goalPlace == null }?.let(::goalTier) ?: "Ruby"
            // Une place est atteinte au score, ou à la place du profil importé si le joueur est Ruby
            val reached = goal != null && (rank >= goal || (goalPlace != null && globalRank != null && rank >= rubyRs && globalRank <= goalPlace))
            if (reached) Image(painterResource(R.drawable.namatama_objectif), null, Modifier.size(56.dp)) else Emblem(rankLogoForTier(tier), 56.dp)
            Spacer(Modifier.width(Ui.md))
            Column(Modifier.weight(1f)) {
                Text(s.goalTitle + " · " + (goalPlace?.let(s::placeGoalName) ?: getLocalizedRankName(tier, s.isEnglish)), style = Ui.heading, color = Tone.text)
                if (goal == null) Text("…", style = Ui.label, color = Tone.soft) // classement pas encore lu
                else if (reached) Text(s.rankGoalReached, style = Ui.body, color = Tone.gain)
                else {
                    Text(s.goalRemaining.format(formatNum(goal - rank)), style = Ui.body, color = Tone.text)
                    val f = forecast
                    val chance = f?.chanceBeforeSeasonEnd
                    // « Hors de portée » ne s'affiche que si les chances sont vraiment faibles : les deux phrases se contrediraient
                    if (f == null || f.median != null || chance == null || chance < 0.1) Text(
                        when {
                            history == null -> if (isOngoing(season)) s.forecastNotEnough else s.rankGoalNotEnoughData
                            f == null -> "…"
                            f.median == null -> s.goalUnlikely
                            // Jours : matchs estimés au rythme de jeu de la saison
                            else -> when (val days = pace?.let { kotlin.math.ceil(f.median / it).toInt().coerceAtLeast(1) }) {
                                null -> s.goalInMatches.format(f.median)
                                1 -> s.goalInMatchesDay.format(f.median)
                                else -> s.goalInMatchesDays.format(f.median, days)
                            }
                        },
                        style = Ui.label, color = if (f == null) Tone.soft else Tone.gold
                    )
                    chance?.let { Text(s.goalChance.format((it * 100).roundToInt()), style = Ui.label, color = Tone.text) }
                    if (goalPlace != null && risePerDay != null)
                        Text(s.placeRise.format(formatNum(goalPlace), formatNum(risePerDay.roundToInt())), style = Ui.label, color = Tone.soft)
                }
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Tone.soft)
    }
}

@Composable
internal fun GoalSheet(
    rank: Int?, goal: Int?, goalPlace: Int?, globalRank: Int?, board: List<Int>?, s: Strings,
    onSave: (Int) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit
) {
    val tiers = RANK_TIERS.filter { rank == null || it.first > rank }
    // Joueur Ruby : plus de rang au-dessus, les objectifs deviennent des places du classement
    val b = board.orEmpty()
    val r = rank ?: 0
    val places = if (rank == null || tiers.isNotEmpty() || b.isEmpty()) emptyList() else {
        val place = rubyStanding(r, globalRank, b)?.place ?: RUBY_PLACES
        GOAL_PLACES.filter { it < place && it <= b.size && b[it - 1] > r }
    }
    val track = rubyTrack
    AppSheet(s.pickATargetRank, onDismiss, action = { if (goal != null || goalPlace != null) TextAction(s.removeGoal, color = Tone.loss, onClick = onClear) }) {
        when {
            tiers.isNotEmpty() -> LazyColumn {
                items(tiers) { (threshold, name) ->
                    GoalChoice(
                        goalPlace == null && threshold == goal, rankLogoForTier(name), getLocalizedRankName(name, s.isEnglish),
                        if (name == "Ruby") (if (rubyKnown) s.rubyCutoff else s.rubyEstimate).format(formatNum(threshold)) else null,
                        if (rank != null) "+" + formatNum(threshold - rank) + " RS" else formatNum(threshold) + " RS"
                    ) { onSave(threshold) }
                }
            }
            places.isNotEmpty() -> LazyColumn {
                items(places) { p ->
                    GoalChoice(
                        goalPlace == p, rankLogoForTier("Ruby"), s.placeGoalName(p),
                        s.placeScore.format(formatNum(p), formatNum(b[p - 1]), formatNum(placeRisePerDay(p, track).roundToInt())),
                        "+" + formatNum(b[p - 1] - r) + " RS"
                    ) { onSave(placeGoalValue(p)) }
                }
            }
            else -> Text(s.rankGoalAlreadyMax, style = Ui.body, color = Tone.soft, modifier = Modifier.padding(vertical = Ui.lg))
        }
    }
}

@Composable
private fun GoalChoice(on: Boolean, logo: Int, title: String, caption: String?, right: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).background(if (on) Tone.active else androidx.compose.ui.graphics.Color.Transparent, Ui.radius)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Ui.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Emblem(logo, 40.dp)
        Spacer(Modifier.width(Ui.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ui.body, color = if (on) Tone.ink else Tone.text)
            if (caption != null) Text(caption, style = Ui.caption, color = if (on) Tone.ink else Tone.soft)
        }
        Text(right, style = Ui.number, color = if (on) Tone.ink else Tone.soft)
    }
}

// ── Actus : une carte, en bas. Le détail vit dans son propre écran. ──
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
    Spacer(Modifier.height(Ui.gap))
    Column(Modifier.fillMaxWidth().panel().clickable(onClickLabel = s.newsTitle, role = Role.Button, onClick = onOpen).padding(start = Ui.lg, end = Ui.lg, top = Ui.md)) {
        SectionTitle(s.newsTitle)
        NewsPreview(latest, s)
    }
}
