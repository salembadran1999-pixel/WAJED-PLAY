package com.goldeniptv.player.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.core.backup.GoldenBackupPayload
import com.goldeniptv.player.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/** AES-256-GCM encrypted storage backed by a key that never leaves Android Keystore. */
class CredentialVault(context: Context) {
    private val preferences = context.getSharedPreferences("golden_secure_store", Context.MODE_PRIVATE)
    private val alias = "golden_iptv_credentials_v1"

    fun saveXtream(server: String, username: String, password: String) {
        val payload = JSONObject()
            .put("type", "xtream")
            .put("server", server)
            .put("username", username)
            .put("password", password)
            .toString()
        saveEncrypted("active_source", payload)
    }

    fun saveM3u(playlistUrl: String, epgUrl: String) {
        val payload = JSONObject()
            .put("type", "m3u")
            .put("playlist", playlistUrl)
            .put("epg", epgUrl)
            .toString()
        saveEncrypted("active_source", payload)
    }

    fun readActiveSource(): JSONObject? = try {
        preferences.getString("active_source", null)?.let { JSONObject(decrypt(it)) }
    } catch (_: Exception) {
        null
    }

    fun saveSource(source: SavedSource) {
        val all = readSources().filterNot { it.id == source.id }.toMutableList()
        all.add(source)
        saveEncrypted("saved_sources", sourcesJson(all).toString())
        preferences.edit().putString("active_source_id", source.id).apply()
    }

    fun readSources(): List<SavedSource> {
        return try {
            val encoded = preferences.getString("saved_sources", null)
            if (encoded == null) {
                val legacy = readActiveSource()
                val migrated = when (legacy?.optString("type")?.lowercase()) {
                    "xtream" -> listOf(
                        SavedSource(
                            id = "legacy-xtream",
                            name = legacy.optString("server").removePrefix("https://").removePrefix("http://").substringBefore('/').ifBlank { "Xtream source" },
                            type = "XTREAM",
                            serverUrl = legacy.optString("server"),
                            username = legacy.optString("username"),
                            password = legacy.optString("password")
                        )
                    )
                    "m3u" -> listOf(
                        SavedSource(
                            id = "legacy-m3u",
                            name = "M3U Playlist",
                            type = "M3U",
                            playlistUrl = legacy.optString("playlist"),
                            epgUrl = legacy.optString("epg")
                        )
                    )
                    else -> emptyList()
                }
                if (migrated.isNotEmpty()) {
                    saveEncrypted("saved_sources", sourcesJson(migrated).toString())
                    preferences.edit().putString("active_source_id", migrated.first().id).apply()
                }
                return migrated
            }
            val array = JSONArray(decrypt(encoded))
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    add(
                        SavedSource(
                            id = id,
                            name = obj.optString("name", "IPTV Source"),
                            type = obj.optString("type", "M3U"),
                            serverUrl = obj.optString("serverUrl"),
                            username = obj.optString("username"),
                            password = obj.optString("password"),
                            playlistUrl = obj.optString("playlistUrl"),
                            epgUrl = obj.optString("epgUrl")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Restores a passphrase-decrypted backup into the device-encrypted vault. */
    fun restoreBackup(payload: GoldenBackupPayload) {
        val profiles = if (payload.profiles.any { it.id == "default" }) payload.profiles
            else listOf(UserProfile("default", "Main Profile", true)) + payload.profiles
        saveEncrypted("saved_sources", sourcesJson(payload.sources).toString())
        saveProfiles(profiles)
        val activeSource = payload.activeSourceId.takeIf { id -> payload.sources.any { it.id == id } }.orEmpty()
        val activeProfile = payload.activeProfileId.takeIf { id -> profiles.any { it.id == id } } ?: "default"
        preferences.edit()
            .putString("active_source_id", activeSource)
            .putString("active_profile_id", activeProfile)
            .apply()
    }

    fun readSavedSource(id: String): SavedSource? = readSources().firstOrNull { it.id == id }

    fun deleteSource(id: String) {
        val remaining = readSources().filterNot { it.id == id }
        saveEncrypted("saved_sources", sourcesJson(remaining).toString())
        if (preferences.getString("active_source_id", null) == id) {
            preferences.edit().remove("active_source_id").apply()
        }
    }

    fun activeSourceId(): String = preferences.getString("active_source_id", "").orEmpty()

    fun setActiveSource(id: String) {
        preferences.edit().putString("active_source_id", id).apply()
    }

    fun clearActiveSource() {
        preferences.edit().remove("active_source").remove("active_source_id").apply()
    }

    fun readProfiles(): List<UserProfile> {
        val profiles = try {
            val encoded = preferences.getString("profiles", null) ?: ""
            if (encoded.isBlank()) emptyList() else {
                val array = JSONArray(decrypt(encoded))
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        if (id.isNotBlank() && name.isNotBlank()) {
                            add(
                                UserProfile(
                                    id = id,
                                    name = name,
                                    isDefault = obj.optBoolean("isDefault", false),
                                    activationCode = obj.optString("activationCode"),
                                    username = obj.optString("username"),
                                    password = obj.optString("password"),
                                    avatarId = obj.optInt("avatarId", 0)
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
        if (profiles.isNotEmpty()) return profiles
        val default = listOf(UserProfile("default", "Main Profile", true))
        saveProfiles(default)
        return default
    }

    fun saveProfile(profile: UserProfile) {
        val all = readProfiles().filterNot { it.id == profile.id } + profile
        saveProfiles(all)
    }

    fun deleteProfile(id: String) {
        if (id == "default") return
        preferences.edit().remove("remote_source_$id").apply()
        val remaining = readProfiles().filterNot { it.id == id }
        saveProfiles(remaining.ifEmpty { listOf(UserProfile("default", "Main Profile", true)) })
        if (activeProfileId() == id) setActiveProfile("default")
    }

    fun activeProfileId(): String = preferences.getString("active_profile_id", "default") ?: "default"

    fun setActiveProfile(id: String) {
        preferences.edit().putString("active_profile_id", id).apply()
    }

    fun hasParentalPin(): Boolean = preferences.contains("parental_pin")

    fun setParentalPin(pin: String) {
        require(pin.length in 4..8 && pin.all(Char::isDigit)) { "PIN must contain 4 to 8 digits." }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derivePinHash(pin, salt)
        val encoded = Base64.encodeToString(salt + hash, Base64.NO_WRAP)
        preferences.edit().putString("parental_pin", encoded).putBoolean("parental_enabled", true).apply()
    }

    fun verifyParentalPin(pin: String): Boolean {
        return try {
            val encoded = preferences.getString("parental_pin", null) ?: return false
            val all = Base64.decode(encoded, Base64.NO_WRAP)
            if (all.size != 48) return false
            val salt = all.copyOfRange(0, 16)
            val expected = all.copyOfRange(16, 48)
            MessageDigest.isEqual(expected, derivePinHash(pin, salt))
        } catch (_: Exception) {
            false
        }
    }

    fun isParentalEnabled(): Boolean = preferences.getBoolean("parental_enabled", false)

    fun setParentalEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("parental_enabled", enabled).apply()
    }

    fun encryptForStorage(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decryptFromStorage(encoded: String): String = decrypt(encoded)

    private fun saveProfiles(profiles: List<UserProfile>) {
        val array = JSONArray().apply {
            profiles.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("name", it.name)
                        .put("isDefault", it.isDefault)
                        .put("activationCode", it.activationCode)
                        .put("username", it.username)
                        .put("password", it.password)
                        .put("avatarId", it.avatarId)
                )
            }
        }
        saveEncrypted("profiles", array.toString())
    }

    private fun sourcesJson(sources: List<SavedSource>) = JSONArray().apply {
        sources.forEach { source ->
            put(
                JSONObject()
                    .put("id", source.id)
                    .put("name", source.name)
                    .put("type", source.type)
                    .put("serverUrl", source.serverUrl)
                    .put("username", source.username)
                    .put("password", source.password)
                    .put("playlistUrl", source.playlistUrl)
                    .put("epgUrl", source.epgUrl)
            )
        }
    }

    private fun derivePinHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun saveEncrypted(key: String, plainText: String) {
        preferences.edit().putString(key, encryptForStorage(plainText)).apply()
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > 12) { "Invalid encrypted payload" }
        val iv = combined.copyOfRange(0, 12)
        val encrypted = combined.copyOfRange(12, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    /** Stores the server-issued device bearer token encrypted with the Android Keystore key. */
    // Non-secret preference only; playlist and credentials remain encrypted.
    fun resumeMode(profile: String): String? = preferences.getString("resume_mode_$profile", null)

    fun setResumeMode(profile: String, mode: String) {
        preferences.edit().putString("resume_mode_$profile", mode).apply()
    }

    fun saveDelivery(profile: String, data: JSONObject) {
        saveEncrypted("remote_source_$profile", data.toString())
    }

    fun delivery(profile: String): JSONObject? = runCatching {
        preferences.getString("remote_source_$profile", null)?.let { JSONObject(decryptFromStorage(it)) }
    }.getOrNull()

    fun saveDeviceAuthToken(token: String) {
        require(token.matches(Regex("^[a-f0-9]{64}$"))) { "Invalid device token" }
        saveEncrypted("device_auth_token", token)
    }

    fun readDeviceAuthToken(): String? = runCatching {
        preferences.getString("device_auth_token", null)
            ?.let(::decryptFromStorage)
            ?.takeIf { it.matches(Regex("^[a-f0-9]{64}$")) }
    }.getOrNull()

    fun clearDeviceAuthToken() {
        preferences.edit().remove("device_auth_token").apply()
    }}
