package com.zoba.core

import java.io.IOException
import java.net.Socket
import java.security.MessageDigest
import java.security.PublicKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/** The other side answered, and the answer is no. [why] is "unpaired", "signature" or "code". */
class PcRefusedException(val why: String) : IOException("Refused: $why")

/** SHA-256 of a public key, which is how a code on a screen names a computer or a host. */
fun pinOf(key: PublicKey): String = base64(MessageDigest.getInstance("SHA-256").digest(key.encoded))

internal fun base64(data: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(data)

/** Encrypts [connected] and makes sure the other end holds the key named by [pin]. Closes it when it does not. */
internal fun pinnedTls(connected: Socket, pin: String, answerTimeoutMs: Int): SSLSocket = try {
    connected.soTimeout = answerTimeoutMs
    connected.tcpNoDelay = true
    val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(OnlyThisKey(pin)), null) }
    val socket = tls.socketFactory.createSocket(connected, connected.inetAddress.hostAddress, connected.port, true) as SSLSocket
    socket.startHandshake()
    socket
} catch (e: IOException) {
    connected.close()
    throw e
}

internal fun Socket.ask(question: PhoneMessage): PhoneMessage {
    question.write(getOutputStream())
    val answer = PhoneMessage.read(getInputStream())
    if (answer.type == "refused") throw PcRefusedException(answer["why"])
    return answer
}

/** Trusts exactly one public key. The TLS handshake proves the other side holds the private half. */
private class OnlyThisKey(private val pin: String) : X509TrustManager {
    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        if (pinOf(chain[0].publicKey) != pin) throw CertificateException("This is not the paired one.")
    }

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) =
        throw CertificateException("The phone is never the server.")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}
