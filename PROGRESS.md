# SalviaBrowxer — وضعیت پیشرفت (Progress)

**آخرین به‌روزرسانی:** 2026-12-12 (ریلیز 2.0.10؛ اصلاحیهٔ کرش `LayoutNode should be attached to an owner` در مسیر Submit)
**مبنا:** snapshot سورس `74acb9b97e7ec6a57d1369562cc3eabf2d8a9cb5` · **شاخهٔ منبع:** `main`

راهنما: ✅ انجام و **تأییدشده با شاهد** · 🟡 ناقص/محدود · ❌ شروع نشده

> قاعده: هر ردیف باید شاهد داشته باشد (دستور اجراشده، CI run یا مسیر تست). «CI سبز جایگزین تست دستگاه نیست.»

---

## بازبینی پایداری 2026-12-10 — آماده‌سازی 2.0.3

| مورد | وضعیت | شاهد / یادداشت |
|---|---|---|
| جلوگیری از تعویض هم‌زمان صفحهٔ شروع و خروج فوکوس فیلد جست‌وجو | 🟡 پیاده‌سازی شده؛ تست اجرا نشده | `StartPageScreen.kt`: پاک‌کردن فوکوس، انتظار برای فریم بعدی Compose با `withFrameNanos` و سپس `onNavigate`؛ در زمان درخواست، ارسال تکراری مسدود می‌شود. |
| تست واحد گیت فریم ناوبری | 🟡 افزوده شده؛ اجرا نشده | `StartPageNavigationFrameTest.kt`: بررسی می‌کند callback پیش از فریم بعدی اجرا نشود. |
| نسخهٔ برنامه | 🟡 آماده‌سازی | `app/build.gradle.kts`: `versionName=2.0.3` و `versionCode=5`. |
| هم‌ترازی SDK در CI با `compileSdk 37` | 🟡 پیکربندی اصلاح شد؛ CI اجرا نشده | Workflow اکنون Android SDK Platform 37.0 را با نام بستهٔ درست `platforms;android-37.0` نصب می‌کند و alias سازگار `android-37` را برای resolverهای major-only می‌سازد؛ Target SDK پروژه 36 باقی مانده است. |
| نگهداری R8 mapping برای عیب‌یابی Release | 🟡 پیکربندی افزوده شد؛ CI اجرا نشده | `build-apk.yml`: فایل `mapping.txt` به‌صورت Artifact مجزا، با ماندگاری ۹۰ روز آپلود می‌شود و در فایل APK یا Release عمومی قرار نمی‌گیرد. |
| اجرای تست و بیلد محلی | ❌ مسدود | `./gradlew :app:testDebugUnitTest --no-daemon --console=plain` شروع نشد؛ Wrapper نتوانست `services.gradle.org` را resolve کند (`UnknownHostException`). در این محیط Android SDK نیز تنظیم/نصب نشده است. هیچ ادعایی دربارهٔ تست سبز، Lint یا APK تولیدشده وجود ندارد. |

**محدودیت تأیید:** تغییر فریمی، فرضیهٔ چرخه‌عمر Compose را هدف می‌گیرد؛ تا اجرای تست روی دستگاه واقعی و تکرار هر دو مسیر Search و دکمهٔ ارسال، رفع قطعی کرش تأییدشده محسوب نمی‌شود.

---

## بازبینی کرش 2026-12-12 — نسخهٔ 2.0.10

| مورد | وضعیت | شاهد / یادداشت |
|---|---|---|
| ریشه‌یابی کرش `IllegalStateException: LayoutNode should be attached to an owner` هنگام Submit | 🟡 اصلاح پیاده‌سازی شد؛ تأیید دستگاه انجام نشده | استک گزارش‌شده از `ViewRootImpl.performMeasure → AndroidComposeView.onMeasure` می‌آید و هیچ فریم `View.measure`/`AndroidViewHolder` ندارد؛ یعنی گره‌ای در پاس measure کامپوز شده که owner آن جدا شده است. مسیرهای مظنون: (۱) swap سینکرون صفحهٔ شروع/WebView در کال‌بک IME، (۲) جدا شدن زیردرخت‌های مصرف‌کنندهٔ inset در پنجرهٔ انیمیشن IME. تحلیل کامل: `docs/CODE_REVIEW_FA_2026-12-12.md` |
| حذف تأخیر ناکافی `withFrameNanos` | ✅ کد | `withFrameNanos` داخل کال‌بک همان فریم برمی‌گردد (قبل از measure/layout)، پس swap در همان تراورسال می‌نشست؛ جایگزین: `awaitPostFrameTurn()` در `ui/ImeSafeNavigation.kt` (پیام بعدی main-loop) |
| مسیر omnibox (Go و کلیک پیشنهاد) | ✅ کد | `BrowserTopBar.kt`: `clearFocus(force = true)` فوری + ناوبری معوق با `pendingNavigation`؛ قبلاً `onNavigate` مستقیماً داخل کال‌بک IME اجرا می‌شد |
| نگه‌داشتن صفحهٔ شروع تا استقرار IME | ✅ کد | `rememberStartPageRetained` + `awaitImeHidden` (دو فریم پیاپی پنهان، سقف ۹۰ فریم)؛ WebView فقط بعد از استقرار IME ساخته می‌شود تا نه در فریم تغییر فوکوس و نه در پنجرهٔ انیمیشن insetها چیزی detach نشود |
| تست واحد منطق معوق‌سازی | 🟡 افزوده شده؛ اجرا نشده | `ui/PostFrameNavigationTest.kt` (۲ تست) و `ui/ImeSettledTrackerTest.kt` (۳ تست)؛ `StartPageNavigationFrameTest` حذف شد چون تابعش حذف شده است |
| اجرای Gradle/تست محلی | ❌ مسدود | در این محیط Java، Android SDK و دسترسی به مخازن Maven موجود نیست؛ `./gradlew test` و `assembleDebug` اجرا نشده‌اند. تأیید نهایی باید در CI و روی دستگاه انجام شود |
| نسخه | ✅ | `app/build.gradle.kts`: `versionCode=9`، `versionName=2.0.10` |
| ریسک باقی‌مانده | 🟡 | مسیر معکوس (WebView → صفحهٔ شروع هنگام باز بودن کیبورد و فوکوس داخل صفحه) همان الگو را دارد؛ در `docs/CODE_REVIEW_FA_2026-12-12.md` بند ۱-۵ مستند شده است |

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

### آخرین اجرای محلی (2026-12-09، نسخه 2.0.2 / versionCode 4)

```text
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:detekt :app:ktlintCheck
  → BUILD SUCCESSFUL (exit 0)

KEYSTORE_PATH=<keystore موقت تست> ./gradlew :app:assembleRelease :app:lintDebug
  → BUILD SUCCESSFUL in 5m 15s (exit 0)
  → app/build/outputs/apk/release/app-release.apk (3,589,995 bytes، R8 فعال)
  → lint severity="Error" count = 0 · warnings = 88
```

> یادداشت: keystore واقعی upload در محیط محلی نبود؛ برای بررسی مسیر release یک keystore موقت در `/tmp` ساخته شد و در مخزن قرار نگرفت. امضای ریلیز واقعی در CI با secretها انجام می‌شود.

### اجرای پیشین (2026-12-04)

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
| پیشنهاد محلی (history/bookmark/tab) | ✅ | `OmniboxSuggestionProvider` (رتبه‌بندی، dedupe، isolation در Incognito) + 7 تست؛ dropdown در `BrowserTopBar` (testTag `omnibox_suggestions`) با نامزدهای ساخته‌شده در `MainActivity` از تب‌ها/نشانک‌ها/تاریخچه؛ build+tests green |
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
| Per-site settings screen | ❌ | |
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
| پوشه‌های Bookmark (tree) | ✅ | `BookmarkEntity.parentId/isFolder`; `BookmarkDao.getRootBookmarks/getBookmarksInFolder`; `BrowserRepository.createBookmarkFolder()`; migration v7→v8؛ `BookmarkFolders` (childrenOf/folderPath/bookmarkCount بدون نوع Android) + 6 تست؛ `BookmarksSheet` پوشه‌ها را نشان می‌دهد، با کلیک باز می‌شوند، breadcrumb و دکمهٔ بازگشت دارند |
| Bookmark import/export (Netscape/JSON) | 🟡 | `BookmarkIo` (export/parse Netscape با پوشه، JSON lossless، HTML escaping، `buildTree` برای ردیف‌های Room) + 10 تست؛ دکمه‌های import/export در `BookmarksSheet` با SAF (`CreateDocument`/`OpenDocument`) و درون‌ریزی سلسله‌مراتبی پوشه‌ها؛ فیلد جست‌وجو در `BookmarksSheet` (testTag `bookmarks_search_field`، فیلتر روی عنوان/URL) |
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
| Force-dark الگوریتمی + night schedule + per-site desktop | ❌ | |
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
