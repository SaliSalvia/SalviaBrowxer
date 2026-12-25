package com.salisalvia.salviabrowxer.engine

import com.salisalvia.salviabrowxer.ui.DetectedMedia
import com.salisalvia.salviabrowxer.ui.MediaSourceUrlPolicy
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/** Result of one transparent manifest re-fetch: bytes for the WebView plus parsed media. */
data class ManifestProxyOutcome(
    val statusCode: Int,
    val reasonPhrase: String,
    val mimeType: String,
    val charset: String,
    val body: ByteArray,
    val responseHeaders: Map<String, String>,
    val detected: DetectedMedia?,
)

/**
 * Transparent manifest proxy (reference engine's "proxy in shouldInterceptRequest").
 *
 * When the page's player requests a master playlist, the proxy repeats that request with
 * the same headers, reads the full manifest, extracts the quality list, and returns the
 * same bytes to the WebView. Playback continues normally while the download queue now has
 * every variant plus the Referer/User-Agent/token context needed for an independent
 * download. Any failure returns null so the WebView performs its own request.
 */
class MediaManifestProxy(
    private val sniffer: MediaSnifferEngine = MediaSnifferEngine(),
) {
    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    @Suppress("LongParameterList", "ReturnCount")
    fun fetch(
        url: String,
        method: String,
        requestHeaders: Map<String, String>,
        pageUrl: String,
        pageTitle: String,
        userAgent: String,
        cookieHeader: String,
    ): ManifestProxyOutcome? {
        val kind = MediaProxyPolicy.manifestKind(url) ?: return null
        val eligible = method.equals("GET", ignoreCase = true) && MediaSourceUrlPolicy.isVerifiedHttpUrl(url)
        if (!eligible) return null
        return runCatching {
            val builder = buildRequest(url, requestHeaders, pageUrl, userAgent, cookieHeader)
            client.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) outcomeFrom(kind, url, pageUrl, pageTitle, response) else null
            }
        }.getOrNull()
    }

    private fun buildRequest(
        url: String,
        requestHeaders: Map<String, String>,
        pageUrl: String,
        userAgent: String,
        cookieHeader: String,
    ): Request.Builder {
        val copied = MediaProxyPolicy.copiedHeaders(requestHeaders)
        val copiedNames = copied.keys.map { it.lowercase() }.toSet()
        val builder = Request.Builder().url(url).get()
        copied.forEach { (name, value) -> builder.header(name, value) }
        if ("user-agent" !in copiedNames && userAgent.isNotBlank()) builder.header("User-Agent", userAgent)
        if ("referer" !in copiedNames && pageUrl.isNotBlank()) builder.header("Referer", pageUrl)
        if ("cookie" !in copiedNames && cookieHeader.isNotBlank()) builder.header("Cookie", cookieHeader)
        if ("accept-language" !in copiedNames) builder.header("Accept-Language", DownloadIdentityPolicy.ACCEPT_LANGUAGE)
        return builder
    }

    @Suppress("ReturnCount")
    private fun outcomeFrom(
        kind: String,
        url: String,
        pageUrl: String,
        pageTitle: String,
        response: Response,
    ): ManifestProxyOutcome? {
        val body = response.body ?: return null
        val declared = body.contentLength()
        val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        val bytes = if (declared > MAX_PROXY_BODY_BYTES) null else readCapped(body, MAX_PROXY_BODY_BYTES)
        if (bytes == null) return null

        val upstreamType = response.header("Content-Type").orEmpty()
        val mimeType = MediaProxyPolicy.mimeTypeFor(kind, upstreamType)
        val headers = linkedMapOf<String, String>()
        val normalizedUpstream = upstreamType.substringBefore(';').trim()
        headers["Content-Type"] =
            if (normalizedUpstream.isNotEmpty() && normalizedUpstream.equals(mimeType, ignoreCase = true)) {
                upstreamType
            } else {
                "$mimeType; charset=${charset.name()}"
            }
        MediaProxyPolicy.passthroughResponseHeaders.forEach { name ->
            response.header(name)?.takeIf { it.isNotBlank() && it.length <= MAX_PASSTHROUGH_HEADER_LENGTH }?.let {
                headers[name] = it
            }
        }
        val detected =
            sniffer.detectFromManifestBody(
                url = url,
                pageUrl = pageUrl,
                pageTitle = pageTitle,
                body = String(bytes, charset),
                isDash = kind == "dash",
            )
        return ManifestProxyOutcome(
            statusCode = response.code,
            reasonPhrase = response.message.ifBlank { "OK" },
            mimeType = mimeType,
            charset = charset.name(),
            body = bytes,
            responseHeaders = headers,
            detected = detected,
        )
    }

    private fun readCapped(
        body: ResponseBody,
        maxBytes: Long,
    ): ByteArray? {
        val out = ByteArrayOutputStream(BUFFER_BYTES)
        var exceeded = false
        body.byteStream().use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (!exceeded) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > maxBytes) {
                    exceeded = true
                } else {
                    out.write(buffer, 0, n)
                }
            }
        }
        return if (exceeded) null else out.toByteArray()
    }

    private companion object {
        const val CONNECT_TIMEOUT_SECONDS = 8L
        const val READ_TIMEOUT_SECONDS = 12L
        const val CALL_TIMEOUT_SECONDS = 25L
        const val MAX_PROXY_BODY_BYTES = 8L * 1024L * 1024L
        const val MAX_PASSTHROUGH_HEADER_LENGTH = 1024
        const val BUFFER_BYTES = 16 * 1024
    }
}
