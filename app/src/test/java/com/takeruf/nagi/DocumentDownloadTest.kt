package com.takeruf.nagi

import com.takeruf.nagi.browser.downloads.DocumentDownload
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class DocumentDownloadTest {
    @Test fun detectsHtmlWithOrWithoutDoctypeAndByteOrderMark() {
        for (prefix in listOf("<!DOCTYPE html>\r\n<html", "\uFEFF  \n<HTML lang='ja'>", "<head>", "<body class='login'>")) {
            assertTrue(DocumentDownload.isHtml(prefix.byteInputStream()))
        }
    }

    @Test fun embeddedMarkupIsNotAnHtmlResponseAndReadingIsBounded() {
        for (prefix in listOf("PK\u0003\u0004<html>", "%PDF-1.7\n<body>", "<htmlish>", "")) {
            assertFalse(DocumentDownload.isHtml(prefix.byteInputStream()))
        }
        val input = object : ByteArrayInputStream(("<!DOCTYPE html>" + "x".repeat(4096)).toByteArray()) {
            override fun read(buffer: ByteArray, offset: Int, count: Int) = super.read(buffer, offset, minOf(3, count))
        }
        assertTrue(DocumentDownload.isHtml(input))
        assertTrue(input.available() >= 3072)
    }
}
