# ADR 0002 — نام JS bridgeها و shim دوگانه

**تاریخ:** 2026-12-04 · **وضعیت:** پذیرفته‌شده، اجرا در PR جدا

## زمینه

دو bridge تزریق‌شده به صفحات با نام‌های قدیمی `NavaMediaBridge` و `NavaConsoleBridge` شناخته می‌شوند:

- `ui/components/WebViewContainer.kt` — `addJavascriptInterface(..., "NavaMediaBridge")` و `"NavaConsoleBridge"`.
- `engine/MediaSnifferEngine.kt` و `ui/BrowserViewModel.kt` — اسکریپت‌های تزریق‌شده با `window.NavaMediaBridge` / `window.NavaConsoleBridge` کار می‌کنند.

تغییر نام یک‌طرفه، اسکریپت‌های تزریق‌شده و صفحه‌هایی که از قبل بارگذاری شده‌اند را می‌شکند. قرارداد هسته (CORE-MEDIA-01/02، CORE-DEV-01) تضعیف این مسیرها را ممنوع می‌کند.

## تصمیم

1. در Wave 0 نام‌ها **تغییر نمی‌کنند** (ریسک بدون سود فوری).
2. هنگام تغییر نام، **shim دوگانه** الزامی است: همان شیء bridge با هر دو نام تزریق شود (`NavaMediaBridge` و `SalviaMediaBridge`؛ به همین شکل برای console) و هر دو نام در `proguard-rules.pro` و `-keepclassmembers @JavascriptInterface` پوشش داده شوند.
3. اسکریپت‌های تزریق‌شده باید هر دو نام را بخوانند: `window.SalviaMediaBridge || window.NavaMediaBridge`.
4. یک تست باید وجود هر دو نام را در اسکریپت‌های تزریق‌شده و در `addJavascriptInterface` تأیید کند.
5. **نام‌های storage تغییر نمی‌کنند:** `nava_browser_prefs` (DataStore)، `salvia_browser_db` (Room)، `site_permission_store_v1` (SharedPreferences).

## پیامدها

- بعد از دو نسخه پایدار با shim، حذف نام قدیمی یک PR جدا با بررسی مهاجرت است.
- هیچ داده کاربری (Bookmark/History/Download/Site permission) از تغییر نام آسیب نمی‌بیند.
