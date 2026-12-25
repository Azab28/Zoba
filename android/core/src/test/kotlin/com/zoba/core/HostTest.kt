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
import java.util.concurrent.CountDownLatch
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
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Both halves of the host protocol against each other, over real TLS. When ZOBA_RELAY says where a relay runs, for example
 * http://localhost:8787 after `npm start` in relay/, all of it is done once more through that.
 */
@RunWith(Parameterized::class)
class HostTest(way: String) {
    private val relay = Relay.parse(way)
    private val phoneKey = newKey()
    private val home = FakeHome(hostPin)
    private lateinit var server: HostServer
    private val secret = Relay.newSecret()
    private var relayLine: RelayLine? = null

    @Before
    fun start() {
        server = HostServer(hostTls, HostSession(home), port = 0, strangerMs = 1_000)
        thread(isDaemon = true) { server.run() }
        if (relay != null) relayLine = join(relay, secret)
    }

    @After
    fun stop() {
        relayLine?.close()
        server.close()
    }

    @Test
    fun `a relay without the host says so at once`() {
        val way = HostWay.relay(relay ?: return, Relay.roomOf("another host"))
        val began = System.nanoTime()
        assertThrows(IOException::class.java) { way.connect(5_000) }
        assertTrue(System.nanoTime() - began < 3_000_000_000)
    }

    @Test
    fun `the host can come back to its relay before the old line is gone`() {
        val id = pair()
        join(relay ?: return, secret).use { assertNotNull(talk { host -> host.ping(id, ::sign) }) }
    }

    @Test
    fun `whoever knows only the room cannot be the host`() {
        val id = pair()
        val room = Relay.roomOf(secret)
        assertThrows(IOException::class.java) { (relay ?: throw IOException()).open("/host", 5_000, "Authorization" to "Bearer $room").use { it.hear() } }
        assertNotNull(talk { it.ping(id, ::sign) })
    }

    /** Returns when the host is there. */
    private fun join(relay: Relay, secret: String): RelayLine {
        val isUp = CountDownLatch(1)
        val line = RelayLine(relay, secret, server::welcome) { if (it) isUp.countDown() }
        thread(isDaemon = true) { line.run() }
        assertTrue("There is no relay at $relay.", isUp.await(10, TimeUnit.SECONDS))
        return line
    }

    @Test
    fun `a paired phone wakes the computer`() {
        val paired = talk { it.pair("SECRET", "Pixel", phoneKey.public.encoded) }
        assertEquals("Old phone", paired.host.name)
        assertEquals(home.everyWay, paired.host.ways)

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
        line().use { silent ->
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
            HostConversation.start(line(), wrong)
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

    @Test
    fun `a way is understood as it was written, or not at all`() {
        for (way in home.everyWay) assertEquals(way, HostWay.parse("$way"))
        assertEquals("home 192.168.1.30:47830", "${HostWay.own("192.168.1.30")}")
        assertEquals("tailscale 100.101.102.103:47830", "${HostWay.own("100.101.102.103", isVpn = true)}")
        assertEquals("vpn 100.128.0.1:47830", "${HostWay.own("100.128.0.1", isVpn = true)}")
        assertNull(HostWay.parse("pigeon 192.168.1.30:47830"))
        assertNull(HostWay.parse("direct not a name"))
        assertNull(HostWay.parse("relay ftp://relay.example.com/room"))

        assertEquals("https://zoba-relay.me.workers.dev", "${Relay.parse(" zoba-relay.Me.workers.dev/ ")}")
        assertEquals("http://192.168.1.5:8787", "${Relay.parse("http://192.168.1.5:8787")}")
        assertNull(Relay.parse("zoba"))
        assertNull(Relay.parse("https://relay.example.com:0"))
        assertNull(Relay.parse("https://relay.example.com/some/page"))
    }

    @Test
    fun `a phone with a version before 0_7_0 still gets plain addresses`() = connect().use { host ->
        val key = base64(phoneKey.public.encoded)
        val answer = host.socket.ask(PhoneMessage("pair", "secret" to "SECRET", "name" to "Old", "key" to key, "old" to ""))
        assertEquals("192.168.1.30,100.64.0.7,10.9.0.2", answer["at"])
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

    private fun connect() = HostConversation.start(line(), hostPin)

    private fun line(): Socket =
        relay?.let { HostWay.relay(it, Relay.roomOf(secret)).connect(5_000) } ?: Socket(InetAddress.getLoopbackAddress(), server.port)

    private fun <T> talk(block: (HostConversation) -> T): T = connect().use(block)

    private fun sign(text: ByteArray) = sign(text, phoneKey)

    private fun sign(text: ByteArray, key: KeyPair): ByteArray =
        Signature.getInstance("SHA256withECDSA").run { initSign(key.private); update(text); sign() }

    private class FakeHome(override val pin: String) : HostHome {
        override val name = "Old phone"
        override val everyWay = listOf(
            "home 192.168.1.30:47830", "direct home.example.com:40000", "tailscale 100.64.0.7:47830", "vpn 10.9.0.2:47830",
            "relay https://relay.example.com/${"r".repeat(43)}",
        ).map { HostWay.parse(it)!! }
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
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun ways(): List<String> = listOfNotNull("straight", System.getenv("ZOBA_RELAY"))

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
