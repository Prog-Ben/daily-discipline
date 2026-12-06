package com.daily.discipline.data

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Thrown when an encrypted backup cannot be opened — wrong password, or
 * the file is damaged. The message is written for the user, not a log.
 */
class BackupCryptoException(message: String) : Exception(message)

/**
 * Optional password protection for backups (brief section 12).
 *
 * The password is never stored anywhere — not in the file, not in the
 * app. From it, PBKDF2 derives a 256-bit key that encrypts the backup
 * JSON with AES-256-GCM (authenticated encryption: a wrong password or
 * a tampered file fails the tag check instead of producing garbage).
 *
 * Encrypted file layout (all binary, in order):
 * ```
 * "DDB1" (4 bytes, magic) | kdf id (1 byte) | salt (16 bytes)
 * | IV (12 bytes) | ciphertext + 16-byte GCM tag
 * ```
 * The magic bytes are what tell the app a file is encrypted at all, so
 * the UI only asks for a password when the file really needs one.
 *
 * Key derivation: PBKDF2-HmacSHA256 with 120,000 iterations. That
 * algorithm only exists on Android API 26+, and the app's minSdk is 23,
 * so on older devices it falls back to PBKDF2-HmacSHA1 with 200,000
 * iterations (still a sound password KDF — the hash is a key-stretching
 * function here, not a collision target). The kdf id byte in the header
 * records which one was used, so decryption always reproduces the
 * right key on any device.
 *
 * Losing the password makes the backup unrecoverable. There is no
 * recovery key, no reset link, no back door — that is the whole point of
 * the encryption, and the UI must say so plainly before the user sets
 * a password.
 */
object BackupCrypto {

    private val MAGIC = byteArrayOf(0x44, 0x44, 0x42, 0x31) // "DDB1"
    private const val KDF_SHA256: Byte = 1
    private const val KDF_SHA1: Byte = 2
    private const val ITERATIONS_SHA256 = 120_000
    private const val ITERATIONS_SHA1 = 200_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    /** Total header size: magic + kdf id + salt + IV. */
    private const val HEADER_BYTES = 4 + 1 + SALT_BYTES + IV_BYTES

    /** True when these bytes are a password-protected backup (magic present). */
    fun isEncryptedBackup(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size) return false
        return MAGIC.indices.all { bytes[it] == MAGIC[it] }
    }

    /**
     * Encrypts backup JSON bytes. The password array is NOT cleared here —
     * the caller ([BackupManager]) clears it after the export finishes,
     * so one password can cover a validate-then-import round trip if the
     * caller chooses. Empty passwords are rejected: use a plain export
     * instead of an "encrypted" one with no password.
     */
    fun encryptBackup(plaintext: ByteArray, password: CharArray): ByteArray {
        require(password.isNotEmpty()) { "Password must not be empty." }
        val kdfId = preferredKdfId()
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt, kdfId)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            val ciphertext = cipher.doFinal(plaintext)
            val out = ByteArray(HEADER_BYTES + ciphertext.size)
            var pos = 0
            MAGIC.copyInto(out, pos); pos += MAGIC.size
            out[pos++] = kdfId
            salt.copyInto(out, pos); pos += SALT_BYTES
            iv.copyInto(out, pos); pos += IV_BYTES
            ciphertext.copyInto(out, pos)
            return out
        } finally {
            key.fill(0)
        }
    }

    /**
     * Decrypts an encrypted backup back to its JSON bytes.
     * @throws BackupFormatException if the bytes are not an encrypted backup at all.
     * @throws BackupCryptoException if the password is wrong or the file is damaged.
     */
    fun decryptBackup(bytes: ByteArray, password: CharArray): ByteArray {
        if (!isEncryptedBackup(bytes)) {
            throw BackupFormatException(
                "This file is not a password-protected Daily Discipline backup."
            )
        }
        if (bytes.size < HEADER_BYTES + GCM_TAG_BITS / 8) {
            throw BackupFormatException("This backup file is too short to be valid.")
        }
        if (password.isEmpty()) {
            throw BackupCryptoException(
                "This backup is password-protected. Enter the password you used when you exported it."
            )
        }
        val kdfId = bytes[MAGIC.size]
        val salt = bytes.copyOfRange(MAGIC.size + 1, MAGIC.size + 1 + SALT_BYTES)
        val iv = bytes.copyOfRange(
            MAGIC.size + 1 + SALT_BYTES,
            MAGIC.size + 1 + SALT_BYTES + IV_BYTES
        )
        val ciphertext = bytes.copyOfRange(HEADER_BYTES, bytes.size)
        val key = deriveKey(password, salt, kdfId)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            return cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw BackupCryptoException(
                "Wrong password, or this backup file is damaged. Check the password and try again."
            )
        } finally {
            key.fill(0)
        }
    }

    /** SHA-256 KDF when the device has it (API 26+), SHA-1 KDF otherwise. */
    private fun preferredKdfId(): Byte = try {
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        KDF_SHA256
    } catch (e: Exception) {
        KDF_SHA1
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, kdfId: Byte): ByteArray {
        val (algorithm, iterations) = when (kdfId) {
            KDF_SHA256 -> "PBKDF2WithHmacSHA256" to ITERATIONS_SHA256
            KDF_SHA1 -> "PBKDF2WithHmacSHA1" to ITERATIONS_SHA1
            else -> throw BackupFormatException(
                "This backup was made with a key method this app does not recognize."
            )
        }
        val factory = try {
            SecretKeyFactory.getInstance(algorithm)
        } catch (e: java.security.NoSuchAlgorithmException) {
            throw BackupCryptoException(
                "This device cannot open password-protected backups."
            )
        }
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
