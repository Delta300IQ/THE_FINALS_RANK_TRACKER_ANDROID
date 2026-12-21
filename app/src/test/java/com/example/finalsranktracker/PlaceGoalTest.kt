package com.example.finalsranktracker

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class PlaceGoalTest {
    private val day = 86_400_000L
    private val board = List(500) { 70_000 - it * 30 }

    @Test fun `un objectif de place suit le score de cette place`() {
        assertEquals(100, goalPlaceOf(placeGoalValue(100)))
        assertNull(goalPlaceOf(RUBY_FALLBACK))
        assertNull(goalPlaceOf(48_000))
        assertNull(goalPlaceOf(null))
        assertEquals(board[99], goalRs(placeGoalValue(100), CURRENT_SEASON, board))
        assertEquals(board[0], goalRs(placeGoalValue(1), CURRENT_SEASON, board))
        assertNull(goalRs(placeGoalValue(100), CURRENT_SEASON, null))      // classement pas encore lu
        assertNull(goalRs(placeGoalValue(100), CURRENT_SEASON - 1, board)) // saison passée
        assertEquals(48_000, goalRs(48_000, CURRENT_SEASON, board))        // objectifs de rang inchangés
        assertEquals(RUBY_FALLBACK, goalRs(RUBY_FALLBACK, CURRENT_SEASON - 1, board))
    }

    /** Relevés toutes les 6 h pendant [days] jours, chaque place montant de [perDay] RS par jour. */
    private fun track(days: Int, perDay: Double, end: Long): List<BoardSnapshot> {
        val every = 6 * 3_600_000L
        val n = (days * day / every).toInt()
        return (0..n).map { k ->
            val elapsed = k * every / day.toDouble()
            BoardSnapshot(end - (n - k) * every, IntArray(GOAL_PLACES.size) { i -> (60_000 + i * 2_000 + perDay * elapsed).toInt() })
        }
    }

    @Test fun `la montee d'une place se mesure sur les releves`() {
        val now = 100 * day
        val typical = placeRisePerDay(100, emptyList(), now)
        assertTrue(typical > 0)
        assertEquals(120.0, placeRisePerDay(100, track(3, 120.0, now), now), 1.0)
        assertEquals(120.0, placeRisePerDay(1, track(3, 120.0, now), now), 1.0)
        assertEquals(typical, placeRisePerDay(100, track(1, 500.0, now), now), 0.0)            // moins de 2 jours : valeur type
        assertEquals(typical, placeRisePerDay(100, track(3, 120.0, now - 8 * day), now), 0.0)  // relevés trop vieux
        assertEquals(0.0, placeRisePerDay(100, track(3, -50.0, now), now), 0.0)                // jamais négative
        assertEquals(0.0, placeRisePerDay(42, track(3, 120.0, now), now), 0.0)                 // place non relevée
    }

    @Test fun `un releve toutes les 2 h au plus, 7 jours gardes, relus a l'identique`() {
        val t0 = 50 * day
        var tr = addSnapshot(emptyList(), board, t0)
        assertArrayEquals(intArrayOf(board[249], board[99], board[49], board[9], board[0]), tr.single().scores)
        tr = addSnapshot(tr, board, t0 + 3_600_000L) // 1 h après : ignoré
        assertEquals(1, tr.size)
        tr = addSnapshot(tr, board.map { it + 40 }, t0 + 3 * 3_600_000L)
        assertEquals(2, tr.size)

        val back = parseTrack(formatTrack(CURRENT_SEASON, tr), CURRENT_SEASON)
        assertEquals(tr.map { it.time }, back.map { it.time })
        tr.zip(back).forEach { (a, b) -> assertArrayEquals(a.scores, b.scores) }
        assertTrue(parseTrack(formatTrack(CURRENT_SEASON, tr), CURRENT_SEASON - 1).isEmpty()) // autre saison
        assertTrue(parseTrack(null, CURRENT_SEASON).isEmpty())
        assertEquals(1, parseTrack("$CURRENT_SEASON|1:1,2,3;5:1,2,3,4,5;x", CURRENT_SEASON).size)

        assertEquals(1, addSnapshot(tr, board, t0 + 8 * day).size) // les relevés de plus de 7 jours sont oubliés
        assertTrue(addSnapshot(emptyList(), board.take(200), t0).isEmpty()) // classement incomplet
    }

    @Test fun `un objectif qui monte demande plus de matchs`() {
        val rnd = Random(5)
        var v = 58_000
        val ranks = (0 until 60).map { v += if (rnd.nextDouble() < 0.62) 110 else -130; v }
        val h = buildMatchHistory(ranks.mapIndexed { i, r -> RankEntry(r, 1_000_000L + i * 3_600_000L) })!!
        val still = forecastGoal(h, 58_000, 59_000, matchesLeft = 300)
        val moving = forecastGoal(h, 58_000, 59_000, matchesLeft = 300, rise = 5.0)
        val runaway = forecastGoal(h, 58_000, 59_000, matchesLeft = 300, rise = 200.0)
        assertTrue(moving.median!! > still.median!!)
        assertTrue(moving.chanceBeforeSeasonEnd!! <= still.chanceBeforeSeasonEnd!!)
        assertTrue(runaway.chanceBeforeSeasonEnd!! < 0.05)
    }
}
