package com.ais.vehiclediagnostics.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.content.SharedPreferences
import android.util.Log
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encryption at rest for the key vault (saved keys incl. cut codes,
 * and key photos). AES-256-GCM with a key generated inside the
 * Android Keystore — the key never leaves the device hardware-backed
 * store and is excluded from backup, so vault data copied off the
 * phone is unreadable.
 *
 * Text form: "enc:v1:" + Base64(iv || ciphertext).
 * File form: magic "CSMENC1" + iv(12) + ciphertext.
 */
object VaultCrypto {

    private const val ALIAS = "cosmic_key_vault"
    private const val PREFIX = "enc:v1:"
    private val MAGIC = "CSMENC1".toByteArray(Charsets.US_ASCII)
    private const val IV_LEN = 12
    private const val TAG_BITS = 128

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore"
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun encryptText(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    fun isEncryptedText(value: String): Boolean = value.startsWith(PREFIX)

    /** Null when the value isn't ours or can't be decrypted (key gone). */
    fun decryptText(value: String): String? {
        if (!isEncryptedText(value)) return null
        return try {
            val sealed = Base64.decode(value.removePrefix(PREFIX), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, key(),
                GCMParameterSpec(TAG_BITS, sealed.copyOfRange(0, IV_LEN))
            )
            String(
                cipher.doFinal(sealed.copyOfRange(IV_LEN, sealed.size)),
                Charsets.UTF_8
            )
        } catch (_: Exception) {
            null
        }
    }

    /** Encrypts a photo file in place. Already-encrypted files are left alone. */
    fun encryptFileInPlace(file: File) {
        val plain = file.readBytes()
        if (isEncryptedBytes(plain)) return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        file.writeBytes(MAGIC + cipher.iv + cipher.doFinal(plain))
    }

    /**
     * Decrypted photo bytes. A legacy plaintext photo is returned
     * as-is and encrypted in place for next time.
     */
    fun readFileDecrypted(file: File): ByteArray? = try {
        val raw = file.readBytes()
        if (!isEncryptedBytes(raw)) {
            runCatching { encryptFileInPlace(file) }
            raw
        } else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, key(),
                GCMParameterSpec(
                    TAG_BITS,
                    raw.copyOfRange(MAGIC.size, MAGIC.size + IV_LEN)
                )
            )
            cipher.doFinal(raw.copyOfRange(MAGIC.size + IV_LEN, raw.size))
        }
    } catch (_: Exception) {
        null
    }

    /** Encrypt, or null on Keystore failure — caller must not fall back to plaintext for sensitive data. */
    fun encryptTextOrNull(plain: String): String? = runCatching { encryptText(plain) }.getOrNull()

    /**
     * Read a sensitive preference: decrypts encrypted values, and
     * migrates a legacy plaintext value to encrypted form in place
     * (same key) before returning it. Undecryptable returns null and
     * leaves the ciphertext untouched.
     */
    fun readEncryptedPref(prefs: SharedPreferences, key: String): String? {
        // Type-safe: an older build may have stored this key as a
        // non-String; getString would throw ClassCastException and,
        // on a startup read, crash the app before it opens.
        val raw = try {
            prefs.getString(key, null)
        } catch (e: ClassCastException) {
            Log.e("CosmicVault", "Pref $key has unexpected type; ignoring", e)
            null
        } ?: return null
        if (isEncryptedText(raw)) return decryptText(raw)
        val enc = encryptTextOrNull(raw)
        // Fail closed: plaintext sensitive data is never left behind
        // or returned if Keystore encryption is unavailable.
        val editor = prefs.edit()
        if (enc == null) editor.remove(key) else editor.putString(key, enc)
        return if (editor.commit() && enc != null) raw else null
    }

    /**
     * Eagerly migrate sensitive preferences before any feature reads
     * them. Plaintext is replaced synchronously; if encryption fails,
     * plaintext is removed rather than retained as a fallback.
     */
    fun migrateEncryptedPrefs(prefs: SharedPreferences, keys: Collection<String>) {
        val editor = prefs.edit()
        var changed = false
        for (key in keys) {
            val raw = try {
                prefs.getString(key, null)
            } catch (e: ClassCastException) {
                Log.e("CosmicVault", "Pref $key has unexpected type; skipping migration", e)
                null
            } ?: continue
            if (isEncryptedText(raw)) continue
            val enc = encryptTextOrNull(raw)
            if (enc == null) editor.remove(key) else editor.putString(key, enc)
            changed = true
        }
        if (changed) editor.commit()
    }

    /** Write a sensitive preference encrypted. False = Keystore failed; plaintext is removed, never written. */
    fun writeEncryptedPref(prefs: SharedPreferences, key: String, value: String?): Boolean {
        if (value == null) return prefs.edit().remove(key).commit()
        val enc = encryptTextOrNull(value)
        val editor = prefs.edit()
        if (enc == null) editor.remove(key) else editor.putString(key, enc)
        return editor.commit() && enc != null
    }

    private fun isEncryptedBytes(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.size + IV_LEN &&
            MAGIC.indices.all { bytes[it] == MAGIC[it] }
}
