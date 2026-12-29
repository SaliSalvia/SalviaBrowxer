package com.salisalvia.salviabrowxer.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.ui.ActiveSheet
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
import com.salisalvia.salviabrowxer.ui.theme.StarlightWhite
import com.salisalvia.salviabrowxer.ui.theme.StealthViolet
import com.salisalvia.salviabrowxer.ui.theme.pressScale
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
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
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val reduceMotion = rememberReduceMotion()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val primaryText = MaterialTheme.colorScheme.onSurface
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val panelColor = cosmicCardSurfaceColor(isIncognito = isIncognito)
    val searchSurface = cosmicCardSurfaceColor(isIncognito = isIncognito, elevated = true)
    val usePersianDigits = settings.persianDigitsEnabled || s.isPersian

    var searchText by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    var pendingSearchNavigation by remember { mutableStateOf<String?>(null) }
    var entrancePlayed by rememberSaveable { mutableStateOf(false) }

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
            val links = bookmarks.filter { !it.isFolder && it.url.isNotBlank() }
            val pinned = links.filter { it.isPinnedSpeedDial }
            (if (pinned.isNotEmpty()) pinned else links).take(8)
        }

    val activeLayers =
        listOf(
            settings.adBlockEnabled,
            settings.trackerBlockEnabled,
            settings.httpsOnlyMode || settings.httpsUpgradeEnabled,
            settings.antiFingerprintEnabled || isIncognito,
        ).count { it }
    val shieldScore = activeLayers / 4f

    val protectionState =
        when {
            isIncognito -> s.incognitoStartTitle
            settings.adBlockEnabled && settings.trackerBlockEnabled -> s.startProtectionActive
            settings.adBlockEnabled || settings.trackerBlockEnabled -> s.statusPaused
            else -> s.statusOff
        }
    val protectionColor =
        when {
            isIncognito -> StealthViolet
            settings.adBlockEnabled && settings.trackerBlockEnabled -> SalviaTokens.Colors.Green
            settings.adBlockEnabled || settings.trackerBlockEnabled -> SalviaTokens.Colors.Amber
            else -> SalviaTokens.Colors.Rose
        }

    val clipboardUrl =
        remember(searchFocused) {
            if (!searchFocused) {
                null
            } else {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                if (raw.startsWith("https://", ignoreCase = true) || raw.startsWith("http://", ignoreCase = true)) {
                    raw
                } else {
                    null
                }
            }
        }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            entranceStage = 9
            entrancePlayed = true
        } else if (!entrancePlayed) {
            entrancePlayed = true
            for (stage in 1..9) {
                entranceStage = stage
                delay(38L)
            }
        }
    }

    val logoScale = remember { Animatable(1f) }
    LaunchedEffect(isIncognito, reduceMotion) {
        logoScale.snapTo(1f)
        if (!reduceMotion) {
            repeat(2) {
                logoScale.animateTo(1.035f, animationSpec = tween(1600, easing = FastOutSlowInEasing))
                logoScale.animateTo(1f, animationSpec = tween(1600, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .testTag("salvia_start_page"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "start_header") {
                StartEntrance(entranceStage >= 1, reduceMotion) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(54.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isDark) {
                                Image(
                                    painter = painterResource(R.drawable.salvia_prism_rings_alpha),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .alpha(if (isIncognito) 0.52f else 0.44f),
                                )
                            }
                            Box(
                                modifier =
                                    Modifier
                                        .size(44.dp)
                                        .graphicsLayer {
                                            scaleX = logoScale.value
                                            scaleY = logoScale.value
                                        }.shadow(
                                            elevation = if (isDark) 14.dp else 6.dp,
                                            shape = SalviaTokens.Shapes.Chip,
                                            ambientColor = (if (isIncognito) StealthViolet else CosmicViolet).copy(alpha = 0.38f),
                                            spotColor = (if (isIncognito) NebulaMagenta else ElectricCyan).copy(alpha = 0.30f),
                                        ).clip(SalviaTokens.Shapes.Chip)
                                        .background(
                                            Brush.linearGradient(
                                                if (isIncognito) {
                                                    listOf(StealthViolet, NebulaMagenta)
                                                } else {
                                                    listOf(SapphireBlue, CosmicViolet)
                                                },
                                            ),
                                        ).border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.24f),
                                            SalviaTokens.Shapes.Chip,
                                        ).padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_salvia_emblem_1795066312153),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Salvia",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
                                color = primaryText,
                            )
                            Text(
                                text = if (isIncognito) s.incognitoStartTitle else s.startBrandSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isIncognito) StealthViolet else secondaryText,
                            )
                        }
                        StartHeaderAction(
                            icon = Icons.Default.VisibilityOff,
                            contentDescription = s.incognitoTabButton,
                            isIncognito = isIncognito,
                            onClick = onNewIncognitoTab,
                            testTag = "start_incognito_button",
                        )
                        StartHeaderAction(
                            icon = Icons.Default.Settings,
                            contentDescription = s.menuSettings,
                            isIncognito = isIncognito,
                            onClick = { onOpenSheet(ActiveSheet.SETTINGS) },
                            testTag = "start_settings_button",
                        )
                    }
                }
            }

            item(key = "start_greeting") {
                StartEntrance(entranceStage >= 2, reduceMotion) {
                    val greetingBrush =
                        when {
                            !isDark -> Brush.horizontalGradient(listOf(primaryText, MaterialTheme.colorScheme.primary))
                            isIncognito -> Brush.horizontalGradient(listOf(StarlightWhite, StealthViolet))
                            else -> Brush.horizontalGradient(listOf(StarlightWhite, ElectricCyan.copy(alpha = 0.92f)))
                        }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = s.startGreeting,
                            style =
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 26.sp,
                                    lineHeight = 36.sp,
                                    brush = greetingBrush,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = protectionColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, protectionColor.copy(alpha = 0.34f)),
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable { onOpenSheet(ActiveSheet.SETTINGS) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(protectionColor),
                                    )
                                    Text(
                                        text = protectionState,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = protectionColor,
                                    )
                                }
                            }
                            if (activeExtensionsCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.30f)),
                                    modifier =
                                        Modifier
                                            .clip(CircleShape)
                                            .clickable { onOpenSheet(ActiveSheet.EXTENSIONS) },
                                ) {
                                    Text(
                                        text =
                                            "${LocaleFormatting.formatNumber(activeExtensionsCount, usePersianDigits)} ${s.quickExtensions}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDark) Color(0xFFD8B4FE) else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "start_search") {
                StartEntrance(entranceStage >= 3, reduceMotion) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StartSearchField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            placeholder = String.format(s.searchEngineHintFormat, settings.searchEngine.displayName),
                            surface = searchSurface,
                            textColor = primaryText,
                            hintColor = secondaryText,
                            isIncognito = isIncognito,
                            onFocusChanged = { searchFocused = it },
                            onSubmit = {
                                val destination = searchText.trim()
                                if (destination.isNotEmpty() && pendingSearchNavigation == null) {
                                    focusManager.clearFocus(force = true)
                                    pendingSearchNavigation = destination
                                }
                            },
                            isSubmitting = pendingSearchNavigation != null,
                        )
                        AnimatedVisibility(visible = searchFocused && clipboardUrl != null) {
                            val clip = clipboardUrl.orEmpty()
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(glassCardModifier(cornerRadius = 16.dp, isIncognito = isIncognito))
                                        .clickable {
                                            focusManager.clearFocus(force = true)
                                            pendingSearchNavigation = clip
                                        }.padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("start_paste_and_go_chip"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentPasteGo,
                                    contentDescription = u.pasteAndGo,
                                    tint = if (isIncognito) StealthViolet else ElectricCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = u.pasteAndGo,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryText,
                                    )
                                    Text(
                                        text = clip,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "start_tools") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StartEntrance(entranceStage >= 4, reduceMotion, Modifier.weight(1f)) {
                        StartQuickTool(
                            label = s.mediaDetectorTitle,
                            icon = Icons.Default.Download,
                            accent = SalviaTokens.Colors.Cyan,
                            isIncognito = isIncognito,
                            testTag = "start_media_downloader",
                            onClick = { onOpenSheet(ActiveSheet.MEDIA_DOWNLOADER) },
                        )
                    }
                    StartEntrance(entranceStage >= 5, reduceMotion, Modifier.weight(1f)) {
                        StartQuickTool(
                            label = s.quickExtensions,
                            icon = Icons.Default.Extension,
                            accent = SalviaTokens.Colors.Violet,
                            badgeCount = activeExtensionsCount,
                            isIncognito = isIncognito,
                            testTag = "start_extensions_chip",
                            onClick = { onOpenSheet(ActiveSheet.EXTENSIONS) },
                        )
                    }
                    StartEntrance(entranceStage >= 6, reduceMotion, Modifier.weight(1f)) {
                        StartQuickTool(
                            label = s.quickDevTools,
                            icon = Icons.Default.DeveloperMode,
                            accent = SalviaTokens.Colors.Green,
                            isIncognito = isIncognito,
                            testTag = "start_devtools_chip",
                            onClick = { onOpenSheet(ActiveSheet.DEVTOOLS) },
                        )
                    }
                    StartEntrance(entranceStage >= 7, reduceMotion, Modifier.weight(1f)) {
                        StartQuickTool(
                            label = s.incognitoTabButton,
                            icon = Icons.Default.VisibilityOff,
                            accent = if (isIncognito) StealthViolet else SalviaTokens.Colors.Rose,
                            isIncognito = isIncognito,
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
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { bookmark ->
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                            StartSpeedDialTile(
                                                bookmark = bookmark,
                                                textColor = secondaryText,
                                                isIncognito = isIncognito,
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
                            border =
                                BorderStroke(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            protectionColor.copy(alpha = 0.40f),
                                            cosmicHairlineColor(),
                                            ElectricCyan.copy(alpha = 0.25f),
                                        ),
                                    ),
                                ),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(SalviaTokens.Shapes.Card)
                                    .clickable { onOpenSheet(ActiveSheet.SETTINGS) }
                                    .testTag("start_protection_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(protectionColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = protectionColor,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = s.startProtectionTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = primaryText,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text =
                                            "${LocaleFormatting.formatNumber(activeLayers, usePersianDigits)}/" +
                                                LocaleFormatting.formatNumber(4, usePersianDigits),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        color = protectionColor,
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(protectionColor.copy(alpha = 0.14f))
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }

                                SalviaProgressTrack(
                                    progress = shieldScore,
                                    progressColor = protectionColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )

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
                                        persian = usePersianDigits,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StartProtectionMetric(
                                        value = settings.totalTrackersBlockedLifetime,
                                        label = s.statTrackersBlocked,
                                        accent = SalviaTokens.Colors.Violet,
                                        visible = entranceStage >= 9,
                                        reduceMotion = reduceMotion,
                                        persian = usePersianDigits,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StartProtectionMetric(
                                        value = activeExtensionsCount.toLong(),
                                        label = s.statActiveExtensions,
                                        accent = SalviaTokens.Colors.Green,
                                        visible = entranceStage >= 9,
                                        reduceMotion = reduceMotion,
                                        persian = usePersianDigits,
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
    isIncognito: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(cosmicCardSurfaceColor(isIncognito = isIncognito, elevated = true))
                .border(1.dp, cosmicHairlineColor(isIncognito), CircleShape)
                .pressScale(source, 0.93f)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true, radius = 24.dp),
                    onClick = onClick,
                ).testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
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
    isIncognito: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    isSubmitting: Boolean,
) {
    val s = LocalAppStrings.current
    var focused by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val borderBrush =
        when {
            focused && isIncognito -> Brush.horizontalGradient(listOf(StealthViolet, NebulaMagenta, ChromeTint))
            focused -> Brush.horizontalGradient(listOf(ElectricCyan, SapphireGlow, NebulaMagenta))
            isIncognito -> Brush.horizontalGradient(listOf(StealthViolet.copy(alpha = 0.40f), NebulaMagenta.copy(alpha = 0.28f)))
            isDark -> Brush.horizontalGradient(listOf(SapphireGlow.copy(alpha = 0.36f), ElectricCyan.copy(alpha = 0.22f), CosmicViolet.copy(alpha = 0.30f)))
            else -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)))
        }
    val submitGradient =
        if (isIncognito) {
            Brush.linearGradient(listOf(StealthViolet, NebulaMagenta))
        } else {
            SalviaTokens.BrandGradient
        }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = source,
        textStyle = TextStyle(color = textColor, fontSize = 14.sp),
        cursorBrush = SolidColor(if (isIncognito) StealthViolet else ElectricCyan),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .shadow(
                    elevation = if (focused && isDark) 16.dp else 4.dp,
                    shape = SalviaTokens.Shapes.Search,
                    ambientColor = if (isIncognito) StealthViolet.copy(alpha = 0.28f) else SapphireGlow.copy(alpha = 0.22f),
                    spotColor = if (isIncognito) NebulaMagenta.copy(alpha = 0.22f) else ElectricCyan.copy(alpha = 0.22f),
                ).clip(SalviaTokens.Shapes.Search)
                .background(surface)
                .border(if (focused) 1.5.dp else 1.dp, borderBrush, SalviaTokens.Shapes.Search)
                .pressScale(source, 0.99f)
                .padding(start = 16.dp, end = 6.dp)
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusChanged(it.isFocused)
                }.testTag("start_page_search_input"),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = s.searchIconDesc,
                    tint = if (focused) (if (isIncognito) StealthViolet else ElectricCyan) else hintColor,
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
                if (value.isNotEmpty()) {
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = s.clearUrlDesc,
                            tint = hintColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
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
                                .background(submitGradient),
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

private val ChromeTint = Color(0xFFE2E8F0)

@Composable
private fun StartQuickTool(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    isIncognito: Boolean,
    testTag: String,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val bgColor = cosmicCardSurfaceColor(isIncognito = isIncognito)
    val borderColor = cosmicHairlineColor(isIncognito)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .clip(SalviaTokens.Shapes.Tile)
                .background(bgColor)
                .border(1.dp, borderColor, SalviaTokens.Shapes.Tile)
                .pressScale(source, 0.95f)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true),
                    onClick = onClick,
                ).padding(horizontal = 4.dp, vertical = 10.dp)
                .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .drawBehind {
                            drawCircle(
                                brush =
                                    Brush.radialGradient(
                                        listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                                    ),
                                radius = size.maxDimension * 0.78f,
                            )
                        }.clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(0.8.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
            }
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 4.dp, top = 2.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
            )
        }
    }
}

@Composable
private fun StartSpeedDialTile(
    bookmark: BookmarkEntity,
    textColor: Color,
    isIncognito: Boolean,
    onClick: () -> Unit,
) {
    val source = remember(bookmark.id) { MutableInteractionSource() }
    val host =
        remember(bookmark.url) {
            runCatching { Uri.parse(bookmark.url).host?.removePrefix("www.").orEmpty() }.getOrDefault("")
        }
    val accent =
        remember(bookmark.url) {
            when {
                bookmark.url.contains("youtube", ignoreCase = true) -> SalviaTokens.Colors.Rose
                bookmark.url.contains("mail.google", ignoreCase = true) -> SalviaTokens.Colors.Amber
                bookmark.url.contains("github", ignoreCase = true) -> ElectricCyan
                bookmark.url.contains("telegram", ignoreCase = true) -> SalviaTokens.Colors.Cyan
                bookmark.url.contains("wikipedia", ignoreCase = true) -> Color(0xFF94A3B8)
                else -> {
                    val palette =
                        listOf(
                            SalviaTokens.Colors.Blue,
                            SalviaTokens.Colors.Violet,
                            SalviaTokens.Colors.Cyan,
                            SalviaTokens.Colors.Green,
                            NebulaMagenta,
                        )
                    val hash = (host.ifBlank { bookmark.title }.hashCode() and 0x7FFFFFFF)
                    palette[hash % palette.size]
                }
            }
        }
    val specialIcon =
        when {
            bookmark.url.contains("mail.google", ignoreCase = true) -> Icons.Default.Mail
            bookmark.url.contains("youtube", ignoreCase = true) || bookmark.url.contains("aparat", ignoreCase = true) ->
                Icons.Default.PlayCircle
            else -> null
        }
    val monogram =
        remember(host, bookmark.title) {
            val base = host.ifBlank { bookmark.title }.trim()
            base.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .pressScale(source, 0.94f)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true),
                    onClick = onClick,
                ).padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("speed_dial_${bookmark.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(58.dp)
                    .clip(SalviaTokens.Shapes.Tile)
                    .background(cosmicCardSurfaceColor(isIncognito = isIncognito))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(accent.copy(alpha = 0.45f), cosmicHairlineColor(isIncognito))),
                        SalviaTokens.Shapes.Tile,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                if (specialIcon != null) {
                    Icon(specialIcon, contentDescription = bookmark.title, tint = accent, modifier = Modifier.size(21.dp))
                } else {
                    Text(
                        text = monogram,
                        color = accent,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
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
                counter.animateTo(value.toFloat(), animationSpec = tween(420, easing = FastOutSlowInEasing))
            }
        }
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = LocaleFormatting.formatNumber(counter.value.roundToLong().toInt(), persian),
            color = accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
