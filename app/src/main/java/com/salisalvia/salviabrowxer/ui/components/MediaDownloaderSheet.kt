package com.salisalvia.salviabrowxer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.salisalvia.salviabrowxer.engine.DownloadFilePolicy
import com.salisalvia.salviabrowxer.ui.DetectedMedia
import com.salisalvia.salviabrowxer.ui.MediaQualityOption
import com.salisalvia.salviabrowxer.ui.VisibleMediaSelection
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.EmeraldShield
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDownloaderSheet(
    selection: VisibleMediaSelection,
    onStartDownload: (fileName: String, quality: MediaQualityOption, sourcePageUrl: String) -> Unit,
    onDownloadAllCarousel: (List<DetectedMedia>) -> Unit = {},
    onRescanMedia: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val primaryMedia = selection.primary
    val carouselCount = selection.carouselItems.size
    val showDownloadAll = selection.hasDownloadAll

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cosmicCardSurfaceColor(elevated = true),
        shape = SalviaTokens.Shapes.Sheet,
        scrimColor = SalviaTokens.Colors.Scrim,
        dragHandle = { SalviaSheetDragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(EmeraldShield, ElectricCyan)),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = s.mediaDetectorTitle,
                            tint = Color(0xFF031C18),
                        )
                    }
                    Column {
                        Text(
                            text = s.mediaDetectorTitle,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = s.mediaDetectorSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRescanMedia,
                        modifier = Modifier.testTag("rescan_media_header_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = s.rescanMediaDesc, tint = ElectricCyan)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = s.closeDesc)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (primaryMedia == null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cosmicCardSurfaceColor(elevated = false),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .border(1.dp, cosmicHairlineColor(), RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = s.noMediaTitle,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = s.noMediaBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onRescanMedia,
                            modifier =
                                Modifier
                                    .height(48.dp)
                                    .testTag("rescan_media_button"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(s.deepRescanButton)
                        }
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                ) {
                    DetectedMediaCard(
                        media = primaryMedia,
                        carouselTotalCount = if (showDownloadAll) carouselCount else 0,
                        onDownload = { fileName, quality ->
                            onStartDownload(fileName, quality, primaryMedia.sourcePageUrl)
                            onDismiss()
                        },
                    )
                    if (showDownloadAll) {
                        val downloadAllLabel =
                            if (s.isPersian) {
                                "دانلود همه ($carouselCount مورد این پست)"
                            } else {
                                "Download All ($carouselCount items in post)"
                            }
                        OutlinedButton(
                            onClick = {
                                onDownloadAllCarousel(selection.carouselItems)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("download_all_carousel_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Collections,
                                contentDescription = downloadAllLabel,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = downloadAllLabel,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectedMediaCard(
    media: DetectedMedia,
    carouselTotalCount: Int = 0,
    onDownload: (String, MediaQualityOption) -> Unit,
) {
    val s = LocalAppStrings.current
    val reduceMotion = rememberReduceMotion()
    var detectionFlashPlayed by rememberSaveable(media.id) { mutableStateOf(false) }
    var detectionFlashVisible by remember(media.id) { mutableStateOf(false) }
    LaunchedEffect(media.id, reduceMotion) {
        if (!reduceMotion && !detectionFlashPlayed) {
            detectionFlashPlayed = true
            detectionFlashVisible = true
            delay(SalviaMotion.Duration.DetectionFlash.toLong())
            detectionFlashVisible = false
        }
    }
    val cardContainer by animateColorAsState(
        targetValue =
            if (detectionFlashVisible && !reduceMotion) {
                SalviaTokens.Colors.Blue.copy(alpha = 0.18f)
            } else {
                cosmicCardSurfaceColor(elevated = false)
            },
        animationSpec = tween(if (reduceMotion) SalviaMotion.Duration.Micro else SalviaMotion.Duration.Short),
        label = "media_detection_flash",
    )
    val downloadableQualities = media.downloadableQualities
    var selectedQuality by remember(media.id, downloadableQualities) {
        mutableStateOf(downloadableQualities.firstOrNull())
    }
    var customFileName by remember(media.id, media.title) {
        mutableStateOf(media.title.take(68))
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .border(
                    width = if (media.isMainVideo) 1.5.dp else 1.dp,
                    color =
                        if (media.isMainVideo) {
                            EmeraldShield.copy(
                                alpha = 0.7f,
                            )
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        },
                    shape = RoundedCornerShape(20.dp),
                ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (media.isMainVideo || carouselTotalCount > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (media.isMainVideo) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EmeraldShield.copy(alpha = 0.16f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = s.mainVideoBadge,
                                tint = EmeraldShield,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = s.mainVideoBadge,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldShield,
                            )
                        }
                    }
                    if (carouselTotalCount > 1) {
                        val slideBadge =
                            if (s.isPersian) {
                                "اسلاید ${media.slideIndex + 1} از $carouselTotalCount"
                            } else {
                                "Slide ${media.slideIndex + 1} of $carouselTotalCount"
                            }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricCyan.copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Collections,
                                contentDescription = slideBadge,
                                tint = ElectricCyan,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = slideBadge,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = ElectricCyan,
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(width = 88.dp, height = 58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cosmicCardSurfaceColor(elevated = true)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (media.thumbnailUrl.isNotBlank()) {
                        AsyncImage(
                            model = media.thumbnailUrl,
                            contentDescription = media.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            imageVector =
                                when {
                                    media.isImage -> Icons.Default.Image
                                    media.isAudioOnly -> Icons.Default.MusicNote
                                    else -> Icons.Default.Movie
                                },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val metaParts =
                        buildList {
                            if (media.durationSeconds > 0) add(formatDuration(media.durationSeconds))
                            if (media.height > 0) add("${media.width}x${media.height}")
                            add(String.format(s.qualitiesCountFormat, downloadableQualities.size))
                            if (media.platformLabel.isNotBlank() && media.platformLabel != "Web") {
                                add(media.platformLabel)
                            }
                        }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (media.isDownloadable) {
                // Quality Selector Chips
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.HighQuality,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = s.selectQualityLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    downloadableQualities.forEach { quality ->
                        val isSelected = selectedQuality?.id == quality.id
                        val qualityContainer by animateColorAsState(
                            targetValue =
                                if (isSelected) {
                                    SalviaTokens.tint18(
                                        SalviaTokens.Colors.Blue,
                                    )
                                } else {
                                    cosmicCardSurfaceColor(elevated = true)
                                },
                            animationSpec = tween(if (reduceMotion) SalviaMotion.Duration.Micro else SalviaMotion.Duration.Quality),
                            label = "media_quality_surface_${quality.id}",
                        )
                        val qualityBorder by animateColorAsState(
                            targetValue =
                                if (isSelected) {
                                    SalviaTokens.Colors.Blue.copy(
                                        alpha = 0.60f,
                                    )
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                },
                            animationSpec = tween(if (reduceMotion) SalviaMotion.Duration.Micro else SalviaMotion.Duration.Quality),
                            label = "media_quality_border_${quality.id}",
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(qualityContainer)
                                    .border(
                                        width = 1.dp,
                                        color = qualityBorder,
                                        shape = RoundedCornerShape(12.dp),
                                    ).clickable { selectedQuality = quality }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("quality_chip_${quality.resolutionHeight}"),
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = s.selectedDesc,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Column {
                                Text(
                                    text = quality.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                val sizeLabel =
                                    if (quality.sizeBytes > 0) {
                                        formatBytes(quality.sizeBytes, s.unknownSize)
                                    } else if (quality.bandwidthBps > 0) {
                                        "${quality.bandwidthBps / 1000} kbps"
                                    } else {
                                        quality.format
                                    }
                                Text(
                                    text = sizeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customFileName,
                    onValueChange = { customFileName = it },
                    label = { Text(s.outputFileNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val chosen = selectedQuality ?: downloadableQualities.firstOrNull()
                        if (chosen != null) {
                            val finalTitle =
                                DownloadFilePolicy.buildTitleWithQuality(
                                    rawTitle = customFileName.ifBlank { media.title },
                                    qualityLabel = chosen.label,
                                    resolutionHeight = chosen.resolutionHeight,
                                    format = chosen.format,
                                    isAudio = media.isAudioOnly,
                                    isImage = media.isImage,
                                )
                            onDownload(finalTitle, chosen)
                        }
                    },
                    enabled = selectedQuality != null,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = EmeraldShield,
                            contentColor = Color(0xFF031C18),
                        ),
                    shape = RoundedCornerShape(14.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_media_download_button"),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = String.format(s.downloadWithQualityFormat, selectedQuality?.label.orEmpty()),
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                val notice =
                    when (media.captureStatus) {
                        com.salisalvia.salviabrowxer.ui.MediaCaptureStatus.BLOB_OR_MSE_REFERENCE_ONLY -> s.mseReferenceNotice
                        com.salisalvia.salviabrowxer.ui.MediaCaptureStatus.LIVE_MEDIA_STREAM_REFERENCE_ONLY -> s.liveMediaReferenceNotice
                        com.salisalvia.salviabrowxer.ui.MediaCaptureStatus.DOWNLOADABLE -> s.unavailableMediaSourceNotice
                    }
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatDuration(seconds: Double): String {
    val total = seconds.toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatBytes(
    bytes: Long,
    unknownLabel: String = "Unknown",
): String {
    if (bytes <= 0L) return unknownLabel
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
