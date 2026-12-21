package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.UserProfileEntity
import com.example.data.security.AurionyxCryptoManager
import com.example.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import android.util.Log
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.sessionDataStore by preferencesDataStore(name = "laplayer_user_session")

class ProfileRepository(
    private val context: Context,
    private val profileDao: UserProfileDao
) {
    private val ACTIVE_USER_EMAIL = stringPreferencesKey("active_user_email")
    private val guestEmail = "guest@laplayer.local"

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
        if (cleanEmail == guestEmail) {
            return@withContext Result.failure(IllegalArgumentException("The guest profile cannot be registered"))
        }
        val existing = profileDao.getUserProfile(cleanEmail)
        if (existing != null && !ProfilePasswordHasher.isUnusableHash(existing.passwordHash)) {
            return@withContext Result.failure(IllegalStateException("Profile with this email already exists"))
        }

        val hash = ProfilePasswordHasher.hash(passwordRaw)
        val name = displayName.ifBlank { cleanEmail.substringBefore("@") }
        val entity = existing?.copy(passwordHash = hash, displayName = name)
            ?: UserProfileEntity(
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
        if (cleanEmail == guestEmail) {
            return@withContext Result.failure(IllegalArgumentException("Use guest access for the local guest profile"))
        }
        val existing = profileDao.getUserProfile(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("Profile not found"))

        if (!ProfilePasswordHasher.verify(passwordRaw, existing.passwordHash)) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect password"))
        }

        val authenticatedProfile = if (ProfilePasswordHasher.isCurrentHash(existing.passwordHash)) {
            existing
        } else {
            existing.copy(passwordHash = ProfilePasswordHasher.hash(passwordRaw)).also {
                profileDao.insertOrUpdateProfile(it)
            }
        }
        setActiveEmail(cleanEmail)
        Result.success(mapEntityToDomain(authenticatedProfile))
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        setActiveEmail(null)
    }

    suspend fun loginAsGuest(): Result<UserProfile> = withContext(Dispatchers.IO) {
        val existing = profileDao.getUserProfile(guestEmail)
        val entity = if (existing != null) {
            if (ProfilePasswordHasher.isCurrentHash(existing.passwordHash) ||
                ProfilePasswordHasher.isUnusableHash(existing.passwordHash)
            ) {
                existing
            } else {
                existing.copy(passwordHash = ProfilePasswordHasher.unusableHash())
                    .also { profileDao.insertOrUpdateProfile(it) }
            }
        } else {
            UserProfileEntity(
                email = guestEmail,
                passwordHash = ProfilePasswordHasher.unusableHash(),
                displayName = "Guest User",
                theme = "aqua_glass",
                language = "en",
                createdAt = System.currentTimeMillis()
            ).also { profileDao.insertOrUpdateProfile(it) }
        }
        setActiveEmail(guestEmail)
        Result.success(mapEntityToDomain(entity))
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

        val eqJson = JSONObject().apply {
            profile.equalizerPresets.forEach { (name, gains) ->
                put(name, JSONArray(gains))
            }
        }.toString()

        val favsJson = JSONArray(profile.favorites).toString()

        val entity = UserProfileEntity(
            email = profile.email,
            passwordHash = existing?.passwordHash ?: ProfilePasswordHasher.unusableHash(),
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

internal object ProfilePasswordHasher {
    private const val CURRENT_FORMAT = "pbkdf2-sha256"
    private const val UNUSABLE_FORMAT = "unusable-v1"

    fun hash(password: String): String {
        val credentials = AurionyxCryptoManager.hashPin(password)
        return "$CURRENT_FORMAT:${credentials.saltBase64}:${credentials.hashBase64}"
    }

    fun isCurrentHash(encoded: String): Boolean = encoded.startsWith("$CURRENT_FORMAT:")

    fun isUnusableHash(encoded: String): Boolean = encoded.startsWith("$UNUSABLE_FORMAT:")

    fun unusableHash(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return "$UNUSABLE_FORMAT:${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
    }

    fun verify(password: String, encoded: String): Boolean {
        if (isUnusableHash(encoded)) return false
        val parts = encoded.split(':')
        if (parts.size == 3 && parts[0] == CURRENT_FORMAT) {
            return AurionyxCryptoManager.verifyPin(password, parts[2], parts[1])
        }

        if (encoded.length != 64 || !encoded.all { it in '0'..'9' || it in 'a'..'f' }) return false
        val expected = ByteArray(encoded.length / 2) { index ->
            encoded.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
        val legacyHash = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
        return MessageDigest.isEqual(legacyHash, expected)
    }
}
