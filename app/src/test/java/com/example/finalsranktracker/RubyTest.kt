package com.example.finalsranktracker

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** Le seuil Ruby suit le 500e joueur, sans changer les objectifs déjà enregistrés ni les règles de rang. */
class RubyTest {
    @After fun reset() = setRubyRs(RUBY_FALLBACK)

    @Test fun `un objectif Ruby suit le classement mais s'enregistre comme avant`() {
        setRubyRs(53_709)
        assertEquals(RUBY_FALLBACK, goalToSave(53_709))
        assertEquals(53_709, goalRs(RUBY_FALLBACK, CURRENT_SEASON))
        setRubyRs(61_200)
        assertEquals(61_200, goalRs(RUBY_FALLBACK, CURRENT_SEASON))
        assertEquals("Ruby", goalTier(goalRs(RUBY_FALLBACK, CURRENT_SEASON)))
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

    @Test fun `le rang Ruby demande toujours une place dans les 500 premiers`() {
        setRubyRs(53_709)
        assertEquals("Diamond 1", rankNameFor(54_000))
        assertEquals("Diamond 1", rankNameFor(54_000, 501))
        assertEquals("Ruby", rankNameFor(54_000, 500))
    }
}
