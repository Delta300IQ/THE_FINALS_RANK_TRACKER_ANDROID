package com.example.finalsranktracker

import android.content.Context
import org.json.JSONArray
import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

// ─────────────────────────────────────────────────────────────
// Prédiction du RS (voir docs/PREDICTION.md)
// Monte-Carlo : taux de victoire récent + tirage des vrais gains/pertes du joueur,
// corrigés par la courbe « gain/perte moyen selon le RS » mesurée sur la population.
// Aucune dépendance à l'interface : testable en test unitaire.
// ─────────────────────────────────────────────────────────────

/** Gain moyen et perte moyenne (valeur absolue) selon le RS, interpolés linéairement, plats aux extrémités. */
internal class RsCurve(private val rs: DoubleArray, private val gain: DoubleArray, private val loss: DoubleArray) {
    fun gainAt(v: Double) = interp(v, gain)
    fun lossAt(v: Double) = interp(v, loss)

    private fun interp(v: Double, col: DoubleArray): Double {
        if (v <= rs.first()) return col.first()
        if (v >= rs.last()) return col.last()
        for (i in 1 until rs.size) if (v <= rs[i]) {
            val t = (v - rs[i - 1]) / (rs[i] - rs[i - 1])
            return col[i - 1] + t * (col[i] - col[i - 1])
        }
        return col.last()
    }

    companion object {
        /**
         * Mesure saison 12 : 518 joueurs du Top 10 000, 56 340 matchs (historiques davg25), tranches de 2 500 RS.
         * Effet « intra-joueur » (chaque joueur comparé à lui-même) : seule la forme de la courbe compte ici.
         * [RS, gain moyen, perte moyenne]
         */
        val DEFAULT = fromTriples(listOf(
            Triple(33750.0, 658.0, 529.0), Triple(36250.0, 629.0, 523.0), Triple(38750.0, 576.0, 524.0),
            Triple(41250.0, 495.0, 514.0), Triple(43750.0, 400.0, 451.0), Triple(46250.0, 332.0, 383.0),
            Triple(48750.0, 275.0, 324.0), Triple(51250.0, 229.0, 272.0), Triple(53750.0, 184.0, 233.0),
            Triple(56250.0, 146.0, 184.0), Triple(58750.0, 108.0, 140.0), Triple(61250.0, 79.0, 111.0),
            Triple(63750.0, 55.0, 66.0), Triple(66250.0, 33.0, 49.0), Triple(68750.0, 18.0, 27.0)
        ))!!

        fun fromTriples(t: List<Triple<Double, Double, Double>>): RsCurve? {
            if (t.size < 2) return null
            if (t.zipWithNext().any { (a, b) -> b.first <= a.first }) return null
            if (t.any { it.second <= 0 || it.third <= 0 || it.second > 5000 || it.third > 5000 }) return null
            return RsCurve(t.map { it.first }.toDoubleArray(), t.map { it.second }.toDoubleArray(), t.map { it.third }.toDoubleArray())
        }

        /** Format de season.json : "rsCurve": [[32500, 669, 493], ...]. Null si invalide. */
        fun parse(json: String?): RsCurve? = try {
            val a = JSONArray(json ?: return null)
            fromTriples((0 until a.length()).map { i ->
                val r = a.getJSONArray(i); Triple(r.getDouble(0), r.getDouble(1), r.getDouble(2))
            })
        } catch (e: Exception) { null }
    }
}

internal const val KEY_RS_CURVE_REMOTE = "rs_curve_remote"

internal fun loadRsCurve(c: Context): RsCurve =
    RsCurve.parse(c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_RS_CURVE_REMOTE, null)) ?: RsCurve.DEFAULT

/**
 * Matchs récents servant de base : RS avant le match, variation, poids (demi-vie 20 matchs).
 * [weight] ne sert qu'à tirer la taille des gains/pertes ; le taux de victoire a ses propres parts ([FORM_SHARES]).
 */
internal class MatchHistory(val origin: DoubleArray, val delta: DoubleArray, val weight: DoubleArray) {
    val size get() = delta.size
    val wins = delta.indices.filter { delta[it] > 0 }
    val losses = delta.indices.filter { delta[it] < 0 }

    /** Forme du moment : taux de victoire selon [FORM_SHARES], ramené vers 50 % (+5 victoires / +5 défaites fictives). */
    val winRate: Double
    /** Nombre « effectif » de matchs derrière [winRate] (pour son incertitude). */
    val effectiveCount: Double
    /** Niveau global : tous les matchs à égalité, même correction. */
    val longWinRate = (wins.size + 5.0) / (size + 10.0)

    init {
        fun block(age: Int) = if (age < 5) 0 else if (age < 10) 1 else 2
        val counts = IntArray(3).also { c -> for (age in 0 until size) c[block(age)]++ }
        // Part du bloc répartie entre ses matchs ; un bloc vide est ignoré (division par le total).
        val w = DoubleArray(size) { val b = block(size - 1 - it); FORM_SHARES[b] / counts[b] }
        val total = w.sum()
        val effective = total * total / w.sumOf { it * it }
        winRate = (wins.sumOf { w[it] } / total * effective + 5.0) / (effective + 10.0)
        effectiveCount = effective + 10.0
    }
}

internal const val PREDICTION_MIN_MATCHES = 10
/** Part de chaque bloc dans le taux de victoire : 5 derniers matchs, les 5 d'avant, tous les plus anciens. */
private val FORM_SHARES = doubleArrayOf(0.45, 0.35, 0.20)
/** La forme du moment s'estompe : après ce nombre de matchs simulés, moitié du chemin vers le niveau global. */
private const val FORM_HALF_LIFE = 20.0
private const val MAX_HISTORY = 60
private const val MAX_ABS_DELTA = 2500

/** Variations utilisables (hors saisies aberrantes et matchs nuls), complétées par la saison précédente si besoin. */
internal fun buildMatchHistory(current: List<RankEntry>, previous: List<RankEntry>? = null): MatchHistory? {
    fun pairs(e: List<RankEntry>) = e.sortedBy { it.timestamp }.map { it.rank }.zipWithNext()
        .filter { (a, b) -> b != a && abs(b - a) <= MAX_ABS_DELTA }
    var p = pairs(current).takeLast(MAX_HISTORY)
    if (p.size < PREDICTION_MIN_MATCHES && previous != null) p = (pairs(previous) + p).takeLast(MAX_HISTORY)
    if (p.size < PREDICTION_MIN_MATCHES) return null
    val n = p.size
    return MatchHistory(
        DoubleArray(n) { p[it].first.toDouble() },
        DoubleArray(n) { (p[it].second - p[it].first).toDouble() },
        DoubleArray(n) { 0.5.pow((n - 1 - it) / 20.0) }
    )
}

/** Un match simulé : tire victoire/défaite puis une vraie variation passée, mise à l'échelle du RS actuel. */
private class Simulator(private val h: MatchHistory, private val curve: RsCurve, private val rnd: Random) {
    private val winCum = cumulative(h.wins)
    private val lossCum = cumulative(h.losses)

    private fun cumulative(idx: List<Int>): DoubleArray {
        var s = 0.0; return DoubleArray(idx.size) { s += h.weight[idx[it]]; s }
    }

    private fun pick(idx: List<Int>, cum: DoubleArray): Int {
        val r = rnd.nextDouble() * cum.last()
        var lo = 0; var hi = cum.size - 1
        while (lo < hi) { val m = (lo + hi) / 2; if (cum[m] < r) lo = m + 1 else hi = m }
        return idx[lo]
    }

    /** Niveau de départ tiré pour une suite de matchs : la forme du moment ± son incertitude (indispensable au-delà de ~20 matchs). */
    fun drawWinRate(): Double = (h.winRate + rnd.nextGaussian() * sqrt(h.winRate * (1 - h.winRate) / h.effectiveCount)).coerceIn(0.02, 0.98)

    /** [played] : matchs déjà simulés dans cette suite. */
    fun step(v: Double, winRate: Double, played: Int): Double {
        val faded = winRate + (h.longWinRate - h.winRate) * (1 - 0.5.pow(played / FORM_HALF_LIFE))
        val win = rnd.nextDouble() < faded.coerceIn(0.02, 0.98)
        val d = if (win) {
            if (h.wins.isEmpty()) curve.gainAt(v)
            else { val i = pick(h.wins, winCum); h.delta[i] * curve.gainAt(v) / curve.gainAt(h.origin[i]) }
        } else {
            if (h.losses.isEmpty()) -curve.lossAt(v)
            else { val i = pick(h.losses, lossCum); h.delta[i] * curve.lossAt(v) / curve.lossAt(h.origin[i]) }
        }
        return max(0.0, v + d)
    }
}

/** RS après 1..horizon matchs : 10e percentile, médiane, 90e percentile. */
internal class RsForecast(val start: Int, val p10: IntArray, val median: IntArray, val p90: IntArray) {
    val horizon get() = median.size
    val min get() = p10.minOrNull() ?: start
    val max get() = p90.maxOrNull() ?: start
}

internal fun forecastRs(h: MatchHistory, start: Int, curve: RsCurve = RsCurve.DEFAULT, horizon: Int = 20, runs: Int = 2000, seed: Long = 42L): RsForecast {
    val sim = Simulator(h, curve, Random(seed))
    val paths = Array(horizon) { DoubleArray(runs) }
    for (r in 0 until runs) {
        var v = start.toDouble()
        val wr = sim.drawWinRate()
        for (k in 0 until horizon) { v = sim.step(v, wr, k); paths[k][r] = v }
    }
    val p10 = IntArray(horizon); val med = IntArray(horizon); val p90 = IntArray(horizon)
    for (k in 0 until horizon) {
        val s = paths[k].also { it.sort() }
        p10[k] = s[(runs * 0.1).toInt()].toInt()
        med[k] = s[runs / 2].toInt()
        p90[k] = s[(runs * 0.9).toInt().coerceAtMost(runs - 1)].toInt()
    }
    return RsForecast(start, p10, med, p90)
}

/**
 * Objectif : nombre de matchs pour l'atteindre (10e, 50e, 90e percentiles ; null = au-delà de [cap])
 * et probabilité de l'atteindre en [matchesLeft] matchs (fin de saison au rythme actuel).
 */
internal class GoalForecast(val low: Int?, val median: Int?, val high: Int?, val chanceBeforeSeasonEnd: Double?)

internal fun forecastGoal(
    h: MatchHistory, start: Int, goal: Int, curve: RsCurve = RsCurve.DEFAULT,
    matchesLeft: Int? = null, runs: Int = 1000, cap: Int = 1500, seed: Long = 42L
): GoalForecast {
    val sim = Simulator(h, curve, Random(seed))
    val needed = IntArray(runs)
    for (r in 0 until runs) {
        val wr = sim.drawWinRate()
        var v = start.toDouble(); var k = 0
        while (v < goal && k <= cap) { v = sim.step(v, wr, k); k++ }
        needed[r] = if (v >= goal) k else Int.MAX_VALUE
    }
    needed.sort()
    fun pct(q: Double) = needed[(runs * q).toInt().coerceAtMost(runs - 1)].takeIf { it != Int.MAX_VALUE }
    val chance = matchesLeft?.let { left -> needed.count { it <= left }.toDouble() / runs }
    return GoalForecast(pct(0.1), pct(0.5), pct(0.9), chance)
}

/** Matchs par jour sur la saison (au moins 1 jour d'écart pour éviter un rythme absurde en début de saison). */
internal fun matchesPerDay(entries: List<RankEntry>, now: Long = System.currentTimeMillis()): Double? {
    if (entries.size < 2) return null
    val days = max(1.0, (now - entries.minOf { it.timestamp }) / 86_400_000.0)
    return entries.size / days
}
