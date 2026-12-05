# SalviaBrowxer — ماتریس کامل‌سازی (Completeness Matrix)

**متد (Part 2 §4):** هر بخش محصول یک ردیف؛ ده دروازه، هرکدام ✅/🟡/❌ + شاهد. بخش فقط وقتی **Complete** است که همهٔ ده دروازه ✅ باشند. هیچ بخشی الان Complete نیست.

**دروازه‌ها:** 1 پیاده‌سازی و دسترسی در UI · 2 تست (unit/UI/instrumented) · 3 fa/en + RTL تأیید · 4 دسترسی‌پذیری · 5 بودجهٔ عملکرد · 6 بررسی حریم‌خصوصی · 7 بررسی امنیت · 8 مستندات · 9 تأیید روی دستگاه · 10 حالت‌های شکست

**راهنما:** ✅ سبز · 🟡 ناقص · ❌ نیست · `—` نامرتبط

---

## ماتریس

| بخش | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | شاهد کلیدی |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Engine / page compat | ✅ | 🟡 | ✅ | 🟡 | 🟡 | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `WebViewContainer.kt`، `ExternalIntentPolicy`، `THREAT_MODEL.md` |
| Tabs / sessions | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `TabSessionRestoreTest` (۴) |
| Omnibox / navigation | ✅ | 🟡 | 🟡 | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `OmniboxSuggestionProviderTest` (جدید) |
| Library (bookmarks/history) | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | import/export Netscape+JSON |
| Media & downloads | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `ManifestSegmentPlanner`، AES-128 |
| Privacy / blocking | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `PRIVACY_NETWORK_CALLS.md`، GPC |
| Security / trust | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `THREAT_MODEL.md`، BridgeGuard |
| Extensions (userscripts) | 🟡 | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | پارسر metadata |
| Sync / credentials / backup | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | فقط skeleton `BackupManager` |
| Settings / site settings | ✅ | 🟡 | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | `PerSiteSettingsTest` (۸) |
| UX / onboarding | 🟡 | ❌ | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | onboarding ❌ |
| Accessibility / i18n | 🟡 | ❌ | 🟡 | ❌ | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | fa/en موجود، a11y test ❌ |
| Large screens / input | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | 🟡 | ❌ | ❌ | ❌ | هیچ adaptive layout |
| Performance | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | 🟡 | 🟡 | ❌ | ❌ | baseline در حال تکمیل |
| Release / distribution | 🟡 | ❌ | ✅ | 🟡 | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | release build مسدود (keystore) |
| Docs / community | ✅ | ❌ | ✅ | ❌ | ❌ | ✅ | 🟡 | 🟡 | ❌ | 🟡 | README صادق‌تر، LICENSE ❌ |
| Quality engineering | ✅ | 🟡 | ✅ | 🟡 | 🟡 | ✅ | 🟡 | 🟡 | ❌ | 🟡 | ۲۷۸ تست، ۰ instrumented |

---

## خلاصه

- **هیچ بخشی ۱۰/۱۰ نیست.** بالاترین‌ها (engine/tabs/omnibox/library/media/privacy/security/settings/quality) با ۴–۵ دروازهٔ باز (عملکرد، دستگاه، حالت‌های شکست) هستند.
- **Sync/credentials، large screens/input، performance** تقریباً از صفر شروع می‌شوند.
- **دروازهٔ ۹ (device-verified)** برای همهٔ بخش‌ها ❌ است — چون محیط بدون امولاتور/دستگاه است؛ این یک محدودیت محیطی است نه شکاف کد، اما طبق پرامپت باید با اسکریپت دستی پوشش داده شود (`docs/manual-tests/`).

---

## شاهد‌های کلیدی

- تست‌ها: ۲۷۸ JVM pass · ۰ instrumentation · ۰ Compose UI
- lint ۰ error · detekt/ktlint baseline سبز
- APK debug 21.1 MB · release build مسدود (keystore secret)
- Room v8 · ۱ index · MigrationTestHelper موجود
- ۸۴ فایل Kotlin / ۲۵.۵k LOC
- CI: ۳ run موفق روی wave-0-hygiene

**به‌روزرسانی:** هر wave (X1…) باید ردیف/ردیف‌های مربوطه را به‌روز کند و شاهد بگذارد. بخش «Complete» فقط وقتی همهٔ دروازه‌ها ✅ شدند علامت‌گذاری می‌شود.