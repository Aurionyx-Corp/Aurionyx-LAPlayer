package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.UserProfileEntity
import com.example.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import android.util.Base64
import com.example.data.security.AurionyxCryptoManager

private val Context.sessionDataStore by preferencesDataStore(name = "laplayer_user_session")

class ProfileRepository(
    private val context: Context,
    private val profileDao: UserProfileDao
) {
    private val ACTIVE_USER_EMAIL = stringPreferencesKey("active_user_email")

    val activeEmailFlow: Flow<String?> = context.sessionDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                emit(emptyPreferences())
            }
        }
        .map { prefs ->
            prefs[ACTIVE_USER_EMAIL] ?: ""
        }

    suspend fun getActiveEmail(): String? = withContext(Dispatchers.IO) {
        try {
            val prefs = context.sessionDataStore.data
                .catch { exception ->
                    if (exception is IOException) {
                        emit(emptyPreferences())
                    } else {
                        emit(emptyPreferences())
                    }
                }
                .firstOrNull()
            prefs?.get(ACTIVE_USER_EMAIL) ?: ""
        } catch (e: Exception) {
            Log.w("ProfileRepository", "Failed to read active email from DataStore", e)
            ""
        }
    }

    suspend fun setActiveEmail(email: String?) = withContext(Dispatchers.IO) {
        try {
            context.sessionDataStore.edit { prefs ->
                if (email == null) {
                    prefs.remove(ACTIVE_USER_EMAIL)
                } else {
                    prefs[ACTIVE_USER_EMAIL] = email
                }
            }
        } catch (e: Exception) {
            Log.e("ProfileRepository", "Error setting active email", e)
        }
    }

    suspend fun hasAnyProfile(): Boolean = withContext(Dispatchers.IO) {
        try {
            profileDao.getLatestProfile() != null
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getProfile(email: String): UserProfile? = withContext(Dispatchers.IO) {
        try {
            val clean = email.trim().lowercase()
            val entity = profileDao.getUserProfile(clean) ?: return@withContext null
            mapEntityToDomain(entity)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getLatestOrActiveProfile(): UserProfile? = withContext(Dispatchers.IO) {
        try {
            val activeEmail = getActiveEmail()
            if (!activeEmail.isNullOrBlank()) {
                val profile = profileDao.getUserProfile(activeEmail)
                if (profile != null) return@withContext mapEntityToDomain(profile)
            }
            val latest = profileDao.getLatestProfile() ?: return@withContext null
            mapEntityToDomain(latest)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun register(
        email: String,
        passwordRaw: String,
        displayName: String = ""
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid email format"))
        }
        if (passwordRaw.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
        }
        val existing = profileDao.getUserProfile(cleanEmail)
        if (existing != null) {
            return@withContext Result.failure(IllegalStateException("Profile with this email already exists"))
        }

        val hash = hashPassword(passwordRaw)
        val name = displayName.ifBlank { cleanEmail.substringBefore("@") }
        val entity = UserProfileEntity(
            email = cleanEmail,
            passwordHash = hash,
            displayName = name,
            theme = "aqua_glass",
            language = "en",
            createdAt = System.currentTimeMillis()
        )
        profileDao.insertOrUpdateProfile(entity)
        setActiveEmail(cleanEmail)
        Result.success(mapEntityToDomain(entity))
    }

    suspend fun login(email: String, passwordRaw: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val existing = profileDao.getUserProfile(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("Profile not found"))

        val upgradedHash = verifyPasswordAndUpgrade(passwordRaw, existing.passwordHash)
            ?: return@withContext Result.failure(IllegalArgumentException("Incorrect password"))

        val authenticatedEntity = if (upgradedHash != existing.passwordHash) {
            existing.copy(passwordHash = upgradedHash).also { profileDao.insertOrUpdateProfile(it) }
        } else {
            existing
        }

        setActiveEmail(cleanEmail)
        Result.success(mapEntityToDomain(authenticatedEntity))
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        setActiveEmail(null)
    }

    suspend fun loginAsGuest(): Result<UserProfile> = withContext(Dispatchers.IO) {
        val guestEmail = "guest@laplayer.local"
        val existing = profileDao.getUserProfile(guestEmail)
        if (existing != null) {
            setActiveEmail(guestEmail)
            Result.success(mapEntityToDomain(existing))
        } else {
            val entity = UserProfileEntity(
                email = guestEmail,
                passwordHash = hashPassword("guest123"),
                displayName = "Guest User",
                theme = "aqua_glass",
                language = "en",
                createdAt = System.currentTimeMillis()
            )
            profileDao.insertOrUpdateProfile(entity)
            setActiveEmail(guestEmail)
            Result.success(mapEntityToDomain(entity))
        }
    }

    suspend fun deleteProfile(email: String) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        profileDao.deleteProfile(cleanEmail)
        val active = getActiveEmail()
        if (active == cleanEmail) {
            setActiveEmail(null)
        }
    }

    suspend fun saveProfile(profile: UserProfile) = withContext(Dispatchers.IO) {
        val existing = profileDao.getUserProfile(profile.email)
        val hash = existing?.passwordHash ?: hashPassword("123456")

        val eqJson = JSONObject().apply {
            profile.equalizerPresets.forEach { (name, gains) ->
                put(name, JSONArray(gains))
            }
        }.toString()

        val favsJson = JSONArray(profile.favorites).toString()

        val entity = UserProfileEntity(
            email = profile.email,
            passwordHash = hash,
            displayName = profile.displayName,
            avatarPreset = profile.avatarPreset,
            avatarUri = profile.avatarUri,
            theme = profile.theme,
            language = profile.language,
            equalizerPresetsJson = eqJson,
            favoritesJson = favsJson,
            noiseSuppressorEnabled = profile.noiseSuppressorEnabled,
            createdAt = profile.createdAt
        )
        profileDao.insertOrUpdateProfile(entity)
    }

    /**
     * Versioned, salted password hash. Legacy SHA-256 hashes are upgraded
     * transparently after a successful login; no password reset is required.
     */
    private fun hashPassword(password: String): String {
        val salt = AurionyxCryptoManager.generateSalt(AurionyxCryptoManager.SALT_BYTES)
        val chars = password.toCharArray()
        val derived = try {
            AurionyxCryptoManager.deriveKeyPbkdf2(
                chars, salt,
                AurionyxCryptoManager.PBKDF2_ITERATIONS,
                AurionyxCryptoManager.KEY_LENGTH_BITS
            )
        } finally {
            chars.fill('\u0000')
        }
        val saltEncoded = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashEncoded = Base64.encodeToString(derived, Base64.NO_WRAP)
        derived.fill(0)
        return "pbkdf2-sha256\$" + AurionyxCryptoManager.PBKDF2_ITERATIONS + "\$" + saltEncoded + "\$" + hashEncoded
    }

    /** Returns the current-format hash after successful verification. */
    private fun verifyPasswordAndUpgrade(password: String, storedHash: String): String? {
        if (storedHash.startsWith("pbkdf2-sha256\\$")) {
            return try {
                val parts = storedHash.split('$')
                if (parts.size != 4) return null
                val iterations = parts[1].toIntOrNull() ?: return null
                if (iterations !in 100_000..1_000_000) return null
                val salt = Base64.decode(parts[2], Base64.NO_WRAP)
                val expected = Base64.decode(parts[3], Base64.NO_WRAP)
                val chars = password.toCharArray()
                val candidate = try {
                    AurionyxCryptoManager.deriveKeyPbkdf2(
                        chars, salt, iterations, AurionyxCryptoManager.KEY_LENGTH_BITS
                    )
                } finally {
                    chars.fill('\\u0000')
                }
                val matches = MessageDigest.isEqual(candidate, expected)
                candidate.fill(0)
                expected.fill(0)
                if (matches) storedHash else null
            } catch (_: Exception) {
                null
            }
        }

        // Original stored format: 64-character SHA-256 hex. Upgrade on successful login.
        if (!storedHash.matches(Regex("[0-9a-fA-F]{64}"))) return null
        val expected = runCatching {
            ByteArray(32) { index ->
                storedHash.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull() ?: return null
        val candidate = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
        val matches = MessageDigest.isEqual(candidate, expected)
        candidate.fill(0)
        expected.fill(0)
        return if (matches) hashPassword(password) else null
    }
    private fun mapEntityToDomain(entity: UserProfileEntity): UserProfile {
        val eqMap = mutableMapOf<String, List<Float>>()
        try {
            val json = JSONObject(entity.equalizerPresetsJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = json.getJSONArray(key)
                val list = mutableListOf<Float>()
                for (i in 0 until arr.length()) {
                    list.add(arr.getDouble(i).toFloat())
                }
                eqMap[key] = list
            }
        } catch (_: Exception) {}

        val favoritesList = mutableListOf<String>()
        try {
            val arr = JSONArray(entity.favoritesJson)
            for (i in 0 until arr.length()) {
                favoritesList.add(arr.getString(i))
            }
        } catch (_: Exception) {}

        return UserProfile(
            email = entity.email,
            displayName = entity.displayName,
            avatarPreset = entity.avatarPreset,
            avatarUri = entity.avatarUri,
            theme = entity.theme,
            language = entity.language,
            isLoggedIn = true,
            equalizerPresets = eqMap,
            favorites = favoritesList,
            noiseSuppressorEnabled = entity.noiseSuppressorEnabled,
            createdAt = entity.createdAt
        )
    }
}
)
                if (parts.size != 4) return null
                val iterations = parts[1].toIntOrNull() ?: return null
                if (iterations !in 100_000..1_000_000) return null
                val salt = Base64.decode(parts[2], Base64.NO_WRAP)
                val expected = Base64.decode(parts[3], Base64.NO_WRAP)
                val chars = password.toCharArray()
                val candidate = try {
                    AurionyxCryptoManager.deriveKeyPbkdf2(
                        chars, salt, iterations, AurionyxCryptoManager.KEY_LENGTH_BITS
                    )
                } finally {
                    chars.fill('\u0000')
                }
                val matches = MessageDigest.isEqual(candidate, expected)
                candidate.fill(0)
                expected.fill(0)
                if (matches) storedHash else null
            } catch (_: Exception) {
                null
            }
        }

        // Original stored format: 64-character SHA-256 hex. Upgrade on successful login.
        if (!storedHash.matches(Regex("[0-9a-fA-F]{64}"))) return null
        val expected = runCatching {
            ByteArray(32) { index ->
                storedHash.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull() ?: return null
        val candidate = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
        val matches = MessageDigest.isEqual(candidate, expected)
        candidate.fill(0)
        expected.fill(0)
        return if (matches) hashPassword(password) else null
    }

    private fun mapEntityToDomain(entity: UserProfileEntity): UserProfile {
        val eqMap = mutableMapOf<String, List<Float>>()
        try {
            val json = JSONObject(entity.equalizerPresetsJson)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = json.getJSONArray(key)
                val list = mutableListOf<Float>()
                for (i in 0 until arr.length()) {
                    list.add(arr.getDouble(i).toFloat())
                }
                eqMap[key] = list
            }
        } catch (_: Exception) {}

        val favoritesList = mutableListOf<String>()
        try {
            val arr = JSONArray(entity.favoritesJson)
            for (i in 0 until arr.length()) {
                favoritesList.add(arr.getString(i))
            }
        } catch (_: Exception) {}

        return UserProfile(
            email = entity.email,
            displayName = entity.displayName,
            avatarPreset = entity.avatarPreset,
            avatarUri = entity.avatarUri,
            theme = entity.theme,
            language = entity.language,
            isLoggedIn = true,
            equalizerPresets = eqMap,
            favorites = favoritesList,
            noiseSuppressorEnabled = entity.noiseSuppressorEnabled,
            createdAt = entity.createdAt
        )
    }
}
