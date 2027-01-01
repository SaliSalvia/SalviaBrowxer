package com.salisalvia.salviabrowxer.engine

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.URI
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed credential encryption using Android Keystore AES-256-GCM.
 *
 * Every encrypted field stores its own random 12-byte GCM initialization vector alongside
 * the Base64 ciphertext so plaintext passwords and notes never touch disk unencrypted.
 */
object CredentialVaultCrypto {
    data class EncryptedField(
        val ciphertextBase64: String,
        val ivBase64: String,
    )

    private const val KEY_ALIAS = "salvia_vault_master_key_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val KEY_SIZE_BITS = 256

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec =
            KeyGenParameterSpec
                .Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .setRandomizedEncryptionRequired(true)
                .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plaintext: String): EncryptedField {
        if (plaintext.isEmpty()) return EncryptedField("", "")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedField(
            ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
        )
    }

    fun decrypt(field: EncryptedField): String {
        if (field.ciphertextBase64.isEmpty() || field.ivBase64.isEmpty()) return ""
        val iv = Base64.decode(field.ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(field.ciphertextBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }
}

/** Cryptographically strong password generator and local strength evaluator. */
object PasswordStrengthAndGenerator {
    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#$%^&*-_=+?"
    private val secureRandom = SecureRandom()

    fun generate(
        length: Int = 20,
        includeUpper: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true,
    ): String {
        val safeLen = length.coerceIn(8, 64)
        val pool =
            buildString {
                append(LOWER)
                if (includeUpper) append(UPPER)
                if (includeDigits) append(DIGITS)
                if (includeSymbols) append(SYMBOLS)
            }
        val chars = CharArray(safeLen)
        var cursor = 0
        // Guarantee at least one character from each enabled class.
        chars[cursor++] = LOWER[secureRandom.nextInt(LOWER.length)]
        if (includeUpper && cursor < safeLen) chars[cursor++] = UPPER[secureRandom.nextInt(UPPER.length)]
        if (includeDigits && cursor < safeLen) chars[cursor++] = DIGITS[secureRandom.nextInt(DIGITS.length)]
        if (includeSymbols && cursor < safeLen) chars[cursor++] = SYMBOLS[secureRandom.nextInt(SYMBOLS.length)]
        while (cursor < safeLen) {
            chars[cursor++] = pool[secureRandom.nextInt(pool.length)]
        }
        // Fisher-Yates shuffle.
        for (i in safeLen - 1 downTo 1) {
            val j = secureRandom.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    /** Returns a score in 0..4 (0 very weak, 4 strong). */
    fun score(password: String): Int {
        if (password.isBlank()) return 0
        var points = 0
        if (password.length >= 8) points++
        if (password.length >= 12) points++
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }
        val variety = listOf(hasUpper, hasLower, hasDigit, hasSymbol).count { it }
        if (variety >= 3) points++
        if (variety == 4 && password.length >= 14) points++
        if (isCommonWeakPassword(password)) return 0
        return points.coerceIn(0, 4)
    }

    private fun isCommonWeakPassword(password: String): Boolean {
        val lower = password.lowercase()
        val common =
            setOf(
                "123456",
                "12345678",
                "123456789",
                "password",
                "qwerty",
                "abc123",
                "111111",
                "admin",
                "letmein",
            )
        return lower in common || lower.toSet().size <= 2
    }
}

/** Parses standard Chrome/Edge/Firefox password CSV exports cleanly and safely. */
object CredentialCsvCodec {
    data class ImportedCredential(
        val origin: String,
        val host: String,
        val username: String,
        val password: String,
        val note: String,
    )

    fun parse(csvText: String): List<ImportedCredential> {
        val lines =
            csvText
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()
        if (lines.isEmpty()) return emptyList()
        val header = parseCsvRow(lines.first()).map { it.lowercase().trim() }
        val urlIdx = header.indexOfFirst { it == "url" || it == "origin" }.takeIf { it >= 0 } ?: 1
        val userIdx = header.indexOfFirst { it == "username" || it == "user" }.takeIf { it >= 0 } ?: 2
        val passIdx = header.indexOfFirst { it == "password" }.takeIf { it >= 0 } ?: 3
        val noteIdx = header.indexOfFirst { it == "note" || it == "notes" }
        val startRow = if (header.any { it == "url" || it == "password" || it == "username" }) 1 else 0

        val results = mutableListOf<ImportedCredential>()
        for (i in startRow until lines.size) {
            val cols = parseCsvRow(lines[i])
            val origin = cols.getOrNull(urlIdx)?.trim().orEmpty()
            val username = cols.getOrNull(userIdx)?.trim().orEmpty()
            val password = cols.getOrNull(passIdx).orEmpty()
            val note = if (noteIdx >= 0) cols.getOrNull(noteIdx)?.trim().orEmpty() else ""
            if (origin.isBlank() || password.isEmpty()) continue
            val host = extractHost(origin)
            if (host.isBlank()) continue
            results.add(
                ImportedCredential(
                    origin = origin,
                    host = host,
                    username = username,
                    password = password,
                    note = note,
                ),
            )
        }
        return results
    }

    fun exportCsv(items: List<ImportedCredential>): String =
        buildString {
            appendLine("name,url,username,password,note")
            for (item in items) {
                append(csvCell(item.host)).append(',')
                append(csvCell(item.origin)).append(',')
                append(csvCell(item.username)).append(',')
                append(csvCell(item.password)).append(',')
                append(csvCell(item.note)).append('\n')
            }
        }

    fun extractHost(origin: String): String {
        val candidate = if (origin.contains("://")) origin else "https://$origin"
        return runCatching { URI(candidate).host }
            .getOrNull()
            ?.lowercase()
            ?.removePrefix("www.")
            .orEmpty()
    }

    private fun csvCell(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    private fun parseCsvRow(row: String): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < row.length) {
            val ch = row[i]
            when {
                ch == '"' && inQuotes && i + 1 < row.length && row[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }

                ch == '"' -> {
                    inQuotes = !inQuotes
                }

                ch == ',' && !inQuotes -> {
                    cells.add(current.toString())
                    current.clear()
                }

                else -> {
                    current.append(ch)
                }
            }
            i++
        }
        cells.add(current.toString())
        return cells
    }
}
