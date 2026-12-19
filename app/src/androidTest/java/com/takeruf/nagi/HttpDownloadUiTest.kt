package com.takeruf.nagi

import android.app.DownloadManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ContentUris
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.test.filters.SdkSuppress
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.CookieManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.takeruf.nagi.domain.model.BrowserSettings
import com.takeruf.nagi.domain.model.ThemeMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Real WebView input -> native confirmation -> one and only one GET of a one-use attachment. */
class HttpDownloadUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val manager get() = instrumentation.targetContext.getSystemService(DownloadManager::class.java)
    private lateinit var server: FixtureServer
    private lateinit var container: AppContainer
    private lateinit var originalSettings: BrowserSettings
    private lateinit var spaceId: String
    private lateinit var parentId: String
    private lateinit var web: WebView
    private var previousIds = emptySet<Long>()
    private lateinit var completion: DownloadCompletionObserver
    private val filename = "資料 日本語.zip"
    private val framePath = "/zip_download/zip_download?ZipFileName=${URLEncoder.encode(filename, "UTF-8")}&signature=fixture"
    private val attributePath = "/opaque?id=fixture"
    private val secondFramePath = framePath.replace("signature=fixture", "signature=second")
    private val documentPath = "/lesson-${System.nanoTime()}.docx"
    private val expiredPath = "/expired-${System.nanoTime()}.docx"
    private val resource = "/mod/resource/view.php?id=42"
    private val redirected = "/pluginfile.php/8/mod_resource/content/3/lesson-${System.nanoTime()}.docx?forcedownload=1"
    private val fallback = "/opaque-${System.nanoTime()}.docx"
    private var ownsCookie = false
    private val bytes = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("日本語.txt")); zip.write("Unsent 日本語 fixture".toByteArray()); zip.closeEntry()
        }
    }.toByteArray()
    private fun main(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun views(view: View): List<WebView> = when (view) {
        is WebView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { views(view.getChildAt(it)) }
        else -> emptyList()
    }
    private fun waitFor(predicate: () -> Boolean) = compose.waitUntil(25_000, predicate)
    private fun js(script: String): String {
        val result = CompletableDeferred<String>()
        main { web.evaluateJavascript(script) { result.complete(it) } }
        return runBlocking { withTimeout(5_000) { result.await() } }
    }
    private fun rows(): List<Pair<Long, Int>> = manager.query(DownloadManager.Query()).use { c -> buildList {
        while (c.moveToNext()) {
            val id = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
            if (id !in previousIds && c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)).startsWith(server.origin + "/"))
                add(id to c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)))
        }
    } }
    private fun visibleConfirmation() = compose.onAllNodesWithTag("download-confirm").fetchSemanticsNodes().isNotEmpty()
    private fun tap(id: String) {
        compose.waitForIdle()
        val painted = CompletableDeferred<Unit>()
        main { web.postVisualStateCallback(0, object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) { painted.complete(Unit) }
        }) }
        runBlocking { withTimeout(5_000) { painted.await() } }
        val point = JSONArray(js("(()=>{const r=document.getElementById('$id').getBoundingClientRect();return [r.x+r.width/2,r.y+r.height/2,innerWidth]})()"))
        main {
            val scale = web.width / point.getDouble(2)
            val now = SystemClock.uptimeMillis()
            val x = (point.getDouble(0) * scale).toFloat(); val y = (point.getDouble(1) * scale).toFloat()
            val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(now, now + 80, MotionEvent.ACTION_UP, x, y, 0)
            web.dispatchTouchEvent(down); web.dispatchTouchEvent(up); down.recycle(); up.recycle()
        }
    }
    private fun confirm(accept: Boolean) {
        waitFor { visibleConfirmation() }
        compose.onNodeWithTag(if (accept) "download-confirm" else "download-cancel").performClick()
        waitFor { !visibleConfirmation() }
    }
    private fun assertSource() {
        assertEquals("\"same live source\"", js("window.sourceToken"))
        assertEquals("\"Unsent 日本語 draft\"", js("document.getElementById('draft').value"))
        assertEquals(parentId, runBlocking { container.workspace.dao.spaces().first { it.id == spaceId }.activeTabId })
    }
    private fun assertSavedOnce(path: String) {
        waitFor { rows().any { it.second == DownloadManager.STATUS_SUCCESSFUL } }
        val downloads = rows()
        assertEquals(1, downloads.size)
        assertEquals(1, server.requests.count { it.path == path })
        ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(downloads.single().first)).use {
            assertArrayEquals(bytes, it.readBytes())
        }
        assertSource()
    }
    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.getExternalFilesDir(null), "http-download-$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
    @Before fun setup() {
        completion = DownloadCompletionObserver(instrumentation.targetContext)
        previousIds = manager.query(DownloadManager.Query()).use { c -> buildSet {
            while (c.moveToNext()) add(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)))
        } }
        server = FixtureServer(pages = mapOf("/source" to """
            <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1"><title>Download intent source</title>
            <style>button,a{display:block;padding:18px;margin:14px;font:18px sans-serif}</style>
            <button id="frame" onclick='window.startFrame()'>Create download frame</button>
            <a id="attribute" href="$attributePath" download="属性 日本語.zip" target="_blank">Download named export</a>
            <a id="authenticated" href="/download" download="attribute-name.zip" target="_blank" onclick="window.authClicks=(window.authClicks||0)+1">Cookie-bearing download</a>
            <a id="viewer" href="/viewer?filename=archive.zip">Open ordinary viewer</a>
            <button id="fetch" onclick='fetch(${JSONObject.quote(framePath)}).then(r=>r.arrayBuffer()).then(b=>window.fetchedBytes=b.byteLength)'>Fetch application data</button>
            <textarea id="draft">Unsent 日本語 draft</textarea>
            <script>window.sourceToken='same live source';window.startFrame=()=>{const f=document.createElement('iframe');
            f.hidden=true;f.src=${JSONObject.quote(framePath)};document.body.append(f);};</script>
        """.trimIndent(), "/viewer?filename=archive.zip" to "<!doctype html><title>Ordinary viewer</title><h1>Keep browsing</h1>"),
            oneShotDownloads = mapOf(framePath to bytes, secondFramePath to bytes, attributePath to bytes), host = "127.0.0.2",
            redirects = mapOf(resource to redirected),
            cookieProtectedDownloads = setOf("/download", documentPath, expiredPath, resource, redirected, fallback),
            documents = listOf(documentPath, expiredPath, redirected, fallback).associateWith { bytes },
            expiringDocuments = setOf(expiredPath, redirected, fallback))
        container = (compose.activity.application as NagiApplication).container
        runBlocking {
            container.workspace.ready.await()
            originalSettings = container.settings.settings.first()
            val dark = InstrumentationRegistry.getArguments().getString("httpDownloadTheme") == "dark"
            container.settings.update { it.copy(automaticSearchRegion = false, openLinksInNewTab = false,
                theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) }
            container.spaces.create("HTTP Download QA ${System.nanoTime()}")
            spaceId = container.settings.settings.first().selectedSpaceId
            parentId = container.tabs.create(spaceId, server.origin + "/source")
        }
        waitFor {
            main { views(compose.activity.window.decorView).firstOrNull { it.isShown && it.url == server.origin + "/source" && it.progress == 100 }?.let { web = it } }
            ::web.isInitialized && js("document.readyState") == "\"complete\""
        }
    }
    @After fun cleanup() {
        if (ownsCookie) {
            val cleared = CompletableDeferred<Unit>()
            main { CookieManager.getInstance().setCookie(server.origin, "nagi_download_auth=; Max-Age=0; Path=/") { cleared.complete(Unit) } }
            runBlocking { withTimeout(5_000) { cleared.await() } }
        }
        if (::server.isInitialized) { completion.await(rows().map { it.first }).forEach(manager::remove); server.close() }
        if (::completion.isInitialized) completion.close()
        if (::container.isInitialized) runBlocking {
            if (::spaceId.isInitialized) container.spaces.delete(spaceId)
            if (::originalSettings.isInitialized) container.settings.update { originalSettings }
        }
    }
    @Test fun cancelledFrameDoesNotConsumeUrlAndCanThenBeAccepted() {
        tap("frame"); waitFor { visibleConfirmation() }
        compose.onNodeWithText(filename).assertIsDisplayed()
        assertEquals(0, server.requests.count { it.path == framePath })
        capture("frame-confirmation")
        confirm(false)
        assertTrue(rows().isEmpty()); assertSource()
        assertEquals(0, server.requests.count { it.path == framePath })
        tap("frame"); confirm(true); assertSavedOnce(framePath)
    }
    @Test fun delayedDuplicateFramesAreHeldWithoutPreflightOrSecondGet() {
        tap("frame"); waitFor { visibleConfirmation() }
        js("window.startFrame();true")
        SystemClock.sleep(1200)
        assertEquals(1, compose.onAllNodesWithTag("download-confirm").fetchSemanticsNodes().size)
        assertEquals(0, server.requests.count { it.path == framePath })
        assertTrue(rows().isEmpty())
        confirm(true); assertSavedOnce(framePath)
    }
    @Test fun sameOriginDownloadAttributeUsesNameAndAvoidsEmptyChildTab() {
        tap("attribute"); waitFor { visibleConfirmation() }
        compose.onNodeWithText("属性 日本語.zip").assertIsDisplayed()
        assertEquals(0, server.requests.count { it.path == attributePath })
        capture("attribute-confirmation")
        confirm(false)
        waitFor { js("window.__nagiPageDownloads.isBusy()") == "false" }
        assertTrue(rows().isEmpty()); assertSource()
        tap("attribute"); confirm(true); assertSavedOnce(attributePath)
    }
    @Test fun filenameInOrdinaryViewerUrlDoesNotHijackNavigation() {
        tap("viewer")
        waitFor { var ready = false; main { ready = web.url == server.origin + "/viewer?filename=archive.zip" && web.title == "Ordinary viewer" }; ready }
        assertFalse(visibleConfirmation()); assertTrue(rows().isEmpty())
        assertEquals(1, server.requests.count { it.path == "/viewer?filename=archive.zip" })
    }
    @Test fun forgedCrossOriginOrCredentialedDownloadMessageIsRejected() {
        val otherHost = server.origin.replace("127.0.0.2", "localhost")
        val credentialed = server.origin.replace("://", "://user:password@")
        for (url in listOf("$otherHost$attributePath", "$credentialed$attributePath", "file:///private.txt"))
            js("window.nagiDownload.postMessage(JSON.stringify({kind:'http',id:'forged',url:${JSONObject.quote(url)},name:'unsafe.zip'}));true")
        instrumentation.waitForIdleSync()
        assertFalse(visibleConfirmation()); assertTrue(rows().isEmpty())
        assertEquals(0, server.requests.count { it.path == attributePath })
        assertSource()
    }
    @Test fun fetchOfDownloadShapedUrlRemainsApplicationData() {
        tap("fetch")
        waitFor { js("window.fetchedBytes||0") == bytes.size.toString() }
        assertFalse(visibleConfirmation()); assertTrue(rows().isEmpty())
        assertEquals(1, server.requests.count { it.path == framePath })
        assertSource()
    }
    @Test fun ordinaryIframeIsNotTurnedIntoDownloadByFilenameMetadata() {
        js("const f=document.createElement('iframe');f.id='viewerFrame';f.src='/viewer?filename=archive.zip';document.body.append(f);true")
        waitFor { js("document.getElementById('viewerFrame').contentDocument?.title") == "\"Ordinary viewer\"" }
        assertFalse(visibleConfirmation()); assertTrue(rows().isEmpty())
        assertEquals(1, server.requests.count { it.path == "/viewer?filename=archive.zip" })
        assertSource()
    }
    private fun setDownloadCookie() {
        val set = CompletableDeferred<Unit>()
        main { CookieManager.getInstance().setCookie(server.origin, "nagi_download_auth=fixture; Path=/; HttpOnly") { set.complete(Unit) } }
        runBlocking { withTimeout(5_000) { set.await() } }
        ownsCookie = true
    }
    @Test @SdkSuppress(minSdkVersion = 29)
    fun authenticatedOneUseDocumentSavesFirstResponse() = checkDocument(expiredPath)

    @Test @SdkSuppress(minSdkVersion = 29)
    fun authenticatedResourceRedirectKeepsFirstDocumentResponse() {
        checkDocument(redirected, link = resource, attribute = false)
        assertEquals(1, server.requests.count { it.path == resource })
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun authenticatedDocumentWithoutDownloadAttributeInPopup() =
        checkDocument(redirected, attribute = false, popup = true)

    @Test @SdkSuppress(minSdkVersion = 29)
    fun authenticatedFrameSavesOneUseDocument() = checkDocument(redirected, frame = true)

    @Test @SdkSuppress(minSdkVersion = 29)
    fun loginHtmlOnOpaqueFallbackIsNotSavedAsDocument() =
        checkDocument(fallback, attribute = false, expectSaved = false)

    @Test @SdkSuppress(minSdkVersion = 29)
    fun authenticatedDocumentKeepsOriginalBytes() = checkDocument(documentPath)

    private fun checkDocument(path: String, link: String = path, attribute: Boolean = true, popup: Boolean = false,
        expectSaved: Boolean = true, frame: Boolean = false) {
        setDownloadCookie()
        val context = instrumentation.targetContext
        val name = path.substringBefore('?').substringAfterLast('/')
        val notifications = context.getSystemService(NotificationManager::class.java)
        js("""(()=>{const a=document.getElementById('authenticated'); a.href=${JSONObject.quote(link)};
            if (!$attribute) a.removeAttribute('download'); if (!$popup) a.target=''; return true})()""")
        if (frame) js("""(()=>{const f=document.createElement('iframe'); f.hidden=true;
            f.src=${JSONObject.quote(link)};document.body.append(f);return true})()""")
        else tap("authenticated")
        waitFor { visibleConfirmation() }
        compose.onNodeWithText(name).assertIsDisplayed()
        assertEquals(1, server.requests.count { it.path == path })
        confirm(true)
        fun notice() = notifications.activeNotifications.firstOrNull {
            it.notification.extras.getString(Notification.EXTRA_TITLE) == name &&
                it.notification.flags and Notification.FLAG_ONGOING_EVENT == 0
        }
        waitFor { notice() != null }
        val result = requireNotNull(notice())
        notifications.cancel(result.tag, result.id)
        assertEquals(if (expectSaved) 1 else 2, server.requests.count { it.path == path })
        val expected = if (expectSaved) R.string.ui_download_saved else R.string.ui_download_unexpected_web_page
        assertEquals(context.getString(expected), result.notification.extras.getString(Notification.EXTRA_TEXT))
        waitFor { rows().isEmpty() }
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        resolver.query(collection, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ?", arrayOf(name), null)!!.use { cursor ->
            assertEquals(if (expectSaved) 1 else 0, cursor.count)
            if (cursor.moveToFirst()) {
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                try { resolver.openInputStream(uri)!!.use { assertArrayEquals(bytes, it.readBytes()) } }
                finally { resolver.delete(uri, null, null) }
            }
        }
        waitFor { runBlocking { container.workspace.dao.spaces().first { it.id == spaceId }.activeTabId } == parentId }
        if (!frame) assertEquals("1", js("window.authClicks"))
        assertSource()
    }
    @Test fun cookieBearingAttributeHonorsHeaderFilenameAndCancellation() {
        setDownloadCookie()
        tap("authenticated"); waitFor { visibleConfirmation() }
        compose.onNodeWithText("nagi.txt").assertIsDisplayed()
        assertEquals(1, server.requests.count { it.path == "/download" })
        confirm(false)
        waitFor { js("window.__nagiPageDownloads.isBusy()") == "false" }
        assertTrue(rows().isEmpty())
        assertEquals(1, server.requests.count { it.path == "/download" })
        assertEquals("1", js("window.authClicks"))
        assertSource()
    }
    @Test fun repeatedExportsWithSameNameKeepBothFiles() {
        tap("frame"); confirm(true); assertSavedOnce(framePath)
        js("const f=document.createElement('iframe');f.hidden=true;f.src=${JSONObject.quote(secondFramePath)};document.body.append(f);true")
        confirm(true)
        waitFor { rows().size == 2 && rows().all { it.second in setOf(DownloadManager.STATUS_SUCCESSFUL, DownloadManager.STATUS_FAILED) } }
        assertTrue("Repeated exports must succeed: ${rows()}", rows().all { it.second == DownloadManager.STATUS_SUCCESSFUL })
        val locations = manager.query(DownloadManager.Query().setFilterById(*rows().map { it.first }.toLongArray())).use { c -> buildList {
            while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)))
        } }
        assertEquals(2, locations.distinct().size)
        rows().forEach { row -> ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(row.first)).use { assertArrayEquals(bytes, it.readBytes()) } }
        assertEquals(1, server.requests.count { it.path == secondFramePath }); assertSource()
    }
}
