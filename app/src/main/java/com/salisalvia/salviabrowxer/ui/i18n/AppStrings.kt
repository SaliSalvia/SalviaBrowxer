package com.salisalvia.salviabrowxer.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.data.local.ExtensionEntity
import com.salisalvia.salviabrowxer.data.local.SearchEngine
import com.salisalvia.salviabrowxer.data.local.StartupBehavior
import com.salisalvia.salviabrowxer.data.local.ThemePreference
import com.salisalvia.salviabrowxer.ui.DevToolsTab

data class AppStrings(
    val isPersian: Boolean,
    // Browser Tabs & Core
    val startPageTitle: String,
    val newTabTitle: String,
    val incognitoTabTitle: String,
    val incognitoStartTitle: String,
    val startPageSubUrl: String,
    val sslPopupDefaultTitle: String,
    val devToolsPromptOpenPage: String,
    // TopBar & Omnibox
    val securityStatusDesc: String,
    val searchOrUrlHint: String,
    val searchOrUrlIncognitoHint: String,
    val clearUrlDesc: String,
    val stopLoadingDesc: String,
    val reloadDesc: String,
    val extensionsDesc: String,
    val browserMenuDesc: String,
    val menuNewIncognitoTab: String,
    val menuAddBookmark: String,
    val menuRemoveBookmark: String,
    val menuDesktopView: String,
    val menuMobileView: String,
    val menuFindInPage: String,
    val menuBookmarks: String,
    val menuHistory: String,
    val menuDownloads: String,
    val menuDevTools: String,
    val menuSettings: String,
    val findInPagePlaceholder: String,
    val findPrevDesc: String,
    val findNextDesc: String,
    val closeFindDesc: String,
    // BottomBar
    val navBackDesc: String,
    val navForwardDesc: String,
    val navHomeDesc: String,
    val navExtensionsDesc: String,
    val navDevToolsDesc: String,
    // StartPage
    val incognitoCosmicLabel: String,
    val adBlockerBadge: String,
    val incognitoIsolatedBadge: String,
    val incognitoStartSubtitle: String,
    val statAdsBlocked: String,
    val statTrackersBlocked: String,
    val statActiveExtensions: String,
    val searchEngineHintFormat: String,
    val clearSearchDesc: String,
    val searchAndGoDesc: String,
    val quickExtensions: String,
    val quickDownloads: String,
    val quickDevTools: String,
    val incognitoTabButton: String,
    val searchIconDesc: String,
    // Floating Download Bubble
    val downloadBubbleDesc: String,
    // Tab Switcher
    val tabManagerTitleFormat: String,
    val closeTabManagerDesc: String,
    val normalTabsSegmentFormat: String,
    val incognitoTabsSegmentFormat: String,
    val noIncognitoTabs: String,
    val noNormalTabs: String,
    val createIncognitoTab: String,
    val createNewTab: String,
    val newTabButton: String,
    val incognitoButton: String,
    val burnIncognitoDesc: String,
    val closeTabDesc: String,
    val blockedCountFormat: String,
    val tabActiveLabel: String,
    val tabHibernatedLabel: String,
    val tabRecentlyClosedTitle: String,
    // Media Downloader Sheet
    val mediaDetectorTitle: String,
    val mediaDetectorSubtitle: String,
    val rescanMediaDesc: String,
    val closeDesc: String,
    val noMediaTitle: String,
    val noMediaBody: String,
    val deepRescanButton: String,
    val mainVideoBadge: String,
    val selectQualityLabel: String,
    val selectedDesc: String,
    val outputFileNameLabel: String,
    val downloadWithQualityFormat: String,
    val unknownSize: String,
    val qualitiesCountFormat: String,
    val mseReferenceNotice: String,
    val liveMediaReferenceNotice: String,
    val unavailableMediaSourceNotice: String,
    // Extensions Sheet
    val extensionsTitle: String,
    val extensionsSubtitle: String,
    val addExtensionDesc: String,
    val installedTabFormat: String,
    val storeTabFormat: String,
    val addCustomExtensionButton: String,
    val installButton: String,
    val viewCodeButton: String,
    val uninstallButton: String,
    val deleteExtensionDesc: String,
    val versionLabelFormat: String,
    val matchPatternLabelFormat: String,
    val runAtLabelFormat: String,
    val permissionsLabelFormat: String,
    val createExtDialogTitle: String,
    val extNameLabel: String,
    val extDescLabel: String,
    val extMatchLabel: String,
    val extJsLabel: String,
    val extCssLabel: String,
    val extSaveEnableButton: String,
    val cancelButton: String,
    val deleteButton: String,
    val patternShortFormat: String,
    val extCustomAuthorDefault: String,
    val extCustomDescDefault: String,
    // DevTools Sheet
    val devToolsTitle: String,
    val closeDevToolsDesc: String,
    val consoleLogsHeaderFormat: String,
    val clearConsoleDesc: String,
    val consoleEmptyHint: String,
    val runJsDesc: String,
    val filterAllFormat: String,
    val filterBlocked: String,
    val filterMedia: String,
    val filterXhr: String,
    val clearNetworkDesc: String,
    val domHeaderTitle: String,
    val copyHtmlSourceDesc: String,
    val refreshDomDesc: String,
    val domEmptyHint: String,
    val storageHeaderTitle: String,
    val refreshStorageDesc: String,
    val noActiveCookies: String,
    val copyFieldFormat: String,
    val copiedGenericToast: String,
    val copiedHtmlToast: String,
    val copiedUaToast: String,
    val copiedCookiesToast: String,
    val copiedLocalStorageToast: String,
    val copiedSessionStorageToast: String,
    // Downloads / Bookmarks / History Sheets
    val downloadsTitleFormat: String,
    val clearAction: String,
    val downloadsEmptyTitle: String,
    val downloadsEmptySubtitle: String,
    val pauseDesc: String,
    val cancelDownloadDesc: String,
    val resumeDesc: String,
    val stopAndSaveDesc: String,
    val openFileDesc: String,
    val retryDesc: String,
    val pausedResumeHint: String,
    val downloadCompletedText: String,
    val downloadFailedText: String,
    val downloadCancelledText: String,
    val bookmarksTitleFormat: String,
    val addBookmarkDesc: String,
    val newBookmarkDialogTitle: String,
    val bookmarkTitleLabel: String,
    val bookmarkUrlLabel: String,
    val pinStartPageLabel: String,
    val saveButton: String,
    val historyTitleFormat: String,
    val clearHistoryDesc: String,
    val historyEmptyTitle: String,
    val historyEmptySubtitle: String,
    val removeBookmarkDesc: String,
    val directDownloadLabel: String,
    // Site Info Sheet
    val secureEnvLabel: String,
    val httpsValidLabel: String,
    val httpUnencryptedLabel: String,
    val statusActive: String,
    val statusPaused: String,
    val statusOff: String,
    val adBlockerLabel: String,
    val siteAdBlockerTitle: String,
    val siteAdBlockerPausedFormat: String,
    val siteAdBlockerActiveFormat: String,
    val switchToMobileView: String,
    val switchToDesktopView: String,
    // Settings Sheet
    val settingsTitle: String,
    val settingsLanguageSection: String,
    val settingsPrivacySection: String,
    val settingAdBlockTitle: String,
    val settingAdBlockSub: String,
    val settingTrackerTitle: String,
    val settingTrackerSub: String,
    val settingHttpsTitle: String,
    val settingHttpsSub: String,
    val settingIncognitoCookieTitle: String,
    val settingIncognitoCookieSub: String,
    val settingDntTitle: String,
    val settingDntSub: String,
    val settingCookieBannerTitle: String,
    val settingCookieBannerSub: String,
    val settingJsTitle: String,
    val settingJsSub: String,
    val settingsSearchEngineSection: String,
    val settingsThemeSection: String,
    val settingsCustomRulesSection: String,
    val customRuleHint: String,
    val addButton: String,
    val whitelistModeLabel: String,
    val deleteRuleDesc: String,
    val ruleWhitelistTag: String,
    val ruleBlockTag: String,
    val clearAllDataButton: String,
    // Startup, homepage, incognito & accessibility settings
    val settingsStartupSection: String,
    val settingsHomepageTitle: String,
    val settingsHomepageSub: String,
    val settingsHomepageHint: String,
    val settingsSaveHomepage: String,
    val startupContinueLabel: String,
    val startupNewTabLabel: String,
    val startupHomepageLabel: String,
    val settingsIncognitoSection: String,
    val settingSecureScreenTitle: String,
    val settingSecureScreenSub: String,
    val settingHideRecentsTitle: String,
    val settingHideRecentsSub: String,
    val settingsTextZoomTitle: String,
    val settingsTextZoomSub: String,
    val settingsDefaultBrowserButton: String,
    val settingsDefaultBrowserActive: String,
    val menuPrintPage: String,
    val clearRecentlyClosedDesc: String,
    val closeOtherTabsDesc: String,
    // SSL Warning Dialog
    val sslDialogIconDesc: String,
    val sslDialogTitle: String,
    val sslDialogBodyFormat: String,
    val sslProceedButton: String,
    val sslBackToSafetyButton: String,
    val secureSignInDesc: String,
    val closeWindowDesc: String,
    // Toasts / ViewModel messages
    val toastIncognitoCleared: String,
    val toastDesktopEnabled: String,
    val toastMobileEnabled: String,
    val toastDeepMediaScan: String,
    val toastDownloadStartedFormat: String,
    val toastDownloadingFileFormat: String,
    val toastShieldEnabledHostFormat: String,
    val toastShieldPausedHostFormat: String,
    val toastBookmarkRemoved: String,
    val toastBookmarkAdded: String,
    val toastHistoryCleared: String,
    val toastCustomExtInstalledFormat: String,
    val toastAllBrowsingDataCleared: String,
    /** Newer strings live in a nested holder: the JVM caps constructors at 255 parameters. */
    val extra: AppStringsExtra,
) {
    val settingPullToRefreshTitle: String get() = extra.settingPullToRefreshTitle
    val settingPullToRefreshSub: String get() = extra.settingPullToRefreshSub
    val settingMediaDetectionTitle: String get() = extra.settingMediaDetectionTitle
    val settingMediaDetectionSub: String get() = extra.settingMediaDetectionSub
    val toastMediaDetectionOff: String get() = extra.toastMediaDetectionOff
    val toastDownloadFileDeleteFailed: String get() = extra.toastDownloadFileDeleteFailed
    val toastInvalidMatchPattern: String get() = extra.toastInvalidMatchPattern
    val errorRendererCrashed: String get() = extra.errorRendererCrashed
    val errorRendererKilled: String get() = extra.errorRendererKilled
    val toastReaderUnavailable: String get() = extra.toastReaderUnavailable
    val menuReaderMode: String get() = extra.menuReaderMode
    val menuExitReaderMode: String get() = extra.menuExitReaderMode
    val menuSharePage: String get() = extra.menuSharePage
    val errorPageTitle: String get() = extra.errorPageTitle
    val errorPageCrashTitle: String get() = extra.errorPageCrashTitle
    val errorPageRetry: String get() = extra.errorPageRetry
    val ctxOpenInNewTab: String get() = extra.ctxOpenInNewTab
    val ctxOpenInIncognitoTab: String get() = extra.ctxOpenInIncognitoTab
    val ctxCopyLink: String get() = extra.ctxCopyLink
    val ctxShareLink: String get() = extra.ctxShareLink
    val ctxDownloadLink: String get() = extra.ctxDownloadLink
    val ctxOpenImage: String get() = extra.ctxOpenImage
    val ctxDownloadImage: String get() = extra.ctxDownloadImage
    val ctxCopyImageLink: String get() = extra.ctxCopyImageLink
    val dialogCancel: String get() = extra.dialogCancel
    val externalAppTitle: String get() = extra.externalAppTitle
    val externalAppBodyFormat: String get() = extra.externalAppBodyFormat
    val externalAppOpen: String get() = extra.externalAppOpen
    val externalAppFailed: String get() = extra.externalAppFailed
    val toastLinkCopied: String get() = extra.toastLinkCopied
    val extAllSitesWarning: String get() = extra.extAllSitesWarning
    val toastNotificationsDenied: String get() = extra.toastNotificationsDenied
    val toastOpenFileFailed: String get() = extra.toastOpenFileFailed
    val toastPopupBlocked: String get() = extra.toastPopupBlocked
    val printUnavailable: String get() = extra.printUnavailable
    val printFailed: String get() = extra.printFailed
    val voiceSearchDesc: String get() = extra.voiceSearchDesc
    val tabSearchHint: String get() = extra.tabSearchHint
    val noMatchingTabs: String get() = extra.noMatchingTabs
    val settingsDefaultBrowserTitle: String get() = extra.settingsDefaultBrowserTitle
    val settingsDefaultBrowserSub: String get() = extra.settingsDefaultBrowserSub
    val tabPinDesc: String get() = extra.tabPinDesc
    val clearAllDataConfirmTitle: String get() = extra.clearAllDataConfirmTitle
    val clearAllDataConfirmBody: String get() = extra.clearAllDataConfirmBody
    val clearAllDataConfirmAction: String get() = extra.clearAllDataConfirmAction
    val toastDownloadsCleared: String get() = extra.toastDownloadsCleared
    val tabUnpinDesc: String get() = extra.tabUnpinDesc
    val tabDuplicateDesc: String get() = extra.tabDuplicateDesc
    val downloadsSearchHint: String get() = extra.downloadsSearchHint
    val downloadsFilterAll: String get() = extra.downloadsFilterAll
    val downloadsFilterActive: String get() = extra.downloadsFilterActive
    val downloadsFilterPaused: String get() = extra.downloadsFilterPaused
    val downloadsFilterCompleted: String get() = extra.downloadsFilterCompleted
    val downloadsFilterFailed: String get() = extra.downloadsFilterFailed
    val downloadsEmptyFilteredTitle: String get() = extra.downloadsEmptyFilteredTitle
    val downloadsEmptyFilteredSubtitle: String get() = extra.downloadsEmptyFilteredSubtitle
    val renameDownloadDesc: String get() = extra.renameDownloadDesc
    val renameDownloadTitle: String get() = extra.renameDownloadTitle
    val renameDownloadLabel: String get() = extra.renameDownloadLabel
    val renameDownloadSave: String get() = extra.renameDownloadSave
    val toastDownloadRenamed: String get() = extra.toastDownloadRenamed
    val toastDownloadRenameFailed: String get() = extra.toastDownloadRenameFailed
    val voiceSearchPrompt: String get() = extra.voiceSearchPrompt
    val toastVoiceSearchUnavailable: String get() = extra.toastVoiceSearchUnavailable
    val toastAlreadyDefaultBrowser: String get() = extra.toastAlreadyDefaultBrowser
    val toastDefaultBrowserUnsupported: String get() = extra.toastDefaultBrowserUnsupported
    val bookmarksNoMatchTitle: String get() = extra.bookmarksNoMatchTitle
    val httpAuthTitleFormat: String get() = extra.httpAuthTitleFormat
    val httpAuthUsername: String get() = extra.httpAuthUsername
    val httpAuthPassword: String get() = extra.httpAuthPassword
    val httpAuthSignIn: String get() = extra.httpAuthSignIn
    val jsAlertTitleFormat: String get() = extra.jsAlertTitleFormat
    val jsDialogOk: String get() = extra.jsDialogOk
    val jsDialogSuppress: String get() = extra.jsDialogSuppress
    val toastSafeBrowsingBlocked: String get() = extra.toastSafeBrowsingBlocked
    val startGreeting: String get() = extra.startGreeting
    val startBrandSubtitle: String get() = extra.startBrandSubtitle
    val startQuickAccessTitle: String get() = extra.startQuickAccessTitle
    val startProtectionTitle: String get() = extra.startProtectionTitle
    val startProtectionActive: String get() = extra.startProtectionActive
    val bookmarksEmptyTitle: String get() = extra.bookmarksEmptyTitle
    val bookmarksEmptySubtitle: String get() = extra.bookmarksEmptySubtitle
    val bookmarksSearchPlaceholder: String get() = extra.bookmarksSearchPlaceholder
    val bookmarksFolderBackAction: String get() = extra.bookmarksFolderBackAction
    val bookmarksFolderItemsFormat: String get() = extra.bookmarksFolderItemsFormat

    // Wave 2 — omnibox suggestions
    val omniboxHistoryDesc: String get() = extra.omniboxHistoryDesc
    val omniboxBookmarkDesc: String get() = extra.omniboxBookmarkDesc
    val omniboxOpenTabDesc: String get() = extra.omniboxOpenTabDesc

    // Wave 5 — library wiring (history search/grouping, bookmark import/export)
    val historySearchPlaceholder: String get() = extra.historySearchPlaceholder
    val historyTodayLabel: String get() = extra.historyTodayLabel
    val historyYesterdayLabel: String get() = extra.historyYesterdayLabel
    val bookmarksImportAction: String get() = extra.bookmarksImportAction
    val bookmarksExportAction: String get() = extra.bookmarksExportAction
    val toastBookmarksImportedFormat: String get() = extra.toastBookmarksImportedFormat
    val toastBookmarksExported: String get() = extra.toastBookmarksExported
    val toastLibraryIoFailed: String get() = extra.toastLibraryIoFailed
    val webPermissionTitle: String get() = extra.webPermissionTitle
    val webPermissionBodyFormat: String get() = extra.webPermissionBodyFormat
    val webPermissionCamera: String get() = extra.webPermissionCamera
    val webPermissionMicrophone: String get() = extra.webPermissionMicrophone
    val webPermissionCameraMicrophone: String get() = extra.webPermissionCameraMicrophone
    val webPermissionLocation: String get() = extra.webPermissionLocation
    val webPermissionAllow: String get() = extra.webPermissionAllow
    val webPermissionDeny: String get() = extra.webPermissionDeny

    fun devToolsTabLabel(tab: DevToolsTab): String =
        when (tab) {
            DevToolsTab.CONSOLE -> if (isPersian) "کنسول JS" else "Console"
            DevToolsTab.NETWORK -> if (isPersian) "شبکه" else "Network"
            DevToolsTab.DOM -> if (isPersian) "سورس و DOM" else "DOM & HTML"
            DevToolsTab.STORAGE -> if (isPersian) "کوکی و حافظه" else "Storage"
        }

    fun searchEngineLabel(engine: SearchEngine): String =
        when (engine) {
            SearchEngine.GOOGLE -> "Google"
            SearchEngine.DUCKDUCKGO -> if (isPersian) "DuckDuckGo (خصوصی)" else "DuckDuckGo (Private)"
            SearchEngine.STARTPAGE -> if (isPersian) "Startpage (امن)" else "Startpage (Secure)"
            SearchEngine.BING -> "Bing"
        }

    fun startupLabel(behavior: StartupBehavior): String =
        when (behavior) {
            StartupBehavior.CONTINUE -> startupContinueLabel
            StartupBehavior.NEW_TAB -> startupNewTabLabel
            StartupBehavior.HOMEPAGE -> startupHomepageLabel
        }

    fun themeLabel(theme: ThemePreference): String =
        when (theme) {
            ThemePreference.DARK -> if (isPersian) "تیره کیهانی" else "Cosmic Dark"
            ThemePreference.LIGHT -> if (isPersian) "روشن" else "Light"
            ThemePreference.SYSTEM -> if (isPersian) "مطابق سیستم" else "Follow System"
            ThemePreference.AMOLED -> if (isPersian) "مشکی خالص (AMOLED)" else "AMOLED Black"
            ThemePreference.MATERIAL_YOU -> if (isPersian) "رنگ پویا (Material You)" else "Material You"
        }

    fun extensionName(ext: ExtensionEntity): String =
        if (!ext.isBuiltIn) {
            ext.name
        } else {
            when (ext.id) {
                "ext_dark_reader_pro" -> {
                    if (isPersian) "Dark Reader Pro (حالت شب هوشمند)" else "Dark Reader Pro (Smart Night Mode)"
                }

                "ext_ublock_script_shield" -> {
                    if (isPersian) {
                        "uBlock Script Shield (محافظ پاپ‌آپ و ضد تبلیغ)"
                    } else {
                        "uBlock Script Shield (Popup & Ad Shield)"
                    }
                }

                "ext_video_ad_skipper" -> {
                    if (isPersian) "Video Ad Auto-Skipper (رد خودکار تبلیغ ویدیویی)" else "Video Ad Auto-Skipper"
                }

                "ext_force_copy" -> {
                    if (isPersian) "Force Copy & Context Menu (آزادسازی کپی متن)" else "Force Copy & Context Menu"
                }

                "ext_video_speed" -> {
                    if (isPersian) "Video Speed Controller (کنترلر سرعت پخش)" else "Video Speed Controller"
                }

                "ext_json_prettifier" -> {
                    if (isPersian) "JSON Formatter Pro (نمایشگر زیبای JSON)" else "JSON Formatter Pro"
                }

                else -> {
                    ext.name
                }
            }
        }

    fun extensionDescription(ext: ExtensionEntity): String =
        if (!ext.isBuiltIn) {
            ext.description
        } else {
            when (ext.id) {
                "ext_dark_reader_pro" -> {
                    if (isPersian) {
                        "تم تاریک هوشمند و چشم‌نواز برای تمام وب‌سایت‌های روشن با حفظ کنتراست تصاویر و ویدیوها."
                    } else {
                        "Smart adaptive dark theme for bright websites while preserving image and video contrast."
                    }
                }

                "ext_ublock_script_shield" -> {
                    if (isPersian) {
                        "پاکسازی بنرهای مزاحم کوکی، مسدودسازی پاپ‌آپ‌های تبلیغاتی و خنثی‌سازی اسکریپت‌های ضد مسدودکننده تبلیغات."
                    } else {
                        "Cleans intrusive cookie banners, blocks ad popups, and neutralizes anti-adblock scripts."
                    }
                }

                "ext_video_ad_skipper" -> {
                    if (isPersian) {
                        "فشردن خودکار دکمه رد کردن تبلیغ (Skip Ad) و افزایش سرعت کلیپ‌های تبلیغاتی داخل پخش‌کننده‌های وب."
                    } else {
                        "Automatically clicks Skip Ad buttons and fast-forwards embedded pre-roll video ads."
                    }
                }

                "ext_force_copy" -> {
                    if (isPersian) {
                        "فعال‌سازی انتخاب متن، کپی و منوی راست‌کلیک در سایت‌هایی که کپی کردن را غیرفعال کرده‌اند."
                    } else {
                        "Re-enables text selection, copy, and context menus on restricted websites."
                    }
                }

                "ext_video_speed" -> {
                    if (isPersian) {
                        "افزودن کنترلر شناور تغییر سرعت پخش (0.75x تا 2.5x) روی پخش‌کننده‌های ویدیوی HTML5."
                    } else {
                        "Adds a floating playback speed controller (0.75x to 2.5x) onto HTML5 video players."
                    }
                }

                "ext_json_prettifier" -> {
                    if (isPersian) {
                        "تشخیص خودکار پاسخ‌های خام JSON در تب مرورگر و قالب‌بندی رنگی و خوانا برای توسعه‌دهندگان."
                    } else {
                        "Detects raw JSON responses in the browser tab and formats them with clean developer styling."
                    }
                }

                else -> {
                    ext.description
                }
            }
        }
}

/** Strings added after [AppStrings] reached the JVM constructor parameter limit. */
data class AppStringsExtra(
    val settingPullToRefreshTitle: String,
    val settingPullToRefreshSub: String,
    val toastDownloadFileDeleteFailed: String,
    val toastInvalidMatchPattern: String,
    val errorRendererCrashed: String,
    val errorRendererKilled: String,
    val toastReaderUnavailable: String,
    val menuReaderMode: String,
    val menuExitReaderMode: String,
    val menuSharePage: String,
    val errorPageTitle: String,
    val errorPageCrashTitle: String,
    val errorPageRetry: String,
    val ctxOpenInNewTab: String,
    val ctxOpenInIncognitoTab: String,
    val ctxCopyLink: String,
    val ctxShareLink: String,
    val ctxDownloadLink: String,
    val ctxOpenImage: String,
    val ctxDownloadImage: String,
    val ctxCopyImageLink: String,
    val dialogCancel: String,
    val externalAppTitle: String,
    val externalAppBodyFormat: String,
    val externalAppOpen: String,
    val externalAppFailed: String,
    val toastLinkCopied: String,
    val extAllSitesWarning: String,
    val toastNotificationsDenied: String,
    val toastOpenFileFailed: String,
    val toastPopupBlocked: String,
    val printUnavailable: String,
    val printFailed: String,
    val httpAuthTitleFormat: String,
    val httpAuthUsername: String,
    val httpAuthPassword: String,
    val httpAuthSignIn: String,
    val jsAlertTitleFormat: String,
    val jsDialogOk: String,
    val jsDialogSuppress: String,
    val toastSafeBrowsingBlocked: String,
    val startGreeting: String,
    val startBrandSubtitle: String,
    val startQuickAccessTitle: String,
    val startProtectionTitle: String,
    val startProtectionActive: String,
    val bookmarksEmptyTitle: String,
    val bookmarksEmptySubtitle: String,
    val bookmarksSearchPlaceholder: String,
    val bookmarksFolderBackAction: String,
    val bookmarksFolderItemsFormat: String,
    // Wave 2 — omnibox suggestions
    val omniboxHistoryDesc: String,
    val omniboxBookmarkDesc: String,
    val omniboxOpenTabDesc: String,
    // Wave 5 — library wiring
    val historySearchPlaceholder: String,
    val historyTodayLabel: String,
    val historyYesterdayLabel: String,
    val bookmarksImportAction: String,
    val bookmarksExportAction: String,
    val toastBookmarksImportedFormat: String,
    val toastBookmarksExported: String,
    val toastLibraryIoFailed: String,
    val voiceSearchDesc: String,
    val tabSearchHint: String,
    val noMatchingTabs: String,
    val settingsDefaultBrowserTitle: String,
    val settingsDefaultBrowserSub: String,
    val tabPinDesc: String,
    val tabUnpinDesc: String,
    val tabDuplicateDesc: String,
    val downloadsSearchHint: String,
    val downloadsFilterAll: String,
    val downloadsFilterActive: String,
    val downloadsFilterPaused: String,
    val downloadsFilterCompleted: String,
    val downloadsFilterFailed: String,
    val downloadsEmptyFilteredTitle: String,
    val downloadsEmptyFilteredSubtitle: String,
    val renameDownloadDesc: String,
    val renameDownloadTitle: String,
    val renameDownloadLabel: String,
    val renameDownloadSave: String,
    val toastDownloadRenamed: String,
    val toastDownloadRenameFailed: String,
    val voiceSearchPrompt: String,
    val toastVoiceSearchUnavailable: String,
    val toastAlreadyDefaultBrowser: String,
    val toastDefaultBrowserUnsupported: String,
    val bookmarksNoMatchTitle: String,
    val webPermissionTitle: String,
    val webPermissionBodyFormat: String,
    val webPermissionCamera: String,
    val webPermissionMicrophone: String,
    val webPermissionCameraMicrophone: String,
    val webPermissionLocation: String,
    val webPermissionAllow: String,
    val webPermissionDeny: String,
    val clearAllDataConfirmTitle: String,
    val clearAllDataConfirmBody: String,
    val clearAllDataConfirmAction: String,
    val toastDownloadsCleared: String,
    val settingMediaDetectionTitle: String,
    val settingMediaDetectionSub: String,
    val toastMediaDetectionOff: String,
)

val EnglishStrings =
    AppStrings(
        isPersian = false,
        startPageTitle = "Start Page",
        newTabTitle = "New Tab",
        incognitoTabTitle = "Incognito Tab",
        incognitoStartTitle = "Incognito Start",
        startPageSubUrl = "Start Page",
        sslPopupDefaultTitle = "Secure Sign-In / Popup",
        devToolsPromptOpenPage = "Open a webpage first",
        securityStatusDesc = "Security & AdBlocker status",
        searchOrUrlHint = "Search or enter web address…",
        searchOrUrlIncognitoHint = "Private search or enter URL…",
        clearUrlDesc = "Clear address",
        stopLoadingDesc = "Stop loading",
        reloadDesc = "Reload page",
        extensionsDesc = "Extensions",
        browserMenuDesc = "Browser menu",
        menuNewIncognitoTab = "New Incognito Tab",
        menuAddBookmark = "Add to Bookmarks",
        menuRemoveBookmark = "Remove Bookmark",
        menuDesktopView = "Desktop Site",
        menuMobileView = "Mobile Site",
        menuFindInPage = "Find in Page",
        menuBookmarks = "Bookmarks",
        menuHistory = "History",
        menuDownloads = "Downloads",
        menuDevTools = "Developer Tools (DevTools)",
        menuSettings = "Settings & Privacy",
        findInPagePlaceholder = "Find in page…",
        findPrevDesc = "Previous match",
        findNextDesc = "Next match",
        closeFindDesc = "Close find bar",
        navBackDesc = "Back",
        navForwardDesc = "Forward",
        navHomeDesc = "Home",
        navExtensionsDesc = "Extensions",
        navDevToolsDesc = "Developer Tools",
        incognitoCosmicLabel = "Cosmic Incognito",
        adBlockerBadge = "AdBlocker",
        incognitoIsolatedBadge = "Fully Isolated",
        incognitoStartSubtitle = "No history, persistent cookies, or browsing traces are saved on this device.",
        statAdsBlocked = "Ads Blocked",
        statTrackersBlocked = "Trackers Blocked",
        statActiveExtensions = "Active Add-ons",
        searchEngineHintFormat = "Search with %s or enter URL…",
        clearSearchDesc = "Clear search",
        searchAndGoDesc = "Search and go",
        quickExtensions = "Extensions",
        quickDownloads = "Downloads",
        quickDevTools = "DevTools",
        incognitoTabButton = "Incognito Tab",
        searchIconDesc = "Search",
        downloadBubbleDesc = "Floating media detector & download bubble",
        tabManagerTitleFormat = "Tabs (%d)",
        closeTabManagerDesc = "Close tab manager",
        normalTabsSegmentFormat = "Normal (%d)",
        incognitoTabsSegmentFormat = "Incognito (%d)",
        noIncognitoTabs = "No incognito tabs open",
        noNormalTabs = "No normal tabs open",
        createIncognitoTab = "New Incognito Tab",
        createNewTab = "New Tab",
        newTabButton = "New Tab",
        incognitoButton = "Incognito",
        burnIncognitoDesc = "Close all incognito tabs",
        closeTabDesc = "Close tab",
        blockedCountFormat = "%d blocked",
        tabActiveLabel = "Active",
        tabHibernatedLabel = "Low RAM",
        tabRecentlyClosedTitle = "Recently closed",
        mediaDetectorTitle = "Smart Video & Media Detector",
        mediaDetectorSubtitle = "Auto-filters pre-roll ads • Main page video prioritized",
        rescanMediaDesc = "Rescan media",
        closeDesc = "Close",
        noMediaTitle = "No main video detected on this page yet",
        noMediaBody =
            "Start playing the video on the page; the floating bubble lights up as soon as " +
                "MP4, HLS, or DASH streams are captured while short ad clips are filtered out.",
        deepRescanButton = "Deep Rescan Page",
        mainVideoBadge = "Main Page Video",
        selectQualityLabel = "Select Download Quality:",
        selectedDesc = "Selected",
        outputFileNameLabel = "Output File Name",
        downloadWithQualityFormat = "Download (%s)",
        unknownSize = "Unknown",
        qualitiesCountFormat = "%d qualities",
        mseReferenceNotice =
            "This player exposes a browser-managed MSE/blob reference, not a direct media URL. " +
                "Download is unavailable for this item.",
        liveMediaReferenceNotice = "A live media reference was detected. Live-stream capture is not supported by this download path yet.",
        unavailableMediaSourceNotice = "A downloadable HTTP(S) media source could not be verified for this item.",
        extensionsTitle = "Extensions (Add-ons)",
        extensionsSubtitle = "Firefox-style WebExtensions • UserScript & CSS injection",
        addExtensionDesc = "Create new extension",
        installedTabFormat = "Installed (%d)",
        storeTabFormat = "Add-on Store (%d)",
        addCustomExtensionButton = "Add Custom Extension (UserScript / CSS)",
        installButton = "Install",
        viewCodeButton = "Inspect",
        uninstallButton = "Remove",
        deleteExtensionDesc = "Delete extension",
        versionLabelFormat = "Version: %s • Author: %s",
        matchPatternLabelFormat = "Match Pattern: %s",
        runAtLabelFormat = "Run At: %s",
        permissionsLabelFormat = "Permissions: %s",
        createExtDialogTitle = "Create Custom WebExtension",
        extNameLabel = "Extension Name",
        extDescLabel = "Description",
        extMatchLabel = "URL Match Pattern (e.g. *://*/*)",
        extJsLabel = "JavaScript Code",
        extCssLabel = "CSS Code (optional)",
        extSaveEnableButton = "Install & Enable",
        cancelButton = "Cancel",
        deleteButton = "Delete",
        patternShortFormat = "Pattern: %s",
        extCustomAuthorDefault = "User",
        extCustomDescDefault = "Custom UserScript Add-on",
        devToolsTitle = "Developer Tools (DevTools)",
        closeDevToolsDesc = "Close DevTools",
        consoleLogsHeaderFormat = "Console Logs (%d)",
        clearConsoleDesc = "Clear console",
        consoleEmptyHint = "// No console output yet. Run JavaScript below (e.g. document.title)",
        runJsDesc = "Run JavaScript",
        filterAllFormat = "All (%d)",
        filterBlocked = "Blocked",
        filterMedia = "Media",
        filterXhr = "XHR/API",
        clearNetworkDesc = "Clear network log",
        domHeaderTitle = "HTML DOM & Meta Tags",
        copyHtmlSourceDesc = "Copy HTML source",
        refreshDomDesc = "Refresh DOM",
        domEmptyHint = "Load a webpage and tap Refresh to inspect its DOM.",
        storageHeaderTitle = "Cookies, LocalStorage & User-Agent",
        refreshStorageDesc = "Refresh storage",
        noActiveCookies = "(No active cookies recorded)",
        copyFieldFormat = "Copy %s",
        copiedGenericToast = "Copied",
        copiedHtmlToast = "HTML source copied",
        copiedUaToast = "User-Agent copied",
        copiedCookiesToast = "Cookies copied",
        copiedLocalStorageToast = "localStorage copied",
        copiedSessionStorageToast = "sessionStorage copied",
        downloadsTitleFormat = "Downloads (%d)",
        clearAction = "Clear",
        downloadsEmptyTitle = "No downloads yet",
        downloadsEmptySubtitle = "Downloaded videos and files with live speed, pause, and resume controls appear here.",
        pauseDesc = "Pause",
        cancelDownloadDesc = "Cancel download",
        resumeDesc = "Resume",
        stopAndSaveDesc = "Stop & save",
        openFileDesc = "Open file",
        retryDesc = "Retry",
        pausedResumeHint = "Paused — ready to resume from downloaded offset",
        downloadCompletedText = "Completed • Saved to Downloads/SalviaBrowxer",
        downloadFailedText = "Download failed",
        downloadCancelledText = "Cancelled",
        bookmarksTitleFormat = "Bookmarks (%d)",
        addBookmarkDesc = "Add bookmark",
        newBookmarkDialogTitle = "Add New Bookmark",
        bookmarkTitleLabel = "Title",
        bookmarkUrlLabel = "URL",
        pinStartPageLabel = "Pin to Start Page",
        saveButton = "Save",
        historyTitleFormat = "History (%d)",
        clearHistoryDesc = "Clear all history",
        historyEmptyTitle = "No browsing history yet",
        historyEmptySubtitle = "Pages visited in Incognito tabs are never saved to history.",
        removeBookmarkDesc = "Delete bookmark",
        directDownloadLabel = "Direct Download",
        secureEnvLabel = "SalviaBrowxer Secure Environment",
        httpsValidLabel = "Encrypted HTTPS connection",
        httpUnencryptedLabel = "Unencrypted HTTP connection",
        statusActive = "Active",
        statusPaused = "Paused",
        statusOff = "Off",
        adBlockerLabel = "AdBlocker",
        siteAdBlockerTitle = "AdBlocker on this site",
        siteAdBlockerPausedFormat = "AdBlocker paused on %s (Whitelisted)",
        siteAdBlockerActiveFormat = "Blocking ads, popups & miners on %s",
        switchToMobileView = "Switch to Mobile View",
        switchToDesktopView = "Switch to Desktop View",
        settingsTitle = "Settings & Privacy",
        settingsLanguageSection = "Language / زبان",
        settingsPrivacySection = "Privacy Shield & Blocking",
        settingAdBlockTitle = "Advanced AdBlocker",
        settingAdBlockSub = "Removes banners, popups, miners, and ad scripts",
        settingTrackerTitle = "Tracker Blocker",
        settingTrackerSub = "Blocks cross-site analytics and telemetry scripts",
        settingHttpsTitle = "Auto-Upgrade to HTTPS",
        settingHttpsSub = "Automatically upgrades insecure HTTP URLs to HTTPS",
        settingIncognitoCookieTitle = "Block 3rd-Party Cookies in Incognito",
        settingIncognitoCookieSub = "Maximizes isolation inside private tabs",
        settingDntTitle = "Send Do Not Track (DNT)",
        settingDntSub = "Signals websites not to track your activity",
        settingCookieBannerTitle = "Auto-Reject Cookie Banners",
        settingCookieBannerSub = "Clicks \"Reject all\" or \"Only necessary\" on consent banners; never accepts cookies",
        settingJsTitle = "Enable JavaScript",
        settingJsSub = "Required for Gmail sign-in and modern web apps",
        settingsSearchEngineSection = "Default Search Engine",
        settingsThemeSection = "Browser Appearance",
        settingsCustomRulesSection = "Custom AdBlock Rules (EasyList)",
        customRuleHint = "e.g. ||ads.site^ or ##.banner",
        addButton = "Add",
        whitelistModeLabel = "Exception mode (Whitelist instead of Block)",
        deleteRuleDesc = "Delete rule",
        ruleWhitelistTag = "Allow",
        ruleBlockTag = "Block",
        clearAllDataButton = "Clear History, Cookies & Cache",
        settingsStartupSection = "Startup & Homepage",
        settingsHomepageTitle = "Homepage",
        settingsHomepageSub = "Opened by the Home button and by the Open homepage startup option",
        settingsHomepageHint = "example.com or a full URL",
        settingsSaveHomepage = "Save homepage",
        startupContinueLabel = "Continue where I left off",
        startupNewTabLabel = "Open a new tab",
        startupHomepageLabel = "Open homepage",
        settingsIncognitoSection = "Incognito Hardening",
        settingSecureScreenTitle = "Block screenshots in incognito",
        settingSecureScreenSub = "Adds FLAG_SECURE to the window while a private tab is open",
        settingHideRecentsTitle = "Hide private tabs from Recents",
        settingHideRecentsSub = "Suppresses the task snapshot used by the Recents screen",
        settingsTextZoomTitle = "Text zoom",
        settingsTextZoomSub = "Page text size for every tab",
        settingsDefaultBrowserButton = "Set as default",
        settingsDefaultBrowserActive = "Already the default browser",
        menuPrintPage = "Print / Save as PDF",
        clearRecentlyClosedDesc = "Clear recently closed tabs",
        closeOtherTabsDesc = "Close other tabs",
        sslDialogIconDesc = "SSL Security Warning",
        sslDialogTitle = "SSL Security Warning",
        sslDialogBodyFormat = "The security certificate for the site below is untrusted or expired:\n%s\n\nDo you want to proceed anyway?",
        sslProceedButton = "Proceed (Unsafe)",
        sslBackToSafetyButton = "Back to Safety",
        secureSignInDesc = "Secure sign-in",
        closeWindowDesc = "Close window",
        toastIncognitoCleared = "All incognito tabs cleared",
        toastDesktopEnabled = "Desktop mode enabled",
        toastMobileEnabled = "Mobile mode enabled",
        toastDeepMediaScan = "Deep media scan in progress…",
        toastDownloadStartedFormat = "Downloading \"%s\" started",
        toastDownloadingFileFormat = "Downloading %s",
        toastShieldEnabledHostFormat = "AdBlocker enabled for %s",
        toastShieldPausedHostFormat = "AdBlocker paused on %s",
        toastBookmarkRemoved = "Removed from bookmarks",
        toastBookmarkAdded = "Added to bookmarks",
        toastHistoryCleared = "Browsing history cleared",
        toastCustomExtInstalledFormat = "Extension \"%s\" installed and enabled",
        toastAllBrowsingDataCleared = "Cookies, cache, and history cleared",
        extra =
            AppStringsExtra(
                settingPullToRefreshTitle = "Pull to refresh",
                settingPullToRefreshSub = "Swipe down at the top of a page to reload it",
                toastDownloadFileDeleteFailed = "Download removed, but its file could not be deleted",
                toastInvalidMatchPattern = "Invalid match pattern. Example: https://*.example.com/*",
                errorRendererCrashed = "The page's renderer crashed.",
                errorRendererKilled = "The system stopped this page to free memory.",
                toastReaderUnavailable = "Reader mode isn't available for this page",
                menuReaderMode = "Reader mode",
                menuExitReaderMode = "Exit reader mode",
                menuSharePage = "Share page",
                errorPageTitle = "This page couldn't be loaded",
                errorPageCrashTitle = "Aw, snap! Something went wrong",
                errorPageRetry = "Try again",
                ctxOpenInNewTab = "Open in new tab",
                ctxOpenInIncognitoTab = "Open in incognito tab",
                ctxCopyLink = "Copy link address",
                ctxShareLink = "Share link",
                ctxDownloadLink = "Download link",
                ctxOpenImage = "Open image in new tab",
                ctxDownloadImage = "Download image",
                ctxCopyImageLink = "Copy image address",
                dialogCancel = "Cancel",
                externalAppTitle = "Open in another app?",
                externalAppBodyFormat = "This site wants to open \"%s\" outside the browser.",
                externalAppOpen = "Open",
                externalAppFailed = "No app can open this link",
                toastLinkCopied = "Link copied",
                extAllSitesWarning =
                    "This script will run on every website you visit and can read and change their content, " +
                        "including signed-in pages. Only install code you trust, or restrict the match pattern.",
                toastNotificationsDenied = "Notifications are off: download progress will only show inside the app",
                toastOpenFileFailed = "No app can open this file",
                toastPopupBlocked = "Popup blocked: a direct user gesture is required.",
                printUnavailable = "Printing is unavailable for this tab.",
                printFailed = "Unable to start printing.",
                httpAuthTitleFormat = "Sign in to %s",
                httpAuthUsername = "Username",
                httpAuthPassword = "Password",
                httpAuthSignIn = "Sign in",
                jsAlertTitleFormat = "%s says",
                jsDialogOk = "OK",
                jsDialogSuppress = "Block further dialogs from this page",
                toastSafeBrowsingBlocked = "Dangerous site blocked by Safe Browsing.",
                startGreeting = "Where to today?",
                startBrandSubtitle = "Fast & secure browser",
                startQuickAccessTitle = "Quick access",
                startProtectionTitle = "Your protection",
                startProtectionActive = "Active",
                bookmarksEmptyTitle = "No bookmarks yet",
                bookmarksEmptySubtitle = "Bookmark important pages to keep them close.",
                bookmarksSearchPlaceholder = "Search bookmarks",
                bookmarksFolderBackAction = "Back",
                bookmarksFolderItemsFormat = "%d items",
                omniboxHistoryDesc = "From history",
                omniboxBookmarkDesc = "Bookmark",
                omniboxOpenTabDesc = "Open tab",
                historySearchPlaceholder = "Search history",
                historyTodayLabel = "Today",
                historyYesterdayLabel = "Yesterday",
                bookmarksImportAction = "Import bookmarks",
                bookmarksExportAction = "Export bookmarks",
                toastBookmarksImportedFormat = "%d bookmarks imported",
                toastBookmarksExported = "Bookmarks exported",
                toastLibraryIoFailed = "Could not read or write that file",
                voiceSearchDesc = "Voice search",
                tabSearchHint = "Search tabs",
                noMatchingTabs = "No tabs match your search",
                settingsDefaultBrowserTitle = "Default browser",
                settingsDefaultBrowserSub = "Open links from other apps in SalviaBrowxer",
                tabPinDesc = "Pin tab",
                tabUnpinDesc = "Unpin tab",
                tabDuplicateDesc = "Duplicate tab",
                downloadsSearchHint = "Search downloads",
                downloadsFilterAll = "All",
                downloadsFilterActive = "Active",
                downloadsFilterPaused = "Paused",
                downloadsFilterCompleted = "Completed",
                downloadsFilterFailed = "Failed",
                downloadsEmptyFilteredTitle = "Nothing matches this filter",
                downloadsEmptyFilteredSubtitle = "Change the search text or pick another status.",
                renameDownloadDesc = "Rename download",
                renameDownloadTitle = "Rename file",
                renameDownloadLabel = "File name",
                renameDownloadSave = "Save",
                toastDownloadRenamed = "File name updated",
                toastDownloadRenameFailed = "The file could not be renamed",
                voiceSearchPrompt = "Speak a search or address…",
                toastVoiceSearchUnavailable = "Voice search is not available on this device.",
                toastAlreadyDefaultBrowser = "SalviaBrowxer is already your default browser.",
                toastDefaultBrowserUnsupported = "Default browser role requires Android 10 or later.",
                bookmarksNoMatchTitle = "No bookmark matches this search",
                webPermissionTitle = "Website permission request",
                webPermissionBodyFormat =
                    "%1\$s access is requested by %2\$s. " +
                        "Continue only if you trust this site.",
                webPermissionCamera = "Camera",
                webPermissionMicrophone = "Microphone",
                webPermissionCameraMicrophone = "Camera and microphone",
                webPermissionLocation = "Location",
                webPermissionAllow = "Allow",
                webPermissionDeny = "Deny",
                clearAllDataConfirmTitle = "Clear all browsing data?",
                clearAllDataConfirmBody =
                    "History, cookies, cache and saved site permissions will be deleted. " +
                        "This cannot be undone.",
                clearAllDataConfirmAction = "Clear data",
                toastDownloadsCleared = "Finished downloads cleared",
                settingMediaDetectionTitle = "Media detection",
                settingMediaDetectionSub =
                    "Finds downloadable video/audio on pages; always off in private tabs",
                toastMediaDetectionOff = "Media detection is turned off",
            ),
    )

val PersianStrings =
    AppStrings(
        isPersian = true,
        startPageTitle = "صفحه شروع",
        newTabTitle = "تب جدید",
        incognitoTabTitle = "تب ناشناس",
        incognitoStartTitle = "صفحه شروع ناشناس",
        startPageSubUrl = "صفحه شروع",
        sslPopupDefaultTitle = "ورود امن / پنجره بازشو",
        devToolsPromptOpenPage = "ابتدا یک صفحه وب را باز کنید",
        securityStatusDesc = "وضعیت امنیت و ضد تبلیغ",
        searchOrUrlHint = "جستجو یا آدرس وب…",
        searchOrUrlIncognitoHint = "جستجوی ناشناس یا آدرس وب…",
        clearUrlDesc = "پاک کردن آدرس",
        stopLoadingDesc = "توقف بارگذاری",
        reloadDesc = "بارگذاری مجدد",
        extensionsDesc = "افزونه‌ها",
        browserMenuDesc = "منوی مرورگر",
        menuNewIncognitoTab = "تب ناشناس جدید",
        menuAddBookmark = "افزودن به نشانک‌ها",
        menuRemoveBookmark = "حذف از نشانک‌ها",
        menuDesktopView = "نمای دسکتاپ",
        menuMobileView = "نمای موبایل",
        menuFindInPage = "جستجو در صفحه",
        menuBookmarks = "نشانک‌ها",
        menuHistory = "تاریخچه مرور",
        menuDownloads = "مدیریت دانلودها",
        menuDevTools = "ابزارهای توسعه‌دهنده (DevTools)",
        menuSettings = "تنظیمات و حریم خصوصی",
        findInPagePlaceholder = "جستجو در متن صفحه…",
        findPrevDesc = "نتیجه قبلی",
        findNextDesc = "نتیجه بعدی",
        closeFindDesc = "بستن جستجو",
        navBackDesc = "بازگشت",
        navForwardDesc = "جلو",
        navHomeDesc = "صفحه شروع",
        navExtensionsDesc = "افزونه‌ها",
        navDevToolsDesc = "ابزارهای توسعه‌دهنده",
        incognitoCosmicLabel = "حالت ناشناس",
        adBlockerBadge = "ضد تبلیغ",
        incognitoIsolatedBadge = "ایزوله کامل",
        incognitoStartSubtitle = "هیچ تاریخچه، کوکی ماندگار یا ردپایی روی دستگاه ذخیره نمی‌شود.",
        statAdsBlocked = "تبلیغ مسدود",
        statTrackersBlocked = "ردیاب مسدود",
        statActiveExtensions = "افزونه فعال",
        searchEngineHintFormat = "جستجو با %s یا آدرس وب…",
        clearSearchDesc = "پاک کردن جستجو",
        searchAndGoDesc = "جستجو و رفتن",
        quickExtensions = "افزونه‌ها",
        quickDownloads = "دانلودها",
        quickDevTools = "DevTools",
        incognitoTabButton = "تب ناشناس",
        searchIconDesc = "جستجو",
        downloadBubbleDesc = "حباب شناور تشخیص و دانلود مدیا",
        tabManagerTitleFormat = "مدیریت تب‌ها (%d)",
        closeTabManagerDesc = "بستن مدیریت تب‌ها",
        normalTabsSegmentFormat = "تب‌های عادی (%d)",
        incognitoTabsSegmentFormat = "ناشناس (%d)",
        noIncognitoTabs = "هیچ تب ناشناسی باز نیست",
        noNormalTabs = "هیچ تب عادی باز نیست",
        createIncognitoTab = "ایجاد تب ناشناس",
        createNewTab = "ایجاد تب جدید",
        newTabButton = "تب جدید",
        incognitoButton = "تب ناشناس",
        burnIncognitoDesc = "پاکسازی همه تب‌های ناشناس",
        closeTabDesc = "بستن تب",
        blockedCountFormat = "%d مسدود",
        tabActiveLabel = "فعال",
        tabHibernatedLabel = "کم‌مصرف",
        tabRecentlyClosedTitle = "به‌تازگی بسته‌شده",
        mediaDetectorTitle = "تشخیص هوشمند ویدیو و مدیا",
        mediaDetectorSubtitle = "فیلتر خودکار کلیپ‌های تبلیغاتی پیش از ویدیو • اولویت با ویدیو اصلی",
        rescanMediaDesc = "اسکن مجدد مدیا",
        closeDesc = "بستن",
        noMediaTitle = "هنوز ویدیوی اصلی در این صفحه شناسایی نشده است",
        noMediaBody =
            "پخش ویدیو را در صفحه شروع کنید؛ حباب دانلود به محض تشخیص استریم (MP4 / HLS / DASH) " +
                "روشن می‌شود و کلیپ‌های تبلیغاتی کوتاه نادیده گرفته می‌شوند.",
        deepRescanButton = "اسکن عمیق مجدد صفحه",
        mainVideoBadge = "ویدیو اصلی صفحه",
        selectQualityLabel = "انتخاب کیفیت دانلود:",
        selectedDesc = "انتخاب‌شده",
        outputFileNameLabel = "نام فایل خروجی",
        downloadWithQualityFormat = "دانلود (%s)",
        unknownSize = "نامشخص",
        qualitiesCountFormat = "%d کیفیت",
        mseReferenceNotice =
            "این پخش‌کننده فقط یک ارجاع داخلی MSE/Blob ارائه کرده و نشانی مستقیم فایل در دسترس نیست؛ " +
                "دانلود این مورد ممکن نیست.",
        liveMediaReferenceNotice = "ارجاع به جریان زنده شناسایی شد؛ دریافت جریان زنده در مسیر دانلود فعلی پشتیبانی نمی‌شود.",
        unavailableMediaSourceNotice = "نشانی قابل‌تأیید HTTP(S) برای دانلود این مدیا در دسترس نیست.",
        extensionsTitle = "افزونه‌ها (Add-ons)",
        extensionsSubtitle = "پشتیبانی به سبک فایرفاکس • اسکریپت و استایل وب‌اکستنشن",
        addExtensionDesc = "ساخت افزونه جدید",
        installedTabFormat = "نصب‌شده (%d)",
        storeTabFormat = "فروشگاه افزونه‌ها (%d)",
        addCustomExtensionButton = "افزودن افزونه سفارشی (UserScript / CSS)",
        installButton = "نصب",
        viewCodeButton = "مشاهده کد",
        uninstallButton = "حذف نصب",
        deleteExtensionDesc = "حذف افزونه",
        versionLabelFormat = "نسخه: %s • سازنده: %s",
        matchPatternLabelFormat = "الگوی آدرس: %s",
        runAtLabelFormat = "زمان اجرا: %s",
        permissionsLabelFormat = "دسترسی‌ها: %s",
        createExtDialogTitle = "ساخت افزونه سفارشی (WebExtension)",
        extNameLabel = "نام افزونه",
        extDescLabel = "توضیحات",
        extMatchLabel = "الگوی آدرس (مثلاً *://*/*)",
        extJsLabel = "کد JavaScript",
        extCssLabel = "کد CSS (اختیاری)",
        extSaveEnableButton = "نصب و فعال‌سازی",
        cancelButton = "انصراف",
        deleteButton = "حذف",
        patternShortFormat = "الگو: %s",
        extCustomAuthorDefault = "کاربر",
        extCustomDescDefault = "افزونه سفارشی UserScript",
        devToolsTitle = "ابزارهای توسعه‌دهنده (DevTools)",
        closeDevToolsDesc = "بستن DevTools",
        consoleLogsHeaderFormat = "لاگ‌های کنسول (%d)",
        clearConsoleDesc = "پاکسازی کنسول",
        consoleEmptyHint = "// هنوز خروجی کنسول ثبت نشده است. جاوااسکریپت را پایین اجرا کنید.",
        runJsDesc = "اجرای کد جاوااسکریپت",
        filterAllFormat = "همه (%d)",
        filterBlocked = "مسدودشده",
        filterMedia = "مدیا",
        filterXhr = "XHR/API",
        clearNetworkDesc = "پاکسازی شبکه",
        domHeaderTitle = "HTML DOM و متا تگ‌ها",
        copyHtmlSourceDesc = "کپی سورس HTML",
        refreshDomDesc = "به‌روزرسانی DOM",
        domEmptyHint = "یک صفحه وب را بارگذاری کنید و دکمه Refresh را بزنید.",
        storageHeaderTitle = "کوکی‌ها، LocalStorage و User-Agent",
        refreshStorageDesc = "به‌روزرسانی حافظه",
        noActiveCookies = "(هیچ کوکی فعالی ثبت نشده)",
        copyFieldFormat = "کپی %s",
        copiedGenericToast = "کپی شد",
        copiedHtmlToast = "کد سورس HTML کپی شد",
        copiedUaToast = "User-Agent کپی شد",
        copiedCookiesToast = "کوکی‌ها کپی شدند",
        copiedLocalStorageToast = "localStorage کپی شد",
        copiedSessionStorageToast = "sessionStorage کپی شد",
        downloadsTitleFormat = "مدیریت دانلودها (%d)",
        clearAction = "پاکسازی",
        downloadsEmptyTitle = "لیست دانلودها خالی است",
        downloadsEmptySubtitle = "فایل‌ها و ویدیوهای دانلود شده با جزئیات سرعت، توقف و ادامه اینجا نمایش داده می‌شوند.",
        pauseDesc = "توقف موقت",
        cancelDownloadDesc = "لغو دانلود",
        resumeDesc = "ادامه دانلود",
        stopAndSaveDesc = "توقف و ذخیره",
        openFileDesc = "باز کردن فایل",
        retryDesc = "تلاش مجدد",
        pausedResumeHint = "متوقف شده — آماده ادامه از ادامه حجم دریافت‌شده",
        downloadCompletedText = "تکمیل شده • ذخیره در Downloads/SalviaBrowxer",
        downloadFailedText = "خطا در دانلود",
        downloadCancelledText = "لغو شده",
        bookmarksTitleFormat = "نشانک‌ها (%d)",
        addBookmarkDesc = "افزودن نشانک",
        newBookmarkDialogTitle = "افزودن نشانک جدید",
        bookmarkTitleLabel = "عنوان",
        bookmarkUrlLabel = "آدرس وب",
        pinStartPageLabel = "سنجاق در صفحه شروع",
        saveButton = "ذخیره",
        historyTitleFormat = "تاریخچه مرور (%d)",
        clearHistoryDesc = "پاکسازی کل تاریخچه",
        historyEmptyTitle = "تاریخچه‌ای ثبت نشده است",
        historyEmptySubtitle = "بازدیدهای حالت ناشناس هرگز در تاریخچه ذخیره نمی‌شوند.",
        removeBookmarkDesc = "حذف نشانک",
        directDownloadLabel = "دانلود مستقیم",
        secureEnvLabel = "محیط امن SalviaBrowxer",
        httpsValidLabel = "اتصال رمزنگاری‌شده HTTPS معتبر",
        httpUnencryptedLabel = "اتصال غیررمزنگاری HTTP",
        statusActive = "فعال",
        statusPaused = "متوقف",
        statusOff = "خاموش",
        adBlockerLabel = "ضد تبلیغ",
        siteAdBlockerTitle = "ضد تبلیغ در این سایت",
        siteAdBlockerPausedFormat = "ضد تبلیغ برای %s متوقف شده (Whitelist)",
        siteAdBlockerActiveFormat = "مسدودسازی تبلیغ، پاپ‌آپ و ماینر روی %s",
        switchToMobileView = "تغییر به نمای موبایل",
        switchToDesktopView = "تغییر به نمای دسکتاپ",
        settingsTitle = "تنظیمات و حریم خصوصی",
        settingsLanguageSection = "زبان / Language",
        settingsPrivacySection = "سپر حریم خصوصی و مسدودسازی",
        settingAdBlockTitle = "مسدودکننده تبلیغات پیشرفته (ضد تبلیغ)",
        settingAdBlockSub = "حذف بنرها، پاپ‌آپ‌ها و تگ‌های تبلیغاتی",
        settingTrackerTitle = "مسدودسازی ردیاب‌ها (Trackers)",
        settingTrackerSub = "جلوگیری از اسکریپت‌های آمارگیر و ردیاب بین‌سایتی",
        settingHttpsTitle = "ارتقای خودکار به HTTPS",
        settingHttpsSub = "تبدیل خودکار آدرس‌های ناامن HTTP به HTTPS",
        settingIncognitoCookieTitle = "مسدودسازی کوکی شخص ثالث در حالت ناشناس",
        settingIncognitoCookieSub = "افزایش ایزولاسیون تب‌های ناشناس",
        settingDntTitle = "ارسال درخواست عدم ردیابی (Do Not Track)",
        settingDntSub = "اعلام عدم تمایل به ردیابی به وب‌سایت‌ها",
        settingCookieBannerTitle = "رد خودکار بنر کوکی",
        settingCookieBannerSub = "گزینهٔ «رد کردن» یا «فقط ضروری» را می‌زند و هرگز کوکی را نمی‌پذیرد",
        settingJsTitle = "اجرای جاوااسکریپت (JavaScript)",
        settingJsSub = "برای ورود به جیمیل و وب‌سایت‌های مدرن ضروری است",
        settingsSearchEngineSection = "موتور جستجوی پیش‌فرض",
        settingsThemeSection = "ظاهر مرورگر",
        settingsCustomRulesSection = "قوانین سفارشی ضد تبلیغ (EasyList)",
        customRuleHint = "مثلاً ||ads.site^ یا ##.banner",
        addButton = "افزودن",
        whitelistModeLabel = "حالت استثنا (Whitelist به جای مسدودسازی)",
        deleteRuleDesc = "حذف قانون",
        ruleWhitelistTag = "مجاز",
        ruleBlockTag = "مسدود",
        clearAllDataButton = "پاکسازی کامل تاریخچه، کوکی‌ها و کش",
        settingsStartupSection = "شروع و صفحه اصلی",
        settingsHomepageTitle = "صفحه اصلی",
        settingsHomepageSub = "با دکمهٔ خانه و گزینهٔ «باز کردن صفحه اصلی» باز می‌شود",
        settingsHomepageHint = "مثلاً example.com یا آدرس کامل",
        settingsSaveHomepage = "ذخیرهٔ صفحه اصلی",
        startupContinueLabel = "ادامه دادن از همان جا که بودم",
        startupNewTabLabel = "باز کردن تب جدید",
        startupHomepageLabel = "باز کردن صفحه اصلی",
        settingsIncognitoSection = "سخت‌سازی حالت ناشناس",
        settingSecureScreenTitle = "جلوگیری از اسکرین‌شات در حالت ناشناس",
        settingSecureScreenSub = "تا وقتی تب ناشناس باز است FLAG_SECURE روی پنجره اعمال می‌شود",
        settingHideRecentsTitle = "پنهان‌سازی تب‌های ناشناس از Recents",
        settingHideRecentsSub = "نمای وظایف (Recents) تصویر این تب‌ها را ذخیره نمی‌کند",
        settingsTextZoomTitle = "بزرگ‌نمایی متن",
        settingsTextZoomSub = "اندازهٔ متن صفحات در همهٔ تب‌ها",
        settingsDefaultBrowserButton = "تنظیم به‌عنوان پیش‌فرض",
        settingsDefaultBrowserActive = "هم‌اکنون مرورگر پیش‌فرض است",
        menuPrintPage = "چاپ / ذخیره به‌صورت PDF",
        clearRecentlyClosedDesc = "پاک کردن تب‌های اخیراً بسته‌شده",
        closeOtherTabsDesc = "بستن تب‌های دیگر",
        sslDialogIconDesc = "هشدار امنیتی گواهی SSL",
        sslDialogTitle = "هشدار گواهی امنیتی SSL",
        sslDialogBodyFormat = "گواهی امنیتی وب‌سایت زیر معتبر نیست یا منقضی شده است:\n%s\n\nآیا از ادامه دادن مطمئن هستید؟",
        sslProceedButton = "ادامه با ریسک",
        sslBackToSafetyButton = "بازگشت به امنیت",
        secureSignInDesc = "ورود امن",
        closeWindowDesc = "بستن پنجره",
        toastIncognitoCleared = "تمام تب‌های ناشناس پاکسازی شدند",
        toastDesktopEnabled = "حالت دسکتاپ فعال شد",
        toastMobileEnabled = "حالت موبایل فعال شد",
        toastDeepMediaScan = "اسکن عمیق مدیا در حال انجام است…",
        toastDownloadStartedFormat = "دانلود «%s» شروع شد",
        toastDownloadingFileFormat = "در حال دانلود %s",
        toastShieldEnabledHostFormat = "ضد تبلیغ برای %s فعال شد",
        toastShieldPausedHostFormat = "ضد تبلیغ روی %s متوقف شد",
        toastBookmarkRemoved = "از نشانک‌ها حذف شد",
        toastBookmarkAdded = "به نشانک‌ها اضافه شد",
        toastHistoryCleared = "تاریخچه مرور پاک شد",
        toastCustomExtInstalledFormat = "افزونه «%s» نصب و فعال شد",
        toastAllBrowsingDataCleared = "کوکی‌ها، کش و تاریخچه کاملاً پاکسازی شدند",
        extra =
            AppStringsExtra(
                settingPullToRefreshTitle = "کشیدن برای بارگذاری مجدد",
                settingPullToRefreshSub = "با کشیدن صفحه به پایین در بالای صفحه، آن را دوباره بارگذاری کنید",
                toastDownloadFileDeleteFailed = "دانلود حذف شد، اما فایل آن قابل حذف نبود",
                toastInvalidMatchPattern = "الگوی تطبیق نامعتبر است. نمونه: https://*.example.com/*",
                errorRendererCrashed = "موتور نمایش صفحه از کار افتاد.",
                errorRendererKilled = "سیستم برای آزادسازی حافظه، این صفحه را متوقف کرد.",
                toastReaderUnavailable = "حالت مطالعه برای این صفحه در دسترس نیست",
                menuReaderMode = "حالت مطالعه",
                menuExitReaderMode = "خروج از حالت مطالعه",
                menuSharePage = "اشتراک‌گذاری صفحه",
                errorPageTitle = "این صفحه بارگذاری نشد",
                errorPageCrashTitle = "اوه! مشکلی پیش آمد",
                errorPageRetry = "تلاش دوباره",
                ctxOpenInNewTab = "باز کردن در تب جدید",
                ctxOpenInIncognitoTab = "باز کردن در تب ناشناس",
                ctxCopyLink = "کپی نشانی پیوند",
                ctxShareLink = "اشتراک‌گذاری پیوند",
                ctxDownloadLink = "دانلود پیوند",
                ctxOpenImage = "باز کردن تصویر در تب جدید",
                ctxDownloadImage = "دانلود تصویر",
                ctxCopyImageLink = "کپی نشانی تصویر",
                dialogCancel = "انصراف",
                externalAppTitle = "باز کردن در برنامه دیگر؟",
                externalAppBodyFormat = "این سایت می‌خواهد «%s» را خارج از مرورگر باز کند.",
                externalAppOpen = "باز کردن",
                externalAppFailed = "هیچ برنامه‌ای قادر به باز کردن این پیوند نیست",
                toastLinkCopied = "پیوند کپی شد",
                extAllSitesWarning =
                    "این اسکریپت روی همه وب‌سایت‌هایی که باز می‌کنید اجرا می‌شود و می‌تواند محتوای آن‌ها " +
                        "(حتی صفحات واردشده به حساب) را بخواند و تغییر دهد. " +
                        "فقط کدی را نصب کنید که به آن اعتماد دارید، " +
                        "یا الگوی تطبیق را محدود کنید.",
                toastNotificationsDenied = "اعلان‌ها خاموش است؛ پیشرفت دانلود فقط داخل برنامه نمایش داده می‌شود",
                toastOpenFileFailed = "هیچ برنامه‌ای قادر به باز کردن این فایل نیست",
                toastPopupBlocked = "پنجره پاپ‌آپ مسدود شد: نیاز به اقدام مستقیم کاربر است.",
                printUnavailable = "چاپ برای این زبانه در دسترس نیست.",
                printFailed = "شروع چاپ ممکن نشد.",
                httpAuthTitleFormat = "ورود به %s",
                httpAuthUsername = "نام کاربری",
                httpAuthPassword = "رمز عبور",
                httpAuthSignIn = "ورود",
                jsAlertTitleFormat = "پیام از %s",
                jsDialogOk = "تأیید",
                jsDialogSuppress = "جلوگیری از پنجره‌های بیشتر این صفحه",
                toastSafeBrowsingBlocked = "سایت خطرناک توسط مرور ایمن مسدود شد.",
                startGreeting = "امروز کجا می‌رویم؟",
                startBrandSubtitle = "مرورگر سریع و امن",
                startQuickAccessTitle = "دسترسی سریع",
                startProtectionTitle = "محافظت شما",
                startProtectionActive = "فعال",
                bookmarksEmptyTitle = "هنوز نشانکی نداری",
                bookmarksEmptySubtitle = "صفحه‌های مهم را نشانک کن تا همیشه دم دست باشند.",
                bookmarksSearchPlaceholder = "جست‌وجو در نشانک‌ها",
                bookmarksFolderBackAction = "بازگشت",
                bookmarksFolderItemsFormat = "%d مورد",
                omniboxHistoryDesc = "از تاریخچه",
                omniboxBookmarkDesc = "نشانک",
                omniboxOpenTabDesc = "تب باز",
                historySearchPlaceholder = "جست‌وجو در تاریخچه",
                historyTodayLabel = "امروز",
                historyYesterdayLabel = "دیروز",
                bookmarksImportAction = "درون‌ریزی نشانک‌ها",
                bookmarksExportAction = "برون‌ریزی نشانک‌ها",
                toastBookmarksImportedFormat = "%d نشانک درون‌ریزی شد",
                toastBookmarksExported = "نشانک‌ها برون‌ریزی شدند",
                toastLibraryIoFailed = "خواندن یا نوشتن این فایل ممکن نشد",
                voiceSearchDesc = "جست‌وجوی صوتی",
                tabSearchHint = "جست‌وجوی تب‌ها",
                noMatchingTabs = "تبی با این جست‌وجو پیدا نشد",
                settingsDefaultBrowserTitle = "مرورگر پیش‌فرض",
                settingsDefaultBrowserSub = "باز شدن لینک‌های سایر برنامه‌ها در SalviaBrowxer",
                tabPinDesc = "سنجاق کردن تب",
                tabUnpinDesc = "برداشتن سنجاق تب",
                tabDuplicateDesc = "تکرار تب",
                downloadsSearchHint = "جست‌وجو در دانلودها",
                downloadsFilterAll = "همه",
                downloadsFilterActive = "در جریان",
                downloadsFilterPaused = "متوقف",
                downloadsFilterCompleted = "کامل‌شده",
                downloadsFilterFailed = "ناموفق",
                downloadsEmptyFilteredTitle = "چیزی با این فیلتر پیدا نشد",
                downloadsEmptyFilteredSubtitle = "متن جست‌وجو را تغییر دهید یا وضعیت دیگری را انتخاب کنید.",
                renameDownloadDesc = "تغییر نام دانلود",
                renameDownloadTitle = "تغییر نام فایل",
                renameDownloadLabel = "نام فایل",
                renameDownloadSave = "ذخیره",
                toastDownloadRenamed = "نام فایل به‌روز شد",
                toastDownloadRenameFailed = "تغییر نام فایل ممکن نشد",
                voiceSearchPrompt = "جست‌وجو یا آدرس را بگویید…",
                toastVoiceSearchUnavailable = "جست‌وجوی صوتی در این دستگاه در دسترس نیست.",
                toastAlreadyDefaultBrowser = "سالویا براوزر پیش‌فرض شماست.",
                toastDefaultBrowserUnsupported = "نقش مرورگر پیش‌فرض نیاز به اندروید ۱۰ یا بالاتر دارد.",
                bookmarksNoMatchTitle = "نشانکی با این جست‌وجو پیدا نشد",
                webPermissionTitle = "درخواست دسترسی وب‌سایت",
                webPermissionBodyFormat =
                    "وب‌سایت %2\$s درخواست دسترسی به %1\$s را دارد." +
                        " فقط در صورت اعتماد به این وب‌سایت ادامه دهید.",
                webPermissionCamera = "دوربین",
                webPermissionMicrophone = "میکروفون",
                webPermissionCameraMicrophone = "دوربین و میکروفون",
                webPermissionLocation = "موقعیت مکانی",
                webPermissionAllow = "اجازه دادن",
                webPermissionDeny = "رد کردن",
                clearAllDataConfirmTitle = "همه داده‌های مرور پاک شوند؟",
                clearAllDataConfirmBody =
                    "تاریخچه، کوکی‌ها، کش و مجوزهای ذخیره‌شدهٔ سایت‌ها حذف می‌شوند. " +
                        "این کار برگشت‌پذیر نیست.",
                clearAllDataConfirmAction = "پاک کردن داده‌ها",
                toastDownloadsCleared = "دانلودهای پایان‌یافته پاک شدند",
                settingMediaDetectionTitle = "تشخیص رسانه",
                settingMediaDetectionSub =
                    "ویدیو و صدای قابل دانلود را در صفحات پیدا می‌کند؛ در تب‌های خصوصی همیشه خاموش است",
                toastMediaDetectionOff = "تشخیص رسانه خاموش است",
            ),
    )

fun stringsFor(language: AppLanguage): AppStrings =
    when (language) {
        AppLanguage.ENGLISH -> EnglishStrings
        AppLanguage.PERSIAN -> PersianStrings
    }

val LocalAppStrings = staticCompositionLocalOf { EnglishStrings }
