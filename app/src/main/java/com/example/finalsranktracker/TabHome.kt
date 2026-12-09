package com.example.finalsranktracker

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.ui.IconTile
import com.example.finalsranktracker.ui.LinkRow
import com.example.finalsranktracker.ui.PrimaryButton
import com.example.finalsranktracker.ui.Ui
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun TabHome(
    currentSeasonEntries: List<RankEntry>, currentRank: Int?, animatedRankScore: Int, animatedRankBrush: Brush,
    rankGoals: Map<Int, Int>, selectedSeason: Int, isEnglish: Boolean, isDarkMode: Boolean, palette: Palette, s: Strings,
    playerProfile: PlayerProfile?, onSaveGoal: (Int) -> Unit, onClearGoal: () -> Unit, onEditClick: (Int) -> Unit,
    onDeleteClick: (Int) -> Unit, onNavigateToHistory: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val previousRank = if (currentSeasonEntries.size > 1) currentSeasonEntries[currentSeasonEntries.size - 2].rank else null
    val delta = if (currentRank != null && previousRank != null) currentRank - previousRank else null

    val deltas = remember(currentSeasonEntries) { currentSeasonEntries.map { it.rank }.zipWithNext { a, b -> b - a } }
    val winStreak = remember(deltas) { deltas.asReversed().takeWhile { it > 0 }.size }
    // Win rate = part des matchs gagnés (RS en hausse), et non plus la part des RS gagnés
    val winRate = remember(deltas) {
        val decided = deltas.filter { it != 0 }
        if (decided.isNotEmpty()) ((decided.count { it > 0 }.toFloat() / decided.size) * 100).roundToInt() else null
    }

    var showGoalSelector by remember { mutableStateOf(false) }
    val goalValue = rankGoals[selectedSeason]
    val estimatedMatchesToGoal = remember(goalValue, currentRank, currentSeasonEntries) {
        if (goalValue != null && currentRank != null && goalValue > currentRank) estimateMatchesToGoal(currentSeasonEntries, currentRank, goalValue) else null
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {

        if (currentSeasonEntries.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(Ui.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painter = painterResource(id = R.drawable.namatama_dashboard), contentDescription = null, modifier = Modifier.size(180.dp))
                Spacer(modifier = Modifier.height(Ui.lg))
                Text(
                    text = stringsFor(isEnglish).noMatchThisSeason,
                    style = Ui.headline, color = palette.textPrimary, textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Ui.xs))
                Text(
                    text = stringsFor(isEnglish).addYourCurrentRank,
                    style = Ui.body.copy(fontWeight = FontWeight.Normal), color = palette.textMuted, textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(Ui.lg))
                PrimaryButton(text = s.emptyHomeImportBtn, accent = palette.accent, modifier = Modifier.fillMaxWidth(), onClick = onNavigateToHistory)
            }
        } else {
            CurrentRankCard(currentRank, playerProfile?.globalRank, animatedRankScore, animatedRankBrush, delta, winRate, winStreak, currentSeasonEntries.size, palette, s, isEnglish)

            val tiltCount = deltas.asReversed().takeWhile { it < 0 }.size
            if (tiltCount >= 3) {
                Spacer(modifier = Modifier.height(Ui.md))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(palette.surface, Ui.radius)
                        .border(1.dp, palette.red.copy(alpha = 0.6f), Ui.radius)
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(palette.red))
                    Row(modifier = Modifier.padding(Ui.md), verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(id = R.drawable.namatama_stop), contentDescription = null, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(Ui.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = stringsFor(isEnglish).tiltWarning, style = Ui.label, color = palette.red)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringsFor(isEnglish).lossesInARow.format(tiltCount),
                                style = Ui.body.copy(fontWeight = FontWeight.Normal, fontSize = 15.sp), color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            // ── Session de jeu (dernières 24 h) ──
            val now = System.currentTimeMillis()
            val session = remember(currentSeasonEntries) { lastSession(currentSeasonEntries) }
            if (session != null && now - session.end < 24 * 3_600_000L) {
                Spacer(modifier = Modifier.height(Ui.md))
                SessionCard(session, live = now - session.end < SESSION_GAP_MS, now = now, palette = palette, isEnglish = isEnglish)
            }

            // ── Fin de saison ──
            val context = androidx.compose.ui.platform.LocalContext.current
            val daysLeft = remember(selectedSeason) { if (selectedSeason == CURRENT_SEASON) daysUntilSeasonEnd(context) else null }
            if (daysLeft != null && daysLeft <= 30) {
                Spacer(modifier = Modifier.height(Ui.md))
                Row(
                    modifier = Modifier.fillMaxWidth().background(Ui.ink, Ui.radius).padding(horizontal = Ui.lg, vertical = Ui.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).background(if (daysLeft <= 7) palette.red else palette.accent, androidx.compose.foundation.shape.CircleShape))
                    Spacer(Modifier.width(Ui.md))
                    Text(stringsFor(isEnglish).seasonEndsIn.format(daysLeft), style = Ui.body, color = palette.textPrimary)
                }
            }

            // ── Objectif de rang ──
            Spacer(modifier = Modifier.height(Ui.xl))
            SectionLabel(s.rankGoalTitle, palette, forceWhite = true, largeText = true)
            Spacer(modifier = Modifier.height(Ui.sm))
            Column(modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(Ui.lg)) {
                if (goalValue == null || showGoalSelector) {
                    val qualifyingTiers = RANK_TIERS.filter { currentRank == null || it.first > currentRank }
                    if (!showGoalSelector) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = Ui.touch).clickable(role = Role.Button) { showGoalSelector = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.rankGoalPlaceholder, style = Ui.body, color = palette.accent, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.accent)
                        }
                    } else if (qualifyingTiers.isEmpty()) {
                        Text(s.rankGoalAlreadyMax, style = Ui.body, color = palette.textMuted)
                    } else {
                        Text(stringsFor(isEnglish).pickATargetRank, style = Ui.caption, color = palette.textMuted)
                        Spacer(Modifier.height(Ui.sm))
                        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                            qualifyingTiers.forEach { (threshold, name) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Ui.touch)
                                        .clickable(role = Role.Button) { onSaveGoal(threshold); showGoalSelector = false }
                                        .padding(horizontal = Ui.xs),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(painter = painterResource(id = rankLogoForTier(name)), contentDescription = null, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(Ui.md))
                                    Text(getLocalizedRankName(name, isEnglish), style = Ui.body, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                    Text("${formatNum(threshold)} RS", style = Ui.number.copy(fontSize = 15.sp), color = palette.textMuted)
                                }
                                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border.copy(alpha = 0.4f)))
                            }
                        }
                        Spacer(Modifier.height(Ui.sm))
                        Text(
                            s.cancelWord, style = Ui.label, color = palette.textMuted,
                            modifier = Modifier.clickable(role = Role.Button) { showGoalSelector = false }.padding(vertical = Ui.md)
                        )
                    }
                } else {
                    val goalTierName = RANK_TIERS.lastOrNull { goalValue >= it.first }?.second ?: rankNameFor(goalValue)
                    val goalRankName = getLocalizedRankName(goalTierName, isEnglish)
                    val isReached = currentRank != null && currentRank >= goalValue
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (isReached || (currentRank != null && currentRank >= 55000)) {
                            Image(painter = painterResource(id = R.drawable.namatama_objectif), contentDescription = null, modifier = Modifier.size(64.dp))
                        } else {
                            Image(painter = painterResource(id = rankLogoForTier(goalTierName)), contentDescription = null, modifier = Modifier.size(64.dp))
                        }
                        Spacer(Modifier.width(Ui.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goalRankName.uppercase(), style = Ui.headline, color = palette.textPrimary)
                            Text("${formatNum(goalValue)} RS", style = Ui.number.copy(fontSize = 15.sp), color = palette.textMuted)
                            Spacer(modifier = Modifier.height(Ui.xs))
                            when {
                                isReached -> Text(s.rankGoalReached, style = Ui.body, color = palette.green)
                                estimatedMatchesToGoal != null -> {
                                    val matchesPerDay = if (currentSeasonEntries.size > 1) {
                                        val days = (currentSeasonEntries.last().timestamp - currentSeasonEntries.first().timestamp) / (1000.0 * 60 * 60 * 24)
                                        if (days >= 0.1) currentSeasonEntries.size / days else 0.0
                                    } else 0.0
                                    val dateStr = if (matchesPerDay > 0.5) {
                                        val daysRem = (estimatedMatchesToGoal / matchesPerDay).roundToInt()
                                        if (daysRem == 0) " · " + stringsFor(isEnglish).today2
                                        else " · ~$daysRem " + if (isEnglish) (if (daysRem > 1) "days" else "day") else (if (daysRem > 1) "jours" else "jour")
                                    } else ""
                                    Text(
                                        text = (stringsFor(isEnglish).matchesToGo.format(estimatedMatchesToGoal)) + dateStr,
                                        style = Ui.body, color = palette.accent
                                    )
                                }
                                else -> Text(s.rankGoalNotEnoughData, style = Ui.caption, color = palette.textMuted)
                            }
                        }
                        Column {
                            IconTile(icon = Icons.Filled.Edit, contentDescription = stringsFor(isEnglish).changeGoal, tint = palette.cyan, bordered = false, onClick = { showGoalSelector = true })
                            IconTile(icon = Icons.Filled.Close, contentDescription = stringsFor(isEnglish).removeGoal, tint = palette.textMuted, bordered = false, onClick = onClearGoal)
                        }
                    }
                }
            }

            // ── Tendance récente ──
            Spacer(modifier = Modifier.height(Ui.xl))
            SectionLabel(stringsFor(isEnglish).last10Matches, palette, forceWhite = true, largeText = true)
            Spacer(modifier = Modifier.height(Ui.sm))
            val sparklineEntries = remember(currentSeasonEntries) { currentSeasonEntries.takeLast(10) }
            if (sparklineEntries.size >= 2) {
                val net = sparklineEntries.last().rank - sparklineEntries.first().rank
                Column(modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(Ui.lg)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatSigned(net), style = Ui.number.copy(fontSize = 24.sp), color = if (net >= 0) palette.green else palette.red)
                        Spacer(Modifier.width(Ui.sm))
                        Text("RS", style = Ui.caption, color = palette.textMuted, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    Spacer(Modifier.height(Ui.sm))
                    Box(modifier = Modifier.fillMaxWidth().height(96.dp)) {
                        SparklineChart(entries = sparklineEntries, palette = palette)
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(Ui.lg), contentAlignment = Alignment.Center) {
                    Text(stringsFor(isEnglish).playOneMoreMatch, style = Ui.body, color = palette.textMuted)
                }
            }

            Spacer(modifier = Modifier.height(Ui.xl))
            LinkRow(text = s.patchNotesLabel, icon = Icons.AutoMirrored.Filled.KeyboardArrowRight) { uriHandler.openUri("https://www.reachthefinals.com/patchnotes") }

            // Résumé de la dernière mise à jour (site officiel, mis en cache 6 h)
            val patchContext = androidx.compose.ui.platform.LocalContext.current
            var patch by remember { mutableStateOf(loadCachedPatch(patchContext)) }
            LaunchedEffect(Unit) {
                val fresh = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { fetchLatestPatch(patchContext) }
                if (fresh != null) patch = fresh
            }
            patch?.let { pn ->
                Spacer(modifier = Modifier.height(Ui.sm))
                PatchSummaryCard(pn, palette, isEnglish) { uriHandler.openUri(pn.url) }
            }
            Spacer(modifier = Modifier.height(Ui.sm))
            LinkRow(text = s.top10kLabel, icon = Icons.AutoMirrored.Filled.KeyboardArrowRight) { uriHandler.openUri(DAVG25_URL) }
        }
    }
}

@Composable
internal fun CurrentRankCard(
    currentRank: Int?, globalRank: Int?, animatedRankScore: Int, rankBrush: Brush, delta: Int?,
    winRate: Int?, winStreak: Int, matchCount: Int, palette: Palette, s: Strings, isEnglish: Boolean
) {
    val rankName = rankNameFor(currentRank ?: 0, globalRank)
    val isRuby = rankName == "Ruby"
    val progressInfo = currentRank?.let { getProgressToNextRank(it, globalRank) }

    Column(modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(Ui.lg)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(s.currentRankLabel, style = Ui.label, color = palette.textMuted)
                Text(
                    getLocalizedRankName(rankName, isEnglish).uppercase(),
                    style = Ui.headline.copy(fontSize = 24.sp, fontStyle = FontStyle.Italic, brush = rankBrush)
                )
                Spacer(Modifier.height(Ui.xs))
                if (isRuby && globalRank != null) {
                    Text("#${formatNum(globalRank)}", style = Ui.display.copy(brush = rankBrush))
                    Text("${formatNum(currentRank)} RS", style = Ui.number, color = palette.textMuted)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatNum(animatedRankScore), style = Ui.display.copy(brush = rankBrush))
                        Spacer(Modifier.width(Ui.xs))
                        Text("RS", style = Ui.label, color = palette.textMuted, modifier = Modifier.padding(bottom = 8.dp))
                    }
                }
                if (delta != null) {
                    Text(
                        text = (if (delta >= 0) "▲ +" else "▼ −") + formatNum(abs(delta)) + stringsFor(isEnglish).lastMatch,
                        style = Ui.number.copy(fontSize = 15.sp),
                        color = if (delta >= 0) palette.green else palette.red
                    )
                }
            }
            if (currentRank != null) {
                Image(painter = painterResource(id = rankLogoResFor(currentRank, globalRank)), contentDescription = getLocalizedRankName(rankName, isEnglish), modifier = Modifier.size(116.dp))
            }
        }

        // Progression vers le rang suivant
        if (progressInfo != null) {
            val (pct, remaining, nextName) = progressInfo
            val animatedPct by animateFloatAsState(pct / 100f, tween(700, easing = FastOutSlowInEasing), label = "RankProgress")
            Spacer(Modifier.height(Ui.md))
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(Ui.radius).background(Color.White.copy(alpha = 0.12f))) {
                Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animatedPct).background(rankColorsFor(rankName).barBrush))
            }
            Spacer(Modifier.height(Ui.xs))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${formatNum(remaining)} RS ${s.nextRankPrefix} ${getLocalizedRankName(nextName, isEnglish)}",
                    style = Ui.caption, color = palette.textMuted, modifier = Modifier.weight(1f)
                )
                Text("$pct %", style = Ui.number.copy(fontSize = 13.sp), color = palette.textMuted)
            }
        }

        // Chiffres clés
        Spacer(Modifier.height(Ui.md))
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.border.copy(alpha = 0.5f)))
        Spacer(Modifier.height(Ui.md))
        Row(modifier = Modifier.fillMaxWidth()) {
            KeyFigure(label = s.winRateLabel, value = winRate?.let { "$it %" } ?: "—", color = palette.textPrimary, modifier = Modifier.weight(1f))
            KeyFigure(
                label = stringsFor(isEnglish).winStreak,
                value = if (winStreak >= 2) "×$winStreak" else "—",
                color = if (winStreak >= 3) palette.accent else palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            KeyFigure(label = s.matches, value = matchCount.toString(), color = palette.textPrimary, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun KeyFigure(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label.uppercase(), style = Ui.caption.copy(letterSpacing = 1.sp), color = Ui.idle)
        Text(value, style = Ui.number.copy(fontSize = 22.sp), color = color)
    }
}

@Composable
internal fun SparklineChart(entries: List<RankEntry>, palette: Palette) {
    if (entries.isEmpty()) return
    val min = entries.minOf { it.rank }.toFloat()
    val max = entries.maxOf { it.rank }.toFloat()
    val pad = maxOf((max - min) * 0.15f, 50f)
    val dMin = (min - pad).coerceAtLeast(0f)
    val dMax = max + pad
    val span = (dMax - dMin).coerceAtLeast(1f)

    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stepX = w / (entries.size - 1).coerceAtLeast(1)
        fun y(v: Float) = h - ((v - dMin) / span * h)
        fun x(i: Int) = stepX * i

        val pointColors = entries.mapIndexed { i, p ->
            if (i == 0) palette.cyan
            else if (p.rank >= entries[i - 1].rank) palette.green else palette.red
        }

        val path = androidx.compose.ui.graphics.Path().apply {
            entries.forEachIndexed { i, p ->
                val px = x(i)
                val py = y(p.rank.toFloat())
                if (i == 0) moveTo(px, py)
                else {
                    val prevX = x(i - 1)
                    val prevY = y(entries[i - 1].rank.toFloat())
                    val ctrlX = prevX + (px - prevX) / 2f
                    cubicTo(ctrlX, prevY, ctrlX, py, px, py)
                }
            }
        }

        val isOverallGain = entries.last().rank >= entries.first().rank
        val gradientColor = if (isOverallGain) palette.green else palette.red
        val brush = androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(gradientColor.copy(alpha = 0.5f), gradientColor.copy(alpha = 0.0f)),
            startY = 0f,
            endY = h
        )

        val fillPath = androidx.compose.ui.graphics.Path().apply {
            addPath(path)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(path = fillPath, brush = brush)
        
        drawPath(path = path, color = gradientColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))

        entries.forEachIndexed { i, p ->
            val cx = x(i)
            val cy = y(p.rank.toFloat())
            drawCircle(color = palette.surface, radius = 4f, center = androidx.compose.ui.geometry.Offset(cx, cy))
            drawCircle(color = pointColors[i], radius = 2.5f, center = androidx.compose.ui.geometry.Offset(cx, cy))
        }
    }
}
@Composable
private fun SessionCard(session: GameSession, live: Boolean, now: Long, palette: Palette, isEnglish: Boolean) {
    val st = stringsFor(isEnglish)
    val netColor = when { session.net > 0 -> palette.green; session.net < 0 -> palette.red; else -> palette.textPrimary }
    Column(modifier = Modifier.fillMaxWidth().background(palette.surface, Ui.radius).padding(Ui.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (live) {
                Box(Modifier.size(8.dp).background(palette.green, androidx.compose.foundation.shape.CircleShape))
                Spacer(Modifier.width(Ui.sm))
            }
            Text(if (live) st.sessionLive else st.sessionLast, style = Ui.label, color = if (live) palette.green else palette.textMuted, modifier = Modifier.weight(1f))
            Text(st.sessionRecord.format(session.wins, session.losses), style = Ui.number, color = palette.textMuted)
        }
        Spacer(Modifier.height(Ui.xs))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(signedRs(session.net), style = Ui.display.copy(fontSize = 36.sp), color = netColor)
            Text(" RS", style = Ui.label, color = palette.textMuted, modifier = Modifier.padding(bottom = 6.dp))
        }
        Text(
            if (session.matches == 1) st.sessionOneMatch.format(sessionWhen(session.start, now, st)) else st.sessionMatches.format(session.matches, sessionWhen(session.start, now, st)),
            style = Ui.body.copy(fontWeight = FontWeight.Normal), color = palette.textPrimary
        )
    }
}

@Composable
private fun PatchSummaryCard(patch: PatchSummary, palette: Palette, isEnglish: Boolean, onOpen: () -> Unit) {
    val st = stringsFor(isEnglish)
    val dateStr = remember(patch.date, isEnglish) {
        if (patch.date <= 0) "" else java.text.SimpleDateFormat(if (isEnglish) "MMM d" else "d MMM", if (isEnglish) java.util.Locale.US else java.util.Locale.FRANCE).format(java.util.Date(patch.date))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface, Ui.radius)
            .clickable(onClickLabel = st.patchReadFull) { onOpen() }
            .padding(Ui.lg)
    ) {
        Text(
            text = st.patchCardTitle + if (dateStr.isNotEmpty()) " · " + dateStr.uppercase() else "",
            style = Ui.label, color = palette.textMuted
        )
        Spacer(Modifier.height(2.dp))
        Text(patch.title.uppercase(), style = Ui.headline.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = palette.textPrimary)

        if (patch.highlights.isEmpty()) {
            Spacer(Modifier.height(Ui.xs))
            Text(st.patchNoHighlights, style = Ui.body.copy(fontWeight = FontWeight.Normal), color = palette.textMuted)
        }
        patch.highlights.forEach { h ->
            Spacer(Modifier.height(Ui.md))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val isStore = h.tag.contains("STORE") || h.tag.contains("DLC")
                Box(
                    modifier = Modifier
                        .background(if (isStore) palette.accent else Ui.inkRaised, Ui.radius)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(h.tag, style = Ui.label.copy(fontSize = 12.sp, letterSpacing = 0.8.sp), color = if (isStore) Color.Black else Color.White, maxLines = 1)
                }
                Spacer(Modifier.width(Ui.sm))
                Text(h.title, style = Ui.body, color = palette.textPrimary, maxLines = 2, modifier = Modifier.weight(1f))
            }
            if (h.blurb != null) {
                Spacer(Modifier.height(2.dp))
                Text(h.blurb, style = Ui.caption, color = palette.textMuted, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(Ui.md))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = st.patchReadFull + if (!isEnglish) "  ·  " + st.patchEnglishOnly.lowercase() else "",
                style = Ui.caption.copy(fontWeight = FontWeight.Bold), color = palette.accent, modifier = Modifier.weight(1f)
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.accent)
        }
    }
}
