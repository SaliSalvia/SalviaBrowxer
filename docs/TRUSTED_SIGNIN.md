# لایهٔ اعتماد ورود (Sign-In Trust Layer)

**نسخهٔ سند:** 2.2.0 · **تاریخ:** 2026-12-19 · **مرتبط با PR شاخهٔ `freebuff/inshot-level-media-engine`**

این سند طراحی و دلایل فنی «مرورگر مورد اعتماد برای ورود» را مستند می‌کند: کاربر باید مثل گوگل کروم بتواند وارد حساب گوگل خود شود و در سایت‌های جدید بدون خطا `sign in` کند. فایل‌های مرجع: `engine/WebViewConfigurator.kt` (اشیاء `UserAgentPolicy` و `TrustedSigninHeaders`)، `engine/AdBlockerEngine.kt`، `app/src/main/AndroidManifest.xml`.

## مسئله: چرا WebView ورود گوگل را می‌بندد؟

گوگل (و به‌شکل مشابه X) ورود از WebView تعبیه‌شده را با دو سیگنال تشخیص می‌دهد و با خطای «This browser or app may not be secure» یا `403 disallowed_useragent` می‌بندد:

1. **User-Agent حاوی توکن `; wv)` یا `Version/4.0`** — نشانهٔ رسمی WebView در UA.
2. **هدر `X-Requested-With: <package>`** — اندروید این هدر را به *تمام* درخواست‌های WebView می‌چسباند. کرومیوم قصد حذف پلتفرمی آن را داشت اما این حذف رسماً **لغو شد** و هدر همچنان روی همهٔ درخواست‌ها ارسال می‌شود (سند رسمی توسعه‌دهندگان اندروید، فوریه ۲۰۲۳ + به‌روزرسانی بعدی کروم‌استاتوس).

## راه‌حل چهارلایه

### لایهٔ ۱ — UA پاک و هم‌نسخه (`UserAgentPolicy`)

- UA موبایل = UA پیش‌فرض واقعی WebView دستگاه با حذف `; wv)` / `; wv;` / `Version/4.0 ` (رفع مستقیم `disallowed_useragent`).
- UA دسکتاپ = قالب دسکتاپ با **نسخهٔ Chrome استخراج‌شده از موتور زندهٔ دستگاه** (`chromeMajorOf`): قبلاً ۱۳۱ سخت‌کد بود که کهنه می‌شد و عدم‌تطابق نسخه بین حالت موبایل/دسکتاپ ردپای میداد؛ حالا هر دو حالت همیشه نسخهٔ یکسانی گزارش می‌کنند.
- Fallback فقط در صورت غیرقابل‌پارس بودن UA سیستمی (رشتهٔ ثابت Chrome/131).

### لایهٔ ۲ — حذف `X-Requested-With` با API رسمی (`TrustedSigninHeaders`)

- اندرویداکس‌وب‌کیت **1.19.0-alpha04** (منتشرشده ۲۰۲۶-۱۲-۱۶) اولین API رسمی برای حذف هدرهای درخواست WebView را اضافه کرد: `WebViewCompat#addHeaderInterceptor(WebView, RequestMatcher, HeaderInterceptor)`.
- برای هر WebView تازه (عادی، پاپ‌آپ OAuth، ناشناس) دقیقاً یک‌بار و پیش از اولین بارگذاری صفحه، در `WebViewConfigurator.configure()` ثبت می‌شود با `RequestMatcher.forAnyUrl()` و interceptorی که فقط `setHeaderRemoved("X-Requested-With")` برمی‌گرداند.
- ویژگی‌های کلیدی پیاده‌سازی:
  - **بدون استثنا و thread-safe**: مستند API هشدار می‌دهد استثنای ناگرفته در `interceptRequest` کل برنامه را crash می‌کند؛ interceptor ما ثابت است و هیچ parse/IO انجام نمی‌دهد.
  - **fail-open**: روی موتارهای WebView بدون پشتیبانی (`WebViewFeature.HEADER_INTERCEPTOR`، انتشار تدریجی از ۲۰۲۷) هیچ کاری نمی‌کند؛ ورود همچنان از طریق لایهٔ ۱ پشتیبانی می‌شود.
  - **بدون حذف (remove) ثبت‌شده**: مستند توصیه می‌کند interceptorها هنگام ساخت ثبت و هرگز حذف نشوند (اثرِ add/remove فقط از بارگذاری سند بعدی شروع می‌شود)؛ چون به خودِ WebView گره خورده، با نابودی WebView آزاد می‌شود.
  - انوتیشن `@androidx.annotation.OptIn(markerClass = [ExperimentalHeaderInterceptor])` طبق الزام Lint (`UnsafeOptInUsageError`) — این انوتیشن جاوایی از `@OptIn` کاتلینی جدا است.
- **محدودیت صادقانه:** `Sec-*` و `Cookie` و `Host` و دیگر هدرهای ممنوعهٔ fetch-spec از طریق این API قابل تغییر نیستند (دستکاری می‌شود؛ `DNT` هم در فهرست ممنوعهٔ fetch-spec است و به همین دلیل فقط روی فریم اصلی با `loadUrl` اعمال می‌شود).

### لایهٔ ۳ — سپر ضدتبلیغ هرگز ورود را نمی‌شکند (`AdBlockerEngine`)

- `authWhitelistSuffixes` **قبل از همهٔ قواعد مسدودسازی** (حتی قبل از لیست EasyList ایمپورت‌شده) چک می‌شود و اکنون کل سطوح احراز هویت را پوشش می‌دهد:
  - گوگل: `google.com` (accounts/ogs/consent/www)، `gstatic.com`، `googleusercontent.com`، زیردامنه‌های لازم `googleapis.com` (oauth2/people-pa/play/content/www/fonts)، `youtube.com`، `ytimg.com`، `ggpht.com`.
  - X: `x.com`، `twitter.com`، `twimg.com`، `t.co`.
  - مایکروسافت (`login.microsoftonline.com`، `login.live.com`، `live.com`، `msftauth.net`، `msauth.net`)، متا (`facebook.com`، `connect.facebook.net`، `fbcdn.net`)، اپل، گیت‌هاب، دیسکورد، و چالش‌های ضدبات (reCAPTCHA/hCaptcha/Cloudflare).
- **دانه‌بندی عمدی:** به‌جای سفیدکردن کل `googleapis.com`، فقط زیردامنه‌های لازم لیست شده‌اند تا `imasdk.googleapis.com` (SDK تبلیغات ویدیویی IMA) همچنان قابل‌مسدودسازی بماند.
- **اصلاح ترتیب ارزیابی:** توقف سپر یک سایت (`isSiteWhitelisted`) و قواعد استثنای `@@` کاربر اکنون *قبل از* موتور لیست ایمپورت‌شده چک می‌شوند؛ قبلاً لیست ایمپورتی بر خلاف سمانتیک مستند پیوز و استثناهای کاربر اولویت می‌گرفت.
- مسدودساز ریدایرکت (`shouldBlockAdRedirect`) هم از همان سفیدفهرست استفاده می‌کند، پس ریدایرکت‌های ورود (`accounts.google.com/o/oauth2/auth`، `x.com/i/flow/login`) هرگز مسدود نمی‌شوند.

### لایهٔ ۴ — مرئی‌سازی اسکیم‌های OAuth در مانیفست

- در اندروید ۱۱+ `resolveActivity` برای برنامه‌هایی که در `<queries>` مانیفست دیده نشوند `null` برمی‌گرداند؛ در نتیجه لینک‌های بازگشت `myapp://oauth2/…` بی‌صدا حذف می‌شدند.
- `<data android:scheme="*" />` (وایلدکارد رسمی و مجاز طبق مستند Package Visibility) در کنار `ACTION_VIEW` + `CATEGORY_BROWSABLE` مرئی‌سازی همهٔ برنامه‌های قابل‌فراخوانی از وب را تضمین می‌کند — بدون نیاز به مجوز `QUERY_ALL_PACKAGES`.

## وابستگی‌ها و تنظیمات مرتبط از قبل موجود (بازبینی‌شده در این نوبت)

- کوکی‌های شخص ثالث در تب‌های عادی فعال‌اند (`CookieManager.setAcceptThirdPartyCookies` — پیش‌نیاز ورود گوگل).
- `setSupportMultipleWindows(true)` + `onCreateWindow` ← پاپ‌آپ‌های OAuth و Sign-in with Google.
- `domStorageEnabled`، `safeBrowsingEnabled`، Safe Browsing گوگل روشن.
- `javaScriptCanOpenWindowsAutomatically = false` (بلاکر پاپ‌آپ) ولی پاپ‌آپ‌های دارای ژست کاربر (ورود) به `onCreateWindow` می‌رسند.
- دانلودر رسانه از همان `resolveUserAgent` و همان کوکی‌های نمایه استفاده می‌کند تا downloadهای احراز‌هویت‌شده هم‌خوان با مرور باشند.

## شواهد تست (`engine/TrustedSigninPolicyTest.kt`، ۸ تست)

1. `x twitter and google login surfaces are never blocked` — ۱۱ سطح ورود هرگز مسدود نمی‌شوند.
2. `imported filter list cannot break google or x login surfaces` — حتی با `||x.com^` و `||accounts.google.com^` در لیست ایمپورت‌شده؛ doubleclick و IMA همچنان مسدود می‌مانند.
3. `per-site shield pause overrides the imported filter list`.
4. `user exception rule overrides the imported filter list`.
5. `redirect blocker never breaks google or x login redirects`.
6. `trust header updates remove only the webview fingerprint header` — فقط `X-Requested-With` حذف می‌شود.
7. `user agent helpers parse and fall back consistently`.
8. `mobile and desktop agents share the same chromium major version`.

## مرزهای صادقانه

- حذف `X-Requested-With` منوط به پشتیبانی موتور WebView دستگاه است (تدریجی از ۲۰۲۷)؛ قبل از آن، UA پاک حامل سازگاری ورود است — همان راه‌حلی که مرورگرهای شناخته‌شدهٔ WebViewمحور به کار می‌برند.
- تست واقعی ورود گوگل/X به حساب کاربری روی دستگاه فیزیکی در سندباکس ممکن نیست؛ این لایه با تست‌های واحد، بیلد تأییدشده و بازبینی کد مستند شده است.
- محتوای پشت DRM و ورود اجباری (Netflix، و غیره) از محدودهٔ مرورگر است و رویکرد تغییر نمی‌کند.
