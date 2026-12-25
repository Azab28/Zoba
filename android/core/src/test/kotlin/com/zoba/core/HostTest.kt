package com.zoba.core

import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.ClassRule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Both halves of the host protocol against each other, over real TLS. */
class HostTest {
    private val phoneKey = newKey()
    private val home = FakeHome(hostPin)
    private lateinit var server: HostServer

    @Before
    fun start() {
        server = HostServer(hostTls, HostSession(home), port = 0, strangerMs = 1_000)
        thread(isDaemon = true) { server.run() }
    }

    @After
    fun stop() = server.close()

    @Test
    fun `a paired phone wakes the computer`() {
        val paired = talk { it.pair("SECRET", "Pixel", phoneKey.public.encoded) }
        assertEquals("Old phone", paired.host.name)
        assertEquals(listOf("192.168.1.30", "100.64.0.7"), paired.host.addresses)

        val mac = MacAddress.parse("00:1A:2B:3C:4D:5E")!!
        assertEquals("Old phone", talk { it.wake(paired.phoneId, mac, ::sign) }.name)
        assertEquals(listOf(mac), home.woken)
    }

    @Test
    fun `an opened connection belongs to the computer`() {
        val id = pair()
        val pc = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        home.pc = { wanted, port, last -> if (wanted == "PC-PIN") Socket(last, port) else null }
        thread(isDaemon = true) {
            // Says everything back, like a computer that is very polite.
            pc.accept().use { it.getInputStream().copyTo(it.getOutputStream()) }
        }

        connect().use { host ->
            host.open(id, "PC-PIN", pc.localPort, "127.0.0.1", ::sign)
            val sent = ByteArray(200_000) { it.toByte() }
            thread(isDaemon = true) { host.socket.getOutputStream().write(sent) }
            val back = ByteArray(sent.size)
            host.socket.getInputStream().use { input ->
                var at = 0
                while (at < back.size) at += input.read(back, at, back.size - at).also { check(it > 0) }
            }
            assertTrue(sent.contentEquals(back))
        }
    }

    @Test
    fun `a phone that is removed is cut off at once`() = whileOpen { say, hear ->
        say(1)
        assertEquals(1, hear())
        home.phones.clear()
        say(2)
        assertEquals(-1, hear())
    }

    @Test
    fun `nothing stays open when the host is turned off`() = whileOpen { say, hear ->
        say(1)
        assertEquals(1, hear())
        server.close()
        assertEquals(-1, hear())
    }

    @Test
    fun `the way to the computer is an address and never a name`() {
        val id = pair()
        var asked = "?"
        home.pc = { _, _, last -> asked = last; null }
        assertThrows(HostFailedException::class.java) { talk { it.open(id, "PC-PIN", 47820, "evil.example", ::sign) } }
        assertEquals("", asked)
        assertThrows(HostFailedException::class.java) { talk { it.open(id, "PC-PIN", 47820, "192.168.1.9", ::sign) } }
        assertEquals("192.168.1.9", asked)
    }

    @Test
    fun `says so when the computer is not there or the packet did not leave`() {
        val id = pair()
        assertThrows(HostFailedException::class.java) { talk { it.open(id, "ANOTHER", 47820, "127.0.0.1", ::sign) } }
        home.canWake = false
        assertThrows(HostFailedException::class.java) { talk { it.wake(id, MacAddress.parse("00:1A:2B:3C:4D:5E")!!, ::sign) } }
        // Neither of them is a reason to pair again.
        assertNotNull(talk { it.ping(id, ::sign) })
    }

    @Test
    fun `a phone that pairs again is not listed twice`() {
        val first = pair()
        val other = pair()
        val again = talk { it.pair("SECRET", "Pixel", phoneKey.public.encoded, old = first) }.phoneId
        assertEquals(setOf(other, again), home.phones.keys)
    }

    @Test
    fun `strangers get nothing`() {
        val id = pair()
        val stranger = newKey()
        fun why(block: (HostConversation) -> Unit) = assertThrows(PcRefusedException::class.java) { talk(block) }.why

        assertEquals("code", why { it.pair("WRONG", "Pixel", stranger.public.encoded) })
        assertEquals("unpaired", why { it.ping("someone-else", ::sign) })
        assertEquals("signature", why { it.ping(id) { text -> sign(text, stranger) } })
        // A signature over anything but this conversation's number is worth nothing.
        assertEquals("signature", why { it.ping(id) { text -> sign(text + 1) } })
        assertEquals("signature", why { it.wake(id, MacAddress.parse("00:1A:2B:3C:4D:5E")!!) { ByteArray(8) } })
        assertTrue(home.woken.isEmpty())

        home.phones.clear()
        assertEquals("unpaired", why { it.ping(id, ::sign) })
    }

    @Test
    fun `someone who says nothing is shown out`() {
        Socket(InetAddress.getLoopbackAddress(), server.port).use { silent ->
            silent.soTimeout = 5_000
            // Comes to an end only because the host hangs up.
            silent.getInputStream().readBytes()
        }
        assertNotNull(pair())
    }

    @Test
    fun `another device cannot pretend to be the host`() {
        val wrong = "A".repeat(43)
        assertThrows(IOException::class.java) {
            HostConversation.start(Socket(InetAddress.getLoopbackAddress(), server.port), wrong)
        }
    }

    @Test
    fun `the code survives the trip`() {
        val pin = "VoI8udnvx-49yQXlJpafLAVWYcWuKj4NMIW3RDzkLEQ"
        val code = HostCode("Old & phone+", listOf("192.168.1.30", "100.64.0.7"), 47830, pin, "SECRET")
        assertEquals(code, HostCode.parse(code.toString()))
        assertNull(HostCode.parse(code.toString().replace("192.168.1.30", "evil.example")))
        assertNull(HostCode.parse("ZOBA1?n=PC&a=192.168.1.9&p=47820&m=001A2B3C4D5E&k=$pin&s=SECRET"))
        assertNull(PairingCode.parse(code.toString()))
    }

    /** With a line to a computer that says everything back. Hearing -1 means that the line is dead. */
    private fun whileOpen(block: (say: (Int) -> Unit, hear: () -> Int) -> Unit) {
        val id = pair()
        val pc = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        home.pc = { _, port, last -> Socket(last, port) }
        thread(isDaemon = true) { pc.accept().use { it.getInputStream().copyTo(it.getOutputStream()) } }
        connect().use { host ->
            host.open(id, "PC-PIN", pc.localPort, "127.0.0.1", ::sign)
            block({ host.socket.getOutputStream().write(it) }) {
                try {
                    host.socket.getInputStream().read()
                } catch (e: IOException) {
                    // Silence is not the end of the line.
                    if (e is SocketTimeoutException) throw e else -1
                }
            }
        }
    }

    private fun pair() = talk { it.pair("SECRET", "Pixel", phoneKey.public.encoded) }.phoneId

    private fun connect() = HostConversation.start(Socket(InetAddress.getLoopbackAddress(), server.port), hostPin)

    private fun <T> talk(block: (HostConversation) -> T): T = connect().use(block)

    private fun sign(text: ByteArray) = sign(text, phoneKey)

    private fun sign(text: ByteArray, key: KeyPair): ByteArray =
        Signature.getInstance("SHA256withECDSA").run { initSign(key.private); update(text); sign() }

    private class FakeHome(override val pin: String) : HostHome {
        override val name = "Old phone"
        override val addresses = listOf("192.168.1.30", "100.64.0.7")
        val phones = mutableMapOf<String, PublicKey>()
        val woken = mutableListOf<MacAddress>()
        var canWake = true
        private var paired = 0
        var pc: (String, Int, String) -> Socket? = { _, _, _ -> null }

        override fun redeem(secret: String) = secret == "SECRET"
        override fun addPhone(name: String, key: PublicKey, old: String) = "id-${++paired}".also {
            phones -= old
            phones[it] = key
        }
        override fun phoneKey(id: String) = phones[id]
        override fun wake(phone: String, mac: MacAddress) = canWake.also { if (it) woken += mac }
        override fun connect(phone: String, pc: String, port: Int, last: String) = this.pc(pc, port, last)
    }

    companion object {
        @ClassRule
        @JvmField
        val folder = TemporaryFolder()

        private val hostKeys: KeyStore by lazy {
            // The JDK can only make a certificate with this tool.
            val file = File(folder.root, "host.p12")
            val tool = File(System.getProperty("java.home"), "bin/keytool").path
            val made = ProcessBuilder(
                tool, "-genkeypair", "-alias", "host", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=Zoba",
                "-storetype", "PKCS12", "-storepass", "testing", "-keystore", file.path,
            ).redirectErrorStream(true).start()
            check(made.waitFor(30, TimeUnit.SECONDS) && made.exitValue() == 0) { made.inputStream.reader().readText() }
            KeyStore.getInstance(file, "testing".toCharArray())
        }
        private val hostPin by lazy { pinOf(hostKeys.getCertificate("host").publicKey) }
        private val hostTls: SSLContext by lazy {
            val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(hostKeys, "testing".toCharArray()) }
            SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) }
        }

        private fun newKey(): KeyPair =
            KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    }
}
