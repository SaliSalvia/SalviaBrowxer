package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.engine.OmniboxCandidate
import com.salisalvia.salviabrowxer.engine.OmniboxSuggestionKind
import com.salisalvia.salviabrowxer.engine.OmniboxSuggestionProvider
import com.salisalvia.salviabrowxer.ui.ActiveSheet
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.CosmicViolet
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserTopBar(
    tab: BrowserTab,
    isBookmarked: Boolean,
    adBlockEnabled: Boolean,
    activeExtensionsCount: Int,
    findInPageActive: Boolean,
    findQuery: String,
    /** Local history/bookmark/tab candidates for the omnibox dropdown (Wave 2). */
    omniboxCandidates: List<OmniboxCandidate> = emptyList(),
    onNavigate: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onCreateIncognitoTab: () -> Unit,
    onFindQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onCloseFind: () -> Unit,
    onSharePage: () -> Unit = {},
    onToggleReaderMode: () -> Unit = {},
    onPrintPage: () -> Unit = {},
    onVoiceSearch: () -> Unit = {},
) {
    val s = LocalAppStrings.current
    val reduceMotion = rememberReduceMotion()
    val focusManager = LocalFocusManager.current
    var urlInput by remember(tab.id, tab.url) { mutableStateOf(TextFieldValue(tab.url)) }
    var isFocused by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    // Select-all omnibox behaviour: touching the address bar selects the whole URL so the
    // next keystroke replaces it (one tap + type = new address), while later taps inside an
    // active editing session still place the caret normally.
    val omniboxInteractionSource = remember { MutableInteractionSource() }
    var omniboxEditedDuringFocus by remember { mutableStateOf(false) }

    fun selectAllOmniboxText() {
        val text = urlInput.text
        if (text.isNotEmpty() && urlInput.selection.length != text.length) {
            urlInput = urlInput.copy(selection = TextRange(0, text.length))
        }
    }

    val omniboxPressed by omniboxInteractionSource.collectIsPressedAsState()
    LaunchedEffect(omniboxPressed) {
        if (omniboxPressed && !omniboxEditedDuringFocus) selectAllOmniboxText()
    }

    LaunchedEffect(tab.url, isFocused) {
        if (!isFocused) {
            urlInput = TextFieldValue(tab.url)
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val barColor = if (!isDark) MaterialTheme.colorScheme.surface else SalviaTokens.Colors.Bg.copy(alpha = 0.94f)
    // Ranked from the user's own data only; incognito candidates are already filtered by the provider.
    val omniboxSuggestions =
        if (isFocused && urlInput.text.isNotBlank()) {
            OmniboxSuggestionProvider.suggest(
                query = urlInput.text,
                candidates = omniboxCandidates,
                incognito = tab.isIncognito,
            )
        } else {
            emptyList()
        }

    Surface(
        color = barColor,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Shield colour communicates protection state; the existing site-info action is unchanged.
                    val shieldAccent =
                        when {
                            tab.isIncognito -> SalviaTokens.Colors.Violet
                            !tab.isSecureHttps && !tab.isStartPage -> SalviaTokens.Colors.Rose
                            adBlockEnabled -> SalviaTokens.Colors.Green
                            else -> SalviaTokens.Colors.Amber
                        }
                    Surface(
                        shape = SalviaTokens.Shapes.Chip,
                        color = shieldAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, shieldAccent.copy(alpha = 0.34f)),
                        modifier =
                            Modifier
                                .minimumInteractiveComponentSize()
                                .clip(SalviaTokens.Shapes.Chip)
                                .clickable { onOpenSheet(ActiveSheet.SITE_INFO) }
                                .testTag("site_shield_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector =
                                    when {
                                        tab.isIncognito -> Icons.Default.VisibilityOff
                                        tab.isStartPage -> Icons.Default.Shield
                                        tab.isSecureHttps -> Icons.Default.Lock
                                        else -> Icons.Default.Warning
                                    },
                                contentDescription = s.securityStatusDesc,
                                tint = shieldAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            AnimatedContent(
                                targetState = tab.totalBlockedOnTab,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        fadeIn(tween(SalviaMotion.Duration.Micro)) togetherWith fadeOut(tween(SalviaMotion.Duration.Micro))
                                    } else {
                                        (
                                            slideInVertically(tween(SalviaMotion.Duration.Counter)) { height -> height / 3 } +
                                                fadeIn(tween(SalviaMotion.Duration.Counter))
                                        ) togetherWith
                                            (
                                                slideOutVertically(tween(SalviaMotion.Duration.Micro)) { height -> -height / 3 } +
                                                    fadeOut(tween(SalviaMotion.Duration.Micro))
                                            )
                                    }
                                },
                                label = "shield_blocked_count",
                            ) { blockedCount ->
                                if (blockedCount > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = blockedCount.toString(),
                                            style =
                                                MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Omnibox URL / Search Field
                    val omniboxBorderColor by animateColorAsState(
                        targetValue = if (isFocused) ElectricCyan else SapphireGlow.copy(alpha = 0.45f),
                        animationSpec = tween(SalviaMotion.Duration.Short),
                        label = "omnibox_border",
                    )
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(SalviaTokens.Shapes.Field)
                                .background(SalviaTokens.Colors.Surface2)
                                .border(
                                    width = if (isFocused) 1.5.dp else 1.dp,
                                    color = omniboxBorderColor,
                                    shape = SalviaTokens.Shapes.Field,
                                ).padding(start = 16.dp, end = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                BasicTextField(
                                    value = urlInput,
                                    onValueChange = {
                                        urlInput = it
                                        if (isFocused) omniboxEditedDuringFocus = true
                                    },
                                    singleLine = true,
                                    textStyle =
                                        TextStyle(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 13.sp,
                                        ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions =
                                        KeyboardActions(
                                            onGo = {
                                                focusManager.clearFocus()
                                                onNavigate(urlInput.text)
                                            },
                                        ),
                                    interactionSource = omniboxInteractionSource,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .onFocusChanged { focusState ->
                                                isFocused = focusState.isFocused
                                                if (focusState.isFocused) {
                                                    omniboxEditedDuringFocus = false
                                                    selectAllOmniboxText()
                                                }
                                            }.testTag("omnibox_input"),
                                    decorationBox = { innerTextField ->
                                        if (urlInput.text.isEmpty()) {
                                            Text(
                                                text = if (tab.isIncognito) s.searchOrUrlIncognitoHint else s.searchOrUrlHint,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        innerTextField()
                                    },
                                )
                            }

                            if (isFocused && urlInput.text.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        urlInput = TextFieldValue("")
                                        omniboxEditedDuringFocus = false
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = s.clearUrlDesc,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else if (!tab.isStartPage) {
                                IconButton(
                                    onClick = onReloadOrStop,
                                    modifier =
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("reload_stop_button"),
                                ) {
                                    Icon(
                                        imageVector = if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                        contentDescription = if (tab.isLoading) s.stopLoadingDesc else s.reloadDesc,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    // The start page has no URL, so voice input lives here instead of on every page.
                    if (tab.isStartPage) {
                        IconButton(
                            onClick = onVoiceSearch,
                            modifier = Modifier.testTag("voice_search_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = s.voiceSearchDesc,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Quick Extensions Icon with active count dot
                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(
                            onClick = { onOpenSheet(ActiveSheet.EXTENSIONS) },
                            modifier = Modifier.testTag("top_extensions_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Extension,
                                contentDescription = s.extensionsDesc,
                                tint =
                                    if (activeExtensionsCount >
                                        0
                                    ) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                        }
                        if (activeExtensionsCount > 0) {
                            Box(
                                modifier =
                                    Modifier
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary),
                            )
                        }
                    }

                    // Overflow menu (bookmarks, history, downloads, share, print, settings…).
                    // BrowserMenuSheet has no other entry point, so without this button the
                    // whole menu, including Settings, was unreachable.
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("browser_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = s.browserMenuDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Omnibox completion dropdown (local history, bookmarks and open tabs)
                AnimatedVisibility(visible = isFocused && omniboxSuggestions.isNotEmpty()) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(SalviaTokens.Shapes.Card)
                                .background(SalviaTokens.Colors.Surface2)
                                .border(
                                    width = 1.dp,
                                    color = SapphireGlow.copy(alpha = 0.35f),
                                    shape = SalviaTokens.Shapes.Card,
                                ).testTag("omnibox_suggestions"),
                    ) {
                        omniboxSuggestions.forEach { suggestion ->
                            val suggestionIcon =
                                when (suggestion.kind) {
                                    OmniboxSuggestionKind.HISTORY -> Icons.Default.History
                                    OmniboxSuggestionKind.BOOKMARK -> Icons.Default.Bookmark
                                    OmniboxSuggestionKind.OPEN_TAB -> Icons.AutoMirrored.Filled.OpenInNew
                                }
                            val suggestionDesc =
                                when (suggestion.kind) {
                                    OmniboxSuggestionKind.HISTORY -> s.omniboxHistoryDesc
                                    OmniboxSuggestionKind.BOOKMARK -> s.omniboxBookmarkDesc
                                    OmniboxSuggestionKind.OPEN_TAB -> s.omniboxOpenTabDesc
                                }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            urlInput = TextFieldValue(suggestion.url)
                                            focusManager.clearFocus()
                                            onNavigate(suggestion.url)
                                        }.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = suggestionIcon,
                                    contentDescription = suggestionDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = suggestion.url,
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                            ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
