package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HistoryGroupingTest {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 12,
    ): Long =
        Calendar
            .getInstance(utc)
            .apply {
                clear()
                set(year, month - 1, day, hour, 0, 0)
            }.timeInMillis

    private val now = millis(2026, 12, 5, 18)

    private fun entry(
        id: Long,
        title: String,
        url: String,
        day: Int,
        hour: Int = 10,
    ) = HistoryGrouping.Entry(id = id, title = title, url = url, visitedAt = millis(2026, 12, day, hour))

    @Test
    fun `day start is local midnight`() {
        val start = HistoryGrouping.dayStart(millis(2026, 12, 5, 23), utc)
        assertEquals(millis(2026, 12, 5, 0), start)
    }

    @Test
    fun `groups entries into today, yesterday and older days`() {
        val entries =
            listOf(
                entry(1, "Today", "https://a.example", day = 5),
                entry(2, "Yesterday", "https://b.example", day = 4),
                entry(3, "Older", "https://c.example", day = 1),
            )
        val sections = HistoryGrouping.groupByDay(entries, utc, now)
        assertEquals(3, sections.size)
        assertTrue(sections[0].isToday)
        assertTrue(sections[1].isYesterday)
        assertFalse(sections[2].isToday)
        assertEquals("2026-12-05", sections[0].dateLabel)
    }

    @Test
    fun `entries are newest first inside a day`() {
        val entries =
            listOf(
                entry(1, "Morning", "https://a.example", day = 5, hour = 8),
                entry(2, "Evening", "https://b.example", day = 5, hour = 20),
            )
        val sections = HistoryGrouping.groupByDay(entries, utc, now)
        assertEquals(1, sections.size)
        assertEquals("Evening", sections[0].entries.first().title)
    }

    @Test
    fun `search matches title, url and host case-insensitively`() {
        val entries =
            listOf(
                entry(1, "Kotlin docs", "https://kotlinlang.org/docs", day = 5),
                entry(2, "News", "https://news.example.com", day = 4),
            )
        assertEquals(1, HistoryGrouping.search(entries, "KOTLIN").size)
        assertEquals(1, HistoryGrouping.search(entries, "news.example").size)
        assertEquals(2, HistoryGrouping.search(entries, "").size)
        assertEquals(0, HistoryGrouping.search(entries, "python").size)
    }

    @Test
    fun `search respects the limit`() {
        val entries = (1..10L).map { entry(it, "Page $it", "https://example.com/$it", day = 5) }
        assertEquals(3, HistoryGrouping.search(entries, "example", limit = 3).size)
    }

    @Test
    fun `top hosts counts visits`() {
        val entries =
            listOf(
                entry(1, "A", "https://www.example.com/a", day = 5),
                entry(2, "B", "https://example.com/b", day = 4),
                entry(3, "C", "https://other.example.org", day = 3),
            )
        val hosts = HistoryGrouping.topHosts(entries, limit = 2)
        assertEquals("example.com", hosts.first().host)
        assertEquals(2, hosts.first().visits)
        assertEquals(2, hosts.size)
    }

    @Test
    fun `entries in range are filtered and newest first`() {
        val entries =
            listOf(
                entry(1, "A", "https://a.example", day = 3),
                entry(2, "B", "https://b.example", day = 4),
                entry(3, "C", "https://c.example", day = 5),
            )
        val ranged = HistoryGrouping.entriesInRange(entries, millis(2026, 12, 4, 0), millis(2026, 12, 5, 0))
        assertEquals(1, ranged.size)
        assertEquals(2L, ranged.first().id)
    }

    @Test
    fun `empty history yields no sections`() {
        assertTrue(HistoryGrouping.groupByDay(emptyList(), utc, now).isEmpty())
    }
}
