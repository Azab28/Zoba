package com.zoba.remote.unlock

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import com.zoba.core.UnlockKey
import com.zoba.remote.Outcome
import com.zoba.remote.OutcomeException
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * The two signing keys of one pairing, in the Android Keystore: this app can use them but never read
 * them. The finger key signs once per fingerprint, and the Keystore enforces that, not this app.
 *
 * @param tag tells the keys of a new pairing apart from the old ones, which keep working until it is done.
 */
class PhoneKeys(private val tag: String) {

    /** Returns the public half. The finger key needs a fingerprint to be enrolled. */
    fun create(key: UnlockKey): ByteArray {
        val spec = KeyGenParameterSpec.Builder(alias(key), KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
        when (key) {
            UnlockKey.FINGER -> spec
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                // Someone who adds their own finger to this phone must not be able to use the key.
                .setInvalidatedByBiometricEnrollment(true)
            // Keys like this break on some phones with Android 12 to 14. PcRemote checks the lock there.
            UnlockKey.TAP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                spec.setUnlockedDeviceRequired(true)
            }
        }
        try {
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
            generator.initialize(spec.build())
            return generator.generateKeyPair().public.encoded
        } catch (e: ProviderException) {
            throw GeneralSecurityException(e)
        }
    }

    /** Ready to sign. With the finger key, the signing itself only works after a fingerprint. */
    fun signature(key: UnlockKey): Signature {
        val privateKey = store().getKey(alias(key), null) as? PrivateKey ?: throw OutcomeException(Outcome.PAIR_AGAIN)
        try {
            return Signature.getInstance("SHA256withECDSA").apply { initSign(privateKey) }
        } catch (_: KeyPermanentlyInvalidatedException) {
            throw OutcomeException(Outcome.FINGERS_CHANGED)
        }
    }

    fun delete() {
        for (key in UnlockKey.entries) store().deleteEntry(alias(key))
    }

    private fun store(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun alias(key: UnlockKey) = "zoba.$tag.${key.word}"

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
    }
}
