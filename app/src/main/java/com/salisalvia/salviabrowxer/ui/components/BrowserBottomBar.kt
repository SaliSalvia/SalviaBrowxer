package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion

@Suppress("LongParameterList", "LongMethod", "FunctionNaming")
@Composable
fun BrowserBottomBar(
    tab: BrowserTab,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    activeExtensionsCount: Int = 0,
    usePersianDigits: Boolean = false,
) {
    val s = LocalAppStrings.current
    val reduceMotion = rememberReduceMotion()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val canGoBack = !tab.isStartPage || tab.canGoBack
    val pillAccent = if (tab.isIncognito) StealthViolet else MaterialTheme.colorScheme.primary
    val borderBrush =
        when {
            !isDark -> {
                Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    ),
                )
            }

            tab.isIncognito -> {
                Brush.horizontalGradient(
                    listOf(
                        StealthViolet.copy(alpha = 0.42f),
                        NebulaMagenta.copy(alpha = 0.32f),
                        StealthViolet.copy(alpha = 0.28f),
                    ),
                )
            }

            else -> {
                Brush.horizontalGradient(
                    listOf(
                        ElectricCyan.copy(alpha = 0.32f),
                        SapphireGlow.copy(alpha = 0.22f),
                        NebulaMagenta.copy(alpha = 0.24f),
                    ),
                )
            }
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 12.dp),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .border(1.dp, borderBrush, SalviaTokens.Shapes.Pill),
            color = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true).copy(alpha = if (isDark) 0.94f else 0.98f),
            shape = SalviaTokens.Shapes.Pill,
            tonalElevation = 0.dp,
            shadowElevation = if (isDark) 12.dp else 6.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = canGoBack,
                    modifier = Modifier.weight(1f).size(48.dp).testTag("nav_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = s.navBackDesc,
                        tint =
                            if (canGoBack) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                            },
                    )
                }
                IconButton(
                    onClick = onForward,
                    enabled = tab.canGoForward,
                    modifier = Modifier.weight(1f).size(48.dp).testTag("nav_forward_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = s.navForwardDesc,
                        tint =
                            if (tab.canGoForward) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                            },
                    )
                }
                IconButton(
                    onClick = onHome,
                    modifier = Modifier.weight(1f).size(48.dp).testTag("nav_home_button"),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (tab.isStartPage) pillAccent.copy(alpha = 0.20f) else Color.Transparent)
                                .border(
                                    width = if (tab.isStartPage) 1.dp else 0.dp,
                                    color = if (tab.isStartPage) pillAccent.copy(alpha = 0.45f) else Color.Transparent,
                                    shape = CircleShape,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Home,
                            contentDescription = s.navHomeDesc,
                            tint = if (tab.isStartPage) pillAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenTabSwitcher)
                            .testTag("tab_switcher_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(26.dp)
                                .border(
                                    1.8.dp,
                                    if (tab.isIncognito) {
                                        StealthViolet.copy(
                                            alpha = 0.85f,
                                        )
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                                    },
                                    RoundedCornerShape(8.dp),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = tabCount,
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(tween(SalviaMotion.Duration.Micro)) togetherWith fadeOut(tween(SalviaMotion.Duration.Micro))
                                } else {
                                    (
                                        slideInVertically(tween(SalviaMotion.Duration.Counter)) { height -> height / 2 } +
                                            fadeIn(tween(SalviaMotion.Duration.Counter))
                                    ) togetherWith
                                        (
                                            slideOutVertically(tween(SalviaMotion.Duration.CounterExit)) { height -> -height / 2 } +
                                                fadeOut(tween(SalviaMotion.Duration.CounterExit))
                                        )
                                }
                            },
                            label = "bottom_bar_tab_count",
                        ) { count ->
                            Text(
                                LocaleFormatting.formatNumber(count, usePersianDigits),
                                color = MaterialTheme.colorScheme.onSurface,
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(
                            onClick = onOpenExtensions,
                            modifier = Modifier.size(48.dp).testTag("nav_extensions_button"),
                        ) {
                            Icon(
                                Icons.Default.Extension,
                                contentDescription = s.navExtensionsDesc,
                                tint =
                                    if (activeExtensionsCount > 0) {
                                        pillAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                        }
                        if (activeExtensionsCount > 0) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 9.dp, end = 9.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary),
                            )
                        }
                    }
                }
            }
        }
    }
}
