package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PRIVACY_NETWORK_CALLS.md risk #1: the media sniffer must be user-switchable in normal
 * tabs and hard-off in incognito, whatever the setting says.
 */
class MediaDetectionPolicyTest {
    @Test
    fun `detection follows the user setting in normal tabs`() {
        assertTrue(MediaDetectionPolicy.shouldDetect(settingEnabled = true, isIncognito = false))
        assertFalse(MediaDetectionPolicy.shouldDetect(settingEnabled = false, isIncognito = false))
    }

    @Test
    fun `incognito never sniffs regardless of the setting`() {
        assertFalse(MediaDetectionPolicy.shouldDetect(settingEnabled = true, isIncognito = true))
        assertFalse(MediaDetectionPolicy.shouldDetect(settingEnabled = false, isIncognito = true))
    }
}
