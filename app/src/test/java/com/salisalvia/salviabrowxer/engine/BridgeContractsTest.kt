package com.salisalvia.salviabrowxer.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the dual-name JavaScript bridge shim from ADR 0002.
 *
 * The bridges are registered under both the new and the legacy name, and the injected
 * scripts must resolve either name. A future "cleanup" that drops the legacy name without
 * the migration described in the ADR fails here.
 */
class BridgeContractsTest {

    @Test
    fun `media bridge is registered under the new and the legacy name`() {
        assertEquals(
            listOf(BridgeContracts.MEDIA_BRIDGE, BridgeContracts.MEDIA_BRIDGE_LEGACY),
            BridgeContracts.MEDIA_BRIDGE_NAMES,
        )
        assertEquals("SalviaMediaBridge", BridgeContracts.MEDIA_BRIDGE)
        assertEquals("NavaMediaBridge", BridgeContracts.MEDIA_BRIDGE_LEGACY)
        assertNotEquals(BridgeContracts.MEDIA_BRIDGE, BridgeContracts.MEDIA_BRIDGE_LEGACY)
    }

    @Test
    fun `console bridge is registered under the new and the legacy name`() {
        assertEquals(
            listOf(BridgeContracts.CONSOLE_BRIDGE, BridgeContracts.CONSOLE_BRIDGE_LEGACY),
            BridgeContracts.CONSOLE_BRIDGE_NAMES,
        )
        assertEquals("SalviaConsoleBridge", BridgeContracts.CONSOLE_BRIDGE)
        assertEquals("NavaConsoleBridge", BridgeContracts.CONSOLE_BRIDGE_LEGACY)
        assertNotEquals(BridgeContracts.CONSOLE_BRIDGE, BridgeContracts.CONSOLE_BRIDGE_LEGACY)
    }

    @Test
    fun `resolution expressions read both bridge names`() {
        assertTrue(BridgeContracts.MEDIA_BRIDGE_JS.contains("window.${BridgeContracts.MEDIA_BRIDGE}"))
        assertTrue(BridgeContracts.MEDIA_BRIDGE_JS.contains("window.${BridgeContracts.MEDIA_BRIDGE_LEGACY}"))
        assertTrue(BridgeContracts.CONSOLE_BRIDGE_JS.contains("window.${BridgeContracts.CONSOLE_BRIDGE}"))
        assertTrue(BridgeContracts.CONSOLE_BRIDGE_JS.contains("window.${BridgeContracts.CONSOLE_BRIDGE_LEGACY}"))
    }

    @Test
    fun `the container registers both bridge objects under every name`() {
        val source = readSource(CONTAINER_SOURCE)
        assertTrue(
            "media bridge must be registered for every name",
            source.contains("BridgeContracts.MEDIA_BRIDGE_NAMES.forEach { addJavascriptInterface(mediaBridge, it) }"),
        )
        assertTrue(
            "console bridge must be registered for every name",
            source.contains("BridgeContracts.CONSOLE_BRIDGE_NAMES.forEach { addJavascriptInterface(consoleBridge, it) }"),
        )
        assertFalse(
            "no bridge may be registered under a single hard-coded name",
            HARD_CODED_NAME.containsMatchIn(source),
        )
    }

    @Test
    fun `injected page scripts resolve either bridge name`() {
        val sniffer = readSource(SNIFFER_SOURCE)
        assertTrue(
            "the media hook must read both names",
            sniffer.contains("function mediaBridge() { return window.SalviaMediaBridge || window.NavaMediaBridge; }"),
        )
        assertFalse(
            "the media hook may not call one hard-coded name",
            HARD_CODED_MEDIA_CALL.containsMatchIn(sniffer),
        )

        val viewModel = readSource(VIEW_MODEL_SOURCE)
        assertTrue(
            "the console hook must read both names",
            viewModel.contains("function consoleBridge() { return window.SalviaConsoleBridge || window.NavaConsoleBridge; }"),
        )
        assertFalse(
            "the console hook may not call one hard-coded name",
            HARD_CODED_CONSOLE_CALL.containsMatchIn(viewModel),
        )
    }

    private fun readSource(relativePath: String): String {
        val workingDirectory = System.getProperty("user.dir") ?: "."
        var directory: File? = File(workingDirectory).absoluteFile
        while (directory != null) {
            if (File(directory, "app/src/main").isDirectory) {
                val file = File(directory, relativePath)
                assertTrue("missing source file: ${file.path}", file.isFile)
                return file.readText()
            }
            directory = directory.parentFile
        }
        throw AssertionError("could not locate the repository root from $workingDirectory")
    }

    private companion object {
        const val CONTAINER_SOURCE = "app/src/main/java/com/salisalvia/salviabrowxer/ui/components/WebViewContainer.kt"
        const val SNIFFER_SOURCE = "app/src/main/java/com/salisalvia/salviabrowxer/engine/MediaSnifferEngine.kt"
        const val VIEW_MODEL_SOURCE = "app/src/main/java/com/salisalvia/salviabrowxer/ui/BrowserViewModel.kt"
        val HARD_CODED_NAME = Regex("""addJavascriptInterface\(\s*\w+\s*,\s*"(Salvia|Nava)(Media|Console)Bridge"\s*\)""")
        val HARD_CODED_MEDIA_CALL = Regex("""window\.(Salvia|Nava)MediaBridge\.""")
        val HARD_CODED_CONSOLE_CALL = Regex("""window\.(Salvia|Nava)ConsoleBridge\.""")
    }
}
