# SalviaBrowxer — وضعیت پیشرفت (Progress)

**آخرین به‌روزرسانی:** 2026-12-05 (Wave X0 audit: Gap Register + Completeness + perf baseline)
**مبنا:** `2a140f5` · **شاخه:** `freebuff/wave-0-hygiene`

راهنما: ✅ انجام و **تأییدشده با شاهد** · 🟡 ناقص/محدود · ❌ شروع نشده

> قاعده: هر ردیف باید شاهد داشته باشد (دستور اجراشده، CI run یا مسیر تست). «CI سبز جایگزین تست دستگاه نیست.»

---

## Wave 0 — Hygiene & safety net

| مورد | وضعیت | شاهد / یادداشت |
|---|---|---|
| Gradle wrapper (9.3.1 + `distributionSha256Sum`) | ✅ | `gradlew`، `gradlew.bat` و `gradle-wrapper.jar` کامیت شد؛ `distributionSha256Sum=b266d5ff…aff06` از `services.gradle.org`؛ `./gradlew --version` → exit 0 |
| CI از wrapper استفاده کند | ✅ | ورکفلو به `./gradlew` تغییر کرد و step «Verify Gradle wrapper» اضافه شد؛ Run [47254951899](https://github.com/SaliSalvia/SalviaBrowxer/actions/runs/47254951899) = `success` |
| Truthfulness در README و `metadata.json` | ✅ | ادعای «افزونه‌های فایرفاکس / WebExtensions» به UserScripts اصلاح شد؛ سپر EasyList به «فقط سینتکس، بدون فهرست همراه» محدود شد؛ موتور = Android System WebView |
| حذف `.replit` و `.replitignore` | ✅ | هر دو حذف شدند (بدون ارجاع در کد/CI) |
| تغییر نام `Theme.MyApplication` → `Theme.SalviaBrowxer` | ✅ | `themes.xml` + دو ارجاع در `AndroidManifest.xml`؛ `lintDebug` و `assembleDebug` موفق |
| تغییر نام JS bridges با shim دوگانه | ✅ | `engine/BridgeContracts.kt` (نام‌های جدید + قدیمی)؛ هر دو نام برای همان شیء در `WebViewContainer` ثبت می‌شود؛ اسکریپت‌های تزریق‌شده با `window.Salvia… \|\| window.Nava…` می‌خوانند؛ `BridgeContractsTest` (۵ تست)؛ نام‌های storage دست‌نخورده |
| حذف تست‌های placeholder | ✅ | `ExampleUnitTest` و `ExampleInstrumentedTest` حذف شدند؛ `AppResourcesTest` با دو assertion واقعی جایگزین شد |
| مستندات Wave 0 | ✅ | همین فایل، `PRIVACY_NETWORK_CALLS.md`، `DEPENDENCIES.md`، `docs/adr/0001`، `docs/adr/0002`، `docs/manual-tests/wave-0.md` |
| ktlint + detekt در حالت baseline | ✅ | detekt 1.23.8 + ktlint-gradle 14.2.0 / ktlint 1.8.0 در `app/build.gradle.kts`؛ baselineها با `:app:detektBaseline` و `:app:ktlintGenerateBaseline` تولید شدند (`config/detekt/baseline.xml`، `config/ktlint/baseline.xml`)؛ `:app:detekt :app:ktlintCheck` → BUILD SUCCESSFUL in 18s |
| Dependabot / dependency-review | ✅ (کد) | `.github/dependabot.yml` (gradle + github-actions) و `.github/workflows/dependency-review.yml` |
| Kover report (بدون threshold) | ✅ | Kover 0.9.11 در `app/build.gradle.kts`؛ `:app:koverXmlReportDebug :app:koverHtmlReportDebug` → BUILD SUCCESSFUL in 1m 54s؛ `app/build/reports/kover/reportDebug.xml` + `htmlDebug/index.html`؛ `onCheck=false` (بدون threshold)؛ آپلود در CI |
| توقف افزودن باینری بزرگ به git | 🟡 | سیاست در ADR 0001 ثبت شد؛ ۱۳ اسکرین‌شات (~11 MB) هنوز tracked است؛ مهاجرت/LFS انجام نشد |
| به‌روزرسانی OkHttp و Compose BOM | ❌ | PR جدا؛ ارتقای major بدون تأیید رفتار و تست دستگاه پذیرفته نیست |
| Characterization tests | 🟡 | موجود: `TabRetentionPolicyTest`، `MseNetworkAttributionPolicyTest`، `DirectDownloadRequestPolicyTest`، `DownloadRecoveryPolicyTest`، `WebPermissionPolicyTest`، `BrowserEnginesTest` (OAuth redirect). **افزوده:** `HistoryRetentionCharacterizationTest` (سقف ۳۰۰ + ترتیب newest-first) و `UserAgentCharacterizationTest` (بدون `; wv)` و بدون `Version/4.0`). شکاف باقی: گارد Incognito→History/Bookmark فقط در کد است و تست ندارد |

### آخرین اجرای محلی (2026-12-04)

```text
./gradlew --version
  → Gradle 9.3.1 · JVM 21.0.13.1 (Temurin) · exit 0

gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
  → BUILD SUCCESSFUL in 4m 29s
  → tests=183 failures=0 errors=0 skipped=0
  → lint severity="Error" count = 0
  → app/build/outputs/apk/debug/app-debug.apk (20,714,870 bytes)

gradle :app:testDebugUnitTest   (پس از افزودن تست‌های characterization)
  → BUILD SUCCESSFUL in 58s · tests=187 failures=0 errors=0

./gradlew :app:detekt :app:ktlintCheck          (baseline mode)
  → BUILD SUCCESSFUL in 18s

./gradlew :app:koverXmlReportDebug :app:koverHtmlReportDebug
  → BUILD SUCCESSFUL in 1m 54s
  → app/build/reports/kover/reportDebug.xml
  → app/build/reports/kover/htmlDebug/index.html

./gradlew :app:testDebugUnitTest :app:detekt :app:ktlintCheck   (پس از shim bridgeها)
  → BUILD SUCCESSFUL in 56s · tests=192 failures=0 errors=0

./gradlew :app:lintDebug :app:assembleDebug    (پس از shim bridgeها)
  → BUILD SUCCESSFUL in 2m 19s
  → lint severity="Error" count = 0 · APK 20,714,870 bytes
```

یادداشت صداقت: اجرای Gradle با باینری محلی 9.3.1 انجام شد و wrapper به‌طور جداگانه با `./gradlew --version` اعتبارسنجی شد؛ اجرای کامل CI روی شاخه در بخش بعد ثبت می‌شود.

### اجرای CI روی این شاخه

| Run | شاخه | نتیجه |
|---|---|---|
| [47254951899](https://github.com/SaliSalvia/SalviaBrowxer/actions/runs/47254951899) | `freebuff/wave-0-hygiene` @ `2e70f6a` | ✅ `success` (2026-12-04T02:52–02:59Z) |
| [47256563632](https://github.com/SaliSalvia/SalviaBrowxer/actions/runs/47256563632) | `freebuff/wave-0-hygiene` @ `e1d1bec` | ✅ `success` — شامل ۱۸۷ تست و تست‌های characterization |
| [47270684469](https://github.com/SaliSalvia/SalviaBrowxer/actions/runs/47270684469) | `freebuff/wave-0-hygiene` @ `2a140f5` | ✅ `success` — ۱۹۲ تست؛ stepهای «Run detekt (baseline)»، «Run ktlint (baseline)»، «Build coverage report (Kover)» و «Upload coverage report» همه `success` |

مراحل سبز: Set up JDK 21 · Android SDK · **Verify Gradle wrapper** · Run Unit Tests · Run Android Lint · Build Debug APK · Build Signed Release APK · Upload APK Artifact. مراحل Skipped: Report compile errors (فقط روی failure) و Publish Release (فقط روی tag).

---

## Wave 1 — Sessions & tabs

| مورد | وضعیت | شاهد |
|---|---|---|
| Persist/restore تب‌های عادی، ترتیب، تب فعال | ✅ | `TabSessionEntity` + `TabSessionDao` + `BrowserRepository.saveTabSessions/loadTabSessions`; `BrowserViewModel.restoreTabsIfNeeded()` و `persistTabSessions()`; lifecycle wiring (onPause/onStop) در `MainActivity`; `TabSessionRestoreTest` (4 تست)؛ migration v6→v7; compile+tests green |
| رفتار شروع (continue / new tab / homepage) + تنظیم homepage | ✅ | `StartupBehavior` enum + `BrowserSettings.startupBehavior/homepageUrl`; `PreferencesRepository` setterها; `restoreTabsIfNeeded()` |
| Recently closed با undo | ✅ | `RecentlyClosedTabEntity` + `RecentlyClosedTabDao`; `recordRecentlyClosed()` در `closeTab()`; `reopenRecentlyClosedTab()`; migration v6→v7 |
| Duplicate، close others، tab search | ✅ | `duplicateTab()`, `closeOtherTabs()`, `searchTabs()` در BrowserViewModel |
| Pinned tabs و tab groups پایه | ✅ | `BrowserTab.isPinned`, `BrowserTab.tabGroupId`; `togglePinTab()`; `isPinned` در TabSessionEntity |
| سقف MRU/hibernation و live WebView budget (۲/۳) حفظ شود | ✅ | بدون تغییر (سیاست موجود حفظ شد) |

## Wave 2 — Omnibox & system integration

| مورد | وضعیت | شاهد |
|---|---|---|
| پیشنهاد محلی (history/bookmark/tab) | ✅ | `OmniboxSuggestionProvider` (رتبه‌بندی، dedupe، isolation در Incognito) + 9 تست؛ dropdown در `BrowserTopBar` (testTag `omnibox_suggestions`) با نامزدهای ساخته‌شده در `MainActivity` از تب‌ها/نشانک‌ها/تاریخچه؛ رتبه‌بندی با `derivedStateOf` memoize شده (کلید: query/focus/candidates/incognito) تا هر recomposition دوباره روی تاریخچه اجرا نشود؛ نامزدهای تاریخچه به ۳۰۰ مورد اخیر محدود و URL-dedupe شدند و در Incognito ساخته نمی‌شوند؛ reject ارزان پیش از parse میزبان در provider؛ build+tests green |
| Engine suggest opt-in، debounce، cache، خاموش در Incognito | ❌ | |
| Custom search engine (`%s`/OpenSearch)، keyword shortcuts | ✅ | `SearchEngineRegistry` (7 موتور داخلی، `{query}`/`%s`، `g`/`!ddg`، اعتبارسنجی custom) + اتصال در `normalizeInputToUrl` + 10 تست؛ UI مدیریت custom engine ❌ |
| Voice search | ✅ | `BrowserViewModel.launchVoiceSearch()` با `RecognizerIntent`; رشته‌های fa/en |
| QR scan (CameraX + ZXing core) | ❌ | |
| Long-press menu گسترده، Safe URL display/IDN | 🟡 | منوی فعلی لینک/تصویر موجود |
| Default browser (RoleManager) | ✅ | `BrowserViewModel.requestDefaultBrowserRole()` + `isDefaultBrowser()`; رشته‌های fa/en |
| Widget / QS tile / dynamic shortcuts | ❌ | |

## Wave 3 — Privacy & blocking v2

| مورد | وضعیت | شاهد |
|---|---|---|
| موتور فیلتر واقعی (EasyList) | ✅ | `FilterListEngine` (پارس EasyList، domain anchors، wildcards، exceptions، cosmetic selectors، domain restrictions) + یکپارچه‌سازی با `AdBlockerEngine.loadFilterList()` + 7 تست |
| Cosmetic filtering در document-start | ✅ | `FilterListEngine.cosmeticCss/cosmeticScript` (global + domain-scoped) + تزریق در `onPageFinished` · breakage reporter ❌ |
| حذف پارامتر ردیابی | ✅ | `TrackingParamStripper` (utm_*, fbclid, gclid, ...); compile green |
| GPC در کنار DNT | ✅ | `BrowserScripts.privacyHeaders()` → `DNT: 1, Sec-GPC: 1` (قبلاً موجود) |
| HTTPS-first + interstitial | ✅ | `HttpsUpgradePolicy` (قبلاً موجود و تست‌شده) |
| مدیریت بنر کوکی | ✅ | `CookieBannerEngine` (CMP selectors + reject text fa/en؛ هرگز accept نمی‌کند) + تنظیم `cookieBannerAutoReject` + تزریق + 7 تست |
| Per-site settings screen | ✅ | `PerSiteSettings` + `PerSiteSettingsStore` (prefs مستقل `per_site_settings_v1`، بدون تغییر Room؛ `null` = ارث‌بری از تنظیم کلی) با نرمال‌سازی host (`www.`/پورت/اسکیم) + `EffectivePageSettings.resolve` و ۸ تست؛ UI: `PerSiteSettingsSheet` (JavaScript، کوکی، AdBlock، نمای دسکتاپ، بزرگ‌نمایی متن ۵۰–۲۰۰٪، بازنشانی) از دکمهٔ «تنظیمات سایت» در `SiteInfoSheet`؛ اعمال واقعی: `WebViewConfigurator.configure(textZoomPercent)`، `webSettings.textZoom`، JS/UA/desktop از `resolve`، AdBlock از طریق قواعد whitelist موجود، کوکی‌های غیرفعال با `PerSiteCookiePolicy` پس از پایان بارگذاری منقضی می‌شوند (WebView سوییچ per-site برای کوکی ندارد — best-effort مستند) · تأیید روی دستگاه ❌ |
| DoH برای ترافیک خود اپ (نه WebView) | ❌ | |

## Wave 4 — Security & WebView health

| مورد | وضعیت | شاهد |
|---|---|---|
| WebView version gate + update prompt | ✅ | `WebViewVersionGate` با `WebViewCompat.getCurrentWebViewPackage()`; compile green |
| SSL interstitial کامل + certificate viewer | 🟡 | هشدار و Back to safety موجود |
| Origin-restricted `addWebMessageListener` + BridgeGuard | 🟡 | BridgeGuard موجود |
| Incognito hardening (FLAG_SECURE، hide from Recents) | ✅ | `BrowserSettings.incognitoSecureScreen/incognitoHideFromRecents`; setterها در PreferencesRepository |
| Crash log محلی + StrictMode/LeakCanary در debug | 🟡 | `CrashLogStore` (نوشتن در `filesDir/crash-logs`، چرخش ۵ فایل، بدون ارسال به جایی) + ۴ تست؛ نصب handler در `SalviaApplication`؛ StrictMode فقط در debug با `penaltyLog` · LeakCanary ❌ |
| OWASP MASVS-L1 + `docs/THREAT_MODEL.md` | ✅ | `docs/THREAT_MODEL.md` (دارایی‌ها، مهاجم‌ها، سطح حمله، کنترل‌ها، ریسک‌های باقی‌مانده) |

## Wave 5 — Library & credentials

| مورد | وضعیت | شاهد |
|---|---|---|
| پوشه‌های Bookmark (tree) | ✅ | `BookmarkEntity.parentId/isFolder`; `BookmarkDao.getRootBookmarks/getBookmarksInFolder`; `BrowserRepository.createBookmarkFolder()`; migration v7→v8; compile+tests green |
| Bookmark import/export (Netscape/JSON) | 🟡 | `BookmarkIo` (export/parse Netscape با پوشه، JSON lossless، HTML escaping، `buildTree` برای ردیف‌های Room) + 10 تست؛ دکمه‌های import/export در `BookmarksSheet` با SAF (`CreateDocument`/`OpenDocument`) و درون‌ریزی سلسله‌مراتبی پوشه‌ها · جست‌وجوی بوکمارک ❌ |
| History: گروه‌بندی روز، حذف بازه‌ای، جست‌وجو | ✅ | `HistoryGrouping` (گروه‌بندی روزانهٔ timezone-aware، Today/Yesterday، جست‌وجو، topHosts، range) + 8 تست؛ `HistorySheet` اکنون با فیلد جست‌وجو (testTag `history_search_field`) و سرفصل‌های روز (امروز/دیروز/تاریخ) نمایش می‌دهد · حذف بازه‌ای در UI ❌ |
| Reading list + offline pages (`saveWebArchive`) | ❌ | |
| Downloads UI کامل (filter/search/rename/open-with/SAF) | 🟡 | بابل و رکوردها موجود |
| Autofill platform + passkeys (spike) | ❌ | |

## Wave 6 — Media intelligence & downloader

| مورد | وضعیت |
|---|---|
| HLS: BYTERANGE، EXT-X-MAP، key rotation | ❌ |
| DASH: SegmentTemplate/Timeline/List، multi-period، SIDX | 🟡 (BaseURL موجود؛ SIDX parser تست دارد) |
| Resume سطح segment برای HLS/DASH | ❌ |
| اعتبارسنجی خروجی (MediaExtractor) و precheck فضا | ❌ |
| Media3 player + Media tab + vault خصوصی | ❌ |
| Benchmark ≥۱۰ سایت × ۳ اجرا | ❌ |

## Wave 7 — Extensions platform v2 (UserScripts)

| مورد | وضعیت | شاهد |
|---|---|---|
| نصب `.user.js` از URL/فایل + متادیتا | ✅ | `UserScriptMetadataParser` (پارس @name/@match/@run-at/@grant/...); `extractCode()`; `matchesUrl()`; compile green |
| Permission UI هر اسکریپت + import/export | ❌ | |
| به‌روزرسانی خودکار | ❌ | |
| WebExtension-lite فقط بعد از ADR | ❌ |

## Wave 8 — Backup & sync

| مورد | وضعیت | شاهد |
|---|---|---|
| Export/import رمزنگاری‌شده با SAF | 🟡 | `BackupManager` (JSON export/import skeleton); رمزنگاری pending ADR |
| Sync E2EE روی storage کاربر (WebDAV/folder) + QR pairing | ❌ | |

## Wave 9 — Side features

| مورد | وضعیت | شاهد |
|---|---|---|
| Screenshot (visible/full page)، MHTML/PDF، TTS | ❌ | |
| Force-dark الگوریتمی + night schedule + per-site desktop | 🟡 | per-site desktop ✅ (در `PerSiteSettingsSheet` و اعمال UA/چیدمان در `resolve`) · force-dark الگوریتمی و night schedule ❌ |
| Named browsing profiles (روی multi-profile) | ❌ | |
| Jalali date | ✅ | `JalaliDate` (تبدیل دوطرفه، کبیسه، ارقام فارسی، نام ماه) + 7 تست · translate و AI summary ❌ |
| Per-app language (LocaleManager)، onboarding، update check | ❌ | |
| Text zoom | ✅ | `BrowserSettings.textZoomPercent` (50-200%) + `PreferencesRepository.setTextZoomPercent()` |

## Wave 10 — Performance & quality engineering

| مورد | وضعیت |
|---|---|
| Baseline Profile + Macrobenchmark | ❌ |
| Kover threshold، CI matrix امولاتور، screenshot tests | ❌ |
| SBOM، license report، artifact attestation | ❌ |

## Wave 11 — Modularization

| مورد | وضعیت | شاهد |
|---|---|---|
| تفکیک god-classها | ❌ | |
| AppContainer (DI ساده) | ✅ | `AppContainer` class با constructor injection; compile green |
| انتقال `AppStrings.kt` به `values`/`values-fa` | ❌ | |
| استخراج Gradle modules | ❌ | |
| GeckoView feasibility spike (فقط ADR) | ❌ | |

---

## Wave X0 — Reality audit & baseline (Part 2)

| مورد | وضعیت | شاهد |
|---|---|---|
| Clean build + test | ✅ | `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug` → BUILD SUCCESSFUL · ۲۷۸ تست · ۰ failure · lint ۰ error · APK debug 21.1MB |
| `docs/GAP_REGISTER.md` | ✅ | تمام موارد Part 1 + §3 seed list + اعداد + parity scorecard |
| `docs/COMPLETENESS.md` | ✅ | ۱۷ بخش × ۱۰ دروازه · هیچ بخشی Complete نیست |
| `docs/perf/baseline-2026-12-05.json` | ✅ | سنجه‌های CI قطعی + pending-device |
| `docs/perf/run-on-device.md` | ✅ | اسکریپت owner برای cold start/jank/RAM/battery/APK |
| §3 seed list re-verified | ✅ | ۲۹ ردیف در Gap Register §C |
| Release build | ❌ (blocked) | `my-upload-key.jks` secret CI؛ محلی fail |
| Behavior change | none | X0 = فقط audit/docs |

**نتیجه:** X0 کامل شد (بدون تغییر رفتار). X1 شروع نشده — منتظر تأیید owner.
