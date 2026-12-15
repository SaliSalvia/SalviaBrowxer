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
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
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
) {
    val s = LocalAppStrings.current
    val reduceMotion = rememberReduceMotion()
    val canGoBack = !tab.isStartPage || tab.canGoBack
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp)
                .navigationBarsPadding()
                .height(64.dp),
        color = SalviaTokens.Colors.Surface2.copy(alpha = 0.96f),
        shape = SalviaTokens.Shapes.Pill,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 6.dp),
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
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = 0.4f,
                            )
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
                            MaterialTheme.colorScheme.onSurfaceVariant
                                .copy(
                                    alpha = 0.4f,
                                )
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
                            .background(if (tab.isStartPage) SalviaTokens.tint18(SalviaTokens.Colors.Blue) else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Home,
                        contentDescription = s.navHomeDesc,
                        tint = if (tab.isStartPage) SalviaTokens.Colors.Blue else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenTabSwitcher)
                        .testTag("tab_switcher_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(26.dp)
                            .border(2.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), RoundedCornerShape(8.dp)),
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
                            count.toString(),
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
            IconButton(
                onClick = onOpenExtensions,
                modifier = Modifier.weight(1f).size(48.dp).testTag("nav_extensions_button"),
            ) {
                Icon(
                    Icons.Default.Extension,
                    contentDescription = s.navExtensionsDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
