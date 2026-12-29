package com.salisalvia.salviabrowxer.engine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Unified locale-aware date and digit formatting backed by [JalaliDate]. */
object LocaleFormatting {
    fun formatDigits(
        text: String,
        usePersianDigits: Boolean,
    ): String = if (usePersianDigits) JalaliDate.toPersianDigits(text) else text

    fun formatNumber(
        value: Number,
        usePersianDigits: Boolean,
    ): String = formatDigits(value.toString(), usePersianDigits)

    fun formatDate(
        epochMillis: Long,
        useJalali: Boolean,
        usePersianDigits: Boolean,
        includeTime: Boolean = false,
    ): String {
        val dateText =
            if (useJalali) {
                val jalali = JalaliDate.fromEpochMillis(epochMillis)
                "${jalali.day} ${JalaliDate.monthName(jalali.month)} ${jalali.year}"
            } else {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
            }
        val full =
            if (includeTime) {
                val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMillis))
                "$dateText · $time"
            } else {
                dateText
            }
        return formatDigits(full, usePersianDigits)
    }
}
