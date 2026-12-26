package com.example.core.cast

import android.os.Build

enum class CastProtocol(
    val id: String,
    val displayName: String,
    val defaultPort: Int,
    val shortBadge: String
) {
    AIRPLAY("airplay", "AirPlay", 7000, "AirPlay"),
    GOOGLE_CAST("google_cast", "Cast / DIAL", 8008, "Cast"),
    DLNA("dlna", "DLNA / UPnP", 49152, "DLNA")
}

enum class CastMediaType {
    VIDEO,
    AUDIO,
    PHOTO,
    WEB_APP,
    MIRROR_STREAM
}

data class CastReceiverConfig(
    val deviceName: String = "DockLink ${Build.MODEL.take(18).ifBlank { "Screen" }}",
    val enableAirPlay: Boolean = true,
    val enableGoogleCast: Boolean = true,
    val enableDlna: Boolean = true,
    val autoOpenIncomingMedia: Boolean = true,
    val airPlayPort: Int = CastProtocol.AIRPLAY.defaultPort,
    val raopPort: Int = 5000,
    val dialCastPort: Int = CastProtocol.GOOGLE_CAST.defaultPort,
    val dlnaPort: Int = CastProtocol.DLNA.defaultPort
) {
    fun isEnabled(protocol: CastProtocol): Boolean = when (protocol) {
        CastProtocol.AIRPLAY -> enableAirPlay
        CastProtocol.GOOGLE_CAST -> enableGoogleCast
        CastProtocol.DLNA -> enableDlna
    }
}

data class CastProtocolStatus(
    val protocol: CastProtocol,
    val enabled: Boolean,
    val active: Boolean = false,
    val boundPort: Int = protocol.defaultPort,
    val discoveryActive: Boolean = false,
    val detail: String = "Stopped"
)

data class IncomingCastMedia(
    val id: Long = System.currentTimeMillis(),
    val protocol: CastProtocol,
    val type: CastMediaType,
    val title: String,
    val url: String? = null,
    val mimeType: String? = null,
    val referer: String? = null,
    val senderAddress: String? = null,
    val photoBytes: ByteArray? = null,
    val isPlaying: Boolean = true,
    val positionSeconds: Float = 0f,
    val durationSeconds: Float = 0f,
    val volume: Float = 1f,
    val receivedAtMs: Long = System.currentTimeMillis(),
    val webControlCommand: String? = null,
    val webControlNonce: Long = 0L
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IncomingCastMedia) return false
        return id == other.id &&
            protocol == other.protocol &&
            type == other.type &&
            title == other.title &&
            url == other.url &&
            mimeType == other.mimeType &&
            referer == other.referer &&
            senderAddress == other.senderAddress &&
            isPlaying == other.isPlaying &&
            positionSeconds == other.positionSeconds &&
            durationSeconds == other.durationSeconds &&
            volume == other.volume &&
            receivedAtMs == other.receivedAtMs &&
            webControlCommand == other.webControlCommand &&
            webControlNonce == other.webControlNonce &&
            photoBytes.contentEquals(other.photoBytes)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + protocol.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + (url?.hashCode() ?: 0)
        result = 31 * result + (mimeType?.hashCode() ?: 0)
        result = 31 * result + (referer?.hashCode() ?: 0)
        result = 31 * result + (senderAddress?.hashCode() ?: 0)
        result = 31 * result + (photoBytes?.contentHashCode() ?: 0)
        result = 31 * result + isPlaying.hashCode()
        result = 31 * result + positionSeconds.hashCode()
        result = 31 * result + durationSeconds.hashCode()
        result = 31 * result + volume.hashCode()
        result = 31 * result + receivedAtMs.hashCode()
        result = 31 * result + (webControlCommand?.hashCode() ?: 0)
        result = 31 * result + webControlNonce.hashCode()
        return result
    }
}

data class CastReceiverEvent(
    val timestampMs: Long = System.currentTimeMillis(),
    val protocol: CastProtocol,
    val message: String
)

data class CastReceiverState(
    val running: Boolean = false,
    val lanIp: String = "",
    val config: CastReceiverConfig = CastReceiverConfig(),
    val protocolStatuses: List<CastProtocolStatus> = CastProtocol.entries.map {
        CastProtocolStatus(protocol = it, enabled = true, detail = "Stopped")
    },
    val activeMedia: IncomingCastMedia? = null,
    val recentEvents: List<CastReceiverEvent> = emptyList(),
    val wifiP2pSupported: Boolean = false,
    val statusSummary: String = "Cast Receiver stopped"
) {
    val activeProtocolCount: Int
        get() = protocolStatuses.count { it.active }

    val webCasterUrl: String?
        get() {
            if (!running || lanIp.isBlank()) return null
            val dialStatus = protocolStatuses.firstOrNull { it.protocol == CastProtocol.GOOGLE_CAST && it.active }
            val port = dialStatus?.boundPort ?: config.dialCastPort
            return "http://$lanIp:$port/"
        }
}
