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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.RecentlyClosedTabEntity
import com.salisalvia.salviabrowxer.data.local.TabGroupEntity
import com.salisalvia.salviabrowxer.engine.TabQuery
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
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
    tabGroups: List<TabGroupEntity> = emptyList(),
    onCreateTabGroup: (title: String, colorHex: String, tabId: String?) -> Unit = { _, _, _ -> },
    onAssignTabToGroup: (tabId: String, groupId: String?) -> Unit = { _, _ -> },
    onDeleteTabGroup: (groupId: String) -> Unit = {},
    undoClosedTab: RecentlyClosedTabEntity? = null,
    onUndoClosedTab: () -> Unit = {},
    onDismissUndoClosedTab: () -> Unit = {},
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    var showIncognitoOnly by remember(activeTab?.isIncognito) {
        mutableStateOf(activeTab?.isIncognito == true)
    }
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var tabPendingGroupId by remember { mutableStateOf<String?>(null) }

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
        remember(displayedTabs, tabQuery, selectedGroupId, showIncognitoOnly) {
            val query = tabQuery.trim()
            val groupFiltered =
                if (!showIncognitoOnly && selectedGroupId != null) {
                    displayedTabs.filter { it.tabGroupId == selectedGroupId }
                } else {
                    displayedTabs
                }
            if (query.isBlank()) {
                groupFiltered
            } else {
                groupFiltered.filter { TabQuery.matches(it.title, it.url, query) }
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

            Spacer(modifier = Modifier.height(10.dp))

            // Visual Tab Groups bar (normal tabs only)
            if (!showIncognitoOnly) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CosmicGroupChip(
                        label = u.readingAll,
                        selected = selectedGroupId == null,
                        accentColor = ElectricCyan,
                        showDot = false,
                        onClick = { selectedGroupId = null },
                        testTag = "tab_group_chip_all",
                    )
                    tabGroups.forEach { group ->
                        val groupColor = parseGroupColor(group.colorHex)
                        val count = normalTabs.count { it.tabGroupId == group.id }
                        CosmicGroupChip(
                            label = "${group.title} ($count)",
                            selected = selectedGroupId == group.id,
                            accentColor = groupColor,
                            showDot = true,
                            onClick = { selectedGroupId = if (selectedGroupId == group.id) null else group.id },
                            testTag = "tab_group_chip_${group.id}",
                        )
                    }
                    CosmicGroupChip(
                        label = u.tabGroupCreate,
                        selected = false,
                        accentColor = SapphireGlow,
                        showDot = false,
                        icon = Icons.Default.CreateNewFolder,
                        onClick = { showNewGroupDialog = true },
                        testTag = "tab_group_create_button",
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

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
                            groupColor = tabGroups.firstOrNull { it.id == tab.tabGroupId }?.let { parseGroupColor(it.colorHex) },
                            onSelect = { onSelectTab(tab.id) },
                            onClose = { onCloseTab(tab.id) },
                            onTogglePin = { onTogglePinTab(tab.id) },
                            onDuplicate = { onDuplicateTab(tab.id) },
                            onAssignGroup = { tabPendingGroupId = tab.id },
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
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onReopenRecentlyClosed(closed) }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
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

            // Persistent Undo Last Closed Tab banner
            androidx.compose.animation.AnimatedVisibility(visible = undoClosedTab != null && !showIncognitoOnly) {
                undoClosedTab?.let { closed ->
                    Surface(
                        color = cosmicCardSurfaceColor(elevated = true),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .testTag("undo_closed_tab_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${u.tabUndoClosed}: ${closed.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onUndoClosedTab, modifier = Modifier.testTag("undo_closed_tab_action")) {
                                Text(u.tabUndoAction, fontWeight = FontWeight.Bold, color = ElectricCyan)
                            }
                            IconButton(onClick = onDismissUndoClosedTab) {
                                Icon(Icons.Default.Close, contentDescription = s.closeDesc, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Bottom Frosted Glass Actions Dock
            Surface(
                tonalElevation = 0.dp,
                color = cosmicCardSurfaceColor(isIncognito = showIncognitoOnly).copy(alpha = if (isDark) 0.90f else 0.96f),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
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

    if (showNewGroupDialog) {
        var name by remember { mutableStateOf("") }
        val palette = listOf("#38BDF8", "#A78BFA", "#34D399", "#FBBF24", "#FB7185", "#F97316")
        var colorHex by remember { mutableStateOf(palette.first()) }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = cosmicCardSurfaceColor(elevated = true),
            title = { Text(u.tabGroupCreate) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(u.tabGroupNameHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tab_group_name_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        palette.forEach { hex ->
                            val c = parseGroupColor(hex)
                            Box(
                                modifier =
                                    Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .clickable { colorHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (colorHex == hex) 3.dp else 1.dp,
                                                color = if (colorHex == hex) Color.White else Color.Transparent,
                                                shape = CircleShape,
                                            ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateTabGroup(name, colorHex, null)
                        showNewGroupDialog = false
                    },
                    modifier = Modifier.testTag("tab_group_save_button"),
                ) { Text(u.ok) }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text(u.cancel) }
            },
        )
    }

    tabPendingGroupId?.let { targetTabId ->
        AlertDialog(
            onDismissRequest = { tabPendingGroupId = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = cosmicCardSurfaceColor(elevated = true),
            title = { Text(u.tabGroupAssign) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        onClick = {
                            onAssignTabToGroup(targetTabId, null)
                            tabPendingGroupId = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(u.tabGroupUngroup) }
                    tabGroups.forEach { g ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onAssignTabToGroup(targetTabId, g.id)
                                        tabPendingGroupId = null
                                    }.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(parseGroupColor(g.colorHex)))
                            Spacer(Modifier.width(8.dp))
                            Text(g.title, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteTabGroup(g.id) }) {
                                Icon(Icons.Default.Close, contentDescription = u.tabGroupDelete, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { tabPendingGroupId = null }) { Text(u.close) }
            },
        )
    }
}

private fun parseGroupColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ElectricCyan)

@Composable
private fun CosmicGroupChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    showDot: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor.copy(alpha = 0.20f) else cosmicCardSurfaceColor(elevated = true),
        border =
            androidx.compose.foundation.BorderStroke(
                width = if (selected) 1.2.dp else 0.9.dp,
                color = if (selected) accentColor.copy(alpha = 0.72f) else cosmicHairlineColor(),
            ),
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .sizeIn(minHeight = 40.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showDot) {
                Box(
                    modifier =
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                )
            }
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TabGridCard(
    tab: BrowserTab,
    isActive: Boolean,
    groupColor: Color? = null,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onAssignGroup: () -> Unit = {},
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
    val isPureAmoled = !tab.isIncognito && MaterialTheme.colorScheme.background == Color.Black
    val cardBrush =
        when {
            !isDark && tab.isIncognito -> {
                Brush.verticalGradient(listOf(Color(0xFFEDE9FE), Color(0xFFF5F3FF)))
            }

            !isDark -> {
                Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                )
            }

            tab.isIncognito -> {
                Brush.verticalGradient(listOf(Color(0xFF1A1038).copy(alpha = 0.88f), Color(0xFF0B061C).copy(alpha = 0.92f)))
            }

            isPureAmoled -> {
                Brush.verticalGradient(listOf(Color(0xFF11151F), Color(0xFF06080D)))
            }

            else -> {
                Brush.verticalGradient(listOf(Color(0xFF0E1A3E).copy(alpha = 0.84f), ObsidianSurface.copy(alpha = 0.88f)))
            }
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
                    .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (groupColor != null && !tab.isIncognito) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(groupColor, groupColor.copy(alpha = 0.35f)))),
                )
            }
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

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = if (tab.isStartPage) s.startPageSubUrl else tab.url,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else if (isActive) {
                        Text(
                            text = s.tabActiveLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (tab.isIncognito) StealthViolet else ElectricCyan,
                            maxLines = 1,
                        )
                    } else if (tab.isHibernated) {
                        Text(
                            text = s.tabHibernatedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChromeSilver.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }

                val uCard = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier =
                            Modifier
                                .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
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
                                .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                .testTag("duplicate_tab_${tab.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = s.tabDuplicateDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (!tab.isIncognito) {
                        IconButton(
                            onClick = onAssignGroup,
                            modifier =
                                Modifier
                                    .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                    .testTag("group_tab_${tab.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = uCard.tabGroupAssign,
                                tint = groupColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
