package com.example.monooffice.core.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object MonoSecurityHelper {

    private const val PBKDF2_ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private val secureRandom = SecureRandom()

    fun generateSaltHex(lengthBytes: Int = 16): String {
        val bytes = ByteArray(lengthBytes)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, saltHex: String = generateSaltHex()): String {
        val keyBytes = deriveKeyBytes(password, saltHex)
        val digestHex = keyBytes.joinToString("") { "%02x".format(it) }
        return "$saltHex:$digestHex"
    }

    fun verifyPassword(password: String, storedSaltAndHash: String): Boolean {
        val parts = storedSaltAndHash.split(":")
        if (parts.size != 2) return false
        val salt = parts[0]
        val expected = hashPassword(password, salt)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            storedSaltAndHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun createSignatureSeal(signerName: String, payloadText: String): String {
        val timestamp = System.currentTimeMillis()
        val digest = sha256Hex("$signerName|$timestamp|$payloadText")
        return "Signed by $signerName • SHA-256 ${digest.take(16).uppercase()}"
    }

    fun encryptAesGcm(plainText: String, password: String): String {
        val saltHex = generateSaltHex(16)
        val key = SecretKeySpec(deriveKeyBytes(password, saltHex), "AES")
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$saltHex:$ivB64:$cipherB64"
    }

    fun decryptAesGcm(encryptedPayload: String, password: String): Result<String> = runCatching {
        val parts = encryptedPayload.split(":")
        require(parts.size == 3) { "Invalid encrypted payload" }
        val saltHex = parts[0]
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
        val key = SecretKeySpec(deriveKeyBytes(password, saltHex), "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun deriveKeyBytes(password: String, saltHex: String): ByteArray {
        val spec = PBEKeySpec(
            password.toCharArray(),
            saltHex.toByteArray(Charsets.UTF_8),
            PBKDF2_ITERATIONS,
            KEY_LENGTH_BITS
        )
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
