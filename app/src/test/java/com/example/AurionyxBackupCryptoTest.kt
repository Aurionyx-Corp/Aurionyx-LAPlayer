package com.example

import com.example.data.security.AurionyxCryptoManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AurionyxBackupCryptoTest {

    @Test
    fun encryptedEnvelopeRoundTripsWithoutLeakingPayload() {
        val payload = """{"profileName":"private-profile-marker","playlist":"private-playlist-marker"}"""
        val password = "correct-horse-battery-2026"
        val envelope = AurionyxCryptoManager.encryptBackupEnvelope(payload, password)

        assertTrue(AurionyxCryptoManager.isEncryptedBackupEnvelope(envelope))
        assertFalse(envelope.contains("private-profile-marker"))
        assertFalse(envelope.contains("private-playlist-marker"))
        assertEquals(payload, AurionyxCryptoManager.decryptBackupEnvelope(envelope, password))
    }

    @Test
    fun wrongPasswordFailsAuthentication() {
        val envelope = AurionyxCryptoManager.encryptBackupEnvelope(
            """{"secret":"do-not-leak"}""",
            "correct-horse-battery-2026"
        )
        var failed = false
        try {
            AurionyxCryptoManager.decryptBackupEnvelope(envelope, "different-password-2026")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Wrong password must not decrypt the payload", failed)
    }

    @Test
    fun tamperedCiphertextAndModifiedKdfMetadataFailClosed() {
        val envelope = AurionyxCryptoManager.encryptBackupEnvelope(
            """{"secret":"tamper-test"}""",
            "correct-horse-battery-2026"
        )
        val original = JSONObject(envelope)

        val tamperedCiphertext = JSONObject(envelope)
        val ciphertext = tamperedCiphertext.getString("ciphertext")
        val replacement = if (ciphertext.first() == 65.toChar()) 66.toChar() else 65.toChar()
        tamperedCiphertext.put("ciphertext", replacement + ciphertext.drop(1))
        assertFailsToDecrypt(tamperedCiphertext.toString())

        val tamperedIterations = JSONObject(envelope)
        tamperedIterations.put("iterations", original.getInt("iterations") + 1)
        assertFailsToDecrypt(tamperedIterations.toString())
    }

    @Test
    fun encryptedEnvelopeMarkersPreventLegacyPlaintextDowngrade() {
        val malformedEnvelope = JSONObject().apply {
            put("salt", "not-a-valid-salt")
            put("iv", "not-a-valid-iv")
            put("ciphertext", "not-a-valid-ciphertext")
            put("format", "modified")
        }.toString()

        assertTrue(AurionyxCryptoManager.isEncryptedBackupEnvelope(malformedEnvelope))
        assertFailsToDecrypt(malformedEnvelope)
    }

    private fun assertFailsToDecrypt(envelope: String) {
        var failed = false
        try {
            AurionyxCryptoManager.decryptBackupEnvelope(envelope, "correct-horse-battery-2026")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Malformed or tampered envelope must fail closed", failed)
    }
}
