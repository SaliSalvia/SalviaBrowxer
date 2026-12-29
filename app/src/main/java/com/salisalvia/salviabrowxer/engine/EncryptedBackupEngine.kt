package com.salisalvia.salviabrowxer.engine

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-encrypted full browser backup envelope (PBKDF2WithHmacSHA256 + AES-256-GCM).
 *
 * Designed as the safe, zero-account recovery path because `android:allowBackup="false"`
 * keeps browser data out of unencrypted OS cloud backups.
 */
object EncryptedBackupEngine {
    const val FORMAT_TAG = "SALVIA_BACKUP"
    const val FORMAT_VERSION = 1
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    data class BackupBookmark(
        val title: String,
        val url: String,
        val category: String,
        val isPinnedSpeedDial: Boolean,
    )

    data class BackupRule(
        val pattern: String,
        val isWhitelist: Boolean,
        val isEnabled: Boolean,
    )

    data class BackupReadingItem(
        val url: String,
        val title: String,
        val excerpt: String,
        val isRead: Boolean,
    )

    data class BackupCredential(
        val origin: String,
        val host: String,
        val username: String,
        val password: String,
        val note: String,
    )

    data class BackupPayload(
        val exportedAt: Long,
        val bookmarks: List<BackupBookmark>,
        val adRules: List<BackupRule>,
        val readingList: List<BackupReadingItem>,
        val credentials: List<BackupCredential>,
        val settings: Map<String, String>,
    )

    fun encryptBackup(
        payload: BackupPayload,
        passphrase: String,
    ): String {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val json = serializePayload(payload).toByteArray(Charsets.UTF_8)
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(json)
        return JSONObject()
            .put("format", FORMAT_TAG)
            .put("version", FORMAT_VERSION)
            .put("kdf", PBKDF2_ALGO)
            .put("iterations", ITERATIONS)
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .put("payload", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .toString()
    }

    fun decryptBackup(
        envelopeJson: String,
        passphrase: String,
    ): BackupPayload {
        val env = JSONObject(envelopeJson)
        require(env.optString("format") == FORMAT_TAG) { "Invalid backup format" }
        val iterations = env.optInt("iterations", ITERATIONS).coerceIn(10_000, 500_000)
        val salt = Base64.decode(env.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(env.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(env.getString("payload"), Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        return deserializePayload(JSONObject(plaintext))
    }

    private fun deriveKey(
        passphrase: String,
        salt: ByteArray,
        iterations: Int,
    ): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val encoded = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun serializePayload(payload: BackupPayload): String {
        val bookmarksArr = JSONArray()
        payload.bookmarks.forEach {
            bookmarksArr.put(
                JSONObject()
                    .put("title", it.title)
                    .put("url", it.url)
                    .put("category", it.category)
                    .put("pinned", it.isPinnedSpeedDial),
            )
        }
        val rulesArr = JSONArray()
        payload.adRules.forEach {
            rulesArr.put(
                JSONObject()
                    .put("pattern", it.pattern)
                    .put("whitelist", it.isWhitelist)
                    .put("enabled", it.isEnabled),
            )
        }
        val readingArr = JSONArray()
        payload.readingList.forEach {
            readingArr.put(
                JSONObject()
                    .put("url", it.url)
                    .put("title", it.title)
                    .put("excerpt", it.excerpt)
                    .put("isRead", it.isRead),
            )
        }
        val credsArr = JSONArray()
        payload.credentials.forEach {
            credsArr.put(
                JSONObject()
                    .put("origin", it.origin)
                    .put("host", it.host)
                    .put("username", it.username)
                    .put("password", it.password)
                    .put("note", it.note),
            )
        }
        val settingsObj = JSONObject()
        payload.settings.forEach { (k, v) -> settingsObj.put(k, v) }
        return JSONObject()
            .put("exportedAt", payload.exportedAt)
            .put("bookmarks", bookmarksArr)
            .put("adRules", rulesArr)
            .put("readingList", readingArr)
            .put("credentials", credsArr)
            .put("settings", settingsObj)
            .toString()
    }

    private fun deserializePayload(root: JSONObject): BackupPayload {
        val bookmarks =
            buildList {
                val arr = root.optJSONArray("bookmarks") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.isBlank()) continue
                    add(
                        BackupBookmark(
                            title = o.optString("title", url),
                            url = url,
                            category = o.optString("category", "Bookmarks"),
                            isPinnedSpeedDial = o.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        val adRules =
            buildList {
                val arr = root.optJSONArray("adRules") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pattern = o.optString("pattern")
                    if (pattern.isBlank()) continue
                    add(
                        BackupRule(
                            pattern = pattern,
                            isWhitelist = o.optBoolean("whitelist", false),
                            isEnabled = o.optBoolean("enabled", true),
                        ),
                    )
                }
            }
        val readingList =
            buildList {
                val arr = root.optJSONArray("readingList") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val url = o.optString("url")
                    if (url.isBlank()) continue
                    add(
                        BackupReadingItem(
                            url = url,
                            title = o.optString("title", url),
                            excerpt = o.optString("excerpt", ""),
                            isRead = o.optBoolean("isRead", false),
                        ),
                    )
                }
            }
        val credentials =
            buildList {
                val arr = root.optJSONArray("credentials") ?: return@buildList
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val origin = o.optString("origin")
                    val password = o.optString("password")
                    if (origin.isBlank() || password.isEmpty()) continue
                    add(
                        BackupCredential(
                            origin = origin,
                            host = o.optString("host", CredentialCsvCodec.extractHost(origin)),
                            username = o.optString("username", ""),
                            password = password,
                            note = o.optString("note", ""),
                        ),
                    )
                }
            }
        val settings = mutableMapOf<String, String>()
        val settingsObj = root.optJSONObject("settings")
        if (settingsObj != null) {
            val keys = settingsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                settings[k] = settingsObj.optString(k)
            }
        }
        return BackupPayload(
            exportedAt = root.optLong("exportedAt", 0L),
            bookmarks = bookmarks,
            adRules = adRules,
            readingList = readingList,
            credentials = credentials,
            settings = settings,
        )
    }
}
