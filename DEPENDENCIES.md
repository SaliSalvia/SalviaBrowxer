# وابستگی‌ها (DEPENDENCIES)

**بازبینی:** 2026-12-04 — منبع نسخه‌ها: `gradle/libs.versions.toml`

## قاعده

هر وابستگی باید دلیل، مجوز و سازگاری با `minSdk 24` / `targetSdk 36` داشته باشد. وابستگی‌های فقط-GMS پذیرفته نمی‌شوند: برنامه باید بدون Google Play Services اجرا شود.

## وابستگی‌های فعال

| وابستگی | نسخه | دلیل | مجوز |
|---|---|---|---|
| `androidx.core:core-ktx` | 1.18.0 | پسوندهای Kotlin برای core | Apache-2.0 |
| `androidx.activity:activity-compose` | 1.10.1 | میزبان Compose و نتیجه‌های Activity | Apache-2.0 |
| `androidx.lifecycle:lifecycle-runtime-ktx` | 2.8.7 | چرخه عمر و `viewModelScope` | Apache-2.0 |
| `androidx.lifecycle:lifecycle-runtime-compose` | 2.8.7 | `collectAsStateWithLifecycle` | Apache-2.0 |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | 2.8.7 | `viewModel()` در Compose | Apache-2.0 |
| `androidx.compose:compose-bom` | 2024.09.00 | هم‌ترازی نسخه‌های Compose | Apache-2.0 |
| `androidx.compose.ui` / `ui-graphics` / `ui-tooling*` | BOM | UI و پیش‌نمایش | Apache-2.0 |
| `androidx.compose.material3` | BOM | طراحی Material 3 | Apache-2.0 |
| `androidx.compose.material:material-icons-core` / `-extended` | BOM | آیکون‌های UI | Apache-2.0 |
| `androidx.webkit:webkit` | 1.18.0 | Multi-Profile، `DOCUMENT_START_SCRIPT`، APIهای امنیتی WebView | Apache-2.0 |
| `androidx.work:work-runtime-ktx` | 2.12.0 | دانلود پایدار در API 24–33 | Apache-2.0 |
| `androidx.room:room-runtime` / `room-ktx` / `room-compiler` (KSP) | 2.7.0 | تنها منبع پایدار داده (Bookmark/History/Download/Extension) | Apache-2.0 |
| `androidx.datastore:datastore-preferences` | 1.1.7 | تنظیمات (`nava_browser_prefs` — نام حفظ شده) | Apache-2.0 |
| `androidx.swiperefreshlayout` | 1.1.0 | Pull-to-refresh | Apache-2.0 |
| `com.squareup.okhttp3:okhttp` | 4.10.0 | Probe مدیا و دانلود (تنها مصرف‌کننده شبکه در اپ) | Apache-2.0 |
| `io.coil-kt:coil-compose` | 2.7.0 | favicon و تصاویر | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` / `-core` | 1.10.2 | هم‌روندی | Apache-2.0 |
| `com.google.devtools.ksp` | 2.3.6 | پردازش Room | Apache-2.0 |

## وابستگی‌های فقط تست

| وابستگی | نسخه | دلیل | مجوز |
|---|---|---|---|
| `junit:junit` | 4.13.2 | تست JVM | EPL-1.0 |
| `org.robolectric:robolectric` | 4.16.1 | اجرای تست‌های Android روی JVM | MIT |
| `com.squareup.okhttp3:mockwebserver` | 4.10.0 | سرور ساختگی برای probe/redirect | Apache-2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | 1.10.2 | تست coroutine | Apache-2.0 |
| `androidx.test:core` / `runner` / `ext:junit` / `espresso-core` | 1.6.1 / 1.6.2 / 1.3.0 / 3.7.0 | تست AndroidX و instrumentation | Apache-2.0 |
| `androidx.work:work-testing` | 2.12.0 | تست scheduler | Apache-2.0 |
| `androidx.compose.ui:ui-test-junit4` / `ui-test-manifest` | BOM | تست Compose | Apache-2.0 |

## وابستگی‌های غیرفعال (کامنت‌شده در `app/build.gradle.kts`)

این‌ها دانلود نمی‌شوند و در APK نیستند؛ فقط برای آینده نگه داشته شده‌اند:

`accompanist-permissions`، `androidx.camera:*` (CameraX 1.5.0)، `play-services-location` (GMS)، `retrofit` + `converter-moshi`، `moshi-kotlin`/`kotlinx-codegen`، `logging-interceptor`، `androidx.navigation:navigation-compose`، `androidx.credentials` / `googleid` (GMS).

**قاعده GMS:** اگر روزی `play-services-location`، `credentials-play-services` یا `googleid` فعال شد، باید هم‌ارز بدون-GMS (مثلاً LocationManager و Credential Manager با providerهای غیر-GMS) داشته باشد و در Incognito/F-Droid قابل استفاده بماند.

## صف ارتقا

| مورد | وضعیت |
|---|---|
| OkHttp 4.10.0 → آخرین stable | ❌ PR جدا؛ تغییر major (4.x→5.x) باید با تأیید رفتار probe/redirect/download و `mockwebserver` هم‌نسخه انجام شود |
| Compose BOM 2024.09.00 → آخرین stable | ❌ PR جدا؛ تنها با تست کامل Compose و RTL |
| Kover (report بدون threshold) | ❌ PR جدا |
| ktlint + detekt (baseline) | ❌ PR جدا |
