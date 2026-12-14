# وابستگی‌ها (DEPENDENCIES)

**بازبینی:** 2026-12-10 — منبع نسخه‌ها: `gradle/libs.versions.toml`

## قاعده

هر وابستگی باید دلیل، مجوز و سازگاری با `minSdk 24` / `targetSdk 36` داشته باشد. وابستگی‌های فقط-GMS پذیرفته نمی‌شوند؛ برنامه باید بدون Google Play Services اجرا شود. نسخه‌های کتابخانه‌ها از Version Catalog خوانده می‌شوند تا وابستگی‌های هم‌خانواده از یک نسخهٔ واحد استفاده کنند.

## وابستگی‌های فعال

| وابستگی | نسخه | دلیل | مجوز |
|---|---:|---|---|
| `androidx.core:core-ktx` | 1.18.0 | افزونه‌های Kotlin برای Android Core | Apache-2.0 |
| `androidx.activity:activity-compose` | 1.13.0 | میزبان Compose و Activity Result APIs | Apache-2.0 |
| `androidx.lifecycle:lifecycle-runtime-ktx` / `runtime-compose` / `viewmodel-compose` | 2.11.1 | چرخهٔ عمر، `viewModelScope` و اتصال ViewModel به Compose | Apache-2.0 |
| `androidx.compose:compose-bom` | 2026.12.00 | هم‌ترازی نسخه‌های Compose | Apache-2.0 |
| `androidx.compose.ui` / `ui-graphics` / `ui-tooling*` | BOM | UI، گرافیک و پیش‌نمایش | Apache-2.0 |
| `androidx.compose.material3` و Material Icons | BOM | اجزای Material 3 و آیکون‌ها | Apache-2.0 |
| `androidx.webkit:webkit` | 1.18.0 | Multi-Profile، Document Start Scripts و APIهای امنیتی WebView | Apache-2.0 |
| `androidx.work:work-runtime-ktx` | 2.12.0 | اجرای پایدار کارهای دانلود | Apache-2.0 |
| `androidx.room:room-runtime` / `room-ktx` / `room-compiler` | 2.8.5 | پایگاه دادهٔ محلی و پردازش Schema با KSP | Apache-2.0 |
| `androidx.datastore:datastore-preferences` | 1.3.0 | ذخیرهٔ تنظیمات برنامه | Apache-2.0 |
| `androidx.swiperefreshlayout:swiperefreshlayout` | 1.2.0 | Pull-to-refresh در WebView | Apache-2.0 |
| `com.squareup.okhttp3:okhttp` | 5.5.1 | Probe مدیا، درخواست‌های شبکه و دانلود | Apache-2.0 |
| `io.coil-kt:coil-compose` | 2.7.0 | Favicon و تصاویر | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` / `-core` | 1.11.0 | هم‌روندی | Apache-2.0 |
| `com.google.devtools.ksp` | 2.3.14 | پردازش کد Room | Apache-2.0 |

## وابستگی‌های فقط تست

| وابستگی | نسخه | دلیل | مجوز |
|---|---:|---|---|
| `junit:junit` | 4.13.2 | تست JVM | EPL-1.0 |
| `org.robolectric:robolectric` | 4.18.1 | اجرای تست‌های Android روی JVM | MIT |
| `com.squareup.okhttp3:mockwebserver` | 5.5.1 | سرور ساختگی؛ هم‌نسخه با OkHttp اصلی | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | 1.11.0 | تست coroutine | Apache-2.0 |
| `androidx.test:core` / `runner` / `ext:junit` / `espresso-core` | 1.6.1 / 1.6.2 / 1.3.0 / 3.7.0 | تست AndroidX و instrumentation | Apache-2.0 |
| `androidx.work:work-testing` | 2.12.0 | تست scheduler | Apache-2.0 |
| `androidx.compose.ui:ui-test-junit4` / `ui-test-manifest` | BOM | تست Compose | Apache-2.0 |

## وابستگی‌های فقط Debug

| وابستگی | نسخه | دلیل | مجوز |
|---|---:|---|---|
| `com.squareup.leakcanary:leakcanary-android` | 2.14 | شناسایی نشت حافظه در Debug؛ وارد APK انتشار نمی‌شود | Apache-2.0 |

## وابستگی‌های غیرفعال

موارد زیر در فایل Gradle کامنت شده‌اند، resolve نمی‌شوند و در APK نیستند:

`accompanist-permissions`، `androidx.camera:*`، `play-services-location`، `retrofit`، `converter-moshi`، `moshi-kotlin`، `moshi-kotlin-codegen`، `logging-interceptor`، `androidx.navigation:navigation-compose`، `androidx.credentials` و `googleid`.

**قاعده GMS:** هرگاه وابستگی Google Play Services فعال شود، باید جایگزین قابل استفادهٔ بدون GMS داشته باشد و رفتار F-Droid و Incognito نیز آزموده شود.

## کنترل نسخه و سازگاری

- نسخهٔ `mockwebserver` از همان Version Catalog reference نسخهٔ `okhttp` استفاده می‌کند؛ در نتیجه این دو از هم جدا نمی‌شوند.
- `activity-compose` به نسخهٔ پایدار 1.13.0 هم‌تراز شده است؛ نسخهٔ 1.14 در زمان بازبینی هنوز کانال Alpha بود.
- CI علاوه بر Unit Tests، Detekt، KtLint و Android Lint، وظیفهٔ `minifyReleaseWithR8` را هم روی PR اجرا می‌کند و با `dependencyInsight` نسخهٔ resolve‌شدهٔ Activity Compose را ثبت می‌کند.
- Detekt 1.23.8 در CI واقعاً اجرا می‌شود؛ با این حال نسخهٔ مرجع آن برای Kotlin 2.0.21 / Gradle 8.12.1 / AGP 8.8.1 ساخته شده است، نه toolchain فعلی. نسخهٔ 2.0.0-alpha.7 با toolchain فعلی هم‌خوان است اما هنوز Alpha است و مهاجرت به آن مستلزم تبدیل baseline قدیمی و بازبینی تغییرات قواعد است. در این اصلاح hotfix، نسخهٔ پایدار فعلی حفظ شده و عدم تطابق به‌صورت آشکار ثبت شده است.

## صف بازبینی

| مورد | وضعیت |
|---|---|
| Compose BOM 2026.12.00 و API 37.1 | ارتقا شده؛ تست کامل RTL و دستگاه واقعی همچنان لازم است |
| OkHttp و MockWebServer 5.5.1 | هم‌نسخه شده‌اند؛ تست یکپارچهٔ redirect/probe/download باید در CI سبز بماند |
| Detekt 2.0 | ارتقا عمداً به تعویق افتاده تا نسخهٔ stable منتشر و baseline با فرمت جدید مهاجرت داده شود |
| Kover | گزارش تولید می‌کند؛ آستانهٔ پوشش هنوز تعریف نشده است |
