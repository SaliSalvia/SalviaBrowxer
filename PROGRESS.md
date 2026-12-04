# SalviaBrowxer — وضعیت پیشرفت (Progress)

**آخرین به‌روزرسانی:** 2026-12-04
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

| مورد | وضعیت |
|---|---|
| Persist/restore تب‌های عادی، ترتیب، تب فعال، thumbnail | ❌ |
| رفتار شروع (continue / new tab / homepage) + تنظیم homepage | ❌ |
| Recently closed با undo، duplicate، close others، tab search | ❌ |
| Pinned tabs و tab groups پایه | ❌ |
| سقف MRU/hibernation و live WebView budget (۲/۳) حفظ شود | 🟡 (سیاست فعلی موجود و تست‌شده، بدون persist) |

## Wave 2 — Omnibox & system integration

| مورد | وضعیت |
|---|---|
| پیشنهاد محلی (history/bookmark/tab) | ❌ |
| Engine suggest opt-in، debounce، cache، خاموش در Incognito | ❌ |
| Custom search engine (`%s`/OpenSearch)، keyword shortcuts | ❌ |
| Voice search، QR scan (CameraX + ZXing core) | ❌ |
| Long-press menu گسترده، Safe URL display/IDN | 🟡 (منوی فعلی لینک/تصویر موجود) |
| Default browser (RoleManager) + intent filterها + share target | 🟡 (intent filter موجود؛ RoleManager نه) |
| Widget / QS tile / dynamic shortcuts | ❌ |

## Wave 3 — Privacy & blocking v2

| مورد | وضعیت |
|---|---|
| موتور فیلتر واقعی + فهرست‌های قابل به‌روزرسانی | ❌ (فقط سینتکس + فهرست داخلی) |
| Cosmetic filtering در document-start + breakage reporter | ❌ |
| حذف پارامتر ردیابی، GPC در کنار DNT | ❌ |
| HTTPS-first + interstitial، مدیریت بنر کوکی | ❌ |
| Per-site settings screen | ❌ |
| DoH برای ترافیک خود اپ (نه WebView) | ❌ |

## Wave 4 — Security & WebView health

| مورد | وضعیت |
|---|---|
| WebView version gate + update prompt | ❌ |
| SSL interstitial کامل + certificate viewer | 🟡 (هشدار و Back to safety موجود) |
| Origin-restricted `addWebMessageListener` + BridgeGuard | 🟡 (BridgeGuard موجود) |
| Incognito hardening (FLAG_SECURE، hide from Recents، biometric) | ❌ |
| Crash log محلی + StrictMode/LeakCanary در debug | ❌ |
| OWASP MASVS-L1 + `docs/THREAT_MODEL.md` | ❌ |

## Wave 5 — Library & credentials

| مورد | وضعیت |
|---|---|
| پوشه‌های Bookmark، جست‌وجو، import/export (Netscape/JSON) | ❌ (دسته‌بندی تک‌سطحی موجود) |
| History: گروه‌بندی روز، حذف بازه‌ای، جست‌وجو | 🟡 (سقف ۳۰۰ رکورد موجود) |
| Reading list + offline pages (`saveWebArchive`) | ❌ |
| Downloads UI کامل (filter/search/rename/open-with/SAF) | 🟡 (بابل و رکوردها موجود) |
| Autofill platform + passkeys (spike) | ❌ |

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

| مورد | وضعیت |
|---|---|
| نصب `.user.js` از URL/فایل + متادیتا + به‌روزرسانی | ❌ |
| Permission UI هر اسکریپت + import/export | ❌ |
| WebExtension-lite فقط بعد از ADR | ❌ |

## Wave 8 — Backup & sync

| مورد | وضعیت |
|---|---|
| Export/import رمزنگاری‌شده با SAF | ❌ |
| Sync E2EE روی storage کاربر (WebDAV/folder) + QR pairing | ❌ |

## Wave 9 — Side features

| مورد | وضعیت |
|---|---|
| Screenshot (visible/full page)، MHTML/PDF، TTS | ❌ |
| Force-dark الگوریتمی + night schedule + per-site desktop | ❌ |
| Named browsing profiles (روی multi-profile) | ❌ |
| Jalali date، translate، AI summary با کلید کاربر | ❌ |
| Per-app language (LocaleManager)، onboarding، update check | ❌ |

## Wave 10 — Performance & quality engineering

| مورد | وضعیت |
|---|---|
| Baseline Profile + Macrobenchmark | ❌ |
| Kover threshold، CI matrix امولاتور، screenshot tests | ❌ |
| SBOM، license report، artifact attestation | ❌ |

## Wave 11 — Modularization

| مورد | وضعیت |
|---|---|
| تفکیک god-classها (Tabs/Navigation/Downloads/Privacy/Media/DevTools) + AppContainer | ❌ |
| انتقال `AppStrings.kt` به `values`/`values-fa` + lint ترجمه | ❌ |
| استخراج Gradle modules (`:core:*`, `:engine:*`, `:feature:*`) | ❌ |
| GeckoView feasibility spike (فقط ADR) | ❌ |
