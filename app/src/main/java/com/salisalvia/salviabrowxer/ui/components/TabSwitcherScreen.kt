package com.salisalvia.salviabrowxer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.RecentlyClosedTabEntity
import com.salisalvia.salviabrowxer.engine.TabQuery
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.ChromeSilver
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.EmeraldShield
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.ObsidianSurface
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StarlightWhite
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

@Composable
fun TabSwitcherScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (isIncognito: Boolean) -> Unit,
    onCloseAllIncognito: () -> Unit,
    onDismiss: () -> Unit,
    recentlyClosedTabs: List<com.salisalvia.salviabrowxer.data.local.RecentlyClosedTabEntity> = emptyList(),
    onReopenRecentlyClosed: (com.salisalvia.salviabrowxer.data.local.RecentlyClosedTabEntity) -> Unit = {},
    onTogglePinTab: (String) -> Unit = {},
    onDuplicateTab: (String) -> Unit = {},
    onCloseOtherTabs: () -> Unit = {},
    onClearRecentlyClosed: () -> Unit = {},
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    var showIncognitoOnly by remember(activeTab?.isIncognito) {
        mutableStateOf(activeTab?.isIncognito == true)
    }

    val normalTabs = remember(tabs) { tabs.filterNot { it.isIncognito } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isIncognito } }
    val displayedTabs = if (showIncognitoOnly) incognitoTabs else normalTabs
    var tabQuery by remember { mutableStateOf("") }
    // The search field is only rendered while 3+ tabs exist (see below). Without this reset a
    // query would keep filtering the grid after the field disappears — with no way to clear it.
    LaunchedEffect(displayedTabs.size) {
        if (displayedTabs.size <= 2 && tabQuery.isNotEmpty()) tabQuery = ""
    }
    val visibleTabs =
        remember(displayedTabs, tabQuery) {
            val query = tabQuery.trim()
            if (query.isBlank()) {
                displayedTabs
            } else {
                displayedTabs.filter { TabQuery.matches(it.title, it.url, query) }
            }
        }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f

    CosmicSpaceBackdrop(isIncognito = showIncognitoOnly) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
        ) {
            // Top Header
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = String.format(s.tabManagerTitleFormat, tabs.size),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isDark) StarlightWhite else MaterialTheme.colorScheme.onBackground,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!showIncognitoOnly && displayedTabs.size > 1 && displayedTabs.any { it.id == activeTabId }) {
                        IconButton(
                            onClick = onCloseOtherTabs,
                            modifier = Modifier.testTag("close_other_tabs_button"),
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = s.closeOtherTabsDesc)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_tab_switcher_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = s.closeTabManagerDesc)
                    }
                }
            }

            // Salvia segmented filter — local state and original test tags are preserved.
            SalviaSegmented(
                labels =
                    listOf(
                        String.format(s.normalTabsSegmentFormat, normalTabs.size),
                        String.format(s.incognitoTabsSegmentFormat, incognitoTabs.size),
                    ),
                selectedIndex = if (showIncognitoOnly) 1 else 0,
                onSelect = { showIncognitoOnly = it == 1 },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                icons = listOf(Icons.Default.Language, Icons.Default.VisibilityOff),
                itemTestTags = listOf("segment_normal_tabs", "segment_incognito_tabs"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (displayedTabs.size > 2) {
                OutlinedTextField(
                    value = tabQuery,
                    onValueChange = { tabQuery = it },
                    singleLine = true,
                    placeholder = { Text(s.tabSearchHint, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = RoundedCornerShape(12.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("tab_search_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (visibleTabs.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(110.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.salvia_prism_rings_alpha),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .alpha(0.75f),
                            )
                            Icon(
                                imageVector = if (showIncognitoOnly) Icons.Default.VisibilityOff else Icons.Default.Language,
                                contentDescription = null,
                                tint = if (showIncognitoOnly) StealthViolet else ElectricCyan,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        if (tabQuery.isBlank()) {
                            Text(
                                text = if (showIncognitoOnly) s.noIncognitoTabs else s.noNormalTabs,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Button(
                                onClick = { onNewTab(showIncognitoOnly) },
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = if (showIncognitoOnly) StealthViolet else SapphireBlue,
                                        contentColor = StarlightWhite,
                                    ),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (showIncognitoOnly) s.createIncognitoTab else s.createNewTab)
                            }
                        } else {
                            Text(
                                text = s.noMatchingTabs,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(visibleTabs, key = { it.id }) { tab ->
                        TabGridCard(
                            tab = tab,
                            isActive = tab.id == activeTabId,
                            onSelect = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) },
                            onTogglePin = { onTogglePinTab(tab.id) },
                            onDuplicate = { onDuplicateTab(tab.id) },
                        )
                    }
                }
            }

            // Recently closed tabs
            if (recentlyClosedTabs.isNotEmpty() && !showIncognitoOnly) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = s.tabRecentlyClosedTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onClearRecentlyClosed,
                            modifier = Modifier.testTag("clear_recently_closed_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = s.clearRecentlyClosedDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    recentlyClosedTabs.take(5).forEach { closed ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onReopenRecentlyClosed(closed) }
                                    .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = closed.title,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Bottom Frosted Glass Actions Dock
            Surface(
                tonalElevation = 0.dp,
                color = if (isDark) ObsidianSurface.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PrismHairline(isIncognito = showIncognitoOnly)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onNewTab(false) },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF031524),
                                ),
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("new_normal_tab_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.newTabButton, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onNewTab(true) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("new_incognito_tab_button"),
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = StealthViolet)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.incognitoButton, color = StealthViolet)
                        }

                        if (incognitoTabs.isNotEmpty()) {
                            IconButton(
                                onClick = onCloseAllIncognito,
                                modifier =
                                    Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                        .testTag("burn_incognito_tabs_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = s.burnIncognitoDesc,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabGridCard(
    tab: BrowserTab,
    isActive: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
) {
    val s = LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val swipeOffset = remember(tab.id) { Animatable(0f) }
    var cardWidthPx by remember(tab.id) { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val targetBorder =
        when {
            isActive && tab.isIncognito -> StealthViolet
            isActive -> ElectricCyan
            else -> SapphireGlow.copy(alpha = 0.35f)
        }
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = if (reduceMotion) tween(SalviaMotion.Duration.Micro) else SalviaMotion.move(SalviaMotion.Duration.Short),
        label = "tab_border",
    )
    val cardBrush =
        when {
            !isDark && tab.isIncognito -> Brush.verticalGradient(listOf(Color(0xFFEDE9FE), Color(0xFFF5F3FF)))
            !isDark -> Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface))
            tab.isIncognito -> Brush.verticalGradient(listOf(Color(0xFF1A1038).copy(alpha = 0.85f), Color(0xFF0B061C).copy(alpha = 0.90f)))
            else -> Brush.verticalGradient(listOf(Color(0xFF0A1436).copy(alpha = 0.84f), ObsidianSurface.copy(alpha = 0.88f)))
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(156.dp)
                .onSizeChanged { cardWidthPx = it.width.toFloat() }
                .graphicsLayer {
                    translationX = swipeOffset.value
                    alpha =
                        if (cardWidthPx > 0f) {
                            1f - (abs(swipeOffset.value) / cardWidthPx).coerceIn(0f, 1f) * 0.28f
                        } else {
                            1f
                        }
                }.pointerInput(tab.id, cardWidthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                swipeOffset.snapTo(
                                    (swipeOffset.value + dragAmount).coerceIn(-cardWidthPx, cardWidthPx),
                                )
                            }
                        },
                        onDragEnd = {
                            val distance = swipeOffset.value
                            if (cardWidthPx > 0f && abs(distance) >= cardWidthPx * 0.35f) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    if (reduceMotion) {
                                        onClose()
                                    } else {
                                        swipeOffset.animateTo(
                                            targetValue = sign(distance) * cardWidthPx * 1.15f,
                                            animationSpec = SalviaMotion.exit(150),
                                        )
                                        onClose()
                                    }
                                }
                            } else {
                                scope.launch {
                                    if (reduceMotion) {
                                        swipeOffset.snapTo(0f)
                                    } else {
                                        swipeOffset.animateTo(
                                            targetValue = 0f,
                                            animationSpec = SalviaMotion.settle(),
                                        )
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                if (reduceMotion) {
                                    swipeOffset.snapTo(0f)
                                } else {
                                    swipeOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = SalviaMotion.settle(),
                                    )
                                }
                            }
                        },
                    )
                }.clip(RoundedCornerShape(20.dp))
                .background(cardBrush)
                .border(
                    width = if (isActive) 1.8.dp else 1.dp,
                    brush =
                        if (isActive) {
                            Brush.linearGradient(
                                if (tab.isIncognito) {
                                    listOf(StealthViolet, NebulaMagenta, ChromeSilver)
                                } else {
                                    listOf(ElectricCyan, SapphireGlow, NebulaMagenta)
                                },
                            )
                        } else {
                            Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.5f)))
                        },
                    shape = RoundedCornerShape(20.dp),
                ).clickable(onClick = onSelect)
                .testTag("tab_card_${tab.id}"),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (tab.isIncognito) Icons.Default.VisibilityOff else Icons.Default.Language,
                        contentDescription = null,
                        tint = if (tab.isIncognito) StealthViolet else ElectricCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text =
                            if (tab.isStartPage) {
                                if (tab.isIncognito) s.incognitoStartTitle else s.startPageTitle
                            } else {
                                tab.title
                            },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = s.closeTabDesc,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Text(
                text = if (tab.isStartPage) s.startPageSubUrl else tab.url,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier =
                            Modifier
                                .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                                .testTag("pin_tab_${tab.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = if (tab.isPinned) s.tabUnpinDesc else s.tabPinDesc,
                            tint = if (tab.isPinned) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier =
                            Modifier
                                .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                                .testTag("duplicate_tab_${tab.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = s.tabDuplicateDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (tab.totalBlockedOnTab > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldShield,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = String.format(s.blockedCountFormat, tab.totalBlockedOnTab),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldShield,
                        )
                    }
                } else if (isActive) {
                    Text(
                        text = s.tabActiveLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (tab.isIncognito) StealthViolet else ElectricCyan,
                    )
                } else if (tab.isHibernated) {
                    Text(
                        text = s.tabHibernatedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChromeSilver.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}
