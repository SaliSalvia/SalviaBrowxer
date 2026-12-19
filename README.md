# SalviaBrowxer

مرورگر اندرویدی امن، سریع و فوق‌حرفه‌ای مبتنی بر موتور کرومیوم (Chromium WebView) با رابط کاربری کیهانی تیره، مسدودکننده تبلیغات و ردیاب‌ها، حالت ناشناس (Incognito)، اسکریپت‌های کاربر (UserScripts)، ابزارهای پیشرفته توسعه‌دهندگان (DevTools) و حباب شناور مغناطیسی تشخیص و دانلود مدیا.

**موتور مرورگر:** این برنامه فقط از **Android System WebView** استفاده می‌کند؛ فورک Chromium و GeckoView در آن وجود ندارد. ادعاهای این سند به کد و تست همین مخزن محدود است.

---

## 📥 دانلود

<table>
<thead>
<tr><th>سیستم‌عامل</th><th>دانلود</th></tr>
</thead>
<tbody>
<tr><td>اندروید</td><td><a href="https://github.com/SaliSalvia/SalviaBrowxer/releases/latest/download/SalviaBrowxer-release.apk"><img src="https://img.shields.io/badge/APK-SalviaBrowxer-1a7f37?logo=android&logoColor=white" alt="SalviaBrowxer APK"></a></td></tr>
</tbody>
</table>

فایل بالا با کلید امضای رسمی مخزن امضا شده است و این لینک همیشه **آخرین نسخهٔ پایدار** را از [بخش Releases](https://github.com/SaliSalvia/SalviaBrowxer/releases) دانلود می‌کند؛ نیازمند اندروید ۷ به بالا است.

## ویژگی‌های اصلی

- **موتور کرومیوم با اعتماد کامل ورود (Trusted Sign-In)**: تجربه‌ای مثل کروم برای ورود به حساب گوگل، X و همهٔ سایت‌ها — User-Agent استاندارد کروم (بدون توکن محدودکننده `wv`، با نسخهٔ Chrome هماهنگ با موتور WebView دستگاه حتی در حالت دسکتاپ)، کوکی‌های شخص ثالث فعال، پنجره‌های OAuth و پاپ‌آپ‌ها. لایهٔ اعتماد شامل موارد زیر است:
  - حذف هدر اثرانگشت `X-Requested-With` از تمام درخواست‌ها با API رسمی `WebViewCompat#addHeaderInterceptor` (اندرویداکس‌وب‌کیت 1.19): گوگل و X با این هدر WebView تعبیه‌شده را تشخیص داده و ورود را می‌بندند؛ روی موتورهای WebView قدیمی‌تر این لایه بی‌صدا غیرفعال می‌شود و سازگاری ورود از طریق UA پاک (که خطای `disallowed_useragent` را رفع می‌کند) تأمین می‌شود.
  - سپر ضدتبلیغ هرگز سطوح احراز هویت را نمی‌بندد: `accounts.google.com`، `ogs.google.com` (دکمهٔ Sign in with Google)، `consent.google.com`، `x.com`/`twitter.com`/`twimg.com`، مایکروسافت، متا، اپل، گیت‌هاب، دیسکورد و چالش‌های reCAPTCHA/hCaptcha/Cloudflare — حتی اگر کاربر لیست EasyList ایمپورت کرده باشد.
  - توقف سپر برای یک سایت و قواعد استثنای `@@` کاربر بر لیست‌های ایمپورت‌شده اولویت دارند.
  - لینک‌های بازگشت OAuth با اسکیم دلخواه (`myapp://…`) در مانیفست مرئی شده‌اند تا روی اندروید ۱۱+ به برنامهٔ مقصد برسند به‌جای حذف بی‌صدا.
- **موتور تشخیص و دانلود مدیای پیشرفته + حباب شناور مغناطیسی (سطح InShot Video Downloader)**:
  - حباب با لمس طولانی قابل جابجایی است و هنگام رها شدن به صورت مغناطیسی به نزدیک‌ترین لبه صفحه می‌چسبد.
  - تشخیص URLهای مستقیم مدیا با هوک‌های زودهنگام `fetch()` و `XMLHttpRequest`، اسکن عناصر HTML5، داده‌های `JSON-LD` و `OpenGraph`؛ پردازش manifestهای **HLS (`.m3u8`)** و **MPEG-DASH (`.mpd`)** نیز حفظ شده است.
  - ارجاع‌های داخلی پلیرهای `blob:` / MSE و جریان‌های `MediaStream` بدون منبع مستقیم HTTP(S)، به‌صورت «مرجع غیرقابل دانلود» نمایش داده می‌شوند؛ برنامه بافر MSE را بازسازی نمی‌کند و محدودیت‌های DRM را دور نمی‌زند. اگر یک URL مستقیم HTTP(S) جداگانه شناسایی شود، همان منبع مستقل می‌تواند در فهرست دانلود نمایش داده شود.
  - پشتیبانی موجود از استریم‌های **MP4، HLS (با رمزگشایی AES-128 و ترک صدای مجزا)، و MPEG-DASH** حفظ شده است؛ تبدیل بومی HLS/DASH به فایل استاندارد **MP4** از طریق `MediaExtractor` و `MediaMuxer` اندروید انجام می‌شود.
  - دانلودر چندرشته‌ای (۴ پارت هم‌زمان با HTTP `Range`) به همراه **Pause / Resume واقعی**، نمایش سرعت لحظه‌ای و حذف خودکار کلیپ‌های تبلیغاتی پیش از ویدیو (مانند تبلیغات ۵ ثانیه‌ای) و اولویت‌بندی ویدیوی اصلی صفحه.
  - استخراج اختصاصی مدیای عمومی صفحات پست (سطح سومِ تشخیص مدیا، در کنار DOM و هوک شبکه): **اینستاگرام، تیک‌تاک، X (توییتر)، Reddit، فیس‌بوک، Vimeo، Dailymotion، آپارات، SoundCloud، پین‌ترست، Twitch (clip/VOD)، Imgur، Streamable، VK و OK.ru** — تنها محتوای عمومی و قابل‌تأیید، با پاس‌دادن URLها از همان سانیتایزر و سیاست‌های redirect/cookie موتور تشخیص؛ بدون دور زدن ورود، محتوای خصوصی یا DRM. برای Twitch که پخش را در سمت کلاینت و پشت توکن GraphQL رندر می‌کند، فقط شواهد سمت سرور صفحه ارتقا می‌یابند و مسیر اصلی همان هوک زنده شبکه هنگام پخش است.
  - **موتور عمومی «تقریباً همه سایت‌ها» (سطح InShot Video Downloader)**: اسکن درون‌صفحه‌ای بدون fetch اضافه، URLهای رسانه‌ای داخل HTML صفحه (پیکربندی پلیرهای jwplayer / Video.js / Flowplayer، JSON هیدریشن `__NEXT_DATA__` / `initial-state` / `__PWS_DATA__`، پلیر Kaltura با ساخت playManifest عمومی و جست‌وجوی کلید–مقدار) را می‌یابد و از همان pipeline تأیید (probe MIME / بسط manifest) عبور می‌دهد؛ دکمهٔ «اسکن عمیق» این لایه را برای هر صفحهٔ http(s) با یک fetch صفحه فعال می‌کند.
- **سپر ضدتبلیغ چندلایه با سینتکس سازگار EasyList / AdBlock Plus**:
  - پشتیبانی از سینتکس **EasyList / AdBlock Plus** (`||domain^`، `@@||domain^`، `##selector` و وایلدکارد `*`)، مسدودسازی اسکریپت‌های ماینر ارز دیجیتال (Crypto-miners)، و مسدودسازی ریدایرکت‌ها و پاپ‌آپ‌های تبلیغاتی (`window.open` و `shouldOverrideUrlLoading`).
  - پاک‌سازی زنده DOM با `MutationObserver` و حذف لایه‌های شفاف کلیک‌دزدی (Clickjacking overlays).
  - کلید توقف/فعال‌سازی سپر برای هر سایت به‌صورت مجزا در منوی امنیت آدرس‌بار، ضمن حفظ لیست سفید ورود به Gmail و OAuth.
  - **محدودیت صادقانه:** سینتکس EasyList/ABP پذیرفته می‌شود، اما هیچ فهرست فیلتری همراه برنامه نیست و به‌روزرسانی فهرست انجام نمی‌شود؛ موتور داخلی با فهرست دامنه/الگو و قواعد سفارشی خود کار می‌کند.
- **بهینه‌سازی مصرف رم و کارایی (Tab Hibernation & Zero-GC Buffers)**:
  - توقف خودکار تب‌های پس‌زمینه (`onPause`) و خواب زمستانی هوشمند تب‌های کم‌کاربرد (ذخیره وضعیت ناوبری و آزادسازی موتور Chromium WebView برای نگهداشت حداکثر ۲ تا ۳ تب فعال در رم و بازیابی فوری هنگام بازگشت) به همراه واکنش به رویداد `onTrimMemory`.
  - بافرگذاری سبک لاگ‌های شبکه و کنسول و تزریق رویدادمحور (`MutationObserver`) برای پیمایش روان و مصرف حداقل CPU و حافظه.
- **سیستم اسکریپت‌های کاربر (UserScripts) — نه WebExtensions کامل**:
  - APIهای WebExtension فایرفاکس (manifest، background، popup) پیاده‌سازی نشده‌اند؛ این بخش فقط `.user.js` و JS/CSS سفارشی است، هرچند در رابط کاربری «افزونه» نامیده می‌شود.
  - شامل ۶ افزونه پیش‌فرض (*Dark Reader Pro*، *uBlock Script Shield*، *Video Ad Auto-Skipper*، *Force Copy*، *Video Speed Controller*، *JSON Formatter Pro*) و امکان ساخت افزونه سفارشی با JS و CSS.
- **ابزارهای توسعه‌دهندگان (DevTools)**:
  - کنسول جاوااسکریپت با REPL تعاملی، مانیتور شبکه (Network)، بازرس HTML DOM و متا تگ‌ها، و نمایشگر کوکی‌ها و `localStorage` / `sessionStorage`.
- **تنظیمات کامل و صفحه اصلی قابل تنظیم**: صفحه اصلی سفارشی (از دکمهٔ خانه و گزینهٔ شروع)، بزرگنمایی متن ۵۰–۲۰۰٪، سخت‌سازی تب ناشناس (جلوگیری از اسکرین‌شات و پنهان‌سازی از Recents)، تنظیم مرورگر پیش‌فرض، جست‌وجوی صوتی از صفحه شروع، جست‌وجو در تب‌ها، و چاپ/ذخیرهٔ صفحه به PDF از منوی مرورگر.

---

## ساخت خودکار APK در GitHub Actions

این مخزن دارای ورکفلو آماده در مسیر `.github/workflows/build-apk.yml` است که با هر `push` به شاخه‌های `main`، `master` و `freebuff/**`، اجرای دستی (`workflow_dispatch`)، یا ثبت تگ نسخه (`v2.1.1`) به صورت خودکار روی **JDK 21** (همراه با Android SDK Platform 37.1/36.1 و Build-Tools 36.1.0) اجرا می‌شود:

1. **دروازهٔ نسخه:** در آغاز اجرا `versionCode` و `versionName` از `app/build.gradle.kts` خوانده می‌شوند؛ اگر اجرا روی تگ باشد و نام تگ دقیقاً `v<versionName>` نباشد، اجرا پیش از هر ساخت با خطا متوقف می‌شود تا نام Release و شمارهٔ نسخهٔ داخلی APK هرگز از هم جدا نیفتند (همان الگوی SalviaVPN).
2. تست‌های واحد (`:app:testDebugUnitTest`)، تحلیل استاتیک (detekt و ktlint)، پوشش Kover و Android Lint اجرا می‌شوند و فایل نصب اندروید (`SalviaBrowxer-debug.apk`) در **Actions → Artifacts** قرار می‌گیرد.
3. در اجرای روی تگ، نسخهٔ Release با کلید امضای مخزن ساخته می‌شود؛ امضای آن با `apksigner` اعتبارسنجی و `versionCode`/`versionName` درون APK با `app/build.gradle.kts` تطبیق داده می‌شود.
4. در پایان یک **GitHub Release** با عنوان «SalviaBrowxer x.y.z» منتشر می‌شود که فقط فایل `SalviaBrowxer-release.apk` (امضاشده) در آن پیوست شده و متن آن جدول دانلود همین README است (تولیدش با `tools/release-notes.sh`).

### فرآیند انتشار نسخهٔ جدید (همان الگوی SalviaVPN)

1. `versionCode` و `versionName` را در `app/build.gradle.kts` از طریق یک PR با عنوان `chore(release): prepare SalviaBrowxer X.Y.Z` افزایش دهید و پس از سبزشدن CI در `main` ادغام کنید.
2. تگ متناظر را بزنید و پوش کنید:

   ```bash
   git checkout main && git pull
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```

3. ورکفلو ساخت، امضا، اعتبارسنجی (`apksigner` + تطبیق `versionCode`/`versionName` درون APK) و انتشار را به‌صورت خودکار انجام می‌دهد؛ لینک دانلود مستقیم در بخش «دانلود» بالای همین سند همیشه آخرین نسخهٔ پایدار را می‌گیرد.

### کلیدهای لازم برای امضای Release

اجرای روی تگ به سه Secret زیر در **Settings → Secrets and variables → Actions** نیاز دارد؛ بدون آن‌ها اجرا پیش از انتشار متوقف می‌شود:
- `RELEASE_KEYSTORE_BASE64`: خروجی Base64 فایل keystore امضا
- `STORE_PASSWORD`: رمز keystore
- `KEY_PASSWORD`: رمز کلید (`upload`)

---

## ساخت محلی (Local Build)

### پیش‌نیازها
- **JDK 21**: تست‌های واحد با Robolectric روی Android SDK 36 اجرا می‌شوند و این سندباکس به Java 21 نیاز دارد (Gradle 9.3.1 و AGP 9.1.1 نیز روی JDK 21 اجرا می‌شوند).
- **Android SDK**: `platforms;android-37.0` و `build-tools;37.0.0` (هم‌راستا با `compileSdk` پروژه)
- **Gradle 9.3.1**: wrapper در مخزن موجود است (`./gradlew`) و checksum توزیع در `gradle/wrapper/gradle-wrapper.properties` ثبت شده؛ نیازی به نصب جداگانه Gradle نیست.

پیکربندی امضای `debugConfig` فایل `debug.keystore` را در ریشه پروژه می‌خواند؛ پیش از اولین ساخت آن را بسازید:

```bash
keytool -genkey -v -keystore debug.keystore -storepass android \
  -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

سپس تست‌ها و فایل نصب را بسازید:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

فایل خروجی در مسیر `app/build/outputs/apk/debug/app-debug.apk` تولید می‌شود.

برای ساخت نسخه Release امضاشده، فایل `my-upload-key.jks` را با کلید (`alias`) به نام `upload` در ریشه پروژه قرار دهید و رمزها را به‌صورت متغیر محیطی تنظیم کنید:

```bash
STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

خروجی: `app/build/outputs/apk/release/app-release.apk`
