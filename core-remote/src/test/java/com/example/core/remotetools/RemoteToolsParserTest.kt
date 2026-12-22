package com.example.core.remotetools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteToolsParserTest {

    @Test
    fun joinAndParentRemotePath_handleRootAndNestedPaths() {
        assertEquals("/docs", RemoteToolsClient.joinRemotePath("/", "docs"))
        assertEquals("/docs/notes.txt", RemoteToolsClient.joinRemotePath("/docs", "notes.txt"))
        assertEquals("/docs", RemoteToolsClient.parentRemotePath("/docs/notes.txt"))
        assertEquals("/", RemoteToolsClient.parentRemotePath("/docs"))
        assertEquals("/", RemoteToolsClient.parentRemotePath("/"))
    }

    @Test
    fun parseFtpListLine_parsesUnixAndWindowsListings() {
        val dirEntry = RemoteToolsClient.parseFtpListLine(
            "drwxr-xr-x 2 user group 4096 Dec 20 12:34 Projects",
            "/home"
        )
        assertNotNull(dirEntry)
        assertEquals("Projects", dirEntry!!.name)
        assertEquals("/home/Projects", dirEntry.fullPath)
        assertTrue(dirEntry.isDirectory)

        val fileEntry = RemoteToolsClient.parseFtpListLine(
            "-rw-r--r-- 1 user group 2048 Dec 20 12:34 report final.pdf",
            "/home"
        )
        assertNotNull(fileEntry)
        assertEquals("report final.pdf", fileEntry!!.name)
        assertEquals(2048L, fileEntry.sizeBytes)
        assertFalse(fileEntry.isDirectory)

        val dosDir = RemoteToolsClient.parseFtpListLine(
            "12-20-26  10:15AM       <DIR>          Backups",
            "/"
        )
        assertNotNull(dosDir)
        assertEquals("Backups", dosDir!!.name)
        assertTrue(dosDir.isDirectory)
    }

    @Test
    fun parseWebDavMultistatus_extractsCollectionsAndFiles() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <d:multistatus xmlns:d="DAV:">
              <d:response>
                <d:href>/dav/</d:href>
                <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>/dav/Photos/</d:href>
                <d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat>
              </d:response>
              <d:response>
                <d:href>/dav/notes%201.txt</d:href>
                <d:propstat><d:prop><d:resourcetype/><d:getcontentlength>512</d:getcontentlength></d:prop></d:propstat>
              </d:response>
            </d:multistatus>
        """.trimIndent()

        val entries = RemoteToolsClient.parseWebDavMultistatus(xml, "/dav")
        assertEquals(2, entries.size)
        assertTrue(entries[0].isDirectory)
        assertEquals("Photos", entries[0].name)
        assertFalse(entries[1].isDirectory)
        assertEquals("notes 1.txt", entries[1].name)
        assertEquals(512L, entries[1].sizeBytes)
    }
}
