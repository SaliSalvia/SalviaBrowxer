package com.salisalvia.salviabrowxer.engine

import java.net.URI

/**
 * Allow-list of platform authentication headers harvested from the page's own WebView
 * traffic, mirroring the reference engine's request-header harvester.
 *
 * Differences from the reference engine are deliberate safety properties:
 * - only three known platforms are recognised, by exact host suffix;
 * - each platform only accepts its own named headers, never Cookie or arbitrary auth;
 * - values must match a strict shape (numeric app ids, token characters, or X's public
 *   guest bearer prefix), so session secrets cannot travel through this channel;
 * - replay is scoped to the exact same canonical origin (see MediaRequestHeaderPolicy).
 */
object PlatformAuthHeaderPolicy {
    private const val MAX_VALUE_LENGTH = 2048
    private const val CONTROL_CHAR_LIMIT = 0x20
    private const val DELETE_CODE = 0x7f

    private val instagramHeaders = setOf("x-ig-app-id", "x-asbd-id", "x-csrftoken")
    private val xHeaders = setOf("authorization", "x-csrf-token", "x-guest-token")
    private val fc2Headers = setOf("x-fc2-video-access-token")

    /** Every header this policy can capture; stripped on cross-origin redirects. */
    val allHeaderNames: Set<String> = instagramHeaders + xHeaders + fc2Headers

    private val numericPattern = Regex("^[0-9]{1,24}$")
    private val tokenPattern = Regex("^[A-Za-z0-9._~+/=%:-]{8,2048}$")
    private val guestBearerPattern = Regex("^Bearer AAAA[A-Za-z0-9+/=_.-]{12,2048}$")

    fun platformForHost(host: String): String? {
        val normalized = host.trim().lowercase().trimEnd('.')
        return when {
            normalized.isEmpty() -> null
            isDomainOrSubdomain(normalized, "instagram.com") -> "instagram"
            isDomainOrSubdomain(normalized, "x.com") || isDomainOrSubdomain(normalized, "twitter.com") -> "x"
            isDomainOrSubdomain(normalized, "fc2.com") -> "fc2"
            else -> null
        }
    }

    private fun isDomainOrSubdomain(
        host: String,
        domain: String,
    ): Boolean = host == domain || host.endsWith(".$domain")

    fun allowedHeaderNamesForOrigin(origin: String?): Set<String> =
        when (platformForHost(hostOfOrigin(origin).orEmpty())) {
            "instagram" -> instagramHeaders
            "x" -> xHeaders
            "fc2" -> fc2Headers
            else -> emptySet()
        }

    /** Returns only the platform headers that are valid for [origin]. */
    fun sanitize(
        origin: String?,
        headers: Map<String, String>,
    ): Map<String, String> {
        val allowed = allowedHeaderNamesForOrigin(origin)
        return if (allowed.isEmpty()) {
            emptyMap()
        } else {
            buildMap {
                headers.forEach { (name, value) ->
                    val normalizedName = name.trim().lowercase()
                    if (normalizedName !in allowed) return@forEach
                    val normalizedValue = value.trim()
                    if (normalizedValue.isEmpty() || normalizedValue.length > MAX_VALUE_LENGTH) return@forEach
                    if (normalizedValue.any { it.code < CONTROL_CHAR_LIMIT || it.code == DELETE_CODE }) return@forEach
                    if (isValidValue(normalizedName, normalizedValue)) put(normalizedName, normalizedValue)
                }
            }
        }
    }

    private fun isValidValue(
        name: String,
        value: String,
    ): Boolean =
        when (name) {
            "x-ig-app-id", "x-asbd-id" -> numericPattern.matches(value)

            // Only the public guest bearer is replayed; user session tokens are never captured.
            "authorization" -> value.startsWith("Bearer AAAA") && guestBearerPattern.matches(value)

            else -> tokenPattern.matches(value)
        }

    private fun hostOfOrigin(origin: String?): String? =
        origin
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { URI(it).host?.lowercase() }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
}
