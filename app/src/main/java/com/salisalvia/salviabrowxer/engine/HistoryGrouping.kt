package com.salisalvia.salviabrowxer.engine

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * History grouping/search helpers (Wave 5).
 *
 * The UI shows history as day sections (Today, Yesterday, older dates) with a local search.
 * All grouping is timezone-aware and uses plain [Calendar] so it works on API 24 without
 * java.time desugaring.
 */
object HistoryGrouping {
    data class Entry(
        val id: Long,
        val title: String,
        val url: String,
        val visitedAt: Long,
    )

    data class DaySection(
        val dayStartMillis: Long,
        val dateLabel: String,
        val isToday: Boolean,
        val isYesterday: Boolean,
        val entries: List<Entry>,
    )

    data class HostCount(
        val host: String,
        val visits: Int,
    )

    /** Local midnight that starts the day containing [timeMillis]. */
    fun dayStart(
        timeMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = timeMillis
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    fun groupByDay(
        entries: List<Entry>,
        timeZone: TimeZone = TimeZone.getDefault(),
        now: Long = System.currentTimeMillis(),
    ): List<DaySection> {
        if (entries.isEmpty()) return emptyList()
        val todayStart = dayStart(now, timeZone)
        val yesterdayStart = shiftDays(todayStart, -1, timeZone)
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }

        return entries
            .sortedByDescending { it.visitedAt }
            .groupBy { dayStart(it.visitedAt, timeZone) }
            .toSortedMap(reverseOrder())
            .map { (day, items) ->
                DaySection(
                    dayStartMillis = day,
                    dateLabel = formatter.format(day),
                    isToday = day == todayStart,
                    isYesterday = day == yesterdayStart,
                    entries = items,
                )
            }
    }

    private fun shiftDays(
        millis: Long,
        days: Int,
        timeZone: TimeZone,
    ): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = millis
        calendar.add(Calendar.DAY_OF_YEAR, days)
        return dayStart(calendar.timeInMillis, timeZone)
    }

    /** Case-insensitive search over title, URL and host. Blank query returns the newest entries. */
    fun search(
        entries: List<Entry>,
        query: String,
        limit: Int = 200,
    ): List<Entry> {
        if (limit <= 0) return emptyList()
        val needle = query.trim().lowercase(Locale.ROOT)
        val sorted = entries.sortedByDescending { it.visitedAt }
        if (needle.isEmpty()) return sorted.take(limit)
        return sorted
            .filter {
                it.title.lowercase(Locale.ROOT).contains(needle) ||
                    it.url.lowercase(Locale.ROOT).contains(needle) ||
                    hostOf(it.url).contains(needle)
            }.take(limit)
    }

    /** Entries visited inside the half-open range `[fromMillis, toMillis)`. */
    fun entriesInRange(
        entries: List<Entry>,
        fromMillis: Long,
        toMillis: Long,
    ): List<Entry> = entries.filter { it.visitedAt >= fromMillis && it.visitedAt < toMillis }.sortedByDescending { it.visitedAt }

    /** Most visited hosts, for the history overview header. */
    fun topHosts(
        entries: List<Entry>,
        limit: Int = 5,
    ): List<HostCount> {
        if (limit <= 0) return emptyList()
        return entries
            .map { hostOf(it.url) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { HostCount(host = it.key, visits = it.value) }
    }

    fun hostOf(url: String): String =
        runCatching { java.net.URI(url).host }
            .getOrNull()
            ?.lowercase(Locale.ROOT)
            ?.removePrefix("www.")
            .orEmpty()
}
