package com.zoba.host

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.zoba.core.pinOf
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.ECGenParameterSpec
import java.util.Calendar
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.security.auth.x500.X500Principal

/** What phones recognise this host by. The key is made once, in the Android Keystore, and never leaves it. */
class HostKey {
    private val store = KeyStore.getInstance(KEYSTORE).apply {
        load(null)
        if (!containsAlias(ALIAS)) make()
    }

    val pin: String = pinOf(store.getCertificate(ALIAS).publicKey)

    val tls: SSLContext = SSLContext.getInstance("TLS").apply {
        val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        keys.init(store, null)
        init(keys.keyManagers, null, null)
    }

    private fun make() {
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            // TLS hashes by itself and then asks for a signature over the finished hash.
            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256)
            .setCertificateSubject(X500Principal("CN=Zoba Host"))
            // Phones look at the key alone, so the certificate only has to exist.
            .setCertificateNotAfter(Calendar.getInstance().apply { add(Calendar.YEAR, 50) }.time)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE).apply { initialize(spec) }.generateKeyPair()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "zoba.host"
    }
}
