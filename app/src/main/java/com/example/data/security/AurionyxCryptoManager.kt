package com.example.data.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "AurionyxCryptoManager"

/**
 * Unified Aurionyx Ecosystem Cryptography Manager (aligned with LDock security architecture):
 * - PBKDF2-HMAC-SHA256 key derivation (600,000 iterations for new exports, 256-bit key, API 24+ compatible)
 * - AES-256-GCM authenticated encryption (12-byte IV, 128-bit GCM auth tag)
 * - Constant-time PIN hash verification
 * - Encrypted local security vault (aurionyx_vault.enc) backed by AndroidKeyStore
 * - Encrypted portable profile backup envelope serialization/deserialization
 */
object AurionyxCryptoManager {

    const val PBKDF2_ITERATIONS = 600_000
    const val PIN_ITERATIONS = 100_000
    const val KEY_LENGTH_BITS = 256
    const val SALT_BYTES = 16
    const val GCM_IV_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val BACKUP_FORMAT_MAGIC = "AURIONYX_LAPLAYER_ENCRYPTED_V2"
    private const val LEGACY_BACKUP_FORMAT_MAGIC = "AURIONYX_LAPLAYER_ENCRYPTED_V1"
    private const val MAX_BACKUP_CIPHERTEXT_BYTES = 100 * 1024 * 1024

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val VAULT_KEY_ALIAS = "aurionyx_laplayer_vault_aes256_v1"
    private const val VAULT_FILE_NAME = "aurionyx_profile_vault.enc"

    private val secureRandom by lazy { SecureRandom() }

    private fun backupEnvelopeAad(format: String, iterations: Int): ByteArray =
        "$format|Aurionyx|PBKDF2WithHmacSHA256|$iterations|AES-256-GCM".toByteArray(Charsets.UTF_8)

    data class PinCredentials(
        val hashBase64: String,
        val saltBase64: String
    )

    fun generateSalt(length: Int = SALT_BYTES): ByteArray {
        val bytes = ByteArray(length)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    /**
     * Derives a 256-bit AES key using PBKDF2-HMAC-SHA256.
     * Falls back cleanly to RFC 2898 HMAC-SHA256 implementation on API 24-25 devices
     * where SecretKeyFactory("PBKDF2WithHmacSHA256") is absent.
     */
    fun deriveKeyPbkdf2(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int = PBKDF2_ITERATIONS,
        keyLengthBits: Int = KEY_LENGTH_BITS
    ): ByteArray {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                val spec = PBEKeySpec(passphrase, salt, iterations, keyLengthBits)
                return try {
                    factory.generateSecret(spec).encoded
                } finally {
                    spec.clearPassword()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Falling back to Mac PBKDF2WithHmacSHA256: ${t.message}")
            }
        }
        val encodedPassword = StandardCharsets.UTF_8.newEncoder().encode(CharBuffer.wrap(passphrase))
        val passwordBytes = ByteArray(encodedPassword.remaining())
        encodedPassword.get(passwordBytes)
        if (encodedPassword.hasArray()) encodedPassword.array().fill(0)
        return pbkdf2HmacSha256Fallback(
            passwordBytes = passwordBytes,
            salt = salt,
            iterations = iterations,
            keyBytes = keyLengthBits / 8
        )
    }

    private fun pbkdf2HmacSha256Fallback(
        passwordBytes: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyBytes: Int
    ): ByteArray {
        try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
            val dk = ByteArray(keyBytes)
            val blockCount = (keyBytes + 31) / 32
            var offset = 0
            for (block in 1..blockCount) {
                val intBlock = ByteBuffer.allocate(4).putInt(block).array()
                mac.update(salt)
                var u = mac.doFinal(intBlock)
                val t = u.copyOf()
                for (i in 2..iterations) {
                    u = mac.doFinal(u)
                    for (j in t.indices) {
                        t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                    }
                }
                val copyLen = minOf(32, keyBytes - offset)
                System.arraycopy(t, 0, dk, offset, copyLen)
                offset += copyLen
                u.fill(0)
                t.fill(0)
                intBlock.fill(0)
            }
            return dk
        } finally {
            passwordBytes.fill(0)
        }
    }

    fun hashPin(pin: String): PinCredentials {
        val salt = generateSalt(SALT_BYTES)
        val chars = pin.toCharArray()
        val derived = try {
            deriveKeyPbkdf2(chars, salt, PIN_ITERATIONS, KEY_LENGTH_BITS)
        } finally {
            chars.fill('\u0000')
        }
        return try {
            PinCredentials(
                hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
                saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            )
        } finally {
            derived.fill(0)
            salt.fill(0)
        }
    }

    fun verifyPin(pin: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (pin.isBlank() || expectedHashBase64.isBlank() || saltBase64.isBlank()) return false
        return try {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val chars = pin.toCharArray()
            val candidate = try {
                deriveKeyPbkdf2(chars, salt, PIN_ITERATIONS, KEY_LENGTH_BITS)
            } finally {
                chars.fill('\u0000')
            }
            try {
                MessageDigest.isEqual(candidate, expected)
            } finally {
                candidate.fill(0)
                expected.fill(0)
                salt.fill(0)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "PIN verification error: ${t.message}")
            false
        }
    }

    fun encryptAesGcm(plaintext: ByteArray, keyBytes: ByteArray, aad: ByteArray? = null): Pair<ByteArray, ByteArray> {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
        if (aad != null) cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return Pair(iv, ciphertext)
    }

    fun decryptAesGcm(ciphertext: ByteArray, iv: ByteArray, keyBytes: ByteArray, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
        if (aad != null) cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    /**
     * Wraps JSON payload into a tamper-evident AES-256-GCM + PBKDF2-HMAC-SHA256 .laplayer envelope.
     */
    fun encryptBackupEnvelope(plaintextJson: String, passphrase: String): String {
        require(passphrase.length >= 12) { "Backup passwords must contain at least 12 characters" }
        val plaintext = plaintextJson.toByteArray(Charsets.UTF_8)
        require(plaintext.size <= MAX_BACKUP_CIPHERTEXT_BYTES - GCM_TAG_BITS / 8) { "Backup payload is too large" }
        val salt = generateSalt(SALT_BYTES)
        val chars = passphrase.toCharArray()
        val key = try {
            deriveKeyPbkdf2(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        } finally {
            chars.fill('\u0000')
        }
        return try {
            val aad = backupEnvelopeAad(BACKUP_FORMAT_MAGIC, PBKDF2_ITERATIONS)
            val (iv, ciphertext) = encryptAesGcm(plaintext, key, aad)
            JSONObject().apply {
                put("format", BACKUP_FORMAT_MAGIC)
                put("ecosystem", "Aurionyx")
                put("kdf", "PBKDF2WithHmacSHA256")
                put("iterations", PBKDF2_ITERATIONS)
                put("cipher", "AES-256-GCM")
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                put("createdAt", System.currentTimeMillis())
            }.toString(2)
        } finally {
            key.fill(0)
            plaintext.fill(0)
        }
    }

    fun isEncryptedBackupEnvelope(rawText: String): Boolean {
        val trimmed = rawText.trimStart()
        if (!trimmed.startsWith("{")) return false
        return try {
            val obj = JSONObject(trimmed)
            obj.optString("format") == BACKUP_FORMAT_MAGIC ||
                obj.has("salt") || obj.has("iv") || obj.has("ciphertext") || obj.has("kdf") || obj.has("cipher")
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Decrypts a .laplayer encrypted envelope using the user's passphrase.
     * Throws AEADBadTagException / GeneralSecurityException when passphrase is invalid.
     */
    fun decryptBackupEnvelope(rawEnvelope: String, passphrase: String): String {
        val obj = JSONObject(rawEnvelope)
        val format = obj.optString("format")
        if (format != BACKUP_FORMAT_MAGIC && format != LEGACY_BACKUP_FORMAT_MAGIC) {
            throw IllegalArgumentException("Unsupported encrypted backup format")
        }
        if (obj.optString("ecosystem") != "Aurionyx") {
            throw IllegalArgumentException("Unsupported backup ecosystem")
        }
        val iterations = obj.optInt("iterations", -1)
        if (iterations !in 100_000..1_000_000) throw IllegalArgumentException("Unsupported PBKDF2 work factor")
        if (obj.optString("kdf") != "PBKDF2WithHmacSHA256" || obj.optString("cipher") != "AES-256-GCM") throw IllegalArgumentException("Unsupported backup cryptography")
        val salt = Base64.decode(obj.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(obj.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(obj.getString("ciphertext"), Base64.NO_WRAP)
        require(salt.size == SALT_BYTES) { "Invalid backup salt" }
        require(iv.size == GCM_IV_BYTES) { "Invalid backup nonce" }
        require(ciphertext.size >= GCM_TAG_BITS / 8) { "Invalid backup ciphertext" }
        require(ciphertext.size <= MAX_BACKUP_CIPHERTEXT_BYTES) { "Backup file is too large" }

        val chars = passphrase.toCharArray()
        val key = try {
            deriveKeyPbkdf2(chars, salt, iterations, KEY_LENGTH_BITS)
        } finally {
            chars.fill('\u0000')
        }
        return try {
            val aad = if (format == BACKUP_FORMAT_MAGIC) backupEnvelopeAad(format, iterations) else null
            val decrypted = decryptAesGcm(ciphertext, iv, key, aad)
            try {
                String(decrypted, Charsets.UTF_8)
            } finally {
                decrypted.fill(0)
            }
        } finally {
            key.fill(0)
        }
    }

    /**
     * Encrypts and stores an at-rest cryptographic vault snapshot of user profile,
     * playlists, equalizer settings, themes, and Audio Pins using AndroidKeyStore AES-256-GCM.
     */
    suspend fun writeEncryptedVault(context: Context, jsonPayload: String) = withContext(Dispatchers.IO) {
        try {
            val vaultFile = File(context.filesDir, VAULT_FILE_NAME)
            val keyStoreKey = getOrCreateVaultSecretKey(context)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keyStoreKey)
            val iv = cipher.iv
            val vaultAad = "Aurionyx|profile-vault|2|AES-256-GCM-KEYSTORE".toByteArray(Charsets.UTF_8)
            cipher.updateAAD(vaultAad)
            val plaintext = jsonPayload.toByteArray(Charsets.UTF_8)
            val ciphertext = try {
                cipher.doFinal(plaintext)
            } finally {
                plaintext.fill(0)
                vaultAad.fill(0)
            }

            val wrapper = JSONObject().apply {
                put("version", 2)
                put("cipher", "AES-256-GCM-KEYSTORE")
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("payload", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                put("updatedAt", System.currentTimeMillis())
            }
            val temporary = File(context.filesDir, "$VAULT_FILE_NAME.tmp")
            FileOutputStream(temporary).use { stream ->
                stream.write(wrapper.toString().toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            if (!temporary.renameTo(vaultFile)) {
                temporary.delete()
                error("Could not atomically replace the encrypted vault")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Encrypted vault write failed; no plaintext fallback will be created", t)
            throw IllegalStateException("Secure local vault is unavailable", t)
        }
    }

    suspend fun readEncryptedVault(context: Context): String? = withContext(Dispatchers.IO) {
        try {
            val vaultFile = File(context.filesDir, VAULT_FILE_NAME)
            if (!vaultFile.exists()) return@withContext null
            val wrapper = JSONObject(vaultFile.readText(Charsets.UTF_8))
            val version = wrapper.optInt("version", -1)
            require(version == 1 || version == 2) { "Unsupported vault version" }
            require(wrapper.optString("cipher") == "AES-256-GCM-KEYSTORE") { "Unsupported vault cipher" }
            val iv = Base64.decode(wrapper.getString("iv"), Base64.NO_WRAP)
            val ciphertext = Base64.decode(wrapper.getString("payload"), Base64.NO_WRAP)
            require(iv.size == GCM_IV_BYTES && ciphertext.size >= GCM_TAG_BITS / 8) { "Malformed encrypted vault" }
            val keyStoreKey = getOrCreateVaultSecretKey(context, createIfMissing = false)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keyStoreKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val vaultAad = if (version == 2) "Aurionyx|profile-vault|2|AES-256-GCM-KEYSTORE".toByteArray(Charsets.UTF_8) else null
            val plaintext = try {
                if (vaultAad != null) cipher.updateAAD(vaultAad)
                cipher.doFinal(ciphertext)
            } finally {
                vaultAad?.fill(0)
            }
            try {
                String(plaintext, Charsets.UTF_8)
            } finally {
                plaintext.fill(0)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Vault read skipped cleanly: ${t.message}")
            null
        }
    }

    private fun getOrCreateVaultSecretKey(context: Context, createIfMissing: Boolean = true): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(VAULT_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        check(createIfMissing) { "The original vault key is missing; refusing to replace it" }

        val keyGenerator = javax.crypto.KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val spec = KeyGenParameterSpec.Builder(
            VAULT_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_LENGTH_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
