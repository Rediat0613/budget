package app.budget.et

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** [message] is written for the person using the app. */
open class BackupException(message: String) : Exception(message)

class WrongPasswordException : BackupException("Wrong password, or the file is damaged.")

/**
 * The file format of a backup. It opens with a password alone, so it works on any phone.
 *
 * Layout: magic text, version (1 byte), PBKDF2 rounds (4), salt (16), IV (12), then gzipped content
 * under AES-256-GCM. Everything before the content is authenticated with it.
 */
object BackupFile {
    fun lock(content: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(VERSION).putInt(ROUNDS).put(salt).put(iv).array()
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(content) } }
        return header + cipher(Cipher.ENCRYPT_MODE, password, header).doFinal(zipped.toByteArray())
    }

    fun unlock(file: ByteArray, password: String): ByteArray {
        check(file)
        val header = file.copyOf(HEADER_BYTES)
        val zipped = try {
            cipher(Cipher.DECRYPT_MODE, password, header).doFinal(file, HEADER_BYTES, file.size - HEADER_BYTES)
        } catch (_: GeneralSecurityException) {
            throw WrongPasswordException()
        }
        return GZIPInputStream(ByteArrayInputStream(zipped)).use { it.readBytes() }
    }

    /** Finds a wrong file before asking for its password. */
    fun check(file: ByteArray) {
        if (file.size <= HEADER_BYTES || !file.copyOf(MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException("This is not a Budget backup.")
        }
        if (file[MAGIC.size] != VERSION) {
            throw BackupException("This backup was made by a newer version of Budget. Update the app first.")
        }
        if (rounds(file) !in 1..MOST_ROUNDS) throw BackupException("This backup is damaged.")
    }

    private fun rounds(header: ByteArray) = ByteBuffer.wrap(header).getInt(MAGIC.size + 1)

    private fun cipher(mode: Int, password: String, header: ByteArray): Cipher {
        val saltAt = MAGIC.size + 1 + Int.SIZE_BYTES
        val salt = header.copyOfRange(saltAt, saltAt + SALT_BYTES)
        // Keyboards may add a space at the end, or write one accented letter in two ways.
        val clean = Normalizer.normalize(password.trim(), Normalizer.Form.NFC).toCharArray()
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(clean, salt, rounds(header), KEY_BITS)).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, header, saltAt + SALT_BYTES, IV_BYTES))
            updateAAD(header)
        }
    }

    private val MAGIC = "BUDGET-BACKUP\n".toByteArray()
    private const val VERSION: Byte = 1
    /** OWASP's advice for PBKDF2 with SHA-256. It makes each guess at the password slow. */
    private const val ROUNDS = 600_000
    private const val MOST_ROUNDS = 10_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private val HEADER_BYTES = MAGIC.size + 1 + Int.SIZE_BYTES + SALT_BYTES + IV_BYTES
}
