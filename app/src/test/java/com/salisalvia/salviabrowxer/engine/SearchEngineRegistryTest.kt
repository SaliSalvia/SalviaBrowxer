package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineRegistryTest {
    @Test
    fun `expands a query into a search url`() {
        val google = SearchEngineRegistry.byId("google")!!
        assertEquals(
            "https://www.google.com/search?q=android+browser",
            SearchEngineRegistry.expand(google, "android browser"),
        )
    }

    @Test
    fun `supports the legacy percent-s placeholder`() {
        val legacy = SearchEngineRegistry.builtIns.first().copy(template = "https://example.com/s?q=%s")
        assertEquals(
            "https://example.com/s?q=kotlin",
            SearchEngineRegistry.expand(legacy, "kotlin"),
        )
    }

    @Test
    fun `encodes non-ascii and special characters`() {
        val engine = SearchEngineRegistry.byId("google")!!
        val url = SearchEngineRegistry.expand(engine, "مرورگر & وب")
        assertTrue(url.startsWith("https://www.google.com/search?q="))
        assertFalse(url.contains(" "))
        assertFalse(url.contains("&"))
    }

    @Test
    fun `blank query expands to an empty string`() {
        assertEquals("", SearchEngineRegistry.expand(SearchEngineRegistry.byId("google")!!, "   "))
    }

    @Test
    fun `resolves a keyword shortcut`() {
        val resolved = SearchEngineRegistry.resolveShortcut("ddg privacy browser")
        assertNotNull(resolved)
        assertEquals("duckduckgo", resolved!!.engine.id)
        assertEquals("privacy browser", resolved.query)
    }

    @Test
    fun `supports bang-prefixed shortcuts`() {
        val resolved = SearchEngineRegistry.resolveShortcut("!g kotlin coroutines")
        assertEquals("google", resolved!!.engine.id)
        assertEquals("kotlin coroutines", resolved.query)
    }

    @Test
    fun `does not treat ordinary searches as shortcuts`() {
        assertNull(SearchEngineRegistry.resolveShortcut("android browser"))
        assertNull(SearchEngineRegistry.resolveShortcut("g"))
        assertNull(SearchEngineRegistry.resolveShortcut("g   "))
    }

    @Test
    fun `builds a valid custom engine`() {
        val custom = SearchEngineRegistry.customEngine("My Search", "https://search.example.com/?q={query}", "ms")
        assertNotNull(custom)
        assertEquals("My Search", custom!!.name)
        assertEquals("ms", custom.keyword)
        assertFalse(custom.isBuiltIn)
    }

    @Test
    fun `rejects custom engines without a placeholder or http scheme`() {
        assertNull(SearchEngineRegistry.customEngine("Broken", "https://example.com/search", ""))
        assertNull(SearchEngineRegistry.customEngine("Broken", "javascript:alert(1)?q={query}", ""))
        assertNull(SearchEngineRegistry.customEngine("Broken", "example.com/?q={query}", ""))
    }

    @Test
    fun `detects template input`() {
        assertTrue(SearchEngineRegistry.looksLikeTemplate("https://example.com/search?q=%s"))
        assertFalse(SearchEngineRegistry.looksLikeTemplate("https://example.com/search"))
        assertFalse(SearchEngineRegistry.looksLikeTemplate("cats"))
    }
}
