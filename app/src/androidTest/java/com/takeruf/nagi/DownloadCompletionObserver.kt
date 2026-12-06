package com.takeruf.nagi

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap

/** Do not race fixture cleanup against DownloadProvider's final MediaStore update. */
class DownloadCompletionObserver(private val context: Context) : AutoCloseable {
    private val completed = ConcurrentHashMap.newKeySet<Long>()
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE)
                completed.add(intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1))
        }
    }
    init {
        ContextCompat.registerReceiver(context, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED)
    }
    fun await(ids: List<Long>): List<Long> {
        val deadline = SystemClock.elapsedRealtime() + 25_000
        while (!completed.containsAll(ids) && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(50)
        // Leave unfinished fixture jobs for provider completion rather than
        // deleting a live MediaStore row. No provider/job settings are altered.
        val ready = ids.filter(completed::contains)
        if (ready.size != ids.size) android.util.Log.i("NagiDownloadQA", "Preserving ${ids.size - ready.size} unfinished fixture jobs")
        return ready
    }
    override fun close() { context.unregisterReceiver(receiver) }
}
