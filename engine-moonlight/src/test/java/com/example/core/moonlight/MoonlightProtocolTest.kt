package com.example.core.moonlight

import com.example.core.model.VideoCodecType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

class MoonlightProtocolTest {

    @Test
    fun enetUdpInputClient_sendsSunshinePingAndConnectDataAndAcceptsVerifyConnect() {
        val serverSock = DatagramSocket(0).apply { soTimeout = 4_000 }
        val serverPort = serverSock.localPort
        val receivedPingHex = AtomicReference<String?>(null)
        val receivedConnectData = AtomicInteger(0)
        val verifiedLatch = CountDownLatch(1)

        val expectedPing = "0123456789abcdef0123456789abcdef"
        val expectedConnectData = 0x1A2B3C4D

        val serverThread = thread(isDaemon = true) {
            val buf = ByteArray(512)
            repeat(4) {
                val pkt = DatagramPacket(buf, buf.size)
                runCatching { serverSock.receive(pkt) }.onFailure { return@thread }
                if (pkt.length == 20) {
                    val hex = buf.copyOfRange(0, 16).joinToString("") { "%02x".format(it) }
                    receivedPingHex.set(hex)
                } else if (pkt.length == 52) {
                    val cmd = buf[4].toInt() and 0x0F
                    if (cmd == 2) { // CMD_CONNECT
                        val bb = ByteBuffer.wrap(buf, 0, pkt.length).order(ByteOrder.BIG_ENDIAN)
                        // ENet header (4) + command header (4) + connect payload fields (40) -> connectData at offset 48
                        val cd = bb.getInt(48)
                        receivedConnectData.set(cd)
                        val verify = ByteBuffer.allocate(52).order(ByteOrder.BIG_ENDIAN).apply {
                            putShort(0x8000.toShort())
                            putShort(10)
                            put((0x80 or 3).toByte()) // CMD_VERIFY_CONNECT | CMD_FLAG_ACKNOWLEDGE
                            put(0xFF.toByte())
                            putShort(1)
                            putShort(1) // assigned peerID
                            putInt(1400)
                        }.array()
                        serverSock.send(DatagramPacket(verify, verify.size, pkt.address, pkt.port))
                        verifiedLatch.countDown()
                        return@thread
                    }
                }
            }
        }

        val client = EnetUdpInputClient()
        try {
            client.connect(
                host = "127.0.0.1",
                port = serverPort,
                connectData = expectedConnectData,
                pingPayloadHex = expectedPing
            )
            assertTrue("ENet VERIFY_CONNECT not processed", verifiedLatch.await(4, TimeUnit.SECONDS))
            Thread.sleep(200)
            assertEquals(expectedPing, receivedPingHex.get())
            assertEquals(expectedConnectData, receivedConnectData.get())
            assertTrue(client.state.value.isConnected)
        } finally {
            client.release()
            runCatching { serverSock.close() }
            serverThread.join(1_000)
        }
    }

    @Test
    fun enetUdpInputClient_sendsBinaryRelativeMousePacketAndIgnoresEmptyText() {
        val serverSock = DatagramSocket(0).apply { soTimeout = 4_000 }
        val serverPort = serverSock.localPort
        val verifiedLatch = CountDownLatch(1)
        val mousePacketLatch = CountDownLatch(1)
        val receivedMousePayload = AtomicReference<ByteArray?>(null)
        val receivedCmd = AtomicInteger(0)
        val receivedChannel = AtomicInteger(0)

        val serverThread = thread(isDaemon = true) {
            val buf = ByteArray(512)
            repeat(12) {
                val pkt = DatagramPacket(buf, buf.size)
                runCatching { serverSock.receive(pkt) }.onFailure { return@thread }
                if (pkt.length < 8) return@repeat
                val cmd = buf[4].toInt() and 0x0F
                val channel = buf[5].toInt() and 0xFF
                if (cmd == 2) { // CMD_CONNECT
                    val verify = ByteBuffer.allocate(52).order(ByteOrder.BIG_ENDIAN).apply {
                        putShort(0x8000.toShort())
                        putShort(10)
                        put((0x80 or 3).toByte()) // CMD_VERIFY_CONNECT | CMD_FLAG_ACKNOWLEDGE
                        put(0xFF.toByte())
                        putShort(1)
                        putShort(7) // assigned peerID
                        putInt(1400)
                    }.array()
                    serverSock.send(DatagramPacket(verify, verify.size, pkt.address, pkt.port))
                    verifiedLatch.countDown()
                } else if (cmd == 8 && pkt.length >= 20) { // CMD_SEND_UNSEQUENCED (4 hdr + 4 cmd + 4 unseq/len + 8 payload)
                    receivedCmd.set(cmd)
                    receivedChannel.set(channel)
                    receivedMousePayload.set(buf.copyOfRange(12, 20))
                    mousePacketLatch.countDown()
                    return@thread
                }
            }
        }

        val client = EnetUdpInputClient()
        try {
            client.connect(host = "127.0.0.1", port = serverPort)
            assertTrue("ENet handshake did not complete", verifiedLatch.await(4, TimeUnit.SECONDS))
            val deadline = System.currentTimeMillis() + 2_000
            while (!client.state.value.isConnected && System.currentTimeMillis() < deadline) {
                Thread.sleep(25)
            }
            assertTrue("Client did not transition to connected", client.state.value.isConnected)

            val failedBefore = client.state.value.packetsFailed
            assertTrue(!client.sendBinaryText(""))
            assertEquals(failedBefore, client.state.value.packetsFailed)

            assertTrue(client.sendBinaryMouseRelative(dx = 15, dy = -20, wheel = 2))
            assertTrue("Relative mouse datagram not received", mousePacketLatch.await(3, TimeUnit.SECONDS))
            assertEquals(8, receivedCmd.get())
            assertEquals(1, receivedChannel.get())
            val payload = ByteBuffer.wrap(receivedMousePayload.get()!!).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x52.toByte(), payload.get(0)) // 'R'
            assertEquals(2.toByte(), payload.get(1)) // wheel
            assertEquals(15.toShort(), payload.getShort(2)) // dx
            assertEquals((-20).toShort(), payload.getShort(4)) // dy
        } finally {
            client.release()
            runCatching { serverSock.close() }
            serverThread.join(1_000)
        }
    }

    @Test
    fun moonlightMediaReceiver_performsRtspControlSetupAndUdpPingBurst() {
        val rtspServer = ServerSocket(0).apply { soTimeout = 5_000 }
        val videoUdpServer = DatagramSocket(0).apply { soTimeout = 5_000 }
        val rtspPort = rtspServer.localPort
        val videoServerPort = videoUdpServer.localPort
        val customCtrlPort = 48123
        val seenMethods = mutableListOf<String>()
        val videoPingReceived = CountDownLatch(1)
        val controlNegotiatedLatch = CountDownLatch(1)
        val negotiatedTriple = AtomicReference<Triple<Int, Int, String?>?>(null)

        val rtspThread = thread(isDaemon = true) {
            rtspServer.accept().use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
                while (true) {
                    val reqLine = reader.readLine() ?: break
                    if (reqLine.isBlank()) continue
                    val parts = reqLine.split(" ")
                    val method = parts[0]
                    val target = parts.getOrNull(1).orEmpty()
                    seenMethods.add("$method $target")
                    var cseq = "1"
                    var contentLen = 0
                    while (true) {
                        val hdr = reader.readLine() ?: break
                        if (hdr.isEmpty()) break
                        if (hdr.startsWith("CSeq:", ignoreCase = true)) {
                            cseq = hdr.substringAfter(':').trim()
                        } else if (hdr.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLen = hdr.substringAfter(':').trim().toIntOrNull() ?: 0
                        }
                    }
                    if (contentLen > 0) {
                        val body = CharArray(contentLen)
                        var read = 0
                        while (read < contentLen) {
                            val r = reader.read(body, read, contentLen - read)
                            if (r <= 0) break
                            read += r
                        }
                    }

                    val resp = buildString {
                        append("RTSP/1.0 200 OK\r\n")
                        append("CSeq: $cseq\r\n")
                        append("Session: DOCKTEST123;timeout=90\r\n")
                        if (method == "SETUP" && target.contains("video")) {
                            append("Transport: unicast;server_port=$videoServerPort\r\n")
                            append("X-SS-Ping-Payload: fedcba9876543210fedcba9876543210\r\n")
                        } else if (method == "SETUP" && target.contains("control")) {
                            append("Transport: unicast;server_port=$customCtrlPort\r\n")
                            append("X-SS-Connect-Data: 987654321\r\n")
                            append("X-SS-Ping-Payload: 11112222333344445555666677778888\r\n")
                        }
                        append("\r\n")
                    }
                    writer.write(resp)
                    writer.flush()
                    if (method == "PLAY") break
                }
            }
        }

        val udpThread = thread(isDaemon = true) {
            val pkt = DatagramPacket(ByteArray(64), 64)
            runCatching { videoUdpServer.receive(pkt) }.onSuccess {
                if (pkt.length == 20) videoPingReceived.countDown()
            }
        }

        val receiver = MoonlightMediaReceiver()
        try {
            receiver.start(
                host = "127.0.0.1",
                rtspPort = rtspPort,
                receiveAudio = false,
                onControlNegotiated = { ctrlPort, connectData, pingHex ->
                    negotiatedTriple.set(Triple(ctrlPort, connectData, pingHex))
                    controlNegotiatedLatch.countDown()
                }
            )
            assertTrue("RTSP control negotiation callback timed out", controlNegotiatedLatch.await(5, TimeUnit.SECONDS))
            assertTrue("Video UDP ping burst not received", videoPingReceived.await(3, TimeUnit.SECONDS))
            assertEquals(
                Triple(customCtrlPort, 987654321, "11112222333344445555666677778888"),
                negotiatedTriple.get()
            )
            assertTrue(seenMethods.any { it.startsWith("SETUP streamid=control/13/0") })
            assertTrue(seenMethods.any { it.startsWith("ANNOUNCE streamid=control/13/0") })
            assertTrue(seenMethods.any { it.startsWith("PLAY") })
        } finally {
            receiver.release()
            runCatching { rtspServer.close() }
            runCatching { videoUdpServer.close() }
            rtspThread.join(1_000)
            udpThread.join(1_000)
        }
    }

    @Test
    fun unescapeXmlAndLaunchPermissionFormatting_decodeApolloEntitiesCleanly() {
        val raw = "Permission denied: this device lacks the &quot;Launch applications&quot; permission &amp; &apos;Control&apos; &#34;ok&#x22;"
        val decoded = unescapeXml(raw)
        assertEquals(
            "Permission denied: this device lacks the \"Launch applications\" permission & 'Control' \"ok\"",
            decoded
        )

        val formatted = formatLaunchFailureMessage(
            action = "launch",
            activeRoute = "LAN",
            rawDetail = "Permission denied: this device lacks the &quot;Launch applications&quot; permission",
            statusCode = 403
        )
        assertTrue(!formatted.contains("&quot;"))
        assertTrue(formatted.contains("\"Launch applications\""))
        assertTrue(formatted.contains("Clients/PIN"))
        assertTrue(isLaunchPermissionErrorMessage(formatted))
    }

    @Test
    fun moonlightMediaReceiver_announcesHevcBitstreamFormatAndStereoOpusInSdp() {
        val rtspServer = ServerSocket(0).apply { soTimeout = 5_000 }
        val rtspPort = rtspServer.localPort
        val announceBody = AtomicReference<String>("")
        val playLatch = CountDownLatch(1)

        val rtspThread = thread(isDaemon = true) {
            rtspServer.accept().use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream()))
                while (true) {
                    val reqLine = reader.readLine() ?: break
                    if (reqLine.isBlank()) continue
                    val method = reqLine.split(" ")[0]
                    var cseq = "1"
                    var contentLen = 0
                    while (true) {
                        val hdr = reader.readLine() ?: break
                        if (hdr.isEmpty()) break
                        if (hdr.startsWith("CSeq:", ignoreCase = true)) cseq = hdr.substringAfter(':').trim()
                        if (hdr.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLen = hdr.substringAfter(':').trim().toIntOrNull() ?: 0
                        }
                    }
                    if (contentLen > 0) {
                        val body = CharArray(contentLen)
                        var read = 0
                        while (read < contentLen) {
                            val r = reader.read(body, read, contentLen - read)
                            if (r <= 0) break
                            read += r
                        }
                        if (method == "ANNOUNCE") {
                            announceBody.set(String(body, 0, read))
                        }
                    }
                    writer.write("RTSP/1.0 200 OK\r\nCSeq: $cseq\r\nSession: HEVCTEST;timeout=90\r\n\r\n")
                    writer.flush()
                    if (method == "PLAY") {
                        playLatch.countDown()
                        break
                    }
                }
            }
        }

        val receiver = MoonlightMediaReceiver()
        try {
            receiver.start(
                host = "127.0.0.1",
                rtspPort = rtspPort,
                codec = VideoCodecType.HEVC,
                receiveAudio = true,
                rikeyHex = "00112233445566778899aabbccddeeff",
                rikeyId = 1234
            )
            assertTrue("RTSP PLAY did not finish", playLatch.await(5, TimeUnit.SECONDS))
            val sdp = announceBody.get()
            assertTrue(sdp.contains("a=x-nv-clientSupportHevc:1"))
            assertTrue(sdp.contains("a=x-nv-vqos[0].bitStreamFormat:1"))
            assertTrue(sdp.contains("a=x-nv-audio.surround.numChannels:2"))
        } finally {
            receiver.release()
            runCatching { rtspServer.close() }
            rtspThread.join(1_000)
        }
    }
}
