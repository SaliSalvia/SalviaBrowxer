package com.salisalvia.salviabrowxer.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Records live HLS streams through the same profile-aware request pipeline as the VOD
 * downloader: master playlists are resolved (including audio renditions) before routing,
 * segments are tracked by media sequence and byte range, discontinuities and init-segment
 * changes are preserved, and per-track state is persisted so a stopped, paused or
 * interrupted recording can always be finalized into a playable capture.
 */
internal object LiveHlsRecorder {
    const val MAX_LIVE_SEGMENTS = 12_000
    const val MAX_LIVE_DURATION_MS = 3L * 60L * 60L * 1000L
    const val DEFAULT_PLAYLIST_REFRESH_MS = 3_000L
    const val DEFAULT_STALL_TIMEOUT_MS = 30_000L

    data class HlsRoute(
        val mediaPlaylistUrl: String,
        val audioPlaylistUrl: String,
        val live: Boolean,
    )

    data class RecordingOptions(
        val referer: String,
        val userAgent: String,
        val pipeline: MediaRequestPipeline,
        val refreshIntervalMs: Long = DEFAULT_PLAYLIST_REFRESH_MS,
        val stallTimeoutMs: Long = DEFAULT_STALL_TIMEOUT_MS,
        val maxDurationMs: Long = MAX_LIVE_DURATION_MS,
        val maxSegments: Int = MAX_LIVE_SEGMENTS,
        val clock: () -> Long = { System.currentTimeMillis() },
        val onProgress: suspend (downloadedBytes: Long, segmentCount: Int) -> Unit = { _, _ -> },
    )

    data class LiveRecordingResult(
        val videoFile: File?,
        val audioFile: File?,
        val videoBytes: Long,
        val audioBytes: Long,
        val segments: Int,
        val ended: Boolean,
    )

    /**
     * Resolves a playlist URL (master or media) to its playable media playlist and audio
     * rendition. Returns null on any failure so callers can fall back to the VOD path; never
     * throws for network, redirect, header or manifest errors.
     */
    suspend fun resolveRoute(
        playlistUrl: String,
        preferredAudioUrl: String,
        referer: String,
        userAgent: String,
        pipeline: MediaRequestPipeline,
    ): HlsRoute? =
        withContext(Dispatchers.IO) {
            try {
                val source = PlaylistSource(referer, userAgent, pipeline)
                val firstDoc = source.playlistDocument(playlistUrl)
                if (firstDoc.text.contains(STREAM_INF_PREFIX)) {
                    val selection =
                        HlsMasterSelection.select(firstDoc.url, firstDoc.text, preferredAudioUrl)
                            ?: throw NonRetryableDownloadException("HLS master playlist has no playable variant")
                    val mediaDoc = source.playlistDocument(selection.variantUrl)
                    val plan = ManifestSegmentPlanner.parseHls(mediaDoc.url, mediaDoc.text)
                    HlsRoute(mediaDoc.url, selection.audioUrl, live = !plan.isEndList)
                } else {
                    val plan = ManifestSegmentPlanner.parseHls(firstDoc.url, firstDoc.text)
                    HlsRoute(firstDoc.url, preferredAudioUrl, live = !plan.isEndList)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }

    suspend fun record(
        route: HlsRoute,
        stagingRoot: File,
        videoOutput: File,
        audioOutput: File?,
        options: RecordingOptions,
    ): LiveRecordingResult =
        withContext(Dispatchers.IO) {
            val liveRoot = File(stagingRoot, TRACKS_DIR_NAME)
            // Resume honesty: a restarted recording must not report starting from zero.
            // Bytes and segments already persisted for this download seed the counter and
            // are published once, before any new segment is ingested, so the DB row and
            // the notification keep showing the whole capture.
            val persisted = persistedSessionTotals(stagingRoot)
            val progress = ProgressCounter()
            if (persisted != null) {
                progress.seed(persisted.bytes, TRACK_KEY_VIDEO, persisted.videoSegments)
                progress.seed(0L, TRACK_KEY_AUDIO, persisted.audioSegments)
                options.onProgress(progress.totalBytes, progress.totalSegments)
            }
            val onNewBytes: suspend (Long, Int, Int) -> Unit = { delta, trackKey, count ->
                progress.add(delta, trackKey, count)
                options.onProgress(progress.totalBytes, progress.totalSegments)
            }
            var videoOutcome = TrackOutcome(segments = 0, ended = false)
            var audioOutcome: TrackOutcome? = null
            val audioUrl = route.audioPlaylistUrl
            if (audioUrl.isBlank() || audioOutput == null) {
                videoOutcome =
                    recordOne(route.mediaPlaylistUrl, File(liveRoot, VIDEO_TRACK_DIR), options, onNewBytes, TRACK_KEY_VIDEO)
            } else {
                coroutineScope {
                    val videoJob =
                        async {
                            recordOne(route.mediaPlaylistUrl, File(liveRoot, VIDEO_TRACK_DIR), options, onNewBytes, TRACK_KEY_VIDEO)
                        }
                    val audioJob =
                        async {
                            recordOne(audioUrl, File(liveRoot, AUDIO_TRACK_DIR), options, onNewBytes, TRACK_KEY_AUDIO)
                        }
                    videoOutcome = videoJob.await()
                    audioOutcome = audioJob.await()
                }
            }
            val ended = videoOutcome.ended && (audioOutcome?.ended ?: true)
            LiveHlsAssembler.assemble(liveRoot, videoOutput, audioOutput, ended)
        }

    /** Assembles already-persisted track state without contacting the network. */
    fun finalizeToFiles(
        stagingRoot: File,
        videoOutput: File,
        audioOutput: File?,
    ): LiveRecordingResult {
        val liveRoot = File(stagingRoot, TRACKS_DIR_NAME)
        return LiveHlsAssembler.assemble(liveRoot, videoOutput, audioOutput, ended = true)
    }

    fun hasPersistedSession(stagingRoot: File): Boolean {
        val stateFile = File(stagingRoot, "$TRACKS_DIR_NAME/$VIDEO_TRACK_DIR/$STATE_FILE_NAME")
        return stateFile.exists()
    }

    /** Persisted capture state used to seed a restarted recording's progress. */
    data class PersistedSessionTotals(
        val bytes: Long,
        val videoSegments: Int,
        val audioSegments: Int,
    )

    /**
     * Totals of an already-persisted session: real staged bytes on disk and the per-track
     * segment counts. Null when no track state exists (a fresh recording).
     */
    fun persistedSessionTotals(stagingRoot: File): PersistedSessionTotals? {
        val liveRoot = File(stagingRoot, TRACKS_DIR_NAME)
        val video = loadTrackSessionOrNull(File(liveRoot, VIDEO_TRACK_DIR))
        val audio = loadTrackSessionOrNull(File(liveRoot, AUDIO_TRACK_DIR))
        if (video == null && audio == null) return null
        return PersistedSessionTotals(
            bytes = listOfNotNull(video, audio).sumOf(::stagedBytesOf),
            videoSegments = video?.entries?.size ?: 0,
            audioSegments = audio?.entries?.size ?: 0,
        )
    }

    private fun loadTrackSessionOrNull(trackDir: File): TrackSession? =
        if (File(trackDir, STATE_FILE_NAME).exists()) TrackSession.load(trackDir, "") else null

    private fun stagedBytesOf(session: TrackSession): Long =
        session.entries.values.sumOf { entry -> File(session.segmentsDir, entry.fileName).length() }

    private suspend fun recordOne(
        playlistUrl: String,
        trackDir: File,
        options: RecordingOptions,
        onNewBytes: suspend (Long, Int, Int) -> Unit,
        trackKey: Int,
    ): TrackOutcome {
        val source = PlaylistSource(options.referer, options.userAgent, options.pipeline)
        val keyCache = ConcurrentHashMap<String, ByteArray>()
        return LiveTrackRecorder(playlistUrl, trackDir, options, source, keyCache, onNewBytes, trackKey).run()
    }
}

private object HlsMasterSelection {
    data class Selection(
        val variantUrl: String,
        val audioUrl: String,
    )

    private data class Variant(
        val url: String,
        val audioGroup: String?,
    )

    private class BestState {
        var height: Int = -1
        var bandwidth: Long = -1L
        var variant: Variant? = null
    }

    fun select(
        masterUrl: String,
        text: String,
        preferredAudioUrl: String,
    ): Selection? {
        val base = runCatching { URI(masterUrl) }.getOrNull()
        val lines = text.lines().map(String::trim)
        val audioGroups = base?.let { audioRenditions(it, lines) }.orEmpty()
        val best = base?.let { bestVariant(it, lines) }
        val groupAudio = best?.audioGroup?.let { audioGroups[it] } ?: audioGroups.values.firstOrNull()
        return best?.let { Selection(it.url, preferredAudioUrl.ifBlank { groupAudio.orEmpty() }) }
    }

    private fun bestVariant(
        base: URI,
        lines: List<String>,
    ): Variant? {
        val state = BestState()
        var index = 0
        while (index < lines.size) {
            index =
                if (lines[index].startsWith(STREAM_INF_PREFIX)) {
                    considerVariant(base, lines, index, state)
                } else {
                    index + 1
                }
        }
        return state.variant
    }

    private fun considerVariant(
        base: URI,
        lines: List<String>,
        index: Int,
        state: BestState,
    ): Int {
        val attrs = lines[index].removePrefix(STREAM_INF_PREFIX)
        val targetIndex = nextUriLine(lines, index + 1)
        val target = lines.getOrNull(targetIndex)
        val bandwidth = HlsVariantPolicy.bandwidthFor(attrs)
        if (target != null) {
            val height = HlsVariantPolicy.heightForAttributes(attrs, fallback = 0)
            val better = height > state.height || (height == state.height && bandwidth >= state.bandwidth)
            val url = if (better) resolveUrl(base, target) else null
            if (url != null) {
                state.variant = Variant(url, attribute(attrs, "AUDIO"))
                state.height = height
                state.bandwidth = bandwidth
            }
        }
        return if (targetIndex >= 0) targetIndex + 1 else index + 1
    }

    private fun nextUriLine(
        lines: List<String>,
        from: Int,
    ): Int {
        var index = from
        while (index < lines.size && (lines[index].isBlank() || lines[index].startsWith("#"))) {
            index++
        }
        return if (index < lines.size) index else -1
    }

    private fun audioRenditions(
        base: URI,
        lines: List<String>,
    ): Map<String, String> {
        val firstSeen = LinkedHashMap<String, String>()
        val defaults = HashMap<String, String>()
        for (line in lines) {
            if (!line.startsWith(MEDIA_INF_PREFIX)) continue
            val attrs = line.removePrefix(MEDIA_INF_PREFIX)
            val isAudio = attribute(attrs, "TYPE").equals("AUDIO", ignoreCase = true)
            val group = attribute(attrs, "GROUP-ID")
            val uri = attribute(attrs, "URI")?.let { resolveUrl(base, it) }
            if (isAudio && group != null && uri != null) {
                firstSeen.putIfAbsent(group, uri)
                if (attrs.contains("DEFAULT=YES", ignoreCase = true)) defaults.putIfAbsent(group, uri)
            }
        }
        return firstSeen + defaults
    }

    private fun attribute(
        attrs: String,
        name: String,
    ): String? {
        val pattern = Regex("(?:^|,)\\s*" + Regex.escape(name) + "=(?:\"([^\"]*)\"|([^,]*))", RegexOption.IGNORE_CASE)
        val match = pattern.find(attrs) ?: return null
        return match.groupValues[1].ifEmpty { match.groupValues[2].trim() }
    }

    private fun resolveUrl(
        base: URI,
        relative: String,
    ): String? = runCatching { base.resolve(URI(relative)).normalize().toString() }.getOrNull()
}

private class PlaylistSource(
    private val referer: String,
    private val userAgent: String,
    val pipeline: MediaRequestPipeline,
) {
    fun requestBuilder(url: String): Request.Builder =
        Request
            .Builder()
            .url(url)
            .apply {
                if (userAgent.isNotBlank()) header("User-Agent", userAgent)
                if (referer.isNotBlank()) header("Referer", referer)
            }

    suspend fun playlistTextOrNull(url: String): String? =
        try {
            playlistDocument(url).text
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    suspend fun playlistDocument(url: String): PlaylistDocument =
        LiveRetry.withRetries {
            pipeline.execute(requestBuilder(url).build()).use { response ->
                val error = LiveHlsIo.responseError(response, null)
                if (error != null) throw error
                val bytes = response.body?.bytes() ?: ByteArray(0)
                if (bytes.size > MAX_PLAYLIST_BYTES) {
                    throw NonRetryableDownloadException("Live HLS playlist too large")
                }
                PlaylistDocument(String(bytes, Charsets.UTF_8), response.request.url.toString())
            }
        }
}

private data class PlaylistDocument(
    val text: String,
    val url: String,
)

private object LiveRetry {
    suspend fun <T> withRetries(block: suspend () -> T): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                attempt++
                if (attempt >= DownloadFilePolicy.MAX_ATTEMPTS || !DownloadFilePolicy.isRetryable(error)) throw error
                delay(DownloadFilePolicy.retryDelayMs(attempt - 1))
            }
        }
    }
}

private data class SegmentEntry(
    val sequence: Long,
    val uri: String,
    val rangeOffset: Long,
    val rangeLength: Long,
    val fileName: String,
    val initKey: String,
    val discontinuity: Boolean,
)

private class TrackSession(
    val trackDir: File,
    var playlistUrl: String,
    var startedAtMs: Long,
    val entries: LinkedHashMap<String, SegmentEntry>,
) {
    val segmentsDir: File = File(trackDir, SEGMENTS_DIR_NAME).apply { mkdirs() }

    fun contains(segment: ManifestSegmentPlanner.HlsSegment): Boolean =
        entries.containsKey(LiveHlsIo.segmentKey(segment.sequence, segment.range))

    fun stagedFile(segment: ManifestSegmentPlanner.HlsSegment): File = File(segmentsDir, segmentFileName(segment))

    fun add(entry: SegmentEntry) {
        entries[LiveHlsIo.segmentKey(entry.sequence, entry.rangeOffset, entry.rangeLength)] = entry
    }

    fun save() {
        val stateFile = File(trackDir, STATE_FILE_NAME)
        val tmp = File(trackDir, STATE_FILE_NAME + ".tmp")
        val text =
            buildString {
                append(STATE_VERSION).append('\n')
                append(playlistUrl).append('\n')
                append(startedAtMs).append('\n')
                for (entry in entries.values) {
                    append(entry.sequence).append('\t')
                    append(entry.uri).append('\t')
                    append(entry.rangeOffset).append('\t')
                    append(entry.rangeLength).append('\t')
                    append(entry.fileName).append('\t')
                    append(entry.initKey).append('\t')
                    append(if (entry.discontinuity) "1" else "0").append('\n')
                }
            }
        tmp.writeText(text)
        if (!tmp.renameTo(stateFile)) {
            stateFile.delete()
            if (!tmp.renameTo(stateFile)) {
                tmp.delete()
                throw IOException("Could not persist live HLS state")
            }
        }
    }

    private fun segmentFileName(segment: ManifestSegmentPlanner.HlsSegment): String {
        val range = segment.range
        val offset = range?.offset ?: NO_RANGE
        val length = range?.length ?: NO_RANGE
        return "seg_${segment.sequence}_${offset}_$length.bin"
    }

    companion object {
        fun load(
            trackDir: File,
            fallbackUrl: String,
        ): TrackSession {
            trackDir.mkdirs()
            val segmentsDir = File(trackDir, SEGMENTS_DIR_NAME).apply { mkdirs() }
            val stateFile = File(trackDir, STATE_FILE_NAME)
            val lines =
                if (stateFile.exists()) {
                    runCatching { stateFile.readLines() }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            val valid = lines.size >= STATE_HEADER_LINES && lines[0] == STATE_VERSION
            val entries = LinkedHashMap<String, SegmentEntry>()
            if (valid) {
                val parsed = lines.drop(STATE_HEADER_LINES).mapNotNull { parseEntryLine(it, segmentsDir) }
                for (entry in parsed) {
                    entries[LiveHlsIo.segmentKey(entry.sequence, entry.rangeOffset, entry.rangeLength)] = entry
                }
            }
            val url = if (valid) lines[1].ifBlank { fallbackUrl } else fallbackUrl
            val startedAt = if (valid) lines[2].toLongOrNull() ?: 0L else 0L
            return TrackSession(trackDir, url, startedAt, entries)
        }

        private fun parseEntryLine(
            line: String,
            segmentsDir: File,
        ): SegmentEntry? {
            val parts = line.split('\t')
            if (parts.size != STATE_LINE_PARTS) return null
            val sequence = parts[STATE_INDEX_SEQUENCE].toLongOrNull()
            val offset = parts[STATE_INDEX_RANGE_OFFSET].toLongOrNull()
            val length = parts[STATE_INDEX_RANGE_LENGTH].toLongOrNull()
            return if (sequence == null || offset == null || length == null) {
                null
            } else {
                buildEntry(parts, segmentsDir, sequence, offset, length)
            }
        }

        private fun buildEntry(
            parts: List<String>,
            segmentsDir: File,
            sequence: Long,
            offset: Long,
            length: Long,
        ): SegmentEntry? {
            val fileName = parts[STATE_INDEX_FILE]
            val staged = File(segmentsDir, fileName)
            return if (!stagedValid(staged)) {
                null
            } else {
                SegmentEntry(
                    sequence = sequence,
                    uri = parts[STATE_INDEX_URI],
                    rangeOffset = offset,
                    rangeLength = length,
                    fileName = fileName,
                    initKey = parts[STATE_INDEX_INIT],
                    discontinuity = parts[STATE_INDEX_DISCONTINUITY] == DISCONTINUITY_TRUE,
                )
            }
        }

        private fun stagedValid(staged: File): Boolean = staged.exists() && staged.length() > 0L
    }
}

private class LiveTrackRecorder(
    private val fallbackUrl: String,
    private val trackDir: File,
    private val options: LiveHlsRecorder.RecordingOptions,
    private val source: PlaylistSource,
    private val keyCache: ConcurrentHashMap<String, ByteArray>,
    private val onNewBytes: suspend (Long, Int, Int) -> Unit,
    private val trackKey: Int,
) {
    private data class PassResult(
        val progressed: Boolean,
        val done: Boolean,
    )

    suspend fun run(): TrackOutcome {
        trackDir.mkdirs()
        val session = TrackSession.load(trackDir, fallbackUrl)
        val effectiveUrl = session.playlistUrl
        if (session.startedAtMs <= 0L) session.startedAtMs = options.clock()
        var lastProgressAt = options.clock()
        var ended = false
        while (!ended) {
            currentCoroutineContext().ensureActive()
            val step =
                try {
                    nextStep(effectiveUrl, session)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (fatal: NonRetryableDownloadException) {
                    throw fatal
                } catch (_: Exception) {
                    PassResult(progressed = false, done = true)
                }
            val now = options.clock()
            if (step.progressed) lastProgressAt = now
            val stalled = !step.progressed && now - lastProgressAt >= options.stallTimeoutMs
            val capReached =
                now - session.startedAtMs >= options.maxDurationMs || session.entries.size >= options.maxSegments
            if (step.done || stalled || capReached) {
                ended = true
            } else if (!step.progressed) {
                delay(options.refreshIntervalMs)
            }
        }
        return TrackOutcome(segments = session.entries.size, ended = ended)
    }

    private suspend fun nextStep(
        playlistUrl: String,
        session: TrackSession,
    ): PassResult {
        val text = source.playlistTextOrNull(playlistUrl) ?: return PassResult(progressed = false, done = true)
        val plan =
            try {
                ManifestSegmentPlanner.parseHls(playlistUrl, text)
            } catch (_: IllegalArgumentException) {
                throw NonRetryableDownloadException("Unsupported live HLS playlist")
            }
        val room = (options.maxSegments - session.entries.size).coerceAtLeast(0)
        val pending =
            plan.segments
                .asSequence()
                .filterNot(session::contains)
                .take(room)
        var progressed = false
        for (segment in pending) {
            currentCoroutineContext().ensureActive()
            val addedBytes = ingestSegment(segment, session)
            if (addedBytes > 0L) {
                progressed = true
                session.save()
                onNewBytes(addedBytes, trackKey, session.entries.size)
            }
        }
        return PassResult(progressed = progressed, done = plan.isEndList)
    }

    private suspend fun ingestSegment(
        segment: ManifestSegmentPlanner.HlsSegment,
        session: TrackSession,
    ): Long {
        val initKey = LiveHlsIo.initKeyFor(segment.initUri, segment.initRange)
        return try {
            if (segment.initUri != null) ensureInitSegment(segment, initKey, session)
            val target = session.stagedFile(segment)
            val fetcher = LiveResourceFetcher(source, keyCache)
            val bytes =
                fetcher.fetchToFile(
                    url = segment.uri,
                    range = segment.range,
                    decryption = Decryption(segment.key, segment.sequence, requireExplicitIv = false),
                    target = target,
                )
            session.add(
                SegmentEntry(
                    sequence = segment.sequence,
                    uri = segment.uri,
                    rangeOffset = segment.range?.offset ?: NO_RANGE,
                    rangeLength = segment.range?.length ?: NO_RANGE,
                    fileName = target.name,
                    initKey = initKey,
                    discontinuity = segment.discontinuity,
                ),
            )
            bytes
        } catch (error: HttpStatusException) {
            if (error.code == HTTP_NOT_FOUND || error.code == HTTP_GONE) 0L else throw error
        }
    }

    private suspend fun ensureInitSegment(
        segment: ManifestSegmentPlanner.HlsSegment,
        initKey: String,
        session: TrackSession,
    ) {
        val uri = segment.initUri ?: return
        val target = File(session.trackDir, LiveHlsIo.initFileName(initKey))
        if (target.exists() && target.length() > 0L) return
        LiveResourceFetcher(source, keyCache).fetchToFile(
            url = uri,
            range = segment.initRange,
            decryption = Decryption(segment.initKey, sequenceBase = 0L, requireExplicitIv = true),
            target = target,
        )
    }
}

private data class Decryption(
    val key: ManifestSegmentPlanner.HlsKey?,
    val sequenceBase: Long,
    val requireExplicitIv: Boolean,
)

private class LiveResourceFetcher(
    private val source: PlaylistSource,
    private val keyCache: ConcurrentHashMap<String, ByteArray>,
) {
    suspend fun fetchToFile(
        url: String,
        range: ManifestSegmentPlanner.ByteRange?,
        decryption: Decryption,
        target: File,
    ): Long {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        LiveRetry.withRetries {
            tmp.delete()
            val builder = source.requestBuilder(url)
            if (range != null) {
                builder.header("Range", "bytes=${range.offset}-${range.offset + range.length - 1L}")
            }
            source.pipeline.execute(builder.build()).use { response ->
                LiveHlsIo.validateResponse(response, range)
                val cipher = buildCipher(decryption.key, decryption.sequenceBase, decryption.requireExplicitIv)
                val body = response.body ?: throw IOException("Empty live resource")
                FileOutputStream(tmp).use { output ->
                    body.byteStream().use { input -> LiveHlsIo.copyDecrypted(input, output, cipher, range) }
                }
            }
        }
        if (!tmp.renameTo(target)) {
            tmp.delete()
            throw IOException("Could not finalize live resource")
        }
        return target.length()
    }

    private suspend fun buildCipher(
        key: ManifestSegmentPlanner.HlsKey?,
        sequenceBase: Long,
        requireExplicitIv: Boolean,
    ): Cipher? {
        val error = cipherSetupError(key, requireExplicitIv)
        if (error != null) throw error
        if (key == null) return null
        val iv = if (key.ivHex.isNotBlank()) hexToBytes16(key.ivHex) else sequenceIv(sequenceBase)
        val secret = keyBytes(key)
        return Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(secret, KEY_ALGORITHM), IvParameterSpec(iv))
        }
    }

    private fun cipherSetupError(
        key: ManifestSegmentPlanner.HlsKey?,
        requireExplicitIv: Boolean,
    ): NonRetryableDownloadException? =
        when {
            key == null -> {
                null
            }

            key.method != KEY_METHOD_AES_128 -> {
                NonRetryableDownloadException("Unsupported live HLS key method ${key.method}")
            }

            requireExplicitIv && key.ivHex.isBlank() -> {
                NonRetryableDownloadException("Live HLS init segment key requires an explicit IV")
            }

            else -> {
                null
            }
        }

    private suspend fun keyBytes(key: ManifestSegmentPlanner.HlsKey): ByteArray =
        keyCache[key.uri] ?: LiveRetry
            .withRetries {
                source.pipeline.execute(source.requestBuilder(key.uri).build()).use { response ->
                    val error = LiveHlsIo.responseError(response, null)
                    if (error != null) throw error
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    if (bytes.size != AES_KEY_BYTES) {
                        throw NonRetryableDownloadException("Invalid live AES-128 key length")
                    }
                    bytes
                }
            }.also { keyCache[key.uri] = it }

    private fun sequenceIv(sequence: Long): ByteArray {
        val iv = ByteArray(AES_KEY_BYTES)
        var value = sequence
        for (index in AES_KEY_BYTES - 1 downTo 0) {
            iv[index] = (value and BYTE_MASK).toByte()
            value = value ushr BITS_PER_BYTE
        }
        return iv
    }

    private fun hexToBytes16(hex: String): ByteArray {
        val clean = hex.removePrefix("0x").removePrefix("0X")
        val validChars = clean.all { it.isDigit() || it.lowercaseChar() in HEX_LOWER_A..HEX_LOWER_F }
        require(clean.length == AES_IV_HEX_CHARS && validChars) { "Invalid AES-128 IV" }
        return ByteArray(AES_KEY_BYTES) { index ->
            clean.substring(index * AES_HEX_PAIR, index * AES_HEX_PAIR + AES_HEX_PAIR).toInt(HEX_RADIX).toByte()
        }
    }
}

private object LiveHlsIo {
    fun rangeParts(range: ManifestSegmentPlanner.ByteRange?): Pair<Long, Long> =
        if (range == null) NO_RANGE to NO_RANGE else range.offset to range.length

    fun segmentKey(
        sequence: Long,
        range: ManifestSegmentPlanner.ByteRange?,
    ): String {
        val (offset, length) = rangeParts(range)
        return segmentKey(sequence, offset, length)
    }

    fun segmentKey(
        sequence: Long,
        offset: Long,
        length: Long,
    ): String = "$sequence|$offset|$length"

    fun initKeyFor(
        initUri: String?,
        initRange: ManifestSegmentPlanner.ByteRange?,
    ): String {
        if (initUri == null) return ""
        val (offset, length) = rangeParts(initRange)
        return "$initUri|$offset|$length"
    }

    fun initFileName(initKey: String): String {
        val digest = MessageDigest.getInstance(HASH_ALGORITHM).digest(initKey.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte -> "%02x".format(byte) }.take(HASH_DISPLAY_CHARS)
        return "init_$hex.bin"
    }

    fun validateResponse(
        response: Response,
        range: ManifestSegmentPlanner.ByteRange?,
    ) {
        val error = responseError(response, range)
        if (error != null) throw error
    }

    fun responseError(
        response: Response,
        range: ManifestSegmentPlanner.ByteRange?,
    ): IOException? {
        if (range == null) {
            return when {
                response.code == HTTP_OK -> null
                response.isSuccessful -> NonRetryableDownloadException("Unexpected live HLS status ${response.code}")
                else -> HttpStatusException(response.code)
            }
        }
        return rangeResponseError(response, range)
    }

    private fun rangeResponseError(
        response: Response,
        range: ManifestSegmentPlanner.ByteRange,
    ): IOException? {
        val end = range.offset + range.length - 1L
        val exact =
            response.code == HTTP_PARTIAL_CONTENT &&
                RangeResponseParser.isExactRange(response.header("Content-Range"), range.offset, end)
        return when {
            exact -> null
            response.code != HTTP_PARTIAL_CONTENT && !response.isSuccessful -> HttpStatusException(response.code)
            else -> NonRetryableDownloadException("Live byte-range request was not honored (HTTP ${response.code})")
        }
    }

    suspend fun copyDecrypted(
        input: InputStream,
        output: OutputStream,
        cipher: Cipher?,
        range: ManifestSegmentPlanner.ByteRange?,
    ) {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var received = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            if (cipher == null) {
                output.write(buffer, 0, count)
            } else {
                cipher.update(buffer, 0, count)?.let(output::write)
            }
            received += count
        }
        val tail =
            try {
                cipher?.doFinal() ?: ByteArray(0)
            } catch (_: GeneralSecurityException) {
                throw IOException("Live HLS AES-128 decryption failed")
            }
        if (tail.isNotEmpty()) output.write(tail)
        if (range != null && cipher == null && received != range.length) {
            throw IOException("Truncated live byte range")
        }
    }
}

private object LiveHlsAssembler {
    fun assemble(
        liveRoot: File,
        videoOutput: File,
        audioOutput: File?,
        ended: Boolean,
    ): LiveHlsRecorder.LiveRecordingResult {
        val videoDir = File(liveRoot, VIDEO_TRACK_DIR)
        val audioDir = File(liveRoot, AUDIO_TRACK_DIR)
        val videoSession = if (videoDir.exists()) TrackSession.load(videoDir, "") else null
        val audioSession = if (audioDir.exists()) TrackSession.load(audioDir, "") else null
        val videoBytes = if (videoSession != null) appendTrack(videoSession, videoOutput) else 0L
        val audioBytes =
            if (audioOutput != null && audioSession != null) appendTrack(audioSession, audioOutput) else 0L
        return LiveHlsRecorder.LiveRecordingResult(
            videoFile = videoOutput.takeIf { videoBytes > 0L },
            audioFile = audioOutput?.takeIf { audioBytes > 0L },
            videoBytes = videoBytes,
            audioBytes = audioBytes,
            segments = videoSession?.entries?.size ?: 0,
            ended = ended,
        )
    }

    private fun appendTrack(
        session: TrackSession,
        output: File,
    ): Long {
        output.parentFile?.mkdirs()
        FileOutputStream(output, false).use { out ->
            var lastInitKey = ""
            for (entry in session.entries.values) {
                if (entry.initKey.isNotEmpty() && entry.initKey != lastInitKey) {
                    appendFile(out, File(session.trackDir, LiveHlsIo.initFileName(entry.initKey)))
                    lastInitKey = entry.initKey
                }
                appendFile(out, File(session.segmentsDir, entry.fileName))
            }
        }
        return output.length()
    }

    private fun appendFile(
        out: OutputStream,
        file: File,
    ) {
        if (!file.exists()) return
        file.inputStream().use { input -> input.copyTo(out, COPY_BUFFER_BYTES) }
    }
}

/**
 * Thread-safe totals across the video and audio tracks. Per-track segment counts are kept
 * separately — with two concurrent tracks one shared count flip-flops between the two
 * writers — and the published count is the leading (max) track, which stays monotonic and
 * never regresses when the lagging track reports.
 */
private class ProgressCounter {
    private val bytes = AtomicLong(0L)
    private val trackSegments = ConcurrentHashMap<Int, AtomicInteger>()

    val totalBytes: Long get() = bytes.get()
    val totalSegments: Int get() = trackSegments.values.maxOfOrNull { it.get() } ?: 0

    fun seed(
        seedBytes: Long,
        trackKey: Int,
        count: Int,
    ) {
        bytes.addAndGet(seedBytes)
        trackSegments.getOrPut(trackKey) { AtomicInteger(0) }.set(count)
    }

    fun add(
        delta: Long,
        trackKey: Int,
        count: Int,
    ) {
        bytes.addAndGet(delta)
        trackSegments.getOrPut(trackKey) { AtomicInteger(0) }.set(count)
    }
}

private data class TrackOutcome(
    val segments: Int,
    val ended: Boolean,
)

private const val TRACKS_DIR_NAME = "live"
private const val TRACK_KEY_VIDEO = 0
private const val TRACK_KEY_AUDIO = 1
private const val VIDEO_TRACK_DIR = "video"
private const val AUDIO_TRACK_DIR = "audio"
private const val SEGMENTS_DIR_NAME = "segments"
private const val STATE_FILE_NAME = "state.txt"
private const val STATE_VERSION = "v1"
private const val STATE_HEADER_LINES = 3
private const val STATE_LINE_PARTS = 7
private const val STATE_INDEX_SEQUENCE = 0
private const val STATE_INDEX_URI = 1
private const val STATE_INDEX_RANGE_OFFSET = 2
private const val STATE_INDEX_RANGE_LENGTH = 3
private const val STATE_INDEX_FILE = 4
private const val STATE_INDEX_INIT = 5
private const val STATE_INDEX_DISCONTINUITY = 6
private const val DISCONTINUITY_TRUE = "1"
private const val NO_RANGE = -1L
private const val STREAM_INF_PREFIX = "#EXT-X-STREAM-INF:"
private const val MEDIA_INF_PREFIX = "#EXT-X-MEDIA:"
private const val MAX_PLAYLIST_BYTES = 8 * 1024 * 1024
private const val COPY_BUFFER_BYTES = 64 * 1024
private const val HASH_ALGORITHM = "SHA-256"
private const val HASH_DISPLAY_CHARS = 16
private const val HTTP_OK = 200
private const val HTTP_PARTIAL_CONTENT = 206
private const val HTTP_NOT_FOUND = 404
private const val HTTP_GONE = 410
private const val AES_KEY_BYTES = 16
private const val AES_IV_HEX_CHARS = 32
private const val AES_HEX_PAIR = 2
private const val HEX_RADIX = 16
private const val BYTE_MASK = 0xFFL
private const val BITS_PER_BYTE = 8
private const val HEX_LOWER_A = 'a'
private const val HEX_LOWER_F = 'f'
private const val KEY_METHOD_AES_128 = "AES-128"
private const val KEY_ALGORITHM = "AES"
private const val CIPHER_TRANSFORMATION = "AES/CBC/PKCS5Padding"
