package com.example.core.cast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class LanCastTargetKind(val label: String) {
    DLNA("DLNA / UPnP"),
    AIRPLAY("AirPlay"),
    DOCKLINK_RECEIVER("DockLink Cast"),
    DIAL("Cast / DIAL")
}

data class LanCastTarget(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val kind: LanCastTargetKind,
    val controlUrl: String? = null,
    val locationUrl: String? = null
)

data class DetectedWebMedia(
    val url: String,
    val title: String,
    val formatBadge: String,
    val mimeType: String,
    val isAudioOnly: Boolean = false,
    val isSubtitle: Boolean = false,
    val referer: String? = null,
    val qualityHint: String? = null,
    val detectedAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure-Kotlin Web Caster stream detector & popup/ad URL filter.
 */
object WebVideoStreamSniffer {

    private val videoExtensions = mapOf(
        ".m3u8" to ("HLS" to "application/x-mpegURL"),
        ".mpd" to ("DASH" to "application/dash+xml"),
        ".mp4" to ("MP4" to "video/mp4"),
        ".m4v" to ("M4V" to "video/mp4"),
        ".webm" to ("WEBM" to "video/webm"),
        ".mkv" to ("MKV" to "video/x-matroska"),
        ".mov" to ("MOV" to "video/quicktime"),
        ".flv" to ("FLV" to "video/x-flv"),
        ".ogv" to ("OGV" to "video/ogg")
    )

    private val audioExtensions = mapOf(
        ".mp3" to ("MP3" to "audio/mpeg"),
        ".m4a" to ("M4A" to "audio/mp4"),
        ".aac" to ("AAC" to "audio/aac"),
        ".ogg" to ("OGG" to "audio/ogg"),
        ".flac" to ("FLAC" to "audio/flac"),
        ".wav" to ("WAV" to "audio/wav")
    )

    private val subtitleExtensions = mapOf(
        ".vtt" to ("VTT" to "text/vtt"),
        ".srt" to ("SRT" to "application/x-subrip"),
        ".ass" to ("ASS" to "text/plain")
    )

    private val adDomainTokens = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "adservice.google.",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "adsterra.com",
        "taboola.com",
        "outbrain.com",
        "mgid.com"
    )

    fun isLikelyAdOrPopupUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val host = lower.removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':')
        return adDomainTokens.any { token -> host == token || host.endsWith(".$token") || host.contains(token) }
    }

    fun classifyUrl(
        rawUrl: String,
        pageTitle: String? = null,
        referer: String? = null,
        mimeHint: String? = null
    ): DetectedWebMedia? {
        val url = rawUrl.trim()
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        if (isLikelyAdOrPopupUrl(url)) return null

        val pathPart = lower.substringBefore('?').substringBefore('#')
        // Skip tiny HLS/DASH media segments (.ts / .m4s / init.mp4) when a master playlist is expected
        if (pathPart.endsWith(".ts") || pathPart.endsWith(".m4s") || pathPart.contains("/seg-") || pathPart.contains("init.mp4")) {
            return null
        }

        val qualityHint = extractQualityHint(url)

        subtitleExtensions.entries.firstOrNull { pathPart.endsWith(it.key) }?.let { (_, pair) ->
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "Subtitle"),
                formatBadge = pair.first,
                mimeType = pair.second,
                isSubtitle = true,
                referer = referer
            )
        }

        videoExtensions.entries.firstOrNull { pathPart.endsWith(it.key) }?.let { (_, pair) ->
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "Web Video"),
                formatBadge = pair.first,
                mimeType = pair.second,
                referer = referer,
                qualityHint = qualityHint
            )
        }

        audioExtensions.entries.firstOrNull { pathPart.endsWith(it.key) }?.let { (_, pair) ->
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "Web Audio"),
                formatBadge = pair.first,
                mimeType = pair.second,
                isAudioOnly = true,
                referer = referer
            )
        }

        val mime = mimeHint?.lowercase(Locale.US).orEmpty()
        if (mime.contains("mpegurl") || lower.contains(".m3u8?") || lower.contains("format=m3u8")) {
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "HLS Stream"),
                formatBadge = "HLS",
                mimeType = "application/x-mpegURL",
                referer = referer,
                qualityHint = qualityHint
            )
        }
        if (mime.contains("dash+xml") || lower.contains(".mpd?")) {
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "DASH Stream"),
                formatBadge = "DASH",
                mimeType = "application/dash+xml",
                referer = referer,
                qualityHint = qualityHint
            )
        }
        if (mime.startsWith("video/") || lower.contains("mime=video")) {
            return DetectedWebMedia(
                url = url,
                title = buildTitle(url, pageTitle, "Web Video"),
                formatBadge = "VIDEO",
                mimeType = mime.ifBlank { "video/mp4" },
                referer = referer,
                qualityHint = qualityHint
            )
        }
        return null
    }

    private fun extractQualityHint(url: String): String? {
        val m = Regex("(2160p|1440p|1080p|720p|480p|360p|4k|uhd|fhd|hd)", RegexOption.IGNORE_CASE).find(url)
        return m?.value?.uppercase(Locale.US)
    }

    private fun buildTitle(url: String, pageTitle: String?, fallback: String): String {
        val cleanPage = pageTitle?.trim()?.takeIf { it.isNotBlank() && it != "about:blank" }
        val fileName = url.substringBefore('?').substringBefore('#')
            .substringAfterLast('/')
            .takeIf { it.length in 3..48 && it.contains('.') }
            ?.let { CastReceiverProtocolHandlers.decodeUrl(it) }
        return when {
            cleanPage != null && fileName != null -> "${cleanPage.take(36)} · $fileName"
            cleanPage != null -> cleanPage.take(48)
            fileName != null -> fileName
            else -> fallback
        }
    }
}

/**
 * Discovers LAN DLNA/UPnP TVs, AirPlay receivers, and DIAL/DockLink receivers and casts media URLs to them.
 */
object LanCastSender {

    suspend fun discoverTargets(
        context: Context,
        timeoutMs: Long = 2200L
    ): List<LanCastTarget> = withContext(Dispatchers.IO) {
        val found = ConcurrentHashMap<String, LanCastTarget>()
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching {
            wifiManager?.createMulticastLock("docklink_cast_sender_scan")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val nsdManager = runCatching {
            context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull()
        val airPlayDiscovery = startNsdScan(nsdManager, "_airplay._tcp.", LanCastTargetKind.AIRPLAY, 7000, found)
        val googleCastDiscovery = startNsdScan(nsdManager, "_googlecast._tcp.", LanCastTargetKind.DIAL, 8008, found)

        try {
            val locations = scanSsdpLocations(timeoutMs = (timeoutMs * 0.7f).toLong().coerceAtLeast(1000L))
            locations.forEach { loc ->
                fetchSsdpDeviceDescription(loc)?.let { target ->
                    found[target.id] = target
                }
            }
            delay(300L)
        } finally {
            if (airPlayDiscovery != null && nsdManager != null) {
                runCatching { nsdManager.stopServiceDiscovery(airPlayDiscovery) }
            }
            if (googleCastDiscovery != null && nsdManager != null) {
                runCatching { nsdManager.stopServiceDiscovery(googleCastDiscovery) }
            }
            runCatching { if (lock?.isHeld == true) lock.release() }
        }

        found.values.sortedWith(compareBy<LanCastTarget> { it.kind.ordinal }.thenBy { it.name.lowercase(Locale.US) })
    }

    suspend fun castToTarget(
        target: LanCastTarget,
        mediaUrl: String,
        title: String,
        mimeType: String = "video/mp4",
        subtitleUrl: String? = null,
        referer: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (target.kind) {
                LanCastTargetKind.DLNA -> castViaDlnaSoap(target, mediaUrl, title, mimeType, subtitleUrl)
                LanCastTargetKind.AIRPLAY -> castViaAirPlay(target, mediaUrl)
                LanCastTargetKind.DOCKLINK_RECEIVER -> castViaDockLinkApi(target, mediaUrl, title, referer)
                LanCastTargetKind.DIAL -> castViaDial(target, mediaUrl, title)
            }
        }
    }

    private fun castViaDlnaSoap(
        target: LanCastTarget,
        mediaUrl: String,
        title: String,
        mimeType: String,
        subtitleUrl: String?
    ): String {
        val control = target.controlUrl ?: error("DLNA device has no AVTransport control URL")
        val urn = "urn:schemas-upnp-org:service:AVTransport:1"
        val escapedUrl = CastReceiverProtocolHandlers.escapeXml(mediaUrl)
        val escapedTitle = CastReceiverProtocolHandlers.escapeXml(title.ifBlank { "DockLink Video" })
        val captionTag = subtitleUrl?.takeIf { it.isNotBlank() }?.let {
            val escSub = CastReceiverProtocolHandlers.escapeXml(it)
            "<sec:CaptionInfoEx sec:type=\"srt\">$escSub</sec:CaptionInfoEx><res protocolInfo=\"http-get:*:text/vtt:*\">$escSub</res>"
        }.orEmpty()
        val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/" xmlns:sec="http://www.sec.co.kr/"><item id="0" parentID="-1" restricted="1"><dc:title>$escapedTitle</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:$mimeType:*">$escapedUrl</res>$captionTag</item></DIDL-Lite>"""
        val setUriBody = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
<s:Body><u:SetAVTransportURI xmlns:u="$urn"><InstanceID>0</InstanceID><CurrentURI>$escapedUrl</CurrentURI><CurrentURIMetaData>${CastReceiverProtocolHandlers.escapeXml(didl)}</CurrentURIMetaData></u:SetAVTransportURI></s:Body></s:Envelope>"""
        val code1 = postHttp(
            url = control,
            contentType = "text/xml; charset=\"utf-8\"",
            body = setUriBody,
            extraHeaders = mapOf("SOAPACTION" to "\"$urn#SetAVTransportURI\"")
        )
        if (code1 !in 200..299) error("DLNA SetAVTransportURI failed (HTTP $code1)")

        val playBody = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
<s:Body><u:Play xmlns:u="$urn"><InstanceID>0</InstanceID><Speed>1</Speed></u:Play></s:Body></s:Envelope>"""
        postHttp(
            url = control,
            contentType = "text/xml; charset=\"utf-8\"",
            body = playBody,
            extraHeaders = mapOf("SOAPACTION" to "\"$urn#Play\"")
        )
        return "Casting to ${target.name} (DLNA)"
    }

    private fun castViaAirPlay(target: LanCastTarget, mediaUrl: String): String {
        val body = "Content-Location: $mediaUrl\nStart-Position: 0.0\n"
        val code = postHttp(
            url = "http://${target.host}:${target.port}/play",
            contentType = "text/parameters",
            body = body
        )
        if (code !in 200..299) error("AirPlay receiver returned HTTP $code")
        return "Casting to ${target.name} (AirPlay)"
    }

    private fun castViaDockLinkApi(
        target: LanCastTarget,
        mediaUrl: String,
        title: String,
        referer: String? = null
    ): String {
        val body = buildString {
            append("url=").append(URLEncoder.encode(mediaUrl, "UTF-8"))
            append("&title=").append(URLEncoder.encode(title, "UTF-8"))
            if (!referer.isNullOrBlank()) {
                append("&referer=").append(URLEncoder.encode(referer, "UTF-8"))
            }
        }
        val code = postHttp(
            url = "http://${target.host}:${target.port}/api/cast",
            contentType = "application/x-www-form-urlencoded",
            body = body
        )
        if (code !in 200..299) error("DockLink receiver returned HTTP $code")
        return "Casting to ${target.name} (DockLink)"
    }

    private fun castViaDial(target: LanCastTarget, mediaUrl: String, title: String): String {
        val ytMatch = Regex("(?:youtube\\.com/watch\\?v=|youtu\\.be/)([A-Za-z0-9_-]{6,})").find(mediaUrl)
        val payload = if (ytMatch != null) {
            "v=${ytMatch.groupValues[1]}"
        } else {
            "url=${URLEncoder.encode(mediaUrl, "UTF-8")}&title=${URLEncoder.encode(title, "UTF-8")}"
        }
        val appEndpoint = target.controlUrl ?: "http://${target.host}:${target.port}/apps/YouTube"
        val code = postHttp(
            url = appEndpoint,
            contentType = "text/plain; charset=utf-8",
            body = payload
        )
        if (code !in 200..299) error("DIAL receiver returned HTTP $code")
        return "Launched on ${target.name} (DIAL)"
    }

    private fun postHttp(
        url: String,
        contentType: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): Int {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 6000
            doOutput = true
            setRequestProperty("Content-Type", contentType)
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }

    private fun scanSsdpLocations(timeoutMs: Long): Set<String> {
        val locations = LinkedHashSet<String>()
        val targets = listOf(
            "urn:schemas-upnp-org:device:MediaRenderer:1",
            "urn:dial-multiscreen-org:service:dial:1"
        )
        val group = InetAddress.getByName("239.255.255.250")
        DatagramSocket().use { socket ->
            socket.soTimeout = 350
            targets.forEach { st ->
                val req = "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 1\r\n" +
                    "ST: $st\r\n\r\n"
                val data = req.toByteArray(Charsets.UTF_8)
                runCatching { socket.send(DatagramPacket(data, data.size, group, 1900)) }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(pkt)
                    val resp = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val loc = resp.lines()
                        .firstOrNull { it.trim().startsWith("LOCATION:", ignoreCase = true) }
                        ?.substringAfter(':')?.trim()
                    if (!loc.isNullOrBlank()) locations.add(loc)
                } catch (_: SocketTimeoutException) {
                    // keep waiting until deadline
                } catch (_: Exception) {
                    break
                }
            }
        }
        return locations
    }

    private fun fetchSsdpDeviceDescription(locationUrl: String): LanCastTarget? = runCatching {
        val url = URL(locationUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 2000
            readTimeout = 2000
        }
        val appUrlHeader = conn.getHeaderField("Application-URL")
        val xml = try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().readText()
        } finally {
            conn.disconnect()
        }
        val friendlyName = Regex("<friendlyName>([^<]+)</friendlyName>", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.getOrNull(1)?.trim()
            ?.let { CastReceiverProtocolHandlers.unescapeXml(it) }
            ?: url.host
        val isDockLink = xml.contains("DockLink", ignoreCase = true)
        val isDlna = xml.contains("AVTransport", ignoreCase = true)
        val port = if (url.port > 0) url.port else 80
        val baseUrl = "${url.protocol}://${url.host}:$port"

        when {
            isDockLink && xml.contains("dial", ignoreCase = true) -> LanCastTarget(
                id = "docklink:${url.host}:$port",
                name = friendlyName,
                host = url.host,
                port = port,
                kind = LanCastTargetKind.DOCKLINK_RECEIVER,
                locationUrl = locationUrl
            )
            isDlna -> {
                val avBlock = xml.substringAfter("AVTransport:1", "").substringBefore("</service>", "")
                val rawControl = Regex("<controlURL>([^<]+)</controlURL>", RegexOption.IGNORE_CASE)
                    .find(avBlock)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val resolvedControl = when {
                    rawControl.startsWith("http://") || rawControl.startsWith("https://") -> rawControl
                    rawControl.startsWith("/") -> "$baseUrl$rawControl"
                    rawControl.isNotBlank() -> "$baseUrl/$rawControl"
                    else -> null
                }
                LanCastTarget(
                    id = "dlna:${url.host}:$port",
                    name = friendlyName,
                    host = url.host,
                    port = port,
                    kind = LanCastTargetKind.DLNA,
                    controlUrl = resolvedControl,
                    locationUrl = locationUrl
                )
            }
            xml.contains("dial", ignoreCase = true) -> {
                val appsBase = appUrlHeader?.trimEnd('/') ?: "$baseUrl/apps"
                LanCastTarget(
                    id = "dial:${url.host}:$port",
                    name = friendlyName,
                    host = url.host,
                    port = port,
                    kind = LanCastTargetKind.DIAL,
                    controlUrl = "$appsBase/YouTube",
                    locationUrl = locationUrl
                )
            }
            else -> null
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun startNsdScan(
        nsdManager: NsdManager?,
        serviceType: String,
        defaultKind: LanCastTargetKind,
        defaultPort: Int,
        found: ConcurrentHashMap<String, LanCastTarget>
    ): NsdManager.DiscoveryListener? {
        if (nsdManager == null) return null
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                runCatching {
                    nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val host = info.host?.hostAddress ?: return
                            val port = info.port.takeIf { it > 0 } ?: defaultPort
                            val attrs = info.attributes
                            val fn = attrs["fn"]?.let { runCatching { String(it, Charsets.UTF_8) }.getOrNull() }
                            val md = attrs["md"]?.let { runCatching { String(it, Charsets.UTF_8) }.getOrNull() }
                            val isDockLink = md?.contains("DockLink", ignoreCase = true) == true
                            val kind = if (defaultKind == LanCastTargetKind.DIAL && isDockLink) {
                                LanCastTargetKind.DOCKLINK_RECEIVER
                            } else defaultKind
                            val prefix = when (kind) {
                                LanCastTargetKind.AIRPLAY -> "airplay"
                                LanCastTargetKind.DOCKLINK_RECEIVER -> "docklink"
                                LanCastTargetKind.DIAL -> "dial"
                                LanCastTargetKind.DLNA -> "dlna"
                            }
                            val key = "$prefix:$host:$port"
                            val name = fn?.takeIf { it.isNotBlank() } ?: info.serviceName.ifBlank { host }
                            found.putIfAbsent(
                                key,
                                LanCastTarget(
                                    id = key,
                                    name = name,
                                    host = host,
                                    port = port,
                                    kind = kind,
                                    controlUrl = if (kind == LanCastTargetKind.DIAL) "http://$host:$port/apps/YouTube" else null
                                )
                            )
                        }
                    })
                }
            }
        }
        return runCatching {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            listener
        }.getOrNull()
    }
}
