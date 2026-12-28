package com.example.core.moonlight

import com.example.core.hid.DsuMotionSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class EnetUdpState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val endpoint: String = "",
    val packetsSent: Long = 0L,
    val acksReceived: Long = 0L,
    val packetsFailed: Long = 0L,
    val rttMs: Float = 0f,
    val statusDetail: String = "Idle",
    val lastError: String? = null
) {
    val packetsAcknowledged: Long
        get() = acksReceived
}

/**
 * Pure-Kotlin ENet-framed reliable/sequenced UDP control & motion client.
 *
 * Uses standard ENet protocol header/command framing (`CONNECT`, `PING`, `SEND_UNSEQUENCED`,
 * `SEND_RELIABLE`, `DISCONNECT`) over a single UDP socket (default Moonlight/Sunshine control port
 * `47999`). Carries controller spoof type and optional 6-axis IMU samples sourced directly from
 * [com.example.core.hid.DsuMotionServer] so UDP gyro (port 26760) and ENet control share one
 * calibrated sensor feed with zero duplicate sensor listeners.
 */
class EnetUdpInputClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(EnetUdpState())
    val state: StateFlow<EnetUdpState> = _state.asStateFlow()

    @Volatile private var socket: DatagramSocket? = null
    @Volatile private var remoteAddress: InetSocketAddress? = null
    private var receiveJob: Job? = null
    private var keepAliveJob: Job? = null

    private val reliableSeq = AtomicInteger(0)
    private val unseqGroup = AtomicInteger(0)
    private val sentCount = AtomicLong(0L)
    private val ackCount = AtomicLong(0L)
    private val failedCount = AtomicLong(0L)
    private var handshakeTimeoutJob: Job? = null
    private val connectGen = AtomicInteger(0)
    private val pendingPingSeq = AtomicInteger(-1)
    private val pendingPingSentNs = AtomicLong(0L)
    private val connectId: Int = SecureRandom().nextInt().let { if (it == 0) 0x454E4554 else it }
    @Volatile private var peerId: Short = UNASSIGNED_PEER_ID
    @Volatile private var lastConnectSentNs: Long = 0L

    fun connect(
        host: String,
        port: Int = DEFAULT_CONTROL_PORT,
        connectData: Int = 0,
        pingPayloadHex: String? = null
    ) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            _state.update { it.copy(lastError = "Set a host IP before starting ENet UDP") }
            return
        }
        disconnect()
        val gen = connectGen.incrementAndGet()
        val safePort = port.coerceIn(1, 65535)
        _state.value = EnetUdpState(
            isConnecting = true,
            isConnected = false,
            endpoint = "$cleanHost:$safePort",
            statusDetail = "Opening ENet UDP $cleanHost:$safePort…"
        )
        scope.launch {
            var createdSocket: DatagramSocket? = null
            runCatching {
                val target = InetSocketAddress(cleanHost, safePort)
                val sock = DatagramSocket().apply {
                    reuseAddress = true
                    soTimeout = 500
                    trafficClass = 0x10 // IPTOS_LOWDELAY
                }
                createdSocket = sock
                if (gen != connectGen.get()) {
                    runCatching { sock.close() }
                    return@launch
                }
                socket = sock
                remoteAddress = target
                peerId = UNASSIGNED_PEER_ID
                reliableSeq.set(0)
                unseqGroup.set(0)
                sentCount.set(0L)
                ackCount.set(0L)
                failedCount.set(0L)
                pendingPingSeq.set(-1)
                pendingPingSentNs.set(0L)
                lastConnectSentNs = System.nanoTime()

                receiveJob = scope.launch { runReceiveLoop(sock, cleanHost, safePort) }
                sendSunshinePingIfPresent(sock, target, pingPayloadHex, seq = 0)
                sendConnectPacket(sock, target, connectData)
                _state.update {
                    it.copy(
                        isConnecting = true,
                        isConnected = false,
                        packetsSent = sentCount.get(),
                        acksReceived = ackCount.get(),
                        packetsFailed = failedCount.get(),
                        statusDetail = "ENet handshake sent · awaiting peer ACK ($cleanHost:$safePort)",
                        lastError = null
                    )
                }
                keepAliveJob = scope.launch { runKeepAliveLoop(sock, target) }
                handshakeTimeoutJob = scope.launch {
                    repeat(3) { attempt ->
                        delay(1_200L)
                        val cur = _state.value
                        if (gen != connectGen.get() || !cur.isConnecting || cur.isConnected || sock.isClosed) return@launch
                        runCatching {
                            sendSunshinePingIfPresent(sock, target, pingPayloadHex, seq = attempt + 1)
                            lastConnectSentNs = System.nanoTime()
                            sendConnectPacket(sock, target, connectData)
                        }
                    }
                    val remainingWait = (HANDSHAKE_TIMEOUT_MS - 3_600L).coerceAtLeast(0L)
                    if (remainingWait > 0L) delay(remainingWait)
                    val cur = _state.value
                    if (gen == connectGen.get() && cur.isConnecting && !cur.isConnected) {
                        val failed = failedCount.incrementAndGet()
                        disconnectSocketOnly(sock)
                        _state.update {
                            it.copy(
                                isConnecting = false,
                                isConnected = false,
                                packetsFailed = failed,
                                statusDetail = "ENet handshake timed out",
                                lastError = "No ENet peer acknowledgment from $cleanHost:$safePort"
                            )
                        }
                    }
                }
            }.onFailure { err ->
                runCatching { createdSocket?.close() }
                if (gen != connectGen.get()) return@launch
                val failed = failedCount.incrementAndGet()
                disconnect()
                _state.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        packetsFailed = failed,
                        statusDetail = "ENet UDP unavailable",
                        lastError = err.message ?: "Failed to open UDP socket"
                    )
                }
            }
        }
    }

    fun sendControllerInput(
        spoof: MoonlightControllerSpoof,
        snapshot: DsuMotionSnapshot,
        includeGyro: Boolean
    ): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val payload = ByteBuffer.allocate(if (includeGyro) 42 else 18)
                .order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_CONTROLLER)
            payload.put(spoof.ordinal.toByte())
            payload.putShort(snapshot.buttonsMask.toShort())
            payload.put(snapshot.hat.toByte())
            payload.put(snapshot.leftX.coerceIn(-127, 127).toByte())
            payload.put(snapshot.leftY.coerceIn(-127, 127).toByte())
            payload.put(snapshot.rightX.coerceIn(-127, 127).toByte())
            payload.put(snapshot.rightY.coerceIn(-127, 127).toByte())
            payload.put(snapshot.leftTrigger.coerceIn(0, 255).toByte())
            payload.put(snapshot.rightTrigger.coerceIn(0, 255).toByte())
            payload.put(if (includeGyro) 1 else 0)
            val seqGroup = seqVal(unseqGroup.incrementAndGet())
            payload.putShort(seqGroup.toShort())
            payload.putInt((snapshot.timestampUs and 0xFFFFFFFFL).toInt())
            if (includeGyro) {
                payload.putFloat(snapshot.accelX)
                payload.putFloat(snapshot.accelY)
                payload.putFloat(snapshot.accelZ)
                payload.putFloat(snapshot.gyroPitch)
                payload.putFloat(snapshot.gyroYaw)
                payload.putFloat(snapshot.gyroRoll)
            }
            val packet = buildEnetCommandPacket(
                command = CMD_SEND_UNSEQUENCED,
                channelId = CHANNEL_INPUT,
                reliableSequence = reliableSeq.get(),
                payload = payload.array(),
                unsequencedGroup = seqGroup
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            val sent = sentCount.incrementAndGet()
            if (sent == 1L || sent % 20L == 0L) {
                _state.update { it.copy(packetsSent = sent) }
            }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendPadFrame(
        spoof: MoonlightControllerSpoof,
        pad: com.example.core.hid.PadFrame
    ): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val lx8 = ((pad.lx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
            val ly8 = ((pad.ly.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
            val rx8 = ((pad.rx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
            val ry8 = ((pad.ry.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
            val lt8 = ((pad.lt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
            val rt8 = ((pad.rt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
            val payload = ByteBuffer.allocate(18).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_CONTROLLER)
            payload.put(spoof.ordinal.toByte())
            payload.putShort((pad.buttons and 0xFFFF).toShort())
            payload.put((pad.hat and 0x0F).toByte())
            payload.put(lx8.toByte())
            payload.put(ly8.toByte())
            payload.put(rx8.toByte())
            payload.put(ry8.toByte())
            payload.put(lt8.toByte())
            payload.put(rt8.toByte())
            payload.put(0) // no gyro in atomic pad frame
            val seqGroup = seqVal(unseqGroup.incrementAndGet())
            payload.putShort(seqGroup.toShort())
            payload.putInt(((System.nanoTime() / 1_000L) and 0xFFFFFFFFL).toInt())
            val packet = buildEnetCommandPacket(
                command = CMD_SEND_UNSEQUENCED,
                channelId = CHANNEL_INPUT,
                reliableSequence = reliableSeq.get(),
                payload = payload.array(),
                unsequencedGroup = seqGroup
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            val sent = sentCount.incrementAndGet()
            if (sent == 1L || sent % 20L == 0L) {
                _state.update { it.copy(packetsSent = sent) }
            }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryKeyEvent(keyCode: Int, pressed: Boolean, modifiers: Int = 0): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val payload = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_KEY)
            payload.put(if (pressed) 1 else 0)
            payload.putInt(keyCode)
            payload.putInt(modifiers)
            val packet = buildEnetCommandPacket(
                command = (CMD_SEND_RELIABLE or CMD_FLAG_ACKNOWLEDGE),
                channelId = CHANNEL_CONTROL,
                reliableSequence = reliableSeq.incrementAndGet(),
                payload = payload.array()
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryMouseAbs(action: Int, normX: Float, normY: Float): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val qx = (normX.coerceIn(0f, 1f) * 65535f).toInt().coerceIn(0, 65535)
            val qy = (normY.coerceIn(0f, 1f) * 65535f).toInt().coerceIn(0, 65535)
            val seqGroup = seqVal(unseqGroup.incrementAndGet())
            val payload = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_MOUSE)
            payload.put((action and 0xFF).toByte())
            payload.putShort(qx.toShort())
            payload.putShort(qy.toShort())
            payload.putShort(seqGroup.toShort())
            val packet = buildEnetCommandPacket(
                command = CMD_SEND_UNSEQUENCED,
                channelId = CHANNEL_INPUT,
                reliableSequence = reliableSeq.get(),
                payload = payload.array(),
                unsequencedGroup = seqGroup
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            val sent = sentCount.incrementAndGet()
            if (sent == 1L || sent % 20L == 0L) {
                _state.update { it.copy(packetsSent = sent) }
            }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryMouseRelative(dx: Int, dy: Int, wheel: Int = 0): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        if (dx == 0 && dy == 0 && wheel == 0) return false
        return runCatching {
            val seqGroup = seqVal(unseqGroup.incrementAndGet())
            val payload = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_MOUSE_REL)
            payload.put(wheel.coerceIn(-12, 12).toByte())
            payload.putShort(dx.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            payload.putShort(dy.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            payload.putShort(seqGroup.toShort())
            val packet = buildEnetCommandPacket(
                command = CMD_SEND_UNSEQUENCED,
                channelId = CHANNEL_INPUT,
                reliableSequence = reliableSeq.get(),
                payload = payload.array(),
                unsequencedGroup = seqGroup
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            val sent = sentCount.incrementAndGet()
            if (sent == 1L || sent % 20L == 0L) {
                _state.update { it.copy(packetsSent = sent) }
            }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryMouseButton(buttonBit: Int, pressed: Boolean): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_BUTTON)
            payload.put((buttonBit and 0xFF).toByte())
            payload.put(if (pressed) 1 else 0)
            payload.put(0)
            val packet = buildEnetCommandPacket(
                command = (CMD_SEND_RELIABLE or CMD_FLAG_ACKNOWLEDGE),
                channelId = CHANNEL_CONTROL,
                reliableSequence = reliableSeq.incrementAndGet(),
                payload = payload.array()
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryMouseWheel(delta: Int): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val payload = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_WHEEL)
            payload.put(delta.coerceIn(-12, 12).toByte())
            payload.putShort(0)
            val packet = buildEnetCommandPacket(
                command = (CMD_SEND_RELIABLE or CMD_FLAG_ACKNOWLEDGE),
                channelId = CHANNEL_CONTROL,
                reliableSequence = reliableSeq.incrementAndGet(),
                payload = payload.array()
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendBinaryText(text: String): Boolean {
        if (text.isEmpty()) return false
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val bytes = text.take(160).toByteArray(Charsets.UTF_8)
            val payload = ByteBuffer.allocate(3 + bytes.size).order(ByteOrder.LITTLE_ENDIAN)
            payload.put(INPUT_MAGIC_TEXT)
            payload.putShort(bytes.size.toShort())
            payload.put(bytes)
            val packet = buildEnetCommandPacket(
                command = (CMD_SEND_RELIABLE or CMD_FLAG_ACKNOWLEDGE),
                channelId = CHANNEL_CONTROL,
                reliableSequence = reliableSeq.incrementAndGet(),
                payload = payload.array()
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    fun sendReliableAction(summary: String): Boolean {
        val sock = socket
        val target = remoteAddress
        if (!_state.value.isConnected || sock == null || target == null || sock.isClosed) {
            recordSendFailure("ENet not connected")
            return false
        }
        return runCatching {
            val bytes = summary.take(160).toByteArray(Charsets.UTF_8)
            val packet = buildEnetCommandPacket(
                command = (CMD_SEND_RELIABLE or CMD_FLAG_ACKNOWLEDGE),
                channelId = CHANNEL_CONTROL,
                reliableSequence = reliableSeq.incrementAndGet(),
                payload = byteArrayOf(INPUT_MAGIC_EVENT) + bytes
            )
            sock.send(DatagramPacket(packet, packet.size, target))
            _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            true
        }.getOrElse { err ->
            recordSendFailure(err.message)
            false
        }
    }

    private fun recordSendFailure(reason: String?) {
        val failed = failedCount.incrementAndGet()
        _state.update {
            it.copy(
                packetsFailed = failed,
                lastError = reason ?: it.lastError
            )
        }
    }

    private fun disconnectSocketOnly(sock: DatagramSocket) {
        runCatching { sock.close() }
        if (socket === sock) {
            socket = null
            remoteAddress = null
            peerId = UNASSIGNED_PEER_ID
        }
        receiveJob?.cancel()
        receiveJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
        handshakeTimeoutJob?.cancel()
        handshakeTimeoutJob = null
    }

    fun disconnect() {
        connectGen.incrementAndGet()
        pendingPingSeq.set(-1)
        pendingPingSentNs.set(0L)
        lastConnectSentNs = 0L
        handshakeTimeoutJob?.cancel()
        handshakeTimeoutJob = null
        receiveJob?.cancel()
        receiveJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
        val sock = socket
        val target = remoteAddress
        if (sock != null && target != null && !sock.isClosed && _state.value.isConnected) {
            runCatching {
                val disc = buildEnetCommandPacket(
                    command = CMD_DISCONNECT,
                    channelId = 0xFF,
                    reliableSequence = reliableSeq.incrementAndGet(),
                    payload = byteArrayOf(0, 0, 0, 0)
                )
                sock.send(DatagramPacket(disc, disc.size, target))
                sentCount.incrementAndGet()
            }
        }
        runCatching { sock?.close() }
        socket = null
        remoteAddress = null
        peerId = UNASSIGNED_PEER_ID
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                packetsSent = sentCount.get(),
                acksReceived = ackCount.get(),
                packetsFailed = failedCount.get(),
                statusDetail = "Idle"
            )
        }
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    private fun sendSunshinePingIfPresent(
        sock: DatagramSocket,
        target: InetSocketAddress,
        pingPayloadHex: String?,
        seq: Int
    ) {
        val hex = pingPayloadHex?.trim()?.filter { it.isLetterOrDigit() }.orEmpty()
        if (hex.length != 32) return
        val payloadBytes = ByteArray(16) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        val packet = ByteBuffer.allocate(20).apply {
            put(payloadBytes)
            order(ByteOrder.BIG_ENDIAN)
            putInt(seq)
        }.array()
        runCatching { sock.send(DatagramPacket(packet, packet.size, target)) }
    }

    private fun sendConnectPacket(sock: DatagramSocket, target: InetSocketAddress, connectData: Int = 0) {
        val connectPayload = ByteBuffer.allocate(44).order(ByteOrder.BIG_ENDIAN).apply {
            putShort(0) // outgoingPeerID
            put(0) // incomingSessionID
            put(0) // outgoingSessionID
            putInt(1400) // mtu
            putInt(65536) // windowSize
            putInt(2) // channelCount (control + input)
            putInt(0) // incomingBandwidth
            putInt(0) // outgoingBandwidth
            putInt(5000) // packetThrottleInterval
            putInt(2) // packetThrottleAcceleration
            putInt(2) // packetThrottleDeceleration
            putInt(connectId)
            putInt(connectData) // X-SS-Connect-Data for Sunshine control_server_t session match
        }.array()
        val pkt = buildEnetCommandPacket(
            command = (CMD_CONNECT or CMD_FLAG_ACKNOWLEDGE),
            channelId = 0xFF,
            reliableSequence = reliableSeq.incrementAndGet(),
            payload = connectPayload
        )
        sock.send(DatagramPacket(pkt, pkt.size, target))
        sentCount.incrementAndGet()
    }

    private suspend fun runKeepAliveLoop(sock: DatagramSocket, target: InetSocketAddress) {
        while (scope.isActive && !sock.isClosed) {
            delay(KEEP_ALIVE_MS)
            runCatching {
                val pingSeq = reliableSeq.incrementAndGet()
                pendingPingSeq.set(pingSeq and 0xFFFF)
                pendingPingSentNs.set(System.nanoTime())
                val ping = buildEnetCommandPacket(
                    command = (CMD_PING or CMD_FLAG_ACKNOWLEDGE),
                    channelId = 0xFF,
                    reliableSequence = pingSeq,
                    payload = ByteArray(0)
                )
                sock.send(DatagramPacket(ping, ping.size, target))
                _state.update { it.copy(packetsSent = sentCount.incrementAndGet()) }
            }.onFailure { err ->
                recordSendFailure(err.message)
            }
        }
    }

    private suspend fun runReceiveLoop(sock: DatagramSocket, cleanHost: String, safePort: Int) {
        val buf = ByteArray(512)
        while (scope.isActive && !sock.isClosed) {
            val pkt = DatagramPacket(buf, buf.size)
            try {
                sock.receive(pkt)
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: Exception) {
                break
            }
            if (pkt.length < 4) continue
            val bb = ByteBuffer.wrap(buf, 0, pkt.length).order(ByteOrder.BIG_ENDIAN)
            val rawHeader = bb.getShort(0).toInt() and 0xFFFF
            val hasSentTime = (rawHeader and HEADER_FLAG_SENT_TIME) != 0
            val offset = if (hasSentTime) 4 else 2
            if (pkt.length < offset + 4) continue
            val rawCmd = buf[offset].toInt() and 0xFF
            val cmd = rawCmd and 0x0F
            val recvRelSeq = bb.getShort(offset + 2)
            if (cmd == CMD_VERIFY_CONNECT && pkt.length >= offset + 6) {
                peerId = bb.getShort(offset + 4)
            }
            if ((rawCmd and CMD_FLAG_ACKNOWLEDGE) != 0 && cmd != CMD_ACKNOWLEDGE) {
                val peerSentTime = if (hasSentTime) bb.getShort(2) else 0.toShort()
                val ackPayload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
                    .putShort(recvRelSeq)
                    .putShort(peerSentTime)
                    .array()
                val ackPkt = buildEnetCommandPacket(
                    command = CMD_ACKNOWLEDGE,
                    channelId = buf[offset + 1].toInt() and 0xFF,
                    reliableSequence = reliableSeq.get(),
                    payload = ackPayload
                )
                runCatching { sock.send(DatagramPacket(ackPkt, ackPkt.size, pkt.address, pkt.port)) }
            }
            if (cmd == CMD_ACKNOWLEDGE || cmd == CMD_VERIFY_CONNECT) {
                handshakeTimeoutJob?.cancel()
                handshakeTimeoutJob = null
                val acks = ackCount.incrementAndGet()
                val rtt = when {
                    cmd == CMD_VERIFY_CONNECT && lastConnectSentNs > 0L -> {
                        val elapsed = ((System.nanoTime() - lastConnectSentNs) / 1_000_000f).coerceIn(0.2f, 999f)
                        lastConnectSentNs = 0L
                        elapsed
                    }
                    cmd == CMD_ACKNOWLEDGE && pkt.length >= offset + 6 -> {
                        val ackedSeq = bb.getShort(offset + 4).toInt() and 0xFFFF
                        if (ackedSeq == pendingPingSeq.get()) {
                            val sentNs = pendingPingSentNs.getAndSet(0L)
                            pendingPingSeq.compareAndSet(ackedSeq, -1)
                            if (sentNs > 0L) ((System.nanoTime() - sentNs) / 1_000_000f).coerceIn(0.2f, 999f)
                            else _state.value.rttMs
                        } else {
                            _state.value.rttMs
                        }
                    }
                    else -> _state.value.rttMs
                }
                _state.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = true,
                        packetsSent = sentCount.get(),
                        acksReceived = acks,
                        packetsFailed = failedCount.get(),
                        rttMs = rtt,
                        statusDetail = if (rtt > 0f) {
                            "ENet ACK • $cleanHost:$safePort · ${"%.1f".format(rtt)}ms"
                        } else {
                            "ENet UDP active • $cleanHost:$safePort"
                        },
                        lastError = null
                    )
                }
            } else if (cmd == CMD_DISCONNECT) {
                _state.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        statusDetail = "ENet peer disconnected"
                    )
                }
                break
            }
        }
    }

    private fun seqVal(value: Int): Int = value and 0xFFFF

    private fun buildEnetCommandPacket(
        command: Int,
        channelId: Int,
        reliableSequence: Int,
        payload: ByteArray,
        unsequencedGroup: Int = 0
    ): ByteArray {
        val baseCmd = command and 0x0F
        val extraHeaderBytes = when (baseCmd) {
            CMD_SEND_RELIABLE -> 2 // dataLength
            CMD_SEND_UNSEQUENCED -> 4 // unsequencedGroup + dataLength
            else -> 0 // CONNECT, VERIFY_CONNECT, ACKNOWLEDGE, PING, DISCONNECT carry no dataLength header
        }
        val sentTime = ((System.nanoTime() / 1_000_000L) and 0xFFFFL).toShort()
        val header = ((peerId.toInt() and 0x0FFF) or HEADER_FLAG_SENT_TIME).toShort()
        val out = ByteBuffer.allocate(4 + 4 + extraHeaderBytes + payload.size).order(ByteOrder.BIG_ENDIAN)
        out.putShort(header)
        out.putShort(sentTime)
        out.put(command.toByte())
        out.put(channelId.toByte())
        out.putShort(reliableSequence.toShort())
        when (baseCmd) {
            CMD_SEND_RELIABLE -> out.putShort(payload.size.toShort())
            CMD_SEND_UNSEQUENCED -> {
                out.putShort(unsequencedGroup.toShort())
                out.putShort(payload.size.toShort())
            }
        }
        out.put(payload)
        return out.array()
    }

    companion object {
        const val DEFAULT_CONTROL_PORT = 47999
        private const val HANDSHAKE_TIMEOUT_MS = 4_800L
        private const val KEEP_ALIVE_MS = 1_500L
        private const val UNASSIGNED_PEER_ID: Short = 0x0FFF
        private const val HEADER_FLAG_SENT_TIME = 0x8000
        private const val CMD_FLAG_ACKNOWLEDGE = 0x80
        private const val CMD_ACKNOWLEDGE = 1
        private const val CMD_CONNECT = 2
        private const val CMD_VERIFY_CONNECT = 3
        private const val CMD_DISCONNECT = 4
        private const val CMD_PING = 5
        private const val CMD_SEND_RELIABLE = 6
        private const val CMD_SEND_UNSEQUENCED = 8
        private const val CHANNEL_CONTROL = 0
        private const val CHANNEL_INPUT = 1
        private const val INPUT_MAGIC_BUTTON: Byte = 0x42 // 'B'
        private const val INPUT_MAGIC_CONTROLLER: Byte = 0x44 // 'D'
        private const val INPUT_MAGIC_EVENT: Byte = 0x45 // 'E'
        private const val INPUT_MAGIC_KEY: Byte = 0x4B // 'K'
        private const val INPUT_MAGIC_MOUSE: Byte = 0x4D // 'M'
        private const val INPUT_MAGIC_MOUSE_REL: Byte = 0x52 // 'R'
        private const val INPUT_MAGIC_TEXT: Byte = 0x54 // 'T'
        private const val INPUT_MAGIC_WHEEL: Byte = 0x57 // 'W'
    }
}
