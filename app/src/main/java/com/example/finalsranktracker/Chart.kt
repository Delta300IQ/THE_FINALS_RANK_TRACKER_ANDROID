package com.example.finalsranktracker

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.finalsranktracker.ui.Tone
import com.example.finalsranktracker.ui.Ui
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────
// Graphiques (Canvas) : RS par match, comparaison de saisons, forme récente
// ─────────────────────────────────────────────────────────────

/** Police des graduations. Le dessin se fait sur le thread principal : un seul pinceau partagé suffit. */
private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG)

@Composable
private fun rememberChartFont(): Typeface {
    val ctx = LocalContext.current
    return remember {
        (ResourcesCompat.getFont(ctx, R.font.barlow_condensed_semibold) ?: Typeface.DEFAULT).also { labelPaint.typeface = it; measurePaint.typeface = it }
    }
}

private fun paint(color: Color, px: Float, align: Paint.Align) = labelPaint.apply { this.color = color.toArgb(); textSize = px; textAlign = align }
private fun widthOf(text: String, px: Float) = measurePaint.apply { textSize = px }.measureText(text)
private val axisText = 13.sp

/** Graduation Y : à droite contre l'axe, centrée sur sa ligne, réduite plutôt que coupée. */
private fun DrawScope.yLabel(text: String, axisX: Float, y: Float, bottom: Float, color: Color) {
    val p = paint(color, axisText.toPx(), Paint.Align.RIGHT)
    val right = axisX - 8.dp.toPx()
    val w = p.measureText(text)
    if (w > right && right > 0f) p.textSize = p.textSize * right / w
    val fm = p.fontMetrics
    val base = (y - (fm.ascent + fm.descent) / 2f).coerceIn(-fm.ascent, (bottom - fm.descent).coerceAtLeast(-fm.ascent))
    drawIntoCanvas { it.nativeCanvas.drawText(text, right, base, p) }
}

private fun DrawScope.xLabel(text: String, cx: Float, color: Color) {
    val p = paint(color, axisText.toPx(), Paint.Align.CENTER)
    val half = p.measureText(text) / 2f + 2f
    drawIntoCanvas { it.nativeCanvas.drawText(text, cx.coerceIn(half, (size.width - half).coerceAtLeast(half)), size.height - 4.dp.toPx(), p) }
}

/** Pas rond (1, 2, 2,5 ou 5 × 10ⁿ) juste au-dessus de [raw]. */
internal fun niceStep(raw: Double): Int {
    if (raw <= 1.0) return 1
    val mag = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * mag >= raw - 1e-9 } * mag
    return ceil(step).toInt()
}

/** Graduations de l'axe Y : rangs dès que deux seuils sont visibles, sinon valeurs rondes de RS. */
private fun yTicks(lo: Float, hi: Float, isEnglish: Boolean): List<Pair<Int, String>> {
    val tiers = RANK_TIERS.filter { it.first.toFloat() in lo..hi }
    if (tiers.size >= 2) return tiers.map { it.first to getLocalizedRankName(it.second, isEnglish) }
    val step = niceStep((hi - lo) / 5.0)
    val first = ceil(lo / step).toInt() * step
    return generateSequence(first) { it + step }.takeWhile { it <= hi }.map { it to formatNum(it) }.toList()
}

private fun DrawScope.drawYAxis(ticks: List<Pair<Int, String>>, lm: Float, ch: Float, y: (Float) -> Float) {
    var lastY = Float.POSITIVE_INFINITY
    val gap = maxOf(20.dp.toPx(), axisText.toPx() * 1.5f)
    ticks.forEach { (v, label) ->
        val gy = y(v.toFloat())
        drawLine(Tone.line, Offset(lm, gy), Offset(size.width, gy), 1.dp.toPx())
        val half = axisText.toPx() * 0.6f
        val ly = gy.coerceIn(half, ch - half) // Position réelle du texte, gardé dans le cadre
        if (lastY - ly >= gap) { yLabel(label, lm, gy, ch, Tone.soft); lastY = ly }
    }
}

/**
 * RS match par match. [points] : historique ; [forecast] : estimation après le dernier match ; [goal] : RS visé.
 * Gain et perte se distinguent sans la couleur : bougie pleine contre bougie creuse, ou pente de la courbe.
 */
@Composable
internal fun PerformanceChart(
    points: List<ChartPoint>, type: ChartType, selectedIndex: Int?, zoomScale: Float, s: Strings,
    onSelect: (Int) -> Unit, onPinch: (Float) -> Unit, modifier: Modifier = Modifier,
    forecast: RsForecast? = null, goal: Int? = null
) {
    if (points.isEmpty()) return
    rememberChartFont()
    val density = LocalDensity.current
    val totalSlots = points.size + (forecast?.horizon ?: 0)
    val labelPx = with(density) { axisText.toPx() }
    // Marge fixe, mesurée sur le plus long nom de rang : l'axe ne bouge pas quand les graduations changent
    val lMargin = remember(s, labelPx, density) {
        val widest = RANK_TIERS.maxOf { widthOf(getLocalizedRankName(it.second, s.isEnglish), labelPx) }
        with(density) { (widest.toDp() + 12.dp).coerceIn(44.dp, 130.dp) }
    }
    val summary = s.chartSummary.format(points.size, formatNum(points.minOf { it.rank }), formatNum(points.maxOf { it.rank }), formatNum(points.last().rank))

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(280.dp)
            .semantics {
                contentDescription = summary
                // TalkBack : parcourir les matchs sans viser un point du graphique
                customActions = listOf(
                    CustomAccessibilityAction(s.previousMatch) { onSelect(((selectedIndex ?: points.size) - 1).coerceIn(0, totalSlots - 1)); true },
                    CustomAccessibilityAction(s.nextMatch) { onSelect(((selectedIndex ?: (points.size - 2)) + 1).coerceIn(0, totalSlots - 1)); true }
                )
            }
            // Pincement à deux doigts : lu avant le défilement, qui garde les gestes à un doigt
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.count { it.pressed } >= 2) {
                            val z = e.calculateZoom()
                            if (z != 1f) onPinch(z)
                            e.changes.forEach { it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                }
            }
    ) {
        val slot = (maxWidth - lMargin) / 20f * zoomScale
        val slotPx = with(density) { slot.toPx() }
        val viewportPx = with(density) { (maxWidth - lMargin).toPx() }
        val scroll = rememberScrollState(Int.MAX_VALUE)
        LaunchedEffect(points.size, forecast != null) { scroll.scrollTo(scroll.maxValue) }
        // Le zoom garde le centre de la vue en place (ou le bord droit si on y était)
        var lastSlot by remember { mutableFloatStateOf(slotPx) }
        LaunchedEffect(slotPx) {
            if (lastSlot != slotPx && lastSlot > 0f) {
                val atEnd = scroll.value >= scroll.maxValue - 2
                val center = (scroll.value + viewportPx / 2) * slotPx / lastSlot
                lastSlot = slotPx
                withFrameNanos { }
                scroll.scrollTo(if (atEnd) scroll.maxValue else (center - viewportPx / 2).roundToInt().coerceAtLeast(0))
            }
        }

        // Axe Y : toujours cadré sur les matchs visibles, pour que les valeurs restent lisibles au zoom comme au défilement
        val shown by remember(points, zoomScale, slotPx, viewportPx) {
            derivedStateOf {
                if (slotPx <= 0f) return@derivedStateOf points
                val x = scroll.value.coerceAtMost(scroll.maxValue).toFloat()
                val start = (x / slotPx).toInt().coerceIn(0, points.size - 1)
                val end = ((x + viewportPx) / slotPx).toInt().coerceIn(start, points.size - 1)
                points.subList((start - 1).coerceAtLeast(0), (end + 1).coerceAtMost(points.size - 1) + 1)
            }
        }
        val forecastVisible by remember(points, zoomScale, forecast, slotPx, viewportPx) {
            derivedStateOf { forecast != null && (slotPx <= 0f || (scroll.value + viewportPx) / slotPx > points.size) }
        }
        // Recomposition seulement quand le minimum ou le maximum visible change, pas à chaque match qui défile
        val range by remember(points, forecast, slotPx, viewportPx) {
            derivedStateOf {
                val f = if (forecastVisible) forecast else null
                minOf(shown.minOf { it.rank }, f?.min ?: Int.MAX_VALUE) to maxOf(shown.maxOf { it.rank }, f?.max ?: Int.MIN_VALUE)
            }
        }
        val rawMin = range.first.toFloat()
        val rawMax = range.second.toFloat()
        val span = rawMax - rawMin
        val pad = if (span == 0f) maxOf(rawMin * 0.05f, 200f) else maxOf(span * 0.18f, 80f)
        val lo by animateFloatAsState((rawMin - pad).coerceAtLeast(0f), tween(Ui.NORMAL), label = "yMin")
        val hi by animateFloatAsState(rawMax + pad, tween(Ui.NORMAL), label = "yMax")
        // Lu dans le dessin, jamais en composition : l'animation de l'axe ne redessine que le graphique
        fun yOf(v: Float, ch: Float) = ch - (v - lo) / (hi - lo).coerceAtLeast(1f) * ch

        Canvas(Modifier.fillMaxSize()) {
            val lm = lMargin.toPx()
            val ch = size.height - 22.dp.toPx()
            val y = { v: Float -> yOf(v, ch) }
            drawYAxis(yTicks(lo, hi, s.isEnglish), lm, ch, y)
        }

        Box(Modifier.fillMaxSize().padding(start = lMargin).horizontalScroll(scroll)) {
            Canvas(Modifier.width(slot * totalSlots).fillMaxHeight().pointerInput(totalSlots, slot) {
                detectTapGestures { o -> onSelect((o.x / slot.toPx()).toInt().coerceIn(0, totalSlots - 1)) }
            }) {
                val ch = size.height - 22.dp.toPx()
                val sl = size.width / totalSlots
                fun x(i: Int) = sl * i + sl / 2f
                fun y(v: Float) = yOf(v, ch)
                // Seuls les matchs visibles sont dessinés : le défilement reste fluide avec plus de 1 000 matchs
                val from = (scroll.value / sl).toInt().minus(1).coerceIn(0, points.size - 1)
                val to = ((scroll.value + viewportPx) / sl).toInt().plus(1).coerceIn(from, points.size - 1)

                // Sélection, sous les données
                if (selectedIndex != null && selectedIndex < totalSlots) {
                    val cx = x(selectedIndex)
                    drawLine(if (selectedIndex < points.size) Tone.active else Tone.gold, Offset(cx, 0f), Offset(cx, ch), 1.dp.toPx())
                }

                clipRect(bottom = ch) {
                    if (type == ChartType.CANDLESTICK) {
                        val w = (sl * 0.62f).coerceIn(2.dp.toPx(), 22.dp.toPx())
                        val stroke = 1.5.dp.toPx()
                        for (i in from..to) {
                            val r = points[i].rank.toFloat()
                            val p = if (i == 0) r else points[i - 1].rank.toFloat()
                            val top = y(maxOf(p, r))
                            val h = (y(minOf(p, r)) - top).coerceAtLeast(2.dp.toPx())
                            val left = x(i) - w / 2
                            when {
                                i == 0 || r == p -> drawRect(Tone.soft, Offset(left, top - 1.dp.toPx()), Size(w, 2.dp.toPx()))
                                r > p -> drawRect(Tone.gain, Offset(left, top), Size(w, h))
                                // Trop étroite ou trop courte pour être creuse : pleine
                                w < stroke * 3 || h < stroke * 3 -> drawRect(Tone.loss, Offset(left, top), Size(w, h))
                                else -> drawRect(Tone.loss, Offset(left + stroke / 2, top + stroke / 2), Size(w - stroke, h - stroke), style = Stroke(stroke))
                            }
                        }
                    } else {
                        for (i in maxOf(1, from)..to) {
                            val a = points[i - 1].rank; val b = points[i].rank
                            val color = if (b >= a) Tone.gain else Tone.loss
                            val x0 = x(i - 1); val y0 = y(a.toFloat()); val x1 = x(i); val y1 = y(b.toFloat())
                            if (type == ChartType.STRAIGHT_LINE) drawLine(color, Offset(x0, y0), Offset(x1, y1), 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            else drawPath(Path().apply { moveTo(x0, y0); val c = (x0 + x1) / 2; cubicTo(c, y0, c, y1, x1, y1) }, color, style = Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        }
                        // Un point à chaque changement de sens
                        if (sl >= 6.dp.toPx()) for (i in from..to) {
                            val turn = i == 0 || i == points.size - 1 || (points[i].rank - points[i - 1].rank >= 0) != (points[i + 1].rank - points[i].rank >= 0)
                            if (turn) {
                                val c = Offset(x(i), y(points[i].rank.toFloat()))
                                drawCircle(Tone.base, 4.dp.toPx(), c)
                                drawCircle(if (i > 0 && points[i].rank < points[i - 1].rank) Tone.loss else Tone.gain, 2.5.dp.toPx(), c)
                            }
                        }
                    }

                    // Estimation : zone 10–90 % et médiane, toutes deux en pointillés pour ne pas passer pour des résultats
                    if (forecast != null) {
                        val x0 = x(points.size - 1); val y0 = y(forecast.start.toFloat())
                        fun line(v: IntArray) = Path().apply { moveTo(x0, y0); for (k in 0 until forecast.horizon) lineTo(x(points.size + k), y(v[k].toFloat())) }
                        val band = line(forecast.p90).apply {
                            for (k in forecast.horizon - 1 downTo 0) lineTo(x(points.size + k), y(forecast.p10[k].toFloat()))
                            close()
                        }
                        val dash = { on: Float, off: Float -> PathEffect.dashPathEffect(floatArrayOf(on.dp.toPx(), off.dp.toPx())) }
                        drawPath(band, Tone.gold.copy(alpha = 0.12f))
                        drawPath(line(forecast.p90), Tone.gold.copy(alpha = 0.6f), style = Stroke(1.dp.toPx(), pathEffect = dash(2f, 3f)))
                        drawPath(line(forecast.p10), Tone.gold.copy(alpha = 0.6f), style = Stroke(1.dp.toPx(), pathEffect = dash(2f, 3f)))
                        drawPath(line(forecast.median), Tone.gold, style = Stroke(2.dp.toPx(), pathEffect = dash(6f, 4f)))
                    }
                }
                if (forecast != null) {
                    val x0 = x(points.size - 1)
                    drawLine(Tone.control, Offset(x0, 0f), Offset(x0, ch), 1.dp.toPx())
                    // Réduit plutôt que coupé quand la zone est étroite
                    val left = x0 + 6.dp.toPx()
                    val px = axisText.toPx() * ((size.width - left) / widthOf(s.forecastLabel, axisText.toPx())).coerceIn(0.6f, 1f)
                    drawIntoCanvas { it.nativeCanvas.drawText(s.forecastLabel, left, axisText.toPx(), paint(Tone.gold, px, Paint.Align.LEFT)) }
                }

                // Repère du point choisi
                if (selectedIndex != null && selectedIndex < totalSlots) {
                    val k = selectedIndex - points.size
                    val v = if (k < 0) points[selectedIndex].rank else forecast?.median?.get(k) ?: return@Canvas
                    val c = Offset(x(selectedIndex), y(v.toFloat()))
                    drawCircle(Tone.base, 7.dp.toPx(), c)
                    drawCircle(if (k < 0) Tone.active else Tone.gold, 5.dp.toPx(), c)
                }

                // Axe X : numéros de match, à pas rond
                val step = niceStep(44.dp.toPx() / sl.toDouble())
                val firstNo = points.first().absoluteIndex + 1
                val last = ((scroll.value + viewportPx) / sl).toInt().plus(1).coerceAtMost(totalSlots - 1)
                for (i in from..last) {
                    val no = firstNo + i
                    if (no % step == 0) xLabel("$no", x(i), if (i < points.size) Tone.soft else Tone.gold)
                }
            }
        }

        // Objectif : ligne fixe, par-dessus, visible seulement si elle tombe dans la plage affichée
        if (goal != null) Canvas(Modifier.fillMaxSize()) {
            val ch = size.height - 22.dp.toPx()
            val gy = yOf(goal.toFloat(), ch)
            if (gy in 0f..ch) {
                drawLine(Tone.active, Offset(lMargin.toPx(), gy), Offset(size.width, gy), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 5.dp.toPx())))
                val label = s.goalTitle
                val p = paint(Tone.ink, axisText.toPx(), Paint.Align.LEFT)
                val w = p.measureText(label) + 10.dp.toPx(); val h = 18.dp.toPx()
                val top = (gy - h / 2).coerceIn(0f, ch - h)
                drawRect(Tone.active, Offset(lMargin.toPx(), top), Size(w, h))
                drawIntoCanvas { it.nativeCanvas.drawText(label, lMargin.toPx() + 5.dp.toPx(), top + h / 2 - (p.fontMetrics.ascent + p.fontMetrics.descent) / 2, p) }
            }
        }
    }
}

/** Forme récente : une barre par match, vers le haut pour un gain, vers le bas pour une perte. */
@Composable
internal fun FormChart(deltas: List<Int>, modifier: Modifier = Modifier) {
    val top = (deltas.maxOfOrNull { abs(it) } ?: 0).coerceAtLeast(1)
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        val mid = size.height / 2
        val step = size.width / deltas.size.coerceAtLeast(10)
        val w = (step * 0.66f).coerceAtMost(18.dp.toPx())
        drawLine(Tone.control, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        deltas.forEachIndexed { i, d ->
            val h = (abs(d).toFloat() / top * (mid - 2.dp.toPx())).coerceAtLeast(2.dp.toPx())
            val left = step * i + (step - w) / 2
            if (d == 0) drawRect(Tone.soft, Offset(left, mid - 1.dp.toPx()), Size(w, 2.dp.toPx()))
            else drawRect(Tone.of(d), Offset(left, if (d > 0) mid - h else mid + 1.dp.toPx()), Size(w, h))
        }
    }
}

/** Couleur de chaque saison comparée, identique dans le graphique, la légende, les boutons et le tableau. */
internal fun compareColorsFor(keys: Collection<Int>): Map<Int, Color> =
    keys.sorted().withIndex().associate { (i, k) -> k to Tone.series[i % Tone.series.size] }

/** Trait de chaque saison comparée : la couleur n'est pas le seul repère. */
internal fun compareDashFor(index: Int): FloatArray? = when (index % 3) { 0 -> null; 1 -> floatArrayOf(8f, 4f); else -> floatArrayOf(2f, 4f) }

@Composable
internal fun SeasonComparisonChart(baseSeries: List<RankEntry>, compare: Map<Int, List<RankEntry>>, s: Strings, modifier: Modifier = Modifier) {
    val ranks = (baseSeries + compare.values.flatten()).map { it.rank }
    if (ranks.isEmpty()) return
    rememberChartFont()
    val lo0 = ranks.min().toFloat(); val hi0 = ranks.max().toFloat()
    val pad = ((hi0 - lo0) * 0.12f).coerceAtLeast(50f)
    val lo = (lo0 - pad).coerceAtLeast(0f); val hi = hi0 + pad
    val colors = compareColorsFor(compare.keys)
    val count = maxOf(baseSeries.size, compare.values.maxOfOrNull { it.size } ?: 1, 1)
    val density = LocalDensity.current
    val labelPx = with(density) { axisText.toPx() }
    val ticks = remember(lo, hi, s) { yTicks(lo, hi, s.isEnglish) }
    val lMargin = with(density) { ((ticks.maxOfOrNull { widthOf(it.second, labelPx) } ?: 0f).toDp() + 12.dp).coerceIn(44.dp, 130.dp) }

    Canvas(modifier.fillMaxWidth().height(220.dp)) {
        val lm = lMargin.toPx()
        val ch = size.height - 22.dp.toPx()
        val cw = size.width - lm - 6.dp.toPx()
        val y = { v: Float -> ch - (v - lo) / (hi - lo).coerceAtLeast(1f) * ch }
        fun x(i: Int) = if (count > 1) lm + cw * i / (count - 1) else lm
        drawYAxis(ticks, lm, ch, y)
        val step = niceStep(count / 5.0)
        for (no in step..count step step) xLabel("$no", x(no - 1), Tone.soft)
        fun path(e: List<RankEntry>) = Path().apply { e.forEachIndexed { i, r -> if (i == 0) moveTo(x(i), y(r.rank.toFloat())) else lineTo(x(i), y(r.rank.toFloat())) } }
        compare.keys.sorted().forEachIndexed { i, key ->
            val dash = compareDashFor(i)?.let { d -> PathEffect.dashPathEffect(FloatArray(d.size) { d[it].dp.toPx() }) }
            drawPath(path(compare.getValue(key)), colors.getValue(key), style = Stroke(1.5.dp.toPx(), pathEffect = dash))
        }
        drawPath(path(baseSeries), Tone.gold, style = Stroke(2.5.dp.toPx())) // Saison affichée : au-dessus et plus épaisse
    }
}
