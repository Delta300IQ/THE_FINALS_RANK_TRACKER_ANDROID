package com.example.finalsranktracker

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────────────────────
// Formatage des nombres et des dates
// ─────────────────────────────────────────────────────────────
// Format des nombres selon la langue choisie dans l'app (mis à jour par setNumberLocale)
private val numberFormatFr: NumberFormat = NumberFormat.getNumberInstance(Locale.FRANCE)
private val numberFormatEn: NumberFormat = NumberFormat.getNumberInstance(Locale.US)
@Volatile private var useEnglishNumbers = false
internal fun setNumberLocale(isEnglish: Boolean) { useEnglishNumbers = isEnglish }

internal fun formatNum(n: Int?): String {
    if (n == null) return "—"
    val fmt = if (useEnglishNumbers) numberFormatEn else numberFormatFr
    return synchronized(fmt) { fmt.format(n.toLong()) }
}

internal fun formatSigned(n: Int?): String {
    if (n == null) return "—"
    return (if (n >= 0) "+" else "") + formatNum(n)
}

/** « 58 % » en français, « 58% » en anglais. */
internal fun percent(n: Int): String = if (useEnglishNumbers) "$n%" else "$n\u00A0%"

internal fun formatDateTime(timestamp: Long, isEnglish: Boolean): String {
    val pattern = stringsFor(isEnglish).mmDdYyyyHh
    val locale = if (isEnglish) Locale.US else Locale.FRANCE
    val sdf = SimpleDateFormat(pattern, locale)
    return sdf.format(Date(timestamp))
}

// Un match rapporte ou coûte des RS selon la place finale et le seed : on compte des gains et des pertes, pas des victoires.
internal fun Strings.gains(n: Int) = (if (isSingular(n)) gainOne else gainMany).format(n)
internal fun Strings.losses(n: Int) = (if (isSingular(n)) lossOne else lossMany).format(n)
private fun Strings.isSingular(n: Int) = n == 1 || (n == 0 && !isEnglish)
