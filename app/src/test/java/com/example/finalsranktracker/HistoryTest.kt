package com.example.finalsranktracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** Tri, filtres et repères de l'historique : c'est là que se logeaient les défauts « 30 jours » et dates décalées. */
class HistoryTest {
    private fun daysAgo(n: Int, hour: Int = 12) = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_YEAR, -n)
    }.timeInMillis

    private val entries = listOf(
        RankEntry(19_900, daysAgo(40)),
        RankEntry(20_100, daysAgo(29, 1), listOf("SoloQ")),
        RankEntry(20_900, daysAgo(6, 1), listOf("DuoQ")),
        RankEntry(20_500, daysAgo(0, 1), listOf("SoloQ"))
    )

    private fun rows(f: HistoryFilter) = historyRows(entries, f, isEnglish = false)

    @Test fun `le plus recent en premier, avec les variations calculees sur toute la saison`() {
        val r = rows(HistoryFilter())
        assertEquals(listOf(3, 2, 1, 0), r.map { it.index })
        assertEquals(listOf(-400, 800, 200, null), r.map { it.delta })
        // Le filtre ne change pas la variation : elle reste calculée avec le match précédent réel
        assertEquals(listOf(-400, 200), rows(HistoryFilter(tags = setOf("SoloQ"))).map { it.delta })
    }

    @Test fun `les periodes comptent des jours entiers, aujourd'hui compris`() {
        assertEquals(listOf(3), rows(HistoryFilter(period = HistoryDateFilter.TODAY)).map { it.index })
        assertEquals(listOf(3, 2), rows(HistoryFilter(period = HistoryDateFilter.THIS_WEEK)).map { it.index })
        assertEquals(listOf(3, 2, 1), rows(HistoryFilter(period = HistoryDateFilter.THIS_MONTH)).map { it.index })
    }

    @Test fun `un seul record de saison, et les changements de rang sont signales`() {
        val r = rows(HistoryFilter(sort = HistorySortMode.OLDEST_FIRST))
        assertEquals(listOf(2), r.filter { it.isPeak }.map { it.index })
        assertNull(r.first().newRank)
        r.drop(1).forEach { row ->
            val changed = rankNameFor(entries[row.index].rank) != rankNameFor(entries[row.index - 1].rank)
            assertEquals(changed, row.newRank != null)
        }
        assertTrue(r.any { it.newRank != null })
    }

    @Test fun `les dates du calendrier couvrent le jour local entier`() {
        val before = TimeZone.getDefault()
        try {
            for (zone in listOf("America/Los_Angeles", "UTC", "Europe/Paris", "Pacific/Auckland")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(2026, Calendar.DECEMBER, 20) }.timeInMillis
                val from = Calendar.getInstance().apply { timeInMillis = utcDayToLocal(utc, false) }
                val to = Calendar.getInstance().apply { timeInMillis = utcDayToLocal(utc, true) }
                assertEquals(zone, listOf(20, 0, 0), listOf(from.get(Calendar.DAY_OF_MONTH), from.get(Calendar.HOUR_OF_DAY), from.get(Calendar.MINUTE)))
                assertEquals(zone, listOf(20, 23, 59), listOf(to.get(Calendar.DAY_OF_MONTH), to.get(Calendar.HOUR_OF_DAY), to.get(Calendar.MINUTE)))
            }
        } finally { TimeZone.setDefault(before) }
    }
}
