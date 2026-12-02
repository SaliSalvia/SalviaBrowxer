# Redesign inventory — baseline main

Baseline: `main` at `c204db7e5494e0b8af852aa11726d2a53b7802d2` (2026-11-28 merge).
Working branch: `ui/redesign`.

## Phase checklist

- [x] Phase 0 — baseline repository and UI inventory
- [ ] Phase 1 — design tokens and theme
- [ ] Phase 2 — shared UI kit
- [ ] Phase 3 — browser chrome and floating bottom bar
- [x] Phase 4 — start page
- [ ] Phase 5 — tab switcher
- [ ] Phase 6 — browser menu sheet
- [ ] Phase 7 — media downloader and bubble
- [ ] Phase 8 — remaining sheets and dialogs
- [ ] Phase 9 — visual and accessibility QA
- [ ] Phase 10 — motion foundation
- [ ] Phase 11 — signature micro-interactions
- [ ] Phase 12 — screen choreography
- [ ] Phase 13 — empty/error states, announcements and QA

## UI composition map

| Reference screen | Current composition |
|---|---|
| 01 Start | `StartPageScreen` in `MainActivity.kt` when `activeTab.isStartPage` |
| 02 Browser | `BrowserTopBar` + `WebViewContainer` + `FloatingDownloadBubble` + `BrowserBottomBar` |
| 03 Tabs | `TabSwitcherScreen` |
| 04 Menu | `DropdownMenu` local to `BrowserTopBar` (menuExpanded currently private) |
| 05 Media | `MediaDownloaderSheet` + `FloatingDownloadBubble` |

Other UI surfaces not represented in the five references: `BookmarksSheet`, `DownloadsSheet`, `HistorySheet`, `SiteInfoSheet`, `SettingsSheet`, `ExtensionsSheet`, `DevToolsSheet`, inline find-in-page, error page, dialogs and snackbars.

## Existing controls and callbacks

### BrowserTopBar

| Control | Callback / behavior |
|---|---|
| Site shield/security pill | `onOpenSheet(ActiveSheet.SITE_INFO)` |
| Omnibox submit | `onNavigate(urlInput)` |
| Clear URL | local input clear only |
| Reload/stop | `onReloadOrStop()` |
| Extensions shortcut | `onOpenSheet(ActiveSheet.EXTENSIONS)` |
| MoreVert menu | opens private `menuExpanded` state |
| New incognito tab | `onCreateIncognitoTab()` |
| Add/remove bookmark | `onToggleBookmark()` |
| Desktop/mobile mode | `onToggleDesktopMode()` |
| Find in page | `onOpenSheet(ActiveSheet.FIND_IN_PAGE)` |
| Reader mode | `onToggleReaderMode()` |
| Share page | `onSharePage()` |
| Bookmarks / History / Downloads / DevTools / Settings | `onOpenSheet(BOOKMARKS/HISTORY/DOWNLOADS/DEVTOOLS/SETTINGS)` |
| Find query / previous / next / close | `onFindQueryChange`, `onFindNext(false/true)`, `onCloseFind()` |

### BrowserBottomBar

| Control | Callback |
|---|---|
| Back | `onBack()` (enabled on a non-start page or when `canGoBack`) |
| Forward | `onForward()` (enabled when `canGoForward`) |
| Home | `onHome()` |
| Extensions | `onOpenExtensions()` |
| Tabs counter | `onOpenTabSwitcher()` |
| DevTools | `onOpenDevTools()` |

### Start page

| Control | Callback / behavior |
|---|---|
| Search field IME Search | `onNavigate(searchText)` |
| Search & Go | `onNavigate(searchText)` |
| Clear search | local input clear only |
| Extensions quick action | `onOpenSheet(EXTENSIONS)` |
| Downloads quick action | `onOpenSheet(DOWNLOADS)` |
| DevTools quick action | `onOpenSheet(DEVTOOLS)` |
| Incognito tab action | `onNewIncognitoTab()` |
| Speed-dial bookmark | `onNavigate(bookmark.url)` |
| Protection stats | read-only values from `BrowserSettings` and enabled extensions |

No add-bookmark callback exists on the start page today; the HTML “+” speed-dial tile is therefore not wired in this phase without a business-logic change.

### Tab switcher

- Local Normal / Incognito filter state is keyed to the active tab's incognito state.
- Close button: `onCloseTab(tab.id)`; selecting a card: `onSelectTab(tab.id)`.
- New normal/incognito: `onNewTab(false/true)`.
- Close all incognito: `onCloseAllIncognito()`.
- Dismiss/back: `onDismiss()`.

### Sheets and overlays (MainActivity composition)

| Surface | Existing callbacks |
|---|---|
| Media downloader | `onStartDownload(fileName, quality, sourcePageUrl)`, `onRescanMedia()`, `onDismiss()` |
| Extensions | `onToggleEnabled`, `onSetInstalled`, `onCreateCustomExtension`, `onDeleteCustomExtension`, `onDismiss` |
| DevTools | `onSelectDevToolsTab`, `onEvaluateJs`, `onClearConsole`, `onClearNetwork`, `onRefreshDom`, `onCopyFeedback`, `onDismiss` |
| Downloads | `onPause`, `onResume`, `onCancel`, `onDelete`, `onClearFinished`, `onDismiss` |
| Bookmarks | `onOpenUrl`, `onAddBookmark`, `onDeleteBookmark`, `onDismiss` |
| History | `onOpenUrl`, `onDeleteItem`, `onClearAll`, `onDismiss` |
| Site info | `onToggleSiteAdBlock`, `onToggleDesktopMode`, `onDismiss` |
| Settings | ad/tracker/HTTPS/3p-cookie/JavaScript/DNT/pull-to-refresh toggles; search engine/theme/language selection; custom ad-rule add/delete; clear all browsing data; dismiss |
| Find in page | query, previous/next, close callbacks listed above |

## Ownership and composition

- `menuExpanded` is private `remember { mutableStateOf(false) }` state inside `BrowserTopBar`.
- Bottom-bar callbacks are supplied by `SalviaBrowserApp` in `MainActivity.kt`; the top and bottom bars are composed together in a single `Scaffold`.
- The active tab, sheet state, navigation, and all business data remain owned by `BrowserViewModel`; visual changes must not move that ownership.
