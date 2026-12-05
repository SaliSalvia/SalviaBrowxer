# SalviaBrowxer — اجرای اندازه‌گیری روی دستگاه (run-on-device)

**هدف:** پر کردن `docs/perf/baseline-*.json` و gate‌های عملکرد در `docs/COMPLETENESS.md`. هیچ‌کدام از این اندازه‌گیری‌ها در محیط cloud قابل اجرا نیست؛ این اسکریپت را روی گوشی/امولاتور خود اجرا کنید.

## پیش‌نیاز

- JDK 21 + Android SDK (همان مسیرهای `tc/`) یا Android Studio.
- گوشی Android 8+ (پیشنهاد: یک low-end 2–3GB و یک mid-range 6GB).
- `adb` در PATH، گوشی با USB debugging.
- Chrome / Firefox / DuckDuckGo نصب برای مقایسهٔ like-for-like.
- (اختیاری) Macrobenchmark module پس از W10.

## ۱. نصب APK

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# release (وقتی keystore موجود بود):
adb install -r app/build/outputs/apk/release/app-release.apk
```

## ۲. Cold start (هدف ≤700ms mid / ≤1.2s low)

```bash
# 5 بار تکرار، median + p95
for i in 1 2 3 4 5; do
  adb shell am force-stop com.salisalvia.salviabrowxer
  sleep 2
  adb shell am start -W -n com.salisalvia.salviabrowxer/.MainActivity | grep "TotalTime"
done
```

ثبت `TotalTime` (ms) در `baseline-*.json` → `cold_start_ms_*`.

## ۳. Jank (هدف ≤3% janky frames)

```bash
# باز کردن یک صفحهٔ سنگین، اسکرول ۳۰ ثانیه
adb shell dumpsys gfxinfo com.salisalvia.salviabrowxer reset
# ... اسکرول دستی ...
adb shell dumpsys gfxinfo com.salisalvia.salviabrowxer | grep -E "Janky frames|Total frames"
```

## ۴. حافظه (۱۰ تب، هدف ≤1.15× Chrome)

```bash
adb shell dumpsys meminfo com.salisalvia.salviabrowxer | grep -E "TOTAL|Native Heap|Dalvik Heap"
# همان را برای Chrome اجرا کنید و نسبت بگیرید.
```

## ۵. فیلتر-match p95 (هدف <1ms، نیاز به ≥100k rule)

فعلاً فهرست همراه نداریم؛ پس از X3 (bundle EasyList) این را با یک microbenchmark JVM روی دستگاه اندازه بگیرید. اسکریپت در `docs/perf/filter-match-bench.kt` (هنوز نوشته نشده — بخشی از X2).

## ۶. باتری (۳۰ دقیقه browse+download، هدف ≤Chrome+10%)

```bash
adb shell dumpsys batterystats --reset
# ۳۰ دقیقه استفادهٔ عادی
adb shell dumpsys batterystats com.salisalvia.salviabrowxer | grep -i "Estimated power"
```

## ۷. اندازهٔ APK (release)

```bash
ls -l app/build/outputs/apk/release/app-release.apk
# نیاز به keystore my-upload-key.jks (secret CI) یا ساخت محلی با debug signing.
```

## ۸. مقایسهٔ like-for-like با Chrome/Firefox/DDG

همان ۲۰ سایت (لیست در `docs/perf/sites-20.md`، هنوز نوشته نشده — بخشی از X1) را روی هر مرورگر باز کنید؛ cold start و TTFP را ثبت کنید. نتیجه در `docs/perf/comparison-<date>.md`.

## ۹. ثبت نتیجه

مقادیر را در `docs/perf/baseline-<date>.json` → `budgets.*.measured` قرار دهید و `status` را به `measured` تغییر دهید. هر claim «device-verified» باید به این فایل + تاریخ + دستگاه ارجاع دهد.

## محدودیت‌ها (صادقانه)

- هیچ‌کدام از این‌ها در محیط cloud قابل اجرا نیست؛ نتایج فقط پس از اجرای owner روی دستگاه معتبرند.
- بدون Macrobenchmark module (W10) اعداد cold start با `am start -W` تقریبی‌اند.
- Release APK بدون keystore قابل build نیست؛ CI یا keystore محلی لازم است.