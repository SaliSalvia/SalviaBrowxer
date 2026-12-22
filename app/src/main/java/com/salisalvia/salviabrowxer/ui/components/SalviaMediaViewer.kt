package com.salisalvia.salviabrowxer.ui.components

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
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
) {
    val view = LocalView.current
    val context = LocalContext.current
    val s = LocalAppStrings.current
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
    onDismiss: () -> Unit,
    onClosed: (Int) -> Unit,
) {
    val context = LocalContext.current
    val s = LocalAppStrings.current
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var scrubbing by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var playbackFailed by remember { mutableStateOf(false) }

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

    // Report the last position and release the platform player when the viewer closes.
    val latestPosition by rememberUpdatedState(positionMs)
    val latestView by rememberUpdatedState(videoView)
    val closeCallback by rememberUpdatedState(onClosed)
    DisposableEffect(Unit) {
        onDispose {
            latestView?.stopPlayback()
            closeCallback(latestPosition)
        }
    }

    // Pause when the app is no longer visible so audio never keeps playing in the
    // background after pressing Home or switching apps.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                    latestView?.let { v ->
                        if (v.isPlaying) v.pause()
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                    )
                },
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { player ->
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

        if (controlsVisible) {
            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0x88000000))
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
                            .height(28.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    Text(
                        text = "${formatPlaybackTime(positionMs)} / ${formatPlaybackTime(durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = Color(0xCCFFFFFF),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (durationMs > 0) {
                        Text(
                            text = ViewerStrings.playbackPosition(s.isPersian),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0x80FFFFFF),
                        )
                    }
                }
            }
        }
    }
}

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
