package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.ui.i18n.stringsFor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncognitoPolicyTest {
    @Test
    fun `private tabs open only when the WebView can isolate a profile`() {
        assertTrue(IncognitoPolicy.canOpenPrivateTab(isolationSupported = true))
        assertFalse(IncognitoPolicy.canOpenPrivateTab(isolationSupported = false))
    }

    @Test
    fun `private pages never load in the shared normal profile`() {
        assertTrue(
            IncognitoPolicy.mustBlockPrivateLoad(isIncognito = true, isolationSupported = false),
        )
        assertFalse(
            IncognitoPolicy.mustBlockPrivateLoad(isIncognito = true, isolationSupported = true),
        )
        assertFalse(
            IncognitoPolicy.mustBlockPrivateLoad(isIncognito = false, isolationSupported = false),
        )
    }

    @Test
    fun `the blocked notice explains the cause in both languages`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val fa = stringsFor(AppLanguage.PERSIAN)
        listOf(
            en.incognitoUnavailableTitle,
            en.incognitoUnavailableMessage,
            en.incognitoUnavailableDismiss,
            fa.incognitoUnavailableTitle,
            fa.incognitoUnavailableMessage,
            fa.incognitoUnavailableDismiss,
        ).forEach { assertTrue("notice text must not be blank", it.isNotBlank()) }

        assertTrue(en.incognitoUnavailableMessage.contains("WebView"))
        assertTrue(en.incognitoUnavailableMessage.contains("cookies"))
        assertTrue(en.incognitoUnavailableMessage.contains("not affected"))
        assertTrue(fa.incognitoUnavailableMessage.contains("WebView"))
        assertTrue(fa.incognitoUnavailableMessage.contains("کوکی"))
    }
}
