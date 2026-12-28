<div align="center">

# SalviaBrowxer
### Native Android Browser & Media Detection Engine

**A multi-tab browser built on Android System WebView with a real media-sniffing engine, a multi-connection download manager, and privacy-first tooling.**

[![Release](https://img.shields.io/github/v/release/SaliSalvia/SalviaBrowxer?label=Release&color=2da44e)](https://github.com/SaliSalvia/SalviaBrowxer/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/SaliSalvia/SalviaBrowxer/build-apk.yml?branch=main&label=Build)](https://github.com/SaliSalvia/SalviaBrowxer/actions/workflows/build-apk.yml)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Native-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![License](https://img.shields.io/badge/License-MIT-0A7F5A)

[Download the latest stable APK](https://github.com/SaliSalvia/SalviaBrowxer/releases/latest/download/SalviaBrowxer-release.apk) · [All releases](https://github.com/SaliSalvia/SalviaBrowxer/releases)

</div>

---

## What is this?

**SalviaBrowxer** is a native Android browser that combines everyday web browsing with a serious media detection and download engine. The focus is on true multi-tab state management, per-site permission control, privacy, and detecting the real media source behind dynamic pages (HLS / DASH / direct MP4).

> **Rendering engine:** Android System WebView. This project is an independent browser — not a Chromium or GeckoView fork. Engine features depend on the WebView installed on the device.

## Highlights

### Browser
- Real multi-tab browsing with state preservation and LRU hibernation of background tabs
- Private tabs with WebView profile isolation (within Android's capabilities)
- Mobile / desktop User-Agent switching, bookmarks, history and address-bar suggestions
- Choice of search engine; ad-host and tracker blocking with manageable rules
- Find-in-page, file uploads, site permissions (camera / mic / location)
- SSL certificate warnings, HTTP authentication, print-to-PDF
- Split-window and picture-in-picture where the OS supports it

### Media Sniffer
- Network request inspection and media URL detection
- DOM scanning of HTML5 elements
- JSON-LD and Open Graph metadata analysis
- HLS (`m3u8`) and MPEG-DASH (`mpd`) manifest recognition
- Quality selection when a direct downloadable URL is available

### Download Manager
- Multi-connection queue with HTTP Range requests
- Pause / resume / cancel / retry, live speed and ETA
- Direct stream support plus documented HLS/DASH formats
- Protected folder with PBKDF2-derived key and throttled lockout after failed attempts

### Honest boundaries
`blob:` sources, MSE buffers and MediaStream flows do not necessarily expose a direct download URL — the app never advertises them as downloadable. This project is **not** designed to bypass DRM or access restrictions. Respecting copyright, site terms and local law is the user's responsibility.

## Tech stack

| Layer | Technology |
|---|---|
| UI | Kotlin, Jetpack Compose, Material 3 |
| Engine | Android System WebView |
| Media detection | JavaScript Bridge, network inspection, manifest analysis |
| Downloads | Foreground service, HTTP Range, job queue |
| Media processing | MediaExtractor, MediaMuxer |
| Storage | Local database + Android preferences |

## Install

1. Go to [Releases](https://github.com/SaliSalvia/SalviaBrowxer/releases)
2. Download the latest signed APK
3. Install it on Android 7.0+ (allow "install from trusted sources" if asked)

## Build from source

```bash
git clone https://github.com/SaliSalvia/SalviaBrowxer.git
cd SalviaBrowxer
./gradlew assembleDebug
```

Signed release builds run through the repository's GitHub Actions workflow; the signing key is never committed.

## License

MIT — see [LICENSE](LICENSE). Third-party licenses are documented in [DEPENDENCIES.md](DEPENDENCIES.md).

---

<div dir="rtl">

# SalviaBrowxer
### مرورگر اندرویدی و موتور تشخیص و دریافت رسانه

**مرورگر چندتب مبتنی بر Android System WebView با مدیریت دانلود، تشخیص رسانه، حریم خصوصی و ابزارهای کاربردی وب.**

## معرفی

**SalviaBrowxer** یک مرورگر بومی اندروید است که تجربه مرور وب را با یک موتور تشخیص و مدیریت رسانه ترکیب می‌کند. تمرکز پروژه روی چندتب واقعی، کنترل دسترسی سایت‌ها، حریم خصوصی، مدیریت دانلود و تشخیص منبع اصلی رسانه در صفحات پویا (HLS / DASH / MP4 مستقیم) است.

**موتور رندر:** برنامه از Android System WebView استفاده می‌کند؛ این پروژه فورک مستقل Chromium یا GeckoView نیست و قابلیت‌های موتور رندر به WebView نصب‌شده روی دستگاه وابسته است.

## قابلیت‌ها

### مرورگر
- مرور چندتب با نگهداری وضعیت و خواباندن تب‌های غیرفعال (LRU)
- تب خصوصی با جداسازی پروفایل WebView
- تغییر User-Agent موبایل/دسکتاپ، نشانک‌ها، تاریخچه و پیشنهاد تکمیل آدرس
- انتخاب موتور جست‌وجو؛ مسدودسازی میزبان‌های تبلیغاتی و ردیاب با قواعد قابل مدیریت
- Find in Page، بارگذاری فایل، مجوزهای سایت، هشدارهای SSL، احراز هویت HTTP و ذخیره PDF
- پنجره چندگانه و تصویر در تصویر در حد پشتیبانی سیستم‌عامل

### موتور تشخیص رسانه
- مشاهده درخواست‌های شبکه و شناسایی URLهای رسانه‌ای
- اسکن DOM، بررسی JSON-LD و Open Graph
- شناسایی مانیفست‌های HLS (m3u8) و MPEG-DASH (mpd)
- انتخاب کیفیت در مواردی که URL مستقیم در دسترس است

### دانلود
- صف دانلود با چند اتصال هم‌زمان و درخواست‌های HTTP Range
- مکث، ادامه، لغو، تلاش مجدد، نمایش سرعت و زمان باقی‌مانده
- پوشه محافظت‌شده با مشتق‌سازی کلید PBKDF2 و قفل تدریجی

### مرزهای فنی و حقوقی
منابع `blob:` و بافرهای MSE لزوماً URL مستقیم قابل دانلود ندارند و برنامه آن‌ها را قابل دریافت معرفی نمی‌کند. این پروژه برای دور زدن DRM طراحی نشده و مسئولیت رعایت حقوق نشر و قوانین محلی با کاربر است.

## ساخت و اجرا

```bash
git clone https://github.com/SaliSalvia/SalviaBrowxer.git
cd SalviaBrowxer
./gradlew assembleDebug
```

برای نسخه Release و انتشار رسمی از Workflow مخزن استفاده کنید؛ کلید امضا هرگز در مخزن قرار نمی‌گیرد.

## مجوز

MIT — فایل [LICENSE](LICENSE) و مجوز کتابخانه‌های شخص ثالث در [DEPENDENCIES.md](DEPENDENCIES.md).

---

**طراحی و توسعه: [SaliSalvia](https://github.com/SaliSalvia)**

</div>
