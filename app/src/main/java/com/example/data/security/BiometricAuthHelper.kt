package com.example.data.security

import android.content.Context
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.domain.model.BiometricAuthMode

private const val TAG = "BiometricAuthHelper"

/**
 * Helper encapsulating AndroidX Biometric API availability checks and prompt presentation
 * supporting Fingerprint, Face Recognition (STRONG / WEAK), and Auto modes.
 */
object BiometricAuthHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun isBiometricAvailable(context: Context): Boolean {
        return try {
            val manager = BiometricManager.from(context)
            manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (t: Throwable) {
            Log.w(TAG, "Biometric availability probe failed: ${t.message}")
            false
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        preferredMode: BiometricAuthMode = BiometricAuthMode.AUTO,
        onSuccess: () -> Unit,
        onFailure: (String?) -> Unit = {},
        onSwitchToPin: () -> Unit = {}
    ) {
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        when (errorCode) {
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onSwitchToPin()
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED -> { /* dismissed cleanly */ }
                            BiometricPrompt.ERROR_LOCKOUT,
                            BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> onFailure(errString.toString())
                            else -> onFailure(errString.toString())
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onFailure(null)
                    }
                }
            )

            val authenticators = when (preferredMode) {
                BiometricAuthMode.FACE -> ALLOWED_AUTHENTICATORS
                BiometricAuthMode.FINGERPRINT -> ALLOWED_AUTHENTICATORS
                BiometricAuthMode.AUTO -> ALLOWED_AUTHENTICATORS
            }

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setConfirmationRequired(preferredMode != BiometricAuthMode.FACE)
                .setAllowedAuthenticators(authenticators)
                .build()

            prompt.authenticate(promptInfo)
        } catch (t: Throwable) {
            Log.w(TAG, "BiometricPrompt failed to launch safely: ${t.message}")
            onFailure(t.localizedMessage)
        }
    }
}

