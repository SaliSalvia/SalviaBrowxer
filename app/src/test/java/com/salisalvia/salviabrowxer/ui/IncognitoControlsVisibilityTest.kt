package com.salisalvia.salviabrowxer.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.ui.components.SettingsSheet
import com.salisalvia.salviabrowxer.ui.components.TabSwitcherScreen
import com.salisalvia.salviabrowxer.ui.i18n.EnglishStrings
import com.salisalvia.salviabrowxer.ui.theme.NavaBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Guards the fail-closed rule at the UI layer: when the installed WebView cannot isolate a
 * private profile, no private-tab control is offered. A tap must never reach a blocked action.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], instrumentedPackages = ["androidx.loader.content"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IncognitoControlsVisibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private fun showTabSwitcher(incognitoAvailable: Boolean) {
        compose.setContent {
            NavaBrowserTheme {
                TabSwitcherScreen(
                    tabs = emptyList(),
                    activeTabId = "",
                    onSelectTab = {},
                    onCloseTab = {},
                    onNewTab = {},
                    onCloseAllIncognito = {},
                    onDismiss = {},
                    incognitoAvailable = incognitoAvailable,
                )
            }
        }
    }

    private fun showSettings(incognitoAvailable: Boolean) {
        compose.setContent {
            NavaBrowserTheme {
                SettingsSheet(
                    settings = BrowserSettings(),
                    customAdRules = emptyList(),
                    onToggleAdBlock = {},
                    onToggleTrackerBlock = {},
                    onToggleHttpsUpgrade = {},
                    onToggleIncognito3pCookies = {},
                    onToggleJavaScript = {},
                    onToggleDoNotTrack = {},
                    onToggleCookieBanner = {},
                    onTogglePullToRefresh = {},
                    onSelectSearchEngine = {},
                    onSelectStartupBehavior = {},
                    onSelectTheme = {},
                    onSelectLanguage = {},
                    onAddAdRule = { _, _ -> },
                    onDeleteAdRule = {},
                    onClearAllBrowsingData = {},
                    onDismiss = {},
                    incognitoAvailable = incognitoAvailable,
                )
            }
        }
    }

    @Test
    fun tabSwitcherHidesPrivateControlsWhenUnavailable() {
        showTabSwitcher(incognitoAvailable = false)

        compose.onNodeWithTag("new_incognito_tab_button").assertDoesNotExist()
        compose.onNodeWithTag("segment_incognito_tabs").assertDoesNotExist()
        compose.onNodeWithTag("new_normal_tab_button").assertIsDisplayed()
    }

    @Test
    fun tabSwitcherShowsPrivateControlsWhenAvailable() {
        showTabSwitcher(incognitoAvailable = true)

        compose.onNodeWithTag("new_normal_tab_button").assertIsDisplayed()
        compose.onNodeWithTag("new_incognito_tab_button").assertIsDisplayed()
        compose.onNodeWithTag("segment_incognito_tabs").assertIsDisplayed()
    }

    @Test
    fun settingsHidePrivateCookieSwitchWhenUnavailable() {
        showSettings(incognitoAvailable = false)

        compose.onNodeWithText(EnglishStrings.settingIncognitoCookieTitle).assertDoesNotExist()
        compose.onNodeWithText(EnglishStrings.settingAdBlockTitle).assertIsDisplayed()
    }

    @Test
    fun settingsShowPrivateCookieSwitchWhenAvailable() {
        showSettings(incognitoAvailable = true)

        compose.onNodeWithText(EnglishStrings.settingAdBlockTitle).assertExists()
        // The row sits below the fold in the scrollable settings sheet; existence is the check.
        compose.onNodeWithText(EnglishStrings.settingIncognitoCookieTitle).assertExists()
    }
}
