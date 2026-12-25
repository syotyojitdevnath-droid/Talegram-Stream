package com.dream.app

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Keystore-backed storage for Telegram credentials, the database key, and the PIN hash. */
object Secure {
    private fun prefs(c: Context): SharedPreferences {
        val key = MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            c, "dream_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveCreds(c: Context, id: Int, hash: String) {
        prefs(c).edit().putInt("api_id", id).putString("api_hash", hash).apply()
    }

    fun loadCreds(c: Context): Pair<Int, String>? = try {
        val p = prefs(c)
        val id = p.getInt("api_id", 0)
        val h = p.getString("api_hash", "") ?: ""
        if (id != 0 && h.isNotEmpty()) id to h else null
    } catch (_: Exception) { null }

    fun dbKey(c: Context): ByteArray {
        val p = prefs(c)
        p.getString("dbkey", null)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val k = ByteArray(32).also { SecureRandom().nextBytes(it) }
        p.edit().putString("dbkey", Base64.encodeToString(k, Base64.NO_WRAP)).apply()
        return k
    }

    fun pinEnabled(c: Context): Boolean = try {
        val p = prefs(c)
        p.getBoolean("pin_on", false) && !p.getString("pin_hash", null).isNullOrEmpty()
    } catch (_: Exception) { false }

    fun setPin(c: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf(pin, salt)
        prefs(c).edit()
            .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putBoolean("pin_on", true)
            .apply()
    }

    fun checkPin(c: Context, pin: String): Boolean = try {
        val p = prefs(c)
        val hash = Base64.decode(p.getString("pin_hash", null) ?: return false, Base64.NO_WRAP)
        val salt = Base64.decode(p.getString("pin_salt", null) ?: return false, Base64.NO_WRAP)
        MessageDigest.isEqual(pbkdf(pin, salt), hash)
    } catch (_: Exception) { false }

    fun clearPin(c: Context) {
        try {
            prefs(c).edit().remove("pin_hash").remove("pin_salt").putBoolean("pin_on", false).apply()
        } catch (_: Exception) {}
    }

    fun biometricEnabled(c: Context): Boolean = try {
        prefs(c).getBoolean("bio_on", false)
    } catch (_: Exception) { false }

    fun setBiometric(c: Context, on: Boolean) {
        try { prefs(c).edit().putBoolean("bio_on", on).apply() } catch (_: Exception) {}
    }

    fun pinFailures(c: Context): Pair<Int, Long> = try {
        val p = prefs(c)
        p.getInt("pin_fails", 0) to p.getLong("pin_lock_until", 0L)
    } catch (_: Exception) { 0 to 0L }

    fun notePinFailure(c: Context): Long {
        val (fails, _) = pinFailures(c)
        val next = fails + 1
        val until = if (next >= 5) System.currentTimeMillis() + 30_000 else 0L
        try {
            prefs(c).edit()
                .putInt("pin_fails", if (until > 0) 0 else next)
                .putLong("pin_lock_until", until)
                .apply()
        } catch (_: Exception) {}
        return until
    }

    fun notePinSuccess(c: Context) {
        try { prefs(c).edit().putInt("pin_fails", 0).putLong("pin_lock_until", 0L).apply() } catch (_: Exception) {}
    }

    private fun pbkdf(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
