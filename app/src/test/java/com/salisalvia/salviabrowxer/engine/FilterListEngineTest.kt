package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FilterListEngineTest {
    @Test
    fun `parses domain anchor rules`() {
        val engine =
            FilterListEngine.parse(
                """
                [Adblock Plus 2.0]
                ||ads.example.com^
                ||tracker.example.net^
                """.trimIndent(),
            )
        assertTrue(engine.shouldBlock("https://ads.example.com/banner.js", "page.com"))
        assertTrue(engine.shouldBlock("https://sub.tracker.example.net/pixel.gif", "page.com"))
        assertFalse(engine.shouldBlock("https://safe.example.com/page", "page.com"))
    }

    @Test
    fun `exception rules override block rules`() {
        val engine =
            FilterListEngine.parse(
                """
                ||ads.example.com^
                @@||ads.example.com/allowed.js
                """.trimIndent(),
            )
        assertTrue(engine.shouldBlock("https://ads.example.com/banner.js", "page.com"))
        assertFalse(engine.shouldBlock("https://ads.example.com/allowed.js", "page.com"))
    }

    @Test
    fun `wildcard rules match`() {
        val engine =
            FilterListEngine.parse(
                """
                *://*.ads-cdn.example/*banner*
                """.trimIndent(),
            )
        assertTrue(engine.shouldBlock("https://static.ads-cdn.example/v2/top-banner.js", "page.com"))
        assertFalse(engine.shouldBlock("https://static.ads-cdn.example/v2/player.js", "page.com"))
    }

    @Test
    fun `cosmetic selectors are collected`() {
        val engine =
            FilterListEngine.parse(
                """
                ##.ad-banner
                ##div[id^="google_ads"]
                """.trimIndent(),
            )
        assertTrue(engine.cosmeticSelectors.contains(".ad-banner"))
    }

    @Test
    fun `comments and headers are skipped`() {
        val engine =
            FilterListEngine.parse(
                """
                ! This is a comment
                [Adblock Plus 2.0]
                ||blocked.com^
                """.trimIndent(),
            )
        assertTrue(engine.shouldBlock("https://blocked.com/ad.js", "page.com"))
        assertFalse(engine.shouldBlock("https://safe.com/page", "page.com"))
    }

    @Test
    fun `domain-restricted rules only apply to specified domains`() {
        val engine =
            FilterListEngine.parse(
                """
                ||ad.com^${'$'}domain=example.com
                """.trimIndent(),
            )
        assertTrue(engine.shouldBlock("https://ad.com/banner.js", "example.com"))
        assertFalse(engine.shouldBlock("https://ad.com/banner.js", "other.com"))
    }

    @Test
    fun `cosmetic css is generated for global selectors`() {
        val engine = FilterListEngine.parse("##.ad-banner\n##.sponsored")
        val css = engine.cosmeticCss()
        assertTrue(css.contains(".ad-banner{display:none !important;}"))
        assertTrue(css.contains(".sponsored{display:none !important;}"))
    }

    @Test
    fun `domain-scoped cosmetic rules only apply on their domain`() {
        val engine = FilterListEngine.parse("example.com##.promo\n##.global-ad")
        val onExample = engine.cosmeticCss("www.example.com")
        val onOther = engine.cosmeticCss("other.com")
        assertTrue(onExample.contains(".promo"))
        assertTrue(onExample.contains(".global-ad"))
        assertFalse(onOther.contains(".promo"))
        assertTrue(onOther.contains(".global-ad"))
    }

    @Test
    fun `cosmetic script injects a style element and escapes the css`() {
        val engine = FilterListEngine.parse("##.ad-banner")
        val script = engine.cosmeticScript("page.com")
        assertTrue(script.startsWith("(function(){try{"))
        assertTrue(script.contains("createElement('style')"))
        assertTrue(script.contains(".ad-banner"))
        assertTrue(script.endsWith("})();"))
        assertTrue(FilterListEngine.parse("! nothing").cosmeticScript() == "")
    }

    @Test
    fun `scriptlet rules are not treated as cosmetic selectors`() {
        val engine = FilterListEngine.parse("example.com##+js(set-constant, foo, bar)")
        assertFalse(engine.cosmeticSelectors.any { it.startsWith("+js") })
    }

    @Test
    fun `fromRules helper works`() {
        val engine = FilterListEngine.fromRules(listOf("||evil.com^", "||bad.net^"))
        assertTrue(engine.shouldBlock("https://evil.com/x", "page.com"))
        assertTrue(engine.shouldBlock("https://bad.net/y", "page.com"))
        assertFalse(engine.shouldBlock("https://good.com/z", "page.com"))
    }
}
