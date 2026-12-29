package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.FilterSubscriptionEntity
import java.security.MessageDigest

/**
 * Curated default filter-list subscriptions and rule syntax validation helpers.
 *
 * Subscriptions are only fetched when explicitly triggered or enabled by the user
 * (never silently in incognito), keeping PRIVACY_NETWORK_CALLS completely honest.
 */
object FilterSubscriptionsCatalog {
    fun defaults(): List<FilterSubscriptionEntity> =
        listOf(
            FilterSubscriptionEntity(
                name = "EasyList",
                url = "https://easylist.to/easylist/easylist.txt",
                isEnabled = false,
            ),
            FilterSubscriptionEntity(
                name = "EasyPrivacy",
                url = "https://easylist.to/easylist/easyprivacy.txt",
                isEnabled = false,
            ),
            FilterSubscriptionEntity(
                name = "PersianBlocker (فارسی)",
                url = "https://raw.githubusercontent.com/MasterKia/PersianBlocker/main/PersianBlocker.txt",
                isEnabled = false,
            ),
        )

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Validates a single custom EasyList/ABP rule before saving. */
    fun validateCustomRule(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Rule cannot be empty"))
        if (trimmed.length > 512) return Result.failure(IllegalArgumentException("Rule is too long (max 512 chars)"))
        if (trimmed.contains('\n') || trimmed.contains('\r')) {
            return Result.failure(IllegalArgumentException("Rule must be a single line"))
        }
        val cleanRegex = trimmed.removePrefix("@@")
        if (cleanRegex.startsWith("/") && cleanRegex.endsWith("/") && cleanRegex.length > 2) {
            val body = cleanRegex.removePrefix("/").removeSuffix("/")
            runCatching { Regex(body) }.getOrElse {
                return Result.failure(IllegalArgumentException("Invalid regex pattern"))
            }
        }
        return Result.success(trimmed)
    }
}
