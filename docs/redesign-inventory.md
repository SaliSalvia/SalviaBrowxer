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


## Phase 13 progress and acceptance record (2026-12-03)

### A — visual and motion work
- [x] Shared SalviaSwitch now covers the remaining Extensions toggle.
- [x] New-media cards flash the Salvia blue tint once per media ID, only when Reduce Motion is off; the animation is driven by the existing detected-media list and does not invent download progress.
- [x] Quality selection and tab/shield counters use the shared duration tokens and simplify to 100ms fades under Reduce Motion.
- [x] Shared header close button uses the localized closeDesc string.
- [x] Menu grid corrected to 4 columns × 2 rows; eight action tiles stagger in at 20ms intervals and the action rows follow after the tiles.
- [x] Shared UI kit includes 390×844 dp dark previews for FA/RTL and EN/LTR.

### B — additive interactions using existing paths
- [x] Switch haptic: SalviaSwitch.onCheckedChange (existing toggle callback).
- [x] Segmented haptic: SalviaSegmented.onSelect(index) (existing local selection callback; only fires when the selected index changes).
- [x] Tab swipe-close haptic: existing swipe threshold and onClose() callback.
- [x] Bubble edge-snap haptic: existing drag release handler; no navigation or download behavior changed.
- [ ] Tabs/back long-press shortcuts are skipped: current bottom bar does not expose a New Tab callback or a page-history stack callback.
- [ ] Bar auto-hide is skipped: no existing WebView scroll callback is wired to the browser bars.

### C — follow-ups only (not implemented)
- Undo close-tab, paste-and-go, smart default download quality, tab groups, first-run onboarding, suggestion ranking, and new settings toggles.
- Download ring/progress/checkmark, completion haptic/snackbar, and bubble progress ring/particles require a real download-progress/completion callback; the current media-card callback only starts a download.
- TalkBack announcements for download milestones and tab-close confirmation require explicit state/events that are not exposed by the current UI contracts.
- Theme-wide colour cross-fade, tab-grid reflow/hero transitions, and sheet drag-handle feedback still need device tuning and/or supported state hooks.

### Verification status
- [ ] gradle :app:testDebugUnitTest :app:assembleDebug — not run: system Gradle is unavailable in this environment.
- [ ] gradle :app:lintDebug — not run: system Gradle is unavailable in this environment.
- [ ] Android Studio previews and visual HTML parity — not rendered here.
- [ ] TalkBack, 1.3× font scale, 360dp, landscape, light/incognito, and keyboard-open QA — not run on a device/emulator.
- [ ] adb shell dumpsys gfxinfo, janky-frame percentage and cold-start comparison — no Android device/emulator or Android SDK available.
- [x] Static scope check: edits in this work remain limited to UI components, theme, i18n and this inventory. Confirm again against main in the final report.


## Phase 13 correction — tab filter parity

- Replaced the remaining Material 3 SegmentedButton in TabSwitcherScreen with the shared SalviaSegmented control, matching the custom design language.
- Kept the same local Normal/Incognito selection state, localized count labels and both existing test tags.
- Added optional icon and testTag lists to SalviaSegmented with default values (source-compatible), plus radio-group/radio-button semantics and the existing onSelect callback.
- Tier B segmented haptic is now wired to the existing selection callback and only fires when the selected index changes.


## Shared bottom-sheet chrome

- A single Salvia drag handle (40×4dp, 22% on-surface) is now shared by the browser menu, media downloader and site-info sheet.
- All three use the same Salvia sheet silhouette; menu and media/site-info surfaces use the shared scrim token.
