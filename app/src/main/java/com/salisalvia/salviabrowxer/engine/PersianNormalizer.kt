package com.salisalvia.salviabrowxer.engine

/**
 * Normalizes Persian/Arabic text for consistent matching in the omnibox, search and history.
 *
 * - Arabic ي/ك → Persian ی/ک
 * - Arabic-Indic and Eastern Arabic-Indic digits → ASCII digits
 * - Zero-width non-joiner (ZWNJ) is kept but surrounding spaces are collapsed
 * - Trimmed and lower-cased with ROOT locale
 */
object PersianNormalizer {
    private val arabicToPersian = mapOf(
        '\u064A' to '\u06CC', // ي -> ی
        '\u0643' to '\u06A9', // ك -> ک
        '\u0626' to '\u06CC',
    )

    private val easternDigits = mapOf(
        '\u06F0' to '0', '\u06F1' to '1', '\u06F2' to '2', '\u06F3' to '3', '\u06F4' to '4',
        '\u06F5' to '5', '\u06F6' to '6', '\u06F7' to '7', '\u06F8' to '8', '\u06F9' to '9',
        '\u0660' to '0', '\u0661' to '1', '\u0662' to '2', '\u0663' to '3', '\u0664' to '4',
        '\u0665' to '5', '\u0666' to '6', '\u0667' to '7', '\u0668' to '8', '\u0669' to '9',
    )

    fun normalize(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(arabicToPersian[ch] ?: easternDigits[ch] ?: ch)
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)
    }

    fun containsNormalized(haystack: String?, needle: String?): Boolean {
        val n = normalize(needle)
        if (n.isEmpty()) return true
        return normalize(haystack).contains(n)
    }
}