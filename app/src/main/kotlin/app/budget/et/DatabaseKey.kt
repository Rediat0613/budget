package app.budget.et

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LockedDataException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The database is encrypted with a random key. That key is stored encrypted by a second one, which
 * lives in the phone's secure hardware and cannot be copied off it.
 *
 * It does not ask for a fingerprint, because messages must be saved while the phone is locked.
 */
class DatabaseKey(private val context: Context, private val databaseName: String) {
    private val prefs = context.getSharedPreferences("$databaseName-key", Context.MODE_PRIVATE)

    /** In the form SQLCipher takes as a ready-made key. */
    fun load(): ByteArray {
        val stored = prefs.getString(WRAPPED, null)
        val key = when {
            stored != null -> unwrap(stored)
            // A new key could not open the old file, so never replace a lost one silently.
            context.getDatabasePath(databaseName).exists() -> throw LockedDataException("The key is missing")
            else -> create()
        }
        return "x'${key.joinToString("") { "%02x".format(it) }}'".toByteArray()
    }

    private fun create(): ByteArray {
        val key = ByteArray(32).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(ALGORITHM).apply { init(Cipher.ENCRYPT_MODE, hardwareKey() ?: newHardwareKey()) }
        val wrapped = cipher.iv + cipher.doFinal(key)
        val saved = prefs.edit().putString(WRAPPED, Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit()
        if (!saved) throw LockedDataException("The key could not be saved")
        return key
    }

    private fun unwrap(stored: String): ByteArray = try {
        val wrapped = Base64.decode(stored, Base64.NO_WRAP)
        val hardwareKey = hardwareKey() ?: throw LockedDataException("The hardware key is missing")
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, hardwareKey, GCMParameterSpec(TAG_BITS, wrapped, 0, IV_BYTES))
        cipher.doFinal(wrapped, IV_BYTES, wrapped.size - IV_BYTES)
    } catch (e: LockedDataException) {
        throw e
    } catch (e: Exception) {
        throw LockedDataException("The key could not be read", e)
    }

    private fun hardwareKey(): SecretKey? =
        KeyStore.getInstance(PROVIDER).apply { load(null) }.getKey(databaseName, null) as SecretKey?

    private fun newHardwareKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(
                KeyGenParameterSpec.Builder(
                    databaseName, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }

    private companion object {
        const val WRAPPED = "wrapped"
        const val PROVIDER = "AndroidKeyStore"
        const val ALGORITHM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
