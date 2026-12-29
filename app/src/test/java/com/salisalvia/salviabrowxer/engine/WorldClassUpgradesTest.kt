package com.salisalvia.salviabrowxer.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorldClassUpgradesTest {
    @Test
    fun `password generator honors length and classes and scores strong`() {
        val pw =
            PasswordStrengthAndGenerator.generate(
                length = 24,
                includeUpper = true,
                includeDigits = true,
                includeSymbols = true,
            )
        assertEquals(24, pw.length)
        assertTrue(pw.any { it.isLowerCase() })
        assertTrue(pw.any { it.isUpperCase() })
        assertTrue(pw.any { it.isDigit() })
        assertTrue(pw.any { !it.isLetterOrDigit() })
        assertEquals(4, PasswordStrengthAndGenerator.score(pw))
        assertEquals(0, PasswordStrengthAndGenerator.score("123456"))
    }

    @Test
    fun `credential csv codec round trips quoted values`() {
        val items =
            listOf(
                CredentialCsvCodec.ImportedCredential(
                    origin = "https://example.com/login",
                    host = "example.com",
                    username = "alice@example.com",
                    password = "p@ss,with\"quotes",
                    note = "work, main",
                ),
            )
        val csv = CredentialCsvCodec.exportCsv(items)
        val parsed = CredentialCsvCodec.parse(csv)
        assertEquals(1, parsed.size)
        assertEquals("example.com", parsed[0].host)
        assertEquals("alice@example.com", parsed[0].username)
        assertEquals("p@ss,with\"quotes", parsed[0].password)
        assertEquals("work, main", parsed[0].note)
    }

    @Test
    fun `encrypted backup round trips and rejects wrong passphrase`() {
        val payload =
            EncryptedBackupEngine.BackupPayload(
                exportedAt = 1_700_000_000_000L,
                bookmarks = listOf(EncryptedBackupEngine.BackupBookmark("Salvia", "https://example.com", "Tech", true)),
                adRules = listOf(EncryptedBackupEngine.BackupRule("||ads.example^", false, true)),
                readingList = listOf(EncryptedBackupEngine.BackupReadingItem("https://news.example", "News", "Excerpt", false)),
                credentials =
                    listOf(
                        EncryptedBackupEngine.BackupCredential(
                            origin = "https://mail.example",
                            host = "mail.example",
                            username = "user",
                            password = "Strong#Password123",
                            note = "personal",
                        ),
                    ),
                settings = mapOf("theme" to "AMOLED"),
            )
        val envelope = EncryptedBackupEngine.encryptBackup(payload, "correct-horse-battery")
        assertFalse(envelope.contains("Strong#Password123"))

        val restored = EncryptedBackupEngine.decryptBackup(envelope, "correct-horse-battery")
        assertEquals(1, restored.bookmarks.size)
        assertEquals("Strong#Password123", restored.credentials[0].password)
        assertEquals("AMOLED", restored.settings["theme"])

        val wrong = runCatching { EncryptedBackupEngine.decryptBackup(envelope, "wrong-passphrase") }
        assertTrue(wrong.isFailure)
    }

    @Test
    fun `filter list engine enforces third-party and resourceType options`() {
        val rules =
            """
            ||tracker.example.com^${'$'}third-party,script
            @@||safe.tracker.example.com^
            """.trimIndent()
        val engine = FilterListEngine.parse(rules)
        assertTrue(engine.shouldBlock("https://tracker.example.com/a.js", "news.example.org", "script"))
        assertFalse(engine.shouldBlock("https://tracker.example.com/a.js", "tracker.example.com", "script"))
        assertFalse(engine.shouldBlock("https://tracker.example.com/a.png", "news.example.org", "image"))
        assertFalse(engine.shouldBlock("https://safe.tracker.example.com/a.js", "news.example.org", "script"))
    }

    @Test
    fun `custom rule validator catches empty multiline and invalid regex`() {
        assertTrue(FilterSubscriptionsCatalog.validateCustomRule("||ads.test.com^").isSuccess)
        assertTrue(FilterSubscriptionsCatalog.validateCustomRule("").isFailure)
        assertTrue(FilterSubscriptionsCatalog.validateCustomRule("a\nb").isFailure)
        assertTrue(FilterSubscriptionsCatalog.validateCustomRule("/[unclosed/").isFailure)
        assertEquals(64, FilterSubscriptionsCatalog.sha256Hex("salvia").length)
    }

    @Test
    fun `locale formatting produces jalali date and persian digits`() {
        val formatted = LocaleFormatting.formatDate(1_700_000_000_000L, useJalali = true, usePersianDigits = true)
        assertTrue(formatted.any { it in '۰'..'۹' })
        assertEquals("123", LocaleFormatting.formatNumber(123, usePersianDigits = false))
        assertEquals("۱۲۳", LocaleFormatting.formatNumber(123, usePersianDigits = true))
    }

    @Test
    fun `anti fingerprint script is idempotent and includes canvas and audio guards`() {
        val script = AntiFingerprintEngine.buildScript(42)
        assertTrue(script.contains("__salviaAntiFp"))
        assertTrue(script.contains("getImageData"))
        assertTrue(script.contains("getChannelData"))
        assertTrue(script.contains("hardwareConcurrency"))
    }
}
