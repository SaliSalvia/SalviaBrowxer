# Manual device tests — v2.5.1 (live-HLS & notification fixes)

Scope: the six live-HLS/notification items from the 2026-12-29 deep review, plus the
media-detection toggle. CI cannot cover any of these: they need a real stream, a real
notification shade and process death. Run on at least one mid-range physical device
(API 34+ for UIDT paths; repeat the scheduler cases on API < 34 for WorkManager).

Setup: a live HLS source that keeps publishing new segments (an OBS/RTMP restream, a
public live station that is actually live, or a local MockWebServer-style live playlist
on your LAN). Record the device model, Android version and WebView version with each
result.

## 1. Resume seeds progress (no zero flash)

1. Start a live recording from the media sheet.
2. Let it capture 30–60 seconds, then Pause (notification or Downloads sheet).
3. Resume from the Downloads sheet.
4. PASS: the byte counter continues from the previously captured total (no reset to
   0), the notification shows the whole capture, and the file plays end to end with the
   pre-pause part intact.

## 2. Paused notification has a working Resume action

1. While a download is running, tap Pause on the notification.
2. PASS: a dismissible "Paused · <file>" notification appears with Resume (and
   Stop & Save for live) + Cancel.
3. Tap Resume on that notification.
4. PASS: the paused notification disappears, the transfer re-arms and the foreground
   progress notification returns; tapping Resume from the shade never leaves a stale
   paused entry.

## 3. Stop & Save survives process death

1. Start a live recording, let it capture ~30 seconds.
2. Tap Stop & Save and immediately kill the process (`adb shell am kill` or swipe from
   Recents) — the race window is between the tap and the publish.
3. Relaunch the app.
4. PASS: recovery finalizes the capture from the persisted session; the download ends
   COMPLETED with a playable file containing the captured part. FAIL: it re-records
   from the live edge or shows a stuck DOWNLOADING row.

## 4. Live notification shows Stop & Save from the first frame

1. Pause a live capture, then Resume it.
2. PASS: the immediately re-armed notification already shows Stop & Save (the live
   flag now travels through job extras), without waiting for the first progress
   refresh.

## 5. Segment counts stay monotonic with audio+video streams

1. Record a live stream that has a separate audio rendition.
2. Watch the byte/progress reporting while both tracks ingest.
3. PASS: byte totals only grow, reporting never visibly jumps backwards, and the final
   file has both tracks in sync (playback check: no drift after 2+ minutes).

## 6. AES-128 / discontinuity / ENDLIST sanity (regression)

1. Record a live stream that uses AES-128 keys; stop and save.
2. Record one with a mid-stream discontinuity; stop and save.
3. Record one the broadcaster ends (ENDLIST appears).
4. PASS: all three produce playable output; the ENDLIST case completes by itself.

## 7. Media-detection toggle

1. Settings → turn "Media detection" off.
2. Visit a page with obvious media; open the media sheet and press the deep rescan.
3. PASS: toast "Media detection is turned off", nothing is probed (verify via
   DevTools → Network: no candidate probes).
4. Turn it on, open an incognito tab, visit the same page.
5. PASS: no sniffing, no media cards in incognito regardless of the setting.

Result log: append one line per case to this file's table in the release notes of
v2.5.1 (`device · android · webview · PASS/FAIL · notes`). "CI green is not a
substitute for device testing." — PROGRESS.md
