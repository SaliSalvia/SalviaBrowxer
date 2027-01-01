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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.engine.OmniboxCandidate
import com.salisalvia.salviabrowxer.engine.OmniboxSuggestionKind
import com.salisalvia.salviabrowxer.engine.OmniboxSuggestionProvider
import com.salisalvia.salviabrowxer.ui.ActiveSheet
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.FindInPageState
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.theme.CosmicViolet
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.NebulaMagenta
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.SapphireBlue
import com.salisalvia.salviabrowxer.ui.theme.SapphireGlow
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet
import com.salisalvia.salviabrowxer.ui.theme.pressScale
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
    findInPageState: FindInPageState = FindInPageState(),
    usePersianDigits: Boolean = false,
    onAddToReadingList: () -> Unit = {},
    onOpenFireDialog: () -> Unit = {},
    bottomBarMode: Boolean = false,
    applyBottomInset: Boolean = bottomBarMode,
) {
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val reduceMotion = rememberReduceMotion()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val omniboxFocusRequester = remember { FocusRequester() }
    var urlInput by remember(tab.id, tab.url) { mutableStateOf(TextFieldValue(tab.url)) }
    var isFocused by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val omniboxInteractionSource = remember { MutableInteractionSource() }
    val overlayInteractionSource = remember { MutableInteractionSource() }
    var pendingSelectAll by remember { mutableStateOf(false) }
    var omniboxEditedDuringFocus by remember { mutableStateOf(false) }

    fun triggerSelectAllAndKeyboard() {
        val fullText = urlInput.text
        omniboxEditedDuringFocus = false
        pendingSelectAll = true
        urlInput = urlInput.copy(selection = TextRange(0, fullText.length))
        omniboxFocusRequester.requestFocus()
        keyboardController?.show()
    }

    LaunchedEffect(isFocused, pendingSelectAll) {
        if (isFocused && pendingSelectAll) {
            // Wait a frame so BasicTextField finishes attaching its selection state,
            // then guarantee the entire URL stays highlighted and the IME is visible.
            withFrameNanos { }
            if (isFocused && !omniboxEditedDuringFocus && urlInput.text.isNotEmpty()) {
                urlInput = urlInput.copy(selection = TextRange(0, urlInput.text.length))
            }
            keyboardController?.show()
            pendingSelectAll = false
        }
    }

    LaunchedEffect(tab.url, isFocused) {
        if (!isFocused) {
            urlInput = TextFieldValue(tab.url)
            pendingSelectAll = false
            omniboxEditedDuringFocus = false
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val barColor =
        when {
            !isDark -> MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            tab.isIncognito -> SalviaTokens.Colors.Bg.copy(alpha = 0.92f)
            else -> MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
        }
    val clipboardUrl =
        remember(isFocused) {
            if (!isFocused) {
                null
            } else {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                val raw =
                    cm
                        ?.primaryClip
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                        ?.trim()
                        .orEmpty()
                if (raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)) {
                    raw
                } else {
                    null
                }
            }
        }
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

    Surface(color = barColor, tonalElevation = 0.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (bottomBarMode) {
                PrismHairline(isIncognito = tab.isIncognito, height = 1.dp, alpha = 0.7f)
            }
            val insetModifier =
                when {
                    bottomBarMode && applyBottomInset -> Modifier.navigationBarsPadding()
                    bottomBarMode -> Modifier
                    else -> Modifier.statusBarsPadding()
                }
            Column(
                modifier = Modifier.fillMaxWidth().then(insetModifier).padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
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
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = LocaleFormatting.formatNumber(blockedCount, usePersianDigits),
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

                    val omniboxBorderBrush =
                        when {
                            isFocused && tab.isIncognito -> {
                                Brush.horizontalGradient(listOf(StealthViolet, NebulaMagenta))
                            }

                            isFocused -> {
                                Brush.horizontalGradient(listOf(ElectricCyan, SapphireGlow, NebulaMagenta))
                            }

                            !isDark -> {
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.40f),
                                    ),
                                )
                            }

                            tab.isIncognito -> {
                                Brush.horizontalGradient(listOf(StealthViolet.copy(alpha = 0.42f), NebulaMagenta.copy(alpha = 0.25f)))
                            }

                            else -> {
                                Brush.horizontalGradient(listOf(SapphireGlow.copy(alpha = 0.42f), ElectricCyan.copy(alpha = 0.26f)))
                            }
                        }
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(SalviaTokens.Shapes.Field)
                                .background(cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true))
                                .border(
                                    width = if (isFocused) 1.5.dp else 1.dp,
                                    brush = omniboxBorderBrush,
                                    shape = SalviaTokens.Shapes.Field,
                                ).padding(start = 16.dp, end = 6.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    BasicTextField(
                                        value = urlInput,
                                        onValueChange = { next ->
                                            if (isFocused && next.text != urlInput.text) {
                                                omniboxEditedDuringFocus = true
                                                pendingSelectAll = false
                                            }
                                            urlInput = next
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
                                                .fillMaxWidth()
                                                .focusRequester(omniboxFocusRequester)
                                                .onFocusChanged { focusState ->
                                                    val wasFocused = isFocused
                                                    isFocused = focusState.isFocused
                                                    if (focusState.isFocused && !wasFocused) {
                                                        omniboxEditedDuringFocus = false
                                                        pendingSelectAll = true
                                                        val fullText = urlInput.text
                                                        if (fullText.isNotEmpty()) {
                                                            urlInput = urlInput.copy(selection = TextRange(0, fullText.length))
                                                        }
                                                    } else if (!focusState.isFocused) {
                                                        pendingSelectAll = false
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
                                // Intercept the very first tap while browsing so Compose's pointer-up
                                // event never collapses the Select-All highlight into a mid-URL caret.
                                // Once focused, subsequent taps fall through for natural cursor editing.
                                if (!isFocused) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .matchParentSize()
                                                .clickable(
                                                    interactionSource = overlayInteractionSource,
                                                    indication = null,
                                                    onClickLabel = s.searchOrUrlHint,
                                                    onClick = { triggerSelectAllAndKeyboard() },
                                                ),
                                    )
                                }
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

                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(
                            onClick = { onOpenSheet(ActiveSheet.EXTENSIONS) },
                            modifier = Modifier.testTag("top_extensions_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Extension,
                                contentDescription = s.extensionsDesc,
                                tint =
                                    if (activeExtensionsCount > 0) {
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

                // Local-only Paste-and-go clipboard chip (never sends clipboard over network).
                AnimatedVisibility(visible = isFocused && clipboardUrl != null && clipboardUrl != tab.url) {
                    val clip = clipboardUrl.orEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                .border(
                                    width = 1.dp,
                                    color = cosmicHairlineColor(tab.isIncognito),
                                    shape = RoundedCornerShape(12.dp),
                                ).clickable {
                                    urlInput = TextFieldValue(clip)
                                    focusManager.clearFocus()
                                    onNavigate(clip)
                                }.padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("paste_and_go_chip"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPasteGo,
                            contentDescription = u.pasteAndGo,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = u.pasteAndGo,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = clip,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = isFocused && omniboxSuggestions.isNotEmpty()) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(SalviaTokens.Shapes.Card)
                                .background(cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true))
                                .border(
                                    width = 1.dp,
                                    color = cosmicHairlineColor(tab.isIncognito),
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
                                        .heightIn(min = 48.dp)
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
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
                }

                AnimatedVisibility(visible = findInPageActive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true))
                                .border(
                                    width = 1.dp,
                                    color = cosmicHairlineColor(tab.isIncognito),
                                    shape = RoundedCornerShape(14.dp),
                                ).padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        BasicTextField(
                            value = findQuery,
                            onValueChange = onFindQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (findQuery.isEmpty()) {
                                    Text(s.findInPagePlaceholder, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                }
                                inner()
                            },
                        )
                        if (findQuery.isNotBlank() && findInPageState.totalMatches >= 0) {
                            val matchText =
                                if (findInPageState.totalMatches == 0) {
                                    LocaleFormatting.formatDigits("0/0", usePersianDigits)
                                } else {
                                    LocaleFormatting.formatDigits(
                                        "${findInPageState.activeMatchOrdinal + 1}/${findInPageState.totalMatches}",
                                        usePersianDigits,
                                    )
                                }
                            Text(
                                text = matchText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color =
                                    if (findInPageState.totalMatches == 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                modifier = Modifier.padding(horizontal = 4.dp).testTag("find_match_counter"),
                            )
                        }
                        IconButton(onClick = { onFindNext(false) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = s.findPrevDesc)
                        }
                        IconButton(onClick = { onFindNext(true) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = s.findNextDesc)
                        }
                        IconButton(onClick = onCloseFind, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.Close, contentDescription = s.closeFindDesc)
                        }
                    }
                }

                val animatedProgress by animateFloatAsState(
                    targetValue = (tab.progress.coerceIn(5, 100)) / 100f,
                    animationSpec = tween(durationMillis = SalviaMotion.Duration.Progress),
                    label = "page_progress",
                )
                AnimatedVisibility(
                    visible = tab.isLoading && !tab.isStartPage,
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(220)),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(4.dp))
                        SalviaBrowserProgressTrack(
                            progress = animatedProgress,
                            isIncognito = tab.isIncognito,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            if (!bottomBarMode) {
                PrismHairline(isIncognito = tab.isIncognito, height = 1.dp, alpha = 0.8f)
            }
        }
    }
    if (menuExpanded) {
        BrowserMenuSheet(
            tab = tab,
            isBookmarked = isBookmarked,
            onDismiss = { menuExpanded = false },
            onOpenSheet = onOpenSheet,
            onToggleBookmark = onToggleBookmark,
            onToggleDesktopMode = onToggleDesktopMode,
            onCreateIncognitoTab = onCreateIncognitoTab,
            onSharePage = onSharePage,
            onToggleReaderMode = onToggleReaderMode,
            onPrintPage = onPrintPage,
            onAddToReadingList = onAddToReadingList,
            onOpenFireDialog = onOpenFireDialog,
        )
    }
}

private data class BrowserMenuTileSpec(
    val icon: ImageVector,
    val title: String,
    val accent: Color,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserMenuSheet(
    tab: BrowserTab,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onCreateIncognitoTab: () -> Unit,
    onSharePage: () -> Unit,
    onToggleReaderMode: () -> Unit,
    onPrintPage: () -> Unit,
    onAddToReadingList: () -> Unit = {},
    onOpenFireDialog: () -> Unit = {},
) {
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val reduceMotion = rememberReduceMotion()
    var menuItemsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { menuItemsVisible = true }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun perform(action: () -> Unit) {
        onDismiss()
        action()
    }

    fun tile(
        icon: ImageVector,
        label: String,
        accent: Color,
        onClick: () -> Unit,
    ) = BrowserMenuTileSpec(icon, label, accent) { perform(onClick) }

    val tiles =
        buildList {
            add(tile(Icons.Default.Bookmark, s.menuBookmarks, SalviaTokens.Colors.Blue) { onOpenSheet(ActiveSheet.BOOKMARKS) })
            add(tile(Icons.Default.History, s.menuHistory, SalviaTokens.Colors.Cyan) { onOpenSheet(ActiveSheet.HISTORY) })
            add(tile(Icons.Default.Download, s.menuDownloads, ElectricCyan) { onOpenSheet(ActiveSheet.DOWNLOADS) })
            add(
                tile(
                    Icons.Default.Key,
                    if (u.isFa) "رمزها" else "Passwords",
                    SalviaTokens.Colors.Green,
                ) { onOpenSheet(ActiveSheet.PASSWORDS) },
            )
            add(
                tile(Icons.AutoMirrored.Filled.MenuBook, if (u.isFa) "مطالعه" else "Reading", SalviaTokens.Colors.Amber) {
                    onOpenSheet(ActiveSheet.READING_LIST)
                },
            )
            add(tile(Icons.Default.Extension, s.extensionsDesc, SalviaTokens.Colors.Violet) { onOpenSheet(ActiveSheet.EXTENSIONS) })
            add(tile(Icons.Default.DeveloperMode, s.menuDevTools, SalviaTokens.Colors.Green) { onOpenSheet(ActiveSheet.DEVTOOLS) })
            add(
                tile(
                    if (tab.isDesktopMode) Icons.Default.PhoneAndroid else Icons.Default.Computer,
                    if (tab.isDesktopMode) s.menuMobileView else s.menuDesktopView,
                    SapphireGlow,
                    onToggleDesktopMode,
                ),
            )
            add(tile(Icons.Default.Share, s.menuSharePage, SalviaTokens.Colors.Cyan, onSharePage))
            if (!tab.isStartPage) {
                add(tile(Icons.Default.Print, s.menuPrintPage, NebulaMagenta, onPrintPage))
            }
            add(tile(Icons.Default.Settings, s.menuSettings, MaterialTheme.colorScheme.primary) { onOpenSheet(ActiveSheet.SETTINGS) })
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true),
        shape = SalviaTokens.Shapes.Sheet,
        scrimColor = SalviaTokens.Colors.Scrim,
        dragHandle = { SalviaSheetDragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    SalviaBrandLockup(
                        emblemSize = 42.dp,
                        wordmarkHeight = 26.dp,
                        isIncognito = tab.isIncognito,
                        subtitle = s.browserMenuDesc,
                    )
                }
                SalviaIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = s.closeDesc,
                    onClick = onDismiss,
                )
            }

            PrismHairline(height = 1.dp, alpha = 0.55f)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(4).forEachIndexed { rowIndex, rowTiles ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowTiles.forEachIndexed { columnIndex, tile ->
                            val itemIndex = rowIndex * 4 + columnIndex
                            val delay =
                                if (reduceMotion) {
                                    0
                                } else {
                                    SalviaMotion.Duration.MenuStaggerStart +
                                        itemIndex * SalviaMotion.Duration.MenuStaggerStep
                                }
                            AnimatedVisibility(
                                visible = menuItemsVisible,
                                modifier = Modifier.weight(1f),
                                enter =
                                    if (reduceMotion) {
                                        fadeIn(tween(SalviaMotion.Duration.Micro))
                                    } else {
                                        fadeIn(tween(SalviaMotion.Duration.Short, delayMillis = delay)) +
                                            slideInVertically(
                                                animationSpec = tween(SalviaMotion.Duration.MenuEnter, delayMillis = delay),
                                            ) { fullHeight -> fullHeight / 7 }
                                    },
                            ) {
                                BrowserMenuTile(
                                    tile = tile,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = menuItemsVisible,
                enter =
                    if (reduceMotion) {
                        fadeIn(tween(SalviaMotion.Duration.Micro))
                    } else {
                        fadeIn(
                            tween(
                                SalviaMotion.Duration.Short,
                                delayMillis =
                                    SalviaMotion.Duration.MenuStaggerStart +
                                        8 * SalviaMotion.Duration.MenuStaggerStep,
                            ),
                        )
                    },
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = SalviaTokens.Shapes.Card,
                    border = BorderStroke(1.dp, SalviaTokens.Colors.HairlineSoft),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        BrowserMenuRow(
                            icon = Icons.Default.VisibilityOff,
                            title = s.menuNewIncognitoTab,
                            onClick = { perform(onCreateIncognitoTab) },
                        )
                        if (!tab.isStartPage) {
                            BrowserMenuRow(
                                icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                title = if (isBookmarked) s.menuRemoveBookmark else s.menuAddBookmark,
                                onClick = { perform(onToggleBookmark) },
                            )
                            BrowserMenuRow(
                                icon = Icons.Default.Search,
                                title = s.menuFindInPage,
                                onClick = { perform { onOpenSheet(ActiveSheet.FIND_IN_PAGE) } },
                            )
                            BrowserMenuRow(
                                icon = Icons.AutoMirrored.Filled.ChromeReaderMode,
                                title = if (tab.isReaderMode) s.menuExitReaderMode else s.menuReaderMode,
                                onClick = { perform(onToggleReaderMode) },
                            )
                            BrowserMenuRow(
                                icon = Icons.Default.BookmarkAdd,
                                title = u.readingAddCurrent,
                                onClick = { perform(onAddToReadingList) },
                            )
                        }
                        BrowserMenuRow(
                            icon = Icons.Default.LocalFireDepartment,
                            title = u.fireMenuLabel,
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { perform(onOpenFireDialog) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserMenuTile(
    tile: BrowserMenuTileSpec,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .heightIn(min = 88.dp)
                .clip(SalviaTokens.Shapes.Tile)
                .background(cosmicCardSurfaceColor(elevated = true))
                .border(1.dp, cosmicHairlineColor(), SalviaTokens.Shapes.Tile)
                .pressScale(source, 0.94f)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true),
                    role = Role.Button,
                    onClick = tile.onClick,
                ).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tile.accent.copy(alpha = 0.15f))
                    .border(0.8.dp, tile.accent.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, contentDescription = null, tint = tile.accent, modifier = Modifier.size(20.dp))
        }
        Text(
            text = tile.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun BrowserMenuRow(
    icon: ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (tint == MaterialTheme.colorScheme.error) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SalviaBrowserProgressTrack(
    progress: Float,
    isIncognito: Boolean,
    modifier: Modifier = Modifier,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accent = if (isIncognito) SalviaTokens.Colors.Violet else SalviaTokens.Colors.Blue
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Canvas(modifier = modifier.height(12.dp)) {
        val centerY = size.height / 2f
        val thickness = 3.dp.toPx()
        drawLine(
            color = trackColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = thickness,
            cap = StrokeCap.Round,
        )
        val fillWidth = size.width * progress.coerceIn(0f, 1f)
        if (fillWidth > 0f) {
            val startX = if (isRtl) size.width else 0f
            val endX = if (isRtl) size.width - fillWidth else fillWidth
            val gradient =
                Brush.linearGradient(
                    colors =
                        if (isIncognito) {
                            listOf(SalviaTokens.Colors.Violet, SalviaTokens.Colors.Pink)
                        } else {
                            listOf(SalviaTokens.Colors.Cyan, SalviaTokens.Colors.Blue)
                        },
                    start = Offset(startX, centerY),
                    end = Offset(endX, centerY),
                )
            drawLine(
                brush = gradient,
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = thickness,
                cap = StrokeCap.Round,
            )
            val sparkCenter = Offset(endX, centerY)
            val sparkRadius = 10.dp.toPx()
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.52f), Color.Transparent),
                        center = sparkCenter,
                        radius = sparkRadius,
                    ),
                radius = sparkRadius,
                center = sparkCenter,
            )
            drawCircle(color = Color.White, radius = 1.5.dp.toPx(), center = sparkCenter)
        }
    }
}
