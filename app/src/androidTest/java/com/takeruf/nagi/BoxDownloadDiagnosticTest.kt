package com.takeruf.nagi

import android.app.DownloadManager
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.webkit.CookieManager
import android.webkit.WebSettings
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.browser.downloads.DownloadService
import com.takeruf.nagi.browser.engine.DownloadRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.Assume.assumeTrue
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.security.MessageDigest

/** Investigation only: observe new rows owned by this app without logging signed URLs. */
class BoxDownloadDiagnosticTest {
    /** Accept a single fresh URL in memory, before Chromium consumes its response. */
    @Test fun observeFreshDownloadHandoff() {
        assumeTrue("Opt-in fresh URL control only",
            InstrumentationRegistry.getArguments().getString("boxFreshHandoffProbe") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(DownloadManager::class.java)
        val handoffDelay = InstrumentationRegistry.getArguments().getString("boxFreshHandoffDelayMs")?.toLongOrNull() ?: 0L
        check(handoffDelay in 0..30_000)
        val observations = JSONArray()
        fun report(row: JSONObject) {
            row.put("timeEpochMs", System.currentTimeMillis())
            observations.put(row)
            instrumentation.sendStatus(0, Bundle().apply { putString("stream", "BOX_FRESH $row\n") })
        }
        fun hash(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value)
            .joinToString("") { "%02x".format(it) }
        try {
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 120_000
                report(JSONObject().put("event", "ready").put("loopbackPort", server.localPort))
                val id = server.accept().use { socket ->
                    socket.soTimeout = 10_000
                    val input = socket.getInputStream()
                    val payload = java.io.ByteArrayOutputStream()
                    while (payload.size() < 32_768) {
                        val byte = input.read()
                        check(byte >= 0) { "Missing request terminator" }
                        if (byte == 10) break
                        payload.write(byte)
                    }
                    check(payload.size() < 32_768) { "Request exceeds diagnostic bound" }
                    val request = JSONObject(payload.toString("UTF-8"))
                    val url = request.getString("url")
                    val uri = Uri.parse(url)
                    check(uri.scheme == "https" && uri.host == "dl.boxcloud.com" && uri.userInfo == null)
                    val userAgent = request.getString("userAgent")
                    check(userAgent.length < 1024 && '\r' !in userAgent && '\n' !in userAgent)
                    val cookies = CookieManager.getInstance().getCookie(url)
                    report(JSONObject().put("event", "freshUrlReceived").put("delayBeforeFirstGetMs", handoffDelay)
                        .put("queryFilename", uri.getQueryParameter("ZipFileName")))
                    if (handoffDelay > 0) SystemClock.sleep(handoffDelay)
                    val filename = "box-fresh-handoff-qa-${System.currentTimeMillis()}.zip"
                    val downloadId = DownloadService(context).enqueue(DownloadRequest(
                        url, userAgent, null, "application/octet-stream", cookies, filename))
                    val row = JSONObject().put("event", "enqueued").put("id", downloadId)
                        .put("filename", filename).put("urlSha256", hash(url.toByteArray(Charsets.UTF_8)))
                        .put("cookiesPresent", !cookies.isNullOrEmpty())
                    report(row)
                    socket.getOutputStream().write((row.toString() + "\n").toByteArray(Charsets.UTF_8))
                    downloadId
                }
                val deadline = SystemClock.elapsedRealtime() + 120_000
                var previous: String? = null
                while (SystemClock.elapsedRealtime() < deadline) {
                    var terminal = false
                    manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
                        if (c.moveToFirst()) {
                            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            val row = JSONObject().put("event", "download").put("id", id).put("status", status)
                                .put("reason", c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)))
                                .put("bytes", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)))
                                .put("totalBytes", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)))
                                .put("storedUrlSha256", hash(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)).toByteArray(Charsets.UTF_8)))
                            val current = row.toString()
                            if (previous != current) { previous = current; report(row) }
                            terminal = status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED
                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                val digest = MessageDigest.getInstance("SHA-256")
                                var bytes = 0L
                                ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(id)).use { input ->
                                    val buffer = ByteArray(8192)
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        bytes += count
                                        check(bytes <= 64L * 1024 * 1024) { "File exceeds diagnostic bound" }
                                        digest.update(buffer, 0, count)
                                    }
                                }
                                report(JSONObject().put("event", "savedFile").put("bytes", bytes)
                                    .put("sha256", digest.digest().joinToString("") { "%02x".format(it) }))
                            }
                        }
                    }
                    if (terminal) break
                    SystemClock.sleep(500)
                }
                report(JSONObject().put("event", "finished").put("id", id))
            }
        } catch (failure: Exception) {
            report(JSONObject().put("event", "probeFailure").put("exceptionClass", failure.javaClass.simpleName))
        } finally {
            File(context.getExternalFilesDir(null), "box-fresh-handoff-probe.json").writeText(observations.toString(2))
        }
    }

    @Test fun inspectDownloadFilenameMetadata() {
        val requestedId = InstrumentationRegistry.getArguments().getString("boxDownloadMetadataId")?.toLongOrNull()
        assumeTrue("Explicit row ID for local metadata only", requestedId != null && requestedId > 0)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(DownloadManager::class.java)
        manager.query(DownloadManager.Query().setFilterById(requestedId!!)).use { c ->
            if (!c.moveToFirst()) return
            val uri = Uri.parse(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)))
            if (uri.scheme != "https" || uri.host != "dl.boxcloud.com") return
            val result = JSONObject().put("event", "localFilenameMetadata").put("id", requestedId)
                .put("queryFilename", uri.getQueryParameter("ZipFileName"))
                .put("status", c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)))
            File(context.getExternalFilesDir(null), "box-filename-metadata.json").writeText(result.toString(2))
            instrumentation.sendStatus(0, Bundle().apply { putString("stream", "BOX_DIAGNOSTIC $result\n") })
        }
    }

    @Test fun inspectFailedDownloadError() {
        assumeTrue("Opt-in error probe only", InstrumentationRegistry.getArguments().getString("boxDownloadErrorProbe") == "true")
        val requestedId = InstrumentationRegistry.getArguments().getString("boxDownloadProbeId")?.toLongOrNull()
        assumeTrue("Explicit failed row ID required", requestedId != null && requestedId > 0)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(DownloadManager::class.java)
        var selectedId = -1L
        var selectedUrl: String? = null
        manager.query(DownloadManager.Query().setFilterById(requestedId!!)).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                if (id <= selectedId || c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_FAILED) continue
                val candidate = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
                if (Uri.parse(candidate).host != "dl.boxcloud.com") continue
                selectedId = id
                selectedUrl = candidate
            }
        }
        val url = selectedUrl ?: return
        val result = JSONObject().put("event", "failedUrlErrorProbe").put("id", selectedId)
            .put("host", "dl.boxcloud.com").put("timeEpochMs", System.currentTimeMillis())
            .put("urlContainsNonAscii", url.any { it.code > 127 }).put("urlContainsSpace", url.contains(' '))
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", WebSettings.getDefaultUserAgent(context))
            connection.setRequestProperty("Accept-Encoding", "identity")
            CookieManager.getInstance().getCookie(url)?.let { connection.setRequestProperty("Cookie", it) }
            val code = connection.responseCode
            result.put("httpStatus", code).put("contentType", connection.contentType)
                .put("contentEncoding", connection.contentEncoding).put("acceptEncoding", "identity")
            if (code >= 400) {
                val body = connection.errorStream?.use { input ->
                    val buffer = ByteArray(8192)
                    var count = 0
                    while (count < buffer.size) {
                        val read = input.read(buffer, count, buffer.size - count)
                        if (read < 0) break
                        if (read == 0) break
                        count += read
                    }
                    String(buffer, 0, count, Charsets.UTF_8)
                }.orEmpty()
                result.put("errorBodyBytesRead", body.toByteArray().size)
                result.put("bodyFormat", if (body.trimStart().startsWith('{')) "json" else if (body.trimStart().startsWith('<')) "markup" else "other")
                // Emit only fixed diagnostic keywords. Error bodies may repeat credential values.
                result.put("errorKeywords", JSONArray(listOf("expired", "invalid", "signature", "token", "not found", "access denied", "bad request",
                    "in progress", "already", "timestamp", "request", "zip", "download", "again", "consumed", "used", "malformed",
                    "progress", "busy", "running", "active", "duplicate", "unsupported", "error", "failed", "failure", "not allowed",
                    "parameter", "access", "denied", "header", "method")
                    .filter { body.contains(it, ignoreCase = true) }))
                result.put("printableAsciiCharacters", body.count { it.code in 32..126 })
            }
        } catch (failure: Exception) {
            result.put("exceptionClass", failure.javaClass.simpleName) // Exception messages can contain URLs.
        } finally { connection.disconnect() }
        File(context.getExternalFilesDir(null), "box-download-error-probe.json").writeText(result.toString(2))
        instrumentation.sendStatus(0, Bundle().apply { putString("stream", "BOX_DIAGNOSTIC $result\n") })
    }

    @Test fun observePublicFolderDownload() {
        assumeTrue("Opt-in manual diagnostic only", InstrumentationRegistry.getArguments().getString("boxDownloadProbe") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = context.getSystemService(DownloadManager::class.java)
        val baseline = manager.query(DownloadManager.Query()).use { c ->
            buildSet { while (c.moveToNext()) add(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))) }
        }
        val observations = JSONArray()
        val latest = mutableMapOf<Long, String>()
        fun report(value: JSONObject) {
            observations.put(value)
            instrumentation.sendStatus(0, Bundle().apply { putString("stream", "BOX_DIAGNOSTIC $value\n") })
        }
        report(JSONObject().put("event", "ready").put("timeEpochMs", System.currentTimeMillis()).put("baselineRowCount", baseline.size))
        val duration = InstrumentationRegistry.getArguments().getString("boxDownloadProbeDurationMs")?.toLongOrNull() ?: 120_000L
        check(duration in 30_000..600_000)
        val deadline = SystemClock.elapsedRealtime() + duration
        val stopAfterSuccess = InstrumentationRegistry.getArguments().getString("boxDownloadProbeStopAfterSuccess") == "true"
        var succeededAt: Long? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            manager.query(DownloadManager.Query()).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                    if (id in baseline) continue
                    val downloadUri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
                    val host = Uri.parse(downloadUri).host.orEmpty()
                    if (host != "dl.boxcloud.com" && !host.endsWith(".boxcloud.com") && !host.endsWith(".box.com")) continue
                    val row = JSONObject().put("id", id).put("host", host)
                        .put("urlSha256", MessageDigest.getInstance("SHA-256").digest(downloadUri.toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) })
                        .put("title", c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)))
                        .put("status", c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)))
                        .put("reason", c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)))
                        .put("downloadLastModifiedEpochMs", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)))
                        .put("bytes", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)))
                        .put("totalBytes", c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)))
                    if (row.getInt("status") == DownloadManager.STATUS_SUCCESSFUL) {
                        if (succeededAt == null) succeededAt = SystemClock.elapsedRealtime()
                        row.put("localFilename", Uri.parse(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))).lastPathSegment)
                    }
                    val state = row.toString()
                    if (latest[id] != state) {
                        latest[id] = state
                        report(row.put("observedEpochMs", System.currentTimeMillis()))
                    }
                }
            }
            if (stopAfterSuccess && succeededAt?.let { SystemClock.elapsedRealtime() - it >= 10_000 } == true) break
            SystemClock.sleep(500)
        }
        report(JSONObject().put("event", "finished").put("timeEpochMs", System.currentTimeMillis()).put("newBoxRows", latest.size))
        File(context.getExternalFilesDir(null), "box-download-diagnostic.json").writeText(observations.toString(2))
    }
}
