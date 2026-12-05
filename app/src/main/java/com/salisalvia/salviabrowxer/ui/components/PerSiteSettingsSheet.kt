package com.salisalvia.salviabrowxer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.engine.EffectivePageSettings
import com.salisalvia.salviabrowxer.engine.PerSiteSettings
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens

/**
 * Settings that apply to one host only: JavaScript, cookies, AdBlocker, desktop view and text
 * zoom. Global settings remain the default; a row that has no override says so, and the reset
 * button drops every override for the site.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerSiteSettingsSheet(
    host: String,
    overrides: PerSiteSettings,
    effective: EffectivePageSettings,
    isShieldPaused: Boolean,
    onToggleJavaScript: (Boolean) -> Unit,
    onToggleCookies: (Boolean) -> Unit,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onChangeTextZoom: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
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
                    .padding(bottom = 28.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SalviaSheetHeader(
                title = s.siteSettingsTitle,
                subtitle = String.format(s.siteSettingsSubtitleFormat, host),
                onClose = onDismiss,
            )

            Surface(
                shape = SalviaTokens.Shapes.Card,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, SalviaTokens.Colors.HairlineSoft),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SiteSettingSwitchRow(
                        title = s.siteSettingsJavaScriptTitle,
                        subtitle = s.siteSettingsJavaScriptSub,
                        checked = effective.javaScriptEnabled,
                        inherited = overrides.javaScriptEnabled == null,
                        onCheckedChange = onToggleJavaScript,
                        testTag = "site_setting_javascript",
                    )
                    SiteSettingSwitchRow(
                        title = s.siteSettingsCookiesTitle,
                        subtitle = s.siteSettingsCookiesSub,
                        checked = effective.cookiesEnabled,
                        inherited = overrides.cookiesEnabled == null,
                        onCheckedChange = onToggleCookies,
                        testTag = "site_setting_cookies",
                    )
                    SiteSettingSwitchRow(
                        title = s.siteSettingsAdBlockTitle,
                        subtitle = s.siteSettingsAdBlockSub,
                        checked = !isShieldPaused,
                        inherited = overrides.adBlockEnabled == null,
                        onCheckedChange = { enabled -> onToggleAdBlock(enabled) },
                        testTag = "site_setting_adblock",
                    )
                    SiteSettingSwitchRow(
                        title = s.siteSettingsDesktopTitle,
                        subtitle = s.siteSettingsDesktopSub,
                        checked = effective.desktopMode,
                        inherited = overrides.desktopMode == null,
                        onCheckedChange = onToggleDesktopMode,
                        testTag = "site_setting_desktop",
                    )

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = s.siteSettingsZoomTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = s.siteSettingsZoomSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (overrides.textZoomPercent == null) {
                                SiteSettingInheritedLabel(text = s.siteSettingsInherited)
                            }
                        }
                        SalviaIconButton(
                            icon = Icons.Default.KeyboardArrowDown,
                            contentDescription = s.siteSettingsZoomDecreaseDesc,
                            onClick = {
                                onChangeTextZoom(effective.textZoomPercent - PerSiteSettings.TEXT_ZOOM_STEP)
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 36,
                        )
                        Text(
                            text = "${effective.textZoomPercent}%",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            textAlign = TextAlign.Center,
                            modifier =
                                Modifier
                                    .width(56.dp)
                                    .testTag("site_setting_text_zoom_value"),
                        )
                        SalviaIconButton(
                            icon = Icons.Default.KeyboardArrowUp,
                            contentDescription = s.siteSettingsZoomIncreaseDesc,
                            onClick = {
                                onChangeTextZoom(effective.textZoomPercent + PerSiteSettings.TEXT_ZOOM_STEP)
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 36,
                        )
                    }
                }
            }

            if (overrides.hasOverrides) {
                OutlinedButton(
                    onClick = onReset,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("site_settings_reset_button"),
                ) {
                    Text(s.siteSettingsReset)
                }
            }
        }
    }
}

@Composable
private fun SiteSettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    inherited: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val s = LocalAppStrings.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (inherited) {
                SiteSettingInheritedLabel(text = s.siteSettingsInherited)
            }
        }
        SalviaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SiteSettingInheritedLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}
