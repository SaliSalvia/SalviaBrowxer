package com.salisalvia.salviabrowxer.ui

import android.net.Uri
import android.webkit.ValueCallback
import com.salisalvia.salviabrowxer.ui.components.PageContextTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebViewUiCallbackBridgeTest {
    private fun handlers(calls: MutableList<String>): WebViewUiHandlers =
        WebViewUiHandlers(
            onShowFileChooser = { calls += "file" },
            onSslWarning = { _, _ -> calls += "ssl" },
            onRequestHttpAuth = { calls += "http" },
            onRequestJsDialog = { calls += "js" },
            onRequestWebPermission = { _, _ -> calls += "web" },
            onRequestGeolocation = { _, _, _ -> calls += "geo" },
            onCancelWebPermission = { calls += "cancelWeb" },
            onCancelGeolocation = { calls += "cancelGeo" },
            onEnterFullscreen = { _, _ -> calls += "fullscreen" },
            onExitFullscreen = { calls += "exitFullscreen" },
            onExternalIntent = { _, _ -> calls += "external" },
            onPageContextMenu = { calls += "context" },
            onOpenPopup = { _, _, _ ->
                calls += "popup"
                true
            },
        )

    @Test
    fun `cached webview reaches the newest composition handlers`() {
        val bridge = WebViewUiCallbackBridge()
        val oldCalls = mutableListOf<String>()
        val newCalls = mutableListOf<String>()
        bridge.update(handlers(oldCalls))

        bridge.update(handlers(newCalls))
        bridge.onShowFileChooser(ValueCallback<Array<Uri>> {})
        bridge.onCancelGeolocation()
        bridge.onPageContextMenu(PageContextTarget(linkUrl = "https://example.com", imageUrl = null))

        assertEquals(listOf("file", "cancelGeo", "context"), newCalls)
        assertEquals(emptyList<String>(), oldCalls)
    }

    @Test
    fun `cleared bridge fails closed for the disposed composition`() {
        val bridge = WebViewUiCallbackBridge()
        bridge.update(handlers(mutableListOf()))
        bridge.clear()

        var fileResult: Array<Uri>? = null
        var hasResult = false
        bridge.onShowFileChooser(
            ValueCallback { value ->
                fileResult = value
                hasResult = true
            },
        )
        bridge.onCancelGeolocation()

        assertEquals(true, hasResult)
        assertNull(fileResult)
    }
}
