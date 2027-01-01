package com.samiiino.gallery.integration

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal enum class PinResult { REAL, DECOY, WRONG, WAIT }

/** The app PINs, kept only as salted hashes, and the other small privacy choices. */
internal class PrivacyStore(context: Context) {
    private val stored = context.getSharedPreferences("gallery_privacy", Context.MODE_PRIVATE)

    val hasPin: Boolean get() = stored.contains(REAL)
    val hasDecoy: Boolean get() = stored.contains(DECOY)
    var decoyAlbum: Long
        get() = stored.getLong("decoy_album", 0)
        set(value) = stored.edit().putLong("decoy_album", value).apply()
    var shakeToClose: Boolean
        get() = stored.getBoolean("shake_to_close", false)
        set(value) = stored.edit().putBoolean("shake_to_close", value).apply()

    /** False when it is the same as the decoy PIN, which would make one of them unreachable. */
    fun setPin(pin: String): Boolean {
        if (matches(DECOY, pin)) return false
        stored.edit().putString(REAL, hash(pin)).apply()
        return true
    }

    fun setDecoy(pin: String): Boolean {
        if (matches(REAL, pin)) return false
        stored.edit().putString(DECOY, hash(pin)).apply()
        return true
    }

    fun removePin() = stored.edit().remove(REAL).remove(DECOY).apply()

    fun removeDecoy() = stored.edit().remove(DECOY).apply()

    /** Five wrong tries start a half-minute pause. */
    fun check(pin: String): PinResult {
        val now = System.currentTimeMillis()
        val until = stored.getLong("until", 0)
        if (now < until && until - now <= PAUSE) return PinResult.WAIT
        val found = when {
            matches(REAL, pin) -> PinResult.REAL
            matches(DECOY, pin) -> PinResult.DECOY
            else -> PinResult.WRONG
        }
        val failures = if (found == PinResult.WRONG) stored.getInt("failures", 0) + 1 else 0
        stored.edit().putInt("failures", if (failures >= TRIES) 0 else failures)
            .putLong("until", if (failures >= TRIES) now + PAUSE else 0).apply()
        return found
    }

    private fun hash(pin: String): String {
        var salt = stored.getString("salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        if (salt == null) {
            salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            stored.edit().putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP)).commit()
        }
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded
        return Base64.encodeToString(key, Base64.NO_WRAP)
    }

    private fun matches(name: String, pin: String): Boolean {
        val kept = stored.getString(name, null) ?: return false
        return MessageDigest.isEqual(kept.toByteArray(), hash(pin).toByteArray())
    }

    private companion object {
        const val REAL = "pin"
        const val DECOY = "decoy_pin"
        const val TRIES = 5
        const val PAUSE = 30_000L
    }
}
