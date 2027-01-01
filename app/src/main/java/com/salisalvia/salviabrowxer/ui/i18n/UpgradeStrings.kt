package com.salisalvia.salviabrowxer.ui.i18n

/**
 * Bilingual (Persian / English) strings for SalviaBrowxer's upgraded world-class features.
 * Kept separate from the legacy 241-parameter [AppStrings] constructor for maintainability.
 */
class UpgradeStrings(
    val isFa: Boolean,
) {
    // Password Vault
    val vaultTitle = if (isFa) "خزانه رمزهای رمزنگاری‌شده" else "Encrypted Password Vault"
    val vaultSubtitle = if (isFa) "کلید سخت‌افزاری AES-256-GCM محلی — بدون ارسال به ابر" else "Local AES-256-GCM Keystore — zero cloud uploads"
    val vaultSearchHint = if (isFa) "جست‌وجوی سایت یا نام کاربری..." else "Search site or username..."
    val vaultAdd = if (isFa) "افزودن رمز" else "Add password"
    val vaultImportCsv = if (isFa) "درون‌ریزی CSV" else "Import CSV"
    val vaultImportWarning = if (isFa) "فایل CSV رمزگشایی‌شده را فوراً پس از درون‌ریزی از دستگاه حذف کنید." else "Delete the plaintext CSV file immediately after importing."
    val vaultEmpty = if (isFa) "هنوز رمزی ذخیره نشده است." else "No saved passwords yet."
    val vaultSiteLabel = if (isFa) "آدرس سایت (مثال: example.com)" else "Website (e.g. example.com)"
    val vaultUserLabel = if (isFa) "نام کاربری یا ایمیل" else "Username or email"
    val vaultPasswordLabel = if (isFa) "رمز عبور" else "Password"
    val vaultNoteLabel = if (isFa) "یادداشت (اختیاری)" else "Note (optional)"
    val vaultGenerate = if (isFa) "تولید رمز قوی" else "Generate strong"
    val vaultLength = if (isFa) "طول رمز" else "Length"
    val vaultUpper = if (isFa) "حروف بزرگ" else "Uppercase"
    val vaultDigits = if (isFa) "اعداد" else "Digits"
    val vaultSymbols = if (isFa) "نمادها" else "Symbols"
    val vaultSave = if (isFa) "ذخیره امن" else "Save securely"
    val vaultCopied = if (isFa) "در کلیپ‌بورد کپی شد" else "Copied to clipboard"
    val vaultDelete = if (isFa) "حذف" else "Delete"
    val vaultReveal = if (isFa) "نمایش یا پنهان کردن رمز" else "Toggle password visibility"
    val vaultCopy = if (isFa) "کپی رمز" else "Copy password"
    val vaultBiometricToggle = if (isFa) "قفل بیومتریک خزانه" else "Biometric vault lock"
    val vaultLockedTitle = if (isFa) "خزانه قفل است" else "Vault is locked"
    val vaultUnlock = if (isFa) "بازگشایی با اثر انگشت / رمز دستگاه" else "Unlock with biometrics / device PIN"
    val vaultNoDeviceAuth = if (isFa) "قفل دستگاه در تنظیمات اندروید فعال نیست." else "No device lock is configured."

    fun strengthLabel(score: Int): String =
        if (isFa) {
            when (score) {
                0 -> "بسیار ضعیف"
                1 -> "ضعیف"
                2 -> "متوسط"
                3 -> "خوب"
                else -> "بسیار قوی"
            }
        } else {
            when (score) {
                0 -> "Very weak"
                1 -> "Weak"
                2 -> "Fair"
                3 -> "Good"
                else -> "Strong"
            }
        }

    // Reading List
    val readingTitle = if (isFa) "فهرست مطالعه و آرشیو آفلاین" else "Reading List & Offline Archive"
    val readingUnread = if (isFa) "خوانده‌نشده" else "Unread"
    val readingAll = if (isFa) "همه" else "All"
    val readingOfflineBadge = if (isFa) "آفلاین" else "Offline"
    val readingMarkRead = if (isFa) "خوانده شد" else "Mark read"
    val readingMarkUnread = if (isFa) "خوانده‌نشده" else "Mark unread"
    val readingEmpty = if (isFa) "فهرست مطالعه خالی است. از منوی مرورگر صفحه فعلی را اضافه کنید." else "Reading list is empty. Add the current page from the browser menu."
    val readingAddCurrent = if (isFa) "افزودن به فهرست مطالعه" else "Add to Reading List"

    // Fire Button
    val fireMenuLabel = if (isFa) "پاک‌سازی فوری (Fire)" else "Burn Session (Fire)"
    val fireTitle = if (isFa) "پاک‌سازی فوری نشست" else "Burn this session?"
    val fireBody = if (isFa) "تمام تب‌های باز بسته می‌شوند و حافظه کش و کوکی‌ها فوراً پاک می‌شوند." else "All open tabs will close and cache/cookies will be cleared immediately."
    val fireClearHistory = if (isFa) "پاک‌کردن تاریخچه مرور" else "Also clear browsing history"
    val fireClearCookies = if (isFa) "پاک‌کردن کوکی‌ها و نشست‌های ورود" else "Also clear cookies & sign-ins"
    val fireConfirm = if (isFa) "پاک‌سازی فوری" else "Burn now"
    val cancel = if (isFa) "انصراف" else "Cancel"
    val close = if (isFa) "بستن" else "Close"
    val ok = if (isFa) "تأیید" else "OK"

    // Encrypted Backup
    val backupTitle = if (isFa) "بکاپ رمزنگاری‌شده AES-256-GCM" else "Encrypted Backup (AES-256-GCM)"
    val backupExportTab = if (isFa) "ساخت بکاپ" else "Export"
    val backupImportTab = if (isFa) "بازیابی" else "Restore"
    val backupPassphrase = if (isFa) "گذرواژه رمزنگاری (حداقل ۸ کاراکتر)" else "Encryption passphrase (min 8 chars)"
    val backupPassphraseConfirm = if (isFa) "تکرار گذرواژه" else "Confirm passphrase"
    val backupIncludePasswords = if (isFa) "شامل رمزهای ذخیره‌شده خزانه" else "Include saved vault passwords"
    val backupExportButton = if (isFa) "انتخاب محل ذخیره و ساخت بکاپ" else "Choose file & export"
    val backupImportButton = if (isFa) "انتخاب فایل بکاپ و بازیابی" else "Choose backup & restore"
    val backupPassphraseMismatch = if (isFa) "گذرواژه‌ها یکسان نیستند" else "Passphrases do not match"
    val backupPassphraseTooShort = if (isFa) "گذرواژه باید حداقل ۸ کاراکتر باشد" else "Passphrase must be at least 8 characters"
    val backupNote = if (isFa) "بدون این گذرواژه هیچ‌کس (حتی سازنده اپ) امکان بازیابی فایل را ندارد." else "Without this passphrase, the backup cannot be recovered by anyone."

    // Onboarding
    val onboardNext = if (isFa) "ادامه" else "Next"
    val onboardBack = if (isFa) "قبلی" else "Back"
    val onboardFinish = if (isFa) "شروع با Salvia" else "Start browsing"
    val onboardStep1Title = if (isFa) "مرورگری در سطح کلاس جهانی" else "A world-class private browser"
    val onboardStep1Body = if (isFa) "صفر تلمتری اجباری، خزانه رمزنگاری‌شده محلی، دانلودر قدرتمند رسانه و پشتیبانی بی‌نقص فارسی و RTL." else "Zero forced telemetry, local encrypted password vault, advanced media engine, and first-class Persian/RTL polish."
    val onboardStep2Title = if (isFa) "شخصی‌سازی ظاهر و جست‌وجو" else "Personalize theme & search"
    val onboardStep3Title = if (isFa) "انتقال سریع داده‌ها" else "Quick migration"
    val onboardStep3Body = if (isFa) "اگر از مرورگر دیگری می‌آیید، می‌توانید رمزها یا بکاپ رمزنگاری‌شده خود را همین الان وارد کنید." else "Coming from another browser? Import passwords CSV or restore an encrypted backup right now."
    val onboardReplay = if (isFa) "نمایش دوباره معرفی اولیه" else "Replay onboarding"

    // Filter Subscriptions
    val filtersTitle = if (isFa) "اشتراک فهرست‌های فیلتر" else "Filter List Subscriptions"
    val filtersSubtitle = if (isFa) "فهرست‌ها فقط با درخواست شما به‌روزرسانی می‌شوند (هرگز در ناشناس)." else "Lists refresh only when you choose (never silently in incognito)."
    val filtersRefresh = if (isFa) "به‌روزرسانی" else "Refresh"
    val filtersRuleHint = if (isFa) "مثال: ||ads.example.com^ یا @@||safe.example.com^" else "e.g. ||ads.example.com^ or @@||safe.example.com^"
    val filtersAddRule = if (isFa) "افزودن قاعده" else "Add rule"

    fun rulesCount(n: Int): String = if (isFa) "$n قاعده" else "$n rules"

    // Tab Groups & Undo
    val tabGroupCreate = if (isFa) "گروه جدید" else "New Group"
    val tabGroupNameHint = if (isFa) "نام گروه (مثلاً: کار، مطالعه)" else "Group name (e.g. Work, Reading)"
    val tabGroupAssign = if (isFa) "انتقال به گروه" else "Assign to group"
    val tabGroupUngroup = if (isFa) "خروج از گروه" else "Remove from group"
    val tabGroupDelete = if (isFa) "حذف گروه" else "Delete group"
    val tabUndoClosed = if (isFa) "تب بسته شد" else "Tab closed"
    val tabUndoAction = if (isFa) "بازگردانی" else "Undo"

    // TopBar / Omnibox / Paste-and-Go / Find
    val pasteAndGo = if (isFa) "چسباندن و رفتن" else "Paste & go"
    val findCaseSensitive = if (isFa) "حساس به حروف" else "Match case"

    // Settings Additions
    val settingsSearchHint = if (isFa) "جست‌وجو در تنظیمات..." else "Search settings..."
    val themeAmoled = if (isFa) "مشکی خالص (AMOLED)" else "AMOLED Black"
    val themeMaterialYou = if (isFa) "رنگ پویا (Material You)" else "Material You"
    val sectionUpgradesTitle = if (isFa) "قابلیت‌های پیشرفته و کلاس جهانی" else "World-Class Upgrades"
    val settingBottomBar = if (isFa) "نوار آدرس در پایین صفحه" else "Bottom address bar"
    val settingHttpsOnly = if (isFa) "حالت سخت‌گیرانه فقط HTTPS" else "Strict HTTPS-Only mode"
    val settingAntiFp = if (isFa) "مقاومت در برابر اثرانگشت مرورگر" else "Anti-fingerprinting protection"
    val settingPersianDigits = if (isFa) "اعداد فارسی در رابط کاربری" else "Persian digits in UI"
    val settingJalaliDates = if (isFa) "تقویم شمسی (جلالی) در تاریخچه و دانلودها" else "Jalali dates in history & downloads"
    val settingBgMedia = if (isFa) "پخش رسانه در پس‌زمینه" else "Background media playback"
    val settingDoh = if (isFa) "DNS رمزنگاری‌شده (DoH اختیاری)" else "Encrypted DNS (Optional DoH)"
    val networkCallsTitle = if (isFa) "فراخوانی‌های شفاف شبکه" else "Transparent Network Calls"
    val networkCallsBody =
        if (isFa) {
            "SalviaBrowxer هیچ تلمتری، آنالیتیکس یا حساب ابری اجباری ندارد. تنها درخواست‌های اختیاری و با اجازه شما: به‌روزرسانی فهرست‌های فیلتر (در بخش فیلترها) و انتخاب DoH."
        } else {
            "SalviaBrowxer includes zero mandatory telemetry, analytics, or cloud accounts. Only explicit user-triggered calls exist: filter-list refreshes and optional DoH selection."
        }

    // Site Info & SSL
    val sslCertSection = if (isFa) "گواهی امنیتی SSL" else "SSL Certificate"
    val sslIssuedTo = if (isFa) "صادر شده برای" else "Issued to"
    val sslIssuedBy = if (isFa) "صادرکننده" else "Issued by"
    val sslValidRange = if (isFa) "اعتبار" else "Validity"
    val siteBlockedLabel = if (isFa) "مورد مسدودشده در این سایت" else "Blocked on this site"
    val siteBrokenPause = if (isFa) "سایت خراب است؟ توقف موقت سپر" else "Site broken? Pause shield"
    val siteAllowHttp = if (isFa) "اجازه HTTP در این سایت" else "Allow HTTP on this site"

    // Extensions Permissions
    val extPermissionsButton = if (isFa) "مجوزها" else "Permissions"
    val extPermissionsTitle = if (isFa) "مجوزهای اسکریپت کاربر" else "UserScript Permissions"

    // Media Viewer Upgrades
    val mediaSpeed = if (isFa) "سرعت" else "Speed"
    val mediaPip = if (isFa) "تصویر در تصویر (PiP)" else "Picture-in-Picture"
    val mediaSubtitles = if (isFa) "زیرنویس" else "Subtitles"
    val mediaSubtitlesOff = if (isFa) "خاموش" else "Off"
    val mediaBrightness = if (isFa) "روشنایی" else "Brightness"
    val mediaVolume = if (isFa) "صدا" else "Volume"
}
