# Media Engine Parity with Dedicated Downloader Apps — 2.3.0

This document records the viewer, storage and interaction upgrades of the 2.3.0 wave, and
the mechanism study behind them, while keeping every guarantee of the existing engine
(verified probes only, fail-closed, no MSE reconstruction, no DRM bypass).

## 1. What dedicated downloader apps actually do (mechanism study)

A structural teardown of a representative ad-driven "video downloader" APK
(`video.downloader.videodownloader` 2.6.8, minSdk 24 / targetSdk 35) shows five cooperating
layers behind its "detects media on almost every page" reputation:

1. **Native network interception.** `WebViewClient#shouldInterceptRequest` plus a
   `ServiceWorkerClient` observe *every* request, and perform their own HTTP request for
   promising URLs to inspect the response `Content-Type`. This is how extensionless
   endpoints (signed CDN links, `/stream/<id>`) are found.
2. **Request-header harvesting.** `User-Agent`, `Referer` and auth/token headers of the
   site's own player requests are captured and *replayed* on download requests.
3. **DOM + player-event JS hooks.** Injected scripts scan `video`/`audio`/`source`
   elements, listen for `loadedmetadata`/`canplay`/`play` events, re-scan on DOM mutation,
   and scrape player-config JSON and OpenGraph/JSON-LD metadata.
4. **Site-specific extractors** for the major platforms.
5. **Engine details**: a multi-connection resumable download engine, an internal
   player, and master-playlist parsing with `RESOLUTION=` for the quality picker.

SalviaBrowxer 2.2.0 already shipped layers 1 (partial), 2, 3 and 4 plus a multi-part
download engine with HLS/DASH handling. The 2.3.0 wave closes the user-facing gaps.

## 2. What this wave ships

### 2.1 In-app media viewer (zero new dependencies)

`ui/components/SalviaMediaViewer.kt`, opened from the Downloads list through a play button
on every previewable finished item:

* **Video/audio**: platform `VideoView` (MediaPlayer) wrapped in an `AndroidView` — instant
  open, no APK size cost. Tap toggles controls, slider scrubs, play/pause with mono time
  readout, audio focus is requested/released properly, playback pauses on lifecycle stop,
  and the last position is reported back so a re-open continues where the user left off.
* **Images**: pinch-zoom/pan `AsyncImage` with double-tap reset (Coil, already bundled).
* Fullscreen with immersive system bars, keep-screen-on, share / open-external /
  delete-from-within-playback actions.
* `DownloadFilePolicy.isPreviewableMediaFile/isVideoFile/isAudioFile/isImageFile` classify
  finished downloads by MIME first and by known extension only when the stored MIME type is
  meaningless (`*/*`, blank, `application/octet-stream`) — a `text/html` response named
  `page.mp4` never opens in the player.
* Viewer strings live in `ui/i18n/ViewerStrings.kt` (English + Persian) with a dedicated
  Persian play label, separate from the download "resume" wording.

### 2.2 Deleting a download always removes the real file

`DownloadFileAccess.deletePublishedFile` takes the file name and falls back to deleting the
app's own MediaStore rows for the same folder + display name when the stored URI cannot be
removed directly (stale URI, entry published by an earlier install, record that lost its
`localUri`). Combined with the coordinator path (`DownloadCoordinator.delete(download,
deleteFile = true)` — also cancelling any running transfer and staging data), removing an
item from the Downloads list — or deleting from inside the viewer — never leaves an
orphaned file behind.

### 2.3 Omnibox select-all

Touching the address bar selects the entire URL, so typing a new address replaces the old
one in a single gesture (tap → type → Go). The selection is armed on focus gain and on the
first tap of an editing session; once the user has typed, later taps place the caret
normally. Implemented with a `TextFieldValue`-based omnibox, a press-interaction re-select,
and an `omniboxEditedDuringFocus` guard in `BrowserTopBar`.

## 3. Static-analysis policy

`config/detekt/detekt.yml` (wired into the build through `buildUponDefaultConfig` +
`config.setFrom` in `app/build.gradle.kts`) exempts `@Composable` declarations from
`FunctionNaming`, `LongMethod`, `LongParameterList`, `CyclomaticComplexMethod` and
`MagicNumber`, mirroring the intent already documented in `.editorconfig` for ktlint and
what the pre-existing baseline already accepted for this codebase's composables. Every rule
still applies in full to ordinary (non-composable) functions — non-composable findings in
this wave were solved with real refactors (a `deleteUriDirectly` helper extracted from
`deletePublishedFile`, single-return `matchesKind`).

## 4. Release automation

Releases keep the established tag-driven path: pushing a `v*` tag (e.g. `v2.3.0`) runs the
full quality matrix, builds and verifies the signed APK, and publishes the GitHub Release
with generated notes — exactly how 2.2.0 shipped. An additional auto-release workflow
(publishing on merge to `main` whenever `versionName` has no release yet, plus a manual
`release_tag` dispatch input) is prepared as a follow-up; it lands once the repository's
GitHub App integration is granted the *Workflows* permission, or with a one-file commit
pushed from a local clone.

## 5. Verification

* New unit tests: `DownloadPreviewPolicyTest` (viewer classification, 6 tests).
* Full CI matrix (unit tests, detekt, ktlint, lintDebug, R8, assembleDebug) runs on the
  pull request; manual on-device checks worth doing after merge: play a finished MP4/M4A
  download from the Downloads list, delete it from the player, confirm the file is gone
  from the system Downloads folder, and confirm tap-select-all in the omnibox.

## 6. Designed for the next wave

The deep MIME probe layer for extensionless endpoints (metadata-only `Range: bytes=0-0`
Content-Type verification with per-tab budgets), the observe-only service-worker media
hook and all-frames DOM sniffing are designed and policy-tested on the
`media-engine-deep-sniff-player` branch and land next; nothing in this wave changes the
established detection semantics.
