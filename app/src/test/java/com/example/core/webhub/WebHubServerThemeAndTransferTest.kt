package com.example.core.webhub

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.NetworkSnapshot
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class WebHubServerThemeAndTransferTest {

    private lateinit var testScope: CoroutineScope
    private lateinit var shareDir: File
    private lateinit var coordinator: WebHubShareCoordinator
    private lateinit var server: WebHubServer
    private var boundPort: Int = 0
    private val testPin = "246810"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        shareDir = File(context.cacheDir, "test_dockhub_share_${System.nanoTime()}").apply { mkdirs() }
        coordinator = WebHubShareCoordinator(shareDir = shareDir, scope = testScope)
        server = WebHubServer(
            statusProvider = {
                WebHubServer.HubStatusSnapshot(
                    network = NetworkSnapshot(lanIp = "127.0.0.1", dockBatteryPct = 88),
                    adbState = AdbConnectionState.CONNECTED,
                    connectedEndpoint = "192.168.1.50:5555",
                    deviceTelemetry = DeviceTelemetry(model = "Pixel Test", batteryLevel = 92),
                    streamTelemetry = StreamTelemetry(isStreaming = false, fps = 60f, decodeLatencyMs = 4.2f),
                    activeMode = RemoteMode.VIRTUAL_DISPLAY,
                    recentLogs = listOf("Started")
                )
            },
            actionHandler = object : WebHubServer.HubActionHandler {
                override fun onRemoteTap(normX: Float, normY: Float) = Unit
                override fun onRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) = Unit
                override fun onRemoteMouse(dx: Int, dy: Int, wheel: Int, clickButton: Int) = Unit
                override fun onRemoteKey(keyCode: Int) = Unit
                override fun onRemoteMedia(consumerCode: Int, adbKeyCode: Int) = Unit
                override fun onRemoteText(text: String) = Unit
                override fun onSelectMode(mode: RemoteMode) = Unit
                override fun onToggleStream() = Unit
                override fun onResetDisplay() = Unit
                override suspend fun onRunAdbShell(command: String): String = "ok"
                override fun onLaunchShortcut(shortcutId: String) = Unit
                override fun onWebClientEvent(message: String) = Unit
            },
            allowRemoteAdbShellProvider = { false },
            shareCoordinator = coordinator
        )
        boundPort = server.start(18765, testPin).getOrThrow()
    }

    @After
    fun tearDown() {
        WebHubServer.updateThemeCss(WebHubTemplates.DEFAULT_THEME_CSS)
        server.shutdown()
        coordinator.clearSharing()
        testScope.cancel()
        shareDir.deleteRecursively()
    }

    @Test
    fun themeCss_injectsIntoMainAndWatchHtmlAndStatusJson() {
        val customCss = "color-scheme:light;--bg:#faf9f6;--primary:#735a00;"
        WebHubServer.updateThemeCss(customCss)

        val rootResp = request("GET", "/")
        assertEquals(200, rootResp.code)
        val rootHtml = rootResp.body.toString(Charsets.UTF_8)
        assertTrue(rootHtml.contains(customCss))
        assertTrue(rootHtml.contains("""<link rel="manifest" href="/manifest.webmanifest">"""))

        val watchResp = request("GET", "/watch")
        assertEquals(200, watchResp.code)
        assertTrue(watchResp.body.toString(Charsets.UTF_8).contains(customCss))

        val statusResp = request("GET", "/api/status", token = testPin)
        assertEquals(200, statusResp.code)
        val json = JSONObject(statusResp.body.toString(Charsets.UTF_8))
        assertEquals(customCss, json.getString("themeCss"))
        assertFalse(json.getBoolean("shellAllowed"))
        assertFalse(json.getBoolean("previewReady"))
        assertFalse(json.getBoolean("uploadReady"))
        assertEquals("", json.getString("downloadName"))
    }

    @Test
    fun pwaAssets_arePublicForGetCachedForIconsAndRejectPostWith405() {
        val manifest = request("GET", "/manifest.webmanifest")
        assertEquals(200, manifest.code)
        assertTrue(manifest.body.toString(Charsets.UTF_8).contains("DockLink Web Hub"))

        val worker = request("GET", "/hub-worker.js")
        assertEquals(200, worker.code)
        assertTrue(worker.body.toString(Charsets.UTF_8).contains("fetch"))

        val icon192 = request("GET", "/hub-192.png")
        assertEquals(200, icon192.code)
        assertTrue(icon192.body.size > 50)
        assertSame(WebHubTemplates.getHubIconPng(192), WebHubTemplates.getHubIconPng(192))

        val postManifest = request("POST", "/manifest.webmanifest")
        assertEquals(405, postManifest.code)
    }

    @Test
    fun fileUpload_streamsToCacheFileRespectsConflictSizeLimitAndCleansUpOnClear() {
        val payload = "Hello DockLink streaming upload!".toByteArray(Charsets.UTF_8)

        // Rejected when not accepting uploads
        val conflict = request(
            method = "POST",
            path = "/api/files/upload",
            token = testPin,
            body = payload,
            headers = mapOf("X-File-Name" to "../bad%20name?.txt")
        )
        assertEquals(409, conflict.code)

        // Enable 1 upload, verify >4 MiB fails with 413 cleanly
        coordinator.setAcceptingUpload(true)
        val oversized = request(
            method = "POST",
            path = "/api/files/upload",
            token = testPin,
            body = ByteArray(WebHubTemplates.FILE_LIMIT + 1)
        )
        assertEquals(413, oversized.code)

        // Valid upload succeeds and lands on disk in shareDir with sanitized filename
        val ok = request(
            method = "POST",
            path = "/api/files/upload",
            token = testPin,
            body = payload,
            headers = mapOf("X-File-Name" to "../my%20notes?.txt")
        )
        assertEquals(200, ok.code)

        val meta = coordinator.incomingFile.value
        assertNotNull(meta)
        assertEquals("_my notes_.txt", meta!!.name)
        assertTrue(meta.file.exists())
        assertArrayEquals(payload, meta.file.readBytes())
        assertFalse(coordinator.acceptingUpload.value)

        // clearSharing removes disk temp file
        coordinator.clearSharing()
        assertFalse(meta.file.exists())
    }

    @Test
    fun fileDownload_streamsStagedUriFromCacheDirAndClearsOnStop() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val payload = "Outgoing DockLink bytes 12345".toByteArray(Charsets.UTF_8)
        val uri = android.net.Uri.parse("content://test.docklink/shared.txt")
        org.robolectric.Shadows.shadowOf(context.contentResolver).registerInputStream(uri, payload.inputStream())

        val staged = coordinator.stageOutgoingUri(context.contentResolver, uri, coordinator.currentEpoch()).getOrThrow()
        assertTrue(staged.file.exists())
        assertEquals("download.bin", staged.name)

        val resp = request("GET", "/api/files/download", token = testPin)
        assertEquals(200, resp.code)
        assertArrayEquals(payload, resp.body)

        server.stop()
        assertFalse(staged.file.exists())
    }

    @Test
    fun previewFrame_requiresActiveEpochAndClearsOnTokenRotation() {
        assertEquals(404, request("GET", "/api/preview", token = testPin).code)

        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x01, 0x02, 0xFF.toByte(), 0xD9.toByte())
        coordinator.setPreviewEnabled(true)
        coordinator.updatePreviewFrame(fakeJpeg, coordinator.currentEpoch())

        val okPreview = request("GET", "/api/preview", token = testPin)
        assertEquals(200, okPreview.code)
        assertArrayEquals(fakeJpeg, okPreview.body)

        val newPin = "998877"
        server.updateAccessToken(newPin)
        assertFalse(coordinator.previewEnabled.value)
        assertEquals(404, request("GET", "/api/preview", token = newPin).code)
    }

    private data class HttpResp(val code: Int, val body: ByteArray)

    private fun request(
        method: String,
        path: String,
        token: String? = null,
        body: ByteArray? = null,
        headers: Map<String, String> = emptyMap()
    ): HttpResp {
        val conn = (URL("http://127.0.0.1:$boundPort$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4_000
            readTimeout = 4_000
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                setFixedLengthStreamingMode(body.size)
                outputStream.use { it.write(body) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
        conn.disconnect()
        return HttpResp(code, bytes)
    }
}
