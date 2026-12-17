package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM credential vault using Android Keystore.
 * Stores OAuth tokens, client secrets, and third-party API keys encrypted at rest.
 * Never exposes full secret values back to UI after saving.
 */
class SecureCredentialVault(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSecret(userId: String, keyName: String, rawSecret: String) {
        require(userId.isNotBlank()) { "Authenticated userId required" }
        val trimmed = rawSecret.trim()
        if (trimmed.isEmpty()) return
        val encrypted = encrypt(trimmed)
        prefs.edit().putString(scopedKey(userId, keyName), encrypted).apply()
    }

    fun getSecret(userId: String, keyName: String): String? {
        if (userId.isBlank()) return null
        val encoded = prefs.getString(scopedKey(userId, keyName), null) ?: return null
        return decrypt(encoded)
    }

    fun hasSecret(userId: String, keyName: String): Boolean {
        return !getSecret(userId, keyName).isNullOrBlank()
    }

    fun getMaskedHint(userId: String, keyName: String): String {
        val value = getSecret(userId, keyName) ?: return "Not configured"
        return maskSecret(value)
    }

    fun deleteSecret(userId: String, keyName: String) {
        prefs.edit().remove(scopedKey(userId, keyName)).apply()
    }

    fun wipeAllForUser(userId: String) {
        val prefix = "${userId}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun scopedKey(userId: String, keyName: String): String = "${userId}_${keyName}"

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val combined = ByteArray(1 + iv.size + cipherBytes.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Encryption failed; refusing plaintext fallback", e)
            throw IllegalStateException("Secure credential encryption failed", e)
        }
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLength = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLength)
            val cipherBytes = combined.copyOfRange(1 + ivLength, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Decryption failed for stored secret", e)
            null
        }
    }

    companion object {
        private const val TAG = "SecureCredentialVault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "shivam_ai_vault_aes_256"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "shivam_ai_encrypted_vault"

        const val KEY_GOOGLE_OAUTH_CLIENT_ID = "google_oauth_client_id"
        const val KEY_GOOGLE_OAUTH_CLIENT_SECRET = "google_oauth_client_secret"
        const val KEY_YOUTUBE_ACCESS_TOKEN = "youtube_access_token"
        const val KEY_YOUTUBE_REFRESH_TOKEN = "youtube_refresh_token"
        const val KEY_META_APP_ID = "meta_app_id"
        const val KEY_META_APP_SECRET = "meta_app_secret"
        const val KEY_INSTAGRAM_ACCESS_TOKEN = "instagram_access_token"
        const val KEY_FACEBOOK_PAGE_TOKEN = "facebook_page_token"
        const val KEY_FACEBOOK_PAGE_ID = "facebook_page_id"
        const val KEY_INSTAGRAM_IG_USER_ID = "instagram_ig_user_id"
        const val KEY_TTS_API_KEY = "tts_api_key"
        const val KEY_VIDEO_WORKER_URL = "video_worker_url"
        const val KEY_VIDEO_WORKER_TOKEN = "video_worker_token"
        const val KEY_CLOUD_STORAGE_BUCKET = "cloud_storage_bucket"
        const val KEY_CLOUD_STORAGE_KEY = "cloud_storage_key"

        fun maskSecret(secret: String): String {
            val clean = secret.trim()
            if (clean.length <= 6) return "••••••"
            return "${clean.take(3)}••••••••${clean.takeLast(3)}"
        }
    }
}
