package com.salisalvia.salviabrowxer.engine

/**
 * Names of the JavaScript bridges that the app injects into every page (ADR 0002).
 *
 * The bridges used to be called `NavaMediaBridge` and `NavaConsoleBridge`. Renaming them in
 * one step would break injected scripts and pages that were loaded before the rename, so both
 * names are now registered for the *same* object: [MEDIA_BRIDGE] (new) and
 * [MEDIA_BRIDGE_LEGACY] (old), and the same for the console bridge.
 *
 * The injected scripts must resolve either name and never assume only the new one. Storage
 * keys (`nava_browser_prefs`, `salvia_browser_db`, `site_permission_store_v1`) are *not* part
 * of this shim and stay unchanged.
 *
 * The legacy names can only be dropped in a later PR, once two stable releases shipped with
 * this shim and a migration test covers the removal.
 */
object BridgeContracts {
    /** New media bridge name exposed to page scripts. */
    const val MEDIA_BRIDGE = "SalviaMediaBridge"

    /** Old media bridge name kept for pages and injected scripts written before the rename. */
    const val MEDIA_BRIDGE_LEGACY = "NavaMediaBridge"

    /** New console bridge name exposed to page scripts. */
    const val CONSOLE_BRIDGE = "SalviaConsoleBridge"

    /** Old console bridge name kept for pages and injected scripts written before the rename. */
    const val CONSOLE_BRIDGE_LEGACY = "NavaConsoleBridge"

    /** Every name the media bridge object is registered under, new name first. */
    val MEDIA_BRIDGE_NAMES = listOf(MEDIA_BRIDGE, MEDIA_BRIDGE_LEGACY)

    /** Every name the console bridge object is registered under, new name first. */
    val CONSOLE_BRIDGE_NAMES = listOf(CONSOLE_BRIDGE, CONSOLE_BRIDGE_LEGACY)

    /** JavaScript expression that resolves the media bridge under either name. */
    const val MEDIA_BRIDGE_JS = "window.SalviaMediaBridge || window.NavaMediaBridge"

    /** JavaScript expression that resolves the console bridge under either name. */
    const val CONSOLE_BRIDGE_JS = "window.SalviaConsoleBridge || window.NavaConsoleBridge"
}
