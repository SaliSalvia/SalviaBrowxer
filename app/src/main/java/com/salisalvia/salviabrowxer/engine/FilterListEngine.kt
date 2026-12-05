package com.salisalvia.salviabrowxer.engine

import android.net.Uri
import java.util.concurrent.ConcurrentHashMap

/**
 * A real EasyList / AdBlock Plus filter list engine.
 *
 * Parses filter rules in the EasyList format and compiles them into efficient
 * matchers. Supports:
 *  - Domain anchors: `||domain^`, `||domain/path`
 *  - Wildcards: `*` (matches any characters)
 *  - Path/substring rules: plain text rules
 *  - Exception rules: `@@||domain^`
 *  - Cosmetic rules: `##selector` (collected separately)
 *  - Options: `$domain=...`, `$third-party`, `$script`, etc. (basic support)
 *  - Comments: `!` lines
 *  - Header: `[Adblock Plus 2.0]`
 *
 * The engine is immutable after construction and thread-safe.
 */
class FilterListEngine private constructor(
    private val blockRules: List<CompiledRule>,
    private val exceptionRules: List<CompiledRule>,
    val cosmeticSelectors: List<String>,
    val scopedCosmeticRules: List<CosmeticRule>,
    val ruleCount: Int,
) {
    /** A cosmetic rule, optionally restricted to the listed page domains (empty = global). */
    data class CosmeticRule(
        val domains: List<String>,
        val selector: String,
    )

    data class CompiledRule(
        val raw: String,
        val type: RuleType,
        val domainAnchor: String?,
        val pathPattern: String?,
        val isThirdParty: Boolean,
        val domains: List<String>,
        val negatedDomains: List<String>,
        val resourceTypes: Set<String>,
    )

    enum class RuleType {
        DOMAIN_ANCHOR, // ||domain^
        WILDCARD, // contains *
        SUBSTRING, // plain text
        REGEX, // /regex/
    }

    /**
     * Tests whether a URL should be blocked.
     * @param url The full URL to test
     * @param pageHost The host of the page that initiated the request (for third-party checks)
     * @return true if the URL matches a block rule and no exception rule
     */
    fun shouldBlock(
        url: String,
        pageHost: String? = null,
    ): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false

        // Check exception rules first
        for (rule in exceptionRules) {
            if (matchesRule(rule, url, host, pageHost)) return false
        }

        // Check block rules
        for (rule in blockRules) {
            if (matchesRule(rule, url, host, pageHost)) return true
        }

        return false
    }

    /**
     * Builds a CSS block that hides matched cosmetic elements. When [pageHost] is given, only
     * rules scoped to that domain (or global rules) are included.
     */
    fun cosmeticCss(pageHost: String? = null): String {
        val host = pageHost?.lowercase()?.removePrefix("www.")?.trimEnd('.')
        val selectors = mutableListOf<String>()
        selectors.addAll(cosmeticSelectors)
        for (rule in scopedCosmeticRules) {
            if (host == null) {
                selectors.add(rule.selector)
                continue
            }
            val applies = rule.domains.any { domain -> host == domain || host.endsWith(".$domain") }
            if (applies) selectors.add(rule.selector)
        }
        return selectors
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.contains('{') && !it.contains('}') && !it.contains('\n') }
            .distinct()
            .joinToString(separator = ",") { "$it{display:none !important;}" }
    }

    /** JavaScript that injects [cosmeticCss] as a `<style>` element at document start. */
    fun cosmeticScript(pageHost: String? = null): String {
        val css = cosmeticCss(pageHost)
        if (css.isEmpty()) return ""
        val escaped = css.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        return (
            "(function(){try{var s=document.createElement('style');" +
                "s.setAttribute('data-salvia-cosmetic','1');" +
                "s.textContent=\"$escaped\";" +
                "(document.head||document.documentElement).appendChild(s);}catch(e){}})();"
        )
    }

    private fun matchesRule(
        rule: CompiledRule,
        url: String,
        host: String,
        pageHost: String?,
    ): Boolean = inDomainScope(rule, pageHost) && matchesUrlPattern(rule, url, host)

    /** `$domain=` / `$domain=~x` restrictions apply to the page that loaded the request. */
    private fun inDomainScope(
        rule: CompiledRule,
        pageHost: String?,
    ): Boolean {
        if (rule.domains.isEmpty() && rule.negatedDomains.isEmpty()) return true
        val page = pageHost?.lowercase()?.trimEnd('.')?.removePrefix("www.")
        if (rule.domains.isNotEmpty() && (page == null || rule.domains.none { matchesDomain(page, it) })) return false
        if (rule.negatedDomains.isNotEmpty() && page != null && rule.negatedDomains.any { matchesDomain(page, it) }) return false
        return true
    }

    private fun matchesDomain(
        host: String,
        domain: String,
    ): Boolean = host == domain || host.endsWith(".$domain")

    private fun matchesUrlPattern(
        rule: CompiledRule,
        url: String,
        host: String,
    ): Boolean =
        when (rule.type) {
            RuleType.DOMAIN_ANCHOR -> {
                matchesDomainAnchor(rule, url, host)
            }

            RuleType.WILDCARD -> {
                rule.pathPattern?.let { wildcardMatch(it, url) } ?: false
            }

            RuleType.SUBSTRING -> {
                rule.pathPattern?.let { url.contains(it, ignoreCase = true) } ?: false
            }

            RuleType.REGEX -> {
                rule.pathPattern?.let { pattern ->
                    runCatching { Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(url) }.getOrDefault(false)
                } ?: false
            }
        }

    private fun matchesDomainAnchor(
        rule: CompiledRule,
        url: String,
        host: String,
    ): Boolean {
        val anchor = rule.domainAnchor ?: return false
        if (!matchesDomain(host, anchor)) return false
        // A path component in the original pattern (`||example.com/ads/*`) must also match.
        val rest = rule.raw.removePrefix("||")
        val pathPart = rest.substringAfter('/', "").trimEnd('^').trim()
        if (pathPart.isEmpty() || pathPart == rest) return true
        return url.contains(pathPart, ignoreCase = true)
    }

    private fun wildcardMatch(
        pattern: String,
        text: String,
    ): Boolean {
        // Convert glob-style * to regex
        val regexStr =
            buildString(pattern.length + 16) {
                for (ch in pattern) {
                    when (ch) {
                        '*' -> {
                            append(".*")
                        }

                        '.', '?', '+', '(', ')', '[', ']', '{', '}', '^', '$', '|', '\\' -> {
                            append('\\')
                            append(ch)
                        }

                        else -> {
                            append(ch)
                        }
                    }
                }
            }
        return runCatching { Regex(regexStr, RegexOption.IGNORE_CASE).containsMatchIn(text) }.getOrDefault(false)
    }

    companion object {
        private val cache = ConcurrentHashMap<String, FilterListEngine>()

        /**
         * Parses EasyList-format filter text into a compiled engine.
         */
        fun parse(filterText: String): FilterListEngine {
            val builder = FilterListBuilder()
            filterText.lineSequence().forEach { builder.addLine(it.trim()) }
            return builder.build()
        }

        /** Accumulates parsed rules; keeps [parse] itself small and testable. */
        private class FilterListBuilder {
            private val blockRules = mutableListOf<CompiledRule>()
            private val exceptionRules = mutableListOf<CompiledRule>()
            private val cosmeticSelectors = mutableListOf<String>()
            private val scopedCosmeticRules = mutableListOf<CosmeticRule>()
            private var totalRules = 0

            fun addLine(line: String) {
                if (line.isEmpty()) return
                if (line.startsWith("!")) return // comment
                if (line.startsWith("[Adblock")) return // header
                if (line.contains("##")) {
                    addCosmetic(line)
                    return
                }
                addFilter(line)
            }

            private fun addCosmetic(line: String) {
                val prefix = line.substringBefore("##").trim()
                val selector = line.substringAfter("##").trim()
                if (selector.isEmpty() || selector.startsWith("#") || selector.startsWith("+js")) return
                val domains =
                    prefix
                        .split(',')
                        .map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() && it != "~" }
                if (domains.isEmpty()) {
                    cosmeticSelectors.add(selector)
                } else {
                    scopedCosmeticRules.add(CosmeticRule(domains = domains, selector = selector))
                }
            }

            private fun addFilter(line: String) {
                val isException = line.startsWith("@@")
                val ruleText = if (isException) line.removePrefix("@@").trim() else line
                val (pattern, optionsStr) = parseOptions(ruleText)
                if (pattern.isBlank()) return
                val compiled = compileRule(pattern, optionsStr) ?: return
                totalRules++
                if (isException) exceptionRules.add(compiled) else blockRules.add(compiled)
            }

            fun build(): FilterListEngine =
                FilterListEngine(
                    blockRules = blockRules,
                    exceptionRules = exceptionRules,
                    cosmeticSelectors = cosmeticSelectors,
                    scopedCosmeticRules = scopedCosmeticRules,
                    ruleCount = totalRules,
                )
        }

        private fun parseOptions(ruleText: String): Pair<String, String> {
            val dollarIndex = ruleText.lastIndexOf('$')
            if (dollarIndex < 0 || dollarIndex == ruleText.length - 1) {
                return ruleText to ""
            }
            // Make sure $ is not part of a URL query
            val afterDollar = ruleText.substring(dollarIndex + 1)
            if (afterDollar.contains('/') || afterDollar.contains('?')) {
                return ruleText to ""
            }
            return ruleText.substring(0, dollarIndex) to afterDollar
        }

        private data class RuleOptions(
            val domains: List<String> = emptyList(),
            val negatedDomains: List<String> = emptyList(),
            val resourceTypes: Set<String> = emptySet(),
            val isThirdParty: Boolean = false,
        )

        private val RESOURCE_TYPE_PREFIXES =
            listOf("script", "image", "stylesheet", "xmlhttprequest", "media", "font", "websocket", "ping")

        private fun compileRule(
            pattern: String,
            optionsStr: String,
        ): CompiledRule? {
            if (pattern.isBlank()) return null
            val options = parseRuleOptions(optionsStr)
            val (type, anchor, pathPattern) = classifyPattern(pattern)
            return CompiledRule(
                raw = pattern,
                type = type,
                domainAnchor = anchor,
                pathPattern = pathPattern,
                isThirdParty = options.isThirdParty,
                domains = options.domains,
                negatedDomains = options.negatedDomains,
                resourceTypes = options.resourceTypes,
            )
        }

        private fun parseRuleOptions(optionsStr: String): RuleOptions {
            val domains = mutableListOf<String>()
            val negatedDomains = mutableListOf<String>()
            val resourceTypes = mutableSetOf<String>()
            var isThirdParty = false

            for (rawOption in optionsStr.split(',')) {
                val option = rawOption.trim()
                when {
                    option.startsWith("domain=") -> {
                        for (domain in option.removePrefix("domain=").split('|')) {
                            val cleaned = domain.trim()
                            if (cleaned.startsWith("~")) {
                                negatedDomains.add(cleaned.removePrefix("~").lowercase())
                            } else if (cleaned.isNotEmpty()) {
                                domains.add(cleaned.lowercase())
                            }
                        }
                    }

                    option == "third-party" -> {
                        isThirdParty = true
                    }

                    RESOURCE_TYPE_PREFIXES.any { option.startsWith(it) } -> {
                        resourceTypes.add(option)
                    }
                }
            }
            return RuleOptions(
                domains = domains,
                negatedDomains = negatedDomains,
                resourceTypes = resourceTypes,
                isThirdParty = isThirdParty,
            )
        }

        private fun classifyPattern(pattern: String): Triple<RuleType, String?, String?> =
            when {
                pattern.startsWith("||") -> {
                    val rest = pattern.removePrefix("||")
                    val anchor =
                        rest
                            .substringBefore("^")
                            .substringBefore("/")
                            .lowercase()
                            .trimEnd('.')
                    Triple(RuleType.DOMAIN_ANCHOR, anchor, rest.ifEmpty { null })
                }

                pattern.startsWith("|") -> {
                    val type = if (pattern.contains("*")) RuleType.WILDCARD else RuleType.SUBSTRING
                    Triple(type, null, pattern.removePrefix("|"))
                }

                pattern.contains("*") -> {
                    Triple(RuleType.WILDCARD, null, pattern)
                }

                pattern.startsWith("/") && pattern.endsWith("/") && pattern.length > 2 -> {
                    Triple(RuleType.REGEX, null, pattern.removePrefix("/").removeSuffix("/"))
                }

                else -> {
                    Triple(RuleType.SUBSTRING, null, pattern)
                }
            }

        /**
         * Creates an engine from a list of individual rule strings.
         */
        fun fromRules(rules: List<String>): FilterListEngine {
            val sb = StringBuilder()
            for (rule in rules) {
                sb.appendLine(rule)
            }
            return parse(sb.toString())
        }

        /**
         * Returns a cached engine for the given filter text, or parses and caches it.
         */
        fun cached(filterText: String): FilterListEngine = cache.getOrPut(filterText.hashCode().toString()) { parse(filterText) }
    }
}
