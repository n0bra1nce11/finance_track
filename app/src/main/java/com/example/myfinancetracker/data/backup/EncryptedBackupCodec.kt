package com.example.myfinancetracker.data.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-protected, authenticated wrapper around the regular JSON backup. */
object EncryptedBackupCodec {
    const val PREFIX = "MFT-ENC-1:"
    private const val ITERATIONS = 210_000
    private const val SALT_SIZE = 16
    private const val NONCE_SIZE = 12

    fun encrypt(plainText: String, password: String): String {
        require(password.length >= 8) { "Use a backup password of at least 8 characters" }
        val salt = ByteArray(SALT_SIZE).also(SecureRandom()::nextBytes)
        val nonce = ByteArray(NONCE_SIZE).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(salt + nonce + ciphertext)
    }

    @Throws(BackupFormatException::class)
    fun decrypt(payload: String, password: String): String {
        if (!payload.startsWith(PREFIX)) throw BackupFormatException("This is not an encrypted My Finance Tracker backup.")
        try {
            val bytes = Base64.getDecoder().decode(payload.removePrefix(PREFIX).trim())
            if (bytes.size <= SALT_SIZE + NONCE_SIZE + 16) throw IllegalArgumentException("Short file")
            val salt = bytes.copyOfRange(0, SALT_SIZE)
            val nonce = bytes.copyOfRange(SALT_SIZE, SALT_SIZE + NONCE_SIZE)
            val ciphertext = bytes.copyOfRange(SALT_SIZE + NONCE_SIZE, bytes.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
            return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        } catch (e: Exception) {
            throw BackupFormatException("Wrong password or damaged encrypted backup. Nothing was restored.")
        }
    }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }
}
