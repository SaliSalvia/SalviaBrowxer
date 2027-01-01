package com.salisalvia.salviabrowxer.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.webkit.CookieManager
import com.salisalvia.salviabrowxer.data.local.BrowserRepository
import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

class MediaDownloadManager(
    private val context: Context,
    private val repository: BrowserRepository,
    private val scope: CoroutineScope,
) {
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val pausedIds = ConcurrentHashMap.newKeySet<Long>()
    private val liveRecordingIds = ConcurrentHashMap.newKeySet<Long>()
    private val finalizeRequestedIds = ConcurrentHashMap.newKeySet<Long>()
    private val manifestDownloadSlots = Semaphore(DownloadFilePolicy.MAX_CONCURRENT_MANIFEST_DOWNLOADS)

    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

    fun startDownload(
        fileName: String,
        quality: MediaQualityOption,
        sourcePageUrl: String,
        userAgent: String,
        sessionCookieManager: CookieManager? = null,
        isIncognito: Boolean = false,
        isDesktopMode: Boolean = false,
        allowGlobalCookieFallback: Boolean = !isIncognito,
    ) {
        scope.launch(Dispatchers.IO) {
            val downloadId =
                createDownloadRecord(
                    fileName = fileName,
                    quality = quality,
                    sourcePageUrl = sourcePageUrl,
                    isIncognito = isIncognito,
                    isDesktopMode = isDesktopMode,
                )
            executePersistedDownload(
                downloadId = downloadId,
                userAgent = userAgent,
                sessionCookieManager = sessionCookieManager,
                allowGlobalCookieFallback = allowGlobalCookieFallback && !isIncognito,
            )
        }
    }

    suspend fun createDownloadRecord(
        fileName: String,
        quality: MediaQualityOption,
        sourcePageUrl: String,
        isIncognito: Boolean = false,
        isDesktopMode: Boolean = false,
    ): Long {
        val safeFileName = sanitizeFileName(fileName, quality)
        return repository.insertDownload(
            DownloadEntity(
                fileName = safeFileName,
                url = quality.url,
                audioUrl = quality.audioUrl,
                sourcePageUrl = sourcePageUrl,
                qualityLabel = quality.label,
                mimeType = quality.mimeType,
                totalBytes = quality.sizeBytes,
                downloadedBytes = 0L,
                status = "QUEUED",
                isHlsStream = quality.isHls,
                isDashStream = quality.isDash,
                supportsResume = !quality.isHls && !quality.isDash,
                isIncognito = isIncognito,
                isDesktopMode = isDesktopMode,
                manifestRepresentationId = quality.manifestRepresentationId,
                manifestAudioRepresentationId = quality.manifestAudioRepresentationId,
            ),
        )
    }

    fun executePersistedDownloadAsync(
        downloadId: Long,
        userAgent: String,
        sessionCookieManager: CookieManager? = null,
        allowGlobalCookieFallback: Boolean = true,
        requestHeaderContextOverride: Map<String, Map<String, String>> = emptyMap(),
    ): Job =
        scope.launch(Dispatchers.IO) {
            executePersistedDownload(
                downloadId = downloadId,
                userAgent = userAgent,
                sessionCookieManager = sessionCookieManager,
                allowGlobalCookieFallback = allowGlobalCookieFallback,
                requestHeaderContextOverride = requestHeaderContextOverride,
            )
        }

    suspend fun markDownloadQueued(downloadId: Long) {
        repository.updateDownloadStatus(downloadId, "QUEUED")
    }

    suspend fun executePersistedDownload(
        downloadId: Long,
        userAgent: String,
        sessionCookieManager: CookieManager? = null,
        allowGlobalCookieFallback: Boolean = true,
        cancelTransferWhenCallerCancelled: Boolean = true,
        requestHeaderContextOverride: Map<String, Map<String, String>> = emptyMap(),
    ): DownloadEntity? {
        val download = repository.getDownloadById(downloadId) ?: return null
        if (download.status in setOf("COMPLETED", "CANCELLED")) return download

        // A fresh explicit resume must not inherit an old scheduler-stop marker.
        pausedIds.remove(downloadId)
        finalizeRequestedIds.remove(downloadId)

        val job =
            launchJobForEntity(
                downloadId = download.id,
                fileName = download.fileName,
                url = download.url,
                audioUrl = download.audioUrl,
                referer = download.sourcePageUrl,
                userAgent = userAgent,
                mimeType = download.mimeType,
                isHls = download.isHlsStream || download.url.lowercase().contains(".m3u8"),
                isDash = download.isDashStream || download.url.lowercase().contains(".mpd"),
                manifestRepresentationId = download.manifestRepresentationId,
                manifestAudioRepresentationId = download.manifestAudioRepresentationId,
                sessionCookieManager = sessionCookieManager,
                allowGlobalCookieFallback = allowGlobalCookieFallback && !download.isIncognito,
                requestHeaderContextOverride = requestHeaderContextOverride,
                isIncognito = download.isIncognito,
            )
        val callerContext = currentCoroutineContext()
        try {
            job.join()
        } finally {
            // Stop the process-wide IO task when its owning Worker/JobService is cancelled.
            // NonCancellable: this coroutine is already cancelled, so an unprotected join()
            // would throw immediately and skip waiting for the transfer's terminal status write.
            if (cancelTransferWhenCallerCancelled && !callerContext.isActive && job.isActive) {
                withContext(NonCancellable) { job.cancelAndJoin() }
            }
        }
        return repository.getDownloadById(downloadId)
    }

    suspend fun stopForSystemRetry(downloadId: Long) {
        val before = repository.getDownloadById(downloadId) ?: return
        // Explicit user pause/cancel always wins over a concurrent scheduler stop.
        if (before.status in setOf("PAUSED", "CANCELLED", "COMPLETED", "FAILED")) return

        if (liveRecordingIds.contains(downloadId)) {
            // System stop of a live recording publishes the captured segments instead of
            // resuming later; the queued-retry path only handles VOD transfers.
            finalizeRequestedIds.add(downloadId)
            persistFinalizeRequest(downloadId)
        } else {
            pausedIds.add(downloadId)
        }
        activeJobs[downloadId]?.cancelAndJoin()
        val after = repository.getDownloadById(downloadId) ?: return
        if (after.status !in setOf("CANCELLED", "COMPLETED", "FAILED")) {
            repository.updateDownloadStatus(downloadId, "QUEUED")
        }
    }

    fun isDownloadExecuting(downloadId: Long): Boolean = activeJobs[downloadId]?.isActive == true

    suspend fun pauseDownloadAndWait(download: DownloadEntity) {
        finalizeRequestedIds.remove(download.id)
        clearPersistedFinalizeRequest(download.id)
        pausedIds.add(download.id)
        activeJobs[download.id]?.cancelAndJoin()
        repository.updateDownloadStatus(download.id, "PAUSED")
    }

    suspend fun cancelDownloadAndWait(download: DownloadEntity) {
        finalizeRequestedIds.remove(download.id)
        pausedIds.remove(download.id)
        activeJobs[download.id]?.cancelAndJoin()
        chunkDir(download.id).deleteRecursively()
        repository.deleteMediaRequestContext(download.id)
        repository.updateDownloadStatus(download.id, "CANCELLED")
    }

    fun pauseDownload(download: DownloadEntity) {
        finalizeRequestedIds.remove(download.id)
        pausedIds.add(download.id)
        activeJobs.remove(download.id)?.cancel()
        scope.launch(Dispatchers.IO) {
            repository.updateDownloadStatus(download.id, "PAUSED")
        }
    }

    fun resumeDownload(
        download: DownloadEntity,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        requestHeaderContextOverride: Map<String, Map<String, String>> = emptyMap(),
    ) {
        pausedIds.remove(download.id)
        finalizeRequestedIds.remove(download.id)
        scope.launch(Dispatchers.IO) {
            launchJobForEntity(
                downloadId = download.id,
                fileName = download.fileName,
                url = download.url,
                audioUrl = download.audioUrl,
                referer = download.sourcePageUrl,
                userAgent = userAgent,
                mimeType = download.mimeType,
                isHls = download.isHlsStream || download.url.lowercase().contains(".m3u8"),
                isDash = download.isDashStream || download.url.lowercase().contains(".mpd"),
                manifestRepresentationId = download.manifestRepresentationId,
                manifestAudioRepresentationId = download.manifestAudioRepresentationId,
                sessionCookieManager = sessionCookieManager,
                allowGlobalCookieFallback = allowGlobalCookieFallback && !download.isIncognito,
                requestHeaderContextOverride = requestHeaderContextOverride,
                isIncognito = download.isIncognito,
            )
        }
    }

    /**
     * Cancels active private downloads, removes partial files, and deletes their Room
     * metadata before the dedicated private WebView profile is removed. Completed files
     * intentionally published to MediaStore are retained.
     *
     * [staleBefore] narrows the sweep to rows created before that wall-clock instant, which
     * is how process start discards only leftovers from a previous process. The default
     * covers every private row, as needed when a live private session is being closed.
     */
    suspend fun clearIncognitoDownloads(staleBefore: Long = Long.MAX_VALUE) {
        val privateDownloads =
            repository.getIncognitoDownloads().filter { download ->
                download.createdAt < staleBefore && !isDownloadExecuting(download.id)
            }
        privateDownloads.forEach { download ->
            pausedIds.remove(download.id)
            activeJobs.remove(download.id)?.cancelAndJoin()
            chunkDir(download.id).deleteRecursively()
            repository.deleteDownload(download.id)
        }
        // Only records captured in this closing-session snapshot are removed.
        // A new private session started during cleanup keeps its own queue entries.
    }

    /**
     * Stops a live recording and publishes everything captured so far (distinct from cancel,
     * which discards the staging data). Works both while recording and from a paused state.
     */
    suspend fun stopAndSaveLiveRecording(downloadId: Long) {
        val job = activeJobs[downloadId]
        if (job != null && job.isActive) {
            pausedIds.remove(downloadId)
            finalizeRequestedIds.add(downloadId)
            // Durable intent: if the process dies before the cancelled job can publish the
            // capture, process-start recovery finalizes the persisted session instead of
            // silently re-recording from the live edge.
            persistFinalizeRequest(downloadId)
            job.cancelAndJoin()
        } else {
            finalizePersistedLiveCapture(downloadId)
        }
    }

    fun cancelDownload(download: DownloadEntity) {
        finalizeRequestedIds.remove(download.id)
        pausedIds.remove(download.id)
        activeJobs.remove(download.id)?.cancel()
        chunkDir(download.id).deleteRecursively()
        scope.launch(Dispatchers.IO) {
            repository.deleteMediaRequestContext(download.id)
            repository.updateDownloadStatus(download.id, "CANCELLED")
        }
    }

    private fun launchJobForEntity(
        downloadId: Long,
        fileName: String,
        url: String,
        audioUrl: String,
        referer: String,
        userAgent: String,
        mimeType: String,
        isHls: Boolean,
        isDash: Boolean,
        manifestRepresentationId: String,
        manifestAudioRepresentationId: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        requestHeaderContextOverride: Map<String, Map<String, String>> = emptyMap(),
        isIncognito: Boolean = false,
    ): Job =
        synchronized(activeJobs) {
            activeJobs[downloadId]?.takeIf { it.isActive }?.let { return@synchronized it }

            val job =
                scope.launch(context = Dispatchers.IO, start = CoroutineStart.LAZY) {
                    val encodedOverride =
                        if (requestHeaderContextOverride.isNotEmpty()) {
                            MediaRequestHeaderPolicy.encodeContext(requestHeaderContextOverride)
                        } else {
                            ""
                        }
                    val persisted =
                        if (encodedOverride.isBlank() && !isIncognito) {
                            repository.cleanupExpiredMediaRequestContexts()
                            repository.getMediaRequestContext(downloadId)?.contextData.orEmpty()
                        } else {
                            ""
                        }
                    val requestContexts =
                        MediaRequestHeaderPolicy.decodeContext(
                            encodedOverride.ifBlank { persisted },
                        )
                    withContext(MediaRequestHeaderContextElement(requestContexts)) {
                        when {
                            isHls -> {
                                manifestDownloadSlots.withPermit {
                                    routeHlsDownload(
                                        LiveDownloadSpec(
                                            downloadId = downloadId,
                                            fileName = fileName,
                                            playlistUrl = url,
                                            audioPlaylistUrl = audioUrl,
                                            referer = referer,
                                            userAgent = userAgent,
                                            sessionCookieManager = sessionCookieManager,
                                            allowGlobalCookieFallback = allowGlobalCookieFallback,
                                            route = null,
                                        ),
                                    )
                                }
                            }

                            isDash && manifestRepresentationId.isNotBlank() -> {
                                manifestDownloadSlots.withPermit {
                                    downloadDashManifestAndMux(
                                        downloadId,
                                        fileName,
                                        url,
                                        manifestRepresentationId,
                                        manifestAudioRepresentationId,
                                        referer,
                                        userAgent,
                                        sessionCookieManager,
                                        allowGlobalCookieFallback,
                                    )
                                }
                            }

                            isDash && audioUrl.isNotBlank() -> {
                                manifestDownloadSlots.withPermit {
                                    downloadDashAndMux(
                                        downloadId,
                                        fileName,
                                        url,
                                        audioUrl,
                                        referer,
                                        userAgent,
                                        sessionCookieManager,
                                        allowGlobalCookieFallback,
                                    )
                                }
                            }

                            else -> {
                                downloadDirectMultiPart(
                                    downloadId,
                                    fileName,
                                    url,
                                    referer,
                                    userAgent,
                                    mimeType,
                                    sessionCookieManager,
                                    allowGlobalCookieFallback,
                                )
                            }
                        }
                    }
                    val finalStatus = repository.getDownloadById(downloadId)?.status
                    if (finalStatus == "COMPLETED" || finalStatus == "CANCELLED") {
                        repository.deleteMediaRequestContext(downloadId)
                    }
                }
            activeJobs[downloadId] = job
            job.invokeOnCompletion { activeJobs.remove(downloadId, job) }
            job.start()
            job
        }

    /**
     * Adaptive multi-connection Range downloader (up to [DownloadFilePolicy.MAX_PARTS] parts)
     * with persistent part resume, per-part retries with backoff, a storage pre-check, a
     * shared smoothed speed meter, and a safe single-stream fallback when a server stops
     * honoring ranges mid-way.
     */
    private suspend fun downloadDirectMultiPart(
        downloadId: Long,
        fileName: String,
        url: String,
        referer: String,
        userAgent: String,
        mimeType: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ) {
        val tempDir = chunkDir(downloadId).apply { if (!exists()) mkdirs() }

        try {
            repository.updateDownloadProgress(
                id = downloadId,
                downloaded = 0L,
                total = -1L,
                speedBytesPerSec = 0L,
                status = "DOWNLOADING",
                supportsResume = true,
            )

            val rangeProbe =
                probeRangeSupport(
                    url = url,
                    referer = referer,
                    userAgent = userAgent,
                    sessionCookieManager = sessionCookieManager,
                    allowGlobalCookieFallback = allowGlobalCookieFallback,
                )
            val totalBytes = rangeProbe.totalBytes
            var supportsRanges = rangeProbe.rangesUsable
            // Validator (ETag / Last-Modified) seen by the probe; sent as If-Range on every
            // resumed request so a resource that changed server-side restarts instead of
            // silently stitching old and new bytes into one corrupt file.
            val resumeValidator = rangeProbe.validator
            val partCount = if (supportsRanges) DownloadFilePolicy.partCountFor(totalBytes) else 1
            val spec =
                TransferSpec(
                    downloadId = downloadId,
                    fileName = fileName,
                    url = url,
                    referer = referer,
                    userAgent = userAgent,
                    mimeType = mimeType,
                    sessionCookieManager = sessionCookieManager,
                    allowGlobalCookieFallback = allowGlobalCookieFallback,
                )

            if (supportsRanges && partCount > 1) {
                val completed =
                    runCatching {
                        downloadInParallelParts(
                            spec = spec,
                            totalBytes = totalBytes,
                            partCount = partCount,
                            tempDir = tempDir,
                            resumeValidator = resumeValidator,
                        )
                        true
                    }.getOrElse { error ->
                        // A server that stops honoring ranges is downloaded with one connection
                        // instead of failing; every other error keeps the parts for a later resume.
                        if (error is NonRetryableDownloadException) {
                            tempDir.listFiles()?.forEach { it.delete() }
                            supportsRanges = false
                            false
                        } else {
                            throw error
                        }
                    }
                if (completed) return
            }

            downloadSingleStream(
                spec = spec,
                knownTotalBytes = totalBytes,
                rangesUsable = supportsRanges,
                tempDir = tempDir,
                resumeValidator = resumeValidator,
            )
        } catch (_: CancellationException) {
            // NonCancellable: Room suspends are cancellable, and this catch block runs on a
            // cancelled job; without it the terminal status write can be skipped entirely.
            withContext(NonCancellable) {
                if (pausedIds.remove(downloadId)) {
                    repository.updateDownloadStatus(downloadId, "PAUSED")
                } else {
                    tempDir.deleteRecursively()
                    repository.updateDownloadStatus(downloadId, "CANCELLED")
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SalviaDownloads", "Download $downloadId failed: ${e.javaClass.simpleName}: ${e.message?.take(200)}")
            // Staged parts are kept so the user's retry resumes instead of restarting.
            repository.updateDownloadStatus(downloadId, "FAILED")
        } finally {
            // activeJobs is cleared by the central Job completion handler.
        }
    }

    /** Immutable request context shared by the direct-transfer helpers. */
    private data class TransferSpec(
        val downloadId: Long,
        val fileName: String,
        val url: String,
        val referer: String,
        val userAgent: String,
        val mimeType: String,
        val sessionCookieManager: CookieManager?,
        val allowGlobalCookieFallback: Boolean,
    )

    /** One byte-range part of a parallel transfer. */
    private data class RangePart(
        val range: LongRange,
        val partFile: File,
        val totalBytes: Long,
    )

    /**
     * Reusable staged parts are only valid while the remote resource is byte-identical to the
     * one that produced them. A changed ETag/Last-Modified (or a server that now sends none
     * where one was recorded) clears the staged data instead of corrupting the output.
     */
    private fun discardStalePartsIfNeeded(
        tempDir: File,
        layout: String,
        resumeValidator: String?,
    ) {
        val marker = File(tempDir, "layout.txt")
        val markerMatches = marker.exists() && runCatching { marker.readText() }.getOrNull() == layout
        val validatorFile = File(tempDir, "etag.txt")
        val storedValidator =
            runCatching { if (validatorFile.exists()) validatorFile.readText() else null }.getOrNull()
        if (markerMatches && storedValidator == (resumeValidator ?: "")) return
        // Never append to part files produced by a different split (older versions used a
        // fixed 4-part layout) — that would silently corrupt the output.
        tempDir
            .listFiles()
            ?.filter { it.name.startsWith("part_") || it.name == "single.bin" }
            ?.forEach { it.delete() }
        marker.writeText(layout)
        runCatching { validatorFile.writeText(resumeValidator ?: "") }
    }

    private fun parallelRangeRequest(
        spec: TransferSpec,
        requestStart: Long,
        part: RangePart,
        existingBytes: Long,
        resumeValidator: String?,
    ): Request =
        Request
            .Builder()
            .url(spec.url)
            .header("User-Agent", spec.userAgent)
            .header("Range", "bytes=$requestStart-${part.range.last}")
            .apply {
                if (spec.referer.isNotBlank()) header("Referer", spec.referer)
                // If-Range: a server whose resource changed answers 200 instead of 206,
                // which the validation below treats as non-retryable — the parts are
                // wiped and the download restarts instead of mixing byte versions.
                if (existingBytes > 0L && !resumeValidator.isNullOrBlank()) {
                    header("If-Range", resumeValidator)
                }
            }.build()

    /** Returns the exception describing an unusable range response, or null when it is valid. */
    private suspend fun rangeResponseError(
        response: okhttp3.Response,
        requestStart: Long,
        part: RangePart,
        existingBytes: Long,
        reporter: ProgressReporter,
    ): IOException? {
        val rangeMatch =
            if (response.code == 206) {
                RangeResponseParser.parse(response.header("Content-Range"))
            } else {
                null
            }
        return when {
            response.code != 206 && existingBytes > 0L && DownloadFilePolicy.isGoneResumeError(response.code) -> {
                // Signed URL for the half-downloaded part expired: start this part over.
                reporter.add(-existingBytes)
                part.partFile.delete()
                IOException("Partial range part expired (HTTP ${response.code}); restarting")
            }

            response.code != 206 && response.isSuccessful -> {
                NonRetryableDownloadException("Range request was not honored (HTTP ${response.code})")
            }

            response.code != 206 -> {
                HttpStatusException(response.code)
            }

            rangeMatch == null -> {
                NonRetryableDownloadException("Missing or invalid Content-Range")
            }

            rangeMatch.start != requestStart ||
                rangeMatch.end != part.range.last ||
                rangeMatch.totalBytes != part.totalBytes -> {
                NonRetryableDownloadException("Unexpected Content-Range")
            }

            else -> {
                null
            }
        }
    }

    private suspend fun writeRangeBody(
        response: okhttp3.Response,
        part: RangePart,
        existingBytes: Long,
        reporter: ProgressReporter,
    ) {
        val input = response.body?.byteStream() ?: throw IOException("Empty range response body")
        FileOutputStream(part.partFile, existingBytes > 0L).use { output ->
            input.use { stream -> copyWithProgress(stream, output, reporter) }
        }
    }

    private suspend fun downloadInParallelParts(
        spec: TransferSpec,
        totalBytes: Long,
        partCount: Int,
        tempDir: File,
        resumeValidator: String?,
    ) {
        discardStalePartsIfNeeded(
            tempDir = tempDir,
            layout = DownloadFilePolicy.layoutMarker(totalBytes, partCount),
            resumeValidator = resumeValidator,
        )
        val ranges = DownloadFilePolicy.partRanges(totalBytes, partCount)
        val partFiles = ranges.indices.map { index -> File(tempDir, "part_$index.bin") }
        partFiles.forEachIndexed { index, part ->
            val expected = ranges[index].last - ranges[index].first + 1L
            if (part.exists() && part.length() > expected) part.delete()
        }
        val staged = partFiles.sumOf { if (it.exists()) it.length() else 0L }
        ensureStorageFor(totalBytes, staged)

        val reporter = ProgressReporter(spec.downloadId, staged, totalBytes, supportsResume = true)
        val parts = ranges.mapIndexed { index, range -> RangePart(range, partFiles[index], totalBytes) }
        coroutineScope {
            parts
                .map { part ->
                    async(Dispatchers.IO) {
                        downloadRangePart(spec, part, reporter, resumeValidator)
                    }
                }.awaitAll()
        }

        val assembledBytes = partFiles.sumOf { part -> if (part.exists()) part.length() else 0L }
        if (assembledBytes != totalBytes) {
            throw IOException("Incomplete download: $assembledBytes of $totalBytes bytes")
        }
        publishCompletedParts(spec, tempDir, partFiles, totalBytes)
    }

    private suspend fun publishCompletedParts(
        spec: TransferSpec,
        tempDir: File,
        partFiles: List<File>,
        totalBytes: Long,
    ) {
        val published =
            publishFile(spec.fileName, spec.mimeType) { output ->
                val buffer = ByteArray(64 * 1024)
                partFiles.forEach { part ->
                    FileInputStream(part).use { input ->
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                        }
                    }
                }
            }
        tempDir.deleteRecursively()
        completeDownload(spec.downloadId, spec.fileName, published, totalBytes, supportsResume = true)
    }

    private suspend fun downloadRangePart(
        spec: TransferSpec,
        part: RangePart,
        reporter: ProgressReporter,
        resumeValidator: String?,
    ) {
        val expectedPartLength = part.range.last - part.range.first + 1L
        withRetries {
            var existingBytes = if (part.partFile.exists()) part.partFile.length() else 0L
            if (existingBytes > expectedPartLength) {
                reporter.add(-existingBytes)
                part.partFile.delete()
                existingBytes = 0L
            }
            if (existingBytes == expectedPartLength) return@withRetries

            val requestStart = part.range.first + existingBytes
            val request = parallelRangeRequest(spec, requestStart, part, existingBytes, resumeValidator)
            executeWithProfileCookies(
                request,
                spec.sessionCookieManager,
                spec.allowGlobalCookieFallback,
            ).use { response ->
                rangeResponseError(response, requestStart, part, existingBytes, reporter)?.let { throw it }
                writeRangeBody(response, part, existingBytes, reporter)
            }
            if (part.partFile.length() != expectedPartLength) {
                throw IOException("Incomplete range part: ${part.partFile.length()} of $expectedPartLength bytes")
            }
        }
    }

    /**
     * Single-connection transfer with automatic resume when the server supports ranges, and a
     * clean restart otherwise. Retries transient failures with exponential backoff.
     */
    @Suppress("LongMethod", "CyclomaticComplexMethod", "ThrowsCount")
    private suspend fun downloadSingleStream(
        spec: TransferSpec,
        knownTotalBytes: Long,
        rangesUsable: Boolean,
        tempDir: File,
        resumeValidator: String?,
    ) {
        val singleFile = File(tempDir, "single.bin")
        if (!rangesUsable && singleFile.exists()) singleFile.delete()
        if (rangesUsable) {
            // Staged bytes are only reusable while the remote resource is byte-identical;
            // a changed ETag/Last-Modified discards them instead of corrupting the output.
            val validatorFile = File(tempDir, "etag.txt")
            val storedValidator =
                runCatching { if (validatorFile.exists()) validatorFile.readText() else null }.getOrNull()
            if (storedValidator != (resumeValidator ?: "") && singleFile.exists()) singleFile.delete()
            runCatching { validatorFile.writeText(resumeValidator ?: "") }
        }
        val staged = if (singleFile.exists()) singleFile.length() else 0L
        ensureStorageFor(knownTotalBytes, staged)

        val reporter = ProgressReporter(spec.downloadId, staged, knownTotalBytes, supportsResume = rangesUsable)
        var expectedTotal = knownTotalBytes
        withRetries {
            val existingBytes = if (rangesUsable && singleFile.exists()) singleFile.length() else 0L
            if (existingBytes == 0L && singleFile.exists()) singleFile.delete()
            if (existingBytes > 0L && expectedTotal > 0L && existingBytes == expectedTotal) return@withRetries
            reporter.reset(existingBytes)

            val request =
                Request
                    .Builder()
                    .url(spec.url)
                    .header("User-Agent", spec.userAgent)
                    .apply {
                        if (spec.referer.isNotBlank()) header("Referer", spec.referer)
                        if (existingBytes > 0L) {
                            header("Range", "bytes=$existingBytes-")
                            // A changed resource answers 200 instead of 206; the append check
                            // then rewrites the file from zero instead of stitching versions.
                            if (!resumeValidator.isNullOrBlank()) header("If-Range", resumeValidator)
                        }
                    }.build()

            expectedTotal =
                executeWithProfileCookies(
                    request,
                    spec.sessionCookieManager,
                    spec.allowGlobalCookieFallback,
                ).use { response ->
                    writeSingleStreamResponse(
                        response = response,
                        singleFile = singleFile,
                        existingBytes = existingBytes,
                        knownTotalBytes = knownTotalBytes,
                        reporter = reporter,
                    )
                }
            if (expectedTotal > 0L && singleFile.length() != expectedTotal) {
                throw IOException("Incomplete download: ${singleFile.length()} of $expectedTotal bytes")
            }
        }

        val published =
            publishFile(spec.fileName, spec.mimeType) { output ->
                FileInputStream(singleFile).use { input -> input.copyTo(output, 64 * 1024) }
            }
        val completedBytes = singleFile.length()
        tempDir.deleteRecursively()
        completeDownload(spec.downloadId, spec.fileName, published, completedBytes, supportsResume = rangesUsable)
    }

    /**
     * Validates one single-stream response and appends (or restarts) the staged file from it.
     * Returns the total size the finished file must have, or -1 when the server did not say.
     */
    private suspend fun writeSingleStreamResponse(
        response: okhttp3.Response,
        singleFile: File,
        existingBytes: Long,
        knownTotalBytes: Long,
        reporter: ProgressReporter,
    ): Long {
        if (existingBytes > 0L && DownloadFilePolicy.isGoneResumeError(response.code)) {
            // Signed URL for the staged partial file expired: discard it and retry from zero.
            singleFile.delete()
            throw IOException("Partial download expired (HTTP ${response.code}); restarting")
        }
        val append = SingleStreamResumePolicy.isAppendableResponse(response, existingBytes, knownTotalBytes)
        if (!append) reporter.reset(0L)
        val body = response.body ?: throw IOException("Empty download response body")
        val expectedTotal =
            SingleStreamResumePolicy.expectedTotal(
                knownTotalBytes = knownTotalBytes,
                responseLength = body.contentLength(),
                append = append,
                existingBytes = existingBytes,
            )
        reporter.totalBytes = expectedTotal
        if (!append) ensureStorageFor(expectedTotal, 0L)

        FileOutputStream(singleFile, append).use { output ->
            body.byteStream().use { input -> copyWithProgress(input, output, reporter) }
        }
        return expectedTotal
    }

    // Result of one HLS media-playlist download plus any separate audio rendition it names.
    private data class HlsTrackDownload(
        val bytes: Long,
        val audioPlaylistUrl: String,
    )

    /**
     * Downloads HLS (.m3u8) with native AES-128 decryption (#EXT-X-KEY), #EXT-X-MAP init segment,
     * optional separate audio rendition, and remuxes into standard playable .mp4 via MediaMuxer.
     */

    private data class HlsFetchSpec(
        val downloadId: Long,
        val referer: String,
        val userAgent: String,
        val sessionCookieManager: CookieManager?,
        val allowGlobalCookieFallback: Boolean,
    )

    private data class HlsOutputTarget(
        val mp4FileName: String,
        val remuxedFile: File,
        val mimeType: String,
    )

    private data class HlsMediaDocument(
        val mediaUrl: String,
        val text: String,
        val derivedAudioUrl: String,
    )

    private class HlsPlaylistDownload(
        val spec: HlsFetchSpec,
        val plan: ManifestSegmentPlanner.HlsPlan,
        val segmentFiles: List<File>,
        val initFile: File,
        val keyCache: ConcurrentHashMap<String, ByteArray>,
    )

    private suspend fun downloadHlsStream(
        downloadId: Long,
        fileName: String,
        playlistUrl: String,
        audioPlaylistUrl: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ) {
        val tempDir = chunkDir(downloadId).apply { if (!exists()) mkdirs() }
        val spec = HlsFetchSpec(downloadId, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
        try {
            repository.updateDownloadProgress(downloadId, 0L, -1L, 0L, "DOWNLOADING", supportsResume = true)
            val rawVideoFile = File(tempDir, "hls_video.raw")
            val videoDownload = fetchHlsTrack(spec, playlistUrl, rawVideoFile)
            val totalWritten = videoDownload.bytes
            if (totalWritten <= 0L) {
                repository.updateDownloadStatus(downloadId, "FAILED")
                return
            }
            // A master playlist selected as "Auto" may name its audio through
            // #EXT-X-MEDIA:TYPE=AUDIO. The video playlist then carries no sound, so the
            // paired audio rendition is downloaded and muxed like an explicitly chosen one.
            val effectiveAudioUrl = audioPlaylistUrl.ifBlank { videoDownload.audioPlaylistUrl }
            val rawAudioFile = downloadHlsAudioTrack(spec, effectiveAudioUrl, tempDir)
            val target = hlsOutputTarget(fileName, tempDir)
            val remuxSuccess = remuxToMp4(rawVideoFile, rawAudioFile, target.remuxedFile)
            val remuxed = remuxSuccess && target.remuxedFile.exists() && target.remuxedFile.length() > 0L
            // When MediaMuxer cannot remux (rare codecs), the untouched MPEG-TS stream is kept
            // with an honest .ts name/MIME instead of being mislabeled as MP4.
            val outputName = if (remuxed) target.mp4FileName else DownloadFilePolicy.withExtension(fileName, "ts")
            val published =
                if (remuxed) {
                    publishFromFile(target.remuxedFile, outputName, target.mimeType)
                } else {
                    publishFromFile(rawVideoFile, outputName, "video/mp2t")
                }
            val finalSize = if (remuxed) target.remuxedFile.length() else totalWritten
            tempDir.deleteRecursively()
            completeDownload(downloadId, fileName, published, finalSize, supportsResume = true)
        } catch (_: CancellationException) {
            withContext(NonCancellable) {
                if (pausedIds.remove(downloadId)) {
                    repository.updateDownloadStatus(downloadId, "PAUSED")
                } else {
                    tempDir.deleteRecursively()
                    repository.updateDownloadStatus(downloadId, "CANCELLED")
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SalviaDownloads", "Download $downloadId failed: ${e.javaClass.simpleName}: ${e.message?.take(200)}")
            // Preserve atomically completed HLS segment files for explicit retry/resume.
            repository.updateDownloadStatus(downloadId, "FAILED")
        }
    }

    private fun hlsOutputTarget(
        fileName: String,
        tempDir: File,
    ): HlsOutputTarget {
        // Audio-only HLS ("Audio Only (M4A)") keeps an audio container name and MIME so the
        // published file is never labeled as a video.
        val audioContainer = fileName.substringAfterLast('.', "").lowercase() in AUDIO_CONTAINER_EXTENSIONS
        val outputExtension = if (audioContainer) "m4a" else "mp4"
        val mimeType = if (audioContainer) "audio/mp4" else "video/mp4"
        val mp4FileName = fileName.substringBeforeLast('.') + "." + outputExtension
        return HlsOutputTarget(mp4FileName, File(tempDir, "muxed_output.$outputExtension"), mimeType)
    }

    private suspend fun fetchHlsTrack(
        spec: HlsFetchSpec,
        playlistUrl: String,
        targetFile: File,
    ): HlsTrackDownload =
        downloadSingleHlsPlaylistToFile(
            downloadId = spec.downloadId,
            playlistUrl = playlistUrl,
            targetFile = targetFile,
            referer = spec.referer,
            userAgent = spec.userAgent,
            sessionCookieManager = spec.sessionCookieManager,
            allowGlobalCookieFallback = spec.allowGlobalCookieFallback,
        )

    private suspend fun downloadHlsAudioTrack(
        spec: HlsFetchSpec,
        audioUrl: String,
        tempDir: File,
    ): File? {
        if (audioUrl.isBlank()) return null
        val audioTemp = File(tempDir, "hls_audio.raw")
        val audioBytes = fetchHlsTrack(spec, audioUrl, audioTemp).bytes
        return audioTemp.takeIf { audioBytes > 0L }
    }

    private suspend fun routeHlsDownload(spec: LiveDownloadSpec) {
        val pipeline = mediaPipeline(spec.sessionCookieManager, spec.allowGlobalCookieFallback)
        val route =
            LiveHlsRecorder.resolveRoute(
                playlistUrl = spec.playlistUrl,
                preferredAudioUrl = spec.audioPlaylistUrl,
                referer = spec.referer,
                userAgent = spec.userAgent,
                pipeline = pipeline,
            )
        val routeToRecorder =
            route?.live == true || LiveHlsRecorder.hasPersistedSession(chunkDir(spec.downloadId))
        if (routeToRecorder) {
            recordLiveHlsStream(spec.copy(route = route))
        } else {
            downloadHlsStream(
                spec.downloadId,
                spec.fileName,
                spec.playlistUrl,
                spec.audioPlaylistUrl,
                spec.referer,
                spec.userAgent,
                spec.sessionCookieManager,
                spec.allowGlobalCookieFallback,
            )
        }
    }

    /**
     * Live-HLS recording path: the shared request pipeline follows the sliding window until
     * the broadcaster ends it, the stream stalls, the safety cap is reached, the user stops or
     * pauses, or Android stops the job. Persisted track state is finalized into the published
     * file on every stop except an explicit cancel.
     */
    private suspend fun recordLiveHlsStream(spec: LiveDownloadSpec) {
        val tempDir = chunkDir(spec.downloadId).apply { if (!exists()) mkdirs() }
        liveRecordingIds.add(spec.downloadId)
        try {
            // A resumed recording starts from the persisted session's real byte count
            // instead of flashing zero in the UI/notification before the first segment.
            val persistedTotals = LiveHlsRecorder.persistedSessionTotals(tempDir)
            repository.updateDownloadProgress(
                spec.downloadId,
                persistedTotals?.bytes ?: 0L,
                -1L,
                0L,
                "DOWNLOADING",
                supportsResume = true,
            )
            repository.updateDownloadLiveStream(spec.downloadId, true)
            val recorded = runLiveRecorder(spec, tempDir)
            publishLiveCapture(spec.downloadId, spec.fileName, tempDir, recorded)
        } catch (_: CancellationException) {
            withContext(NonCancellable) { handleLiveCancellation(spec, tempDir) }
        } catch (refused: NonRetryableDownloadException) {
            withContext(NonCancellable) { refuseLiveCapture(spec, tempDir, refused) }
        } catch (error: IOException) {
            // Network/server error after retries: publish whatever was captured first.
            withContext(NonCancellable) { finalizeLiveAfterError(spec, tempDir, error) }
        } finally {
            liveRecordingIds.remove(spec.downloadId)
            finalizeRequestedIds.remove(spec.downloadId)
        }
    }

    private suspend fun runLiveRecorder(
        spec: LiveDownloadSpec,
        tempDir: File,
    ): LiveHlsRecorder.LiveRecordingResult {
        val pipeline = mediaPipeline(spec.sessionCookieManager, spec.allowGlobalCookieFallback)
        val route =
            spec.route ?: LiveHlsRecorder.HlsRoute(
                mediaPlaylistUrl = spec.playlistUrl,
                audioPlaylistUrl = spec.audioPlaylistUrl,
                live = true,
            )
        val options =
            LiveHlsRecorder.RecordingOptions(
                referer = spec.referer,
                userAgent = spec.userAgent,
                pipeline = pipeline,
                onProgress = { downloaded, _ ->
                    repository.updateDownloadProgress(
                        spec.downloadId,
                        downloaded,
                        -1L,
                        0L,
                        "DOWNLOADING",
                        supportsResume = true,
                    )
                },
            )
        return LiveHlsRecorder.record(
            route = route,
            stagingRoot = tempDir,
            videoOutput = File(tempDir, "live_video.raw"),
            audioOutput = File(tempDir, "live_audio.raw"),
            options = options,
        )
    }

    private suspend fun handleLiveCancellation(
        spec: LiveDownloadSpec,
        tempDir: File,
    ) {
        when {
            finalizeRequestedIds.remove(spec.downloadId) -> {
                publishLiveCapture(spec.downloadId, spec.fileName, tempDir)
            }

            pausedIds.remove(spec.downloadId) -> {
                repository.updateDownloadStatus(spec.downloadId, "PAUSED")
            }

            else -> {
                tempDir.deleteRecursively()
                repository.updateDownloadStatus(spec.downloadId, "CANCELLED")
            }
        }
    }

    private suspend fun refuseLiveCapture(
        spec: LiveDownloadSpec,
        tempDir: File,
        refused: NonRetryableDownloadException,
    ) {
        // DRM/SAMPLE-AES or an unsupported manifest: fail closed, never publish it.
        android.util.Log.w("SalviaDownloads", "Live download ${spec.downloadId} refused: ${refused.message}")
        tempDir.deleteRecursively()
        repository.updateDownloadStatus(spec.downloadId, "FAILED")
    }

    private suspend fun finalizeLiveAfterError(
        spec: LiveDownloadSpec,
        tempDir: File,
        error: IOException,
    ) {
        android.util.Log.w("SalviaDownloads", "Live download ${spec.downloadId} ended: ${error.javaClass.simpleName}")
        if (!publishLiveCapture(spec.downloadId, spec.fileName, tempDir)) {
            tempDir.deleteRecursively()
        }
    }

    /**
     * True when a stop-and-save intent for a live capture is persisted on disk, meaning it
     * must be finalized by recovery even if the process died before it could run.
     */
    fun hasPersistedFinalizeRequest(downloadId: Long): Boolean = finalizeMarkerFile(downloadId).exists()

    private fun finalizeMarkerFile(downloadId: Long): File = File(chunkDir(downloadId), "finalize_request.marker")

    private fun persistFinalizeRequest(downloadId: Long) {
        val marker = finalizeMarkerFile(downloadId)
        runCatching {
            marker.parentFile?.mkdirs()
            marker.writeText("requested")
        }
    }

    private fun clearPersistedFinalizeRequest(downloadId: Long) {
        runCatching { finalizeMarkerFile(downloadId).delete() }
    }

    suspend fun finalizePersistedLiveCapture(downloadId: Long) {
        val tempDir = chunkDir(downloadId)
        if (!LiveHlsRecorder.hasPersistedSession(tempDir)) {
            clearPersistedFinalizeRequest(downloadId)
            return
        }
        val fileName = repository.getDownloadById(downloadId)?.fileName ?: return
        try {
            if (!publishLiveCapture(downloadId, fileName, tempDir)) tempDir.deleteRecursively()
        } catch (error: IOException) {
            android.util.Log.w("SalviaDownloads", "Live finalize $downloadId failed: ${error.javaClass.simpleName}")
            repository.updateDownloadStatus(downloadId, "FAILED")
        }
    }

    private suspend fun publishLiveCapture(
        downloadId: Long,
        fileName: String,
        tempDir: File,
        assembled: LiveHlsRecorder.LiveRecordingResult? = null,
    ): Boolean {
        val rawVideoFile = File(tempDir, "live_video.raw")
        val rawAudioFile = File(tempDir, "live_audio.raw")
        val captured = assembled ?: LiveHlsRecorder.finalizeToFiles(tempDir, rawVideoFile, rawAudioFile)
        if (captured.videoBytes <= 0L || !rawVideoFile.exists()) {
            repository.updateDownloadStatus(downloadId, "FAILED")
            return false
        }
        val audioInput = rawAudioFile.takeIf { captured.audioBytes > 0L && it.exists() }
        val mp4FileName = fileName.substringBeforeLast('.') + ".mp4"
        val remuxedTempMp4 = File(tempDir, "muxed_output.mp4")
        val remuxed =
            remuxToMp4(rawVideoFile, audioInput, remuxedTempMp4) &&
                remuxedTempMp4.exists() &&
                remuxedTempMp4.length() > 0L
        // When MediaMuxer cannot remux (rare codecs), the untouched MPEG-TS stream is kept
        // with an honest .ts name/MIME instead of being mislabeled as MP4.
        val outputName = if (remuxed) mp4FileName else DownloadFilePolicy.withExtension(fileName, "ts")
        val published =
            if (remuxed) {
                publishFromFile(remuxedTempMp4, outputName, "video/mp4")
            } else {
                publishFromFile(rawVideoFile, outputName, "video/mp2t")
            }
        val finalSize = if (remuxed) remuxedTempMp4.length() else captured.videoBytes
        tempDir.deleteRecursively()
        completeDownload(downloadId, fileName, published, finalSize, supportsResume = true)
        return true
    }

    private suspend fun downloadDashManifestAndMux(
        downloadId: Long,
        fileName: String,
        mpdUrl: String,
        videoRepresentationId: String,
        audioRepresentationId: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ) {
        val tempDir = chunkDir(downloadId).apply { if (!exists()) mkdirs() }
        try {
            repository.updateDownloadProgress(downloadId, 0L, -1L, 0L, "DOWNLOADING", supportsResume = true)
            val xml =
                fetchText(mpdUrl, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
                    ?: throw IOException("Could not fetch DASH MPD")
            val manifest = DashManifestParser.parse(xml, mpdUrl)
            if (manifest.unsupported != null) throw IOException("DASH manifest unsupported: " + manifest.unsupported)
            val selected =
                manifest.representations.firstOrNull { it.id == videoRepresentationId }
                    ?: throw IOException("Selected DASH representation is no longer available")
            if (!selected.isVideo) {
                val audioOnly = File(tempDir, "dash_audio_" + safeSegmentName(selected.id) + ".m4a")
                val audioResumeSupported = !selected.isSingleFile || selected.byteRanges.isNotEmpty() || selected.sidxUrl != null
                downloadDashRepresentation(
                    selected,
                    audioOnly,
                    tempDir,
                    "audio_" + manifestFingerprint(xml) + "_" + safeSegmentName(selected.id),
                    referer,
                    userAgent,
                    sessionCookieManager,
                    allowGlobalCookieFallback,
                    downloadId,
                )
                val outName = fileName.substringBeforeLast('.') + ".m4a"
                val published = publishFromFile(audioOnly, outName, "audio/mp4")
                val bytes = audioOnly.length()
                tempDir.deleteRecursively()
                completeDownload(downloadId, fileName, published, bytes, audioResumeSupported)
                return
            }

            val videoRep = selected
            val videoFile = File(tempDir, "dash_video_" + safeSegmentName(videoRep.id) + ".mp4")
            var supportsResume = !videoRep.isSingleFile || videoRep.byteRanges.isNotEmpty() || videoRep.sidxUrl != null
            downloadDashRepresentation(
                videoRep,
                videoFile,
                tempDir,
                "video_" + manifestFingerprint(xml) + "_" + safeSegmentName(videoRep.id),
                referer,
                userAgent,
                sessionCookieManager,
                allowGlobalCookieFallback,
                downloadId,
            )

            var audioFile: File? = null
            if (audioRepresentationId.isNotBlank()) {
                val audioRep = manifest.representations.firstOrNull { !it.isVideo && it.id == audioRepresentationId }
                if (audioRep != null) {
                    audioFile = File(tempDir, "dash_audio_" + safeSegmentName(audioRep.id) + ".m4a")
                    supportsResume =
                        supportsResume && (!audioRep.isSingleFile || audioRep.byteRanges.isNotEmpty() || audioRep.sidxUrl != null)
                    downloadDashRepresentation(
                        audioRep,
                        audioFile,
                        tempDir,
                        "audio_" + manifestFingerprint(xml) + "_" + safeSegmentName(audioRep.id),
                        referer,
                        userAgent,
                        sessionCookieManager,
                        allowGlobalCookieFallback,
                        downloadId,
                    )
                }
            }

            val muxed = File(tempDir, "dash_muxed.mp4")
            val muxOk = remuxToMp4(videoFile, audioFile, muxed)
            val source = if (muxOk && muxed.exists() && muxed.length() > 0L) muxed else videoFile
            val outName = fileName.substringBeforeLast('.') + ".mp4"
            val published = publishFromFile(source, outName, "video/mp4")
            val bytes = source.length()
            tempDir.deleteRecursively()
            completeDownload(downloadId, fileName, published, bytes, supportsResume)
        } catch (_: CancellationException) {
            withContext(NonCancellable) {
                if (pausedIds.remove(downloadId)) {
                    repository.updateDownloadStatus(downloadId, "PAUSED")
                } else {
                    tempDir.deleteRecursively()
                    repository.updateDownloadStatus(downloadId, "CANCELLED")
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SalviaDownloads", "Download $downloadId failed: ${e.javaClass.simpleName}: ${e.message?.take(200)}")
            // Keep completed segment files; a user retry can reuse them.
            repository.updateDownloadStatus(downloadId, "FAILED")
        }
    }

    private suspend fun downloadDashRepresentation(
        representation: DashRepresentation,
        target: File,
        staging: File,
        label: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        downloadId: Long,
    ) {
        var rep = representation
        if (rep.sidxUrl != null && rep.sidxRange != null) {
            val indexRange = rep.sidxRange
            val indexBytes =
                fetchHlsBytes(
                    rep.sidxUrl,
                    ManifestSegmentPlanner.ByteRange(indexRange.last - indexRange.first + 1L, indexRange.first),
                    referer,
                    userAgent,
                    sessionCookieManager,
                    allowGlobalCookieFallback,
                )
            val sidx =
                runCatching { SidxParser.parse(indexBytes) }.getOrNull()
                    ?: throw IOException("Invalid DASH sidx index")
            require(sidx.entries.none { it.isSubsegment }) { "Nested DASH sidx references are not supported safely" }
            val urls = mutableListOf<String>()
            val ranges = mutableListOf<LongRange?>()
            if (rep.initRange != null) {
                urls.add(rep.sidxUrl)
                ranges.add(rep.initRange)
            } else if (indexRange.first > 0L) {
                urls.add(rep.sidxUrl)
                ranges.add(0L..(indexRange.first - 1L))
            }
            // ISO 14496-12: the anchor of the first referenced subsegment sits `firstOffset`
            // bytes after the END of the sidx box, which starts at `indexRange.first` — the
            // previous formula added `boxSize` on top of `indexRange.last + 1` and shifted
            // every SegmentBase media window past the real data (corrupt output).
            var cursor = indexRange.first + sidx.boxSize + sidx.firstOffset
            for (entry in sidx.entries) {
                urls.add(rep.sidxUrl)
                ranges.add(cursor..(cursor + entry.size - 1L))
                cursor += entry.size
            }
            rep =
                rep.copy(
                    urls = urls,
                    byteRanges = ranges,
                    isSingleFile = false,
                    sidxUrl = null,
                    sidxRange = null,
                    initRange = null,
                )
        }

        if (rep.isSingleFile && rep.byteRanges.isEmpty()) {
            downloadUrlToFile(
                rep.urls.first(),
                target,
                referer,
                userAgent,
                sessionCookieManager,
                allowGlobalCookieFallback,
            ) { dl, total, speed ->
                repository.updateDownloadProgress(downloadId, dl, total, speed, "DOWNLOADING", supportsResume = true)
            }
            return
        }

        val plan = rep
        val ranges = plan.byteRanges.ifEmpty { List(plan.urls.size) { null } }
        val files = plan.urls.indices.map { File(staging, "dash_" + label + "_" + it + ".part") }

        fun isDone(index: Int): Boolean {
            val range = ranges.getOrNull(index)
            val file = files[index]
            return file.exists() && file.length() > 0L &&
                (range == null || file.length() == range.last - range.first + 1L)
        }
        val stagedBytes = files.indices.filter(::isDone).sumOf { files[it].length() }
        val reporter = ProgressReporter(downloadId, stagedBytes, -1L, supportsResume = true)
        val doneCount =
            java.util.concurrent.atomic
                .AtomicInteger(files.indices.count(::isDone))
        val doneBytes = AtomicLong(stagedBytes)
        val semaphore = Semaphore(DownloadFilePolicy.SEGMENT_CONCURRENCY)
        coroutineScope {
            plan.urls.indices
                .filterNot(::isDone)
                .map { index ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val range = ranges.getOrNull(index)
                            val file = files[index]
                            file.delete()
                            fetchToFile(
                                url = plan.urls[index],
                                range = range?.let { ManifestSegmentPlanner.ByteRange(it.last - it.first + 1L, it.first) },
                                target = file,
                                referer = referer,
                                userAgent = userAgent,
                                sessionCookieManager = sessionCookieManager,
                                allowGlobalCookieFallback = allowGlobalCookieFallback,
                                onBytes = { delta -> reporter.add(delta) },
                            )
                            val count = doneCount.incrementAndGet()
                            val bytes = doneBytes.addAndGet(file.length())
                            reporter.totalBytes =
                                estimateTotal(bytes, count, files.size)
                                    .coerceAtLeast(reporter.downloaded.get())
                        }
                    }
                }.awaitAll()
        }
        reporter.flush()
        if (files.any { !it.exists() || it.length() == 0L }) throw IOException("DASH representation is incomplete")
        FileOutputStream(target, false).use { out ->
            files.forEach { file -> FileInputStream(file).use { it.copyTo(out) } }
        }
    }

    private fun manifestFingerprint(value: String): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .take(12)
            .joinToString("") { byte ->
                (byte.toInt() and 0xff).toString(16).padStart(2, '0')
            }

    private fun safeSegmentName(value: String): String = value.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48).ifBlank { "rep" }

    private suspend fun downloadDashAndMux(
        downloadId: Long,
        fileName: String,
        videoUrl: String,
        audioUrl: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ) {
        val tempDir = chunkDir(downloadId).apply { if (!exists()) mkdirs() }
        try {
            repository.updateDownloadProgress(downloadId, 0L, -1L, 0L, "DOWNLOADING", supportsResume = true)
            val vFile = File(tempDir, "dash_video.mp4")
            val aFile = File(tempDir, "dash_audio.m4a")

            downloadUrlToFile(videoUrl, vFile, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback) { dl, total, spd ->
                repository.updateDownloadProgress(downloadId, dl, total, spd, "DOWNLOADING", supportsResume = true)
            }
            downloadUrlToFile(audioUrl, aFile, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback) { dl, total, spd ->
                repository.updateDownloadProgress(downloadId, dl, total, spd, "DOWNLOADING", supportsResume = true)
            }

            val mp4FileName = fileName.substringBeforeLast('.') + ".mp4"
            val muxedFile = File(tempDir, "dash_muxed.mp4")
            val muxed = remuxToMp4(vFile, aFile, muxedFile)
            val sourceOut = if (muxed && muxedFile.exists() && muxedFile.length() > 0L) muxedFile else vFile

            val published = publishFromFile(sourceOut, mp4FileName, "video/mp4")
            val len = sourceOut.length()
            tempDir.deleteRecursively()
            completeDownload(downloadId, fileName, published, len, supportsResume = true)
        } catch (_: CancellationException) {
            withContext(NonCancellable) {
                if (pausedIds.remove(downloadId)) {
                    repository.updateDownloadStatus(downloadId, "PAUSED")
                } else {
                    tempDir.deleteRecursively()
                    repository.updateDownloadStatus(downloadId, "CANCELLED")
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SalviaDownloads", "Download $downloadId failed: ${e.javaClass.simpleName}: ${e.message?.take(200)}")
            // Partial video/audio files are kept; a retry resumes them with HTTP Range.
            repository.updateDownloadStatus(downloadId, "FAILED")
        } finally {
            // activeJobs is cleared by the central Job completion handler.
        }
    }

    private suspend fun downloadSingleHlsPlaylistToFile(
        downloadId: Long,
        playlistUrl: String,
        targetFile: File,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): HlsTrackDownload {
        val spec = HlsFetchSpec(downloadId, referer, userAgent, sessionCookieManager, allowGlobalCookieFallback)
        val staging = chunkDir(downloadId).apply { if (!exists()) mkdirs() }
        val document = resolveHlsMediaPlaylist(spec, playlistUrl)
        val plan = ManifestSegmentPlanner.parseHls(document.mediaUrl, document.text)
        val estimatedTotalBytes = estimateHlsPlaylistBytes(plan, spec)
        val keyCache = ConcurrentHashMap<String, ByteArray>()
        val prefix = targetFile.nameWithoutExtension + "_" + manifestFingerprint(document.text)
        val initFile = File(staging, prefix + "_hls_init.bin")
        val segmentFiles = plan.segments.map { File(staging, prefix + "_hls_seg_" + it.index + ".bin") }
        val task = HlsPlaylistDownload(spec, plan, segmentFiles, initFile, keyCache)
        ensureHlsInitFile(task)
        downloadHlsSegments(task, estimatedTotalBytes)
        concatenateHlsSegments(initFile, segmentFiles, targetFile)
        return HlsTrackDownload(targetFile.length(), document.derivedAudioUrl)
    }

    private suspend fun resolveHlsMediaPlaylist(
        spec: HlsFetchSpec,
        playlistUrl: String,
    ): HlsMediaDocument {
        var mediaUrl = playlistUrl
        var derivedAudioUrl = ""
        var text = fetchHlsPlaylistText(spec, mediaUrl, "Could not fetch HLS playlist")
        if (text.contains("#EXT-X-STREAM-INF")) {
            val master =
                extractHighestHlsVariant(mediaUrl, text)
                    ?: throw IOException("Could not resolve HLS master playlist")
            mediaUrl = master.first
            derivedAudioUrl = master.second
            text = fetchHlsPlaylistText(spec, mediaUrl, "Could not fetch selected HLS media playlist")
        }
        return HlsMediaDocument(mediaUrl, text, derivedAudioUrl)
    }

    private suspend fun fetchHlsPlaylistText(
        spec: HlsFetchSpec,
        url: String,
        errorMessage: String,
    ): String =
        withRetries {
            fetchText(
                url,
                spec.referer,
                spec.userAgent,
                spec.sessionCookieManager,
                spec.allowGlobalCookieFallback,
            ) ?: throw IOException(errorMessage)
        }

    private suspend fun estimateHlsPlaylistBytes(
        plan: ManifestSegmentPlanner.HlsPlan,
        spec: HlsFetchSpec,
    ): Long {
        // InShot-style size preview: one metadata-only Range: bytes=0-0 on the first
        // segment gives the full segment size, multiplied by the segment count. Byte-range
        // playlists skip it.
        if (plan.segments.any { it.range != null }) return -1L
        return estimateHlsTotalFromFirstSegment(
            firstSegmentUrl =
                plan.segments
                    .firstOrNull()
                    ?.uri
                    .orEmpty(),
            segmentCount = plan.segments.size,
            referer = spec.referer,
            userAgent = spec.userAgent,
            sessionCookieManager = spec.sessionCookieManager,
            allowGlobalCookieFallback = spec.allowGlobalCookieFallback,
        )
    }

    private suspend fun ensureHlsInitFile(task: HlsPlaylistDownload) {
        val initUri = task.plan.initUri ?: return
        if (task.initFile.exists() && task.initFile.length() > 0L) return
        val initKey = task.plan.initKey
        val initDecryption = initKey?.let { hlsInitDecryption(it, task.spec, task.keyCache) }
        fetchToFile(
            url = initUri,
            range = task.plan.initRange,
            target = task.initFile,
            referer = task.spec.referer,
            userAgent = task.spec.userAgent,
            sessionCookieManager = task.spec.sessionCookieManager,
            allowGlobalCookieFallback = task.spec.allowGlobalCookieFallback,
            aesKey = initDecryption?.first,
            aesIv = initDecryption?.second,
        )
    }

    private suspend fun hlsInitDecryption(
        initKey: ManifestSegmentPlanner.HlsKey,
        spec: HlsFetchSpec,
        keyCache: ConcurrentHashMap<String, ByteArray>,
    ): Pair<ByteArray, ByteArray> {
        // RFC 8216 §4.3.2.5: an encrypted EXT-X-MAP section must carry an explicit IV.
        if (initKey.ivHex.isBlank()) throw NonRetryableDownloadException("Encrypted HLS init section without IV")
        val keyBytes = hlsKeyBytes(initKey, spec, keyCache)
        return keyBytes to hexToBytes(initKey.ivHex)
    }

    private suspend fun hlsKeyBytes(
        key: ManifestSegmentPlanner.HlsKey,
        spec: HlsFetchSpec,
        keyCache: ConcurrentHashMap<String, ByteArray>,
    ): ByteArray {
        if (key.method != "AES-128") throw NonRetryableDownloadException("Unsupported HLS key method")
        return keyCache[key.uri] ?: fetchHlsKey(spec, key.uri).also { keyCache[key.uri] = it }
    }

    private suspend fun fetchHlsKey(
        spec: HlsFetchSpec,
        uri: String,
    ): ByteArray {
        val bytes =
            withRetries {
                fetchBytes(
                    uri,
                    spec.referer,
                    spec.userAgent,
                    spec.sessionCookieManager,
                    spec.allowGlobalCookieFallback,
                ) ?: throw IOException("Could not fetch HLS AES-128 key")
            }
        if (bytes.size != AES_128_KEY_BYTES) {
            throw NonRetryableDownloadException("Invalid AES-128 HLS key length")
        }
        return bytes
    }

    private suspend fun hlsSegmentDecryption(
        segment: ManifestSegmentPlanner.HlsSegment,
        spec: HlsFetchSpec,
        keyCache: ConcurrentHashMap<String, ByteArray>,
    ): Pair<ByteArray, ByteArray>? {
        val key = segment.key ?: return null
        val keyBytes = hlsKeyBytes(key, spec, keyCache)
        val iv = if (key.ivHex.isNotBlank()) hexToBytes(key.ivHex) else sequenceIv(segment.sequence)
        return keyBytes to iv
    }

    private fun isHlsSegmentDone(
        segment: ManifestSegmentPlanner.HlsSegment,
        out: File,
    ): Boolean {
        if (!out.exists() || out.length() <= 0L) return false
        val expectedRangeLength = segment.range?.length
        return expectedRangeLength == null || segment.key != null || out.length() == expectedRangeLength
    }

    private suspend fun downloadHlsSegments(
        task: HlsPlaylistDownload,
        estimatedTotalBytes: Long,
    ) {
        val segments = task.plan.segments
        val doneIndices = segments.indices.filter { isHlsSegmentDone(segments[it], task.segmentFiles[it]) }
        val stagedBytes =
            (if (task.initFile.exists()) task.initFile.length() else 0L) +
                doneIndices.sumOf { task.segmentFiles[it].length() }
        val knownTotal = estimatedTotalBytes.takeIf { it > 0L } ?: -1L
        val storageBudget =
            knownTotal.takeIf { it > 0L }
                ?: estimateTotal(stagedBytes, doneIndices.size, segments.size)
        ensureStorageFor(storageBudget, stagedBytes)
        val reporter = ProgressReporter(task.spec.downloadId, stagedBytes, knownTotal, supportsResume = true)
        if (knownTotal > 0L) {
            repository.updateDownloadProgress(
                task.spec.downloadId,
                stagedBytes,
                knownTotal,
                0L,
                "DOWNLOADING",
                supportsResume = true,
            )
        }
        val completedSegments =
            java.util.concurrent.atomic
                .AtomicInteger(doneIndices.size)
        val completedBytes = AtomicLong(doneIndices.sumOf { task.segmentFiles[it].length() })
        val semaphore = Semaphore(DownloadFilePolicy.SEGMENT_CONCURRENCY)
        // Continuous worker pool: a slow segment no longer stalls a whole batch.
        coroutineScope {
            segments.indices
                .filterNot { isHlsSegmentDone(segments[it], task.segmentFiles[it]) }
                .map { index ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            downloadHlsSegment(task, index, reporter, completedSegments, completedBytes)
                        }
                    }
                }.awaitAll()
        }
        reporter.flush()
        if (task.segmentFiles.any { !it.exists() || it.length() == 0L }) {
            throw IOException("HLS download is incomplete")
        }
    }

    private suspend fun downloadHlsSegment(
        task: HlsPlaylistDownload,
        index: Int,
        reporter: ProgressReporter,
        completedSegments: java.util.concurrent.atomic.AtomicInteger,
        completedBytes: AtomicLong,
    ) {
        val segment = task.plan.segments[index]
        val out = task.segmentFiles[index]
        out.delete()
        val decryption = hlsSegmentDecryption(segment, task.spec, task.keyCache)
        val written =
            fetchToFile(
                url = segment.uri,
                range = segment.range,
                target = out,
                referer = task.spec.referer,
                userAgent = task.spec.userAgent,
                sessionCookieManager = task.spec.sessionCookieManager,
                allowGlobalCookieFallback = task.spec.allowGlobalCookieFallback,
                aesKey = decryption?.first,
                aesIv = decryption?.second,
                onBytes = { delta -> reporter.add(delta) },
            )
        if (written <= 0L) throw IOException("Empty HLS segment")
        val doneCount = completedSegments.incrementAndGet()
        val doneBytes = completedBytes.addAndGet(out.length())
        val runningEstimate = estimateTotal(doneBytes, doneCount, task.plan.segments.size)
        if (runningEstimate > 0L) {
            reporter.totalBytes = runningEstimate.coerceAtLeast(reporter.downloaded.get())
        }
    }

    private fun concatenateHlsSegments(
        initFile: File,
        segmentFiles: List<File>,
        targetFile: File,
    ) {
        FileOutputStream(targetFile, false).use { output ->
            if (initFile.exists()) FileInputStream(initFile).use { it.copyTo(output) }
            segmentFiles.forEach { file ->
                FileInputStream(file).use { input -> input.copyTo(output) }
            }
        }
    }

    /** Extrapolates a manifest's total size from the segments finished so far. */
    private fun estimateTotal(
        doneBytes: Long,
        doneSegments: Int,
        totalSegments: Int,
    ): Long = if (doneSegments < 2 || totalSegments <= 0) -1L else doneBytes / doneSegments * totalSegments

    /** Small manifest side resources only (sidx indexes); never used for media segments. */
    private fun fetchHlsBytes(
        url: String,
        range: ManifestSegmentPlanner.ByteRange?,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): ByteArray {
        val builder = Request.Builder().url(url).header("User-Agent", userAgent)
        if (referer.isNotBlank()) builder.header("Referer", referer)
        if (range != null) builder.header("Range", "bytes=" + range.offset + "-" + (range.offset + range.length - 1L))
        executeWithProfileCookies(builder.build(), sessionCookieManager, allowGlobalCookieFallback).use { response ->
            validateSegmentResponse(response, range)
            val body = response.body ?: throw IOException("Empty HLS response")
            val bytes = readCapped(body, MAX_INDEX_BYTES)
            if (range != null && bytes.size.toLong() != range.length) throw IOException("Truncated HLS byte range")
            return bytes
        }
    }

    private fun validateSegmentResponse(
        response: okhttp3.Response,
        range: ManifestSegmentPlanner.ByteRange?,
    ) {
        if (range == null) {
            if (response.code != 200) {
                if (response.isSuccessful) {
                    throw NonRetryableDownloadException("Expected complete HLS/DASH response, got HTTP " + response.code)
                }
                throw HttpStatusException(response.code)
            }
        } else {
            if (response.code != 206) {
                if (response.isSuccessful) throw NonRetryableDownloadException("HLS byte-range request was not honored")
                throw HttpStatusException(response.code)
            }
            // The satisfied range must cover exactly the requested bytes; a loose match
            // let a longer or shorter range masquerade as this segment.
            val exact =
                RangeResponseParser.isExactRange(
                    response.header("Content-Range"),
                    range.offset,
                    range.offset + range.length - 1L,
                )
            if (!exact) throw NonRetryableDownloadException("Unexpected HLS Content-Range")
        }
    }

    /**
     * Streams one segment/resource (optionally a byte range) to [target] through a temp file
     * that is atomically renamed. AES-128 segments are decrypted on the fly, so no segment is
     * ever held in memory as a whole. Transient failures are retried with backoff.
     */
    private suspend fun fetchToFile(
        url: String,
        range: ManifestSegmentPlanner.ByteRange?,
        target: File,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        aesKey: ByteArray? = null,
        aesIv: ByteArray? = null,
        onBytes: suspend (Long) -> Unit = {},
    ): Long =
        withRetries {
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.delete()
            val builder = Request.Builder().url(url).header("User-Agent", userAgent)
            if (referer.isNotBlank()) builder.header("Referer", referer)
            if (range != null) builder.header("Range", "bytes=" + range.offset + "-" + (range.offset + range.length - 1L))
            var received = 0L
            try {
                executeWithProfileCookies(builder.build(), sessionCookieManager, allowGlobalCookieFallback).use { response ->
                    validateSegmentResponse(response, range)
                    val body = response.body ?: throw IOException("Empty segment response")
                    val cipher =
                        if (aesKey != null && aesIv != null) {
                            Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                                init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), IvParameterSpec(aesIv))
                            }
                        } else {
                            null
                        }
                    FileOutputStream(tmp).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                if (cipher != null) {
                                    cipher.update(buffer, 0, n)?.let { output.write(it) }
                                } else {
                                    output.write(buffer, 0, n)
                                }
                                received += n
                                onBytes(n.toLong())
                                currentCoroutineContext().ensureActive()
                            }
                        }
                        if (cipher != null) {
                            val tail =
                                try {
                                    cipher.doFinal()
                                } catch (e: java.security.GeneralSecurityException) {
                                    throw IOException("HLS AES-128 decryption failed; refusing to save encrypted bytes", e)
                                }
                            output.write(tail)
                        }
                    }
                }
                if (range != null && received != range.length) throw IOException("Truncated segment byte range")
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw IOException("Could not atomically finalize segment")
                }
                received
            } catch (e: Throwable) {
                tmp.delete()
                if (received > 0L) runCatching { onBytes(-received) }
                throw e
            }
        }

    /**
     * Remuxes downloaded video (and optional separate audio) into a clean, universally playable MP4
     * using Android's native MediaExtractor + MediaMuxer without re-encoding.
     */
    private fun remuxToMp4(
        videoInput: File,
        audioInput: File?,
        outputMp4: File,
    ): Boolean {
        // InShot-grade native remux when FFmpegKit is linked; silent fallback otherwise.
        if (TurboMuxer.remux(videoInput, audioInput, outputMp4)) return true
        var muxer: MediaMuxer? = null
        val videoExtractor = MediaExtractor()
        val audioExtractor = if (audioInput != null && audioInput.exists()) MediaExtractor() else null
        val muxed =
            try {
                videoExtractor.setDataSource(videoInput.absolutePath)
                muxer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val trackMap = mutableListOf<Triple<MediaExtractor, Int, Int>>()
                var maxBufSize = 512 * 1024
                maxBufSize = selectVideoTracks(videoExtractor, audioExtractor, muxer, trackMap, maxBufSize)
                maxBufSize = addAudioTracks(audioExtractor, audioInput, muxer, trackMap, maxBufSize)
                if (trackMap.isEmpty()) {
                    false
                } else {
                    muxer.start()
                    val sink = MuxSink(muxer, ByteBuffer.allocate(maxBufSize), MediaCodec.BufferInfo())
                    pumpMuxTracks(videoExtractor, audioExtractor, trackMap, sink)
                    muxer.stop()
                    true
                }
            } catch (_: Exception) {
                false
            } finally {
                runCatching { muxer?.release() }
                runCatching { videoExtractor.release() }
                runCatching { audioExtractor?.release() }
            }
        return muxed
    }

    private fun selectVideoTracks(
        videoExtractor: MediaExtractor,
        audioExtractor: MediaExtractor?,
        muxer: MediaMuxer,
        trackMap: MutableList<Triple<MediaExtractor, Int, Int>>,
        initialMaxBufSize: Int,
    ): Int {
        var maxBufSize = initialMaxBufSize
        for (i in 0 until videoExtractor.trackCount) {
            val format = videoExtractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("video/") || (audioExtractor == null && mime.startsWith("audio/"))) {
                videoExtractor.selectTrack(i)
                val dstTrack = muxer.addTrack(format)
                trackMap.add(Triple(videoExtractor, i, dstTrack))
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufSize = maxOf(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
        }
        return maxBufSize
    }

    private fun addAudioTracks(
        audioExtractor: MediaExtractor?,
        audioInput: File?,
        muxer: MediaMuxer,
        trackMap: MutableList<Triple<MediaExtractor, Int, Int>>,
        initialMaxBufSize: Int,
    ): Int {
        if (audioExtractor == null || audioInput == null) return initialMaxBufSize
        var maxBufSize = initialMaxBufSize
        audioExtractor.setDataSource(audioInput.absolutePath)
        for (i in 0 until audioExtractor.trackCount) {
            val format = audioExtractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                audioExtractor.selectTrack(i)
                val dstTrack = muxer.addTrack(format)
                trackMap.add(Triple(audioExtractor, i, dstTrack))
                if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                    maxBufSize = maxOf(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                }
            }
        }
        return maxBufSize
    }

    private fun pumpMuxTracks(
        videoExtractor: MediaExtractor,
        audioExtractor: MediaExtractor?,
        trackMap: List<Triple<MediaExtractor, Int, Int>>,
        sink: MuxSink,
    ) {
        // Video and audio samples are interleaved by presentation timestamp. HLS segments are
        // concatenated into one raw stream and many servers restart each segment's MPEG-TS
        // timestamps at zero; MediaMuxer rejects a backward timestamp, so each track is
        // rebased on discontinuity (the reference engine's FFmpeg "-c copy" does the same).
        val videoDstBySrc = trackMap.filter { it.first === videoExtractor }.associate { it.second to it.third }
        val pumps = mutableListOf(MuxPump(videoExtractor, videoDstBySrc))
        if (audioExtractor != null) {
            val audioDstBySrc = trackMap.filter { it.first === audioExtractor }.associate { it.second to it.third }
            pumps.add(MuxPump(audioExtractor, audioDstBySrc))
        }
        while (true) {
            val active = pumps.filter { it.hasSample() }.minByOrNull { it.currentTimeUs } ?: break
            active.writeCurrent(sink.muxer, sink.buffer, sink.bufferInfo)
            active.advance()
        }
    }

    /**
     * Reads one extractor's selected tracks in timestamp order. A timestamp that goes backward
     * on one track (segment boundary reset) is shifted after the last written sample of that
     * track, so the muxer always receives a monotonic timeline.
     */
    private class MuxPump(
        private val extractor: MediaExtractor,
        private val dstBySrc: Map<Int, Int>,
    ) {
        private val offsets = mutableMapOf<Int, Long>()
        private val lastRawUs = mutableMapOf<Int, Long>()
        private val lastOutUs = mutableMapOf<Int, Long>()
        private var sourceTrack = -1
        var currentTimeUs: Long = Long.MAX_VALUE
            private set

        init {
            advance()
        }

        fun hasSample(): Boolean = sourceTrack >= 0

        fun advance() {
            while (true) {
                val track = extractor.sampleTrackIndex
                if (track < 0) {
                    sourceTrack = -1
                    currentTimeUs = Long.MAX_VALUE
                    return
                }
                if (track !in dstBySrc) {
                    extractor.advance()
                    continue
                }
                val raw = extractor.sampleTime.coerceAtLeast(0L)
                val previousRaw = lastRawUs[track]
                val previousOut = lastOutUs[track]
                if (previousRaw != null && previousOut != null && raw < previousRaw) {
                    val rebased = previousOut + TIMESTAMP_GAP_US
                    offsets[track] = rebased - raw
                }
                lastRawUs[track] = raw
                val shifted = raw + (offsets[track] ?: 0L)
                lastOutUs[track] = shifted
                sourceTrack = track
                currentTimeUs = shifted
                return
            }
        }

        fun writeCurrent(
            muxer: MediaMuxer,
            buffer: ByteBuffer,
            info: MediaCodec.BufferInfo,
        ) {
            val dstTrack = dstBySrc[sourceTrack] ?: return
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) return
            info.offset = 0
            info.size = size
            info.presentationTimeUs = currentTimeUs
            @Suppress("WrongConstant")
            info.flags = extractor.sampleFlags
            muxer.writeSampleData(dstTrack, buffer, info)
        }
    }

    /**
     * Size preview learned with a single one-byte range request on the first segment.
     * Returns -1 when the server does not answer with a usable Content-Range.
     */
    @Suppress("LongParameterList")
    private fun estimateHlsTotalFromFirstSegment(
        firstSegmentUrl: String,
        segmentCount: Int,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): Long {
        if (firstSegmentUrl.isBlank() || segmentCount <= 0) return -1L
        return runCatching {
            val request =
                Request
                    .Builder()
                    .url(firstSegmentUrl)
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=0-0")
                    .apply { if (referer.isNotBlank()) header("Referer", referer) }
                    .build()
            executeWithProfileCookies(request, sessionCookieManager, allowGlobalCookieFallback).use { response ->
                if (response.code != HTTP_PARTIAL_CONTENT) return@use -1L
                val parsed = RangeResponseParser.parse(response.header("Content-Range")) ?: return@use -1L
                val segmentBytes = parsed.totalBytes
                if (segmentBytes <= 0L) return@use -1L
                SizeEstimatePolicy.estimateFromSegment(segmentBytes, segmentCount)
            }
        }.getOrDefault(-1L)
    }

    /** Result of [probeRangeSupport]: total size, range support and an If-Range validator. */
    private data class RangeProbe(
        val totalBytes: Long,
        val rangesUsable: Boolean,
        val validator: String?,
    )

    private fun probeRangeSupport(
        url: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): RangeProbe {
        val noSupport = RangeProbe(-1L, false, null)
        return runCatching {
            val req =
                Request
                    .Builder()
                    .url(url)
                    .get()
                    .header("User-Agent", userAgent)
                    .header("Range", "bytes=0-0")
                    .apply { if (referer.isNotBlank()) header("Referer", referer) }
                    .build()
            executeWithProfileCookies(req, sessionCookieManager, allowGlobalCookieFallback).use { resp ->
                if (resp.code != 206) return@use noSupport
                val parsedRange =
                    RangeResponseParser.parse(resp.header("Content-Range")) ?: return@use noSupport
                if (parsedRange.start != 0L || parsedRange.end != 0L) return@use noSupport
                val total = parsedRange.totalBytes
                val bodySize = resp.body?.let { readCapped(it, 1024L).size } ?: return@use noSupport
                if (bodySize != 1) return@use noSupport
                // RFC 9110 If-Range validator: prefer the ETag, fall back to Last-Modified.
                val validator =
                    resp.header("ETag")?.takeIf { it.isNotBlank() }
                        ?: resp.header("Last-Modified")?.takeIf { it.isNotBlank() }
                RangeProbe(total, total > 0L, validator)
            }
        }.getOrDefault(noSupport)
    }

    // --- Transfer infrastructure -------------------------------------------------------------

    /** Throttled, thread-safe progress publisher shared by every parallel connection. */
    private inner class ProgressReporter(
        private val downloadId: Long,
        initialBytes: Long,
        @Volatile var totalBytes: Long,
        private val supportsResume: Boolean,
    ) {
        val downloaded = AtomicLong(initialBytes)
        private val lastReportAt = AtomicLong(System.currentTimeMillis())
        private val lastReportBytes = AtomicLong(initialBytes)

        @Volatile
        private var smoothedSpeed = 0L

        fun reset(bytes: Long) {
            downloaded.set(bytes)
            lastReportBytes.set(bytes)
        }

        suspend fun add(delta: Long) {
            val current = downloaded.addAndGet(delta)
            val now = System.currentTimeMillis()
            val last = lastReportAt.get()
            if (now - last < PROGRESS_INTERVAL_MS || !lastReportAt.compareAndSet(last, now)) return
            val previous = lastReportBytes.getAndSet(current)
            val instant = DownloadFilePolicy.speedBytesPerSecond(current - previous, now - last)
            // Exponential smoothing keeps the displayed speed and ETA from jumping around.
            smoothedSpeed = if (smoothedSpeed == 0L) instant else (smoothedSpeed * 6L + instant * 4L) / 10L
            publish(current)
        }

        suspend fun flush() = publish(downloaded.get())

        private suspend fun publish(current: Long) {
            repository.updateDownloadProgress(
                id = downloadId,
                downloaded = current.coerceAtLeast(0L),
                total = totalBytes,
                speedBytesPerSec = smoothedSpeed.coerceAtLeast(0L),
                status = "DOWNLOADING",
                supportsResume = supportsResume,
            )
        }
    }

    /** Retries transient failures with exponential backoff and jitter; never retries cancellation. */
    private suspend fun <T> withRetries(block: suspend (attempt: Int) -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block(attempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt++
                if (attempt >= DownloadFilePolicy.MAX_ATTEMPTS || !DownloadFilePolicy.isRetryable(e)) throw e
                delay(DownloadFilePolicy.retryDelayMs(attempt - 1, Random.nextLong(0L, 400L)))
            }
        }
    }

    private suspend fun copyWithProgress(
        input: java.io.InputStream,
        output: OutputStream,
        reporter: ProgressReporter,
    ) {
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            output.write(buffer, 0, count)
            reporter.add(count.toLong())
            // Pause/cancel takes effect immediately instead of after the whole stream.
            currentCoroutineContext().ensureActive()
        }
    }

    /** Fails fast, before any transfer, when the device cannot hold the finished download. */
    private fun ensureStorageFor(
        totalBytes: Long,
        alreadyStaged: Long,
    ) {
        val available = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrDefault(-1L)
        if (!DownloadFilePolicy.hasEnoughSpace(available, totalBytes, alreadyStaged)) {
            throw InsufficientStorageException(
                DownloadFilePolicy.requiredBytesFor(totalBytes, alreadyStaged),
                available,
            )
        }
    }

    private fun readCapped(
        body: okhttp3.ResponseBody,
        maxBytes: Long,
    ): ByteArray {
        val declared = body.contentLength()
        if (declared > maxBytes) throw NonRetryableDownloadException("Response exceeds $maxBytes bytes")
        body.byteStream().use { input ->
            val out = java.io.ByteArrayOutputStream(if (declared in 1..maxBytes) declared.toInt() else 8 * 1024)
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > maxBytes) throw NonRetryableDownloadException("Response exceeds $maxBytes bytes")
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }
    }

    private data class PublishedFile(
        val uri: String,
        val displayName: String,
    )

    /**
     * Publishes a finished file. On Android 10+ it is written to the shared Downloads
     * collection with IS_PENDING so other apps never see a partial file, and a failed write
     * removes the pending row. Older versions write to app-specific storage with a unique
     * name and expose it through FileProvider (never a file:// URI).
     */
    private fun publishFile(
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit,
    ): PublishedFile {
        val resolvedMime =
            DownloadFilePolicy.outputMimeType(mimeType, fileName).let {
                if (it == "*/*") "application/octet-stream" else it
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_FOLDER")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
            val uri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull()
            if (uri != null) {
                try {
                    val stream = resolver.openOutputStream(uri) ?: throw IOException("Cannot open MediaStore output")
                    stream.use(writer)
                    resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                    val finalName =
                        runCatching {
                            resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            }
                        }.getOrNull() ?: fileName
                    return PublishedFile(uri.toString(), finalName)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    if (e is CancellationException) throw e
                    // Fall back to app-specific storage below.
                }
            }
        }
        val root =
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(context.filesDir, "downloads")
        val dir = File(root, DOWNLOAD_FOLDER).apply { if (!exists()) mkdirs() }
        val finalName = DownloadFilePolicy.uniqueFileName(fileName) { File(dir, it).exists() }
        val file = File(dir, finalName)
        try {
            FileOutputStream(file).use(writer)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        return PublishedFile(DownloadFileAccess.shareableUriForFile(context, file).toString(), finalName)
    }

    private fun publishFromFile(
        source: File,
        fileName: String,
        mimeType: String,
    ): PublishedFile =
        publishFile(fileName, mimeType) { output ->
            FileInputStream(source).use { input -> input.copyTo(output, 64 * 1024) }
        }

    private suspend fun completeDownload(
        downloadId: Long,
        requestedName: String,
        published: PublishedFile,
        bytes: Long,
        supportsResume: Boolean,
    ) {
        if (published.displayName.isNotBlank() && published.displayName != requestedName) {
            repository.updateDownloadFileName(downloadId, published.displayName)
        }
        repository.updateDownloadProgress(
            id = downloadId,
            downloaded = bytes,
            total = bytes,
            speedBytesPerSec = 0L,
            status = "COMPLETED",
            localUri = published.uri,
            supportsResume = supportsResume,
        )
    }

    private suspend fun downloadUrlToFile(
        url: String,
        file: File,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
        onProgress: suspend (Long, Long, Long) -> Unit,
    ) {
        withRetries {
            val existing = if (file.exists()) file.length() else 0L
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .apply {
                        if (referer.isNotBlank()) header("Referer", referer)
                        if (existing > 0L) header("Range", "bytes=$existing-")
                    }.build()
            executeWithProfileCookies(req, sessionCookieManager, allowGlobalCookieFallback).use { resp ->
                if (existing > 0L && resp.code == 416) {
                    // Already complete when the server reports exactly the staged size.
                    val total =
                        resp
                            .header("Content-Range")
                            .orEmpty()
                            .substringAfter('/', "")
                            .toLongOrNull()
                    if (total != null && total == existing) return@withRetries
                    file.delete()
                    throw IOException("Stale partial file discarded")
                }
                val append =
                    existing > 0L && resp.code == 206 &&
                        RangeResponseParser.resumesFrom(resp.header("Content-Range"), existing)
                if (existing > 0L && !append && DownloadFilePolicy.isGoneResumeError(resp.code)) {
                    file.delete()
                    throw IOException("Stale partial file discarded (HTTP ${resp.code})")
                }
                if (!append && !resp.isSuccessful) throw HttpStatusException(resp.code)
                if (!append && resp.code == 206) throw NonRetryableDownloadException("Unexpected partial response")
                val body = resp.body ?: throw IOException("Empty response body")
                val contentLength = body.contentLength()
                val start = if (append) existing else 0L
                val total = if (contentLength > 0L) start + contentLength else -1L
                if (!append) ensureStorageFor(total, 0L)
                var dl = start
                var lastTime = System.currentTimeMillis()
                var lastBytes = dl
                FileOutputStream(file, append).use { out ->
                    val buf = ByteArray(64 * 1024)
                    body.byteStream().use { input ->
                        while (true) {
                            val r = input.read(buf)
                            if (r == -1) break
                            out.write(buf, 0, r)
                            dl += r
                            val now = System.currentTimeMillis()
                            val dt = now - lastTime
                            if (dt >= PROGRESS_INTERVAL_MS) {
                                val spd = DownloadFilePolicy.speedBytesPerSecond(dl - lastBytes, dt)
                                lastTime = now
                                lastBytes = dl
                                onProgress(dl, total, spd)
                            }
                            currentCoroutineContext().ensureActive()
                        }
                    }
                }
                if (total > 0L && file.length() != total) {
                    throw IOException("Incomplete transfer: ${file.length()} of $total bytes")
                }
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

    private fun hexToBytes(hex: String): ByteArray {
        val padded = hex.padStart(32, '0').takeLast(32)
        return ByteArray(16) { i ->
            padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun fetchText(
        url: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): String? =
        runCatching {
            val cookie = resolveCookieHeader(url, sessionCookieManager, allowGlobalCookieFallback)
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .apply {
                        if (referer.isNotBlank()) header("Referer", referer)
                        if (cookie.isNotBlank()) header("Cookie", cookie)
                    }.build()
            executeWithProfileCookies(req, sessionCookieManager, allowGlobalCookieFallback).use { resp ->
                if (resp.isSuccessful) {
                    resp.body?.let { body ->
                        val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                        String(readCapped(body, MAX_MANIFEST_BYTES), charset)
                    }
                } else {
                    null
                }
            }
        }.getOrNull()

    private fun fetchBytes(
        url: String,
        referer: String,
        userAgent: String,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): ByteArray? =
        runCatching {
            val cookie = resolveCookieHeader(url, sessionCookieManager, allowGlobalCookieFallback)
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("User-Agent", userAgent)
                    .apply {
                        if (referer.isNotBlank()) header("Referer", referer)
                        if (cookie.isNotBlank()) header("Cookie", cookie)
                    }.build()
            executeWithProfileCookies(req, sessionCookieManager, allowGlobalCookieFallback).use { resp ->
                if (resp.isSuccessful) resp.body?.let { readCapped(it, MAX_KEY_BYTES) } else null
            }
        }.getOrNull()

    /**
     * Picks the best HLS variant: highest resolution first, then highest bandwidth, so a
     * high-bitrate low-resolution rendition never wins over real HD. The returned pair is
     * (variant URL, paired audio rendition URL). A master playlist that keeps video and
     * audio in separate renditions (#EXT-X-MEDIA:TYPE=AUDIO) yields the audio URL of the
     * selected variant's AUDIO group, or "" when the variant already carries its sound.
     */
    private data class HlsVariantCandidate(
        val height: Int,
        val bandwidth: Long,
        val url: String,
        val audioUrl: String,
    )

    private data class ParsedHlsVariant(
        val nextIndex: Int,
        val candidate: HlsVariantCandidate?,
    )

    private fun extractHighestHlsVariant(
        masterUrl: String,
        text: String,
    ): Pair<String, String>? {
        val base = Uri.parse(masterUrl)
        val lines = text.lines().map { it.trim() }
        val audioGroups = parseHlsAudioGroups(base, lines)
        var best: HlsVariantCandidate? = null
        var index = 0
        while (index < lines.size) {
            val parsed = parseHlsVariantAt(base, lines, index, audioGroups)
            if (parsed == null) {
                index++
            } else {
                val candidate = parsed.candidate
                if (candidate != null && isBetterHlsVariant(candidate, best)) best = candidate
                index = parsed.nextIndex
            }
        }
        return best?.let { it.url to it.audioUrl }
    }

    private fun isBetterHlsVariant(
        candidate: HlsVariantCandidate,
        best: HlsVariantCandidate?,
    ): Boolean =
        best == null ||
            candidate.height > best.height ||
            (candidate.height == best.height && candidate.bandwidth >= best.bandwidth)

    private fun parseHlsVariantAt(
        base: Uri,
        lines: List<String>,
        start: Int,
        audioGroups: Map<String, String>,
    ): ParsedHlsVariant? {
        if (!lines[start].startsWith("#EXT-X-STREAM-INF:")) return null
        val attrs = lines[start].removePrefix("#EXT-X-STREAM-INF:")
        val bandwidth = HlsVariantPolicy.bandwidthFor(attrs)
        // Selection keeps the 2.3.0 rule: a variant without a stated height must not
        // outrank one with a real resolution; the 720 label default is for display only.
        val height = HlsVariantPolicy.heightForAttributes(attrs, fallback = 0)
        var next = start + 1
        while (next < lines.size && (lines[next].isBlank() || lines[next].startsWith("#"))) next++
        val url = if (next < lines.size) resolveUrl(base, lines[next]) else null
        val audioGroup = hlsAttribute(attrs, "AUDIO")
        val audioUrl = audioGroup?.let(audioGroups::get).orEmpty()
        val candidate = url?.let { HlsVariantCandidate(height, bandwidth, it, audioUrl) }
        return ParsedHlsVariant(next, candidate)
    }

    private fun parseHlsAudioGroups(
        base: Uri,
        lines: List<String>,
    ): Map<String, String> {
        val audioGroups = mutableMapOf<String, String>()
        lines
            .filter { it.startsWith("#EXT-X-MEDIA:") && it.contains("TYPE=AUDIO", ignoreCase = true) }
            .forEach { line ->
                val attrs = line.removePrefix("#EXT-X-MEDIA:")
                recordHlsAudioGroup(audioGroups, base, attrs)
            }
        return audioGroups
    }

    private fun recordHlsAudioGroup(
        audioGroups: MutableMap<String, String>,
        base: Uri,
        attrs: String,
    ) {
        val groupId = hlsAttribute(attrs, "GROUP-ID")
        val uri = hlsAttribute(attrs, "URI")
        if (groupId.isNullOrBlank() || uri.isNullOrBlank()) return
        val resolved = resolveUrl(base, uri)
        if (attrs.contains("DEFAULT=YES", ignoreCase = true)) {
            audioGroups[groupId] = resolved
        } else {
            audioGroups.putIfAbsent(groupId, resolved)
        }
    }

    private fun hlsAttribute(
        attrs: String,
        name: String,
    ): String? = Regex(name + "=\"([^\"]+)\"").find(attrs)?.groupValues?.getOrNull(1)

    private fun resolveUrl(
        base: Uri,
        relative: String,
    ): String {
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return runCatching {
            java.net
                .URI(base.toString())
                .resolve(relative)
                .toString()
        }.getOrDefault(relative)
    }

    private fun mediaPipeline(
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): MediaRequestPipeline =
        ProfileRequestPipeline(client) { url ->
            resolveCookieHeader(url, sessionCookieManager, allowGlobalCookieFallback)
        }

    /**
     * Resolve cookies from the selected browser profile for every redirect hop through the
     * shared media request pipeline (per-hop cookies, harvested headers, UA fallback).
     */
    private fun executeWithProfileCookies(
        initialRequest: Request,
        sessionCookieManager: CookieManager?,
        allowGlobalCookieFallback: Boolean,
    ): okhttp3.Response = mediaPipeline(sessionCookieManager, allowGlobalCookieFallback).execute(initialRequest)

    private fun resolveCookieHeader(
        url: String,
        sessionCookieManager: CookieManager?,
        allowGlobalFallback: Boolean,
    ): String {
        val manager = sessionCookieManager ?: if (allowGlobalFallback) CookieManager.getInstance() else return ""
        return runCatching { manager.getCookie(url).orEmpty() }.getOrDefault("")
    }

    private fun chunkDir(downloadId: Long): File = File(context.filesDir, "salvia_download_staging/$downloadId")

    private fun sanitizeFileName(
        rawName: String,
        quality: MediaQualityOption,
    ): String {
        val ext =
            when {
                quality.isHls || quality.isDash -> {
                    if (quality.mimeType.startsWith("audio/") ||
                        (quality.resolutionHeight == 0 && quality.label.contains("audio", ignoreCase = true))
                    ) {
                        "m4a"
                    } else {
                        "mp4"
                    }
                }

                quality.format.equals("WEBM", true) -> {
                    "webm"
                }

                quality.format.equals("M4A", true) -> {
                    "m4a"
                }

                quality.format.equals("MP3", true) -> {
                    "mp3"
                }

                quality.format.equals(
                    "JPG",
                    true,
                ) || quality.format.equals("JPEG", true) || quality.mimeType.equals("image/jpeg", true) -> {
                    "jpg"
                }

                quality.format.equals("PNG", true) || quality.mimeType.equals("image/png", true) -> {
                    "png"
                }

                quality.format.equals("WEBP", true) || quality.mimeType.equals("image/webp", true) -> {
                    "webp"
                }

                quality.format.equals("GIF", true) || quality.mimeType.equals("image/gif", true) -> {
                    "gif"
                }

                quality.format.equals("MP4", true) || quality.mimeType.startsWith("video/") -> {
                    "mp4"
                }

                quality.format.isNotBlank() && quality.format.length <= 5 &&
                    quality.format.all { it.isLetterOrDigit() } -> {
                    quality.format.lowercase()
                }

                else -> {
                    "mp4"
                }
            }
        return DownloadFilePolicy.sanitizeFileName(
            rawName = rawName,
            defaultExtension = ext,
            fallbackBase = "salvia_video_${System.currentTimeMillis()}",
        )
    }

    private data class LiveDownloadSpec(
        val downloadId: Long,
        val fileName: String,
        val playlistUrl: String,
        val audioPlaylistUrl: String,
        val referer: String,
        val userAgent: String,
        val sessionCookieManager: CookieManager?,
        val allowGlobalCookieFallback: Boolean,
        val route: LiveHlsRecorder.HlsRoute?,
    )

    private companion object {
        const val DOWNLOAD_FOLDER = DownloadFileAccess.DOWNLOAD_FOLDER
        const val PROGRESS_INTERVAL_MS = 500L
        const val MAX_MANIFEST_BYTES = 16L * 1024L * 1024L
        const val MAX_INDEX_BYTES = 16L * 1024L * 1024L
        const val MAX_KEY_BYTES = 4L * 1024L
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_FORBIDDEN = 403
        const val AES_128_KEY_BYTES = 16
        const val TIMESTAMP_GAP_US = 1_000L
        val AUDIO_CONTAINER_EXTENSIONS = setOf("m4a", "mp3", "aac", "opus", "ogg", "oga", "flac", "wav")
    }
}

private data class MuxSink(
    val muxer: MediaMuxer,
    val buffer: ByteBuffer,
    val bufferInfo: MediaCodec.BufferInfo,
)
