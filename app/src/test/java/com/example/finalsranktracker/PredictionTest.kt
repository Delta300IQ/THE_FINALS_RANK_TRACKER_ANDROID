package com.example.finalsranktracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PredictionTest {
    private val curve = RsCurve.DEFAULT

    /** Joueur fictif qui suit exactement la courbe (± 40 % de bruit par match). */
    private fun trueStep(v: Double, winRate: Double, rnd: Random): Double {
        val f = 0.6 + rnd.nextDouble() * 0.8
        return maxOf(0.0, if (rnd.nextDouble() < winRate) v + curve.gainAt(v) * f else v - curve.lossAt(v) * f)
    }

    private fun entries(ranks: List<Int>) = ranks.mapIndexed { i, r -> RankEntry(r, 1_000_000L + i * 3_600_000L) }

    @Test fun curveDecreasesWithRank() {
        var g = Double.MAX_VALUE
        for (rs in 30000..70000 step 500) { val x = curve.gainAt(rs.toDouble()); assertTrue(x <= g); g = x }
        assertEquals(658.0, curve.gainAt(10000.0), 0.01) // plat sous la première mesure
        assertEquals(27.0, curve.lossAt(90000.0), 0.01)  // plat au-dessus de la dernière
    }

    @Test fun invalidCurveRejected() {
        assertNull(RsCurve.fromTriples(listOf(Triple(40000.0, 500.0, 500.0), Triple(30000.0, 600.0, 500.0))))
        assertNull(RsCurve.fromTriples(listOf(Triple(30000.0, -1.0, 500.0), Triple(40000.0, 600.0, 500.0))))
    }

    @Test fun notEnoughMatches() {
        assertNull(buildMatchHistory(entries(listOf(1000, 1500, 1200))))
        // complété par la saison précédente
        val prev = entries((0 until 15).map { 20000 + (if (it % 2 == 0) 0 else 400) })
        assertNotNull(buildMatchHistory(entries(listOf(1000, 1500, 1200)), prev))
    }

    @Test fun outliersIgnored() {
        val ranks = (0 until 20).map { 20000 + it * 100 } + listOf(40000) // saisie aberrante +19 900
        val h = buildMatchHistory(entries(ranks))!!
        assertEquals(19, h.size)
    }

    @Test fun rsNeverNegative() {
        val ranks = (0 until 30).map { 2000 - it * 60 } // que des défaites près de 0
        val f = forecastRs(buildMatchHistory(entries(ranks))!!, 260, curve)
        assertTrue(f.p10.all { it >= 0 })
    }

    @Test fun bandIsOrderedAndWidens() {
        val rnd = Random(1)
        var v = 30000.0
        val ranks = (0 until 60).map { v = trueStep(v, 0.5, rnd); v.toInt() }
        val f = forecastRs(buildMatchHistory(entries(ranks))!!, ranks.last(), curve)
        for (k in 0 until f.horizon) assertTrue(f.p10[k] <= f.median[k] && f.median[k] <= f.p90[k])
        assertTrue(f.p90.last() - f.p10.last() > f.p90.first() - f.p10.first())
    }

    /** La zone 10–90 % doit contenir le vrai RS environ 8 fois sur 10. */
    @Test fun calibratedAround80Percent() {
        var inside = 0; var total = 0
        for (player in 0 until 40) {
            val rnd = Random(100L + player)
            val wr = 0.45 + rnd.nextDouble() * 0.12
            var v = 25000.0 + rnd.nextDouble() * 20000
            val ranks = (0 until 60).map { v = trueStep(v, wr, rnd); v.toInt() }
            val f = forecastRs(buildMatchHistory(entries(ranks))!!, ranks.last(), curve, runs = 1000)
            repeat(25) {
                var a = ranks.last().toDouble()
                repeat(20) { a = trueStep(a, wr, rnd) }
                total++
                if (a >= f.p10.last() && a <= f.p90.last()) inside++
            }
        }
        val rate = inside.toDouble() / total
        assertTrue("couverture $rate", rate in 0.68..0.92)
    }

    /** W = victoire +700, L = défaite −500, du plus ancien au plus récent. */
    private fun history(results: String): MatchHistory {
        var v = 30000
        return buildMatchHistory(entries(listOf(v) + results.map { v += if (it == 'W') 700 else -500; v }))!!
    }

    @Test fun recentMatchesWeighMore() {
        val old = "L".repeat(20) + "W".repeat(9)   // 31 % sur les anciens
        val hot = history(old + "LWWWW" + "LWWWW") // 8 victoires sur les 10 derniers
        assertTrue("forme ${hot.winRate}", hot.winRate > 0.58 && hot.longWinRate < 0.46)
        // mêmes victoires, mais placées plus ou moins récemment
        val last5 = history("L".repeat(25) + "LLLLL" + "WWWWW").winRate
        val prev5 = history("L".repeat(25) + "WWWWW" + "LLLLL").winRate
        val older = history("WWWWW" + "L".repeat(30)).winRate
        assertTrue(last5 > prev5 && prev5 > older)
        // exactement 10 matchs : pas d'anciens, pas de division par zéro
        assertEquals(0.5, history("LWLWLWLWLW").winRate, 0.06)
    }

    @Test fun goalHarderHigherUp() {
        val rnd = Random(3)
        var v = 30000.0
        val ranks = (0 until 60).map { v = trueStep(v, 0.55, rnd); v.toInt() }
        val h = buildMatchHistory(entries(ranks))!!
        val near = forecastGoal(h, 30000, 35000, curve, matchesLeft = 100)
        val far = forecastGoal(h, 30000, 50000, curve, matchesLeft = 100)
        assertNotNull(near.median)
        assertTrue((near.chanceBeforeSeasonEnd ?: 0.0) > (far.chanceBeforeSeasonEnd ?: 1.0))
    }
}
