package com.example.core.hid

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.CRC32

data class DsuServerStatus(
    val isRunning: Boolean = false,
    val localIp: String = "",
    val port: Int = DsuMotionServer.DEFAULT_PORT,
    val connectedClients: Int = 0,
    val packetsSent: Long = 0L,
    val packetsAcknowledged: Long = 0L,
    val packetsFailed: Long = 0L,
    val hasGyroscope: Boolean = false,
    val hasAccelerometer: Boolean = false,
    val lastError: String? = null
)

data class DsuMotionSnapshot(
    val timestampUs: Long = 0L,
    val accelX: Float = 0f,
    val accelY: Float = -1f,
    val accelZ: Float = 0f,
    val gyroPitch: Float = 0f,
    val gyroYaw: Float = 0f,
    val gyroRoll: Float = 0f,
    val buttonsMask: Int = 0,
    val hat: Int = BluetoothHidController.GAMEPAD_HAT_CENTER,
    val leftX: Int = 0,
    val leftY: Int = 0,
    val rightX: Int = 0,
    val rightY: Int = 0,
    val leftTrigger: Int = 0,
    val rightTrigger: Int = 0
)

/**
 * Cemuhook / DSU Protocol (v1001) 6-Axis Motion + Gamepad UDP Server (default port 26760).
 *
 * Streams live 3-axis accelerometer (G) + 3-axis gyroscope (deg/sec) alongside full
 * gamepad state (digital buttons, 2 analog sticks, true 0..255 analog triggers) so
 * Cemu, Dolphin, Ryujinx, Yuzu, DS4Windows, reWASD, and Steam (via GyroDSU) receive
 * real DualSense / Switch Pro style 6-axis motion over Wi-Fi.
 */
class DsuMotionServer(private val context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val serverId: Int = SecureRandom().nextInt().let { if (it == 0) 0x444F434B else it }
    private val packetCounter = AtomicInteger(0)
    private val sentCount = AtomicLong(0L)
    private val ackCount = AtomicLong(0L)
    private val failedCount = AtomicLong(0L)

    // Client endpoint -> last subscription timestamp (ms)
    private val subscribers = ConcurrentHashMap<InetSocketAddress, Long>()

    @Volatile private var socket: DatagramSocket? = null
    private var receiveJob: Job? = null
    private var broadcastJob: Job? = null

    // Live controller state (updated from VirtualGamepadControllerState in BT or ADB mode)
    @Volatile private var buttonsMask: Int = 0
    @Volatile private var hat: Int = BluetoothHidController.GAMEPAD_HAT_CENTER
    @Volatile private var leftX: Int = 0
    @Volatile private var leftY: Int = 0
    @Volatile private var rightX: Int = 0
    @Volatile private var rightY: Int = 0
    @Volatile private var leftTrigger: Int = 0
    @Volatile private var rightTrigger: Int = 0

    // Live 6-axis IMU state in Cemuhook coordinates (accel in G, gyro in deg/sec)
    @Volatile private var accelX: Float = 0f
    @Volatile private var accelY: Float = -1f
    @Volatile private var accelZ: Float = 0f
    @Volatile private var gyroPitch: Float = 0f
    @Volatile private var gyroYaw: Float = 0f
    @Volatile private var gyroRoll: Float = 0f
    @Volatile private var motionTimestampUs: Long = 0L

    private val _status = MutableStateFlow(
        DsuServerStatus(
            localIp = resolveLocalIpv4(),
            hasGyroscope = gyroSensor != null,
            hasAccelerometer = accelSensor != null
        )
    )
    val status: StateFlow<DsuServerStatus> = _status.asStateFlow()

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val rot = currentDisplayRotation()
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            motionTimestampUs = event.timestamp / 1000L

            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    // Convert m/s^2 -> G and align axes with display orientation
                    val gx = x / GRAVITY_EARTH
                    val gy = y / GRAVITY_EARTH
                    val gz = z / GRAVITY_EARTH
                    when (rot) {
                        Surface.ROTATION_90 -> {
                            accelX = -gy
                            accelY = -gz
                            accelZ = gx
                        }
                        Surface.ROTATION_270 -> {
                            accelX = gy
                            accelY = -gz
                            accelZ = -gx
                        }
                        Surface.ROTATION_180 -> {
                            accelX = -gx
                            accelY = -gz
                            accelZ = -gy
                        }
                        else -> {
                            accelX = gx
                            accelY = -gz
                            accelZ = gy
                        }
                    }
                }
                Sensor.TYPE_GYROSCOPE -> {
                    // Convert rad/sec -> deg/sec and map to Cemuhook Pitch / Yaw / Roll
                    val dx = x * RAD_TO_DEG
                    val dy = y * RAD_TO_DEG
                    val dz = z * RAD_TO_DEG
                    when (rot) {
                        Surface.ROTATION_90 -> {
                            gyroPitch = -dy
                            gyroYaw = dz
                            gyroRoll = -dx
                        }
                        Surface.ROTATION_270 -> {
                            gyroPitch = dy
                            gyroYaw = dz
                            gyroRoll = dx
                        }
                        Surface.ROTATION_180 -> {
                            gyroPitch = -dx
                            gyroYaw = dz
                            gyroRoll = dy
                        }
                        else -> {
                            gyroPitch = dx
                            gyroYaw = dz
                            gyroRoll = -dy
                        }
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start(port: Int = DEFAULT_PORT): Result<Int> {
        if (_status.value.isRunning) return Result.success(_status.value.port)
        return runCatching {
            val sock = DatagramSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(port))
                soTimeout = 500
            }
            socket = sock
            subscribers.clear()
            packetCounter.set(0)
            sentCount.set(0L)
            ackCount.set(0L)
            failedCount.set(0L)
            motionTimestampUs = System.nanoTime() / 1000L

            registerSensors()

            val ip = resolveLocalIpv4()
            _status.value = DsuServerStatus(
                isRunning = true,
                localIp = ip,
                port = sock.localPort,
                connectedClients = 0,
                packetsSent = 0L,
                packetsAcknowledged = 0L,
                packetsFailed = 0L,
                hasGyroscope = gyroSensor != null,
                hasAccelerometer = accelSensor != null,
                lastError = null
            )

            receiveJob = scope.launch { runReceiveLoop(sock) }
            broadcastJob = scope.launch { runBroadcastLoop(sock) }
            sock.localPort
        }.onFailure { err ->
            stop()
            _status.update {
                it.copy(
                    isRunning = false,
                    localIp = resolveLocalIpv4(),
                    lastError = err.message ?: "Could not bind UDP port $port"
                )
            }
        }
    }

    fun stop() {
        receiveJob?.cancel()
        receiveJob = null
        broadcastJob?.cancel()
        broadcastJob = null
        unregisterSensors()
        runCatching { socket?.close() }
        socket = null
        subscribers.clear()
        _status.update {
            it.copy(
                isRunning = false,
                localIp = resolveLocalIpv4(),
                connectedClients = 0
            )
        }
    }

    fun updateGamepadState(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int,
        rightTrigger: Int
    ) {
        this.buttonsMask = buttonsMask
        this.hat = hat
        this.leftX = leftX.coerceIn(-127, 127)
        this.leftY = leftY.coerceIn(-127, 127)
        this.rightX = rightX.coerceIn(-127, 127)
        this.rightY = rightY.coerceIn(-127, 127)
        this.leftTrigger = leftTrigger.coerceIn(0, 255)
        this.rightTrigger = rightTrigger.coerceIn(0, 255)
    }

    fun resetGamepadState() {
        updateGamepadState(0, BluetoothHidController.GAMEPAD_HAT_CENTER, 0, 0, 0, 0, 0, 0)
    }

    fun latestMotionSnapshot(): DsuMotionSnapshot = DsuMotionSnapshot(
        timestampUs = motionTimestampUs.takeIf { it > 0L } ?: (System.nanoTime() / 1000L),
        accelX = accelX,
        accelY = accelY,
        accelZ = accelZ,
        gyroPitch = gyroPitch,
        gyroYaw = gyroYaw,
        gyroRoll = gyroRoll,
        buttonsMask = buttonsMask,
        hat = hat,
        leftX = leftX,
        leftY = leftY,
        rightX = rightX,
        rightY = rightY,
        leftTrigger = leftTrigger,
        rightTrigger = rightTrigger
    )

    private fun registerSensors() {
        val mgr = sensorManager ?: return
        gyroSensor?.let { mgr.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME) }
        accelSensor?.let { mgr.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    private fun unregisterSensors() {
        runCatching { sensorManager?.unregisterListener(sensorListener) }
    }

    private suspend fun runReceiveLoop(sock: DatagramSocket) {
        val buf = ByteArray(128)
        while (scope.isActive && !sock.isClosed) {
            val packet = DatagramPacket(buf, buf.size)
            try {
                sock.receive(packet)
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: Exception) {
                break
            }
            if (packet.length < 20) continue
            if (buf[0] != 'D'.code.toByte() ||
                buf[1] != 'S'.code.toByte() ||
                buf[2] != 'U'.code.toByte() ||
                buf[3] != 'C'.code.toByte()
            ) {
                continue
            }
            val bb = ByteBuffer.wrap(buf, 0, packet.length).order(ByteOrder.LITTLE_ENDIAN)
            val msgType = bb.getInt(16)
            val clientAddr = InetSocketAddress(packet.address, packet.port)

            when (msgType) {
                MSG_TYPE_VERSION -> {
                    ackCount.incrementAndGet()
                    sendPacket(sock, clientAddr, buildVersionPacket())
                }
                MSG_TYPE_PORTS -> {
                    ackCount.incrementAndGet()
                    val count = if (packet.length >= 24) bb.getInt(20).coerceIn(1, 4) else 1
                    for (i in 0 until count) {
                        val slot = if (packet.length > 24 + i) (buf[24 + i].toInt() and 0xFF) else i
                        sendPacket(sock, clientAddr, buildPortInfoPacket(slot))
                    }
                }
                MSG_TYPE_DATA -> {
                    ackCount.incrementAndGet()
                    subscribers[clientAddr] = System.currentTimeMillis()
                    updateClientCount()
                    sendPacket(sock, clientAddr, buildPadDataPacket())
                }
            }
        }
    }

    private suspend fun runBroadcastLoop(sock: DatagramSocket) {
        var lastUiSyncMs = 0L
        while (scope.isActive && !sock.isClosed) {
            val now = System.currentTimeMillis()
            // Evict clients that haven't refreshed subscription within 5 seconds
            subscribers.entries.removeIf { now - it.value > CLIENT_TIMEOUT_MS }

            if (subscribers.isNotEmpty()) {
                val payload = buildPadDataPacket()
                subscribers.keys.forEach { target ->
                    sendPacket(sock, target, payload)
                }
            }

            if (now - lastUiSyncMs >= 400L) {
                lastUiSyncMs = now
                val currentIp = resolveLocalIpv4()
                _status.update {
                    it.copy(
                        localIp = currentIp,
                        connectedClients = subscribers.size,
                        packetsSent = sentCount.get(),
                        packetsAcknowledged = ackCount.get(),
                        packetsFailed = failedCount.get()
                    )
                }
            }
            delay(10L) // ~100Hz 6-axis motion stream
        }
    }

    private fun updateClientCount() {
        _status.update {
            it.copy(
                connectedClients = subscribers.size,
                packetsSent = sentCount.get(),
                packetsAcknowledged = ackCount.get(),
                packetsFailed = failedCount.get()
            )
        }
    }

    private fun sendPacket(sock: DatagramSocket, target: InetSocketAddress, data: ByteArray) {
        runCatching {
            sock.send(DatagramPacket(data, data.size, target))
        }.onSuccess {
            sentCount.incrementAndGet()
        }.onFailure { err ->
            failedCount.incrementAndGet()
            _status.update { it.copy(lastError = err.message ?: "DSU UDP send failed") }
        }
    }

    private fun buildVersionPacket(): ByteArray {
        val out = ByteArray(22)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        writeHeader(bb, payloadLength = 6)
        bb.putInt(16, MSG_TYPE_VERSION)
        bb.putShort(20, PROTOCOL_VERSION.toShort())
        finalizeCrc(out, bb)
        return out
    }

    private fun buildPortInfoPacket(slot: Int): ByteArray {
        val out = ByteArray(32)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        writeHeader(bb, payloadLength = 16)
        bb.putInt(16, MSG_TYPE_PORTS)
        bb.put(20, slot.toByte())
        if (slot == 0) {
            bb.put(21, 2) // State: Connected
            bb.put(22, 2) // Model: Full Gyro (DS4/DualSense)
            bb.put(23, 2) // Connection: Bluetooth
            for (i in VIRTUAL_MAC.indices) bb.put(24 + i, VIRTUAL_MAC[i])
            bb.put(30, 0x05) // Battery: Full
        }
        bb.put(31, 0)
        finalizeCrc(out, bb)
        return out
    }

    private fun buildPadDataPacket(): ByteArray {
        val out = ByteArray(100)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        writeHeader(bb, payloadLength = 84)
        bb.putInt(16, MSG_TYPE_DATA)

        // Slot 0 header (11 bytes)
        bb.put(20, 0) // Slot 0
        bb.put(21, 2) // Connected
        bb.put(22, 2) // Full Gyro
        bb.put(23, 2) // Bluetooth
        for (i in VIRTUAL_MAC.indices) bb.put(24 + i, VIRTUAL_MAC[i])
        bb.put(30, 0x05) // Battery: Full

        bb.put(31, 1) // Active/Connected flag
        bb.putInt(32, packetCounter.incrementAndGet())

        val mask = buttonsMask
        val h = hat
        val dUp = h == BluetoothHidController.GAMEPAD_HAT_UP ||
            h == BluetoothHidController.GAMEPAD_HAT_UP_LEFT ||
            h == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT
        val dDown = h == BluetoothHidController.GAMEPAD_HAT_DOWN ||
            h == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT ||
            h == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
        val dLeft = h == BluetoothHidController.GAMEPAD_HAT_LEFT ||
            h == BluetoothHidController.GAMEPAD_HAT_UP_LEFT ||
            h == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
        val dRight = h == BluetoothHidController.GAMEPAD_HAT_RIGHT ||
            h == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
            h == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT

        val btnA = (mask and BluetoothHidController.GAMEPAD_BTN_A) != 0
        val btnB = (mask and BluetoothHidController.GAMEPAD_BTN_B) != 0
        val btnX = (mask and BluetoothHidController.GAMEPAD_BTN_X) != 0
        val btnY = (mask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
        val btnL1 = (mask and BluetoothHidController.GAMEPAD_BTN_L1) != 0
        val btnR1 = (mask and BluetoothHidController.GAMEPAD_BTN_R1) != 0
        val btnL2 = (mask and BluetoothHidController.GAMEPAD_BTN_L2) != 0 || leftTrigger >= 12
        val btnR2 = (mask and BluetoothHidController.GAMEPAD_BTN_R2) != 0 || rightTrigger >= 12
        val btnL3 = (mask and BluetoothHidController.GAMEPAD_BTN_L3) != 0
        val btnR3 = (mask and BluetoothHidController.GAMEPAD_BTN_R3) != 0
        val btnSelect = (mask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0
        val btnStart = (mask and BluetoothHidController.GAMEPAD_BTN_START) != 0
        val btnHome = (mask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0

        var b1 = 0
        if (btnSelect) b1 = b1 or 0x01
        if (btnL3) b1 = b1 or 0x02
        if (btnR3) b1 = b1 or 0x04
        if (btnStart) b1 = b1 or 0x08
        if (dUp) b1 = b1 or 0x10
        if (dRight) b1 = b1 or 0x20
        if (dDown) b1 = b1 or 0x40
        if (dLeft) b1 = b1 or 0x80

        var b2 = 0
        if (btnL2) b2 = b2 or 0x01
        if (btnR2) b2 = b2 or 0x02
        if (btnL1) b2 = b2 or 0x04
        if (btnR1) b2 = b2 or 0x08
        if (btnY) b2 = b2 or 0x10 // Triangle / Y (North)
        if (btnB) b2 = b2 or 0x20 // Circle / B (East)
        if (btnA) b2 = b2 or 0x40 // Cross / A (South)
        if (btnX) b2 = b2 or 0x80 // Square / X (West)

        bb.put(36, b1.toByte())
        bb.put(37, b2.toByte())
        bb.put(38, if (btnHome) 1 else 0)
        bb.put(39, 0) // Touch button

        // Sticks: DSU uses unsigned 0..255 with 128 center, +X right, +Y UP (inverted from HID Y-down)
        bb.put(40, (leftX + 128).coerceIn(0, 255).toByte())
        bb.put(41, (128 - leftY).coerceIn(0, 255).toByte())
        bb.put(42, (rightX + 128).coerceIn(0, 255).toByte())
        bb.put(43, (128 - rightY).coerceIn(0, 255).toByte())

        // Analog button pressures (D-pad, face buttons, shoulders, triggers)
        bb.put(44, if (dLeft) 0xFF.toByte() else 0)
        bb.put(45, if (dDown) 0xFF.toByte() else 0)
        bb.put(46, if (dRight) 0xFF.toByte() else 0)
        bb.put(47, if (dUp) 0xFF.toByte() else 0)
        bb.put(48, if (btnX) 0xFF.toByte() else 0)
        bb.put(49, if (btnA) 0xFF.toByte() else 0)
        bb.put(50, if (btnB) 0xFF.toByte() else 0)
        bb.put(51, if (btnY) 0xFF.toByte() else 0)
        bb.put(52, if (btnR1) 0xFF.toByte() else 0)
        bb.put(53, if (btnL1) 0xFF.toByte() else 0)
        val analogR2 = if (rightTrigger > 0) rightTrigger else if (btnR2) 255 else 0
        val analogL2 = if (leftTrigger > 0) leftTrigger else if (btnL2) 255 else 0
        bb.put(54, analogR2.coerceIn(0, 255).toByte())
        bb.put(55, analogL2.coerceIn(0, 255).toByte())

        // Bytes 56..67 are Touch 1 & Touch 2 (zeroed)

        // Motion timestamp (microseconds) + 6-axis IMU floats
        val ts = motionTimestampUs.takeIf { it > 0L } ?: (System.nanoTime() / 1000L)
        bb.putLong(68, ts)
        bb.putFloat(76, accelX)
        bb.putFloat(80, accelY)
        bb.putFloat(84, accelZ)
        bb.putFloat(88, gyroPitch)
        bb.putFloat(92, gyroYaw)
        bb.putFloat(96, gyroRoll)

        finalizeCrc(out, bb)
        return out
    }

    private fun writeHeader(bb: ByteBuffer, payloadLength: Int) {
        bb.put(0, 'D'.code.toByte())
        bb.put(1, 'S'.code.toByte())
        bb.put(2, 'U'.code.toByte())
        bb.put(3, 'S'.code.toByte())
        bb.putShort(4, PROTOCOL_VERSION.toShort())
        bb.putShort(6, payloadLength.toShort())
        bb.putInt(8, 0) // CRC placeholder
        bb.putInt(12, serverId)
    }

    private fun finalizeCrc(packet: ByteArray, bb: ByteBuffer) {
        bb.putInt(8, 0)
        val crc = CRC32()
        crc.update(packet)
        bb.putInt(8, crc.value.toInt())
    }

    private fun currentDisplayRotation(): Int {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                    ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        }.getOrDefault(Surface.ROTATION_0)
    }

    private fun resolveLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            var fallback: String? = null
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (addr.isSiteLocalAddress) return ip
                        if (fallback == null) fallback = ip
                    }
                }
            }
            fallback ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    companion object {
        const val DEFAULT_PORT = 26760
        private const val PROTOCOL_VERSION = 1001
        private const val MSG_TYPE_VERSION = 0x00100000
        private const val MSG_TYPE_PORTS = 0x00100001
        private const val MSG_TYPE_DATA = 0x00100002
        private const val CLIENT_TIMEOUT_MS = 5_000L
        private const val GRAVITY_EARTH = 9.80665f
        private const val RAD_TO_DEG = 57.2957795f
        private val VIRTUAL_MAC = byteArrayOf(
            0xD0.toByte(), 0xCC.toByte(), 0x4C, 0x1A, 0x00, 0x01
        )
    }
}
