package com.takeruf.nagi.browser.downloads

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.takeruf.nagi.R
import java.io.File

/** Resolves at tap time, so installing a viewer or changing defaults also affects old notices. */
open class OpenDownloadActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val uri = intent.data?.takeIf { it.scheme == "content" }
                ?: throw ActivityNotFoundException()
            // An ordinary implicit VIEW honors a default, opens a sole handler directly,
            // and lets Android show its resolver when several handlers have no default.
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, intent.type)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri("", uri) })
        } catch (_: ActivityNotFoundException) {
            cannotOpen()
        } catch (_: SecurityException) {
            cannotOpen()
        } finally {
            finish()
        }
    }

    private fun cannotOpen() {
        Toast.makeText(this, R.string.ui_cannot_open_download, Toast.LENGTH_LONG).show()
    }

    companion object {
        fun pendingIntent(context: Context, uri: Uri, name: String, mimeType: String?): PendingIntent {
            val shared = if (uri.scheme == "file") FileProvider.getUriForFile(context,
                "${context.packageName}.downloads", File(requireNotNull(uri.path))) else uri
            val type = runCatching { context.contentResolver.getType(shared) }.getOrNull()
                ?.takeUnless { it.isBlank() || it == "application/octet-stream" }
                ?: mimeType?.takeUnless { it.isBlank() || it == "application/octet-stream" }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                ?: "application/octet-stream"
            val open = Intent(context, OpenDownloadActivity::class.java).setDataAndType(shared, type)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .apply { clipData = ClipData.newRawUri("", shared) }
            // The file URI is part of PendingIntent identity; equal filenames never alias.
            return PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

class DownloadFileProvider : FileProvider()
