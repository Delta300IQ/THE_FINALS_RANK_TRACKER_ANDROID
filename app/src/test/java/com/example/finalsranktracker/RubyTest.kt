package com.example.finalsranktracker

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Le seuil Ruby suit le 500e joueur, sans changer les objectifs déjà enregistrés ni les autres rangs. */
class RubyTest {
    @After fun reset() = setRubyRs(RUBY_FALLBACK)

    @Test fun `un objectif Ruby suit le classement mais s'enregistre comme avant`() {
        setRubyRs(53_709)
        assertEquals(RUBY_FALLBACK, goalToSave(53_709))
        assertEquals(53_709, goalRs(RUBY_FALLBACK, CURRENT_SEASON))
        setRubyRs(61_200)
        assertEquals(61_200, goalRs(RUBY_FALLBACK, CURRENT_SEASON))
        assertEquals("Ruby", goalTier(goalRs(RUBY_FALLBACK, CURRENT_SEASON)!!))
    }

    @Test fun `une saison terminee et les autres rangs ne bougent pas`() {
        setRubyRs(61_200)
        assertEquals(RUBY_FALLBACK, goalRs(RUBY_FALLBACK, CURRENT_SEASON - 1))
        assertEquals("Ruby", goalTier(RUBY_FALLBACK))
        assertEquals(40_000, goalToSave(40_000))
        assertEquals(40_000, goalRs(40_000, CURRENT_SEASON))
        assertEquals("Diamond 4", goalTier(40_000))
    }

    @Test fun `un 500e joueur encore sous Diamant I est ignore`() {
        setRubyRs(53_709)
        setRubyRs(31_000)
        assertEquals(53_709, rubyRs)
    }

    @Test fun `un score au moins egal a celui du 500e donne Ruby`() {
        setRubyRs(53_709)
        assertEquals("Diamond 1", rankNameFor(53_708))
        assertEquals("Ruby", rankNameFor(53_709))
        assertEquals("Ruby", rankNameFor(54_000))
        setRubyRs(55_500)
        assertEquals("Diamond 1", rankNameFor(54_000))
    }

    @Test fun `Diamant I progresse vers le score du 500e`() {
        setRubyRs(53_709)
        val (pct, remaining, next) = getProgressToNextRank(50_604)!!
        assertEquals("Ruby", next)
        assertEquals(3_105, remaining)
        assertEquals(50, pct)
        assertEquals(null, getProgressToNextRank(53_709))
    }

    @Test fun `la jauge Ruby va du 500e au n°1`() {
        val board = listOf(70_520, 65_000) + List(497) { 60_000 - it * 10 } + 53_846 // 500 scores, du n°1 au 500e
        val third = rubyStanding(60_000, null, board)!!
        assertEquals(3, third.place)
        assertEquals(10_520, third.toTop)
        assertEquals(497 / 499f, third.fraction, 1e-6f)
        val last = rubyStanding(53_846, null, board)!!
        assertEquals(500, last.place)
        assertEquals(0f, last.fraction, 0f)
        val first = rubyStanding(71_000, null, board)!!
        assertEquals(1, first.place)
        assertEquals(0, first.toTop)
        assertEquals(1f, first.fraction, 0f)
    }

    @Test fun `la place du profil importe passe avant celle du score`() {
        val board = listOf(70_520) + List(498) { 60_000 - it * 10 } + 53_846
        assertEquals(240, rubyStanding(60_000, 240, board)!!.place)
        assertEquals(2, rubyStanding(60_000, 4_218, board)!!.place) // Place hors du top 500 : ancienne, ignorée
        assertNull(rubyStanding(60_000, null, null))
    }
}
