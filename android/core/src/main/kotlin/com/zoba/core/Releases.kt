package com.zoba.core

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Where Zoba is published. Every version has the tag "v" and its number there, and the same files. */
object Releases {
    const val PROJECT = "https://github.com/Azab28/Zoba"

    /** Their notes, and what there is to download. */
    const val ALL = "$PROJECT/releases"

    /** Has Cloudflare copy the relay to the account of whoever opens it. */
    const val MAKE_RELAY = "https://deploy.workers.cloudflare.com/?url=$PROJECT/tree/main/relay"

    fun page(version: String) = "$ALL/tag/v$version"

    /** @param app the start of the file's name, such as ZobaRemote. */
    fun apk(app: String, version: String) = "$ALL/download/v$version/$app-$version.apk"

    /** The form for a bug, with what the app itself knows already in it. Its fields are in .github/ISSUE_TEMPLATE. */
    fun report(version: String, system: String): String {
        val (which, where) = listOf(version, system).map { URLEncoder.encode(it, "UTF-8") }
        return "$PROJECT/issues/new?template=bug_report.yml&version=$which&system=$where"
    }

    /**
     * Asks GitHub for the number of the newest version. GitHub sends whoever opens "the latest release" on
     * to the page of that release, so its address says it all: there is nothing to download and nothing to
     * sign in to, and nothing about this phone goes out.
     *
     * @return null when nothing has been published.
     * @throws IOException when GitHub cannot be asked now.
     */
    fun newest(project: String = PROJECT): String? {
        val connection = URL("$project/releases/latest").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "HEAD"
            connection.setRequestProperty("User-Agent", "Zoba")
            connection.connectTimeout = PATIENCE_MS
            connection.readTimeout = PATIENCE_MS
            return when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> TAG.find(connection.url.path)?.groupValues?.get(1)
                HttpURLConnection.HTTP_NOT_FOUND -> null
                else -> throw IOException("GitHub answered $status.")
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Both are numbers with dots between them. */
    fun isNewer(version: String, than: String): Boolean {
        val (new, old) = listOf(version, than).map { it.split('.').map(String::toInt) }
        return (0 until maxOf(new.size, old.size))
            .map { new.getOrElse(it) { 0 }.compareTo(old.getOrElse(it) { 0 }) }
            .firstOrNull { it != 0 } == 1
    }

    /** Nothing but numbers, because links and sentences are made from it. A test version has more in its name. */
    private val TAG = Regex("""/releases/tag/v(\d{1,4}(?:\.\d{1,4}){1,3})$""")
    private const val PATIENCE_MS = 10_000
}
