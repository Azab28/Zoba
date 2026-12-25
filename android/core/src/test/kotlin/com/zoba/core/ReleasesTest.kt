package com.zoba.core

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** Against a small stand-in that redirects the way GitHub does. */
class ReleasesTest {
    private val asked = CopyOnWriteArrayList<String>()
    private val gitHub = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { call ->
            asked += "${call.requestMethod} ${call.requestURI} ${call.requestHeaders.getFirst("User-Agent")}"
            val (project, page) = Regex("/(\\w+)/(.*)").matchEntire(call.requestURI.path)!!.destructured
            val next = if (page == "releases/latest") pages[project] else null
            val status = when {
                project == "broken" -> 503
                project == "missing" -> 404
                next != null -> 302.also { call.responseHeaders.add("Location", next) }
                else -> 200
            }
            call.sendResponseHeaders(status, -1)
            call.close()
        }
        start()
    }

    private val pages = mapOf(
        "zoba" to "/zoba/releases/tag/v0.10.2",
        "moved" to "/zoba/releases/latest",
        "empty" to "/empty/releases",
        "testing" to "/testing/releases/tag/v0.11.0-beta",
        "strange" to "/strange/releases/tag/v1.0/../../../elsewhere",
    )

    @After
    fun stop() = gitHub.stop(0)

    private fun newest(project: String) = Releases.newest("http://127.0.0.1:${gitHub.address.port}/$project")

    @Test
    fun itReadsTheNewestVersionFromWhereGitHubSendsIt() {
        assertEquals("0.10.2", newest("zoba"))
        // Nothing is downloaded, and nothing is said about who asks.
        assertEquals(listOf("HEAD /zoba/releases/latest Zoba", "HEAD /zoba/releases/tag/v0.10.2 Zoba"), asked)
    }

    @Test
    fun itFollowsAProjectThatWasRenamed() = assertEquals("0.10.2", newest("moved"))

    @Test
    fun nothingPublishedMeansNoVersion() {
        assertNull(newest("empty"))
        assertNull(newest("missing"))
    }

    @Test
    fun onlyAPlainVersionCounts() {
        assertNull(newest("testing"))
        assertNull(newest("strange"))
    }

    @Test
    fun troubleIsNotTakenForNews() {
        assertThrows(IOException::class.java) { newest("broken") }
        gitHub.stop(0)
        assertThrows(IOException::class.java) { newest("zoba") }
    }

    @Test
    fun versionsAreComparedAsNumbers() {
        for ((newer, older) in listOf("0.5.1" to "0.5.0", "0.10.0" to "0.9.0", "1.0" to "0.9.9", "0.5.0.1" to "0.5.0")) {
            assertTrue("$newer is newer than $older", Releases.isNewer(newer, older))
            assertFalse("$older is not newer than $newer", Releases.isNewer(older, newer))
        }
        assertFalse(Releases.isNewer("0.5.0", "0.5.0"))
        assertFalse(Releases.isNewer("0.5", "0.5.0"))
    }

    @Test
    fun theLinksLeadToTheProject() {
        assertEquals("https://github.com/Azab28/Zoba/releases/tag/v0.6.0", Releases.page("0.6.0"))
        assertEquals("https://github.com/Azab28/Zoba/releases/download/v0.6.0/ZobaRemote-0.6.0.apk", Releases.apk("ZobaRemote", "0.6.0"))
        assertEquals(
            "https://github.com/Azab28/Zoba/issues/new?template=bug_report.yml&version=Zoba+Remote+0.6.0&system=Android+16%2C+H%26M+Phone",
            Releases.report("Zoba Remote 0.6.0", "Android 16, H&M Phone"),
        )
    }
}
