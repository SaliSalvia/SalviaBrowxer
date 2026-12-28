package com.salisalvia.salviabrowxer.engine

/**
 * Pure gate for every media-sniffing path (script injection, network probes, deep rescan,
 * hooked-URL promotion and request-header capture).
 *
 * PRIVACY_NETWORK_CALLS.md risk #1: sniffing used to be always-on with no toggle and also
 * ran in incognito. The rule since this policy exists:
 * - the user's setting is authoritative in normal tabs;
 * - incognito is NEVER allowed to sniff, regardless of the setting.
 */
internal object MediaDetectionPolicy {
    fun shouldDetect(
        settingEnabled: Boolean,
        isIncognito: Boolean,
    ): Boolean = settingEnabled && !isIncognito
}
