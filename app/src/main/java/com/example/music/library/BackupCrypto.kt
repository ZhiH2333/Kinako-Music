package com.example.music.library

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private val magic = "KINAKO1".toByteArray(Charsets.US_ASCII)

    fun looksEncrypted(bytes: ByteArray): Boolean =
        bytes.size > magic.size && bytes.copyOfRange(0, magic.size).contentEquals(magic)

    fun encrypt(plain: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain)
        return magic + salt + iv + encrypted
    }

    fun decrypt(payload: ByteArray, password: String): ByteArray {
        require(looksEncrypted(payload)) { "不是 Kinako 加密备份" }
        val salt = payload.copyOfRange(magic.size, magic.size + 16)
        val iv = payload.copyOfRange(magic.size + 16, magic.size + 28)
        val encrypted = payload.copyOfRange(magic.size + 28, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(encrypted)
    }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }
}
