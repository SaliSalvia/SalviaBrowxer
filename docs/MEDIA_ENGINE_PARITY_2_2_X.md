# Media Engine Parity with Dedicated Downloader Apps — 2.2.x

This document records the mechanism study and the detection/downloader/player upgrades that
bring SalviaBrowxer's media engine to the level users expect from dedicated "all video
downloader" apps, while keeping every guarantee of the existing engine (verified probes
only, fail-closed, no MSE reconstruction, no DRM bypass).

## 1. What dedicated downloader apps actually do (mechanism study)

A structural teardown of a representative ad-driven "video downloader" APK
(`video.downloader.videodownloader` 2.6.8, minSdk 24 / targetSdk 35) shows five cooperating
layers behind its "detects media on almost every page" reputation:

1. **Native network interception.** `WebViewClient#shouldInterceptRequest` plus a
   `ServiceWorkerClient` observe *every* request. Unlike URL-pattern matching alone, the
   interceptor performs its own HTTP request for promising URLs and inspects the response
   `Content-Type` (`application/vnd.apple.mpegurl`, `application/x-mpegURL`, `video/mp4`,
   DASH). This is how extensionless endpoints (signed CDN links, `/stream/<id>`) are found.
2. **Request-header harvesting.** `User-Agent`, `Referer` and the auth/token headers of the
   site's own player requests (`x-guest-token`, `x-csrf-token`, `authorization`,
   `X-IG-App-ID`, `X-CSRFToken`, …) are captured and *replayed* on download requests, so a
   download works where a naive fetch returns 403.
3. **DOM + player-event JS hooks.** Injected scripts scan `video`/`audio`/`source`
   elements, listen for `loadedmetadata` / `canplay` / `canplaythrough` / `play` events,
   re-scan on DOM mutation, and scrape player-config JSON and OpenGraph/JSON-LD metadata.
4. **Site-specific extractors** for the major platforms, plus a hidden background WebView
   for JS-rendered pages.
5. **Engine details**: a multi-connection resumable download engine, three parallel
   executors for HLS segments with an FFmpeg-based remux, a Media3/ExoPlayer-powered
   internal player, and master-playlist parsing with `RESOLUTION=(\d+x\d+)` for the
   quality picker.

SalviaBrowxer already had layers 2–4 (header store with per-origin replay, DOM/fetch/XHR/
MSE hooks, platform extractors, a generic page extractor, multi-part downloads with HLS
AES-128 handling and MediaMuxer remux). The 2.2.x upgrades close the remaining gaps.

## 2. What this wave adds

### 2.1 Deep MIME probing (the extensionless-endpoint gap)

* `engine/DeepMediaRequestPolicy.kt` — pure, unit-tested eligibility rules: only GET
  subresources whose URL *path* carries a media-shaped token (`video`, `stream`, `manifest`,
  `hls`, `dash`, `playlist`, `get_file`, `videoplayback`, …) are worth a probe; static
  assets and opaque schemes are rejected with zero network cost. `DeepProbeBudget` bounds
  the probes per page load (default 24) and is re-armed on every navigation.
* `MediaSnifferEngine.deepProbeContentType` — a metadata-only `Range: bytes=0-0` GET
  through the existing redirect/header-aware probe path; only response *headers* are read,
  so a multi-gigabyte file costs the same one-byte request as a tiny clip. A verified media
  `Content-Type` promotes the post-redirect final URL into the regular verified pipeline
  (which expands manifests into per-resolution qualities and replays captured headers).
* Wiring lives in `BrowserViewModel.shouldDeepProbeRequest` / `scheduleDeepMimeProbe`:
  globally capped at 3 concurrent probes, deduplicated per URL and tab, cookies and the
  tab's captured request headers included.

### 2.2 Service-worker media visibility

Media served by a service worker never reaches `shouldInterceptRequest`. An app-wide
observe-only `ServiceWorkerClientCompat` (`installServiceWorkerMediaHook`) now feeds those
requests into the very same pipeline. It always returns null, so the page's own worker
still serves everything — the browser only listens. The hook detaches itself in
`onCleared()`.

### 2.3 All-frames DOM sniffing

`domSnifferScript` is now registered as a document-start script, so it executes in **every
frame** — including cross-origin embeds, which is where many sites hide their real player.
The early hook (fetch/XHR/MSE) was already all-frames; the DOM sniffer now is too. Player
events `canplay` and `durationchange` were added alongside `play`/`loadedmetadata`, and the
no-`DOCUMENT_START_SCRIPT` fallback path injects the DOM sniffer too.

### 2.4 Mime-verified media is never dropped for being small

`probeNetworkMedia` previously discarded candidates below a fixed size floor, which killed
legitimate short clips whenever the size header was small. The floors now apply only to
weakly identified candidates; a server-confirmed `video/*`, `audio/*`, `mpegurl` or
`dash+xml` Content-Type always stays downloadable.

### 2.5 In-app media viewer (zero new dependencies)

`ui/components/SalviaMediaViewer.kt`:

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

### 2.6 Deleting a download always removes the real file

`DownloadFileAccess.deletePublishedFile` now takes the file name and falls back to
deleting the app's own MediaStore rows for the same folder + display name when the stored
URI cannot be removed directly (stale URI, entry published by an earlier install, record
that lost its `localUri`). Combined with the existing coordinator path
(`DownloadCoordinator.delete(download, deleteFile = true)` — also cancelling any running
transfer and staging data), removing an item from the Downloads list never leaves an
orphaned file behind.

### 2.7 Omnibox select-all

Touching the address bar selects the entire URL, so typing a new address replaces the old
one in a single gesture (tap → type → Go). The selection is armed on focus gain and on the
first tap of an editing session; once the user has typed, later taps place the caret
normally. Implemented with a `TextFieldValue`-based omnibox, a press-interaction re-select,
and an `omniboxEditedDuringFocus` guard in `BrowserTopBar`.

## 3. Static-analysis policy

`config/detekt/detekt.yml` (new) exempts `@Composable` declarations from
`FunctionNaming`, `LongMethod` and `MagicNumber`, mirroring the intent already documented
in `.editorconfig` for ktlint ("Compose UI functions conventionally use PascalCase…").
Pre-existing baselined findings are unaffected (they simply stop matching), and every rule
still applies in full to ordinary (non-composable) functions — the viewer's non-composable
time formatter, for example, keeps its constants in `const val` declarations.

## 4. Verification

* New unit tests: `DeepMediaRequestPolicyTest` (eligibility, content-type classification,
  budget re-arm behaviour, 10 tests) and `DownloadPreviewPolicyTest` (viewer
  classification, 6 tests).
* Existing suites are untouched by the signature-compatible changes
  (`deletePublishedFile` gained a defaulted parameter).
* Full CI matrix (unit tests, detekt, ktlint, lintDebug, R8, assembleDebug) runs on the
  pull request; manual on-device checks worth doing after merge: play a finished MP4/M4A
  download from the Downloads list, delete it from the player, confirm the file is gone
  from the system Downloads folder, and confirm tap-select-all in the omnibox.
