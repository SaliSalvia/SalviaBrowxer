package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.ui.theme.ChromeSilver
import com.salisalvia.salviabrowxer.ui.theme.CosmicViolet
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.IncognitoBg
import com.salisalvia.salviabrowxer.ui.theme.IncognitoSurface
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.ObsidianSurface
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StarlightWhite
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet

private data class StarPoint(
    val xFraction: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val alpha: Float,
    val tintCyan: Boolean,
)

private val CosmicStarField: List<StarPoint> =
    listOf(
        StarPoint(0.08f, 0.06f, 1.1f, 0.55f, false),
        StarPoint(0.22f, 0.11f, 0.8f, 0.38f, true),
        StarPoint(0.39f, 0.04f, 1.2f, 0.52f, false),
        StarPoint(0.61f, 0.09f, 0.9f, 0.42f, true),
        StarPoint(0.78f, 0.05f, 1.4f, 0.60f, false),
        StarPoint(0.92f, 0.13f, 0.8f, 0.35f, false),
        StarPoint(0.14f, 0.22f, 0.9f, 0.32f, true),
        StarPoint(0.31f, 0.19f, 1.3f, 0.48f, false),
        StarPoint(0.54f, 0.24f, 0.7f, 0.28f, false),
        StarPoint(0.71f, 0.18f, 1.1f, 0.45f, true),
        StarPoint(0.86f, 0.27f, 0.9f, 0.38f, false),
        StarPoint(0.05f, 0.37f, 1.0f, 0.34f, false),
        StarPoint(0.26f, 0.41f, 0.7f, 0.26f, true),
        StarPoint(0.47f, 0.35f, 1.2f, 0.40f, false),
        StarPoint(0.68f, 0.39f, 0.8f, 0.30f, false),
        StarPoint(0.91f, 0.44f, 1.3f, 0.46f, true),
        StarPoint(0.11f, 0.58f, 0.9f, 0.32f, false),
        StarPoint(0.34f, 0.54f, 1.1f, 0.36f, true),
        StarPoint(0.59f, 0.61f, 0.8f, 0.28f, false),
        StarPoint(0.82f, 0.56f, 1.2f, 0.44f, false),
        StarPoint(0.19f, 0.74f, 1.3f, 0.42f, true),
        StarPoint(0.42f, 0.78f, 0.8f, 0.30f, false),
        StarPoint(0.66f, 0.72f, 1.0f, 0.38f, false),
        StarPoint(0.88f, 0.79f, 0.9f, 0.34f, true),
        StarPoint(0.07f, 0.89f, 1.1f, 0.36f, false),
        StarPoint(0.29f, 0.92f, 0.8f, 0.28f, false),
        StarPoint(0.53f, 0.87f, 1.2f, 0.40f, true),
        StarPoint(0.75f, 0.93f, 0.9f, 0.32f, false),
    )

private val ConstellationPairs: List<Pair<Int, Int>> =
    listOf(
        0 to 1,
        1 to 2,
        2 to 3,
        3 to 4,
        7 to 8,
        8 to 9,
        9 to 10,
        16 to 17,
        20 to 22,
    )

/**
 * Full-bleed deep cosmic space backdrop using the bespoke starfield nebula image,
 * lightweight GPU radial prism glows, subtle starfield constellations, and an optional
 * softly-rendered orbiting prism watermark so the SalviaBrowxer UI floats inside starry space.
 * Stays pure black on AMOLED and clean elevated surface on Light / Material You.
 */
@Composable
fun CosmicSpaceBackdrop(
    isIncognito: Boolean = false,
    showEmblemWatermark: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val isPureAmoled = !isIncognito && MaterialTheme.colorScheme.background == Color.Black
    val isCosmicDark = isDark && !isPureAmoled && MaterialTheme.colorScheme.background == SalviaTokens.Colors.Bg
    val drawCosmicGlow = isCosmicDark || isIncognito
    val background =
        when {
            !isDark -> MaterialTheme.colorScheme.background
            isIncognito -> IncognitoBg
            isPureAmoled -> Color.Black
            else -> MaterialTheme.colorScheme.background
        }

    val nebulaColorA = if (isIncognito) StealthViolet else CosmicViolet
    val nebulaColorB = if (isIncognito) NebulaMagenta else SapphireBlue
    val nebulaColorC = if (isIncognito) Color(0xFF3B0764) else ElectricCyan
    val starAccent = if (isIncognito) Color(0xFFE9D5FF) else ElectricCyan

    val constellationAlpha = if (isIncognito) 0.10f else 0.08f
    val starAlphaScale = if (isIncognito) 0.90f else 1.0f

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(background)
                .drawBehind {
                    if (drawCosmicGlow) {
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            nebulaColorA.copy(alpha = if (isIncognito) 0.34f else 0.28f),
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.12f, -30.dp.toPx()),
                                    radius = size.maxDimension * 0.56f,
                                ),
                        )
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            nebulaColorB.copy(alpha = if (isIncognito) 0.26f else 0.24f),
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.95f, size.height * 0.42f),
                                    radius = size.maxDimension * 0.48f,
                                ),
                        )
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors =
                                        listOf(
                                            nebulaColorC.copy(alpha = if (isIncognito) 0.16f else 0.12f),
                                            Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.30f, size.height * 0.92f),
                                    radius = size.maxDimension * 0.46f,
                                ),
                        )
                        if (showEmblemWatermark) {
                            ConstellationPairs.forEach { (startIdx, endIdx) ->
                                val a = CosmicStarField[startIdx]
                                val b = CosmicStarField[endIdx]
                                drawLine(
                                    color = starAccent.copy(alpha = constellationAlpha),
                                    start = Offset(a.xFraction * size.width, a.yFraction * size.height),
                                    end = Offset(b.xFraction * size.width, b.yFraction * size.height),
                                    strokeWidth = 0.75.dp.toPx(),
                                )
                            }
                        }
                        CosmicStarField.forEach { star ->
                            val tint = if (star.tintCyan) starAccent else StarlightWhite
                            drawCircle(
                                color = tint.copy(alpha = star.alpha * starAlphaScale * if (showEmblemWatermark) 0.85f else 0.45f),
                                radius = star.radiusDp.dp.toPx(),
                                center = Offset(star.xFraction * size.width, star.yFraction * size.height),
                            )
                        }
                    }
                },
    ) {
        if (drawCosmicGlow) {
            Image(
                painter = painterResource(id = R.drawable.bg_cosmic_space),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .alpha(
                            when {
                                isIncognito && showEmblemWatermark -> 0.22f
                                isIncognito -> 0.14f
                                showEmblemWatermark -> 0.30f
                                else -> 0.20f
                            },
                        ),
            )
            // Soft radial vignette so text and frosted cards stay razor-sharp over the nebula
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    background.copy(alpha = if (showEmblemWatermark) 0.28f else 0.44f),
                                    background.copy(alpha = if (showEmblemWatermark) 0.18f else 0.38f),
                                    background.copy(alpha = if (showEmblemWatermark) 0.36f else 0.54f),
                                ),
                            ),
                        ),
            )
            if (showEmblemWatermark) {
                Image(
                    painter = painterResource(id = R.drawable.salvia_prism_rings_alpha),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 90.dp, y = (-50).dp)
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(0.78f)
                            .aspectRatio(1f)
                            .alpha(if (isIncognito) 0.16f else 0.20f),
                )
            }
        }
        content()
    }
}

/**
 * Pure transparent SalviaBrowxer circular emblem paired seamlessly next to the
 * crystalline handwritten SalviaBrowxer signature wordmark.
 */
@Composable
fun SalviaBrandLockup(
    emblemSize: Dp = 46.dp,
    wordmarkHeight: Dp = 32.dp,
    isIncognito: Boolean = false,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.height(emblemSize).aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (isDark) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawCircle(
                                    brush =
                                        Brush.radialGradient(
                                            listOf(
                                                (if (isIncognito) StealthViolet else ElectricCyan).copy(alpha = 0.34f),
                                                Color.Transparent,
                                            ),
                                        ),
                                    radius = size.maxDimension * 0.65f,
                                )
                            },
                )
            }
            Image(
                painter = painterResource(id = R.drawable.salvia_emblem_transparent),
                contentDescription = "SalviaBrowxer",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val wordmarkContent: @Composable () -> Unit = {
                Image(
                    painter = painterResource(id = R.drawable.salvia_signature_wordmark),
                    contentDescription = "SalviaBrowxer",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(wordmarkHeight),
                )
            }
            if (isDark) {
                wordmarkContent()
            } else {
                // Keep the crystalline starlight wordmark gleaming sharply in Light theme
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A122C).copy(alpha = 0.90f))
                            .border(0.8.dp, ElectricCyan.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    wordmarkContent()
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isIncognito) StealthViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun rememberIsPureAmoled(isIncognito: Boolean = false): Boolean {
    val background = MaterialTheme.colorScheme.background
    return remember(isIncognito, background) {
        !isIncognito && background == Color.Black
    }
}

@Composable
fun cosmicCardSurfaceColor(
    isIncognito: Boolean = false,
    elevated: Boolean = false,
): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val isPureAmoled = !isIncognito && MaterialTheme.colorScheme.background == Color.Black
    val isCosmicDark = isDark && !isPureAmoled && MaterialTheme.colorScheme.background == SalviaTokens.Colors.Bg
    return when {
        !isDark -> if (elevated) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        isIncognito -> if (elevated) Color(0xFF1A1038).copy(alpha = 0.86f) else IncognitoSurface.copy(alpha = 0.82f)
        isPureAmoled -> if (elevated) Color(0xFF11151F) else Color(0xFF07090F)
        isCosmicDark -> if (elevated) SalviaTokens.Colors.Surface2.copy(alpha = 0.84f) else SalviaTokens.Colors.Surface1.copy(alpha = 0.78f)
        else -> if (elevated) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    }
}

@Composable
fun cosmicHairlineColor(isIncognito: Boolean = false): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    return when {
        !isDark -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        isIncognito -> StealthViolet.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.11f)
    }
}

@Composable
fun PrismHairline(
    isIncognito: Boolean = false,
    height: Dp = 1.dp,
    alpha: Float = 0.75f,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val colors =
        when {
            !isDark -> {
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.28f),
                    MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.60f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = alpha * 0.45f),
                    MaterialTheme.colorScheme.primary.copy(alpha = alpha * 0.22f),
                )
            }

            isIncognito -> {
                listOf(
                    StealthViolet.copy(alpha = alpha * 0.55f),
                    NebulaMagenta.copy(alpha = alpha),
                    ChromeSilver.copy(alpha = alpha * 0.65f),
                    StealthViolet.copy(alpha = alpha * 0.55f),
                )
            }

            else -> {
                listOf(
                    SapphireBlue.copy(alpha = alpha * 0.55f),
                    ElectricCyan.copy(alpha = alpha),
                    NebulaMagenta.copy(alpha = alpha * 0.82f),
                    CosmicViolet.copy(alpha = alpha * 0.6f),
                )
            }
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .background(Brush.horizontalGradient(colors)),
    )
}

@Composable
fun glassCardModifier(
    cornerRadius: Dp = 20.dp,
    isActive: Boolean = false,
    isIncognito: Boolean = false,
): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val isPureAmoled = !isIncognito && MaterialTheme.colorScheme.background == Color.Black
    val isCosmicDark = isDark && !isPureAmoled && MaterialTheme.colorScheme.background == SalviaTokens.Colors.Bg
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush =
        when {
            !isDark -> {
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                )
            }

            isIncognito -> {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1A1038).copy(alpha = if (isActive) 0.90f else 0.78f),
                        IncognitoSurface.copy(alpha = if (isActive) 0.92f else 0.82f),
                    ),
                )
            }

            isPureAmoled -> {
                Brush.verticalGradient(
                    listOf(
                        if (isActive) Color(0xFF111827) else Color(0xFF0A0D14),
                        Color(0xFF05070B),
                    ),
                )
            }

            isCosmicDark -> {
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0E1A3E).copy(alpha = if (isActive) 0.86f else 0.72f),
                        ObsidianSurface.copy(alpha = if (isActive) 0.90f else 0.76f),
                    ),
                )
            }

            else -> {
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        }

    val borderBrush =
        when {
            !isDark -> {
                Brush.linearGradient(
                    listOf(
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    ),
                )
            }

            isActive && isIncognito -> {
                Brush.linearGradient(listOf(StealthViolet, NebulaMagenta, ChromeSilver.copy(alpha = 0.75f)))
            }

            isActive -> {
                Brush.linearGradient(listOf(ElectricCyan, SapphireGlow, NebulaMagenta, ChromeSilver.copy(alpha = 0.72f)))
            }

            isIncognito -> {
                Brush.linearGradient(listOf(StealthViolet.copy(alpha = 0.42f), NebulaMagenta.copy(alpha = 0.26f)))
            }

            isPureAmoled -> {
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f)))
            }

            else -> {
                Brush.linearGradient(
                    listOf(
                        SapphireGlow.copy(alpha = 0.40f),
                        ElectricCyan.copy(alpha = 0.26f),
                        CosmicViolet.copy(alpha = 0.30f),
                    ),
                )
            }
        }

    return Modifier
        .clip(shape)
        .background(bgBrush)
        .border(width = if (isActive) 1.5.dp else 0.9.dp, brush = borderBrush, shape = shape)
}
