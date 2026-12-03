package com.example.ime.engine

import com.example.util.PlatformLock
import com.example.util.currentTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

data class ClipboardEntry(
    val id: String,
    val text: String,
    val createdAtMs: Long,
    val isPinned: Boolean = false,
    val isSensitive: Boolean = false,
    val expiresAtMs: Long? = null
) {
    fun remainingSeconds(nowMs: Long = currentTimeMillis()): Int? {
        val exp = expiresAtMs ?: return null
        return ((exp - nowMs).coerceAtLeast(0L) / 1000L).toInt()
    }
}

/**
 * Smart Clipboard Manager:
 * - Retains up to 20 non-pinned history entries (pinned entries preserved separately)
 * - Automatically flags sensitive OTP codes / password strings and deletes them after 60 seconds
 */
class SmartClipboardManager(
    private val timeProvider: () -> Long = { currentTimeMillis() }
) {
    companion object {
        const val MAX_UNPINNED_HISTORY = 20
        const val SENSITIVE_TTL_MS = 60_000L

        private val OTP_DIGITS_REGEX = Regex("^\\d{4,8}$")
        private val OTP_CONTEXT_REGEX = Regex("(?i)\\b(otp|code|pin|token|password|pass|пароль|код|verification)\\b.*\\d{4,8}|\\d{4,8}.*\\b(otp|code|pin|код|пароль)\\b")
        private val STRONG_SECRET_REGEX = Regex("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[!@#$%^&*_+=\\-]).{8,64}$")

        fun isSensitiveClip(text: String, fromPrivateField: Boolean = false): Boolean {
            if (fromPrivateField) return true
            val clean = text.trim()
            if (clean.isEmpty()) return false
            if (OTP_DIGITS_REGEX.matches(clean)) return true
            if (OTP_CONTEXT_REGEX.containsMatchIn(clean)) return true
            if (STRONG_SECRET_REGEX.matches(clean) && !clean.contains(' ')) return true
            return false
        }
    }

    private val lock = PlatformLock()
    private val _entries = MutableStateFlow<List<ClipboardEntry>>(emptyList())
    val entries: StateFlow<List<ClipboardEntry>> = _entries.asStateFlow()

    internal var sweepJob: Job? = null
    internal var platformBinding: Any? = null
    internal var platformCleanup: (() -> Unit)? = null

    fun startSweepLoop(scope: CoroutineScope) {
        lock.sync {
            if (sweepJob?.isActive != true) {
                sweepJob = scope.launch(Dispatchers.Default) {
                    while (isActive) {
                        delay(1_000L)
                        purgeExpired()
                    }
                }
            }
        }
    }

    fun stopMonitoring() {
        val cleanup = lock.sync {
            sweepJob?.cancel()
            sweepJob = null
            platformBinding = null
            val fn = platformCleanup
            platformCleanup = null
            fn
        }
        cleanup?.invoke()
    }

    fun addClip(rawText: String, fromPrivateField: Boolean = false) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val now = timeProvider()
        val sensitive = isSensitiveClip(text, fromPrivateField)
        val expiresAt = if (sensitive) now + SENSITIVE_TTL_MS else null

        lock.sync {
            val current = _entries.value.filterNot { isExpired(it, now) }
            val existingPinned = current.firstOrNull { it.text == text && it.isPinned }
            if (existingPinned != null) return

            val newEntry = ClipboardEntry(
                id = "${now}-${Random.nextInt(100_000, 999_999)}",
                text = text,
                createdAtMs = now,
                isPinned = false,
                isSensitive = sensitive,
                expiresAtMs = expiresAt
            )

            val pinned = current.filter { it.isPinned && it.text != text }
            val unpinned = (listOf(newEntry) + current.filter { !it.isPinned && it.text != text })
                .take(MAX_UNPINNED_HISTORY)

            _entries.value = pinned + unpinned
        }
    }

    fun togglePin(id: String) {
        val now = timeProvider()
        lock.sync {
            val updated = _entries.value.filterNot { isExpired(it, now) }.map { item ->
                if (item.id == id) {
                    val nowPinned = !item.isPinned
                    item.copy(
                        isPinned = nowPinned,
                        expiresAtMs = if (nowPinned) null else if (item.isSensitive) now + SENSITIVE_TTL_MS else null
                    )
                } else item
            }
            val pinned = updated.filter { it.isPinned }
            val unpinned = updated.filter { !it.isPinned }.take(MAX_UNPINNED_HISTORY)
            _entries.value = pinned + unpinned
        }
    }

    fun deleteEntry(id: String) {
        lock.sync {
            _entries.value = _entries.value.filterNot { it.id == id }
        }
    }

    fun clearUnpinned() {
        lock.sync {
            _entries.value = _entries.value.filter { it.isPinned }
        }
    }

    fun purgeExpired(nowMs: Long = timeProvider()): Boolean = lock.sync {
        val current = _entries.value
        val filtered = current.filterNot { isExpired(it, nowMs) }
        if (filtered.size != current.size) {
            _entries.value = filtered
            true
        } else {
            false
        }
    }

    private fun isExpired(entry: ClipboardEntry, nowMs: Long): Boolean {
        val exp = entry.expiresAtMs ?: return false
        return nowMs >= exp
    }
}
