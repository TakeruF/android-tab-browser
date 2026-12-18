package com.takeruf.nagi

import com.takeruf.nagi.browser.downloads.DownloadFilename
import com.takeruf.nagi.browser.downloads.HttpDownloadIntent
import org.junit.Assert.*
import org.junit.Test
import java.net.URLEncoder

class HttpDownloadIntentTest {
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
    @Test fun protectedContentAndForcedDownloadsDoNotHijackOrdinaryViewers() {
        val url = "https://courses.example/files/42/resource/content/3/Lesson%20%209.docx"
        assertEquals(HttpDownloadIntent.Candidate("Lesson  9.docx", true), HttpDownloadIntent.candidate(url))
        assertNull(HttpDownloadIntent.candidate("$url?forcedownload=0"))
        assertNull(HttpDownloadIntent.candidate(url.replace("docx", "pdf")))
        assertNull(HttpDownloadIntent.candidate(url.replace("content/3", "content/view")))
        assertEquals(HttpDownloadIntent.Candidate("Lesson  9.pdf", true),
            HttpDownloadIntent.candidate(url.replace("docx", "pdf?forcedownload=1")))
        assertNull(HttpDownloadIntent.candidate("https://example.com/view?filename=lesson.docx"))
        assertNull(HttpDownloadIntent.candidate("https://example.com/documents/lesson.docx"))
    }
    @Test fun recognizesExplicitIntentAcrossUnrelatedDownloadRoutes() {
        val name = "配布資料（Handouts）.zip"
        for (url in listOf(
            "https://files.example/zip_download/zip_download?ZipFileName=${encode(name)}&signature=unchanged",
            "https://reports.example/api/export?file_name=${encode(name)}",
            "https://cdn.example/token?download=true&downloadFileName=${encode(name)}",
            "http://127.0.0.1/download/archive.zip?signature=abc"
        )) assertEquals(url, if (url.contains("archive.zip")) "archive.zip" else name, HttpDownloadIntent.navigationName(url))
        assertEquals("report.csv", HttpDownloadIntent.navigationName("https://cdn.example/report.csv?download=1"))
    }
    @Test fun respectsExplicitContentDispositionOnSignedUrls() {
        val disposition = "attachment; filename*=UTF-8'ja'${encode("日本語+資料.csv").replace("+", "%20")}"
        assertEquals("日本語+資料.csv", HttpDownloadIntent.navigationName("https://cdn.example/object?response-content-disposition=${encode(disposition)}&signature=opaque"))
        assertEquals("report.csv", HttpDownloadIntent.navigationName("https://other.example/object?rscd=${encode("attachment; filename=report.csv")}"))
    }
    @Test fun leavesNormalPagesMediaAndAmbiguousMetadataInWebView() {
        for (url in listOf("https://example.com/downloads", "https://example.com/download/help",
            "https://example.com/view?filename=report.zip", "https://example.com/image.png",
            "https://example.com/movie.mp4", "https://example.com/page.pdf", "https://example.com/data.json",
            "https://example.com/share/archive.zip?dl=0", "https://example.com/documents/plan.docx",
            "https://example.com/export?filename=a.csv&fileName=b.csv", "https://example.com/export?filename=%FF",
            "https://example.com/export?filename=%00name.csv", "file:///archive.zip", "javascript:download()",
            "https://user:password@example.com/archive.zip", "https://[broken/archive.zip"))
            assertNull(url, HttpDownloadIntent.navigationName(url))
    }
    @Test fun intactHeaderWinsAndLossyHeaderCanRecoverWithoutRewritingUrl() {
        val url = "https://any.example/export?filename=${encode("配布資料.zip")}&signature=opaque"
        assertEquals("server.csv", DownloadFilename.preferred(url, "attachment; filename=server.csv"))
        assertEquals("配布資料.zip", DownloadFilename.preferred(url, "attachment; filename=????.zip"))
        assertEquals("link.csv", DownloadFilename.preferred(url, null, "link.csv"))
        assertEquals("????.zip", DownloadFilename.preferred("https://example.com/object", "attachment; filename=????.zip"))
    }
    @Test fun extendedHeaderSupportsLanguageCharsetAndFallback() {
        assertEquals("日本語+資料.csv", DownloadFilename.fromDisposition("attachment; filename=ascii.csv; filename*=UTF-8'ja'%E6%97%A5%E6%9C%AC%E8%AA%9E+%E8%B3%87%E6%96%99.csv"))
        assertEquals("café.txt", DownloadFilename.fromDisposition("attachment; filename*=ISO-8859-1'en'caf%E9.txt"))
        assertEquals("fallback.csv", DownloadFilename.fromDisposition("attachment; filename*=UTF-8''%FF; filename=fallback.csv"))
        assertEquals("two; words.txt", DownloadFilename.fromDisposition("attachment; filename=\"two; words.txt\""))
        assertEquals("safe.txt", DownloadFilename.fromDisposition("attachment; xfilename=wrong.txt; filename=safe.txt"))
    }
    @Test fun frameNavigationDetectionDoesNotTreatFetchesOrImagesAsDownloads() {
        assertTrue(HttpDownloadIntent.isFrameNavigation(mapOf("Sec-Fetch-Dest" to "iframe")))
        assertTrue(HttpDownloadIntent.isFrameNavigation(mapOf("upgrade-insecure-requests" to "1", "Accept" to "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")))
        assertFalse(HttpDownloadIntent.isFrameNavigation(mapOf("Accept" to "text/html")))
        assertFalse(HttpDownloadIntent.isFrameNavigation(mapOf("Sec-Fetch-Dest" to "empty", "Accept" to "*/*")))
        assertFalse(HttpDownloadIntent.isFrameNavigation(mapOf("Accept" to "image/avif,image/webp,*/*")))
    }
    @Test fun filenameBudgetPreservesUnicodeExtensionAndStagingHeadroom() {
        for (name in listOf("日".repeat(160) + ".zip", "😀".repeat(160) + ".tar.gz", "x".repeat(500) + ".csv")) {
            val safe = DownloadFilename.sanitize(name)
            assertTrue(safe.toByteArray(Charsets.UTF_8).size <= 224)
            assertTrue(safe.length <= 160)
            assertTrue(safe.endsWith(if (name.endsWith(".tar.gz")) ".tar.gz" else name.substring(name.lastIndexOf('.'))))
            assertFalse(safe.contains('\uFFFD'))
            assertEquals(safe, DownloadFilename.sanitize(safe))
            assertTrue(("9223372036854775807-" + safe + " (99)").toByteArray(Charsets.UTF_8).size <= 255)
        }
        assertEquals("bad_name.zip", DownloadFilename.sanitize("bad\uD800name.zip"))
        assertEquals("download", DownloadFilename.sanitize(" .. "))
    }
}
