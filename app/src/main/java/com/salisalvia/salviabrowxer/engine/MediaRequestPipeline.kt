package com.salisalvia.salviabrowxer.engine

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.net.ProtocolException

/** Executes one media request with the browser-profile request policy applied. */
internal fun interface MediaRequestPipeline {
    fun execute(request: Request): Response
}

/**
 * Request pipeline shared by the VOD downloader and the live-HLS recorder.
 *
 * Every hop re-resolves cookies for its destination, replays harvested origin headers,
 * retries once with the alternate browser identity on HTTP 403, follows redirects
 * explicitly and refuses HTTPS -> HTTP downgrades.
 */
internal class ProfileRequestPipeline(
    private val client: OkHttpClient,
    private val cookieForUrl: (String) -> String,
) : MediaRequestPipeline {
    override fun execute(initialRequest: Request): Response {
        val state = RedirectState(initialRequest.newBuilder().removeHeader("Cookie").build())
        var finalResponse: Response? = null
        while (finalResponse == null) {
            finalResponse = advance(state)
        }
        return finalResponse
    }

    /** Returns the final response, or null after moving [state] to the next redirect hop. */
    private fun advance(state: RedirectState): Response? {
        val execution = executeWithUserAgentFallback(state)
        val response = execution.response
        val target = redirectTarget(response)
        val next = target?.let { MediaRequestRedirectPolicy.nextRequest(response, it, resolveCookiePerHop = true) }
        if (target == null || next == null) return response
        if (state.hops >= MAX_REDIRECTS - 1) {
            response.close()
            throw ProtocolException("Too many redirects")
        }
        val sameOrigin =
            MediaRequestHeaderPolicy.originForUrl(response.request.url.toString()) ==
                MediaRequestHeaderPolicy.originForUrl(target.toString())
        state.injectedHeaderNames = if (sameOrigin) execution.injectedHeaderNames else emptySet()
        response.close()
        state.request = next
        state.hops++
        return null
    }

    private fun executeWithUserAgentFallback(state: RedirectState): MediaRequestHeaderExecution.Result {
        val first = executeHop(state)
        val alternate = DownloadIdentityPolicy.alternateUserAgent(state.request.header("User-Agent"))
        val shouldRetry = first.response.code == HTTP_FORBIDDEN && !state.userAgentFallbackUsed && alternate != null
        if (!shouldRetry || alternate == null) return first
        state.userAgentFallbackUsed = true
        first.response.close()
        state.request =
            state.request
                .newBuilder()
                .header("User-Agent", alternate)
                .build()
        return executeHop(state)
    }

    private fun executeHop(state: RedirectState): MediaRequestHeaderExecution.Result {
        val request = state.request
        val cookie = cookieForUrl(request.url.toString())
        val hasAcceptLanguage = request.headers["Accept-Language"] != null
        val requestWithCookies =
            request
                .newBuilder()
                .removeHeader("Cookie")
                .apply {
                    if (cookie.isNotBlank()) header("Cookie", cookie)
                    if (!hasAcceptLanguage) header("Accept-Language", DownloadIdentityPolicy.ACCEPT_LANGUAGE)
                }.build()
        return MediaRequestHeaderExecution.execute(
            client = client,
            baseRequest = requestWithCookies,
            contextsByOrigin = MediaRequestHeaderContextElement.currentContexts(),
            previouslyInjectedHeaderNames = state.injectedHeaderNames,
        )
    }

    private fun redirectTarget(response: Response): HttpUrl? {
        val location = response.header("Location")?.takeIf { response.code in REDIRECT_CODES }
        val target = location?.let { response.request.url.resolve(it) }
        val allowed =
            target != null &&
                (target.scheme == "http" || target.scheme == "https") &&
                !(response.request.url.isHttps && !target.isHttps)
        return if (allowed) target else null
    }

    private class RedirectState(
        var request: Request,
    ) {
        var injectedHeaderNames: Set<String> = emptySet()
        var userAgentFallbackUsed: Boolean = false
        var hops: Int = 0
    }

    private companion object {
        const val MAX_REDIRECTS = 10
        const val HTTP_FORBIDDEN = 403
        const val REDIRECT_MULTIPLE_CHOICES = 300
        const val REDIRECT_MOVED_PERMANENTLY = 301
        const val REDIRECT_FOUND = 302
        const val REDIRECT_SEE_OTHER = 303
        const val REDIRECT_TEMPORARY = 307
        const val REDIRECT_PERMANENT = 308
        val REDIRECT_CODES =
            setOf(
                REDIRECT_MULTIPLE_CHOICES,
                REDIRECT_MOVED_PERMANENTLY,
                REDIRECT_FOUND,
                REDIRECT_SEE_OTHER,
                REDIRECT_TEMPORARY,
                REDIRECT_PERMANENT,
            )
    }
}
