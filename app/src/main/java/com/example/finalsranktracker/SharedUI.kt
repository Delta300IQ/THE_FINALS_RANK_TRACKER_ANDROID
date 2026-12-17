package com.example.finalsranktracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finalsranktracker.ui.Ui
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import com.example.finalsranktracker.ui.IconTile
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun StatChip(
    label: String, value: String, valueColor: Color, palette: Palette, modifier: Modifier = Modifier,
    rankName: String? = null, valueBrush: Brush? = null, valueFontSize: TextUnit = 24.sp
) {
    Column(
        modifier = modifier
            .finalsCard(palette)
            .padding(horizontal = Ui.md, vertical = Ui.md)
    ) {
        Box(modifier = Modifier.width(20.dp).height(3.dp).background(valueColor))
        Spacer(modifier = Modifier.height(Ui.sm))
        Text(label.uppercase(), style = Ui.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp), color = Ui.idle, maxLines = 1)
        if (valueBrush != null) {
            Text(value, style = Ui.number.copy(fontSize = valueFontSize, brush = valueBrush))
        } else {
            Text(value, style = Ui.number.copy(fontSize = valueFontSize), color = palette.textPrimary)
        }
        if (rankName != null) {
            Text(rankName, style = Ui.caption, color = palette.textMuted, maxLines = 1)
        }
    }
}

@Composable
internal fun DetailLine(label: String, value: Int?, palette: Palette, labelColor: Color = palette.textMuted) {
    val color = if (value == null) palette.textMuted else if (value >= 0) palette.green else palette.red
    DetailLineText(label, formatSigned(value), color, palette, labelColor)
}

@Composable
internal fun DetailLineText(label: String, value: String, valueColor: Color, palette: Palette, labelColor: Color = palette.textMuted) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = Ui.body.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp), color = labelColor, modifier = Modifier.weight(1f))
        Text(text = value, style = Ui.number, color = valueColor)
    }
}

// Titre de section style THE FINALS : barre jaune + capitales
@Composable
internal fun SectionLabel(text: String, palette: Palette, forceWhite: Boolean = false, largeText: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(4.dp).height(if (largeText) 18.dp else 14.dp).background(palette.accent))
        Spacer(modifier = Modifier.width(Ui.sm))
        Text(
            text = text.uppercase(),
            style = if (largeText) Ui.label.copy(fontSize = 17.sp, letterSpacing = 1.5.sp) else Ui.label,
            color = if (forceWhite) Color.White else palette.textMuted
        )
    }
}

@Composable
internal fun PeriodTab(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    // Onglet segmenté : actif = blanc/noir (comme le jeu), inactif = sombre/gris
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .background(if (selected) Color.White else Ui.inkRaised, Ui.radius)
            .border(1.dp, if (selected) Color.White else Ui.line, Ui.radius)
            .clickable(role = androidx.compose.ui.semantics.Role.Tab) { onClick() }
            .padding(horizontal = Ui.md),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            style = Ui.label.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
            color = if (selected) Color.Black else Ui.idle,
            maxLines = 1, softWrap = false
        )
    }
}

@Composable
internal fun PerformanceChartSection(
    chartPoints: List<ChartPoint>, chartType: ChartType, chartPeriod: ChartPeriod, zoomScale: Float, selectedIndex: Int?,
    currentSeasonEntries: List<RankEntry>, lowRank: Int?, peakRank: Int?, isEnglish: Boolean,
    palette: Palette, s: Strings, playerProfile: PlayerProfile?, onSelectPeriod: (ChartPeriod) -> Unit, onZoomIn: () -> Unit, onZoomOut: () -> Unit,
    onSelectPoint: (Int?) -> Unit, onChartEditClick: (Int) -> Unit,
    forecast: RsForecast? = null, forecastLocked: Boolean = false, showForecast: Boolean = false, onToggleForecast: ((Boolean) -> Unit)? = null
) {
    // La prédiction ne prolonge que la vue « Saison » (les vues 7/30 jours ne finissent pas forcément au dernier match)
    val shownForecast = if (showForecast && chartPeriod == ChartPeriod.ALL) forecast else null
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row {
                PeriodTab(s.periodWeek, chartPeriod == ChartPeriod.WEEK, palette) { onSelectPeriod(ChartPeriod.WEEK) }
                Spacer(modifier = Modifier.width(4.dp))
                PeriodTab(s.periodMonth, chartPeriod == ChartPeriod.MONTH, palette) { onSelectPeriod(ChartPeriod.MONTH) }
                Spacer(modifier = Modifier.width(4.dp))
                PeriodTab(s.periodAll, chartPeriod == ChartPeriod.ALL, palette) { onSelectPeriod(ChartPeriod.ALL) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Ui.xs)) {
                Box(modifier = Modifier.size(48.dp).border(1.dp, Ui.line, Ui.radius).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = s.zoomOut) { onZoomOut() }, contentAlignment = Alignment.Center) { Text(text = s.zoomOut, style = Ui.label.copy(fontSize = 18.sp), color = Color.White) }
                Box(modifier = Modifier.size(48.dp).border(1.dp, Ui.line, Ui.radius).clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = s.zoomIn) { onZoomIn() }, contentAlignment = Alignment.Center) { Text(text = s.zoomIn, style = Ui.label.copy(fontSize = 18.sp), color = Color.White) }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth().finalsCard(palette).padding(8.dp)) {
            if (chartPoints.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text(s.noDataPeriod, color = palette.textMuted, fontSize = 13.sp)
                }
            } else {
                PerformanceChart(
                    points = chartPoints, type = chartType, palette = palette, selectedIndex = selectedIndex,
                    onSelect = { idx -> onSelectPoint(idx) }, zoomScale = zoomScale,
                    isEnglish = isEnglish, playerProfile = playerProfile,
                    modifier = Modifier.fillMaxWidth().then(
                        if (shownForecast != null) Modifier.semantics {
                            val k = shownForecast.horizon - 1
                            contentDescription = s.forecastDetail.format(k + 1, formatNum(shownForecast.p10[k]), formatNum(shownForecast.p90[k]), formatNum(shownForecast.median[k]))
                        } else Modifier
                    ),
                    forecast = shownForecast, forecastLabel = s.forecastLabel
                )
            }
        }
        if (onToggleForecast != null && chartPeriod == ChartPeriod.ALL && chartPoints.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(
                        if (forecastLocked) Modifier
                        else Modifier.toggleable(value = showForecast, role = androidx.compose.ui.semantics.Role.Switch) { onToggleForecast(it) }
                    )
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(width = 18.dp, height = 10.dp).background(palette.accent.copy(alpha = if (forecastLocked) 0.15f else 0.35f), RoundedCornerShape(2.dp)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.forecastToggle, color = if (forecastLocked) palette.textMuted else Color.White, fontFamily = BarlowCondensed, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(if (forecastLocked) s.forecastNotEnough else s.forecastCaption, color = palette.textMuted, fontSize = 12.sp, lineHeight = 15.sp)
                }
                if (!forecastLocked) Switch(
                    checked = showForecast, onCheckedChange = null,
                    colors = SwitchDefaults.colors(checkedThumbColor = Ui.ink, checkedTrackColor = palette.accent, uncheckedThumbColor = palette.textMuted, uncheckedTrackColor = Color.Transparent, uncheckedBorderColor = palette.textMuted)
                )
            }
        }
        if (shownForecast != null && selectedIndex != null && selectedIndex >= chartPoints.size && chartPoints.isNotEmpty()) {
            val k = (selectedIndex - chartPoints.size).coerceIn(0, shownForecast.horizon - 1)
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().finalsCard(palette, accentColor = palette.accent).padding(12.dp)) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(text = s.forecastMatchTitle.format(chartPoints.last().absoluteIndex + 2 + k), color = palette.accent, fontFamily = BarlowCondensed, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        IconTile(icon = androidx.compose.material.icons.Icons.Filled.Close, contentDescription = stringsFor(isEnglish).close, tint = palette.textMuted, bordered = false) { onSelectPoint(null) }
                    }
                    Text(
                        text = s.forecastDetail.format(k + 1, formatNum(shownForecast.p10[k]), formatNum(shownForecast.p90[k]), formatNum(shownForecast.median[k])),
                        color = Color.White, fontSize = 14.sp, lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = s.forecastHint, color = palette.textMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        } else if (selectedIndex != null && chartPoints.isNotEmpty()) {
            val idx = selectedIndex.coerceIn(0, chartPoints.size - 1)
            val point = chartPoints[idx]
            val prevDelta = if (idx > 0) point.rank - chartPoints[idx - 1].rank else null
            val vsLow = if (lowRank != null) point.rank - lowRank else null
            val vsHigh = if (peakRank != null) point.rank - peakRank else null
            val correspondingEntry = currentSeasonEntries.getOrNull(point.absoluteIndex)

            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth().finalsCard(palette, accentColor = palette.cyan).padding(12.dp)) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "MATCH ${point.absoluteIndex + 1} · ${formatNum(point.rank)} RS", color = Color.White, fontFamily = BarlowCondensed, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(icon = androidx.compose.material.icons.Icons.Filled.Edit, contentDescription = stringsFor(isEnglish).editMatch, tint = palette.cyan, bordered = false) { onChartEditClick(point.absoluteIndex) }
                            IconTile(icon = androidx.compose.material.icons.Icons.Filled.Close, contentDescription = stringsFor(isEnglish).close, tint = palette.textMuted, bordered = false) { onSelectPoint(null) }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "${s.recordedAt} ${formatDateTime(point.timestamp, isEnglish)}", color = palette.textMuted, fontSize = 13.sp)

                    if (correspondingEntry != null && correspondingEntry.notes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            val sortedTags = correspondingEntry.notes.map { translateTag(it, isEnglish) }.sortedWith(TAG_COMPARATOR)
                            sortedTags.forEach { tag ->
                                Text(
                                    text = tag, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .background(palette.accent.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
                                        .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    DetailLine(s.vsPrevious, prevDelta, palette)
                    Spacer(modifier = Modifier.height(6.dp))
                    DetailLine(s.vsLowest, vsLow, palette)
                    Spacer(modifier = Modifier.height(6.dp))
                    DetailLine(s.vsHighest, vsHigh, palette)
                }
            }
        }
    }
}

@Composable
internal fun PerformanceChart(
    points: List<ChartPoint>, type: ChartType, palette: Palette, selectedIndex: Int?,
    onSelect: (Int) -> Unit, zoomScale: Float, isEnglish: Boolean, playerProfile: PlayerProfile?, modifier: Modifier = Modifier,
    forecast: RsForecast? = null, forecastLabel: String = ""
) {
    if (points.isEmpty()) return
    // Prédiction : créneaux supplémentaires après le dernier match
    val totalSlots = points.size + (forecast?.horizon ?: 0)
    val min = points.minOf { it.rank }.toFloat()
    val max = points.maxOf { it.rank }.toFloat()
    val sp = max - min
    val pad = if (sp == 0f) maxOf(min * 0.05f, 200f) else maxOf(sp * 0.25f, 100f)
    val dMin = (min - pad).coerceAtLeast(0f)
    val dMax = max + pad
    val dSpan = (dMax - dMin).coerceAtLeast(1f)
    val density = LocalDensity.current

    // On mesure tous les noms de rang : la plage affichée (animée, selon le défilement) peut sortir de dMin..dMax
    val labelPx = with(density) { 12.sp.toPx() }
    val textMaxW = remember(isEnglish, labelPx) {
        RANK_TIERS.maxOfOrNull { measureLabel(getLocalizedRankName(it.second, isEnglish), labelPx) } ?: 0f
    }

    // Aucun nombre à virgule en Y
    val numberMaxW = remember(dMax, dSpan, labelPx, isEnglish) {
        (0..4).maxOfOrNull { measureLabel(formatNum(((dMax + dSpan) - (dSpan / 4) * it).roundToInt()), labelPx) } ?: 0f
    }

    val maxW = maxOf(textMaxW, numberMaxW)
    val lMargin = with(density) { maxW.toDp() + 10.dp }.coerceIn(45.dp, 160.dp)

    BoxWithConstraints(modifier = modifier) {
        val slot = (this.maxWidth - lMargin) / 20f * zoomScale
        val sState = rememberScrollState()
        LaunchedEffect(points.size, forecast != null) { sState.scrollTo(sState.maxValue) }

        // Stable dynamic Y-axis based on viewport visible points, animated for smooth transitions
        val slotPx = with(density) { slot.toPx() }
        val viewportPx = with(density) { (maxWidth - lMargin).toPx() }
        val stablePoints by remember(points, zoomScale) {
            derivedStateOf {
                if (zoomScale < 0.57f || points.isEmpty() || slotPx <= 0f) return@derivedStateOf points
                val scrollX = sState.value.toFloat()
                val startIdx = (scrollX / slotPx).toInt().coerceIn(0, points.size - 1)
                val endIdx = ((scrollX + viewportPx) / slotPx).toInt().coerceIn(startIdx, points.size - 1)
                val safeStart = (startIdx - 1).coerceAtLeast(0)
                val safeEnd = (endIdx + 1).coerceAtMost(points.size - 1)
                points.subList(safeStart, safeEnd + 1)
            }
        }
        // L'axe inclut la zone de prédiction dès qu'elle est à l'écran
        val forecastVisible by remember(points, zoomScale, forecast) {
            derivedStateOf {
                forecast != null && (zoomScale < 0.57f || slotPx <= 0f || (sState.value + viewportPx) / slotPx > points.size)
            }
        }
        val rawMin = stablePoints.minOf { it.rank }.toFloat().let { if (forecastVisible && forecast != null) minOf(it, forecast.min.toFloat()) else it }
        val rawMax = stablePoints.maxOf { it.rank }.toFloat().let { if (forecastVisible && forecast != null) maxOf(it, forecast.max.toFloat()) else it }
        val rawSp = rawMax - rawMin
        val rawPad = if (rawSp == 0f) maxOf(rawMin * 0.05f, 200f) else maxOf(rawSp * 0.35f, 80f)
        val targetDMin = (rawMin - rawPad).coerceAtLeast(0f)
        val targetDMax = rawMax + rawPad
        // Animate Y range for smooth zoom transitions
        val animDMin by animateFloatAsState(targetValue = targetDMin, animationSpec = tween(durationMillis = 300), label = "dMin")
        val animDMax by animateFloatAsState(targetValue = targetDMax, animationSpec = tween(durationMillis = 300), label = "dMax")
        val visibleDMin = animDMin
        val visibleDMax = animDMax
        val visibleDSpan = (visibleDMax - visibleDMin).coerceAtLeast(1f)

        val pointColors = remember(points) {
            points.mapIndexed { i, p ->
                if (i == 0) palette.cyan
                else {
                    val prev = points[i - 1].rank
                    if (p.rank >= prev) palette.green else palette.red
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lm = lMargin.toPx()
                val ch = size.height - 16.dp.toPx()
                fun y(v: Float) = ch - ((v - visibleDMin) / visibleDSpan * ch)
                val visible = RANK_TIERS.filter { it.first.toFloat() in visibleDMin..visibleDMax }

                if (visible.isNotEmpty()) {
                    var lastY = Float.POSITIVE_INFINITY
                    visible.forEach { t ->
                        val gy = y(t.first.toFloat())
                        drawLine(color = palette.textMuted.copy(alpha = 0.5f), start = Offset(lm, gy), end = Offset(size.width, gy), strokeWidth = 2f)
                        val ly = gy.coerceIn(12.sp.toPx() * 0.6f, ch)
                        if (lastY - ly >= maxOf(18.dp.toPx(), 12.sp.toPx() * 1.4f)) {
                            drawYLabel(getLocalizedRankName(t.second, isEnglish), lm, gy, ch, palette.textMuted.toArgb(), 12.sp.toPx())
                            lastY = ly
                        }
                    }
                } else {
                    for (i in 0..4) {
                        val gy = ch / 4 * i
                        drawLine(color = palette.textMuted.copy(alpha = 0.15f), start = Offset(lm, gy), end = Offset(size.width, gy), strokeWidth = 2f)
                        val v = (visibleDMax - (visibleDSpan / 4) * i).roundToInt()
                        drawYLabel(formatNum(v), lm, gy, ch, palette.textMuted.toArgb(), 12.sp.toPx())
                    }
                }
                drawLine(color = palette.border, start = Offset(lm, 0f), end = Offset(lm, ch), strokeWidth = 2f)
            }

            Box(modifier = Modifier.fillMaxSize().padding(start = lMargin).horizontalScroll(sState)) {
                Canvas(modifier = Modifier.width(slot * totalSlots).fillMaxHeight().pointerInput(totalSlots, slot) {
                    detectTapGestures { o -> onSelect((o.x / slot.toPx()).toInt().coerceIn(0, totalSlots - 1)) }
                }) {
                    val ch = size.height - 16.dp.toPx()
                    val sl = size.width / totalSlots
                    val cW = (sl * 0.5f).coerceIn(4f, 40.dp.toPx())
                    fun y(v: Float) = ch - ((v - visibleDMin) / visibleDSpan * ch)

                    when (type) {
                        ChartType.CANDLESTICK -> {
                            points.forEachIndexed { i, p ->
                                val cx = sl * i + sl / 2f
                                val r = p.rank.toFloat()
                                val yT: Float; val yB: Float
                                if (i == 0) { val mH = visibleDSpan * 0.015f; yT = y(r + mH / 2f); yB = y(r - mH / 2f) }
                                else { val pr = points[i - 1].rank.toFloat(); yT = y(maxOf(pr, r)); yB = y(minOf(pr, r)) }
                                val top = yT.coerceIn(0f, ch)
                                val bot = yB.coerceIn(0f, ch)
                                val height = (bot - top).coerceAtLeast(3f)
                                drawRoundRect(color = pointColors[i], topLeft = Offset(cx - cW / 2f, top), size = Size(cW, height), cornerRadius = CornerRadius(3f, 3f))
                            }
                        }
                        ChartType.STRAIGHT_LINE -> {
                            for (i in 1 until points.size) {
                                val cx0 = sl * (i - 1) + sl / 2f
                                val cy0 = y(points[i - 1].rank.toFloat())
                                val cx1 = sl * i + sl / 2f
                                val cy1 = y(points[i].rank.toFloat())

                                val lineColor = if (points[i].rank >= points[i - 1].rank) palette.green else palette.red
                                drawLine(color = lineColor, start = Offset(cx0, cy0), end = Offset(cx1, cy1), strokeWidth = 3.5f)
                            }
                            val isInflection = { i: Int ->
                                if (i == 0 || i == points.size - 1) true
                                else {
                                    val prevDelta = points[i].rank - points[i - 1].rank
                                    val nextDelta = points[i + 1].rank - points[i].rank
                                    (prevDelta >= 0 && nextDelta < 0) || (prevDelta <= 0 && nextDelta > 0)
                                }
                            }
                            points.forEachIndexed { i, p ->
                                if (isInflection(i)) {
                                    val cx = sl * i + sl / 2f
                                    val cy = y(p.rank.toFloat())
                                    drawCircle(color = palette.surface, radius = 3.5f, center = Offset(cx, cy))
                                    drawCircle(color = pointColors[i], radius = 2.5f, center = Offset(cx, cy))
                                }
                            }
                        }
                        ChartType.CURVED_LINE -> {
                            for (i in 1 until points.size) {
                                val cx0 = sl * (i - 1) + sl / 2f
                                val cy0 = y(points[i - 1].rank.toFloat())
                                val cx1 = sl * i + sl / 2f
                                val cy1 = y(points[i].rank.toFloat())

                                val lineColor = if (points[i].rank >= points[i - 1].rank) palette.green else palette.red

                                val path = Path().apply {
                                    moveTo(cx0, cy0)
                                    val ctrlX = cx0 + (cx1 - cx0) / 2f
                                    cubicTo(ctrlX, cy0, ctrlX, cy1, cx1, cy1)
                                }
                                drawPath(path = path, color = lineColor, style = Stroke(width = 4f))
                            }
                            val isInflection = { i: Int ->
                                if (i == 0 || i == points.size - 1) true
                                else {
                                    val prevDelta = points[i].rank - points[i - 1].rank
                                    val nextDelta = points[i + 1].rank - points[i].rank
                                    (prevDelta >= 0 && nextDelta < 0) || (prevDelta <= 0 && nextDelta > 0)
                                }
                            }
                            points.forEachIndexed { i, p ->
                                if (isInflection(i)) {
                                    val cx = sl * i + sl / 2f
                                    val cy = y(p.rank.toFloat())
                                    drawCircle(color = palette.surface, radius = 2.5f, center = Offset(cx, cy))
                                    drawCircle(color = pointColors[i], radius = 1.5f, center = Offset(cx, cy))
                                }
                            }
                        }
                    }

                    // Prédiction : zone 10–90 % dorée + médiane en pointillés, partant du dernier match
                    if (forecast != null) {
                        val x0 = sl * (points.size - 1) + sl / 2f
                        val y0 = y(forecast.start.toFloat())
                        fun fx(k: Int) = sl * (points.size + k) + sl / 2f
                        val band = Path().apply {
                            moveTo(x0, y0)
                            for (k in 0 until forecast.horizon) lineTo(fx(k), y(forecast.p90[k].toFloat()))
                            for (k in forecast.horizon - 1 downTo 0) lineTo(fx(k), y(forecast.p10[k].toFloat()))
                            close()
                        }
                        clipRect(top = 0f, bottom = ch) {
                            drawPath(band, color = palette.accent.copy(alpha = 0.18f))
                            drawPath(band, color = palette.accent.copy(alpha = 0.45f), style = Stroke(width = 1.dp.toPx()))
                            val med = Path().apply { moveTo(x0, y0); for (k in 0 until forecast.horizon) lineTo(fx(k), y(forecast.median[k].toFloat())) }
                            drawPath(med, color = palette.accent, style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
                        }
                        drawLine(color = palette.accent.copy(alpha = 0.35f), start = Offset(x0, 0f), end = Offset(x0, ch), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
                        if (forecastLabel.isNotEmpty()) drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(forecastLabel, x0 + 6.dp.toPx(), 12.sp.toPx(),
                                chartPaint(palette.accent.toArgb(), 11.sp.toPx(), android.graphics.Paint.Align.LEFT, bold = true, spacing = 0.08f))
                        }
                    }

                    // Sélection Visuelle
                    if (forecast != null && selectedIndex != null && selectedIndex >= points.size && selectedIndex < totalSlots) {
                        val k = selectedIndex - points.size
                        val cx = sl * selectedIndex + sl / 2f
                        drawLine(color = palette.accent.copy(alpha = 0.6f), start = Offset(cx, 0f), end = Offset(cx, ch), strokeWidth = 2f)
                        drawCircle(color = palette.accent, radius = 8f, center = Offset(cx, y(forecast.median[k].toFloat())))
                    }
                    if (selectedIndex != null && selectedIndex in points.indices) {
                        val cx = sl * selectedIndex + sl / 2f
                        val cy = y(points[selectedIndex].rank.toFloat())
                        drawLine(color = palette.cyan.copy(alpha = 0.5f), start = Offset(cx, 0f), end = Offset(cx, ch), strokeWidth = 2f)
                        drawCircle(color = palette.cyan, radius = 8f, center = Offset(cx, cy))
                    }

                    // Calcul d'espacement pour ne jamais superposer les numéros de matchs (espace minimum 36dp)
                    val skipStep = maxOf(1, (36.dp.toPx() / sl).toInt())
                    if (forecast != null) for (k in 0 until forecast.horizon) {
                        val i = points.size + k
                        if (i % skipStep == 0) {
                            val cx = sl * i + sl / 2f
                            drawXLabel("${points.last().absoluteIndex + 2 + k}", cx, palette.accent.copy(alpha = 0.7f).toArgb())
                        }
                    }
                    points.forEachIndexed { i, p ->
                        if (i % skipStep == 0) {
                            val cx = sl * i + sl / 2f
                            drawXLabel("${p.absoluteIndex + 1}", cx, palette.textMuted.toArgb())
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimePerformanceBarChart(labels: List<String>, values: List<Double?>, palette: Palette, modifier: Modifier = Modifier) {
    val maxAbs = (values.filterNotNull().maxOfOrNull { abs(it) } ?: 0.0).let { if (it <= 0.0) 1.0 else it }
    val barAreaHeight = 32.dp
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label ->
            val value = values.getOrNull(i)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.fillMaxWidth().height(barAreaHeight), contentAlignment = Alignment.BottomCenter) {
                    if (value != null && value > 0) {
                        val h = barAreaHeight * (value / maxAbs).toFloat().coerceIn(0f, 1f)
                        Box(modifier = Modifier.width(16.dp).height(h).background(palette.green, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.border))
                Box(modifier = Modifier.fillMaxWidth().height(barAreaHeight), contentAlignment = Alignment.TopCenter) {
                    if (value != null && value < 0) {
                        val h = barAreaHeight * (abs(value) / maxAbs).toFloat().coerceIn(0f, 1f)
                        Box(modifier = Modifier.width(16.dp).height(h).background(palette.red, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = label, color = palette.textMuted, fontSize = 12.sp, fontFamily = BarlowCondensed)
                val formatText = if (value != null) formatSigned(value.roundToInt()) else "—"
                val formatColor = when { value == null -> palette.textMuted; value >= 0 -> palette.green; else -> palette.red }
                Text(text = formatText, color = formatColor, fontSize = 12.sp, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

internal val compareGraphColors = listOf(Color(0xFF4FC8D6), Color(0xFF33D17A), Color(0xFFFF4D5E), Color(0xFFFFCC00), Color(0xFF9C27B0), Color(0xFF3F51B5))

// Couleur de chaque saison comparée, dans le même ordre (saisons triées) pour le graphique, la légende et le tableau
internal fun compareColorsFor(keys: Collection<Int>): Map<Int, Color> =
    keys.sorted().withIndex().associate { (i, k) -> k to compareGraphColors[i % compareGraphColors.size] }

@Composable
private fun CompareLegendItem(label: String, color: Color, bold: Boolean, palette: Palette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(16.dp).height(if (bold) 5.dp else 3.dp).background(color, RoundedCornerShape(2.dp)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = palette.textPrimary, fontSize = 13.sp, fontFamily = BarlowCondensed, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
internal fun SeasonComparisonChart(
    baseSeries: List<RankEntry>, baseSeasonNum: Int, compareSeriesMap: Map<Int, List<RankEntry>>,
    palette: Palette, isEnglish: Boolean, playerProfile: PlayerProfile?, modifier: Modifier = Modifier
) {
    val allRanks = baseSeries.map { it.rank }.toMutableList()
    compareSeriesMap.values.forEach { series -> allRanks.addAll(series.map { it.rank }) }
    if (allRanks.isEmpty()) return

    val min = allRanks.minOrNull()!!.toFloat()
    val max = allRanks.maxOrNull()!!.toFloat()
    val pad = ((max - min) * 0.12f).coerceAtLeast(50f)
    val dMin = (min - pad).coerceAtLeast(0f)
    val dMax = max + pad
    val span = (dMax - dMin).coerceAtLeast(1f)
    val colors = compareColorsFor(compareSeriesMap.keys)
    val st = stringsFor(isEnglish)

    val maxC = maxOf(baseSeries.size, compareSeriesMap.values.maxOfOrNull { it.size } ?: 1, 1)
    val density = LocalDensity.current
    val labelSize = 11.sp
    val visibleTiers = RANK_TIERS.filter { it.first.toFloat() in dMin..dMax }
    val labels = if (visibleTiers.isNotEmpty()) visibleTiers.map { getLocalizedRankName(it.second, isEnglish) }
                 else (0..4).map { formatNum((dMax - (span / 4) * it).roundToInt()) }
    val labelSizePx = with(density) { labelSize.toPx() }
    val maxW = remember(labels, labelSizePx) { labels.maxOfOrNull { measureLabel(it, labelSizePx) } ?: 0f }
    val lMargin = with(density) { maxW.toDp() + 12.dp }.coerceIn(40.dp, 130.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            val lm = lMargin.toPx()
            val bm = 18.dp.toPx()
            val cW = size.width - lm - 4.dp.toPx()
            val ch = size.height - bm
            fun y(v: Float) = ch - ((v - dMin) / span * ch)
            fun x(i: Int) = if (maxC > 1) lm + cW * i / (maxC - 1).toFloat() else lm
            val textColor = palette.textMuted.toArgb()

            if (visibleTiers.isNotEmpty()) {
                var lastY = Float.POSITIVE_INFINITY
                visibleTiers.forEach { t ->
                    val gy = y(t.first.toFloat())
                    drawLine(color = palette.textMuted.copy(alpha = 0.15f), start = Offset(lm, gy), end = Offset(size.width, gy), strokeWidth = 1.5f)
                    // Position réelle du texte (le 1er en haut est descendu pour rester dans le cadre)
                    val ly = gy.coerceIn(labelSize.toPx() * 0.6f, ch)
                    if (lastY - ly >= maxOf(16.dp.toPx(), labelSize.toPx() * 1.5f)) {
                        drawYLabel(getLocalizedRankName(t.second, isEnglish), lm, gy, ch, textColor, labelSize.toPx())
                        lastY = ly
                    }
                }
            } else {
                for (i in 0..4) {
                    val gy = ch / 4 * i
                    drawLine(color = palette.textMuted.copy(alpha = 0.15f), start = Offset(lm, gy), end = Offset(size.width, gy), strokeWidth = 1.5f)
                    drawYLabel(formatNum((dMax - (span / 4) * i).roundToInt()), lm, gy, ch, textColor, labelSize.toPx())
                }
            }

            drawLine(color = palette.border, start = Offset(lm, 0f), end = Offset(lm, ch), strokeWidth = 2f)

            val xLabelC = minOf(maxC, 5)
            if (maxC > 1) {
                for (k in 0 until xLabelC) {
                    val i = (maxC - 1) * k / (xLabelC - 1).coerceAtLeast(1)
                    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawText("${i + 1}", x(i), size.height - 2f, chartPaint(textColor, 10.sp.toPx())) }
                }
            }

            fun path(e: List<RankEntry>) = Path().apply {
                e.forEachIndexed { i, r -> val px = x(i); val py = y(r.rank.toFloat()); if (i == 0) moveTo(px, py) else lineTo(px, py) }
            }

            compareSeriesMap.keys.sorted().forEach { key ->
                val series = compareSeriesMap[key].orEmpty()
                if (series.isNotEmpty()) drawPath(path(series), color = colors.getValue(key), style = Stroke(width = 3.5f))
            }
            // Saison affichée par-dessus, plus épaisse
            if (baseSeries.isNotEmpty()) drawPath(path(baseSeries), color = palette.accent, style = Stroke(width = 5.5f))
        }
        Text(st.compXAxis, color = palette.textMuted, fontSize = 11.sp, fontFamily = BarlowCondensed, modifier = Modifier.align(Alignment.End))
        Spacer(modifier = Modifier.height(6.dp))
        // Légende : quelle couleur pour quelle saison
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CompareLegendItem("${st.season} $baseSeasonNum".uppercase(), palette.accent, bold = true, palette = palette)
            compareSeriesMap.keys.sorted().forEach { key -> CompareLegendItem("${st.season} $key".uppercase(), colors.getValue(key), bold = false, palette = palette) }
        }
    }
}

@Composable
internal fun SeasonComparisonTable(
    baseSeries: List<RankEntry>, baseSeason: Int, compareSeriesMap: Map<Int, List<RankEntry>>, palette: Palette, s: Strings
) {
    val otherKeys = compareSeriesMap.keys.sorted()
    val allKeys = listOf(baseSeason) + otherKeys
    val allSeries = listOf(baseSeries) + otherKeys.map { compareSeriesMap.getValue(it) }
    val compareColors = compareColorsFor(otherKeys)
    val colors = listOf(palette.accent) + otherKeys.map { compareColors.getValue(it) }
    val labelW = 118.dp
    val colW = 84.dp

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val sState = rememberScrollState()

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = Modifier.width(labelW))
            Row(modifier = Modifier.weight(1f).horizontalScroll(sState)) {
                allKeys.forEachIndexed { idx, key ->
                    Row(modifier = Modifier.width(colW), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(10.dp).height(if (idx == 0) 5.dp else 3.dp).background(colors[idx], RoundedCornerShape(2.dp)))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("S$key", color = colors[idx], fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = BarlowCondensed)
                    }
                }
            }
        }

        class RawStat(
            val peak: Int, val low: Int, val last: Int?, val net: Int?, val winRate: Int?, val avgProg: Int?,
            val avgGain: Int?, val avgLoss: Int?, val bestStreak: Int, val worstStreak: Int, val count: Int
        )
        val rawStats = allSeries.map { entries ->
            val deltas = entries.map { it.rank }.zipWithNext { a, b -> b - a }
            val gains = deltas.filter { it > 0 }
            val losses = deltas.filter { it < 0 }
            RawStat(
                peak = entries.maxOfOrNull { it.rank } ?: 0,
                low = entries.minOfOrNull { it.rank } ?: 0,
                last = entries.lastOrNull()?.rank,
                net = if (entries.size >= 2) entries.last().rank - entries.first().rank else null,
                winRate = if (gains.size + losses.size > 0) (gains.size * 100f / (gains.size + losses.size)).roundToInt() else null,
                avgProg = if (deltas.isNotEmpty()) deltas.average().roundToInt() else null,
                avgGain = if (gains.isNotEmpty()) gains.average().roundToInt() else null,
                avgLoss = if (losses.isNotEmpty()) losses.average().roundToInt() else null,
                bestStreak = longestStreak(deltas) { it > 0 },
                worstStreak = longestStreak(deltas) { it < 0 },
                count = entries.size
            )
        }

        // Vert = meilleure saison sur la ligne, rouge = moins bonne (pas de couleur si toutes égales)
        fun colorFor(value: Int?, all: List<Int?>, lowerIsBetter: Boolean = false): Color {
            val vals = all.filterNotNull()
            if (value == null || vals.size < 2 || vals.max() == vals.min()) return palette.textPrimary
            val best = if (lowerIsBetter) vals.min() else vals.max()
            val worst = if (lowerIsBetter) vals.max() else vals.min()
            return when (value) { best -> palette.green; worst -> palette.red; else -> palette.textPrimary }
        }
        fun cell(text: String, color: Color) = androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = color)) { append(text) }
        }

        val stats = rawStats.map { r ->
            mapOf(
                "last" to cell(r.last?.let { formatNum(it) } ?: "—", colorFor(r.last, rawStats.map { it.last })),
                "net" to cell(r.net?.let { formatSigned(it) } ?: "—", colorFor(r.net, rawStats.map { it.net })),
                "rank" to androidx.compose.ui.text.buildAnnotatedString {
                    append(cell(formatNum(r.peak), colorFor(r.peak, rawStats.map { it.peak })))
                    append("\n")
                    append(cell(formatNum(r.low), colorFor(r.low, rawStats.map { it.low })))
                },
                "winrate" to cell(if (r.winRate != null) "${r.winRate}%" else "—", colorFor(r.winRate, rawStats.map { it.winRate })),
                "avgMatch" to cell(formatSigned(r.avgProg), colorFor(r.avgProg, rawStats.map { it.avgProg })),
                "gainLoss" to androidx.compose.ui.text.buildAnnotatedString {
                    append(cell(r.avgGain?.let { "+$it" } ?: "—", colorFor(r.avgGain, rawStats.map { it.avgGain })))
                    append("\n")
                    append(cell(r.avgLoss?.toString() ?: "—", colorFor(r.avgLoss, rawStats.map { it.avgLoss })))
                },
                "streaks" to androidx.compose.ui.text.buildAnnotatedString {
                    append(cell("${r.bestStreak}W", colorFor(r.bestStreak, rawStats.map { it.bestStreak })))
                    append(cell(" / ", palette.textMuted))
                    append(cell("${r.worstStreak}L", colorFor(r.worstStreak, rawStats.map { it.worstStreak }, lowerIsBetter = true)))
                },
                "count" to cell("${r.count}", palette.textPrimary)
            )
        }

        val drawRow = @Composable { label: String, key: String ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = palette.textMuted, fontSize = 13.sp, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, modifier = Modifier.width(labelW))
                Row(modifier = Modifier.weight(1f).horizontalScroll(sState)) {
                    stats.forEach { sMap ->
                        Text(sMap.getValue(key), fontSize = 14.sp, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, modifier = Modifier.width(colW), textAlign = TextAlign.Center)
                    }
                }
            }
        }

        drawRow(s.compTableFinal, "last")
        drawRow(s.compTableNet, "net")
        drawRow(s.compTableRank, "rank")
        drawRow(s.compTableWinrate, "winrate")
        drawRow(s.compTableAvgMatch, "avgMatch")
        drawRow(s.compTableGainLoss, "gainLoss")
        drawRow(s.compTableStreaks, "streaks")
        drawRow(s.compTableCount, "count")
    }
}

@Composable
internal fun ChartEditMatchDialog(
    idx: Int, initialRank: String, initialNotes: Set<String>, customTags: List<String>, tagGroups: List<List<String>>,
    palette: Palette, s: Strings, isEnglish: Boolean, onSave: (Int, Set<String>) -> Unit, onDismiss: () -> Unit,
    onAddCustomTag: (String) -> Unit, onLongClickCustomTag: (String) -> Unit
) {
    var editValue by remember { mutableStateOf(initialRank) }
    var editNotes by remember { mutableStateOf(initialNotes) }
    var invalidScore by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newTagText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("${s.editDesc} Match ${idx + 1}", color = palette.textPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { editValue = it.filter { c -> c.isDigit() } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary)
                )
                if (invalidScore) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(s.invalidScoreMsg, color = palette.red, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TagChipsSelector(
                    tags = if (isEnglish) DEFAULT_TAGS_EN else DEFAULT_TAGS_FR,
                    selected = editNotes,
                    customTags = customTags,
                    tagGroups = tagGroups,
                    palette = palette,
                    onToggle = { tag ->
                        val isSelected = editNotes.contains(tag)
                        editNotes = if (isSelected) {
                            editNotes - tag
                        } else {
                            val inGroup = tagGroups.find { it.contains(tag) }
                            if (inGroup != null) editNotes.filter { !inGroup.contains(it) }.toSet() + tag else editNotes + tag
                        }
                    },
                    onAddClick = { showAddDialog = true },
                    onLongClickCustomTag = onLongClickCustomTag
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = editValue.toIntOrNull()
                    if (parsed != null && parsed <= 85000) {
                        onSave(parsed, editNotes)
                    } else {
                        invalidScore = true
                    }
                }
            ) {
                Text(s.saveButton, color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancelWord, color = palette.textMuted)
            }
        }
    )

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = palette.surface,
            title = { Text(s.addTagTitle, color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newTagText,
                    onValueChange = { newTagText = it },
                    placeholder = { Text(s.addTagPlaceholder) },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newTagText.isNotBlank()) onAddCustomTag(newTagText.trim())
                    newTagText = ""
                    showAddDialog = false
                }) {
                    Text(s.addWord, color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    newTagText = ""
                }) {
                    Text(s.cancelWord, color = palette.textMuted)
                }
            }
        )
    }
}

@Composable
internal fun TagChipsSelector(
    tags: List<String>, selected: Set<String>, customTags: List<String>, tagGroups: List<List<String>>,
    palette: Palette, chipFontSize: TextUnit = 11.sp, onToggle: (String) -> Unit,
    onAddClick: (() -> Unit)? = null, onLongClickCustomTag: ((String) -> Unit)? = null
) {
    val r1 = tags.take(6)
    val r2 = tags.drop(6)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            r1.forEach { t ->
                TagChip(
                    tag = t, isSelected = selected.contains(t), palette = palette,
                    fontSize = chipFontSize, onClick = { onToggle(t) }
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            r2.forEach { t ->
                TagChip(
                    tag = t, isSelected = selected.contains(t), palette = palette,
                    fontSize = chipFontSize, onClick = { onToggle(t) }
                )
            }
        }

        if (customTags.isNotEmpty() || onAddClick != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onAddClick != null) {
                    Box(
                        modifier = Modifier
                            .background(palette.surfaceAlt, RoundedCornerShape(16.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                            .clickable { onAddClick() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("+", color = palette.textPrimary, fontSize = chipFontSize, fontWeight = FontWeight.Bold)
                    }
                }
                customTags.forEach { t ->
                    TagChip(
                        tag = t, isSelected = selected.contains(t), palette = palette,
                        fontSize = chipFontSize, onLongClick = { onLongClickCustomTag?.invoke(t) },
                        onClick = { onToggle(t) }
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun TagChip(
    tag: String, isSelected: Boolean, palette: Palette, fontSize: TextUnit,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit
) {
    // Tag : sélectionné = blanc/noir (même langage que les onglets), sinon sombre avec bordure
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .background(if (isSelected) Color.White else Ui.ink, Ui.radius)
            .border(1.dp, if (isSelected) Color.White else palette.border, Ui.radius)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, role = androidx.compose.ui.semantics.Role.Checkbox)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tag,
            style = Ui.body.copy(fontSize = maxOf(fontSize.value, 13f).sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold),
            color = if (isSelected) Color.Black else palette.textPrimary
        )
    }
}

@Composable
internal fun MatchCard(
    entry: RankEntry, absoluteIndex: Int, previousRank: Int?, lowRank: Int?, peakRank: Int?, isExpanded: Boolean,
    isEnglish: Boolean, palette: Palette, s: Strings,
    onToggleExpand: () -> Unit, onEditClick: () -> Unit, onDeleteClick: () -> Unit
) {
    val delta = if (previousRank != null) entry.rank - previousRank else null
    val stripColor = when {
        delta == null -> palette.border
        delta > 0 -> palette.green
        delta < 0 -> palette.red
        else -> palette.border
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .finalsCard(palette)
            .clickable(onClickLabel = stringsFor(isEnglish).details) { onToggleExpand() }
    ) {
        // Barre de résultat à gauche (vert = gain, rouge = perte)
        Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(stripColor))
        Column(modifier = Modifier.weight(1f).padding(horizontal = Ui.md, vertical = Ui.md)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "MATCH ${absoluteIndex + 1}", style = Ui.label.copy(fontSize = 15.sp), color = palette.textPrimary)
                    Text(text = formatDateTime(entry.timestamp, isEnglish), style = Ui.caption, color = palette.textMuted)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "${formatNum(entry.rank)} RS", style = Ui.number.copy(fontSize = 17.sp), color = palette.textPrimary)
                    if (delta != null) {
                        Text(
                            text = (if (delta >= 0) "▲ +" else "▼ −") + formatNum(abs(delta)),
                            style = Ui.number.copy(fontSize = 14.sp),
                            color = if (delta >= 0) palette.green else palette.red
                        )
                    } else {
                        Text(text = stringsFor(isEnglish).start, style = Ui.caption, color = palette.textMuted)
                    }
                }
            }
            if (!isExpanded && entry.notes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Ui.xs))
                Text(
                    text = entry.notes.map { translateTag(it, isEnglish) }.sortedWith(TAG_COMPARATOR).joinToString(" · "),
                    style = Ui.caption, color = Ui.idle, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (isExpanded) {
                if (entry.notes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(Ui.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        entry.notes.map { translateTag(it, isEnglish) }.sortedWith(TAG_COMPARATOR).forEach { tag ->
                            Text(
                                text = tag, style = Ui.caption, color = palette.textPrimary,
                                modifier = Modifier.background(Ui.ink, Ui.radius).border(1.dp, palette.border, Ui.radius).padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(Ui.md))
                val vsLow = if (lowRank != null) entry.rank - lowRank else null
                val vsHigh = if (peakRank != null) entry.rank - peakRank else null
                Column(modifier = Modifier.fillMaxWidth().background(Ui.ink, Ui.radius).padding(horizontal = Ui.md, vertical = Ui.xs)) {
                    DetailLine(s.vsPrevious, delta, palette, palette.textPrimary)
                    DetailLine(s.vsLowest, vsLow, palette, palette.textPrimary)
                    DetailLine(s.vsHighest, vsHigh, palette, palette.textPrimary)
                }
                Spacer(modifier = Modifier.height(Ui.sm))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconTile(icon = androidx.compose.material.icons.Icons.Filled.Edit, contentDescription = stringsFor(isEnglish).editMatch, tint = palette.cyan, onClick = onEditClick)
                    Spacer(modifier = Modifier.width(Ui.sm))
                    IconTile(icon = androidx.compose.material.icons.Icons.Filled.Delete, contentDescription = stringsFor(isEnglish).deleteMatch, tint = palette.red, onClick = onDeleteClick)
                }
            }
        }
    }
}

// Retour haptique discret : confirmation (match enregistré) et action destructrice (match supprimé)
internal fun android.view.View.hapticConfirm() {
    performHapticFeedback(
        if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM
        else android.view.HapticFeedbackConstants.VIRTUAL_KEY
    )
}

internal fun android.view.View.hapticReject() {
    performHapticFeedback(
        if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.REJECT
        else android.view.HapticFeedbackConstants.LONG_PRESS
    )
}

// Graduation de l'axe Y : alignée à droite contre l'axe, centrée sur sa ligne, jamais coupée.
// Trop large pour la marge (grande police) : le texte est réduit ; en haut et en bas il reste dans le cadre.
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawYLabel(text: String, axisX: Float, y: Float, bottom: Float, color: Int, textPx: Float) {
    val paint = chartPaint(color, textPx, android.graphics.Paint.Align.RIGHT)
    val right = axisX - 6.dp.toPx()
    val avail = right - 2f
    val w = paint.measureText(text)
    if (w > avail && avail > 0f) paint.textSize = textPx * avail / w
    val fm = paint.fontMetrics
    val baseline = (y - (fm.ascent + fm.descent) / 2f).coerceIn(-fm.ascent, (bottom - fm.descent).coerceAtLeast(-fm.ascent))
    drawIntoCanvas { it.nativeCanvas.drawText(text, right, baseline, paint) }
}

// Pinceaux de texte partagés : le dessin et la composition Compose se font sur le thread principal,
// on évite ainsi de créer des objets Paint à chaque image (défilement et zoom du graphique).
private val sharedChartPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
private val sharedMeasurePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

internal fun chartPaint(
    color: Int, textPx: Float, align: android.graphics.Paint.Align = android.graphics.Paint.Align.CENTER,
    bold: Boolean = false, spacing: Float = 0f
): android.graphics.Paint = sharedChartPaint.apply {
    this.color = color; textSize = textPx; textAlign = align; isFakeBoldText = bold; letterSpacing = spacing
}

internal fun measureLabel(text: String, textPx: Float): Float = sharedMeasurePaint.apply { textSize = textPx }.measureText(text)

/** Numéro de match sous l'axe X, centré sur [cx] sans déborder du canevas. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawXLabel(text: String, cx: Float, color: Int) {
    val paint = chartPaint(color, 9.sp.toPx())
    val half = paint.measureText(text) / 2f + 2f
    drawIntoCanvas { it.nativeCanvas.drawText(text, cx.coerceIn(half, size.width - half), size.height - 3f, paint) }
}
