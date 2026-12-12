# تحلیل عمیق SalviaBrowxer 2.0.9 — علت کرش و فهرست باگ‌ها

**تاریخ:** ۲۰۲۶-۱۲-۱۲ · **مبنا:** `74f1dab` (`main`, نسخهٔ 2.0.9) · **شاخهٔ کار:** `arena/7ae313a6-salviabrowxer`

این سند دو بخش دارد: (۱) ریشه‌یابی کرش «تایپ در نوار جست‌وجو و کرش هنگام تأیید» و توضیح اصلاحیه،
(۲) فهرست باگ‌ها و ریسک‌های دیگری که در بازبینی کل کد پیدا شد، به‌ترتیب شدت.

> **محدودیت صداقت:** در این محیط Java، Android SDK و دسترسی به Maven/Gradle در دسترس نیست؛
> بنابراین `./gradlew test` و `assembleDebug` اجرا نشده‌اند. هیچ ادعایی دربارهٔ «تست سبز» یا
> «کرش تأییدشده روی دستگاه» مطرح نمی‌شود. بیلد نهایی باید در CI انجام شود.

---

## ۱) ریشه‌یابی کرش `LayoutNode should be attached to an owner`

### ۱-۱. پیام و معنای دقیق استثنا

`IllegalStateException("LayoutNode should be attached to an owner")` فقط از یک نقطه در Compose UI
پرتاب می‌شود: `LayoutNode.requireOwner()` (فایل `LayoutNode.kt`). یعنی در حین یک پاس **اندازه‌گیری
یا چیدمان**، یک گره‌ی چیدمان (`LayoutNode`) اندازه‌گیری می‌شود که `owner` آن `null` است؛ به‌عبارت
دیگر، آن گره پیش‌تر از درخت (owner) جدا شده اما هنوز توسط یک والد اندازه‌گیری می‌شود.
این استثنا یک «باگ منطق‌ی» است، نه خطای دادهٔ کاربر، و در حالتی رخ می‌دهد که:

- درخت در همان فریمی که IME/فوکوس در حال تغییر است جابه‌جا (detach/attach) شود، یا
- زیردرختی که `ModifierLocal` مصرف می‌کند (مثل `statusBarsPadding()`، `navigationBarsPadding()`،
  محتوای `Scaffold` و `consumeWindowInsets`) در همان فریمی جدا شود که Compose دارد مقدار جدید
  inset های صفحه‌کلید را به مصرف‌کننده‌ها اطلاع می‌دهد (`ModifierLocalConsumerNode.notifyConsumerOfChanges()`).

### ۱-۲. شواهد از استک‌تریس گزارش‌شده

- کل مسیر از `Choreographer.doFrame → ViewRootImpl.performTraversals → performMeasure →
  DecorView.onMeasure → FrameLayout → LinearLayout → FrameLayout → ComposeView → AndroidComposeView.onMeasure`
  است. یعنی کرش داخل **پاس اندازه‌گیری Compose** رخ می‌دهد، نه در draw و نه در لایهٔ WebView.
- بین فریم‌ها هیچ `android.view.View.measure` یا `AndroidViewHolder` دیده نمی‌شود؛ پس هیچ
  `AndroidView`/WebView درگیر این استک نیست. کرش ۱۰۰٪ در چیدمان Compose است.
- فریم‌های تکراری `xk0.e → u41.e` و `hk2.e → ig1.J0` همان الگوی «والد → مدیفایر چیدمان → فرزند»
  هستند؛ و سه فریم بالای استک کوتاه‌اند (۱ تا ۸ خط) که با
  `notifyConsumerOfChanges() → requireOwner()` هم‌خوان است.
- `SourceFile:3`، `SourceFile:1` و `SourceFile:8` یعنی همان سه تابع کوچک؛ نه کد خود برنامه.

**نتیجه (اطمینان متوسط-بالا):** یک گره از UI (نوار جست‌وجو / محتوای `Scaffold` / کارت‌های صفحهٔ شروع)
در همان فریمی جدا شده که صفحه‌کلید در حال بسته‌شدن است و Compose در همان پاس، inset های جدید را
می‌فرستد. تصادفی نیست: با هر Submit و با هر بار بازشدن/بسته‌شدن کیبورد همین توالی تکرار می‌شود،
به همین دلیل روی شیائومی ۱۰۰٪ بازتولید می‌شود.

### ۱-۳. چرا اصلاحیهٔ قبلی (2.0.3) کار نکرد

در `StartPageScreen.kt` (2.0.3) ناوبری با `runAfterNextComposeFrame { withFrameNanos { } ; onNavigate() }`
به تأخیر افتاده بود. مشکل: `withFrameNanos` **داخل** کال‌بک همان فریم برمی‌گردد، یعنی *قبل* از
measure/layout/draw همان فریم. پس تغییر حالت (و swap زیردرخت) باز هم در همان تراورسالِ فریمی
می‌نشیند که تغییر فوکوس را اعمال می‌کند. به همین دلیل کرش در 2.0.9 باقی ماند.
(در مسیر omnibox در `BrowserTopBar.kt` حتی این تأخیر هم نبود و `onNavigate` مستقیماً در کال‌بک IME
صدا زده می‌شد.)

### ۱-۴. اصلاحیهٔ اعمال‌شده در این شاخه

**فایل جدید `ui/ImeSafeNavigation.kt`:**

| تابع | کار |
|---|---|
| `awaitPostFrameTurn()` | تعلیق تا **پیام بعدی main-loop**، یعنی بعد از پایان measure/layout/draw همان فریم. نقطهٔ تزریق (`scheduler`) برای تست دارد. |
| `isImeVisible(view)` | خواندن وضعیت IME از `WindowInsetsCompat` (API پایدار، بدون API آزمایشی Compose). |
| `ImeSettledTracker` | «کیبورد فقط وقتی مستقر است که دو فریم پیاپی پنهان مانده باشد» — انیمیشن بسته‌شدن کیبورد چند فریم طول می‌کشد. |
| `awaitImeHidden(view)` | انتظار کران‌دار (حداکثر ۹۰ فریم) برای بسته‌شدن کامل کیبورد؛ اگر ویو detach شود فوراً برمی‌گردد. |
| `rememberStartPageRetained(tabId, isStartPage)` | صفحهٔ شروع را بعد از ناوبری، تا وقتی کیبورد کامل بسته شود، در کامپوزیشن نگه می‌دارد (و بعد حذف می‌کند). |

**تغییرات فراخوان:**

- `MainActivity.kt`: جای `if (isStartPage) StartPageScreen else WebViewContainer` یک `Box` آمده و
  ترتیب رندر عوض شده است:
  - تا وقتی `isStartPage` روشن است (یا کلید صفحه‌کلید کامل بسته نشده)، صفحهٔ شروع کامپوز می‌ماند؛
  - `WebViewContainer` تنها **بعد** از استقرار IME ساخته می‌شود. یعنی نه در همان فریم تغییر فوکوس
    سواپ می‌شود و نه در پنجرهٔ انیمیشن insetها چیزی detach می‌شود (علت اصلی کرش حذف می‌شود)؛
  - در حالت نگه‌داشته‌شده، کال‌بک‌های صفحهٔ شروع با `if (activeTab.isStartPage)` گارد شده‌اند تا
    ناوبری دوباره رخ ندهد؛
  - هزینه: صفحهٔ هدف بعد از بسته‌شدن کیبورد (حدود ۲۵۰ms) ظاهر می‌شود؛ در مسیرهایی که کیبورد باز
    نیست (نشانک/سرعت‌شمار) تأخیر عملاً صفر است (۲ فریم).
- `BrowserTopBar.kt`: مسیر `ImeAction.Go` و کلیک روی پیشنهادها حالا `focusManager.clearFocus(force = true)`
  را فوری انجام می‌دهند و مقصد را در `pendingNavigation` می‌گذارند؛ ناوبری در `LaunchedEffect`
  و بعد از `awaitPostFrameTurn()` انجام می‌شود.
- `StartPageScreen.kt`: `withFrameNanos` با `awaitPostFrameTurn()` جایگزین شد؛ تابع قدیمی
  `runAfterNextComposeFrame` و تستش حذف شدند.
- تست‌های جدید: `ui/PostFrameNavigationTest.kt` (اجرا نشدن ناوبری داخل کال‌بک + لغو شدن درست) و
  `ui/ImeSettledTrackerTest.kt` (قاعدهٔ دو فریم و ریست شدن با برگشت IME).

### ۱-۵. آنچه هنوز باید روی دستگاه تأیید شود

1. صفحهٔ شروع → تایپ در فیلد بزرگ → دکمهٔ IME «Search» (چند بار).
2. صفحهٔ شروع → تایپ در omnibox بالا → «Go» (چند بار).
3. صفحهٔ شروع → تایپ → کلیک روی آیکون ارسال (دکمهٔ نارنجی/گرادیانی).
4. صفحهٔ شروع → تایپ → انتخاب یک پیشنهاد از dropdown (نیاز به تاریخچه/نشانک).
5. برگشت به صفحهٔ شروع با دکمهٔ Home هنگام باز بودن کیبورد (مسیر معکوس؛ بند ریسک باقی‌مانده).
6. Xiaomi/HyperOS + Android 16 (همان دستگاه گزارش‌شده) و یک دستگاه AOSP.

**ریسک باقی‌مانده:** مسیر معکوس (WebView → صفحهٔ شروع با دکمهٔ Home وقتی یک فیلد داخل صفحه فوکوس
دارد) از نظر تئوری همان مکانیزم را دارد. اصلاح آن نیاز به نگه‌داشتن موقت `WebViewContainer` هم دارد
که به‌دلیل رفتار `AndroidView` و مصرف حافظه عمداً انجام نشد؛ الگوی اصلاح در همان فایل مستند شده است.

---

## ۲) باگ‌ها و مشکلات دیگر (به‌ترتیب شدت)

### P0 — مسدودکننده / دادهٔ گم‌شده

**۲-۱. لینک اشتراکی/پردازش‌متنی در استارت سرد گم می‌شود (race)**
`MainActivity.handleIncomingIntent()` (خط ~۱۱۸) در `onCreate` **سینکرون** تَب جدید می‌سازد، ولی
`BrowserViewModel.init` (خط ۱۵۳) یک کار IO اجرا می‌کند که `restoreTabsIfNeeded()` را صدا می‌زند و
در نهایت `_tabs.value = restored` (خط ۱۸۵) را **جایگزین** می‌کند. اگر کاربر از منوی Share یا
«جست‌وجو در وب» اپ را باز کند، تَبِ حاوی لینک ممکن است پیش از restore ساخته شود و سپس حذف شود.
**اصلاح:** در `restoreTabsIfNeeded` فقط وقتی `_tabs` را بازنویسی کن که کاربر تعاملی تَب نساخته
(مثلاً `if (_tabs.value.size == 1 && _tabs.value.first().isStartPage && pendingIntentUrl == null)`)،
یا intent را در ViewModel نگه دار و بعد از restore اعمال کن.

**۲-۲. رفتار شروع (Startup behavior) قبل از رسیدن تنظیمات خوانده می‌شود**
`settings` با مقدار پیش‌فرض `BrowserSettings()` بالا می‌آید (خط ۱۲۴) در حالی که `restoreTabsIfNeeded()`
از `settings.value.startupBehavior` استفاده می‌کند (خط ۱۶۷). چون DataStore هنوز مقدار واقعی را
emit نکرده، اگر کاربر «Open homepage» یا «Open a new tab» انتخاب کرده باشد، ممکن است تَب‌های قبلی
بازیابی شوند (یا برعکس). همچنین `s()` با زبان پیش‌فرض (ENGLISH) عنوان تَب‌ها را می‌سازد؛ کاربر فارسی
عنوان انگلیسی می‌بیند.
**اصلاح:** `restoreTabsIfNeeded()` را به `settings.filter { it.loaded }.first()` یا
`settingsFlow.first()` گره بزنید و restore را بعد از اولین مقدار واقعی اجرا کنید.

**۲-۳. ساخت WebView و `loadUrl` داخل فاز compose**
در `WebViewContainer.kt` بلوک `AndroidView(update = { … })` یعنی فاز apply کامپوزیشن:
`createConfiguredWebView(...)`، `viewModel.registerWebView(...)` و `loadUrlWithPrivacy(...)` را اجرا
می‌کند. `registerWebView` هم `syncWebViewLifecycleAndMemory` را صدا می‌زند که می‌تواند
`hibernateWebView` → `destroy()` یک WebView دیگر را **در همان فاز** انجام دهد. این کار:
- در همان فریمی رخ می‌دهد که کرش گزارش‌شده در آن است (ریسک),
- بارگذاری شبکه/ساخت WebView (عملیات سنگین native) را داخل تراورسال Compose می‌گذارد (jank),
- و اگر WebView دیگری همان لحظه در `AndroidView` دیگری attach شده باشد، `destroy()` روی ویوی
  attach‌شده انجام می‌شود (ناسازگاری با «یک owner»).
**اصلاح:** ساخت/ثبت/لود را به `LaunchedEffect(tab.id)` یا `DisposableEffect` منتقل کنید و در
`update` فقط reparent و `configure` بماند.

### P1 — باگ‌های کاربرمحسوس

**۲-۴. دکمهٔ «چاپ» همیشه روی همهٔ صفحات شناور است**
`WebViewContainer.kt:683-710`: یک `IconButton` با `Modifier.align(Alignment.TopEnd).padding(8.dp)`
بدون هیچ شرطی بالای محتوای هر سایت کشیده می‌شود و دکمه‌ها/هدر سایت را می‌پوشاند (و در RTL هم جای
درستی ندارد). هیچ راهی برای بستنش نیست.
**اصلاح:** به `BrowserMenuSheet` منتقل شود (مثل Share/Reader) یا حداقل با شرط
`tab.isStartPage == false && showChrome` و انیمیشن ورود/خروج نمایش داده شود.

**۲-۵. inset های IME اعمال نمی‌شوند (`adjustResize` + `enableEdgeToEdge`)**
`AndroidManifest` می‌گوید `windowSoftInputMode="adjustResize"` ولی `MainActivity` هم `enableEdgeToEdge()`
صدا می‌زند (یعنی `decorFitsSystemWindows=false`). در این حالت پنجره با باز شدن کیبورد resize نمی‌شود
و هیچ‌جا `imePadding()` / `WindowInsets.ime` مصرف نشده است:
- کیبورد روی `BrowserBottomBar` و انتهای محتوا می‌افتد،
- و در نسخه‌های قدیمی‌تر رفتار اندازه‌گیری پنجره ناسازگار می‌شود.
این مورد احتمالاً در همان کلاس کرش هم نقش دارد، چون یک `performMeasure` کامل روی IME را تحریک می‌کند.
**اصلاح:** یکی از دو مسیر؛ یا `adjustResize` را با edge-to-edge هماهنگ کنید
(`WindowCompat.setDecorFitsSystemWindows(window, true)` و حذف edge-to-edge برای محتوای اسکرول‌شونده)،
یا `Modifier.imePadding()`/`WindowInsets.ime` را در محتوای `Scaffold` مصرف کنید.

**۲-۶. اسپینر Pull-to-Refresh با تایمر ۷۰۰ms بسته می‌شود، نه با وضعیت واقعی بارگذاری**
`WebViewContainer.kt:578-584`: `postDelayed({ isRefreshing = false }, 700L)`. اگر صفحه دیرتر از
۰٫۷ ثانیه لود شود اسپینر زودتر محو می‌شود و اگر سریع لود شود ۰.۷ ثانیه بی‌دلیل می‌چرخد.
**اصلاح:** `isRefreshing = tab.isLoading` را از state تَب بخوانید (در `update`).

**۲-۷. متن omnibox وسط تایپ پاک می‌شد** ✅ اصلاح شد
`BrowserTopBar.kt` از `remember(tab.id, tab.url)` استفاده می‌کرد؛ هر تغییر `tab.url` (ریدایرکت
سایت، `onPageStarted`، SPA navigation) مقدار input را ریست می‌کرد، حتی اگر کاربر مشغول تایپ بود.
**اصلاح:** کلید `remember` به `tab.id` محدود شد؛ `LaunchedEffect(tab.url, isFocused)` همچنان مقدار
را وقتی فیلد فوکوس ندارد همگام می‌کند.

**۲-۸. نوشتن state در فاز layout**
`TabSwitcherScreen.kt:383`: `onSizeChanged { cardWidthPx = it.width.toFloat() }` در حین measure/layout
state می‌نویسد و recompose در همان تراورسال را تحریک می‌کند؛ کلاس خطای مشابه کرش گزارش‌شده است
(کرش با `AnimatedVisibility`/`LazyColumn` و نوشتن state در layout در گزارش‌های میدانی دیده شده).
**اصلاح:** محاسبهٔ عرض را در `Modifier.layout` با یک `State` غیرنویسنده یا در `LaunchedEffect`
بعد از فریم انجام دهید.

### P2 — امنیت، پایداری، کیفیت

**۲-۹. پل‌های JavaScript به همهٔ originها تزریق می‌شوند**
`WebViewContainer.kt` (`addJavascriptInterface` برای `SalviaMediaBridge`/`SalviaConsoleBridge`) روی
هر صفحه‌ای فعال است و `BridgeGuard.allow(tabId, channel)` فقط نرخ (rate limit) را کنترل می‌کند، نه
origin را. هر صفحه/iframe می‌تواند `onMediaFound`/`onHookedUrl` را با URL دلخواه صدا بزند.
**اصلاح:** همان برنامهٔ ثبت‌شده در `PROGRESS.md` (🟡 «Origin-restricted addWebMessageListener») را
اجرا کنید: `WebViewCompat.addWebMessageListener(webView, name, setOf("https://…"), listener)` و
بررسی `sourceOrigin`.

**۲-۱۰. `mixedContentMode = MIXED_CONTENT_COMPATIBILITY_MODE`**
`WebViewConfigurator.kt`: روی صفحات HTTPS، تصاویر/اسکریپت‌های HTTP مسدود می‌شوند. برای یک مرورگر
عمومی (و بسیاری از سایت‌های ایرانی/قدیمی) این یعنی صفحهٔ ناقص.
**گزینه‌ها:** `MIXED_CONTENT_ALWAYS_ALLOW` به‌عنوان رفتار مرورگر، یا تنظیم per-site؛ در هر حالت
تصمیم را در `THREAT_MODEL.md` ثبت کنید.

**۲-۱۱. `.first()` بدون گارد روی لیست تَب‌ها**
`MainActivity.kt`: `tabs.firstOrNull { … } ?: tabs.first()` و `BrowserViewModel.getCurrentTab()`:
`_tabs.value.first()`. اگر در آینده هر مسیری لیست را خالی کند (مثلاً restore با لیست خالی +
حذف منطق «fresh tab»)، کرش `NoSuchElementException` رخ می‌دهد. گارد ارزان است: `?: return`.

**۲-۱۲. `DisposableEffect(tab.id)` ویوی قبلی را از `FrameLayout` برنمی‌دارد**
`WebViewContainer.kt`: در `onDispose` فقط دایلگ‌ها/کال‌بک‌ها پاک می‌شوند؛ WebView به `FrameLayout`
داخل `SwipeRefreshLayout` چسبیده می‌ماند و تا `update` بعدی (که `removeAllViews()` را صدا می‌زند)
والد دارد. در جابه‌جایی سریع تَب‌ها این یعنی یک ویوی parented ولی detached و ریسک `destroy()` روی
ویوی متصل. **اصلاح:** در `onDispose` صریحاً `(view.parent as? ViewGroup)?.removeView(view)`.

**۲-۱۳. `BrowserTopBar` مقدار `urlInput` را قبل از ناوبری ست می‌کند و بعد پاک می‌شود**
در کلیک پیشنهاد: `urlInput = suggestion.url` بعد `focusManager.clearFocus()`؛ سپس
`LaunchedEffect(tab.url, isFocused)` مقدار را از `tab.url` قدیمی بازنویسی می‌کند و ممکن است کاربر
لحظه‌ای URL قدیمی را ببیند. با انتقال به `pendingNavigation` این حالت کمتر شد ولی هم‌زمان‌سازی
نهایی را بهتر است از `tab.url` بعد از لود بگیرید.

**۲-۱۴. `PROGRESS.md` قدیمی است**
سند می‌گوید `versionName=2.0.3 / versionCode=5` و «رفع کرش با `withFrameNanos`» را 🟡 ثبت کرده،
در حالی که مخزن روی 2.0.9 بود. (در همین شاخه نسخه به **2.0.10 / versionCode 9** ارتقا داده شد و
بخش جدیدی به `PROGRESS.md` اضافه شده است.)

**۲-۱۵. نبود `mapping.txt` برای نسخهٔ منتشرشده در دسترس کاربر**
استک‌تریس ارسالی کاملاً مبهم است (`qz0.a`, `ct1.e`, …). CI فایل mapping را به‌عنوان artifact با
نگهداری ۹۰ روز آپلود می‌کند؛ برای دیباگ آینده:
- mapping همان نسخه را داخل Release یا در یک repo خصوصی نگه دارید،
- یا برای بازتولید این کرش از بیلد `debug`/`minifyEnabled=false` استفاده کنید.

---

## ۳) خلاصهٔ تغییرات این شاخه

| فایل | تغییر |
|---|---|
| `ui/ImeSafeNavigation.kt` | **جدید** — `awaitPostFrameTurn`، `isImeVisible`، `ImeSettledTracker`، `awaitImeHidden`، `rememberStartPageRetained` |
| `MainActivity.kt` | نگه‌داشتن صفحهٔ شروع تا استقرار IME؛ ساخت WebView بعد از آن + گارد کال‌بک‌ها |
| `ui/components/BrowserTopBar.kt` | ناوبری معوق omnibox (Go و پیشنهادها) + `clearFocus(force = true)` + جلوگیری از پاک شدن متن وسط تایپ |
| `ui/components/StartPageScreen.kt` | حذف `withFrameNanos`، استفاده از `awaitPostFrameTurn` |
| `app/src/test/.../ui/PostFrameNavigationTest.kt` | **جدید** — دو تست |
| `app/src/test/.../ui/ImeSettledTrackerTest.kt` | **جدید** — سه تست |
| `app/src/test/.../ui/components/StartPageNavigationFrameTest.kt` | حذف (تابعش حذف شد) |
| `app/build.gradle.kts` | `versionCode 9` / `versionName 2.0.10` |
| `PROGRESS.md` | ثبت شاهد و محدودیت‌های تأیید |
