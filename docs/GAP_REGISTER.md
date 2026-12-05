# SalviaBrowxer — ثبت شکاف‌ها (Gap Register)

**تاریخ:** 2026-12-05 · **شاخه:** `freebuff/233c4ed19949c890847b0fdb` (برگرفته از `main`) · **مبنای audit:** repo zip `SalviaBrowxer-main` + کارهای انجام‌شده در این شاخه (omnibox memoize + per-site settings)

**متد:** کد واقعی (`grep`/`find`/`gradle`) بر README/ادعاها ترجیح داده شد. هر ردیف شاهد دارد. شاهد CI = Run ID؛ شاهد محلی = دستور + خروجی.

**راهنما:** ✅ انجام و تست‌شده · 🟡 ناقص/محدود · ❌ شروع نشده · ⚠️ ادعا بدون شاهد

---

## A. وضعیت موج‌های Part 1 (W0–W11)

| Wave | وضعیت | شاهد / یادداشت |
|---|---|---|
| W0 Hygiene | 🟢 ~۸۵٪ | `gradlew`+wrapper jar کامیت؛ CI Run `47254951899`/`47256563632`/`47270684469` = success؛ detekt/ktlint baseline؛ Kover report؛ dependabot + dependency-review؛ README/metadata truthful؛ `.replit` حذف؛ `Theme.MyApplication`→`Theme.SalviaBrowxer`؛ bridge shim دوگانه (`BridgeContracts.kt` + `BridgeContractsTest` ۵ تست)؛ placeholder tests حذف → `AppResourcesTest` · ❌ LICENSE/CHANGELOG/SECURITY · ❌ اسکرین‌شات‌ها هنوز tracked (۱۳ فایل ~11MB) · ❌ ارتقای OkHttp/Compose BOM · ❌ تست Incognito→History/Bookmark |
| W1 Sessions | 🟢 ~۸۵٪ | `TabSessionEntity`/`TabSessionDao`/`BrowserRepository.saveTabSessions/loadTabSessions`؛ `restoreTabsIfNeeded()`/`persistTabSessions()`؛ lifecycle در `MainActivity`؛ `TabSessionRestoreTest` (۴)؛ migration v6→v7؛ `RecentlyClosedTabEntity`+Dao؛ `recordRecentlyClosed()`؛ `duplicateTab()`/`closeOtherTabs()`/`searchTabs()`؛ `BrowserTab.isPinned`/`tabGroupId` · ❌ thumbnail/process-death واقعی · ❌ «memory budget unchanged» اندازه‌گیری‌نشده |
| W2 Omnibox | 🟡 ~۶۰٪ | dropdown + memoize (derivedStateOf روی `omniboxCandidates` + `tab.isIncognito`، کلید روی urlInput نه)؛ cap ۳۰۰ + distinctBy + reject ارزان در `OmniboxSuggestionProvider.score`؛ ۲ تست جدید (`OmniboxSuggestionProviderTest`) · `SearchEngineRegistry` + keyword shortcuts ✅ · voice ✅ (`RecognizerIntent`) · default browser ✅ · long-press menu ✅ · **QR ❌، safe-URL/IDN ❌، widget/QS ❌، Compose UI test ❌** |
| W3 Privacy/blocking | 🟡 ~۴۵٪ | `FilterListEngine` (ABP subset: `||` `@@` `^` `*` `$third-party` `$domain=` `$script\|image\|…` `##` cosmetic + exception) ✅ · cookie-banner ✅ · GPC (`Sec-GPC: 1`) + DNT ✅ · tracking-param stripping ✅ · **per-site settings ✅** (JS/cookies/AdBlock/desktop/zoom، store `per_site_settings_v1`، `PerSiteSettingsTest` ۸ تست) · **فهرست همراه/به‌روزرسانی WorkManager با ETag ❌** (فقط `DownloadWorker` هست) · DoH ❌ · Fire-button/clear-on-exit ❌ · بنچمارک p95<1ms ❌ |
| W4 Security/WebView | 🟠 ~۴۰٪ | SSL warning + Safe Browsing hit handler ✅ · BridgeGuard ✅ · Incognito hardening (`FLAG_SECURE`/Recents) ✅ · `CrashLogStore` محلی (در `SalviaApplication`) ✅ · `THREAT_MODEL.md` ✅ · **`WebViewVersionGate.kt` نوشته شده ولی هیچ فراخوانی ندارد (کد مرده)** · `addWebMessageListener` ❌ · certificate viewer/mixed-content warning ❌ · `ApplicationExitInfo`/LeakCanary ❌ |
| W5 Library/creds | 🟡 ~۵۵٪ | پوشهٔ نشانک ✅ · import/export Netscape HTML + JSON ✅ · گروه‌بندی/جست‌وجوی تاریخچه ✅ · `BrowserDatabaseMigrationTest` (MigrationTestHelper) ✅ · حذف بازه‌ای تاریخچه ❌ · reading list/`saveWebArchive` ❌ · downloads UI کامل ❌ · autofill/passkeys ❌ |
| W6 Media/download | 🟡 ~۵۵٪ | HLS AES-128 + `EXT-X-MAP` + `BYTERANGE` (`ManifestSegmentPlanner`) ✅ · DASH جزئی · MediaMuxer ✅ · دانلود ۴-بخشی Range + pause/resume/cancel ✅ · resume سطح segment ❌ · اعتبارسنجی MediaExtractor ❌ · Media3/PiP/vault ❌ · تست fake-server/دستگاه ❌ · اعداد بنچمارک منتشرشده ❌ |
| W7 Extensions | 🟠 ~۳۰٪ | پارسر متادیتای userscript ✅ · ۶ افزونهٔ داخلی + custom JS/CSS ✅ · permission UI، به‌روزرسانی، index امضاشده ❌ |
| W8 Backup/sync | 🔴 ~۱۰٪ | فقط skeleton `BackupManager` · رمزنگاری/ADR/sync ❌ |
| W9 Side features | 🟠 ~۲۵٪ | Jalali ✅ · text zoom ✅ (حالا per-site هم) · screenshot/MHTML/PDF/TTS ❌ · force-dark ❌ · named profiles ❌ · onboarding/update check/per-app language/translate ❌ |
| W10 Perf/quality | 🔴 ~۰٪ | Baseline Profile، Macrobenchmark، ماتریس امولاتور، آستانهٔ Kover، SBOM/attestation، screenshot test — هیچ‌کدام |
| W11 Modularization | 🟠 ~۱۵٪ | `AppContainer` ✅ · تفکیک god-class، انتقال `AppStrings` به resources، ماژول‌بندی، ADR گکوویو ❌ |

---

## B. ادعاهای README / metadata.json در برابر کد

| ادعا | واقعیت کد |
|---|---|
| «افزونه‌های فایرفاکس / WebExtensions» | پیاده‌سازی = userscripts؛ README صادق‌تر شد (W0) ✅ اصلاح |
| «سپر EasyList» | فقط سینتکس ABP؛ فهرست همراه/به‌روزرسانی نیست — محدود شد ✅ اصلاح |
| «موتور = Android System WebView» | صحیح ✅ |
| «موتور Chromium fork / GeckoView» | خارج از scope (ADR) ✅ |
| «پشتیبانی از `getCurrentWebViewPackage`» | `WebViewVersionGate.kt` موجود ولی **فراخوانی نمی‌شود** → ⚠️ claimed-without-wiring |

---

## C. تأیید مجدد فهرست شکاف‌های §3 (Part 2)

| # | شکاف | وضعیت | شاهد |
|---|---|---|---|
| 1 | Service Worker traffic | ❌ | `grep ServiceWorker` در `app/src/main` = ۰ نتیجه |
| 2 | blob:/data: downloads غیر-رسانه‌ای | 🟡 | `WebViewContainer.kt:998-999` فقط `about:`/`blob:`/`data:` را در `shouldInterceptRequest` رد می‌کند؛ `DownloadListener`→`downloadGenericUrl` فقط http(s) تأییدشده را می‌پذیرد + toast |
| 3 | onJsBeforeUnload | ❌ | grep = ۰ |
| 4 | Web Share shim | ❌ | grep = ۰ |
| 5 | clipboard permission UX | ❌ | فقط `LocalClipboardManager` در DevToolsSheet (کپی منبع) |
| 6 | inline PDF viewer | ❌ | `PdfRenderer`/`androidx.pdf` = ۰ |
| 7 | PWA install/standalone | ❌ | `beforeinstallprompt`/manifest handling = ۰ |
| 8 | MediaSession/background web audio | ❌ | grep = ۰ |
| 9 | ي/ك→ی/ک، ZWNJ، ارقام فارسی در omnibox/search/history/find | ❌ | فقط `JalaliDate` ارقام فارسی دارد؛ هیچ normalize در omnibox |
| 10 | bidi sanitization عنوان/نام فایل | ❌ | هیچ isolate/bidi handling |
| 11 | IME no-personalized-learning در Incognito | ❌ | grep = ۰ |
| 12 | JankStats/tracing | ❌ | grep = ۰ |
| 13 | Compose stability (@Immutable) | ❌ | grep = ۰ |
| 14 | WebView pre-warm/start-up/prefetch | ❌ | grep = ۰ |
| 15 | isShrinkResources | ❌ | `build.gradle.kts` فقط `isMinifyEnabled=true`؛ `isShrinkResources` نیست |
| 16 | Room indices (به‌جز expiresAt) | ❌ | فقط `@Index(value=["expiresAt"])` در `Entities.kt:82` |
| 17 | Paging برای لیست‌های بزرگ | ❌ | grep = ۰ |
| 18 | NetworkCallback در دانلود | ❌ | grep = ۰ |
| 19 | OEM background-kill guidance | ❌ | grep = ۰ |
| 20 | crash-loop breaker / safe mode | ❌ | grep = ۰ |
| 21 | DB-corruption recovery | 🟡 | `fallbackToDestructiveMigrationFrom(1)` + `fallbackToDestructiveMigrationOnDowngrade()` در `BrowserDatabase.kt:137-138` (فقط v1 / downgrade؛ پرامپت می‌گوید هیچ destructive migration) |
| 22 | WindowSizeClass / adaptive layouts | ❌ | grep = ۰ |
| 23 | hardware-keyboard shortcuts | ❌ | grep = ۰ |
| 24 | drag & drop | ❌ | grep = ۰ |
| 25 | predictive-back opt-in | ❌ | grep = ۰ |
| 26 | localeConfig | ❌ | grep = ۰ |
| 27 | toolbar auto-hide on scroll | ❌ | grep = ۰ |
| 28 | address-bar position setting | ❌ | grep = ۰ |
| 29 | tab-swipe gesture | ❌ | grep = ۰ |

---

## D. اعداد و سنجه‌ها (۲۰۲۶-۱۲-۰۵)

| سنجه | مقدار | شاهد |
|---|---|---|
| تست‌های JVM/Robolectric | ۲۷۸ pass / ۰ fail | `:app:testDebugUnitTest` (BUILD SUCCESSFUL) |
| تست‌های instrumentation | ۰ فایل | `find app/src/androidTest -type f` = 0 |
| تست‌های Compose UI | ۰ | `createComposeRule`/`createAndroidComposeRule` = ۰ |
| فایل‌های تست (Kotlin) | ۴۱ | `find app/src/test -name *.kt` |
| ktlint / detekt | baseline mode، سبز | `:app:detekt :app:ktlintCheck` BUILD SUCCESSFUL |
| lint (severity Error) | ۰ | `:app:lintDebug` |
| APK debug | 22,152,776 B (≈21.1 MB) | `app/build/outputs/apk/debug/app-debug.apk` |
| APK release | **تأییدنشده** | `:app:assembleRelease` fail: `my-upload-key.jks` وجود ندارد (secret CI) |
| DEX (debug، مجموع classes*.dex) | ≈64.4 MB uncompressed (۱۰ فایل dex) | `unzip -l app-debug.apk` |
| Room schema version | 8 (schema 6/7/8 کامیت) | `BrowserDatabase.kt:26` |
| Room indices | ۱ (`expiresAt`) | `Entities.kt:82` |
| فایل‌های Kotlin (main) | ۸۴ فایل / ۲۵,۵۹۳ LOC | `find … -name *.kt` |
| Kover | report تولید شد، بدون threshold | `:app:koverXmlReportDebug` BUILD SUCCESSFUL |
| CI runs (wave-0) | ۳ run = success | Run IDs بالا |
| Gradle/JDK/SDK | Gradle 9.3.1 · JDK 21.0.13 · minSdk 24 · target 36 | `./gradlew --version` |
| WebKit / OkHttp / Compose | androidx.webkit 1.18.0 · OkHttp 4.10.0 · Compose BOM 2024.09.00 | `build.gradle.kts` |

---

## E. نمرهٔ parity (برآورد auditor، نه lab)

مبنا: audit اولیهٔ repo zip (Dec 2026). ستون «پس از کار ما» = برآورد من با توجه به کار انجام‌شده؛ **نه اندازه‌گیری‌شده**.

| ردیف | قبل | پس از کار ما | دلیل تغییر |
|---|---|---|---|
| engine/page compat | 75 | 75 | بدون تغییر |
| tabs/sessions | 45 | 60 | persist/restore + recently closed + pinned |
| omnibox/navigation | 40 | 52 | dropdown + memoize + voice + default browser |
| library | 50 | 58 | bookmark folders + import/export + history search |
| media detect/download | 70 | 72 | HLS AES-128/EXT-X-MAP/BYTERANGE |
| privacy/blocking | 45 | 55 | per-site + GPC + cookie-banner + tracking-param |
| security/trust | 65 | 68 | CrashLogStore + THREAT_MODEL + BridgeGuard |
| extensions | 30 | 32 | بدون تغییر ماهوی |
| settings/personalization | 35 | 45 | per-site settings + text zoom + Jalali |
| credentials/sync | 5 | 5 | بدون تغییر |
| engineering quality | 50 | 55 | wrapper/CI/Kover/ktlint/detekt/migrations |
| UX polish/a11y/i18n | 60 | 62 | RTL موجود، بدون Compose UI test |
| **کل** | ≈50 | ≈55 | برآورد auditor |

---

## F. ریسک‌ها و سوراخ‌های شناخته‌شده

1. **`WebViewVersionGate` کد مرده** — نوشته شده ولی فراخوانی نمی‌شود؛ W4 از نظر رفتاری ناقص.
2. **`fallbackToDestructiveMigrationFrom(1)`** — فقط برای v1/downgrade؛ با قرارداد «هیچ destructive migration» تعارض نسبی دارد (باید ADR یا حذف).
3. **صفر تست instrumentation و صفر Compose UI test** — DoD Part 1 (unit/Robolectric/Compose) رعایت نشده.
4. **هیچ چیز روی دستگاه تأیید نشده** — همهٔ شاهدها CI/JVM.
5. **release build محلی مسدود** — keystore `my-upload-key.jks` secret CI؛ بدون آن اندازهٔ release و R8 smoke test محلی ممکن نیست.
6. **`isShrinkResources` غیرفعال** — APK debug 21.1MB (≤45MB بودجه OK) ولی release می‌تواند کوچک‌تر شود.
7. **کار اخیر (omnibox + per-site) run CI تأییدشده ندارد** — آخرین run موفق = wave-0.
8. **PROGRESS.md Wave 2/3 ردیف‌ها با کار اخیر بروز نشده** — باید همگام شود (در X0 انجام شد).

---

## G. فایل‌های کلیدی auditشده

- `app/src/main/java/com/salisalvia/salviabrowxer/ui/components/WebViewContainer.kt` (۱۳۶۵ LOC)
- `app/src/main/java/com/salisalvia/salviabrowxer/ui/BrowserViewModel.kt` (۱.۵k LOC)
- `app/src/main/java/com/salisalvia/salviabrowxer/engine/PerSiteSettings.kt` (NEW)
- `app/src/main/java/com/salisalvia/salviabrowxer/engine/FilterListEngine.kt`
- `app/src/main/java/com/salisalvia/salviabrowxer/engine/WebViewVersionGate.kt` (dead code)
- `app/src/main/java/com/salisalvia/salviabrowxer/data/local/BrowserDatabase.kt`
- `app/build.gradle.kts`
- `README.md`, `metadata.json`, `PROGRESS.md`
- `.github/workflows/build-apk.yml`, `dependency-review.yml`, `.github/dependabot.yml`

---

**پایان ثبت شکاف‌ها.** هر مورد ❌/⚠️ باید یا در wave مربوطه بسته شود یا در `docs/COMPLETENESS.md` به‌عنوان gate باز ثبت شود.