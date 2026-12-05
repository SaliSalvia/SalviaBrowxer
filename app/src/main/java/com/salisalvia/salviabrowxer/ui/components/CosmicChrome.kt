package com.salisalvia.salviabrowxer.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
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
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.ObsidianBg
import com.salisalvia.salviabrowxer.ui.theme.ObsidianSurface
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet

/**
 * Full-bleed deep cosmic space backdrop using the bespoke starfield nebula image,
 * optional large softly-blurred emblem watermark, and lightweight GPU radial prism glows
 * so the SalviaBrowxer UI floats inside empty starry space.
 */
@Composable
fun CosmicSpaceBackdrop(
    isIncognito: Boolean = false,
    showEmblemWatermark: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val background =
        when {
            !isDark -> MaterialTheme.colorScheme.background
            isIncognito -> IncognitoBg
            else -> SalviaTokens.Colors.Bg
        }
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(background)
                .drawBehind {
                    if (isDark) {
                        val violet = if (isIncognito) StealthViolet else SalviaTokens.Colors.Violet
                        val blue = if (isIncognito) NebulaMagenta else SalviaTokens.Colors.Blue
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors = listOf(violet.copy(alpha = if (isIncognito) 0.38f else 0.32f), Color.Transparent),
                                    center = Offset(0f, -40.dp.toPx()),
                                    radius = 380.dp.toPx(),
                                ),
                        )
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colors = listOf(blue.copy(alpha = if (isIncognito) 0.28f else 0.22f), Color.Transparent),
                                    center = Offset(size.width, size.height * 0.55f),
                                    radius = 320.dp.toPx(),
                                ),
                        )
                    }
                },
    ) {
        content()
    }
}

@Composable
fun PrismHairline(
    isIncognito: Boolean = false,
    height: Dp = 1.dp,
    alpha: Float = 0.75f,
    modifier: Modifier = Modifier,
) {
    val colors =
        if (isIncognito) {
            listOf(
                StealthViolet.copy(alpha = alpha * 0.55f),
                NebulaMagenta.copy(alpha = alpha),
                ChromeSilver.copy(alpha = alpha * 0.65f),
                StealthViolet.copy(alpha = alpha * 0.55f),
            )
        } else {
            listOf(
                SapphireBlue.copy(alpha = alpha * 0.55f),
                ElectricCyan.copy(alpha = alpha),
                NebulaMagenta.copy(alpha = alpha * 0.85f),
                CosmicViolet.copy(alpha = alpha * 0.6f),
            )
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
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush =
        if (isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF0A1434).copy(alpha = if (isActive) 0.86f else 0.72f),
                    ObsidianSurface.copy(alpha = if (isActive) 0.90f else 0.78f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.surface,
                ),
            )
        }

    val borderBrush =
        when {
            isActive && isIncognito -> {
                Brush.linearGradient(listOf(StealthViolet, NebulaMagenta, ChromeSilver.copy(alpha = 0.7f)))
            }

            isActive -> {
                Brush.linearGradient(listOf(ElectricCyan, SapphireGlow, NebulaMagenta, ChromeSilver.copy(alpha = 0.7f)))
            }

            isIncognito -> {
                Brush.linearGradient(listOf(StealthViolet.copy(alpha = 0.42f), NebulaMagenta.copy(alpha = 0.28f)))
            }

            else -> {
                Brush.linearGradient(
                    listOf(SapphireGlow.copy(alpha = 0.42f), ElectricCyan.copy(alpha = 0.28f), CosmicViolet.copy(alpha = 0.32f)),
                )
            }
        }

    return Modifier
        .clip(shape)
        .background(bgBrush)
        .border(width = if (isActive) 1.5.dp else 0.9.dp, brush = borderBrush, shape = shape)
}
