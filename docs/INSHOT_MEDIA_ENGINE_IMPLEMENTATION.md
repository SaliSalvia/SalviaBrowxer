# InShot/XDownloader-style media engine — implementation notes

This wave ports the mechanisms described in the XDownloader (InShot Video Downloader 2.6.8)
reverse-engineering report into SalviaBrowxer, on top of the 2.3.0 engine. Existing
guarantees stay: verified HTTP(S) sources only, no DRM/SAMPLE-AES bypass, no MSE buffer
reconstruction, and the existing Room queue, WorkManager and Android 14+ UIDT jobs.

## 1. Detection engine (five layers)

| Layer | Reference mechanism | Implementation |
| --- | --- | --- |
| 1. Request-header harvest | `shouldInterceptRequest` captures Instagram/X/FC2 auth headers | `PlatformAuthHeaderPolicy` + `MediaRequestHeaderStore`. Per-tab, in-memory, TTL 10 min, strict per-platform allow-list and value shape (X `authorization` accepts the public guest bearer only), replayed only to the exact origin that captured it and stripped on cross-origin redirects (`replayableHeaderNames`) |
| 2. Transparent m3u8/mpd proxy | re-fetch manifest with the page's headers, parse, return the same bytes to WebView | `MediaProxyPolicy` + `MediaManifestProxy` called from `BrowserViewModel.interceptRequest` (both tab and popup WebViews). Returns `WebResourceResponse` with CORS/cache headers passed through; any failure returns `null` so WebView performs its own request and the normal async probe is restored (`restoreNetworkProbe`); the probe is skipped only when the proxy produced detected media |
| 3. HLS/DASH parser | `NAME` then `RESOLUTION` height, 720 default, label normalisation (4K/Source/original) | `HlsVariantPolicy` shared by `MediaSnifferEngine.parseHlsManifestBody` and the downloader's `extractHighestVariantUrl` |
| 4. Platform extractors | per-platform endpoints | `PlatformMediaExtractors` adds **Eporner** (hash/vid token → `/xhr/video/` JSON), **Pornhub** (embed iframe → `setVideoUrl*` / `mediaDefinitions`, including `remote` JSON arrays), **Bilibili TV** (`/intl/gateway/web/playurl` video + audio resources), **FC2** (`/api/v3/videoplaylist/<id>`), on top of the existing 15+ extractors; platform page probes receive harvested platform auth headers |
| 5. Extension / generic detection | `onLoadResource` + 50-extension MIME map + inline player JS | `UniversalPlayerConfigs` now also reads `html5player.setVideoUrlHigh/Low/HLS` (Xvideos/XNXX-family pages), `window.playerConfig` progressive/HLS entries, non-remote `mediaDefinitions` entries, and the existing jwplayer/Video.js/Flowplayer/Kaltura/hydration scans; Xvideos, XNXX, xHamster, Redtube, SpankBang and Thumbzilla pages are auto-probed with the generic extractor (`matchInlinePlayerPage`); `MediaPlatformDetector` labels Bilibili, FC2, Eporner, Pornhub, Xvideos, XNXX, xHamster, Redtube, SpankBang, Thumbzilla |

Manifest bodies fetched by the proxy are parsed once by
`MediaSnifferEngine.detectFromManifestBody`; an HLS media playlist without variants yields
one "Auto Quality (HLS -> MP4)" choice.

## 2. Download engine

* **Size preview before download** — `SizeEstimatePolicy` + `estimateHlsTotalFromFirstSegment`:
  one `Range: bytes=0-0` request on the first segment, full segment size × segment count,
  +20% margin below 3 GB when there are more than 10 segments. Byte-range playlists skip it.
  Direct-file downloads keep the existing range probe.
* **AES-128 decryption** — already present (streaming `AES/CBC/PKCS5Padding`, sequence or
  explicit IV, `EXT-X-MAP`, key cache); unchanged.
* **Two-track mux** — Android native `MediaExtractor` + `MediaMuxer` remux (no FFmpeg
  dependency, no APK size cost); unchanged.
* **Parallel segments** — six concurrent segment fetches per download; up to
  `MAX_CONCURRENT_MANIFEST_DOWNLOADS = 3` HLS/DASH jobs run at once (the reference engine's
  three manifest executors); extra HLS/DASH jobs wait for a free slot, cancellation-aware.
* **403 identity fallback** — `DownloadIdentityPolicy` + `executeWithProfileCookies`: a
  403 response is retried once with the other identity (mobile ↔ desktop User-Agent with
  the same Chrome major), like the reference engine's agent switching.
* **Global request identity** — a neutral `Accept-Language: en-US,en;q=0.9` is attached
  when a request does not already carry one (probe extraction, manifest proxy, downloads).
* **Smart resume reset** — when a resumed request (single stream, range part or helper
  file) answers 404/410 because the signed partial URL expired, the partial bytes are
  discarded and the transfer restarts from zero on the next retry (`isGoneResumeError`).
* **Retry/backoff** — existing `withRetries` and `DownloadFilePolicy` unchanged.

## 3. Boundaries and honest limits

* Platform auth headers are limited to Instagram (`x-ig-app-id`, `x-asbd-id`,
  `x-csrftoken`), X/Twitter (`authorization` guest bearer, `x-csrf-token`, `x-guest-token`)
  and FC2 (`x-fc2-video-access-token`). Cookies, user session bearers and arbitrary headers
  are never captured. Values are never logged (`safeSummary` omits them).
* Normal downloads persist the request context (including platform auth headers) in the
  existing bounded Room context table for at most 30 minutes; Incognito keeps it in memory
  only. Both are removed on completion/cancellation/expiry and on clearing browsing data.
* Quota-limited or DRM-protected streams still fail closed.
* The new extractors parse only server-rendered / public JSON from the page itself; no
  login wall, no DRM, no MSE buffer reconstruction. Bilibili TV audio and FC2/DASH tracks
  rely on the existing native `MediaExtractor` + `MediaMuxer` remux.
## 4. Quality-review hardening pass

* **Probe fallback** — `BrowserViewModel.interceptRequest` restores the 2.3.0 network probe
  when the manifest proxy fails or returns no detected media, so no manifest is left
  undetected relative to v2.3.0.
* **Redirect stripping** — captured platform auth headers (`x-ig-app-id`, `x-csrftoken`,
  `x-guest-token`, `x-fc2-video-access-token`, ...) are part of `replayableHeaderNames`,
  so `MediaRequestRedirectPolicy` removes them on every cross-origin redirect.
* **Inline-player sites** — Xvideos, XNXX, xHamster, Redtube, SpankBang and Thumbzilla pages
  are auto-probed with the generic extractor (`matchInlinePlayerPage`), and non-remote
  `mediaDefinitions` entries are parsed generically in `UniversalPlayerConfigs`.
* **HLS selection** — the downloader ranks variants with `fallback = 0`, so a variant with
  no stated height cannot outrank a real-resolution variant; the 720 default remains a
  display label in the quality picker.

## 5. Verification

* `:app:testDebugUnitTest` — 399 tests, 0 failures/errors/skipped (includes the new
  `PlatformPageParsersTest`, `InShotMediaEnginePoliciesTest`, `MediaManifestProxyTest`,
  plus all pre-2.3.0 and 2.3.0 tests unchanged).
* `:app:ktlintCheck`, `:app:detekt`, `:app:lintDebug`, `:app:assembleDebug` and
  `:app:minifyReleaseWithR8` — all pass locally. Ktlint baseline was regenerated with
  `:app:ktlintGenerateBaseline` (line-keyed entries shift on every edit).
* Physical-device checks still required: playback on a real HLS site stays unbroken while
  the quality sheet fills in, and Instagram/X/FC2 downloads carry the harvested headers on
  live CDNs.
