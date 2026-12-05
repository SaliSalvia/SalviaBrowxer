package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JalaliDateTest {
    @Test
    fun `converts known Nowruz dates`() {
        assertEquals(JalaliDate.Date(1403, 1, 1), JalaliDate.fromGregorian(2024, 3, 20))
        assertEquals(JalaliDate.Date(1400, 1, 1), JalaliDate.fromGregorian(2021, 3, 21))
    }

    @Test
    fun `converts a regular date`() {
        assertEquals(JalaliDate.Date(1405, 9, 14), JalaliDate.fromGregorian(2026, 12, 5))
        assertEquals(JalaliDate.Date(1378, 10, 11), JalaliDate.fromGregorian(2000, 1, 1))
    }

    @Test
    fun `converts Jalali back to Gregorian`() {
        assertEquals(Triple(2024, 3, 20), JalaliDate.toGregorian(1403, 1, 1))
        assertEquals(Triple(2026, 12, 5), JalaliDate.toGregorian(1405, 9, 14))
    }

    @Test
    fun `round-trips every day across four years`() {
        var year = 2020
        var month = 1
        var day = 1
        repeat(1461) {
            val jalali = JalaliDate.fromGregorian(year, month, day)
            val back = JalaliDate.toGregorian(jalali.year, jalali.month, jalali.day)
            assertEquals(Triple(year, month, day), back)
            val next =
                java.time.LocalDate
                    .of(year, month, day)
                    .plusDays(1)
            year = next.year
            month = next.monthValue
            day = next.dayOfMonth
        }
    }

    @Test
    fun `detects leap years`() {
        assertTrue(JalaliDate.isLeapYear(1403))
        assertFalse(JalaliDate.isLeapYear(1404))
    }

    @Test
    fun `formats with Persian digits`() {
        assertEquals("۱۴۰۵/۰۹/۱۴", JalaliDate.format(JalaliDate.Date(1405, 9, 14)))
        assertEquals("1405/09/14", JalaliDate.format(JalaliDate.Date(1405, 9, 14), withPersianDigits = false))
    }

    @Test
    fun `month names are Persian`() {
        assertEquals("فروردین", JalaliDate.monthName(1))
        assertEquals("اسفند", JalaliDate.monthName(12))
    }
}
