package com.salisalvia.salviabrowxer.ui.components

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.salisalvia.salviabrowxer.engine.DownloadFilePolicy
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.i18n.ViewerStrings
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.EmeraldShield
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Lightweight in-app viewer for finished downloads: video and audio through the platform
 * MediaPlayer (wrapped in a VideoView) and images through a pinch-zoomable AsyncImage.
 *
 * Zero new dependencies — the platform media stack and Coil are enough, which keeps the
 * viewer instant to open and the APK small. [onPlaybackPosition] reports the last
 * playback position when the viewer closes, so a re-open continues where the user left
 * off without any database changes.
 */
@Composable
fun SalviaMediaViewerDialog(
    uri: String,
    fileName: String,
    mimeType: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onPlaybackPosition: (Int) -> Unit = {},
    startPositionMs: Int = 0,
    backgroundPlaybackEnabled: Boolean = false,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val isImage = DownloadFilePolicy.isImageFile(mimeType, fileName)
    val isAudio = DownloadFilePolicy.isAudioFile(mimeType, fileName)
    val parsed = remember(uri) { runCatching { Uri.parse(uri) }.getOrNull() }

    // Keep the screen on while the viewer is open, and expand into the system bar area
    // for a real fullscreen experience; both are restored on close.
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val window = (context as? Activity)?.window
    DisposableEffect(window) {
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    BackHandler(onBack = onDismiss)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color(0xF2050810)),
        ) {
            if (parsed == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                ) {
                    Text(
                        text = ViewerStrings.playbackError(s.isPersian),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else if (isImage) {
                ZoomableAsyncImage(
                    model = parsed,
                    contentDescription = ViewerStrings.imageViewer(s.isPersian),
                )
            } else {
                SalviaVideoPlayer(
                    uri = parsed,
                    isAudio = isAudio,
                    startPositionMs = startPositionMs,
                    backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                    onDismiss = onDismiss,
                    onClosed = onPlaybackPosition,
                )
            }

            // Top bar: name and file actions, always available for every kind.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0x66000000))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = fileName,
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
                if (!isImage && !isAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && context is Activity) {
                    IconButton(onClick = {
                        runCatching {
                            context.enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                        }
                    }) {
                        Icon(Icons.Default.PictureInPictureAlt, contentDescription = u.mediaPip, tint = Color.White)
                    }
                }
                IconButton(onClick = onOpenExternal) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = ViewerStrings.openInExternalApp(s.isPersian),
                        tint = Color.White,
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = s.ctxShareLink, tint = ElectricCyan)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = s.deleteButton, tint = Color(0xFFFF8A9B))
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = s.closeDesc, tint = Color.White)
                }
            }

            if (parsed != null && isImage) {
                Text(
                    text = ViewerStrings.imageViewer(s.isPersian),
                    color = Color(0xB3FFFFFF),
                    style = MaterialTheme.typography.labelSmall,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp),
                )
            }
        }
    }
}

/**
 * Compact video/audio player on the platform [VideoView]. Tap toggles the controls, the
 * slider scrubs, playback pauses when the app goes to the background, and the final
 * position is reported through [onClosed] so a re-open continues seamlessly.
 */
@Composable
private fun SalviaVideoPlayer(
    uri: Uri,
    isAudio: Boolean,
    startPositionMs: Int,
    backgroundPlaybackEnabled: Boolean,
    onDismiss: () -> Unit,
    onClosed: (Int) -> Unit,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playbackFailed by remember { mutableStateOf(false) }
    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
    var speedIndex by remember { mutableIntStateOf(2) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var subtitlesEnabled by remember { mutableStateOf(true) }

    val subtitlePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pickedUri ->
            if (pickedUri != null) {
                val raw =
                    runCatching {
                        context.contentResolver
                            .openInputStream(pickedUri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                    }.getOrNull().orEmpty()
                subtitleCues = parseSrtOrVtt(raw)
                subtitlesEnabled = subtitleCues.isNotEmpty()
            }
        }

    // Media audio focus: requested while the viewer is open, released on close.
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val focusListener = remember { AudioManager.OnAudioFocusChangeListener { } }
    DisposableEffect(audioManager) {
        val am = audioManager
        var request: AudioFocusRequest? = null
        if (am != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest =
                    AudioFocusRequest
                        .Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(
                            AudioAttributes
                                .Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                .build(),
                        ).setOnAudioFocusChangeListener(focusListener)
                        .build()
                am.requestAudioFocus(focusRequest)
                request = focusRequest
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        }
        onDispose {
            if (am != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
                    am.abandonAudioFocusRequest(request)
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(focusListener)
                }
            }
        }
    }

    if (playbackFailed) {
        LaunchedEffect(Unit) {
            android.widget.Toast
                .makeText(context, ViewerStrings.playbackError(s.isPersian), android.widget.Toast.LENGTH_SHORT)
                .show()
            onDismiss()
        }
    }

    // Report the last position, restore window brightness, and release the platform player when the viewer closes.
    val originalBrightness = remember { (context as? Activity)?.window?.attributes?.screenBrightness }
    val latestPosition by rememberUpdatedState(positionMs)
    val latestView by rememberUpdatedState(videoView)
    val closeCallback by rememberUpdatedState(onClosed)
    DisposableEffect(Unit) {
        onDispose {
            latestView?.stopPlayback()
            val act = context as? Activity
            if (act != null && originalBrightness != null) {
                val attrs = act.window.attributes
                attrs.screenBrightness = originalBrightness
                act.window.attributes = attrs
            }
            closeCallback(latestPosition)
        }
    }

    // Pause when the app is no longer visible unless the user opted into background playback.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, backgroundPlaybackEnabled) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && !backgroundPlaybackEnabled) {
                    latestView?.let { v ->
                        if (v.isPlaying) {
                            v.pause()
                            playing = false
                        }
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(1100L)
            gestureHudText = null
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(prepared, durationMs) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val v = latestView ?: return@detectTapGestures
                            if (!prepared || durationMs <= 0) return@detectTapGestures
                            when {
                                offset.x < size.width * 0.35f -> {
                                    val next = (v.currentPosition - 10_000).coerceAtLeast(0)
                                    v.seekTo(next)
                                    positionMs = next
                                    gestureHudText = "-10s"
                                }

                                offset.x > size.width * 0.65f -> {
                                    val next = (v.currentPosition + 10_000).coerceAtMost(durationMs)
                                    v.seekTo(next)
                                    positionMs = next
                                    gestureHudText = "+10s"
                                }

                                else -> {
                                    if (v.isPlaying) {
                                        v.pause()
                                        playing = false
                                    } else {
                                        v.start()
                                        playing = true
                                    }
                                }
                            }
                        },
                    )
                }.pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        val isLeftHalf = change.position.x < size.width / 2f
                        if (isLeftHalf) {
                            val act = context as? Activity ?: return@detectVerticalDragGestures
                            val attrs = act.window.attributes
                            val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                            val next = (cur - dragAmount / 600f).coerceIn(0.05f, 1.0f)
                            attrs.screenBrightness = next
                            act.window.attributes = attrs
                            gestureHudText = "${u.mediaBrightness}: ${(next * 100).toInt()}%"
                        } else if (audioManager != null) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            if (dragAmount < -18f) {
                                val next = (curVol + 1).coerceAtMost(maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                gestureHudText = "${u.mediaVolume}: ${(next * 100 / maxVol)}%"
                            } else if (dragAmount > 18f) {
                                val next = (curVol - 1).coerceAtLeast(0)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                gestureHudText = "${u.mediaVolume}: ${(next * 100 / maxVol)}%"
                            }
                        }
                    }
                },
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { player ->
                        mediaPlayerRef = player
                        durationMs = player.duration
                        if (startPositionMs > 0 && startPositionMs < player.duration) {
                            seekTo(startPositionMs)
                            positionMs = startPositionMs
                        }
                        prepared = true
                        playing = true
                    }
                    setOnCompletionListener {
                        playing = false
                        controlsVisible = true
                    }
                    setOnErrorListener { _, _, _ ->
                        playbackFailed = true
                        true
                    }
                    start()
                }
            },
            update = { v -> videoView = v },
            modifier = Modifier.fillMaxSize(),
        )

        if (isAudio && prepared) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color(0xB3FFFFFF),
                modifier =
                    Modifier
                        .size(96.dp)
                        .align(Alignment.Center),
            )
        }

        if (prepared && !playing && controlsVisible) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = ViewerStrings.play(s.isPersian),
                tint = Color.White,
                modifier =
                    Modifier
                        .size(88.dp)
                        .align(Alignment.Center)
                        .background(Color(0x55000000), shape = MaterialTheme.shapes.extraLarge)
                        .clickable {
                            videoView?.start()
                            playing = true
                        }.padding(10.dp),
            )
        }

        // Position polling: a light 500ms tick that pauses while the user is scrubbing so
        // the slider never fights the user's finger.
        LaunchedEffect(prepared, playing) {
            while (prepared && playing) {
                val v = latestView
                if (!scrubbing && v != null && v.isPlaying) {
                    positionMs = v.currentPosition.coerceIn(0, if (durationMs > 0) durationMs else Int.MAX_VALUE)
                }
                delay(500L)
            }
        }

        // Active subtitle cue overlay
        if (subtitlesEnabled && subtitleCues.isNotEmpty()) {
            val activeText = subtitleCues.firstOrNull { positionMs in it.startMs..it.endMs }?.text
            if (!activeText.isNullOrBlank()) {
                Text(
                    text = activeText,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (controlsVisible) 104.dp else 28.dp, start = 20.dp, end = 20.dp)
                            .background(Color(0xB3000000), shape = RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        // Transient gesture HUD pill (seek / brightness / volume)
        gestureHudText?.let { hud ->
            Text(
                text = hud,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .background(Color(0xAA000000), shape = RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }

        if (controlsVisible) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0x99000000))
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                    onValueChange = { fraction ->
                        if (durationMs > 0) {
                            scrubbing = true
                            positionMs = (fraction * durationMs).toInt()
                        }
                    },
                    onValueChangeFinished = {
                        scrubbing = false
                        val v = videoView
                        if (v != null && durationMs > 0) {
                            v.seekTo(positionMs.coerceIn(0, durationMs))
                        }
                    },
                    enabled = prepared && durationMs > 0,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = {
                            val v = videoView ?: return@IconButton
                            if (v.isPlaying) {
                                v.pause()
                                playing = false
                            } else {
                                v.start()
                                playing = true
                            }
                        },
                        enabled = prepared,
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playing) s.pauseDesc else ViewerStrings.play(s.isPersian),
                            tint = if (playing) EmeraldShield else Color.White,
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${formatPlaybackTime(positionMs)} / ${formatPlaybackTime(durationMs)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(0xCCFFFFFF),
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    // Playback speed cycle button (0.5x..2.0x)
                    TextButton(
                        onClick = {
                            val nextIdx = (speedIndex + 1) % speedOptions.size
                            speedIndex = nextIdx
                            val speed = speedOptions[nextIdx]
                            runCatching {
                                mediaPlayerRef?.let { mp ->
                                    mp.playbackParams = mp.playbackParams.setSpeed(speed)
                                }
                            }
                            gestureHudText = "${u.mediaSpeed}: ${speed}x"
                        },
                        enabled = prepared,
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = u.mediaSpeed, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${speedOptions[speedIndex]}x", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                    if (!isAudio) {
                        IconButton(
                            onClick = {
                                if (subtitleCues.isEmpty()) {
                                    subtitlePicker.launch(arrayOf("*/*"))
                                } else {
                                    subtitlesEnabled = !subtitlesEnabled
                                }
                            },
                        ) {
                            Icon(
                                Icons.Default.Subtitles,
                                contentDescription = u.mediaSubtitles,
                                tint = if (subtitlesEnabled && subtitleCues.isNotEmpty()) EmeraldShield else Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SubtitleCue(
    val startMs: Int,
    val endMs: Int,
    val text: String,
)

private fun parseSrtOrVtt(raw: String): List<SubtitleCue> {
    if (raw.isBlank()) return emptyList()
    val cues = mutableListOf<SubtitleCue>()
    val blocks = raw.replace("\r\n", "\n").split("\n\n")
    val timeRegex = Regex("""(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})""")
    for (block in blocks) {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val timeLineIdx = lines.indexOfFirst { it.contains("-->") }
        if (timeLineIdx < 0) continue
        val m = timeRegex.find(lines[timeLineIdx]) ?: continue
        val start =
            toMs(
                m.groupValues[1].trimEnd(':').toIntOrNull() ?: 0,
                m.groupValues[2].toIntOrNull() ?: 0,
                m.groupValues[3].toIntOrNull() ?: 0,
                m.groupValues[4].toIntOrNull() ?: 0,
            )
        val end =
            toMs(
                m.groupValues[5].trimEnd(':').toIntOrNull() ?: 0,
                m.groupValues[6].toIntOrNull() ?: 0,
                m.groupValues[7].toIntOrNull() ?: 0,
                m.groupValues[8].toIntOrNull() ?: 0,
            )
        val text = lines.drop(timeLineIdx + 1).joinToString("\n").replace(Regex("<[^>]+>"), "")
        if (text.isNotBlank() && end > start) {
            cues.add(SubtitleCue(start, end, text))
        }
    }
    return cues
}

private fun toMs(
    h: Int,
    m: Int,
    s: Int,
    ms: Int,
): Int = (((h * 60) + m) * 60 + s) * 1000 + ms

/** Pinch-zoom and pan image surface; a double tap resets the transform. */
@Composable
private fun ZoomableAsyncImage(
    model: Any,
    contentDescription: String,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, 6f)
                        if (next > 1f) {
                            scale = next
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }.pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                    )
                }.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
    )
}

private const val VIEWER_MS_PER_SECOND = 1000
private const val VIEWER_SECONDS_PER_MINUTE = 60
private const val VIEWER_SECONDS_PER_HOUR = 3600

private fun formatPlaybackTime(ms: Int): String {
    val totalSeconds = (ms / VIEWER_MS_PER_SECOND).coerceAtLeast(0)
    val h = totalSeconds / VIEWER_SECONDS_PER_HOUR
    val m = (totalSeconds % VIEWER_SECONDS_PER_HOUR) / VIEWER_SECONDS_PER_MINUTE
    val sec = totalSeconds % VIEWER_SECONDS_PER_MINUTE
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    } else {
        String.format(Locale.US, "%d:%02d", m, sec)
    }
}
