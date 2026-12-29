package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.ChromeSilver
import com.salisalvia.salviabrowxer.ui.theme.CosmicViolet
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.ObsidianElevated
import com.salisalvia.salviabrowxer.ui.theme.ObsidianSurface
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StarlightWhite
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Floating Magnetic Media Download Bubble:
 * - Tap to open the InShot-style Media Quality & Download Sheet.
 * - Long-press & drag anywhere over the browser viewport; snaps magnetically to the nearest
 *   horizontal display edge (left or right) when released.
 * - Styled as a Quantum Sapphire Prism Orb matching the new SalviaBrowxer emblem.
 */
@Composable
fun FloatingDownloadBubble(
    hasMedia: Boolean,
    mediaCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    usePersianDigits: Boolean = false,
) {
    val s = LocalAppStrings.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bubbleSizeDp = 58.dp
        val edgeMarginDp = 12.dp
        val verticalMarginDp = 14.dp

        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
        val edgeMarginPx = with(density) { edgeMarginDp.toPx() }
        val verticalMarginPx = with(density) { verticalMarginDp.toPx() }
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        val minX = edgeMarginPx
        val maxX = (maxWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(minX)
        val minY = verticalMarginPx
        val maxY = (maxHeightPx - bubbleSizePx - verticalMarginPx).coerceAtLeast(minY)

        var initialized by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        val offsetX = remember { Animatable(maxX) }
        val offsetY = remember { Animatable((maxHeightPx * 0.72f).coerceIn(minY, maxY)) }

        LaunchedEffect(maxWidthPx, maxHeightPx) {
            if (!initialized && maxWidthPx > 0f) {
                offsetX.snapTo(maxX)
                offsetY.snapTo((maxHeightPx * 0.72f).coerceIn(minY, maxY))
                initialized = true
            } else if (initialized) {
                val snappedX = if (offsetX.value + bubbleSizePx / 2f < maxWidthPx / 2f) minX else maxX
                offsetX.snapTo(snappedX)
                offsetY.snapTo(offsetY.value.coerceIn(minY, maxY))
            }
        }

        val presenceScale by animateFloatAsState(
            targetValue =
                when {
                    isDragging && !reduceMotion -> 1.12f
                    hasMedia && !reduceMotion -> 1.04f
                    else -> 1f
                },
            animationSpec = if (reduceMotion) tween(100) else SalviaMotion.enter(180),
            label = "bubble_presence_scale",
        )
        val dragScale by animateFloatAsState(
            targetValue = if (isDragging && !reduceMotion) 1.15f else 1f,
            animationSpec = if (reduceMotion) tween(SalviaMotion.Duration.Micro) else SalviaMotion.playful(),
            label = "drag_scale",
        )

        val borderBrush =
            if (hasMedia) {
                Brush.sweepGradient(listOf(ElectricCyan, SapphireGlow, CosmicViolet, ChromeSilver, NebulaMagenta, ElectricCyan))
            } else {
                Brush.linearGradient(listOf(SapphireGlow.copy(alpha = 0.55f), ElectricCyan.copy(alpha = 0.45f)))
            }

        val orbFill =
            if (hasMedia) {
                Brush.linearGradient(listOf(Color(0xFF071338), SapphireBlue, Color(0xFF0A4170)))
            } else {
                Brush.linearGradient(listOf(ObsidianElevated.copy(alpha = 0.88f), ObsidianSurface.copy(alpha = 0.90f)))
            }

        val pulseAlpha =
            if (hasMedia && !reduceMotion) {
                val transition = rememberInfiniteTransition(label = "media_orb_pulse")
                transition.animateFloat(
                    initialValue = 0.22f,
                    targetValue = 0.56f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(1200, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "media_orb_pulse_alpha",
                ).value
            } else {
                0f
            }

        Box(
            modifier =
                Modifier
                    .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                    .size(bubbleSizeDp)
                    .scale(dragScale * presenceScale)
                    .drawBehind {
                        if (hasMedia && pulseAlpha > 0f) {
                            drawCircle(
                                brush =
                                    Brush.radialGradient(
                                        listOf(ElectricCyan.copy(alpha = pulseAlpha), Color.Transparent),
                                    ),
                                radius = size.maxDimension * 0.92f,
                            )
                        }
                    }.alpha(if (hasMedia || isDragging) 1f else 0.78f)
                    .pointerInput(maxX, maxY) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                isDragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    val nextX = (offsetX.value + dragAmount.x).coerceIn(minX, maxX)
                                    val nextY = (offsetY.value + dragAmount.y).coerceIn(minY, maxY)
                                    offsetX.snapTo(nextX)
                                    offsetY.snapTo(nextY)
                                }
                            },
                            onDragEnd = {
                                isDragging = false
                                val center = offsetX.value + bubbleSizePx / 2f
                                val targetEdgeX = if (center < maxWidthPx / 2f) minX else maxX
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch {
                                    if (reduceMotion) {
                                        offsetX.snapTo(targetEdgeX)
                                    } else {
                                        offsetX.animateTo(
                                            targetValue = targetEdgeX,
                                            animationSpec = SalviaMotion.settle(),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                val center = offsetX.value + bubbleSizePx / 2f
                                val targetEdgeX = if (center < maxWidthPx / 2f) minX else maxX
                                scope.launch {
                                    if (reduceMotion) {
                                        offsetX.snapTo(targetEdgeX)
                                    } else {
                                        offsetX.animateTo(
                                            targetValue = targetEdgeX,
                                            animationSpec = SalviaMotion.settle(),
                                        )
                                    }
                                }
                            },
                        )
                    }.testTag("media_downloader_button"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = if (hasMedia || isDragging) 16.dp else 6.dp,
                            shape = CircleShape,
                            ambientColor = if (hasMedia) SapphireGlow else CosmicViolet,
                            spotColor = if (hasMedia) ElectricCyan else SapphireBlue,
                        ).clip(CircleShape)
                        .background(orbFill)
                        .border(width = if (hasMedia) 2.4.dp else 1.4.dp, brush = borderBrush, shape = CircleShape)
                        .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = s.downloadBubbleDesc,
                    tint = if (hasMedia) StarlightWhite else ChromeSilver.copy(alpha = 0.8f),
                    modifier = Modifier.size(26.dp),
                )
            }

            if (hasMedia && mediaCount > 0) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(ElectricCyan)
                            .border(1.dp, StarlightWhite.copy(alpha = 0.85f), CircleShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = LocaleFormatting.formatNumber(mediaCount, usePersianDigits),
                        color = Color(0xFF021024),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFontFamily,
                    )
                }
            }
        }
    }
}
