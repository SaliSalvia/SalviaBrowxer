package com.salisalvia.salviabrowxer.engine

import java.util.Locale

/**
 * Cookie-consent banner handling (Wave 3).
 *
 * Two independent mechanisms, both opt-in in settings:
 *  1. [rejectScript] clicks a "reject / only necessary" control on known consent-management
 *     platforms (OneTrust, Cookiebot, Quantcast, Usercentrics, Didomi, Osano, ...) and falls
 *     back to text matching (English and Persian) inside visible banners.
 *  2. [hideBannerCss] hides residual banner containers so the page is usable even when the
 *     platform's script refuses to run.
 *
 * The script is defensive: every step is wrapped in try/catch, it never throws into the page,
 * and it only clicks elements that are visible and enabled. It never accepts all cookies.
 */
object CookieBannerEngine {
    /** Buttons/links that reject or restrict consent, keyed by common CMP markup. */
    val rejectButtonSelectors: List<String> =
        listOf(
            "#onetrust-reject-all-handler",
            ".onetrust-close-btn-handler.ot-close-icon",
            "#CybotCookiebotDialogBodyButtonDecline",
            "#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll",
            "button[data-testid=\"uc-reject-all-button\"]",
            "button[data-testid=\"reject-all-button\"]",
            ".qc-cmp2-summary-buttons button[mode=\"secondary\"]",
            "#didomi-notice-disagree-button",
            "button.osano-cm-denyAll",
            "#truste-consent-required",
            "button[aria-label=\"Reject all\"]",
            "button[aria-label=\"Decline\"]",
        )

    /** Containers that usually hold the banner/overlay itself. */
    val bannerSelectors: List<String> =
        listOf(
            "#onetrust-banner-sdk",
            "#onetrust-consent-sdk",
            "#CybotCookiebotDialog",
            "#cookie-banner",
            "#cookieConsent",
            "#gdpr-banner",
            "#didomi-host",
            ".qc-cmp2-container",
            ".osano-cm-window",
            "[id^=\"sp_message_container\"]",
            ".cc-window",
            ".cookie-consent-banner",
            "[class*=\"cookie-banner\"]",
        )

    private val REJECT_TEXTS =
        listOf(
            "reject all",
            "reject",
            "decline all",
            "decline",
            "refuse",
            "only necessary",
            "only essential",
            "necessary only",
            "essential only",
            "continue without accepting",
            "disagree",
            "رد کردن",
            "رد همه",
            "انصراف",
            "فقط ضروری",
            "فقط موارد ضروری",
            "بدون پذیرش",
            "عدم پذیرش",
            "می‌خواهم رد کنم",
        )

    private val ACCEPT_TEXTS =
        listOf(
            "accept all",
            "allow all",
            "i agree",
            "agree",
            "accept",
            "قبول همه",
            "پذیرش همه",
            "موافقم",
            "می‌پذیرم",
        )

    /** True when [text] looks like a reject/only-necessary consent control label. */
    fun matchesRejectText(text: String): Boolean = matchesAny(text, REJECT_TEXTS)

    /** True when [text] looks like an accept-all consent control label. */
    fun matchesAcceptText(text: String): Boolean = matchesAny(text, ACCEPT_TEXTS)

    private fun matchesAny(
        text: String,
        candidates: List<String>,
    ): Boolean {
        val normalized = text.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return false
        return candidates.any { normalized.contains(it) }
    }

    /**
     * JavaScript that rejects consent and hides leftovers. Runs idempotently, retries a few
     * times for late-loaded CMPs and marks the document so it only runs once per page.
     */
    fun rejectScript(): String =
        buildString {
            append("(function(){")
            append("try{")
            append("if(window.__salviaCookieHandled){return;}window.__salviaCookieHandled=true;")
            append("var rejectSelectors=").append(jsStringArray(rejectButtonSelectors)).append(";")
            append("var bannerSelectors=").append(jsStringArray(bannerSelectors)).append(";")
            append("var rejectTexts=").append(jsStringArray(REJECT_TEXTS)).append(";")
            append("var acceptTexts=").append(jsStringArray(ACCEPT_TEXTS)).append(";")
            append("function visible(el){if(!el||!el.getBoundingClientRect){return false;}")
            append("var r=el.getBoundingClientRect();var s=window.getComputedStyle(el);")
            append("return r.width>0&&r.height>0&&s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}")
            append("function label(el){return ((el.innerText||el.textContent||el.getAttribute('aria-label')||'')+'').toLowerCase();}")
            append(
                "function looksReject(t){for(var i=0;i<rejectTexts.length;i++){if(t.indexOf(rejectTexts[i])!==-1){return true;}}return false;}",
            )
            append(
                "function looksAccept(t){for(var i=0;i<acceptTexts.length;i++){if(t.indexOf(acceptTexts[i])!==-1){return true;}}return false;}",
            )
            append("function clickReject(){var clicked=false;")
            append(
                "for(var i=0;i<rejectSelectors.length;i++){var el=null;try{el=document.querySelector(rejectSelectors[i]);}catch(e){el=null;}",
            )
            append("if(el&&visible(el)&&!el.disabled){try{el.click();clicked=true;}catch(e){}}}")
            append("if(!clicked){var nodes=document.querySelectorAll('button,a,[role=\"button\"],input[type=\"button\"]');")
            append("for(var j=0;j<nodes.length;j++){var n=nodes[j];if(!visible(n)||n.disabled){continue;}")
            append("var t=label(n);if(!t||looksAccept(t)||!looksReject(t)){continue;}")
            append("try{n.click();clicked=true;}catch(e){}break;}}")
            append("return clicked;}")
            append("function hideBanners(){for(var i=0;i<bannerSelectors.length;i++){var el=null;")
            append("try{el=document.querySelector(bannerSelectors[i]);}catch(e){el=null;}")
            append("if(el){try{el.style.setProperty('display','none','important');el.setAttribute('aria-hidden','true');}catch(e){}}}}")
            append("function run(){try{if(clickReject()){hideBanners();}}catch(e){}}")
            append("run();var attempts=0;var timer=setInterval(function(){attempts++;run();")
            append("if(attempts>=6){clearInterval(timer);}},700);")
            append("}catch(e){}})();")
        }

    /** CSS that hides known consent banners, for cosmetic filtering at document start. */
    fun hideBannerCss(): String = bannerSelectors.joinToString(separator = ",\n") { "$it{display:none !important;}" } + "\n"

    /** JavaScript that reports whether a consent banner is present (for the site-info panel). */
    fun detectionScript(): String =
        buildString {
            append("(function(){try{var selectors=").append(jsStringArray(bannerSelectors)).append(";")
            append("for(var i=0;i<selectors.length;i++){var el=null;try{el=document.querySelector(selectors[i]);}catch(e){el=null;}")
            append("if(el){var r=el.getBoundingClientRect();if(r.width>0&&r.height>0){return true;}}}")
            append("return false;}catch(e){return false;}})();")
        }

    private fun jsStringArray(values: List<String>): String =
        values.joinToString(prefix = "[", postfix = "]") { value ->
            "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        }
}
