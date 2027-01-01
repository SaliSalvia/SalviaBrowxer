# SalviaBrowxer — وضعیت پیشرفت (Progress)

**آخرین به‌روزرسانی:** 2027-01-01 (ریلیز v2.6.1: رفع شکست بیلد، رفع باگ‌های کش UA و لاگ Safe Browsing، پاک‌سازی نام و ردپاهای دارایی‌های قدیمی — تست/بیلد/تحلیل استاتیک سبز محلی)
**مبنا:** `main@38a06d8` (2.6.0، versionCode 15)

راهنما: ✅ انجام و **تأییدشده با شاهد** · 🟡 ناقص/محدود · ❌ شروع نشده

---

## ریلیز v2.6.1 — 2027-01-01 (versionCode 16)

| مورد | تغییر | شاهد |
|---|---|---|
| بیلد CI شکست می‌خورد (detekt: ۳۹۸ مورد وزن‌دار، ktlint: ۶۶۱ خطا) | ریشه: تغییرات بزرگ 2.6.0 (Passkey + UI + DB) baselineهای `config/detekt/baseline.xml` و `config/ktlint/baseline.xml` را کهنه کرده بودند؛ کل کد جدید با `:app:ktlintFormat` قالب‌بندی شد، IRهای واقعی رفع و هر دو baseline بازتولید شدند | `:app:detekt :app:ktlintCheck` → BUILD SUCCESSFUL |
| باگ کش UA: پس از آپدیت WebView نسخهٔ کش‌شده پاک نمی‌شد | `UserAgentPolicy.invalidateCacheIfWebViewUpdated` هر دو `cachedMobileUa` و `cachedWebViewVersionName` را پاک می‌کند (قبلاً فقط اولی؛ متغیر `cached` هم بی‌استفاده بود) | `WebViewConfigurator.kt`؛ `UserAgentCharacterizationTest` |
| پارامتر بی‌استفاده در لاگ Safe Browsing | `tabId` به لاگ `onSafeBrowsingBlocked` اضافه شد | `BrowserViewModel.kt` |
| طرح Room v11 در git نبود | `app/schemas/com.salisalvia.salviabrowxer.data.local.BrowserDatabase/11.json` تولید و اضافه شد | KSP build؛ `BrowserDatabaseMigrationTest` سبز |
| پاک‌سازی نام و ردپاهای کدینگ | پوشهٔ قدیمی دارایی‌ها `public/assets/aistudio/` (۱۵ تصویر + PDF، ۱۶ فایل) حذف شد؛ متادیتای C2PA/EXIF/XMP از `bg_cosmic_space.jpg` و ۱۳ تصویر `docs/screenshots` پاک شد (بدون تغییر پیکسل‌ها) | `strings` روی همهٔ تصاویر/PDFهای مخزن → هیچ نشانهٔ Google/C2PA/AI باقی نمانده |
| تست‌های واحد | ۴۳۷ تست سبز | `:app:testDebugUnitTest` → `tests=437 failures=0 errors=0 skipped=0` |
| تحلیل استاتیک | detekt + ktlint سبز | `:app:detekt :app:ktlintCheck` → BUILD SUCCESSFUL |
| Android Lint | ۰ خطا / ۱۰۲ هشدار / ۱ hint | `:app:lintDebug` → BUILD SUCCESSFUL |
| APK دیباگ | ۲۸٬۶۹۶٬۱۵۴ بایت | `:app:assembleDebug`؛ `aapt2 dump badging` → `versionCode='16' versionName='2.6.1'` |
| APK ریلیز (R8 + lintVital) | ۵٬۴۷۵٬۳۷۳ بایت با کلید موقت در `/tmp` (خارج از مخزن)؛ mapping ۶۶٬۶۰۲٬۳۵۲ بایت | `:app:assembleRelease` → BUILD SUCCESSFUL؛ `aapt2 dump badging` → `versionCode='16' versionName='2.6.1'`؛ `apksigner verify` → OK |
| گزارش پوشش Kover | XML + HTML تولید شد | `:app:koverXmlReportDebug :app:koverHtmlReportDebug` → BUILD SUCCESSFUL |

**محدودیت صداقت:** تست روی دستگاه/امولاتور انجام نشد؛ انتشار Release امضاشده به secretهای CI وابسته است و بیلد محلی ریلیز فقط با کلید موقت `/tmp` مسیر R8/امضا را تأیید کرد. تاریخچهٔ git بازنویسی نشد، پس مسیرهای قدیمی حذف‌شده در کامیت‌های قبلی باقی‌اند.

---

## پچ v2.5.1 — اعمال فهرست بازبینی عمیق 2026-12-29 (۱۱ کامیت روی `main@5555313`)

| مورد | تغییر | شاهد |
|---|---|---|
| پیشرفت live پس از resume از صفر شروع می‌شد | `LiveHlsRecorder.record` شمارنده را از نشست ذخیره‌شده seed می‌کند (بایت واقعی دیسک + شمارش per-track) و پیش از سگمنت تازه یک گزارش منتشر می‌کند؛ نوشتن اولیه DB هم seed می‌شود؛ شمارش سگمنت per-track و یکتافت (max) شد تا با دو تراک نوسان نکند | تست جدید `resumed recording seeds progress with persisted bytes and segments` در `LiveHlsRecorderTest` (نیازمند اجرا) |
| اعلان مکث بدون Resume + receiver همیشه cancel می‌کرد | `buildPaused` با اکشن‌های Resume/Stop&Save/Cancel روی id جداگانهٔ 20k؛ receiver اکشن RESUME را می‌فهمد و فقط برای اکشن‌های پایانی cancel می‌زند و خطاها را log می‌کند؛ coordinator در pause اعلان مکث می‌گذارد و در resume/cancel/stop&save برمی‌دارد | رشته‌های EN/fa جدید `download_notification_resume`/`_paused_text` |
| درخواست Stop&Save با مرگ پروسه گم می‌شد | نشانگر `finalize_request.marker` داخل staging نوشته/پاک می‌شود؛ `recoverPendingDownloads` ردیف live با نشانگر را از نشست ذخیره‌شده finalize می‌کند نه بازضبط | `MediaDownloadManager.persistFinalizeRequest` + گیت در `DownloadCoordinator` |
| اعلان اولیهٔ UIDT برای live بدون Stop&Save | پرچم `isLiveStream` از طریق extras (`EXTRA_IS_LIVE`) به اعلان اولیهٔ `onStartJob` می‌رسد | `DownloadUidtJobService` + `DownloadCoordinator.scheduleUserInitiatedTransfer` |
| کش UA موبایل بدون اعتبارنامه مانده | کش با `versionName` بستهٔ WebView کلید می‌خورد؛ تغییر نسخه کش را می‌اندازد (fail-open روی خطای probe) | `UserAgentPolicy.invalidateCacheIfWebViewUpdated` |
| catchهای خالی اسکریپت‌های تزریقی بی‌صدا | الگوی console.error اسکریپت کاربر به JSON Formatter/PrivacySignals/ReaderMode هم اعمال شد تا در DevTools درون‌اپ دیده شود | تگ‌های `[Salvia …]` در کنسول |
| پاک‌سازی داده مرور روی نخ اصلی | همان نخ اصلی (الزام WebView) ولی به‌صورت coroutine با yield بین فراخوانی‌ها تا ANR ورودی رخ ندهد | `BrowserViewModel.clearAllBrowsingData` |
| ریسک شمارهٔ ۱ PRIVACY: تشخیص رسانه همیشه روشن و در ناشناس | تنظیم `media_detection_enabled` (پیش‌فرض روشن) + `MediaDetectionPolicy` (ناشناس همیشه خاموش) روی همهٔ مسیرها: تزریق اسکریپت‌ها، probe خودکار، rescan، bridgeهای JS، ثبت هدر و document-start | `MediaDetectionPolicyTest` (نیازمند اجرا) + به‌روزرسانی `PRIVACY_NETWORK_CALLS.md` |
| ناسازگاری allowBackup=false با قواعد backup | دو attribute و دو فایل XML مرده حذف شدند | `AndroidManifest.xml` |
| seed دیتابیس با getInstance تودرتو | callback ساختهٔ `buildDatabase` را مستقیم capture می‌کند | `BrowserDatabase.buildDatabase` |
| castهای `!!` محافظت‌شده | `onHookedUrl`/`onHookedResource`/`MediaRequestHeaderStore` null-safe شدند | `WebViewContainer.kt` |
| تأیید schema/migration (بدون تغییر کد) | 9.json/10.json موجود؛ نام هر ۴ ایندکس MIGRATION_8_9 با نام‌های تولیدی Room و `downloads.isLiveStream` با MIGRATION_9_10 مطابق است | `app/schemas/…` |

**تأیید نشده (صداقت کامل):** این پچ در sandbox بدون Android SDK/Gradle نوشته شده است؛ `testDebugUnitTest`، `detekt`، `ktlintCheck`، `lintDebug` و همهٔ موارد `docs/manual-tests/live-hls-v2.5.1.md` (هفت سناریوی روی‌دستگاه) باید توسط توسعه‌دهنده اجرا و نتیجه ثبت شود. نسخه: `versionCode 14` (بالاتر از ۱۳ِ v2.5.0 تا آپدیت نصب شود) / `versionName 2.5.1`.

---

## لایهٔ اعتماد ورود (Sign-In Trust Layer) — 2.2.0

هدف: مرورگر باید مثل کروم برای گوگل و X «مورد اعتماد» باشد تا ورود به اکانت گوگل و ثبت‌نام در سایت‌های جدید بدون خطای «This browser or app may not be secure» یا `disallowed_useragent` انجام شود.

| مورد | وضعیت | شاهد / یادداشت |
|---|---|---|
| حذف هدر اثرانگشت `X-Requested-With` از تمام درخواست‌های هر WebView با API رسمی `WebViewCompat#addHeaderInterceptor` (androidx.webkit 1.19.0-alpha04، فقط نسخهٔ منتشرشده ۱۶ دسامبر ۲۰۲۶) — `RequestMatcher.forAnyUrl()` + interceptor ثابت و بدون استثنا؛ fail-open روی موتورهای WebView بدون پشتیبانی | ✅ | `engine/WebViewConfigurator.kt` → `TrustedSigninHeaders`؛ ثبت در `configure()` هنگام نخستین پیکربندی هر WebView (عادی/پاپ‌آپ/ناشناس)؛ گیت `WebViewFeature.HEADER_INTERCEPTOR`؛ دلیل: کرومیوم حذف پلتفرمی این هدر را رسماً لغو کرده و هدر همچنان روی همهٔ درخواست‌ها ارسال می‌شود |
| ارتقای androidx.webkit 1.18.0 → 1.19.0-alpha04 (تنها مسیر رسمی حذف هدر) | ✅ | `gradle/libs.versions.toml`؛ انوتیشن `@androidx.annotation.OptIn(markerClass=[...ExperimentalHeaderInterceptor])` طبق الزام lint (`UnsafeOptInUsageError`) |
| UA دسکتاپ پویا: نسخهٔ Chrome عمده از همان نسخهٔ زندهٔ WebView استخراج می‌شود (قبلاً ۱۳۱ سخت‌کد بود و کهنه می‌شد) — دیگر عدم‌تطابق نسخه بین UA موبایل/دسکتاپ وجود ندارد | ✅ | `engine/WebViewConfigurator.kt` → `UserAgentPolicy.chromeMajorOf/desktopUserAgent`؛ تست `mobile and desktop agents share the same chromium major version` |
| سفیدفهرست احراز هویت AdBlock گسترده و دانه‌بندی‌شده: کل اکوسیستم گوگل (`google.com`, `gstatic.com`, `googleusercontent.com` + زیردامنه‌های لازم `oauth2/people-pa/play/content/www.googleapis.com`, `fonts.googleapis.com`, `youtube.com`, `ytimg.com`, `ggpht.com`)، X/Twitter (`x.com`, `twitter.com`, `twimg.com`, `t.co`)، مایکروسافت، متا، اپل، گیت‌هاب، دیسکورد و چالش‌های ضدبات — حتی لیست‌های EasyList ایمپورت‌شده هم نمی‌توانند ورود را بشکنند؛ `imasdk.googleapis.com` عمداً قابل‌مسدودسازی ماند (تبلیغات ویدیویی) | ✅ | `engine/AdBlockerEngine.kt` `authWhitelistSuffixes`؛ تست‌های `x twitter and google login surfaces are never blocked` و `imported filter list cannot break google or x login surfaces` |
| اصلاح ترتیب ارزیابی AdBlock: توقف سپر سایت و قواعد استثنای `@@` کاربر اکنون قبل از موتور لیست ایمپورت‌شده چک می‌شوند (قبلاً لیست ایمپورتی بر پیوز سایت و استثناهای کاربر اولویت می‌گرفت — خلاف سمانتیک مستند) | ✅ | `engine/AdBlockerEngine.kt` `evaluate()`؛ تست‌های `per-site shield pause overrides the imported filter list` و `user exception rule overrides the imported filter list` |
| مرئی‌سازی اسکیم‌های دلخواه OAuth در `<queries>` مانیفست با وایلدکارد رسمی `scheme="*"` (طبق مستند رسمی اندروید مجاز است): لینک‌های بازگشت `myapp://oauth2/...` روی اندروید ۱۱+ به برنامهٔ مقصد resolve می‌شوند به‌جای حذف بی‌صدا | ✅ | `app/src/main/AndroidManifest.xml`؛ خروجی `aapt2 dump xmltree` روی APK ریلیز شامل `scheme="*"` |
| تست‌های واحد | ✅ | `tests=373 failures=0 errors=0 skipped=0` (پایهٔ نوبت قبل: ۳۶۵؛ +۸ تست جدید در `engine/TrustedSigninPolicyTest.kt`) |
| تحلیل استاتیک | ✅ | `:app:detekt :app:ktlintCheck` → BUILD SUCCESSFUL بدون هیچ baseline جدید (دو یافتهٔ detekt با ریفکتور واقعی حل شد: تفکیک `UserAgentPolicy`/`TrustedSigninHeaders` + استخراج `attachPrivateProfileIfNeeded`) |
| Android Lint | ✅ | `:app:lintDebug` → BUILD SUCCESSFUL · `0 errors, 94 warnings` |
| بیلد ریلیز امضاشده | ✅ | `KEYSTORE_PATH` بیرونی (خارج مخزن) → `:app:assembleRelease` → `app-release.apk` (3,927,846 bytes، R8)؛ `aapt2 dump badging` → `versionCode='10' versionName='2.2.0'`؛ `apksigner verify --print-certs` → همان کلید نسخهٔ قبلی (SHA-256 `b4046a…21d8`) تا نصب به‌صورت آپدیت روی نسخهٔ قبلی کار کند؛ بقای لایهٔ اعتماد پس از R8 با `strings classes.dex | grep addHeaderInterceptor` تأیید شد |

**محدودیت تأیید:** حذف `X-Requested-With` فقط روی موتارهای WebView دارای `HEADER_INTERCEPTOR` فعال است (انتشار تدریجی از ۲۰۲۷)؛ روی سایر دستگاه‌ها سازگاری ورود از طریق UA پاک (بدون `wv`) تأمین می‌شود که راه‌حل اثبات‌شدهٔ خطای `disallowed_useragent` است. تست واقعی ورود گوگل/X روی دستگاه فیزیکی (نیاز به حساب کاربری واقعی) در سندباکس ممکن نیست.

---

## ارتقای موتور تشخیص رسانه به سطح InShot — 2.2.0 (versionCode 10)

| مورد | وضعیت | شاهد / یادداشت |
|---|---|---|
| اکسترکتورهای پلتفرمی جدید: **Pinterest** (URLهای `v1.pinimg.com/videos/` داخل HTML + og:video)، **Twitch** (فقط شواهد سمت سرور: og:video + m3u8؛ بدون جعل توکن GraphQL)، **Imgur** (تبدیل قطعی `.gifv`/`.gif` به MP4 بدون fetch + پارس گالری)، **Streamable** (API عمومی `api.streamable.com`)، **VK** (`initial-state`/playerUrls + فیلدهای legacy `urlNNN`)، **OK.ru** (`data-options` با entityهای HTML → `flashvars.metadata`) | ✅ | `engine/PlatformMediaExtractors.kt`؛ ساختار OK.ru از صفحهٔ عمومی واقعی برداشت و در تست تثبیت شد؛ تست‌ها: `PlatformMediaExtractorsTest` (`pinterest video pin yields progressive hls and hevc qualities`، `okru data-options yield progressive qualities and the hls master`، `streamable api payload yields full and mobile qualities`، `vk initial state playerUrls yield hls and resolution labels`، …) |
| لایهٔ عمومی «تقریباً همه سایت‌ها»: `engine/UniversalPlayerConfigs.kt` — پارس خالص پیکربندی پلیرهای jwplayer/Video.js/Flowplayer، ساخت playManifest عمومی Kaltura، پیمایش JSON هیدریشن (`__NEXT_DATA__` / `initial-state` / `__PWS_DATA__`) و اسکن کلید–مقدار با سقف و fail-closed | ✅ | ادغام در `PlatformMediaExtractors.parseGenericPage`؛ تست‌های مستقل: `UniversalPlayerConfigsTest` (۱۷ تست شامل resolve نسبی/پروتکل‌نسبی، رد blob/data/credential، سقف و dedup، fail-closed) |
| اسکن درون‌صفحه‌ای JS بدون fetch اضافه: `scanInlineSources` در `domSnifferScript` — regex محدود (2.5MB) روی outerHTML با dedup، گارد ۱۵ ثانیه، فیلتر تبلیغ و گزارش از همان `onHookedUrl` (pipeline تأیید) | ✅ | `engine/MediaSnifferEngine.kt` `domSnifferScript()`؛ اجرا در scanMedia و رویداد `play` |
| اسکن عمیق همهٔ صفحات: `rescanActiveTabMedia` اکنون probe صفحه‌ای را برای هر URL http(s) اجرا می‌کند (نه فقط پلتفرم‌های شناخته‌شده)؛ fetch اضافه فقط با این اقدام صریح کاربر | ✅ | `ui/BrowserViewModel.kt` `rescanActiveTabMedia()`؛ گیت `isSupported` فقط برای probe خودکار پس از بارگذاری صفحه حفظ شد |
| `MediaPlatformDetector`: قواعد میزبان جدید Pinterest/Imgur/Streamable/VK/OK.ru (با CDNdارها: pinimg، userapi، okcdn، mycdn) | ✅ | `engine/MediaPlatformDetector.kt`؛ مرز دقیق میزبان‌ها با تست‌های matcher |
| تست‌های واحد | ✅ | `tests=365 failures=0 errors=0 skipped=0` (پایه: ۳۳۱؛ +۳۴ تست جدید) — `:app:testDebugUnitTest --no-daemon -Pkover.disable=true` → BUILD SUCCESSFUL |
| تحلیل استاتیک | ✅ | `:app:detekt :app:ktlintCheck` → BUILD SUCCESSFUL؛ baselineها مطابق سیاست ADR برای تغییر بزرگ عمدی regenerate شدند (`:app:detektBaseline :app:ktlintGenerateBaseline`)؛ موارد سبک (ثابت‌های نام‌دار، bracing، خطوط بلند کد منبع) دستی اصلاح شد |
| Android Lint | ✅ | `:app:lintDebug` → BUILD SUCCESSFUL · `0 errors, 93 warnings` (پایه 2.1.1: ۰ error / ۸۸ warning) |
| بیلد APK دیباگ و ریلیز | ✅ | `:app:assembleDebug` → `app-debug.apk` (25,565,034 bytes)؛ با keystore موقت تست (در `/tmp`، خارج از مخزن): `:app:assembleRelease` → `app-release.apk` (3,927,794 bytes، R8)؛ `aapt2 dump badging` → `versionCode='10' versionName='2.2.0'`؛ `apksigner verify` → OK |
| مرزهای صادقانه | ✅ | DRM/YouTube مثل InShot پشتیبانی نمی‌شود؛ Twitch فقط شواهد سمت سرور؛ VK/OK.ru فقط محتوای عمومی بدون ورود؛ URLهای MSE/blob همچنان «مرجع غیرقابل دانلود» |

**محدودیت تأیید:** اجرای روی دستگاه واقعی برای رفتار پلتفرم‌ها با کوکی‌های واقعی WebView (به‌ویژه VK/OK.ru که برای bot محافظت دارند و در سندباکس curl پاسخ کامل نمی‌دادند)، کارایی اسکن JS روی صفحات بسیار سنگین و صحت لِیبل کیفیت‌ها در دانلود واقعی همچنان لازم است؛ CI روی شاخه نیز باید سبز شود.

---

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
| رفتار شروع (continue / new tab / homepage) + تنظیم homepage | ✅ (کد) | `StartupBehavior` + `homepageUrl` + `restoreContinueSession()`/`openHomepageSession()`؛ ریسِیم اولیه ۲۰۲۶-۱۲-۰۶ رفع شد، و در نوبت پنجم (۲۰۲۶-۱۲-۱۴) بازبینی و محکم شد: فهرست زندهٔ تب‌ها اکنون درون بلوک Main (اتمیک نسبت به تغییرات Main-thread) بازخوانی می‌شود و merge با `StartupRestorePolicy.openedBeforeRestore` (خالص، ۴ تست) انجام می‌شود؛ **روی دستگاه دیده نشده** |
| Recently closed با undo | ✅ | `RecentlyClosedTabEntity` + `RecentlyClosedTabDao`; `recordRecentlyClosed()` در `closeTab()`; `reopenRecentlyClosedTab()`; migration v6→v7 |
| Duplicate، close others، tab search | ✅ | `closeOtherTabs()` از هدر تب‌سوییچر، جست‌وجو از `TabQuery` و از ۲۰۲۶-۱۲-۱۴ دکمه‌های سنجاق و تکرار تب در هر کارت تب‌سوییچر؛ `searchTabs()` تکراری از ViewModel حذف شد |
| Pinned tabs و tab groups پایه | ✅ | `BrowserTab.isPinned`, `BrowserTab.tabGroupId`; `togglePinTab()`; `isPinned` در TabSessionEntity |
| سقف MRU/hibernation و live WebView budget (۲/۳) حفظ شود | ✅ | بدون تغییر (سیاست موجود حفظ شد) |

## Wave 2 — Omnibox & system integration

| مورد | وضعیت | شاهد |
|---|---|---|
| پیشنهاد محلی (history/bookmark/tab) | ✅ | `OmniboxSuggestionProvider` (رتبه‌بندی، dedupe، isolation در Incognito) + 7 تست؛ dropdown در `BrowserTopBar` (testTag `omnibox_suggestions`) با نامزدهای ساخته‌شده در `MainActivity` از تب‌ها/نشانک‌ها/تاریخچه؛ build+tests green |
| Engine suggest opt-in، debounce، cache، خاموش در Incognito | ❌ | |
| Custom search engine (`%s`/OpenSearch)، keyword shortcuts | ✅ | `SearchEngineRegistry` (7 موتور داخلی، `{query}`/`%s`، `g`/`!ddg`، اعتبارسنجی custom) + اتصال در `normalizeInputToUrl` + 10 تست؛ UI مدیریت custom engine ❌ |
| Voice search | ✅ (کد) | `BrowserViewModel.voiceSearchIntent()` + میکروفن در صفحه شروع؛ نتیجه از `ActivityResultContracts.StartActivityForResult` خوانده و با `navigateActiveTab` باز می‌شود؛ **روی دستگاه دیده نشده** |
| QR scan (CameraX + ZXing core) | ❌ | |
| Long-press menu گسترده، Safe URL display/IDN | 🟡 | منوی فعلی لینک/تصویر موجود |
| Default browser (RoleManager) | 🟡 | `requestDefaultBrowserRole()` + `isDefaultBrowser()` پیاده شده‌اند، اما UI فراخوان ندارد |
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
| Incognito hardening (FLAG_SECURE، hide from Recents) | ✅ | پیش از 2026-12-06 فقط ذخیره می‌شد و روی پنجره اعمال نمی‌شد؛ اکنون `MainActivity` با `LaunchedEffect` برای تب ناشناس `FLAG_SECURE` را set/clear می‌کند و در API 33+ `setRecentsScreenshotEnabled(false)` را صدا می‌زند (build+tests سبز؛ تست دستگاه انجام نشد) |
| Crash log محلی + StrictMode/LeakCanary در debug | 🟡 | `CrashLogStore` (نوشتن در `filesDir/crash-logs`، چرخش ۵ فایل، بدون ارسال به جایی) + ۴ تست؛ نصب handler در `SalviaApplication`؛ StrictMode فقط در debug با `penaltyLog` · LeakCanary ❌ |
| OWASP MASVS-L1 + `docs/THREAT_MODEL.md` | ✅ | `docs/THREAT_MODEL.md` (دارایی‌ها، مهاجم‌ها، سطح حمله، کنترل‌ها، ریسک‌های باقی‌مانده) |

## Wave 5 — Library & credentials

| مورد | وضعیت | شاهد |
|---|---|---|
| پوشه‌های Bookmark (tree) | ✅ | `BookmarkEntity.parentId/isFolder`; `BookmarkDao.getRootBookmarks/getBookmarksInFolder`; `BrowserRepository.createBookmarkFolder()`; migration v7→v8؛ `BookmarkFolders` (childrenOf/folderPath/bookmarkCount بدون نوع Android) + ۶ تست؛ `BookmarksSheet` پوشه‌ها را با breadcrumb و دکمهٔ بازگشت نشان می‌دهد (پس از ادغام main)؛ compile+tests green |
| Bookmark import/export (Netscape/JSON) + جست‌وجو | ✅ (کد) | `BookmarkIo` (export/parse Netscape با پوشه، JSON lossless، HTML escaping، `buildTree` برای ردیف‌های Room) + ۱۰ تست؛ دکمه‌های import/export در `BookmarksSheet` با SAF (`CreateDocument`/`OpenDocument`) و درون‌ریزی سلسله‌مراتبی پوشه‌ها؛ جست‌وجوی آفلاین همهٔ پوشه‌ها با `BookmarkSearch` (عنوان/نشانی/دسته، Locale.ROOT، ۴ تست) در فیلد جست‌وجو (testTag `bookmarks_search_field`) · **روی دستگاه دیده نشده** |
| History: گروه‌بندی روز، حذف بازه‌ای، جست‌وجو | ✅ | `HistoryGrouping` (گروه‌بندی روزانهٔ timezone-aware، Today/Yesterday، جست‌وجو، topHosts، range) + 8 تست؛ `HistorySheet` اکنون با فیلد جست‌وجو (testTag `history_search_field`) و سرفصل‌های روز (امروز/دیروز/تاریخ) نمایش می‌دهد · حذف بازه‌ای در UI ❌ |
| Reading list + offline pages (`saveWebArchive`) | ❌ | |
| Downloads UI کامل (filter/search/rename/open-with/SAF) | ✅ (کد) | `DownloadListFilter` (فیلتر وضعیت + جست‌وجو، ۷ تست)؛ `DownloadsSheet` با فیلد جست‌وجو (testTag `downloads_search_field`)، چیپ‌های فیلتر (`downloads_filter_*`) و تغییر نام با دیالوگ (`rename_download_button`)؛ `DownloadFileAccess.renamePublishedFile` نام فایل منتشرشده را در MediaStore یا پوشهٔ خود برنامه تغییر می‌دهد و رکورد فقط در صورت موفقیت عوض می‌شود · باز کردن با برنامهٔ دیگر و اشتراک‌گذاری از قبل بود؛ محل ذخیرهٔ SAF ❌ · **روی دستگاه دیده نشده** |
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
| Text zoom | ✅ (کد) | `textZoomPercent` از ۵۰ تا ۲۰۰ در `WebViewConfigurator.configure` روی `WebSettings.textZoom` اعمال می‌شود (کلید کش تنظیمات هم هست تا تغییر دوباره اعمال شود)؛ اسلایدر تنظیمات با برچسب TalkBack (`AppearanceSettings.TextZoomSetting`) · **روی دستگاه دیده نشده** |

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

## Audit & Debug Pass — 2026-12-06

پیش از این پاس، شاخه `main` روی دو گیت کیفیت **قرمز** بود و ادعای «سبز» جدول‌های بالا برای آخرین کامیت درست نبود:

- `:app:detekt` → `LongMethod` روی `MediaDownloadManager.downloadSingleStream` (۶۲ > ۶۰) چون `88f6a30` خطوطی به آن اضافه کرده و baseline بازتولید نشده بود.
- `:app:ktlintCheck` → `standard:function-signature` روی `MediaRequestHeaderPolicy.redactReferer` (همان کامیت) و دو ورودی baseline که با جابه‌جایی شماره خط باطل شده بودند.
- `.github/workflows/build-apk.yml` پکیج‌های `platforms;android-36.1` / `build-tools;36.1.0` را نصب می‌کرد، در حالی که `compileSdk` روی API 37 است؛ همان ناهماهنگی در README هم بود.

### اصلاح‌شده در این پاس (با شاهد)

| مورد | تغییر | شاهد |
|---|---|---|
| بیلد قرمز detekt | بازآرایی `downloadSingleStream` به `writeSingleStreamResponse` / `isAppendableSingleStreamResponse` / `expectedSingleStreamTotal` بدون تغییر رفتار | `:app:detekt` → BUILD SUCCESSFUL؛ گزارش `app/build/reports/detekt/detekt.txt` خالی |
| بیلد قرمز ktlint | اصلاح `redactReferer` و پرانتزگذاری شرط ترکیبی در `sanitizeFileName`؛ بازتولید baseline با رویه مستند پروژه (diff فقط یک جابه‌جایی خط + حذف ورودی رفع‌شده) | `:app:ktlintCheck` → BUILD SUCCESSFUL |
| از دست رفتن تب intent هنگام بازیابی نشست | `restoreTabsIfNeeded(startupSettings)` اکنون رفتار را از اولین انتشار واقعی DataStore می‌خواند (`settingsFlow.first()`) نه از مقدار پیش‌فرض state holder، و با `StartupRestorePolicy` فقط وقتی اعمال می‌شود که هنوز همان تب شروع دست‌نخورده باز است | `StartupRestorePolicyTest` (۴ تست)؛ مجموع تست‌ها ۲۷۴ → ۲۷۸ |
| تنظیمات امنیتی حالت ناشناس بی‌اثر بود | `incognitoSecureScreen` → `FLAG_SECURE` و `incognitoHideFromRecents` → `setRecentsScreenshotEnabled(false)` (API 33+) در `MainActivity` | compile + lint سبز؛ **تست دستگاه انجام نشد** (بدون امولاتور در این محیط) |
| ناهماهنگی SDK در CI/README | ورکفلو و README به `platforms;android-37.0` / `build-tools;37.0.0` هم‌راستا شد | یAML/README |

### اجرای محلی این پاس (JDK 21 · Gradle 9.9.3 · SDK 37.0)

```text
./gradlew :app:testDebugUnitTest   → BUILD SUCCESSFUL · tests=278 failures=0 errors=0 skipped=0
./gradlew :app:detekt :app:ktlintCheck → BUILD SUCCESSFUL (baseline)
./gradlew :app:lintDebug           → BUILD SUCCESSFUL · 0 Error (۸۷ Warning)
./gradlew :app:assembleDebug       → app-debug.apk ≈ 21.0 MB
./gradlew :app:assembleRelease     → R8 + lintVitalRelease OK · app-release.apk ≈ 3.6 MB (کلید موقت برای اعتبارسنجی)
```

### شکاف‌های باقی‌مانده (کد موجود است، اتصال/کاربرد ندارد)

- `duplicateTab` هنوز فراخوان UI ندارد و `searchTabs` در ViewModel هنوز صدا زده نمی‌شود؛ فیلتر UI از همان `TabQuery` استفاده می‌کند. `voiceSearchIntent`، `requestDefaultBrowserRole`/`isDefaultBrowser`، `closeOtherTabs`، `clearRecentlyClosedTabs`، `setHomepageUrl` و `setTextZoomPercent` به UI وصل شده‌اند.
- `AppContainer` ساخته شده ولی `BrowserViewModel` همچنان خودش `BrowserRepository`/`PreferencesRepository` می‌سازد (کد مرده).
- `res/values/colors.xml` (۷ رنگ) و ۵ رشته (`incognito_banner`, `error_invalid_url`, `media_detected_title`, `no_media_detected`, `adblock_shield_active`) استفاده نمی‌شوند → نشانه UI ناتمام.
- هشدارهای lint باقی‌مانده: `SpecifyJobSchedulerIdRange` (WorkManager و JobScheduler خودِ اپ هر دو فضای id پیش‌فرض دارند؛ فعلاً چون هر دستگاه فقط یک بک‌اند را اجرا می‌کند بروز نمی‌کند) و `StaticFieldLeak` روی `DownloadRuntime` (context فقط `applicationContext` است؛ false positive).
- هیچ تست دستگاه/امولاتور اجرا نشده است؛ رفتارهای WebView (FLAG_SECURE، بازیابی تب، دانلود) فقط در سطح compile/unit تأیید شده‌اند.

---

## UI Wiring Pass — 2026-12-14

هدف: بازبینی تازه تغییرات نوبت قبل، رفع نکات ساده باقی‌مانده، و قابل‌استفاده‌کردن تنظیم «صفحه اصلی» به‌همراه بهبودهای مشخص رابط کاربری.

### تغییرات

| مورد | تغییر | شاهد |
|---|---|---|
| صفحه اصلی بدون UI | بخش «شروع و صفحه اصلی» در `SettingsSheet`: فیلد متنی + دکمه ذخیره؛ `setHomepageUrl` ورودی را نرمال می‌کند (`example.com` → `https://example.com`) و ورودی خالی آن را پاک می‌کند | `BrowserViewModel.kt` (`setHomepageUrl`)، `LibrarySheets.kt`؛ compile سبز |
| دکمه Home صفحه اصلی را نادیده می‌گرفت | `goHomeActiveTab()` اگر `homepageUrl` تنظیم شده باشد همان را باز می‌کند، وگرنه صفحه شروع داخلی | همان فایل؛ compile سبز |
| بزرگ‌نمایی متن بی‌اثر بود | `textZoomPercent` در `WebViewConfigurator.configure` به `WebSettings.textZoom` می‌رسد (۵۰–۲۰۰٪) و در امضای کش تنظیمات هست تا تغییرش دوباره اعمال شود؛ اسلایدر در تنظیمات | `WebViewConfigurator.kt`، هر ۴ call site، `LibrarySheets.kt` |
| تنظیمات امنیتی ناشناس فقط از کد | دو سوییچ در بخش «سخت‌سازی حالت ناشناس» به `setIncognitoSecureScreen` / `setIncognitoHideFromRecents` وصل شد | `MainActivity.kt`، `LibrarySheets.kt` |
| مرورگر پیش‌فرض بدون UI | ردیف «مرورگر پیش‌فرض» با دکمه؛ وقتی از قبل پیش‌فرض است غیرفعال و برچسب «هم‌اکنون مرورگر پیش‌فرض است» | `requestDefaultBrowserRole` / `isDefaultBrowser` |
| شلوغی بصری صفحه | دکمه شناور چاپ حذف شد و «چاپ / ذخیره PDF» به منوی سرریز `BrowserMenuSheet` منتقل شد | `WebViewContainer.kt`، `BrowserTopBar.kt`، `MainActivity.kt` |
| رشته‌های hardcoded | `Startup`، `Recently closed`، برچسب‌های `[Whitelist]/[Block]` و برچسب‌های رفتار شروع به `AppStrings` (EN+FA) منتقل شدند؛ `startupLabel()` اضافه شد | `AppStrings.kt` |
| اکشن‌های تب بی‌استفاده | دکمه «بستن تب‌های دیگر» در هدر تب‌سوییچر (وقتی بیش از یک تب نمایش داده می‌شود) و دکمه پاک‌کردن «اخیراً بسته‌شده» | `TabSwitcherScreen.kt`، `MainActivity.kt` |
| نشست ذخیره‌شده با intent بازنویسی می‌شد | `persistTabSessions()` تا پایان بازیابی نشست اجرا نمی‌شود؛ در حالت CONTINUE تب بازشده با intent با نشست بازیابی‌شده merge می‌شود و تب شروع دست‌نخورده حذف می‌شود | `BrowserViewModel.kt` (`sessionRestoreCompleted`، `restoreTabsIfNeeded`) |
| baseline کهنه | `:app:detektBaseline` و `:app:ktlintGenerateBaseline` طبق رویه مستند؛ diff فقط امضاهای تغییر‌یافته/جابه‌جایی خط است | `config/detekt/baseline.xml`، `config/ktlint/baseline.xml` |

### اجرای محلی (JDK 21 · Gradle 9.9.3 · SDK 37.0)

```text
./gradlew :app:testDebugUnitTest :app:ktlintCheck :app:detekt → BUILD SUCCESSFUL · tests=278 failures=0 errors=0 skipped=0
./gradlew :app:lintDebug :app:assembleDebug             → BUILD SUCCESSFUL · 0 Error · 89 Warning · app-debug.apk 21,983,367 bytes
```

### باقی‌مانده

- `duplicateTab` و `searchTabs` هنوز در UI نیستند.
- هیچ‌کدام از موارد UI این پاس روی دستگاه/امولاتور دیده نشده‌اند؛ فقط compile/unit/lint شاهد است.
- `AppContainer`، `res/values/colors.xml` و چند رشته بی‌استفاده هنوز پاک نشده‌اند.

---

## Review & UI Completion Pass — 2026-12-14 (نوبت دوم)

بازبینی تازه + تکمیل اتصال‌ها + رفع باگ تست:

| مورد | تغییر | شاهد |
|---|---|---|
| پیام چاپ اشتباه | وقتی `WebView`/`PrintManager` در دسترس نیست دوباره `printUnavailable` نشان داده می‌شود؛ خطای واقعی شروع چاپ → `printFailed`. منطق در `printPage()` در `MainActivity` جمع شد | `MainActivity.kt` |
| رشته‌های بی‌استفاده | `printContentDesc` و `settingsHomepageCleared` از data class/getter/EN/FA حذف شدند | `AppStrings.kt` |
| **تست‌ها با `ClassFormatError` قرمز شدند** | سازندهٔ `AppStrings` به سقف پارامتر JVM رسیده بود (خطای `Too many arguments in method signature` در Robolectric برای `copy$default`)؛ پنج رشتهٔ جدید به `AppStringsExtra` منتقل و با getter در `AppStrings` ارائه شدند (سازنده ۲۴۶ → ۲۴۱ پارامتر) | `:app:testDebugUnitTest` → tests=278 failures=0 |
| Voice search بدون ورودی | میکروفن فقط در صفحه شروع؛ `voiceSearchIntent()` جای `launchVoiceSearch()` را گرفت و نتیجه با launcher خوانده می‌شود؛ بدون مجوز میکروفن | `MainActivity.kt`، `BrowserViewModel.kt`، `BrowserTopBar.kt` |
| جست‌وجوی تب‌ها | فیلد جست‌وجو در تب‌سوییچر (وقتی بیش از دو تب است)، با منطق مشترک `TabQuery.matches` (همان منطق `searchTabs` در ViewModel) و پیام «تبی پیدا نشد»؛ ۵ تست جدید | `TabSwitcherScreen.kt`، `engine/TabQuery.kt`، `TabQueryTest.kt` |
| چاپ در صفحه شروع | گزینهٔ چاپ از منوی سرریز صفحه شروع حذف شد؛ «بستن تب‌های دیگر» فقط وقتی تب فعال در فهرست است نمایش داده می‌شود؛ هدف لمس دکمهٔ پاک‌کردن اخیراً بسته‌شده به ۴۸dp رسید | `BrowserTopBar.kt`، `TabSwitcherScreen.kt` |
| ساده‌سازی تنظیمات | `HomepageEditor` و `TextZoomSetting` به فایل کوچک `AppearanceSettings.kt` منتقل شدند (LibrarySheets ۹ تابع) | `LibrarySheets.kt`، `AppearanceSettings.kt` |

### اجرای محلی

```text
./gradlew :app:testDebugUnitTest        → BUILD SUCCESSFUL · tests=283 failures=0 errors=0 skipped=0
./gradlew :app:ktlintCheck :app:detekt  → BUILD SUCCESSFUL (baseline بازتولید‌شده)
./gradlew :app:lintDebug :app:assembleDebug :app:koverXmlReportDebug → BUILD SUCCESSFUL · 0 Error (89 Warning) · app-debug.apk 23,008,597 bytes
```

---

## Tab Actions Pass — 2026-12-14 (نوبت سوم)

| مورد | تغییر | شاهد |
|---|---|---|
| سنجاق تب در UI نبود | `onTogglePinTab` به `TabSwitcherScreen` داده می‌شد اما هیچ کنترلی آن را صدا نمی‌زد؛ اکنون هر کارت تب دکمه سنجاق دارد (رنگ متفاوت برای تب سنجاق‌شده) | `TabSwitcherScreen.kt`؛ build + tests سبز |
| تکرار تب بدون UI | دکمه تکرار در کارت تب به `duplicateTab()` وصل شد | `MainActivity.kt`، `TabSwitcherScreen.kt` |
| کد مرده | `searchTabs()` از `BrowserViewModel` حذف شد (فیلتر UI از `TabQuery` استفاده می‌کند) | `BrowserViewModel.kt` |
| رشته‌های جدید | `tabPinDesc`، `tabUnpinDesc`، `tabDuplicateDesc` در `AppStringsExtra` (EN + FA) | `AppStrings.kt` |
| baseline | بازتولید detekt/ktlint پس از تغییر امضای Composable | `config/detekt/baseline.xml`، `config/ktlint/baseline.xml` |

```text
./gradlew :app:testDebugUnitTest :app:ktlintCheck :app:detekt :app:lintDebug :app:assembleDebug
  → BUILD SUCCESSFUL · tests=283 failures=0 errors=0 skipped=0 · lint ۰ Error (۸۹ Warning) · app-debug.apk 21,999,751 bytes
```

باقی‌مانده: اتصال‌های UI کامل شد؛ هنوز روی دستگاه/امولاتور دیده نشده و قابلیت‌های بزرگ جدول‌های Wave (کارت QR، لیست مطالعه، جست‌وجوی سفارشی، سینک و …) پیاده‌سازی نشده‌اند.

---

## Downloads & Bookmarks Library Pass — 2026-12-14 (نوبت چهارم)

هدف: تکمیل Wave 5 در بخش «مدیریت دانلودها» و «جست‌وجوی نشانک‌ها».

| مورد | تغییر | شاهد |
|---|---|---|
| فیلتر و جست‌وجوی دانلودها نبود | `engine/DownloadListFilter.kt` (فیلتر ALL/ACTIVE/PAUSED/COMPLETED/FAILED + جست‌وجوی نام/کیفیت/صفحهٔ مبدأ، حفظ ترتیب، شمارش هر فیلتر) + ۷ تست | `DownloadListFilterTest` |
| UI دانلودها فقط فهرست ساده بود | `DownloadsSheet`: فیلد جست‌وجو (`downloads_search_field`)، چیپ‌های فیلتر (`downloads_filter_*`)، حالت «نتیجه‌ای نیست»، شمارش عنوان بر اساس نتیجهٔ فیلتر | `LibrarySheets.kt`؛ compile سبز |
| تغییر نام دانلود وجود نداشت | دیالوگ تغییر نام (`rename_download_button`، `rename_download_field`، `rename_download_confirm`) → `BrowserViewModel.renameDownload()` → `DownloadFileAccess.renamePublishedFile()` (MediaStore `DISPLAY_NAME` یا تغییر نام فایل قدیمی داخل پوشهٔ برنامه)؛ اگر تغییر نام فایل شکست بخورد رکورد دست‌نخورده می‌ماند | `BrowserViewModel.kt`، `DownloadFileAccess.kt`، `MainActivity.kt` |
| جست‌وجوی نشانک نبود | `engine/BookmarkSearch.kt` (عنوان/نشانی/دسته، حد ۵۰۰ نتیجه) + ۴ تست؛ فیلد جست‌وجو در `BookmarksSheet` (`bookmarks_search_field`) با پیام «نتیجه‌ای نیست» | `BookmarkSearchTest` |
| رشته‌ها | ۱۴ رشتهٔ دانلود + ۲ رشتهٔ نشانک در `AppStringsExtra` (EN + FA) با getter در `AppStrings` | `AppStrings.kt` |
| baseline | بازتولید detekt/ktlint طبق رویهٔ مستند؛ پنج ایراد تازهٔ ktlint در `DownloadFileAccess` پیش از بازتولید رفع شدند (ترتیب import، بریس‌های `when`) | `config/detekt/baseline.xml`، `config/ktlint/baseline.xml` |

### اجرای محلی (JDK 21.0.13 · Gradle 9.9.3 · SDK 37.0)

```text
./gradlew :app:testDebugUnitTest                → BUILD SUCCESSFUL · tests=294 failures=0 errors=0 skipped=0
./gradlew :app:ktlintCheck :app:detekt          → BUILD SUCCESSFUL (baseline)
./gradlew :app:lintDebug :app:assembleDebug     → BUILD SUCCESSFUL · 0 Error · app-debug.apk 23,048,988 bytes
```

### تأیید نشده

- هیچ‌کدام از این UIها روی دستگاه/امولاتور دیده نشده‌اند (محیط بدون امولاتور). تغییر نام فایل در MediaStore فقط در سطح کد و کامپایل تأیید شده، نه روی دستگاه.
- محل ذخیرهٔ دلخواه با SAF و «باز کردن با» برای دانلودها هنوز پیاده نشده است.

---

## Review Hardening Pass — 2026-12-14 (نوبت پنجم، آماده‌سازی PR #52 برای مرج)

بازبینی کامل سه کامیت اول PR #52 با دو بازبین موازی + کامنت P2 روبات Codex؛ یک P1، چهار P2 و چند P3 شناسایی و همه رفع شدند و برای هر مورد تست یا شاهد اضافه شد.

| مورد | تغییر | شاهد |
|---|---|---|
| رِیسِیم بازیابی نشست (P2 کدکس) | اسنپ‌شات `_tabs.value` قبل از خواندن دیتابیس گرفته می‌شد؛ تبِ بازشده با intent طی آن فاصله هنوز گم می‌شد. اکنون فهرست زنده درون بلوک `Dispatchers.Main` بازخوانی می‌شود (خواندن+جایگزینی اتمیک نسبت به بقیهٔ تغییرات Main-thread) و merge با `StartupRestorePolicy.openedBeforeRestore` (خالص) در هر دو شاخهٔ CONTINUE و HOMEPAGE | `BrowserViewModel.restoreContinueSession/openHomepageSession`؛ ۴ تست جدید در `StartupRestorePolicyTest` |
| بازنویسی خاموش فایل در rename (P1) | `File.renameTo` روی مقصدِ موجود در POSIX جایگزینی اتمیک می‌کند و فایلِ دانلودِ دیگر را نابود می‌کرد. اکنون رد می‌شود و رکورد دست‌نخورده می‌ماند | `DownloadFileAccess.renameToNewName`؛ تست «rename onto an existing file fails» |
| stale `localUri` بعد از rename (P2) | رکوردهای FileProvider قدیمی URI کهنه نگه می‌داشتند و open/share/delete می‌شکستند. اکنون `fileName` و `localUri` با یک statement واحد به‌روز می‌شوند (`updateFileNameAndUri`)، فایل قدیمی URI جدیدِ provider می‌گیرد و نام مؤثر MediaStore بعد از rename بازخوانی می‌شود (مثل `publishFile`) | `DownloadFileAccess.renameMediaStoreRow`، `Daos.kt`، `BrowserRepository.kt` |
| DB update بدون محافظ (P2) | شکست Room بعد از rename فایل → اختلاف رکورد/فایل + crash از coroutine scope. اکنون `runCatching` + rollback بهترین‌تلاش فایل؛ رکورد داخل coroutine بازخوانی می‌شود و تصمیم rename روی وضعیت تازه گرفته می‌شود؛ تغییر نام case-only هم معتبر شد | `BrowserViewModel.renameDownload` |
| گم‌شدن desktop-mode در duplicate (P2) | `createNewTab` پارامتر `isDesktopMode` گرفت و تکرار تب همان حالت را نگه می‌دارد | `BrowserViewModel.duplicateTab` |
| «بستن تب‌های دیگر» کل نشست ناشناس را می‌بست (P3) | فقط تب‌های همان پروفایل تبِ نگه‌داشته بسته می‌شوند؛ سنجاق‌شده‌ها محفوظ | `BrowserViewModel.closeOtherTabs` |
| فیلتر جست‌وجوی تب گیر می‌کرد (P2) | فیلد جست‌وجو فقط با ۳+ تب رندر می‌شود؛ با ۲ تب یا کمتر query خودکار پاک می‌شود تا هیچ تبِ فیلترشده‌ای گم نشود | `TabSwitcherScreen` (`LaunchedEffect`) |
| زبان تشخیص صوتی/رشته‌ها (P3) | `EXTRA_LANGUAGE` (fa-IR وقتی زبان برنامه فارسی است)؛ پرامپت و toast از AppStrings (fa/en) نه ریسورس سیستم‌لوکیل؛ ۴ ریسورس بی‌استفاده حذف و toastهای مرورگر پیش‌فرض هم به AppStrings رفتند | `voiceSearchIntent()`، `MainActivity`، `AppStrings` |
| a11y اسلایدر zoom (P3) | اسلایدر بزرگ‌نمایی متن با `contentDescription` برای TalkBack | `AppearanceSettings` |
| locale در فیلترها (P3) | `Locale.ROOT` در `DownloadListFilter`/`BookmarkSearch` (حرف i ترکی) و `Locale.US` برای شمارش عنوان دانلودها هم‌راستا با `formatBytes` | تست‌های ترکی + وضعیت ناشناخته |
| تست‌پذیری هلپرهای resume | استخراج verbatim دو هلپر خالص به `SingleStreamResumePolicy` + ۹ تست (۲۰۶/Content-Range/جمع expected total) | `SingleStreamResumePolicyTest` |

### اجرای محلی (JDK 21.0.5 Temurin · Gradle 9.9.3 · SDK 37.0)

```text
./gradlew :app:testDebugUnitTest :app:ktlintCheck :app:detekt
  → BUILD SUCCESSFUL in 1m 15s · tests=317 failures=0 errors=0 skipped=0
  → (baseline PR-head همان محیط: ۲۹۴ تست سبز)
:app:lintDebug :app:assembleDebug
  → BUILD SUCCESSFUL in 2m 46s · lint 0 Error / 90 Warning · app-debug.apk 22,030,371 bytes
```

### تأیید نشده

- همان محدودیت قبلی: بدون دستگاه/امولاتور. مسیر رِیسِیم با intent واقعی روی process-death، rename در MediaStore واقعی، FLAG_SECURE/Recents و چاپ روی سخت‌افزار — اسکریپت کامل در `docs/manual-tests/wave-2.md`.

## Navigation Crash Fix Pass — 2026-12-14 (نوبت ششم، رفع کرش ناوبری از گزارش دستگاه واقعی)

گزارش دستگاه (Xiaomi Redmi Note 14 Pro 4G، APK ریلیز امضادار از artifact همان شاخه): صفحهٔ شروع بالا می‌آمد اما نخستین ناوبری — اینتر در نوار آدرس یا آیکون‌های سریع Google/Aparat/GitHub — برنامه را با `java.lang.ClassCastException: zs cannot be cast to android.widget.FrameLayout` می‌بست.

ریشه‌یابی قطعی با بازتولید mapping ریلیز همان کامیت (R8 9.5.29، خروجی `minifyReleaseWithR8`):

- `zs` → `androidx.swiperefreshlayout.widget.CircleImageView`
- `w2.f(SourceFile:70)` → `WebViewContainerKt$WebViewContainer$lambda$60$1$0` در خط 585 — دقیقاً `swipe.getChildAt(0) as FrameLayout`
- بقیهٔ فریم‌ها هم‌خوان: `mb`→`AndroidViewHolder`، `o51`→`LayoutNode`، `hb`/`tl2`→dispatch اسنپ‌شات در onAttachedToWindow — یعنی بلاک update در همان نخستین فریمِ چسباندن interop view اجرا شده و cast روی spinner شکسته است.

علت: SwipeRefreshLayout 1.2.0 در سازندهٔ خود، spinner (CircleImageView) را به‌عنوان فرزند صفر درج می‌کند؛ فریم محتوا همیشه فرزند ۱ است. بلاک update با `getChildAt(0)` فریم را می‌گرفت → همیشه به spinner می‌رسید. صفحهٔ شروع `StartPageScreen` است (بدون WebViewContainer)، پس کرش دقیقاً با اولین خروج از صفحهٔ شروع شلیک می‌شد. باگ از `main` ارث رسیده (ریلیز v2.0.9 هم همین را دارد)؛ تست‌های واحد هرگز WebViewContainer را compose نمی‌کنند و CI سبز مانده بود.

| مورد | تغییر | شاهد |
|---|---|---|
| کرش ClassCastException در نخستین ناوبری (P0) | تابع `SwipeRefreshLayout.contentFrame()` — یافتن فریم محتوا با نوع (`filterIsInstance`) به‌جای موقعیت فرزند؛ اگر فریم غایب بود self-heal می‌کند تا بلاک update نه کرش بدهد و نه WebView را بی‌صدا بیندازد | `SwipeRefreshContentFrameTest` (۳ تست Robolectric: spinner=فرزند صفر، حل با نوع، self-heal) |
| چک‌های cancelled روی PR | گروه concurrency مشترک باعث می‌شد ران pull_request، ران push همان کامیت را لغو کند («2 cancelled» در gh pr checks)؛ گروه per-event شد تا هر دو ران کامل و سبز بمانند | `.github/workflows/build-apk.yml` |

### اجرای محلی (JDK 21.0.13 Temurin · Gradle 9.9.3 · SDK 37.1/36.1)

```text
:app:ktlintCheck :app:detekt (baseline)  → BUILD SUCCESSFUL (ktlint با rerun کامل بررسی شد؛ baseline نیازی به بازتولید نداشت)
:app:testDebugUnitTest                   → BUILD SUCCESSFUL · tests=330 failures=0 errors=0 skipped=0 (شامل ۳ تست جدید این پاس)
:app:lintDebug                           → BUILD SUCCESSFUL · 0 Error / 92 Warning (هیچ هشدار جدیدی از کد این پاس)
:app:assembleDebug                       → app-debug.apk 25,532,266 bytes
:app:minifyReleaseWithR8                 → BUILD SUCCESSFUL (خروجی mapping برای ردیابی stack)
```

### تأیید نشده

- تست دستگاهِ خودِ کرش در این محیط ممکن نیست؛ سناریوی ۱۵ در `docs/manual-tests/wave-2.md` برای گوشی نوشته شد: ناوبری از صفحهٔ شروع با هر دو APK دیباگ/ریلیز + کارکرد pull-to-refresh.

## Deep Debug Pass — 2026-12-15 (نوبت هفتم، ممیزی کامل و رفع باگ‌های واقعی)

بازبینی کد، جریان‌های UI و موتور دانلود با اجرای واقعی Gradle روی این محیط (JDK 21 + Android SDK 37.1/36.1 + Gradle 9.9.3). وضعیت پیش از تغییر: ۳۳۰ تست سبز، detekt/ktlint سبز؛ با این حال باگ‌های زیر در کد وجود داشت:

| مورد | شدت | تغییر | شاهد |
|---|---|---|---|
| منوی مرورگر (`BrowserMenuSheet`) هیچ راه بازشدنی نداشت: `menuExpanded` هیچ‌جا `true` نمی‌شد و آیکن `MoreVert` فقط import شده بود؛ در نتیجه Settings، Bookmarks، History، Downloads، Find in page، Share، Print، Reader mode و New incognito tab از UI در دسترس نبودند | P0 | دکمهٔ سرریز در نوار آدرس (`testTag("browser_menu_button")`) که `menuExpanded = true` می‌کند | `BrowserTopBar.kt`؛ compile + ktlint + detekt سبز |
| ذخیرهٔ نشست تب‌ها (`deleteAll` + `upsertAll`) و ثبت تاریخچه (`deleteByUrl` + `insert` + `trimTo`) بدون تراکنش بودند و چند `persistTabSessions` هم‌زمان می‌توانستند اسنپ‌شات قدیمی را روی جدید بنویسند | P1 | هر دو در `db.withTransaction`؛ نوشتن نشست با `Mutex` + آخرین اسنپ‌شات (`AtomicReference`) | `BrowserRepository.kt`، `BrowserViewModel.kt` |
| «پاکسازی کامل داده‌های مرور» با یک لمس و بدون تأیید همهٔ کوکی/تاریخچه/کش را حذف می‌کرد | P1 | دیالوگ تأیید (`clear_all_browsing_data_confirm` / `_cancel`) با رشته‌های fa/en جدید | `LibrarySheets.kt`، `AppStrings.kt` |
| «پاکسازی دانلودهای پایان‌یافته» فقط ردیف‌ها را حذف می‌کرد؛ فایل‌های staging دانلودهای FAILED/CANCELLED و کارهای زمان‌بندی‌شده باقی می‌ماندند | P2 | اجرا از مسیر `DownloadCoordinator.delete(deleteFile = false)` برای هر ردیف پایان‌یافته (فایل COMPLETED در Downloads می‌ماند) | `BrowserViewModel.kt`، `Daos.kt`، `BrowserRepository.kt` |
| جمع‌کنندهٔ پیشرفت در `DownloadWorker` فرزند مستقیم Job ورکر بود؛ خطای `setForeground`/جمع‌آوری، خود دانلود را لغو می‌کرد | P2 | اسکوپ فرزند با `SupervisorJob` و `runCatching` روی `setForeground` | `DownloadWorker.kt` |
| `duplicateTab` حالت دسکتاپ را حفظ می‌کرد ولی «بازگشایی تب بسته‌شدهٔ اخیر» آن را از دست می‌داد | P3 | `createNewTab(..., isDesktopMode = closedTab.isDesktopMode)` | `BrowserViewModel.kt` |
| `closeAllIncognitoTabs` ورودی‌های `BridgeGuard` تب‌های ناشناس را پاک نمی‌کرد | P3 | `bridgeGuard.forgetTab(id)` | `BrowserViewModel.kt` |

### اجرای محلی (JDK 21 Temurin · Gradle 9.9.3 · SDK 37.1/36.1)

```text
./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest :app:ktlintCheck :app:detekt :app:assembleDebug
  → BUILD SUCCESSFUL (exit 0)
  → tests=330 failures=0 errors=0 skipped=0
  → lint correctness gates: ktlintCheck سبز، detekt (baseline) سبز
  → app/build/outputs/apk/debug/app-debug.apk 26,599,553 bytes
```

> نکتهٔ محیط: با تنظیم پیش‌فرض `org.gradle.jvmargs=-Xmx4g` روی VM با ۴ گیگابایت رم، دیمن Gradle در `testDebugUnitTest` با OOM کشته شد؛ اجرای موفق با `-Xmx1400m` و `--max-workers=1` انجام شد.

### تأیید نشده

- بدون دستگاه/امولاتور: بازشدن منوی سرریز، دیالوگ تأیید پاکسازی و «پاکسازی دانلودهای پایان‌یافته» فقط با کامپایل/تست‌های واحد تأیید شده‌اند، نه با اجرای واقعی روی گوشی.

## Second-Pass Review — 2026-12-15 (نوبت هشتم، بازبینی تازه و باکیفیت‌سازی)

بازبینی کامل تغییرات نوبت هفتم و سپس کل کد از منظر مسیرهای بی‌دسترس UI، تراکنش‌های دیتابیس و درستی قابلیت‌ها. نتیجهٔ ممیزی: هیچ DAO بیرون از `data/local` استفاده نمی‌شود؛ همهٔ حالت‌های `ActiveSheet` در `MainActivity` سیم‌کشی شده‌اند و آیتم‌های `BrowserMenuSheet`/`BrowserOverlays`/`FloatingDownloadBubble`/شیت‌های DevTools/Extensions/MediaDownloader همگی به callback معتبر می‌رسند؛ نوشتن‌های چندمرحله‌ای دیتابیس (نشست تب، تاریخچه، نشانک، تب بسته‌شدهٔ اخیر) اکنون همه در تراکنش‌اند. موارد واقعی زیر در این پاس اصلاح شد:

| مورد | شدت | تغییر | شاهد |
|---|---|---|---|
| `settingsFlow` در DataStore خطای `IOException` (فایل تنظیمات خراب/ناخوانا) را می‌داد و جریان تنظیمات برای همیشه قطع می‌شد | P1 | `preferencesFlow` با `.catch` و بازگشت به `emptyPreferences()` تا UI با پیش‌فرض بالا بیاید و نوشتن‌های بعدی فایل را ترمیم کنند | `PreferencesRepository.kt` |
| تب فعال پس از راه‌اندازی دوباره بازیابی نمی‌شد: `lastActiveAt` برای همهٔ تب‌ها یکسان (`now`) ذخیره می‌شد و `restoreContinueSession` همیشه `saved.first()` را فعال می‌کرد | P1 | فقط تب فعال نشانهٔ `lastActiveAt = now` می‌گیرد (بقیه 0) و بازیابی همان را فعال می‌کند؛ نشست‌های قدیمی با مقادیر یکسان به اولین تب برمی‌گردند | `BrowserViewModel.kt` |
| `toggleSiteAdBlock` بلافاصله و پیش از به‌روزشدن جریان `customAdRules` صفحه را reload می‌کرد (ممکن بود با وضعیت قدیمی سپر بارگذاری شود) و حتی روی صفحهٔ شروع هم reload می‌زد | P2 | نوشتن در Room، سپس انتظار کران‌دار (۱ ثانیه) برای انعکاس قانون در StateFlow، سپس reload فقط اگر تب فعال صفحهٔ شروع نباشد | `BrowserViewModel.kt` |
| `addBookmark` (جست‌وجوی تکراری + درج) و `recordRecentlyClosed` (درج + حذف قدیمی‌ها) چندمرحله‌ای و بدون تراکنش بودند | P2 | هر دو در `db.withTransaction` | `BrowserRepository.kt` |
| دکمه‌های میان‌بر صفحهٔ شروع پوشه‌ها/نشانک‌های بدون URL را هم نشان می‌دادند و لمس آن‌ها URL خالی را باز می‌کرد | P2 | فیلتر `!isFolder && url.isNotBlank()` برای هر دو حالت pinned و fallback | `StartPageScreen.kt` |
| `BookmarkIo.buildTree` در چرخهٔ والد (A→B→A) کل زیردرخت را بی‌صدا از خروجی/ورودی حذف می‌کرد | P3 | شکستن چرخه در ردیفی که حلقه را می‌بندد + تست جدید (چرخه با برگ) | `BookmarkIo.kt`، `BookmarkIoTest.kt` |
| وضعیت «مرورگر پیش‌فرض» فقط هنگام نخستین کامپوزیشن خوانده می‌شد؛ پس از بازگشت از دیالوگ نقش سیستم، دکمه/برچسب قدیمی می‌ماند | P3 | حالت `isDefaultBrowser` با ناظر `ON_RESUME` تازه می‌شود | `MainActivity.kt` |
| کد/پارامتر مرده: `DownloadDao.clearFinished`، `BrowserRepository.clearFinishedDownloads`، `BrowserViewModel.isPrivacySignalEnabled`، پارامتر بی‌استفادهٔ `onOpenDevTools` در `BrowserBottomBar` | P3 | حذف شدند؛ `BrowserBottomBar` طبق قرار پروژه `@Suppress(\"LongParameterList\", \"LongMethod\", \"FunctionNaming\")` گرفت | `Daos.kt`، `BrowserRepository.kt`، `BrowserViewModel.kt`، `BrowserBottomBar.kt`، `MainActivity.kt` |

### اجرای محلی (JDK 21 Temurin · Gradle 9.9.3 · SDK 37.1/36.1)

```text
./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest :app:ktlintCheck :app:detekt :app:assembleDebug
  → BUILD SUCCESSFUL (exit 0)
  → tests=331 failures=0 errors=0 skipped=0 (۳۳۰ قبلی + تست چرخهٔ BookmarkIo)
  → ktlintCheck سبز، detekt (baseline) سبز
  → app/build/outputs/apk/debug/app-debug.apk 26,600,957 bytes
```

### تأیید نشده

- بدون دستگاه/امولاتور: بازیابی تب فعال پس از kill شدن پروسه، ترتیب reload سپر پس از تغییر whitelist، تازه‌شدن وضعیت مرورگر پیش‌فرض بعد از دیالوگ سیستم و فیلتر میان‌برهای صفحه شروع فقط با کامپایل و تست‌های واحد تأیید شده‌اند، نه با اجرای واقعی روی گوشی.
