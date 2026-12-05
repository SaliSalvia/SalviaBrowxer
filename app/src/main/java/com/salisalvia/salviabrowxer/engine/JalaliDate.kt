package com.salisalvia.salviabrowxer.engine

/**
 * Gregorian ⇄ Jalali (Solar Hijri) date conversion (Wave 9).
 *
 * Implements the arithmetic 33-year-cycle algorithm used by jalaali-js (Borkowski), which is
 * accurate for the years 1178–3177 Jalali. Pure Kotlin, no java.time, so it works on API 24.
 */
object JalaliDate {
    data class Date(
        val year: Int,
        val month: Int,
        val day: Int,
    ) {
        override fun toString(): String = "%04d/%02d/%02d".format(year, month, day)
    }

    /** Gregorian date of [timeMillis] in [timeZone], converted to Jalali. */
    fun fromEpochMillis(
        timeMillis: Long,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault(),
    ): Date {
        val calendar = java.util.Calendar.getInstance(timeZone)
        calendar.timeInMillis = timeMillis
        return fromGregorian(
            calendar.get(java.util.Calendar.YEAR),
            calendar.get(java.util.Calendar.MONTH) + 1,
            calendar.get(java.util.Calendar.DAY_OF_MONTH),
        )
    }

    fun fromGregorian(
        year: Int,
        month: Int,
        day: Int,
    ): Date {
        val jdn = gregorianToDayNumber(year, month, day)
        val gregorianYear = dayNumberToGregorian(jdn).first
        var jalaliYear = gregorianYear - 621
        val calendar = jalaliCalendar(jalaliYear)
        val firstDayOfYear = gregorianToDayNumber(gregorianYear, 3, calendar.march)
        var offset = jdn - firstDayOfYear
        if (offset >= 0) {
            if (offset <= 185) {
                return Date(jalaliYear, 1 + offset / 31, offset % 31 + 1)
            }
            offset -= 186
        } else {
            // Before 1 Farvardin: fall back to the previous Jalali year. A leap previous year
            // has one extra day at its end, which shifts the post-Shahrivar remainder by one.
            jalaliYear -= 1
            offset += 179
            if (isLeapYear(jalaliYear)) offset += 1
        }
        return Date(jalaliYear, 7 + offset / 30, offset % 30 + 1)
    }

    /** Converts a Jalali date to `Triple(gregorianYear, gregorianMonth, gregorianDay)`. */
    fun toGregorian(
        year: Int,
        month: Int,
        day: Int,
    ): Triple<Int, Int, Int> {
        require(month in 1..12) { "Jalali month must be 1..12, was $month" }
        require(day in 1..31) { "Jalali day must be 1..31, was $day" }
        val jdn = jalaliToDayNumber(year, month, day)
        return dayNumberToGregorian(jdn)
    }

    fun isLeapYear(year: Int): Boolean = jalaliCalendar(year).isLeap

    fun monthName(month: Int): String = MONTH_NAMES_FA[(month - 1).coerceIn(0, 11)]

    /** Formats as `1405/09/14`, optionally with Persian digits. */
    fun format(
        date: Date,
        withPersianDigits: Boolean = true,
    ): String {
        val text = "%04d/%02d/%02d".format(date.year, date.month, date.day)
        return if (withPersianDigits) toPersianDigits(text) else text
    }

    fun toPersianDigits(value: String): String =
        buildString(value.length) {
            for (ch in value) {
                append(if (ch in '0'..'9') PERSIAN_DIGITS[ch - '0'] else ch)
            }
        }

    // --- Internals ---------------------------------------------------------

    private data class JalaliCalendar(
        val isLeap: Boolean,
        val gregorianYear: Int,
        val march: Int,
    )

    private val BREAKS =
        intArrayOf(
            -61,
            9,
            38,
            199,
            426,
            686,
            756,
            818,
            1111,
            1181,
            1210,
            1635,
            2060,
            2097,
            2192,
            2262,
            2324,
            2394,
            2456,
            3178,
        )

    private fun jalaliCalendar(year: Int): JalaliCalendar {
        val gy = year + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        require(year >= BREAKS[0] && year < BREAKS[BREAKS.size - 1]) { "Jalali year $year outside supported range" }

        for (i in 1 until BREAKS.size) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (year < jm) break
            leapJ += jump / 33 * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = year - jp
        leapJ += n / 33 * 8 + (n % 33 + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1

        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG

        if (jump - n < 6) n = n - jump + (jump + 4) / 33 * 33
        var leap = ((n + 1) % 33 - 1) % 4
        if (leap == -1) leap = 4
        return JalaliCalendar(isLeap = leap == 0, gregorianYear = gy, march = march)
    }

    private fun gregorianToDayNumber(
        year: Int,
        month: Int,
        day: Int,
    ): Int =
        1461 * (year + 4800 + (month - 14) / 12) / 4 +
            367 * (month - 2 - 12 * ((month - 14) / 12)) / 12 -
            3 * ((year + 4900 + (month - 14) / 12) / 100) / 4 + day - 32075

    private fun dayNumberToGregorian(jdn: Int): Triple<Int, Int, Int> {
        var j = 4 * jdn + 139361631
        j += ((4 * jdn + 183187720) / 146097 * 3) / 4 * 4 - 3908
        val i = (j % 1461) / 4 * 5 + 308
        val day = (i % 153) / 5 + 1
        val month = (i / 153) % 12 + 1
        val year = j / 1461 - 100100 + (8 - month) / 6
        return Triple(year, month, day)
    }

    private fun jalaliToDayNumber(
        year: Int,
        month: Int,
        day: Int,
    ): Int {
        val calendar = jalaliCalendar(year)
        return gregorianToDayNumber(calendar.gregorianYear, 3, calendar.march) +
            (month - 1) * 31 - month / 7 * (month - 7) + day - 1
    }

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    private val MONTH_NAMES_FA =
        listOf(
            "فروردین",
            "اردیبهشت",
            "خرداد",
            "تیر",
            "مرداد",
            "شهریور",
            "مهر",
            "آبان",
            "آذر",
            "دی",
            "بهمن",
            "اسفند",
        )
}
