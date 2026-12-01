package com.goldeniptv.player.core.backup

import android.util.Base64
import com.goldeniptv.player.data.model.SavedSource
import com.goldeniptv.player.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable backup payload. Secrets are encrypted with a user passphrase before leaving the device. */
data class GoldenBackupPayload(
    val sources: List<SavedSource>,
    val profiles: List<UserProfile>,
    val activeSourceId: String,
    val activeProfileId: String
)

object EncryptedBackup {
    private const val FORMAT = "GOLDEN-IPTV-ENCRYPTED-BACKUP"
    private const val VERSION = 1
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256

    fun create(payload: GoldenBackupPayload, passphrase: String): ByteArray {
        require(passphrase.length >= 10) { "Backup passphrase must contain at least 10 characters." }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(toJson(payload).toByteArray(Charsets.UTF_8))
        val envelope = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .put("payload", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    fun restore(bytes: ByteArray, passphrase: String): GoldenBackupPayload {
        require(passphrase.length >= 10) { "Enter the passphrase used when this backup was created." }
        val envelope = JSONObject(bytes.toString(Charsets.UTF_8))
        require(envelope.optString("format") == FORMAT) { "This is not a WAJED PLAY backup file." }
        require(envelope.optInt("version") == VERSION) { "This backup version is not supported by this app." }
        val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val encrypted = Base64.decode(envelope.getString("payload"), Base64.NO_WRAP)
        require(salt.size == 16 && iv.size == 12 && encrypted.isNotEmpty()) { "The backup file is incomplete." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(deriveKey(passphrase, salt), "AES"), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(encrypted).toString(Charsets.UTF_8)
        return fromJson(JSONObject(plain))
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun toJson(payload: GoldenBackupPayload): String {
        val sources = JSONArray().apply {
            payload.sources.forEach { source ->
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
        val profiles = JSONArray().apply {
            payload.profiles.forEach { profile ->
                put(
                    JSONObject()
                        .put("id", profile.id)
                        .put("name", profile.name)
                        .put("isDefault", profile.isDefault)
                        .put("activationCode", profile.activationCode)
                        .put("username", profile.username)
                        .put("password", profile.password)
                        .put("avatarId", profile.avatarId)
                )
            }
        }
        return JSONObject()
            .put("createdAt", System.currentTimeMillis())
            .put("sources", sources)
            .put("profiles", profiles)
            .put("activeSourceId", payload.activeSourceId)
            .put("activeProfileId", payload.activeProfileId)
            .toString()
    }

    private fun fromJson(json: JSONObject): GoldenBackupPayload {
        val sourcesJson = json.optJSONArray("sources") ?: JSONArray()
        val profilesJson = json.optJSONArray("profiles") ?: JSONArray()
        val sources = buildList {
            for (index in 0 until sourcesJson.length()) {
                val source = sourcesJson.optJSONObject(index) ?: continue
                val id = source.optString("id")
                val name = source.optString("name")
                if (id.isBlank() || name.isBlank()) continue
                add(
                    SavedSource(
                        id = id,
                        name = name,
                        type = source.optString("type", "M3U"),
                        serverUrl = source.optString("serverUrl"),
                        username = source.optString("username"),
                        password = source.optString("password"),
                        playlistUrl = source.optString("playlistUrl"),
                        epgUrl = source.optString("epgUrl")
                    )
                )
            }
        }.distinctBy { it.id }
        val parsedProfiles = buildList {
            for (index in 0 until profilesJson.length()) {
                val profile = profilesJson.optJSONObject(index) ?: continue
                val id = profile.optString("id")
                val name = profile.optString("name")
                if (id.isNotBlank() && name.isNotBlank()) {
                    add(
                        UserProfile(
                            id = id,
                            name = name,
                            isDefault = profile.optBoolean("isDefault", false),
                            activationCode = profile.optString("activationCode"),
                            username = profile.optString("username"),
                            password = profile.optString("password"),
                            avatarId = profile.optInt("avatarId", 0)
                        )
                    )
                }
            }
        }.distinctBy { it.id }
        val profiles = if (parsedProfiles.any { it.id == "default" }) parsedProfiles
            else listOf(UserProfile("default", "Main Profile", true)) + parsedProfiles
        val activeProfile = json.optString("activeProfileId", "default")
            .takeIf { id -> profiles.any { it.id == id } } ?: "default"
        val activeSource = json.optString("activeSourceId", "")
            .takeIf { id -> sources.any { it.id == id } }.orEmpty()
        return GoldenBackupPayload(sources, profiles, activeSource, activeProfile)
    }
}
