package com.example.core.integrations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLanClient {

    fun parseMacAddress(raw: String): ByteArray? {
        val hex = raw.trim().replace(":", "").replace("-", "").replace(".", "")
        if (hex.length != 12) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return ByteArray(6) { idx ->
            hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }

    fun buildMagicPacket(macBytes: ByteArray): ByteArray {
        require(macBytes.size == 6) { "MAC address must be 6 bytes" }
        val packet = ByteArray(102)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (rep in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + rep * 6, 6)
        }
        return packet
    }

    fun formatMac(raw: String): String? {
        val bytes = parseMacAddress(raw) ?: return null
        return bytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
    }

    suspend fun sendMagicPacket(
        macAddress: String,
        broadcastIp: String = "255.255.255.255",
        port: Int = 9
    ): Result<String> = withContext(Dispatchers.IO) {
        val macBytes = parseMacAddress(macAddress)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid MAC address (use AA:BB:CC:DD:EE:FF)"))
        val targetHost = broadcastIp.trim().ifBlank { "255.255.255.255" }
        val targetPort = port.coerceIn(1, 65535)
        val payload = buildMagicPacket(macBytes)

        runCatching {
            val address = InetAddress.getByName(targetHost)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(payload, payload.size, address, targetPort)
                // Send twice for reliability over Wi-Fi / UDP
                socket.send(packet)
                socket.send(packet)
            }
            "Sent Wake-on-LAN packet to ${formatMac(macAddress)} ($targetHost:$targetPort)"
        }
    }
}
