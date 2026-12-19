package com.takeruf.nagi.browser.downloads

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.takeruf.nagi.browser.engine.DownloadRequest
import com.takeruf.nagi.browser.engine.DownloadResponse
import com.takeruf.nagi.browser.engine.GeneratedDownload
import java.io.File

class DownloadService(private val context: Context, private val folder: () -> Uri? = { null }) {
    /** The chosen folder while Nagi can still write to it; otherwise null (system Downloads). */
    private fun usableFolder(): Uri? = folder()?.takeIf { DownloadFolder.writable(context, it) }

    fun enqueue(download: DownloadRequest): Long {
        val filename = safeDownloadName(download.suggestedName)
        val request = DownloadManager.Request(Uri.parse(download.url))
            // A fixed description masks DownloadManager's remaining-time text.
            .setTitle(filename)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .addRequestHeader("User-Agent", download.userAgent)
        download.cookies?.let { request.addRequestHeader("Cookie", it) }
        download.mimeType?.let(request::setMimeType)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val chosen = usableFolder()
        val checkDocument = DocumentDownload.requiresCheck(filename)
        if (chosen != null || checkDocument) {
            // Keep a possible login page out of public Downloads until the response has
            // been checked. SAF trees also require staging before the final copy.
            request.setDestinationInExternalFilesDir(context, PENDING_DIRECTORY, "${System.nanoTime()}-$filename")
        } else if (Build.VERSION.SDK_INT >= 29) request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
        else request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, filename)
        return manager.enqueue(request).also { id ->
            PendingFolderDownloads.put(context, id, PendingFolderDownloads.Job(chosen, filename, download.mimeType, checkDocument))
        }
    }

    /** Name of the folder that receives downloads, or null for the system Downloads folder. */
    fun destinationName(): String? = usableFolder()?.let { DownloadFolder.displayName(context, it) }

    /** Copy exactly one accepted response on IO. Stage privately so an interrupted body never
     * gets published, and a revoked SAF grant can fall back without replaying a one-use URL. */
    fun saveResponse(response: DownloadResponse, progress: (Long) -> Unit): Uri {
        val temp = File.createTempFile("http-download-", ".tmp", context.cacheDir)
        try {
            var total = 0L
            temp.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = response.input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    total += count
                    progress(total)
                }
            }
            check(response.size < 0 || response.size == total)
            return saveGenerated(GeneratedDownload(response.name, response.mimeType, total, response.host), temp)
        } finally { temp.delete() }
    }

    /** Called on an IO dispatcher after the user accepts a page-generated download. */
    fun saveGenerated(download: GeneratedDownload, source: File): Uri {
        val filename = safeDownloadName(download.name)
        usableFolder()?.let { chosen ->
            runCatching { return source.inputStream().use { DownloadFolder.write(context, chosen, filename, download.mimeType, it) } }
        }
        return source.inputStream().use { DownloadFolder.writeToDownloads(context, filename, download.mimeType, it) }
    }

    private companion object { const val PENDING_DIRECTORY = "pending-downloads" }
}

fun safeDownloadName(name: String): String = DownloadFilename.sanitize(name)
