package com.salisalvia.salviabrowxer.engine

import android.net.Uri

/**
 * Conservative platform identification based only on exact host/suffix matches.
 * This is descriptive metadata, not an extractor or DRM/capture bypass.
 */
object MediaPlatformDetector {
    data class Match(
        val id: String,
        val label: String,
        val confidenceBonus: Int,
    )

    private data class Rule(
        val id: String,
        val label: String,
        val hosts: Set<String>,
    )

    private val rules =
        listOf(
            Rule(
                id = "youtube",
                label = "YouTube",
                hosts = setOf("youtube.com", "youtube-nocookie.com", "youtu.be", "googlevideo.com"),
            ),
            Rule(
                id = "aparat",
                label = "Aparat",
                hosts = setOf("aparat.com", "aparat.tv", "aparat.cloud"),
            ),
            Rule(
                id = "vimeo",
                label = "Vimeo",
                hosts = setOf("vimeo.com", "vimeocdn.com"),
            ),
            Rule(
                id = "dailymotion",
                label = "Dailymotion",
                hosts = setOf("dailymotion.com", "dai.ly", "dmcdn.net", "dmxleo.com"),
            ),
            Rule(
                id = "reddit",
                label = "Reddit",
                hosts = setOf("reddit.com", "redd.it", "redditmedia.com"),
            ),
            Rule(
                id = "twitch",
                label = "Twitch",
                hosts = setOf("twitch.tv", "ttvnw.net", "jtvnw.net"),
            ),
            Rule(
                id = "instagram",
                label = "Instagram",
                hosts = setOf("instagram.com", "instagr.am", "cdninstagram.com"),
            ),
            Rule(
                id = "tiktok",
                label = "TikTok",
                hosts = setOf("tiktok.com", "tiktokcdn.com", "tiktokv.com"),
            ),
            Rule(
                id = "twitter",
                label = "X (Twitter)",
                hosts = setOf("twitter.com", "x.com", "twimg.com"),
            ),
            Rule(
                id = "facebook",
                label = "Facebook",
                hosts = setOf("facebook.com", "fb.watch", "fbcdn.net"),
            ),
            Rule(
                id = "soundcloud",
                label = "SoundCloud",
                hosts = setOf("soundcloud.com", "sndcdn.com", "soundcloud.app.goo.gl"),
            ),
            Rule(
                id = "spotify",
                label = "Spotify",
                hosts = setOf("spotify.com", "scdn.co", "spotify.link"),
            ),
            Rule(
                id = "suno",
                label = "Suno",
                hosts = setOf("suno.com", "suno.ai", "cdn1.suno.ai", "cdn2.suno.ai"),
            ),
            Rule(
                id = "bandcamp",
                label = "Bandcamp",
                hosts = setOf("bandcamp.com", "bcbits.com"),
            ),
            Rule(
                id = "pinterest",
                label = "Pinterest",
                hosts = setOf("pinterest.com", "pin.it", "pinimg.com"),
            ),
            Rule(
                id = "imgur",
                label = "Imgur",
                hosts = setOf("imgur.com", "i.imgur.com"),
            ),
            Rule(
                id = "streamable",
                label = "Streamable",
                hosts = setOf("streamable.com", "streamablecdn.com"),
            ),
            Rule(
                id = "vk",
                label = "VK",
                hosts = setOf("vk.com", "vkvideo.ru", "vk.ru", "userapi.com"),
            ),
            Rule(
                id = "okru",
                label = "OK.ru",
                hosts = setOf("ok.ru", "odnoklassniki.ru", "okcdn.ru", "mycdn.me"),
            ),
            Rule(
                id = "bilibili",
                label = "Bilibili",
                hosts = setOf("bilibili.tv", "bilibili.com", "bilivideo.com", "bilivideo.cn"),
            ),
            Rule(
                id = "fc2",
                label = "FC2",
                hosts = setOf("fc2.com", "fc2content.com"),
            ),
            Rule(
                id = "eporner",
                label = "Eporner",
                hosts = setOf("eporner.com", "eporner.video"),
            ),
            Rule(
                id = "pornhub",
                label = "Pornhub",
                hosts = setOf("pornhub.com", "phncdn.com"),
            ),
            Rule(
                id = "xvideos",
                label = "Xvideos",
                hosts = setOf("xvideos.com", "xvideos.es", "xvideos-cdn.com"),
            ),
            Rule(
                id = "xnxx",
                label = "XNXX",
                hosts = setOf("xnxx.com", "xnxx-cdn.com"),
            ),
            Rule(
                id = "xhamster",
                label = "xHamster",
                hosts = setOf("xhamster.com", "xhamster.desi", "xhcdn.com"),
            ),
            Rule(
                id = "redtube",
                label = "Redtube",
                hosts = setOf("redtube.com", "rdtcdn.com"),
            ),
            Rule(
                id = "spankbang",
                label = "SpankBang",
                hosts = setOf("spankbang.com", "sb-cd.com"),
            ),
            Rule(
                id = "thumbzilla",
                label = "Thumbzilla",
                hosts = setOf("thumbzilla.com", "thumbzilla.org"),
            ),
        )

    fun detect(
        pageUrl: String,
        mediaUrl: String,
    ): Match {
        val pageHost = hostOf(pageUrl)
        val mediaHost = hostOf(mediaUrl)

        val pageMatch = rules.firstOrNull { rule -> pageHost.matchesAny(rule.hosts) }
        if (pageMatch != null) {
            return Match(pageMatch.id, pageMatch.label, confidenceBonus = 8)
        }

        val mediaMatch = rules.firstOrNull { rule -> mediaHost.matchesAny(rule.hosts) }
        if (mediaMatch != null) {
            return Match(mediaMatch.id, mediaMatch.label, confidenceBonus = 5)
        }

        return Match(id = "web", label = "Web", confidenceBonus = 0)
    }

    private val audioAllowedPlatformIds = setOf("soundcloud", "spotify", "suno")

    private val socialFeedHosts =
        setOf(
            "x.com",
            "twitter.com",
            "reddit.com",
            "redd.it",
            "instagram.com",
            "instagr.am",
            "tiktok.com",
            "facebook.com",
            "fb.watch",
            "threads.net",
        )

    /**
     * Standalone audio/music auto-detection is intentionally restricted exclusively to
     * SoundCloud, Spotify, and Suno. On all other websites, audio-only items are ignored.
     */
    fun isAudioDetectionAllowed(
        pageUrl: String,
        mediaUrl: String = "",
    ): Boolean {
        val match = detect(pageUrl, mediaUrl)
        return match.id in audioAllowedPlatformIds
    }

    /** True for scrollable social feeds where only the currently visible post/video should be offered. */
    fun isSocialFeedHost(pageUrl: String): Boolean = hostOf(pageUrl).matchesAny(socialFeedHosts)

    private fun hostOf(value: String): String =
        runCatching {
            Uri
                .parse(value)
                .host
                .orEmpty()
                .lowercase()
        }.getOrDefault("")

    private fun String.matchesAny(domains: Set<String>): Boolean =
        isNotBlank() &&
            domains.any { domain ->
                this == domain || endsWith(".$domain")
            }
}
