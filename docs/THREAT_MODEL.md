# مدل تهدید (Threat Model) — SalviaBrowxer

**نسخه:** 1.0 · **تاریخ:** 2026-12-05 · **دامنه:** اپلیکیشن Android (`com.salisalvia.salviabrowxer`)
**مبنا:** OWASP MASVS-L1 و MASWE · **وضعیت:** سند زنده؛ با هر تغییر معماری به‌روزرسانی می‌شود.

این سند دارایی‌ها، مهاجم‌ها، سطح حمله و کنترل‌های موجود/باز را فهرست می‌کند. هدف سطح **MASVS-L1** است: امنیت پایهٔ دفاعی برای یک مرورگر محلی که هیچ داده‌ای به سرور خودی نمی‌فرستد.

---

## ۱. دارایی‌ها (Assets)

| دارایی | محل نگهداری | حساسیت |
|---|---|---|
| تاریخچه، بوکمارک، تب‌های ذخیره‌شده | Room (`salvia_browser_db`) | بالا (رفتار کاربر) |
| تنظیمات و آمار مسدودسازی | DataStore (`nava_browser_prefs`) | متوسط |
| مجوزهای سایت (دوربین/میکروفن/موقعیت) | `site_permission_store_v1` | بالا |
| فایل‌های دانلودشده | SAF / MediaStore | بالا |
| کوکی‌ها و نشست‌های وب | WebView CookieManager | بالا |
| دادهٔ حالت ناشناس (Incognito) | حافظهٔ موقت + جدول‌های مجزا | بالا |
| کلید/توکن سرویس‌های شخص ثالث (اختیاری) | `.env`/Secrets، هرگز در APK | بحرانی |

**اصل بنیادی:** هیچ telemetry و هیچ سرور خودی وجود ندارد. تنها ترافیک شبکه، ترافیک خود صفحات وب و (در صورت فعال‌سازی توسط کاربر) سرویس اختیاری است.

## ۲. مهاجم‌ها (Threat Actors)

1. **وب‌سایت مخرب** — می‌خواهد از طریق JS تزریقی به bridgeها، فایل‌ها یا تنظیمات دسترسی بگیرد.
2. **شبکهٔ محلی / MITM** — شنود یا دستکاری ترافیک HTTP.
3. **اپلیکیشن مخرب روی همان دستگاه** — خواندن فایل‌های خصوصی، `ContentProvider` باز، Activityهای exported.
4. **کاربر کنجکاو/فیزیکی** — دسترسی به دستگاه بدون رمز (سناریوی Incognito).
5. **زنجیرهٔ تأمین (Supply chain)** — وابستگی Gradle آلوده یا اسکریپت UserScript نصب‌شده از منبع نامعتبر.

## ۳. سطح حمله (Attack Surface)

| سطح | ریسک | کنترل موجود |
|---|---|---|
| `@JavascriptInterface` bridgeها | اجرای متد از صفحهٔ دلخواه | محدود به origin (BridgeGuard) + نام‌های جدید/قدیمی |
| `addJavascriptInterface` در حالت ناشناس | افشای داده | bridgeها در Incognito محدود و بدون دسترسی به تاریخچه |
| `WebViewClient.shouldOverrideUrlLoading` | بازکردن intent دلخواه | `ExternalIntentPolicy` (allowlist scheme) |
| دانلود مستقیم فایل | نوشتن در مسیر دلخواه | `DownloadFilePolicy` + SAF + بررسی `Content-Type` |
| UserScriptهای نصب‌شده | اجرای کد دلخواه در همهٔ سایت‌ها | متادیتای `@match`/`@exclude` + نمایش مجوزها |
| Activityهای exported | فراخوانی از اپ دیگر | فقط `MainActivity` با intent-filter مرورگر |
| Backup ابری Android | استخراج پایگاه‌داده | `allowBackup` بررسی و مستند شده |
| HTTPS پایین‌آمده | MITM | `HttpsUpgradePolicy` + interstitial هشدار |

## ۴. کنترل‌های پیاده‌شده (MASVS-L1)

| شناسه | کنترل | شاهد در کد |
|---|---|---|
| MASVS-STORAGE-1 | داده‌های حساس در حافظهٔ خصوصی اپ | Room/DataStore بدون `world-readable` |
| MASVS-STORAGE-2 | پاک‌سازی دادهٔ Incognito در پایان نشست | `clearIncognitoData()` |
| MASVS-CRYPTO-1 | بدون رمزنگاری خانگی؛ استفاده از استاندارد پلتفرم | TLS پلتفرم، بدون crypto دست‌ساز |
| MASVS-NETWORK-1 | ترافیک فقط TLS | `HttpsUpgradePolicy`, `isSecureHttps` |
| MASVS-NETWORK-2 | گواهی‌های نامعتبر مسدود | `onReceivedSslError` + interstitial |
| MASVS-PLATFORM-1 | ارتباط بین‌اپلیکیشنی محدود | `ExternalIntentPolicy` |
| MASVS-PLATFORM-2 | WebView سخت‌شده | `WebViewConfigurator` (بدون FileAccess در حالت عادی، SafeBrowsing) |
| MASVS-CODE-1 | وابستگی‌های به‌روز و بررسی‌شده | Dependabot + `dependency-review` |
| MASVS-RESILIENCE-1 | بدون راز hard-coded | `.env`/Secrets، `BuildConfig` فقط برای فلگ‌های غیرمحرمانه |

## ۵. ریسک‌های باقی‌مانده (Accepted / Open)

| ریسک | شدت | وضعیت | برنامه |
|---|---|---|---|
| UserScript بدون sandbox کامل اجرا می‌شود | متوسط | پذیرفته‌شده (مستند) | ADR برای WebExtension-lite |
| Backup ابری ممکن است DB را شامل شود | متوسط | باز | بازبینی `android:allowBackup` و `dataExtractionRules` |
| دامنهٔ `@match` در UserScriptها ساده است | پایین | باز | گسترش الگوها در Wave 7 |
| بدون certificate pinning برای سرویس اختیاری | پایین | پذیرفته‌شده (TLS + HSTS کافی) | فقط در صورت افزودن sync |
| StrictMode/LeakCanary فقط در debug | پایین | پیاده‌نشده | Wave 4 |

## ۶. مدل اعتماد داده‌های واردشده

- **فیلترلیست‌ها (EasyList)** دادهٔ غیرقابل‌اعتماد تلقی می‌شوند: پارسر هرگز `eval` نمی‌کند و regexها با try/catch اجرا می‌شوند.
- **متادیتای UserScript** پیش از اجرا اعتبارسنجی می‌شود؛ `@grant`های ناشناخته نادیده گرفته می‌شوند.
- **بوکمارک/تاریخچهٔ واردشده (Netscape/JSON)** فقط به‌عنوان متن ذخیره می‌شود؛ هیچ HTML اجرا نمی‌شود.
- **اسکریپت رد بنر کوکی** فقط روی عناصر visible کلیک می‌کند و هرگز گزینهٔ «پذیرش همه» را انتخاب نمی‌کند.

## ۷. بازبینی

این سند در هر Wave که سطح حمله را تغییر دهد (افزودن sync، WebExtension، autofill) بازبینی می‌شود. آخرین بازبینی: Wave 4.
