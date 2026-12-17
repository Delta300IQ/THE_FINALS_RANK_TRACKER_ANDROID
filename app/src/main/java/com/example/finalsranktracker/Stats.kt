package com.example.finalsranktracker

import kotlin.math.abs

// ─────────────────────────────────────────────────────────────
// Calculs statistiques sur les matchs
// ─────────────────────────────────────────────────────────────
internal fun longestStreak(deltas: List<Int>, predicate: (Int) -> Boolean): Int {
    var max = 0
    var curr = 0
    deltas.forEach {
        if (predicate(it)) {
            curr++
            max = maxOf(max, curr)
        } else {
            curr = 0
        }
    }
    return max
}

internal fun calculateStatsByTag(entries: List<RankEntry>, isEnglish: Boolean): Map<String, Pair<Double?, Double?>> {
    if (entries.size < 2) return emptyMap()
    val gains = mutableMapOf<String, MutableList<Int>>()
    val losses = mutableMapOf<String, MutableList<Int>>()

    for (i in 1 until entries.size) {
        val delta = entries[i].rank - entries[i - 1].rank
        entries[i].notes.forEach { raw ->
            val tag = translateTag(raw, isEnglish)
            if (delta > 0) {
                gains.getOrPut(tag) { mutableListOf() }.add(delta)
            } else if (delta < 0) {
                losses.getOrPut(tag) { mutableListOf() }.add(abs(delta))
            }
        }
    }
    val allKeys = (gains.keys + losses.keys).toSet()
    return allKeys.associateWith { key ->
        Pair(gains[key]?.average(), losses[key]?.average()?.let { -it })
    }
}

internal fun countMatchesByTag(entries: List<RankEntry>, isEnglish: Boolean): Map<String, Int> {
    val map = mutableMapOf<String, Int>()
    entries.forEach { e ->
        e.notes.forEach { raw ->
            val tag = translateTag(raw, isEnglish)
            map[tag] = (map[tag] ?: 0) + 1
        }
    }
    return map
}

internal fun averageDeltaByDayOfWeek(entries: List<RankEntry>): List<Double?> {
    val sums = DoubleArray(7)
    val counts = IntArray(7)
    for (i in 1 until entries.size) {
        val delta = (entries[i].rank - entries[i - 1].rank).toDouble()
        val dayOfWeek = java.util.Calendar.getInstance().apply { timeInMillis = entries[i].timestamp }.get(java.util.Calendar.DAY_OF_WEEK)
        val day = (dayOfWeek + 5) % 7
        sums[day] += delta
        counts[day] += 1
    }
    return (0..6).map { if (counts[it] > 0) sums[it] / counts[it] else null }
}

internal fun averageDeltaByHourBucket(entries: List<RankEntry>): List<Double?> {
    val sums = DoubleArray(HOUR_BUCKETS.size)
    val counts = IntArray(HOUR_BUCKETS.size)
    for (i in 1 until entries.size) {
        val delta = (entries[i].rank - entries[i - 1].rank).toDouble()
        val hr = java.util.Calendar.getInstance().apply { timeInMillis = entries[i].timestamp }.get(java.util.Calendar.HOUR_OF_DAY)
        val b = HOUR_BUCKETS.indexOfFirst { hr in it }
        if (b >= 0) {
            sums[b] += delta
            counts[b] += 1
        }
    }
    return HOUR_BUCKETS.indices.map { if (counts[it] > 0) sums[it] / counts[it] else null }
}

internal fun getProgressForPeriod(entries: List<RankEntry>, startMs: Long): Int? {
    if (entries.isEmpty()) return null
    val pe = entries.filter { it.timestamp >= startMs }
    if (pe.isEmpty()) return null
    val start = entries.lastOrNull { it.timestamp < startMs }?.rank ?: pe.first().rank
    return pe.last().rank - start
}
