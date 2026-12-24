package com.example.core.remotetools

import com.jcraft.jsch.HostKeyRepository
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

class SshKnownHostsAndStreamingTest {

    private fun buildWireSshKey(keyType: String, payloadSeed: Byte): ByteArray {
        val typeBytes = keyType.toByteArray(Charsets.US_ASCII)
        val payload = ByteArray(32) { idx -> ((idx + payloadSeed.toInt()) and 0xFF).toByte() }
        return ByteBuffer.allocate(4 + typeBytes.size + payload.size).apply {
            putInt(typeBytes.size)
            put(typeBytes)
            put(payload)
        }.array()
    }

    @Test
    fun sshKnownHostsStore_tofuPinVerifyPersistAndRejectChangedKey() {
        val tempFile = File.createTempFile("docklink_known_hosts_", ".txt")
        tempFile.delete()
        try {
            val keyV1 = buildWireSshKey("ssh-ed25519", 1)
            val keyV2 = buildWireSshKey("ssh-ed25519", 99)

            val store = SshKnownHostsStore(tempFile)
            assertEquals("ssh-ed25519", SshKnownHostsStore.extractSshKeyType(keyV1))
            assertEquals(HostKeyRepository.NOT_INCLUDED, store.check("[192.168.1.50]:2222", keyV1))

            // 1. First connection pins host key
            val first = store.verifyOrPin("192.168.1.50", 2222, "ssh-ed25519", keyV1)
            assertTrue(first is SshHostKeyDecision.PinnedNew)
            val fpV1 = (first as SshHostKeyDecision.PinnedNew).fingerprint
            assertTrue(fpV1.startsWith("SHA256:"))
            assertEquals(fpV1, store.getFingerprint("192.168.1.50", 2222))

            // 2. Reload from disk and verify exact match
            val reloaded = SshKnownHostsStore(tempFile)
            assertEquals(HostKeyRepository.OK, reloaded.check("[192.168.1.50]:2222", keyV1))
            val second = reloaded.verifyOrPin("192.168.1.50", 2222, "ssh-ed25519", keyV1)
            assertEquals(SshHostKeyDecision.Verified(fpV1), second)

            // 3. Changed key MUST be rejected with mismatch details
            assertEquals(HostKeyRepository.CHANGED, reloaded.check("[192.168.1.50]:2222", keyV2))
            val changed = reloaded.verifyOrPin("192.168.1.50", 2222, "ssh-ed25519", keyV2)
            assertTrue(changed is SshHostKeyDecision.Mismatch)
            val mismatch = (changed as SshHostKeyDecision.Mismatch).mismatch
            assertEquals(fpV1, mismatch.expectedFingerprint)
            assertNotEquals(fpV1, mismatch.actualFingerprint)
            assertNotNull(reloaded.lastMismatch)

            // 4. Explicit user trust updates key & clears mismatch
            reloaded.trustHostKey(mismatch)
            assertNull(reloaded.lastMismatch)
            assertEquals(HostKeyRepository.OK, reloaded.check("[192.168.1.50]:2222", keyV2))

            // 5. Host removal clears stored fingerprint
            reloaded.removeHost("192.168.1.50", 2222)
            assertNull(reloaded.getFingerprint("192.168.1.50", 2222))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun sshKnownHostsStore_tofuUserInfoOnlyAcceptsFirstSeenPrompt() {
        val ui = SshKnownHostsStore().createTofuUserInfo()
        assertTrue(ui.promptYesNo("The authenticity of host '10.0.0.5' can't be established. Are you sure?"))
        assertFalse(ui.promptYesNo("WARNING: REMOTE HOST IDENTIFICATION HAS CHANGED!"))
        assertFalse(ui.promptYesNo("Host key changed for 10.0.0.5"))
        assertFalse(ui.promptYesNo("Unknown prompt"))
    }

    @Test
    fun copyStreamWithProgress_streamsLargePayloadInBoundedChunks() {
        val totalSize = 200 * 1024 + 317 // > 6 chunks at 32KB
        val sourceBytes = ByteArray(totalSize) { i -> ((i * 31) and 0xFF).toByte() }
        val out = ByteArrayOutputStream()
        val reported = mutableListOf<Pair<Long, Long>>()

        val copied = RemoteToolsClient.copyStreamWithProgress(
            input = ByteArrayInputStream(sourceBytes),
            output = out,
            totalBytes = totalSize.toLong(),
            bufferSize = 16 * 1024
        ) { done, total ->
            reported.add(done to total)
        }

        assertEquals(totalSize.toLong(), copied)
        assertArrayEquals(sourceBytes, out.toByteArray())
        assertTrue("Expected multiple progress updates", reported.size >= 5)
        assertEquals(totalSize.toLong() to totalSize.toLong(), reported.last())
        for (i in 1 until reported.size) {
            assertTrue(reported[i].first >= reported[i - 1].first)
        }
    }

    @Test
    fun remoteToolsClient_pathAndListingParsersWork() {
        assertEquals("/home/user/file.bin", RemoteToolsClient.joinRemotePath("/home/user/", "file.bin"))
        assertEquals("/home", RemoteToolsClient.parentRemotePath("/home/user/"))
        assertEquals("/", RemoteToolsClient.parentRemotePath("/home"))

        val unixDir = RemoteToolsClient.parseFtpListLine(
            "drwxr-xr-x 2 root root 4096 Jan 01 12:00 backups",
            "/srv"
        )
        assertNotNull(unixDir)
        assertTrue(unixDir!!.isDirectory)
        assertEquals("/srv/backups", unixDir.fullPath)

        val dosFile = RemoteToolsClient.parseFtpListLine(
            "01-10-25 04:20PM 8192 report.pdf",
            "/docs"
        )
        assertNotNull(dosFile)
        assertFalse(dosFile!!.isDirectory)
        assertEquals(8192L, dosFile.sizeBytes)

        val davXml = """
            <d:multistatus xmlns:d="DAV:">
              <d:response><d:href>/dav/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
              <d:response><d:href>/dav/photos/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
              <d:response><d:href>/dav/notes.txt</d:href><d:propstat><d:prop><d:getcontentlength>42</d:getcontentlength></d:prop></d:propstat></d:response>
            </d:multistatus>
        """.trimIndent()
        val entries = RemoteToolsClient.parseWebDavMultistatus(davXml, "/dav")
        assertEquals(2, entries.size)
        assertEquals("photos", entries[0].name)
        assertTrue(entries[0].isDirectory)
        assertEquals("notes.txt", entries[1].name)
        assertEquals(42L, entries[1].sizeBytes)
    }

    @Test
    fun pureKotlinBase64_roundTripsAllByteLengthsForApi24Compatibility() {
        for (len in 0..35) {
            val raw = ByteArray(len) { idx -> ((idx * 53 + 17) and 0xFF).toByte() }
            val padded = SshKnownHostsStore.encodeBase64(raw, padded = true)
            val unpadded = SshKnownHostsStore.encodeBase64(raw, padded = false)
            assertArrayEquals("Length $len padded mismatch", raw, SshKnownHostsStore.decodeBase64(padded))
            assertArrayEquals("Length $len unpadded mismatch", raw, SshKnownHostsStore.decodeBase64(unpadded))
        }
        assertArrayEquals("abc".toByteArray(), SshKnownHostsStore.decodeBase64(" YW Jj "))
        assertNull(SshKnownHostsStore.decodeBase64("abc!"))
        assertNull(SshKnownHostsStore.decodeBase64("a"))
    }
}
