package com.takeruf.nagi

import java.net.ServerSocket
import kotlin.concurrent.thread
import com.takeruf.nagi.browser.downloads.AuthenticatedDownload
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

class AuthenticatedDownloadTest {
    private fun server() = ServerSocket().apply { bind(InetSocketAddress("127.0.0.1", 0)) }
    private val site = server()
    private val cdn = server()
    private val origin = "http://127.0.0.1:${site.localPort}"
    private val other = "http://127.0.0.1:${cdn.localPort}"
    private val lookups = mutableListOf<String>()
    private val changes = mutableListOf<String>()
    private val requests = CopyOnWriteArrayList<String>()

    @After fun stop() { site.close(); cdn.close() }

    private val queues = mutableMapOf<ServerSocket, MutableList<Thread>>()
    private fun ServerSocket.route(path: String, location: String? = null, text: String = "file",
        mime: String = "application/octet-stream") {
        // One connection per expected GET. No persistent connections or implicit retries.
        val queue = queues.getOrPut(this) { mutableListOf() }
        val previous = queue.lastOrNull()
        queue += thread(isDaemon = true) {
            previous?.join()
            val socket = runCatching { accept() }.getOrNull() ?: return@thread
            socket.use {
                val input = it.getInputStream().bufferedReader()
                val rawPath = input.readLine().split(' ')[1].substringBefore('?')
                val headers = generateSequence { input.readLine() }.takeWhile(String::isNotEmpty)
                    .associate { h -> h.substringBefore(':').lowercase() to h.substringAfter(':').trim() }
                requests.add(listOf(rawPath, headers["cookie"], headers["referer"]).joinToString("|"))
                val reply = when {
                    rawPath != path -> "404 Not Found"
                    location != null -> "302 Found\r\nLocation: $location"
                    else -> "200 OK\r\nContent-Type: $mime"
                }
                it.getOutputStream().write(("HTTP/1.1 $reply\r\nSet-Cookie: fixture=updated\r\n" +
                    "Connection: close\r\n\r\n$text").toByteArray())
            }
        }
    }

    private fun open(path: String = "/start") = AuthenticatedDownload.open(
        origin + path, "$origin/source", "Nagi test", "lesson.docx", "$origin/source",
        { url -> lookups.add(url); changes.lastOrNull() ?: "fixture=first" },
        { _, cookie -> changes.add(cookie) })

    @Test fun redirectsReevaluateProfileCookiesWithoutReplayingAttachment() {
        site.route("/start", "/file%20name?query=one%2Btwo")
        site.route("/file%20name")
        val download = open()
        assertEquals(-1L, download.size)
        assertEquals("file", download.input.bufferedReader().use { it.readText() })
        assertEquals(listOf("$origin/start", "$origin/file%20name?query=one%2Btwo"), lookups)
        assertEquals(listOf("/start|fixture=first|$origin/source", "/file%20name|fixture=updated|$origin/source"), requests)
    }

    @Test fun redirectToDifferentPortDropsCookiesAndRefererEvenIfItReturns() {
        site.route("/start", "$other/redirect")
        cdn.route("/redirect", "$origin/end")
        site.route("/end")
        open().input.use { assertEquals("file", it.readBytes().decodeToString()) }
        assertEquals(listOf("$origin/start"), lookups)
        assertEquals(1, changes.size)
        assertEquals(listOf("/start|fixture=first|$origin/source", "/redirect|null|null", "/end|null|null"), requests)
    }

    @Test fun loopIsRejectedBeforeSecondGet() {
        site.route("/start", "/start#again")
        assertThrows(IOException::class.java) { open() }
        assertEquals(1, requests.size)
    }

    @Test fun neverOffersLoginPageEvenWithBinaryMime() {
        site.route("/start", text = "<!doctype html><title>Sign in</title>")
        site.route("/login", text = "Please sign in", mime = "text/html")
        assertThrows(AuthenticatedDownload.UnexpectedPage::class.java) { open() }
        assertThrows(AuthenticatedDownload.UnexpectedPage::class.java) { open("/login") }
    }
}
