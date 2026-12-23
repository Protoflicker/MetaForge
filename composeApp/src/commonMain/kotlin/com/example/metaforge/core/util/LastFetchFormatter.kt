package com.example.metaforge.core.util

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Formats the "last successful online fetch" epoch-millis into a short label.
 * Returns "—" while a brand-new install is still waiting on its first sync.
 *
 * Example: 1748602800000 → "30 May 2026"
 */
fun formatLastFetched(epochMillis: Long?): String {
    if (epochMillis == null) return "—"
    val dt: LocalDateTime = Instant.fromEpochMilliseconds(epochMillis)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val month = MONTH_ABBR[dt.monthNumber - 1]
    val day = dt.dayOfMonth.toString().padStart(2, '0')
    return "$day $month ${dt.year}"
}

/** The same with the time of day: "30 May 2026, 14:05" */
fun formatLastFetchedTime(epochMillis: Long?): String {
    if (epochMillis == null) return "—"
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${formatLastFetched(epochMillis)}, ${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"
}

/** "2026-11-22" → "22 Nov" */
fun shortDate(isoDate: String): String {
    val parts = isoDate.take(10).split('-').mapNotNull { it.toIntOrNull() }
    val month = parts.getOrNull(1)?.let { MONTH_ABBR.getOrNull(it - 1) } ?: return isoDate
    return "${parts.last()} $month"
}

private val MONTH_ABBR = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)
