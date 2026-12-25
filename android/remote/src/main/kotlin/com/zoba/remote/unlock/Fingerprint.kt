package com.zoba.remote.unlock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import com.zoba.remote.R
import java.security.Signature
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** The system's own fingerprint sheet. */
class Fingerprint(context: Context) {
    private val context = context.applicationContext

    /** Whether the phone has a sensor that is good enough for the Keystore, with a finger enrolled. */
    fun isReady(): Boolean = context.getSystemService(BiometricManager::class.java)
        .canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    /**
     * Returns once a finger matched.
     *
     * @param signature becomes able to sign, once.
     * @throws OutcomeException when no finger matched.
     */
    suspend fun ask(title: String, signature: Signature? = null) = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { waiting ->
            val cancel = CancellationSignal()
            waiting.invokeOnCancellation { cancel.cancel() }

            fun fail(outcome: Outcome) {
                if (waiting.isActive) waiting.resumeWithException(OutcomeException(outcome))
            }

            val answers = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (waiting.isActive) waiting.resume(Unit)
                }

                override fun onAuthenticationError(code: Int, message: CharSequence?) = fail(
                    when (code) {
                        BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                        BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> Outcome.CANCELLED
                        BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                        BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> Outcome.FINGER_LOCKED_OUT
                        else -> Outcome.FINGER_FAILED
                    },
                )
            }
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .setNegativeButton(context.getString(R.string.cancel), context.mainExecutor) { _, _ -> fail(Outcome.CANCELLED) }
                .build()
            if (signature == null) prompt.authenticate(cancel, context.mainExecutor, answers)
            else prompt.authenticate(BiometricPrompt.CryptoObject(signature), cancel, context.mainExecutor, answers)
        }
    }
}
