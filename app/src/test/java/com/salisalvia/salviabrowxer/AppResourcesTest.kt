package com.salisalvia.salviabrowxer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Smoke test for the resources that ship in the APK.
 *
 * This replaces the generated example test: it asserts the product identity and the
 * omnibox copy that users actually see, so a broken resource rename fails here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppResourcesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `app name is the shipped product name`() {
        assertEquals("SalviaBrowxer", context.getString(R.string.app_name))
    }

    @Test
    fun `omnibox placeholder asks for a search or an address`() {
        val placeholder = context.getString(R.string.omnibox_placeholder)
        assertTrue("placeholder must not be blank", placeholder.isNotBlank())
        assertTrue(
            "placeholder should mention search, was: $placeholder",
            placeholder.contains("search", ignoreCase = true),
        )
    }
}
