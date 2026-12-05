package com.salisalvia.salviabrowxer.engine

/**
 * Parses the ==UserScript== metadata block from a .user.js file (Wave 7).
 */
data class UserScriptMetadata(
    val name: String = "",
    val namespace: String = "",
    val version: String = "1.0",
    val description: String = "",
    val author: String = "",
    val match: List<String> = emptyList(),
    val exclude: List<String> = emptyList(),
    val include: List<String> = emptyList(),
    val runAt: String = "document_end", // document_start, document_end, document_idle
    val grant: List<String> = emptyList(),
    val updateUrl: String = "",
    val downloadUrl: String = "",
    val icon: String = "",
)

object UserScriptMetadataParser {
    private val METADATA_REGEX =
        Regex(
            """//\s*==UserScript==\s*\n(.*?)\n//\s*==/UserScript==""",
            RegexOption.DOT_MATCHES_ALL,
        )

    private val TAG_REGEX = Regex("""//\s*@(\S+)\s*(.*)""")

    fun parse(script: String): UserScriptMetadata {
        val block = METADATA_REGEX.find(script)?.groupValues?.get(1) ?: return UserScriptMetadata()
        val tags = mutableMapOf<String, MutableList<String>>()
        for (line in block.lines()) {
            val match = TAG_REGEX.find(line.trim()) ?: continue
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            tags.getOrPut(key) { mutableListOf() }.add(value)
        }
        return UserScriptMetadata(
            name = tags["name"]?.firstOrNull().orEmpty(),
            namespace = tags["namespace"]?.firstOrNull().orEmpty(),
            version = tags["version"]?.firstOrNull() ?: "1.0",
            description = tags["description"]?.firstOrNull().orEmpty(),
            author = tags["author"]?.firstOrNull().orEmpty(),
            match = tags["match"] ?: emptyList(),
            exclude = tags["exclude"] ?: emptyList(),
            include = tags["include"] ?: emptyList(),
            runAt = tags["run-at"]?.firstOrNull() ?: "document_end",
            grant = tags["grant"] ?: emptyList(),
            updateUrl = tags["updateurl"]?.firstOrNull() ?: tags["update-url"]?.firstOrNull().orEmpty(),
            downloadUrl = tags["downloadurl"]?.firstOrNull() ?: tags["download-url"]?.firstOrNull().orEmpty(),
            icon = tags["icon"]?.firstOrNull().orEmpty(),
        )
    }

    fun extractCode(script: String): String {
        val match = METADATA_REGEX.find(script) ?: return script
        return script.substring(match.range.last + 1).trim()
    }

    fun matchesUrl(
        metadata: UserScriptMetadata,
        url: String,
    ): Boolean {
        val patterns = metadata.match + metadata.include
        if (patterns.isEmpty()) return true
        return patterns.any { pattern ->
            urlMatchesPattern(url, pattern)
        } &&
            metadata.exclude.none { pattern ->
                urlMatchesPattern(url, pattern)
            }
    }

    private fun urlMatchesPattern(
        url: String,
        pattern: String,
    ): Boolean {
        if (pattern == "<all_urls>") return true
        if (pattern.startsWith("http://") || pattern.startsWith("https://")) {
            // Simple glob matching
            val regex =
                pattern
                    .replace(".", "\\.")
                    .replace("*", ".*")
                    .replace("?", ".")
            return Regex(regex).matches(url)
        }
        return false
    }
}
