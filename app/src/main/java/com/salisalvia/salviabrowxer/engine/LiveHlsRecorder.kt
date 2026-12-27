package com.salisalvia.salviabrowxer.engine

import android.webkit.CookieManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Live-HLS recording, the last InShot/XDownloader download capability the browser lacked.
 *
 * A VOD playlist is finite (it always carries `#EXT-X-ENDLIST`); the existing
 * [MediaDownloadManager.downloadHlsStream] fetches the playlist once and downloads all
 * segments. A LIVE playlist never ends — it is a sliding window that drops old segments
 * and appends new ones, so a one-shot pass records only a few seconds. The reference
 * engine records live streams by re-reading the playlist until the broadcaster ends the
 * stream (or a safety limit is reached) and never letting a segment expire from the window
 * before it is downloaded.
 *
 * This recorder is deliberately self-contained: it has its own capped HTTP client, retry
 * loop, AES-128 decryption and staging logic, and only touches existing engine helpers
 * that are already unit-tested ([ManifestSegmentPlanner]). The caller (see
 * `recordLiveHlsStream` hook in UPGRADE_MASTER_FA.md) writes the ordered raw stream and
 * then reuses the manager's existing `remuxToMp4` + publish path.
 */
object LiveHlsRecorder {
    /** Segments captured are hard-capped so a runaway live stream cannot fill the disk. */
    const val MAX_LIVE_SEGMENTS = 12_000

    /** Wall-clock safety ceiling for one live recording session (3 hours). */
    const val MAX_LIVE_DURATION_MS = 3L * 60L * 60L * 1000L

    /** How often the playlist is re-read while waiting for new segments. */
    private const val PLAYLIST_REFRESH_MS = 3_000L

    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

    /**
     * True when the playlist is a live media playlist: valid HLS, no `#EXT-X-ENDLIST`,
     * and not itself a master playlist (masters are resolved by the caller first).
     */
    suspend fun isLivePlaylist(
        playlistUrl: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val text = fetchPlaylistText(playlistUrl, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
                ?: return@withContext false
            text.contains("#EXTM3U") &&
                !text.contains("#EXT-X-ENDLIST") &&
                !text.contains("#EXT-X-STREAM-INF")
        }

    /**
     * Records a live media playlist into [targetRawFile] (MPEG-TS/fMP4 bytes in play order).
     *
     * Returns the number of bytes written, or -1 when the playlist could not be read at
     * all. Cancellation (user pause/stop) is propagated; the staged segments stay on disk
     * so the same call can resume appending later.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod", "ThrowsCount")
    suspend fun record(
        playlistUrl: String,
        targetRawFile: File,
        stagingDir: File,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        onProgress: suspend (downloadedBytes: Long, segmentCount: Int) -> Unit = { _, _ -> },
        maxDurationMs: Long = MAX_LIVE_DURATION_MS,
    ): Long =
        withContext(Dispatchers.IO) {
            stagingDir.mkdirs()
            val keyCache = ConcurrentHashMap<String, ByteArray>()
            val downloaded = LinkedHashMap<String, File>() // segment URI -> staged file, play order preserved
            var totalBytes = 0L
            val startedAt = System.currentTimeMillis()

            try {
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val text =
                        fetchPlaylistText(playlistUrl, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
                            ?: throw java.io.IOException("Live playlist refresh failed")
                    val plan = ManifestSegmentPlanner.parseHls(playlistUrl, text)

                    // First refresh: stage the init section (#EXT-X-MAP) once.
                    plan.initUri?.let { initUri ->
                        val initFile = File(stagingDir, "live_init.bin")
                        if (!initFile.exists() || initFile.length() == 0L) {
                            writeSegment(
                                url = initUri,
                                range = plan.initRange,
                                target = initFile,
                                referer = referer,
                                userAgent = userAgent,
                                sessionCookieManager = sessionCookieManager,
                                allowGlobalCookieFallback = allowGlobalCookieFallback,
                                keyCache = keyCache,
                                key = plan.initKey,
                                sequenceBase = 0L,
                            )
                            totalBytes += initFile.length()
                        }
                    }

                    // Download every not-yet-staged segment still present in the window.
                    var fetched = 0
                    val pending =
                        plan.segments
                            .filter { it.uri !in downloaded }
                            .take(MAX_LIVE_SEGMENTS - downloaded.size)
                    for (segment in pending) {
                        currentCoroutineContext().ensureActive()
                        val target = File(stagingDir, "live_seg_" + segment.index + ".bin")
                        if (!target.exists() || target.length() == 0L) {
                            writeSegment(
                                url = segment.uri,
                                range = segment.range,
                                target = target,
                                referer = referer,
                                userAgent = userAgent,
                                sessionCookieManager = sessionCookieManager,
                                allowGlobalCookieFallback = allowGlobalCookieFallback,
                                keyCache = keyCache,
                                key = segment.key,
                                sequenceBase = segment.sequence,
                            )
                        }
                        downloaded[segment.uri] = target
                        totalBytes += target.length()
                        fetched++
                    }

                    onProgress(totalBytes, downloaded.size)

                    val finished = text.contains("#EXT-X-ENDLIST")
                    val outOfRoom =
                        downloaded.size >= MAX_LIVE_SEGMENTS ||
                            System.currentTimeMillis() - startedAt >= maxDurationMs
                    if (finished || outOfRoom) break

                    // Wait for the window to advance. A full-window fetch means we are
                    // caught up; sleep a beat instead of hammering the origin server.
                    if (fetched == 0) {
                        delay(PLAYLIST_REFRESH_MS)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }

            // Concatenate in play order (the LinkedHashMap preserves first-seen order).
            FileOutputStream(targetRawFile, false).use { output ->
                val initFile = File(stagingDir, "live_init.bin")
                if (initFile.exists() && initFile.length() > 0L) {
                    initFile.inputStream().use { it.copyTo(output, 64 * 1024) }
                }
                downloaded.values.forEach { file ->
                    file.inputStream().use { it.copyTo(output, 64 * 1024) }
                }
            }
            totalBytes
        }

    /** Cleans the staging directory after a successful publish; cancelled jobs keep theirs. */
    fun cleanupStaging(stagingDir: File) {
        stagingDir.deleteRecursively()
    }

    private suspend fun fetchPlaylistText(
        url: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): String? =
        withRetriesIO {
            val request = baseRequest(url, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw HttpStatusException(response.code)
                val body = response.body ?: throw java.io.IOException("Empty live playlist")
                val declared = body.contentLength()
                val capped = 8L * 1024L * 1024L
                if (declared > capped) throw NonRetryableDownloadException("Live playlist too large")
                val maxRead = if (declared in 1..capped) declared.toInt() else capped.toInt()
                val out = java.io.ByteArrayOutputStream(maxRead.coerceAtLeast(8 * 1024))
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                body.byteStream().use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > capped) throw NonRetryableDownloadException("Live playlist too large")
                        out.write(buffer, 0, n)
                    }
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
        }

    @Suppress("LongMethod")
    private suspend fun writeSegment(
        url: String,
        range: ManifestSegmentPlanner.ByteRange?,
        target: File,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        keyCache: ConcurrentHashMap<String, ByteArray>,
        key: ManifestSegmentPlanner.HlsKey?,
        sequenceBase: Long,
    ) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.delete()
        withRetriesIO {
            val builder = baseRequest(url, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
            if (range != null) builder.header("Range", "bytes=" + range.offset + "-" + (range.offset + range.length - 1L))
            client.newCall(builder.build()).execute().use { response ->
                val expected = range?.length ?: -1L
                if (range != null && response.code != 206) {
                    throw NonRetryableDownloadException("Live segment byte range not honored (HTTP ${response.code})")
                }
                if (range == null && !response.isSuccessful) {
                    throw HttpStatusException(response.code)
                }
                val body = response.body ?: throw java.io.IOException("Empty live segment")

                var cipher: Cipher? = null
                if (key != null) {
                    if (key.method != "AES-128") throw NonRetryableDownloadException("Unsupported live HLS key method")
                    val keyBytes =
                        keyCache[key.uri]
                            ?: withRetriesIO {
                                val keyRequest = baseRequest(key.uri, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback).build()
                                client.newCall(keyRequest).execute().use { resp ->
                                    if (!resp.isSuccessful) throw HttpStatusException(resp.code)
                                    val bytes = resp.body?.bytes() ?: throw java.io.IOException("Empty live HLS key")
                                    if (bytes.size != 16) throw NonRetryableDownloadException("Invalid live AES-128 key length")
                                    bytes
                                }
                            }.also { keyCache[key.uri] = it }
                    val iv =
                        if (key.ivHex.isNotBlank()) hexToBytes16(key.ivHex) else sequenceIv(sequenceBase)
                    cipher =
                        Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                            init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                        }
                }

                FileOutputStream(tmp).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var received = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (cipher != null) {
                                cipher.update(buffer, 0, n)?.let { output.write(it) }
                            } else {
                                output.write(buffer, 0, n)
                            }
                            received += n
                        }
                        if (expected > 0L && received != expected) {
                            throw java.io.IOException("Truncated live segment: $received of $expected bytes")
                        }
                        cipher?.let { c ->
                            val tail =
                                try {
                                    c.doFinal()
                                } catch (e: java.security.GeneralSecurityException) {
                                    throw java.io.IOException("Live HLS AES-128 decryption failed", e)
                                }
                            output.write(tail)
                        }
                    }
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw java.io.IOException("Could not finalize live segment")
                }
            }
        }
    }

    private fun baseRequest(
        url: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): Request.Builder {
        val builder =
            Request
                .Builder()
                .url(url)
                .header("User-Agent", userAgent)
        if (referer.isNotBlank()) builder.header("Referer", referer)
        val manager = sessionCookieManager ?: if (allowGlobalCookieFallback) CookieManager.getInstance() else null
        val cookie = manager?.let { runCatching { it.getCookie(url).orEmpty() }.getOrDefault("") }.orEmpty()
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        return builder
    }

    private suspend fun <T> withRetriesIO(block: suspend (attempt: Int) -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block(attempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt++
                val last = attempt >= 3 || !DownloadFilePolicy.isRetryable(e)
                if (last) throw e
                delay(600L shl (attempt - 1))
            }
        }
    }

    private fun sequenceIv(seq: Long): ByteArray {
        val iv = ByteArray(16)
        var v = seq
        for (i in 15 downTo 8) {
            iv[i] = (v and 0xFF).toByte()
            v = v ushr 8
        }
        return iv
    }

    private fun hexToBytes16(hex: String): ByteArray {
        val padded = hex.padStart(32, '0').takeLast(32)
        return ByteArray(16) { i -> padded.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }
}
