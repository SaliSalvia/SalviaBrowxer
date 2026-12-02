# Redesign inventory — baseline main

Baseline: `main` at `c204db7e5494e0b8af852aa11726d2a53b7802d2` (2026-11-28 merge).
Working branch: `ui/redesign`.

## Phase checklist

- [x] Phase 0 — baseline repository and UI inventory
- [x] Phase 1 — design tokens and theme
- [x] Phase 2 — shared UI kit
- [x] Phase 3 — browser chrome and floating bottom bar (fallback: Extensions fifth slot; MoreVert retained in top bar)
- [x] Phase 4 — start page
- [x] Phase 5 — tab switcher
- [x] Phase 6 — browser menu sheet
- [x] Phase 7 — media downloader and bubble
- [x] Phase 8 — remaining sheets and dialogs (library sheets, site info, media sheet, error/dialog surfaces)
- [ ] Phase 9 — visual and accessibility QA
- [x] Phase 10 — motion foundation (shared press feedback, switch, reduce-motion, RTL progress)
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


## Redesign notes (2026-12-03)

- Phase 3 fallback is intentionally retained: the bottom bar's fifth slot opens Extensions; MoreVert remains in the address-bar row, and DevTools remains reachable from the Menu sheet. This avoids changing the ownership of `menuExpanded` in `MainActivity.kt`.
- Phase 8 uses the existing sheet/screen callbacks only. Bookmarks now has an explicit localized empty state; no synthetic counts or bookmark samples were introduced.
- Phase 10 adds ≥48dp hit regions to shared icon buttons/chips/switches/segments, toggle haptics on the existing switch callback, press feedback that becomes alpha-only under Reduce Motion, and logical-start progress rendering.
- Build/test/lint and rendered UI parity are still unverified in this environment: Java 21 is present, but system Gradle and Android SDK are not installed. No claim of compilation or on-device performance is made.


## Phase 11 progress (2026-12-03)

- [x] Animated shield count and state-based security tint (A).
- [x] Gradient loading track with a small endpoint spark (A).
- [x] Bottom-bar tab-count transition (A).
- [x] Quality selection colour transition with the existing local selection state (A).
- [x] Segmented indicator now slides in logical start/end direction (A).
- [x] Tab-card swipe close/reset obeys Reduce Motion; the close button has a 48dp target (A).
- [ ] Remaining motion polish: animated theme palette transition, gesture-compatible sheet/menu staggering, card reflow/thumbnail hero treatment, media completion ring/particles. Completion of those details is limited by current source hooks/state; unsupported states are not fabricated.


## Phase 12 progress (2026-12-03)

- [x] Browser menu's eight existing action tiles enter with a short stagger (A); Reduce Motion uses a simple 100ms fade.
- [ ] Start-page entrance, tab grid reflow and media-download completion choreography remain unverified/incomplete: the code needs device/render comparison and, for completion rings/checkmarks, a progress/completion callback that is not exposed by the current sheet.
- [x] Shared UI kit has 390×844 dp dark previews for both Persian RTL and English LTR. These previews are source additions only; they have not been rendered in Android Studio in this environment.
