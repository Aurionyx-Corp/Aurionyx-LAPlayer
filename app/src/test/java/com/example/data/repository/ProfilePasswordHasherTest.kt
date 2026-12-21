package com.example.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfilePasswordHasherTest {

    @Test
    fun hashesPasswordsWithUniqueSaltsAndVerifiesCredentials() {
        val firstHash = ProfilePasswordHasher.hash("correct-horse")
        val secondHash = ProfilePasswordHasher.hash("correct-horse")

        assertNotEquals(firstHash, secondHash)
        assertTrue(ProfilePasswordHasher.verify("correct-horse", firstHash))
        assertFalse(ProfilePasswordHasher.verify("wrong-password", firstHash))
    }

    @Test
    fun verifiesLegacySha256HashesForLoginUpgrade() {
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("legacy-password".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        assertTrue(ProfilePasswordHasher.verify("legacy-password", legacyHash))
        assertFalse(ProfilePasswordHasher.verify("wrong-password", legacyHash))
        assertFalse(ProfilePasswordHasher.isCurrentHash(legacyHash))
    }

    @Test
    fun profileWithoutCredentialsCannotBeOpenedWithKnownDefaultPasswords() {
        val firstHash = ProfilePasswordHasher.unusableHash()
        val secondHash = ProfilePasswordHasher.unusableHash()

        assertNotEquals(firstHash, secondHash)
        assertTrue(ProfilePasswordHasher.isUnusableHash(firstHash))
        assertFalse(ProfilePasswordHasher.verify("123456", firstHash))
        assertFalse(ProfilePasswordHasher.verify("guest123", firstHash))
    }
}
