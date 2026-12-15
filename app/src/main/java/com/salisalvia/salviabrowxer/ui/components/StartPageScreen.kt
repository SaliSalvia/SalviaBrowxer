package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.R
import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.ui.ActiveSheet
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.pressScale
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun StartPageScreen(
    isIncognito: Boolean,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    activeExtensionsCount: Int,
    onNavigate: (String) -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onNewIncognitoTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    val reduceMotion = rememberReduceMotion()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val primaryText = if (isDark) SalviaTokens.Colors.TextPrimary else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isDark) SalviaTokens.Colors.TextSecondary else MaterialTheme.colorScheme.onSurfaceVariant
    val panelColor = if (isDark) SalviaTokens.Colors.Surface1 else MaterialTheme.colorScheme.surface
    val searchSurface = if (isDark) SalviaTokens.Colors.Surface2 else MaterialTheme.colorScheme.surfaceVariant

    var searchText by rememberSaveable { mutableStateOf("") }
    var pendingSearchNavigation by remember { mutableStateOf<String?>(null) }
    var entrancePlayed by rememberSaveable { mutableStateOf(false) }

    // Let Compose finish the focus-loss/layout frame before replacing this screen with WebView.
    // Navigating synchronously from the BasicTextField IME/click callback can detach its focused
    // LayoutNode while the focus and press animations are still being applied.
    LaunchedEffect(pendingSearchNavigation) {
        val destination = pendingSearchNavigation ?: return@LaunchedEffect
        runAfterNextComposeFrame {
            if (pendingSearchNavigation == destination) {
                pendingSearchNavigation = null
                onNavigate(destination)
            }
        }
    }
    var entranceStage by rememberSaveable { mutableIntStateOf(if (reduceMotion) 9 else 0) }
    val speedDialItems =
        remember(bookmarks) {
            // Folders and blank URLs cannot be opened, so they never become speed-dial tiles.
            val links = bookmarks.filter { !it.isFolder && it.url.isNotBlank() }
            val pinned = links.filter { it.isPinnedSpeedDial }
            (if (pinned.isNotEmpty()) pinned else links).take(8)
        }
    val protectionState =
        when {
            settings.adBlockEnabled && settings.trackerBlockEnabled -> s.startProtectionActive
            settings.adBlockEnabled || settings.trackerBlockEnabled -> s.statusPaused
            else -> s.statusOff
        }
    val protectionColor =
        when {
            settings.adBlockEnabled && settings.trackerBlockEnabled -> SalviaTokens.Colors.Green
            settings.adBlockEnabled || settings.trackerBlockEnabled -> SalviaTokens.Colors.Amber
            else -> SalviaTokens.Colors.Rose
        }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            entranceStage = 9
            entrancePlayed = true
        } else if (!entrancePlayed) {
            entrancePlayed = true
            for (stage in 1..9) {
                entranceStage = stage
                delay(40L)
            }
        }
    }

    val logoScale = remember { Animatable(1f) }
    LaunchedEffect(isIncognito, reduceMotion) {
        logoScale.snapTo(1f)
        if (!reduceMotion) {
            repeat(2) {
                logoScale.animateTo(1.03f, animationSpec = tween(1600, easing = FastOutSlowInEasing))
                logoScale.animateTo(1f, animationSpec = tween(1600, easing = FastOutSlowInEasing))
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("salvia_start_page"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "start_header") {
            StartEntrance(entranceStage >= 1, reduceMotion) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    scaleX = logoScale.value
                                    scaleY = logoScale.value
                                }.shadow(
                                    elevation = 12.dp,
                                    shape = SalviaTokens.Shapes.Chip,
                                    ambientColor = SalviaTokens.Colors.Violet.copy(alpha = 0.30f),
                                    spotColor = SalviaTokens.Colors.Blue.copy(alpha = 0.22f),
                                ).clip(SalviaTokens.Shapes.Chip)
                                .background(SalviaTokens.BrandGradient)
                                .padding(7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_salvia_emblem_1795066312153),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Salvia",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryText,
                        )
                        Text(
                            text = s.startBrandSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryText,
                        )
                    }
                    StartHeaderAction(
                        icon = Icons.Default.VisibilityOff,
                        contentDescription = s.incognitoTabButton,
                        onClick = onNewIncognitoTab,
                        testTag = "start_incognito_button",
                    )
                }
            }
        }

        item(key = "start_greeting") {
            StartEntrance(entranceStage >= 2, reduceMotion) {
                Text(
                    text = s.startGreeting,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 34.sp),
                    color = primaryText,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "start_search") {
            StartEntrance(entranceStage >= 3, reduceMotion) {
                StartSearchField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = String.format(s.searchEngineHintFormat, settings.searchEngine.displayName),
                    surface = searchSurface,
                    textColor = primaryText,
                    hintColor = secondaryText,
                    onSubmit = {
                        val destination = searchText.trim()
                        if (destination.isNotEmpty() && pendingSearchNavigation == null) {
                            // Clear focus now, but defer the screen transition until the next
                            // Compose frame has committed the focus change.
                            focusManager.clearFocus(force = true)
                            pendingSearchNavigation = destination
                        }
                    },
                    isSubmitting = pendingSearchNavigation != null,
                )
            }
        }

        item(key = "start_tools") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StartEntrance(entranceStage >= 4, reduceMotion, Modifier.weight(1f)) {
                    StartQuickTool(
                        label = s.mediaDetectorTitle,
                        icon = Icons.Default.Download,
                        accent = SalviaTokens.Colors.Cyan,
                        testTag = "start_media_downloader",
                        onClick = { onOpenSheet(ActiveSheet.MEDIA_DOWNLOADER) },
                    )
                }
                StartEntrance(entranceStage >= 5, reduceMotion, Modifier.weight(1f)) {
                    StartQuickTool(
                        label = s.quickExtensions,
                        icon = Icons.Default.Extension,
                        accent = SalviaTokens.Colors.Violet,
                        testTag = "start_extensions_chip",
                        onClick = { onOpenSheet(ActiveSheet.EXTENSIONS) },
                    )
                }
                StartEntrance(entranceStage >= 6, reduceMotion, Modifier.weight(1f)) {
                    StartQuickTool(
                        label = s.quickDevTools,
                        icon = Icons.Default.DeveloperMode,
                        accent = SalviaTokens.Colors.Green,
                        testTag = "start_devtools_chip",
                        onClick = { onOpenSheet(ActiveSheet.DEVTOOLS) },
                    )
                }
                StartEntrance(entranceStage >= 7, reduceMotion, Modifier.weight(1f)) {
                    StartQuickTool(
                        label = s.incognitoTabButton,
                        icon = Icons.Default.VisibilityOff,
                        accent = SalviaTokens.Colors.Rose,
                        testTag = "start_incognito_tile",
                        onClick = onNewIncognitoTab,
                    )
                }
            }
        }

        if (speedDialItems.isNotEmpty()) {
            item(key = "start_speed_dial") {
                StartEntrance(entranceStage >= 8, reduceMotion) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = s.startQuickAccessTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = primaryText,
                        )
                        speedDialItems.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { bookmark ->
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                        StartSpeedDialTile(
                                            bookmark = bookmark,
                                            textColor = secondaryText,
                                            onClick = { onNavigate(bookmark.url) },
                                        )
                                    }
                                }
                                repeat(4 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }

        if (!isIncognito) {
            item(key = "start_protection") {
                StartEntrance(entranceStage >= 9, reduceMotion) {
                    Surface(
                        shape = SalviaTokens.Shapes.Card,
                        color = panelColor,
                        border = BorderStroke(1.dp, protectionColor.copy(alpha = 0.24f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = protectionColor,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = s.startProtectionTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryText,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = protectionState,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = protectionColor,
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(protectionColor.copy(alpha = 0.12f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StartProtectionMetric(
                                    value = settings.totalAdsBlockedLifetime,
                                    label = s.statAdsBlocked,
                                    accent = SalviaTokens.Colors.Cyan,
                                    visible = entranceStage >= 9,
                                    reduceMotion = reduceMotion,
                                    persian = s.isPersian,
                                    modifier = Modifier.weight(1f),
                                )
                                StartProtectionMetric(
                                    value = settings.totalTrackersBlockedLifetime,
                                    label = s.statTrackersBlocked,
                                    accent = SalviaTokens.Colors.Violet,
                                    visible = entranceStage >= 9,
                                    reduceMotion = reduceMotion,
                                    persian = s.isPersian,
                                    modifier = Modifier.weight(1f),
                                )
                                StartProtectionMetric(
                                    value = activeExtensionsCount.toLong(),
                                    label = s.statActiveExtensions,
                                    accent = SalviaTokens.Colors.Green,
                                    visible = entranceStage >= 9,
                                    reduceMotion = reduceMotion,
                                    persian = s.isPersian,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Executes navigation only after Compose has had a frame to apply pending focus/layout changes. */
internal suspend fun runAfterNextComposeFrame(action: () -> Unit) {
    withFrameNanos { }
    action()
}

@Composable
private fun StartEntrance(
    visible: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter =
            if (reduceMotion) {
                fadeIn(tween(100))
            } else {
                fadeIn(SalviaMotion.enter()) +
                    slideInVertically(
                        animationSpec = SalviaMotion.enter(),
                        initialOffsetY = { it / 10 },
                    )
            },
    ) {
        content()
    }
}

@Composable
private fun StartHeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(SalviaTokens.Colors.Surface2)
                .border(1.dp, SalviaTokens.Colors.Hairline, CircleShape)
                .pressScale(source, 0.93f)
                .androidxClickable(source, onClick)
                .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = SalviaTokens.Colors.TextSecondary)
    }
}

@Suppress("LongParameterList", "LongMethod", "FunctionNaming")
@Composable
private fun StartSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    surface: Color,
    textColor: Color,
    hintColor: Color,
    onSubmit: () -> Unit,
    isSubmitting: Boolean,
) {
    val s = LocalAppStrings.current
    var focused by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val borderColor = if (focused) SalviaTokens.Colors.Blue.copy(alpha = 0.68f) else SalviaTokens.Colors.Hairline
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = source,
        textStyle = TextStyle(color = textColor, fontSize = 14.sp),
        cursorBrush = SolidColor(SalviaTokens.Colors.Cyan),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(SalviaTokens.Shapes.Search)
                .background(surface)
                .border(1.dp, borderColor, SalviaTokens.Shapes.Search)
                .pressScale(source, 0.985f)
                .padding(start = 16.dp, end = 7.dp)
                .onFocusChanged { focused = it.isFocused }
                .testTag("start_page_search_input"),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = s.searchIconDesc,
                    tint = hintColor,
                    modifier = Modifier.size(21.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = hintColor,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                IconButton(
                    onClick = onSubmit,
                    enabled = !isSubmitting,
                    modifier = Modifier.size(48.dp).testTag("start_page_search_submit"),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SalviaTokens.BrandGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = s.searchAndGoDesc,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun StartQuickTool(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 92.dp)
                .clip(SalviaTokens.Shapes.Tile)
                .background(SalviaTokens.Colors.Surface1)
                .border(1.dp, SalviaTokens.Colors.HairlineSoft, SalviaTokens.Shapes.Tile)
                .pressScale(source, 0.96f)
                .androidxClickable(source, onClick)
                .padding(horizontal = 3.dp, vertical = 10.dp)
                .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Text(
            text = label,
            color = SalviaTokens.Colors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StartSpeedDialTile(
    bookmark: BookmarkEntity,
    textColor: Color,
    onClick: () -> Unit,
) {
    val source = remember(bookmark.id) { MutableInteractionSource() }
    val accent =
        when {
            bookmark.url.contains("youtube", ignoreCase = true) -> SalviaTokens.Colors.Rose
            bookmark.url.contains("mail.google", ignoreCase = true) -> SalviaTokens.Colors.Amber
            bookmark.url.contains("github", ignoreCase = true) -> SalviaTokens.Colors.TextPrimary
            bookmark.url.contains("telegram", ignoreCase = true) -> SalviaTokens.Colors.Cyan
            else -> SalviaTokens.Colors.Blue
        }
    val icon =
        when {
            bookmark.url.contains("mail.google", ignoreCase = true) -> Icons.Default.Mail

            bookmark.url.contains(
                "youtube",
                ignoreCase = true,
            ) || bookmark.url.contains("aparat", ignoreCase = true) -> Icons.Default.PlayCircle

            else -> Icons.Default.Language
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .pressScale(source, 0.96f)
                .androidxClickable(source, onClick)
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("speed_dial_${bookmark.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(SalviaTokens.Shapes.Tile)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, SalviaTokens.Colors.Hairline, SalviaTokens.Shapes.Tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = bookmark.title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Text(
            bookmark.title,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StartProtectionMetric(
    value: Long,
    label: String,
    accent: Color,
    visible: Boolean,
    reduceMotion: Boolean,
    persian: Boolean,
    modifier: Modifier = Modifier,
) {
    val counter = remember { Animatable(0f) }
    LaunchedEffect(visible, value, reduceMotion) {
        if (visible) {
            if (reduceMotion) {
                counter.snapTo(value.toFloat())
            } else {
                counter.animateTo(value.toFloat(), animationSpec = tween(400, easing = FastOutSlowInEasing))
            }
        }
    }
    val numberFormat =
        remember(persian) {
            NumberFormat.getIntegerInstance(if (persian) Locale("fa", "IR") else Locale.US)
        }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = numberFormat.format(counter.value.roundToLong()),
            color = accent,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            color = SalviaTokens.Colors.TextTertiary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun Modifier.androidxClickable(
    source: MutableInteractionSource,
    onClick: () -> Unit,
): Modifier = this.clickable(interactionSource = source, indication = null, onClick = onClick)
