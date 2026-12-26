package com.example.core.cast

import java.net.URLDecoder
import java.util.Locale

data class ParsedHttpRequest(
    val method: String,
    val path: String,
    val query: String,
    val protocol: String,
    val headers: Map<String, String>,
    val body: ByteArray
)

data class AirPlayPlayRequest(
    val url: String,
    val startPositionFraction: Float = 0f
)

data class DlnaSoapCommand(
    val action: String,
    val mediaUri: String? = null,
    val title: String? = null,
    val mimeType: String? = null,
    val seekTarget: String? = null,
    val volumePercent: Int? = null
)

data class RaopStreamParams(
    val payloadType: Int = 96,
    val codecType: Int = 0,
    val codecName: String = "L16",
    val sampleRate: Int = 44100,
    val channels: Int = 2,
    val sampleSizeBits: Int = 16,
    val encryptionType: Int = 0
)

/**
 * Pure-Kotlin stateless protocol builders & parsers for DockLink's Multi-Protocol Cast Receiver
 * (AirPlay 1 / RAOP, Chromecast DIAL + LAN Web Caster, DLNA / UPnP MediaRenderer).
 */
object CastReceiverProtocolHandlers {

    fun parseRequestHead(rawHead: String, body: ByteArray = ByteArray(0)): ParsedHttpRequest? {
        val lines = rawHead.split("\r\n", "\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val parts = lines.first().trim().split(' ')
        if (parts.size < 2) return null
        val method = parts[0].uppercase(Locale.US)
        val rawTarget = parts[1]
        val qIdx = rawTarget.indexOf('?')
        val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
        val query = if (qIdx >= 0) rawTarget.substring(qIdx + 1) else ""
        val proto = parts.getOrNull(2)?.uppercase(Locale.US) ?: "HTTP/1.1"
        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase(Locale.US)
                val value = line.substring(colon + 1).trim()
                headers[key] = value
            }
        }
        return ParsedHttpRequest(method, path, query, proto, headers, body)
    }

    fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = decodeUrl(if (idx >= 0) pair.substring(0, idx) else pair)
            val value = if (idx >= 0) decodeUrl(pair.substring(idx + 1)) else ""
            if (key.isNotBlank()) out[key] = value
        }
        return out
    }

    fun decodeUrl(raw: String): String =
        runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)

    // --- AirPlay 1 ---

    fun parseAirPlayPlayBody(bodyText: String): AirPlayPlayRequest? {
        val trimmed = bodyText.trim()
        if (trimmed.isEmpty()) return null

        // XML plist format: <key>Content-Location</key><string>https://...</string>
        if (trimmed.contains("<plist", ignoreCase = true) || trimmed.contains("<dict>", ignoreCase = true)) {
            val locRegex = Regex(
                "<key>\\s*Content-Location\\s*</key>\\s*<string>([^<]+)</string>",
                RegexOption.IGNORE_CASE
            )
            val url = locRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
                ?.let { unescapeXml(it) }
            if (!url.isNullOrBlank()) {
                val posRegex = Regex(
                    "<key>\\s*Start-Position\\s*</key>\\s*<(?:real|integer)>([^<]+)</(?:real|integer)>",
                    RegexOption.IGNORE_CASE
                )
                val pos = posRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim()?.toFloatOrNull() ?: 0f
                return AirPlayPlayRequest(url = url, startPositionFraction = pos.coerceIn(0f, 1f))
            }
        }

        // Standard AirPlay 1 text/parameters format:
        // Content-Location: http://...
        // Start-Position: 0.0
        var url: String? = null
        var pos = 0f
        trimmed.lines().forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                val k = line.substring(0, colon).trim().lowercase(Locale.US)
                val v = line.substring(colon + 1).trim()
                when (k) {
                    "content-location", "url" -> if (v.isNotBlank()) url = v
                    "start-position" -> pos = v.toFloatOrNull() ?: 0f
                }
            }
        }
        return url?.let { AirPlayPlayRequest(url = it, startPositionFraction = pos.coerceIn(0f, 1f)) }
    }

    fun buildAirPlayServerInfoPlist(deviceId: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<plist version=\"1.0\"><dict>\n")
        append("<key>deviceid</key><string>${escapeXml(deviceId)}</string>\n")
        append("<key>features</key><integer>119</integer>\n")
        append("<key>model</key><string>AppleTV3,2</string>\n")
        append("<key>protovers</key><string>1.0</string>\n")
        append("<key>srcvers</key><string>220.68</string>\n")
        append("</dict></plist>\n")
    }

    fun buildAirPlayPlaybackInfoPlist(media: IncomingCastMedia?): String {
        val ready = media != null && media.protocol == CastProtocol.AIRPLAY &&
            (media.type == CastMediaType.VIDEO || media.type == CastMediaType.AUDIO)
        val duration = if (ready) media.durationSeconds.coerceAtLeast(1f) else 0f
        val position = if (ready) media.positionSeconds.coerceAtLeast(0f) else 0f
        val rate = if (ready && media.isPlaying) 1f else 0f
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<plist version=\"1.0\"><dict>\n")
            append("<key>duration</key><real>$duration</real>\n")
            append("<key>position</key><real>$position</real>\n")
            append("<key>rate</key><real>$rate</real>\n")
            append("<key>readyToPlay</key><${if (ready) "true" else "false"}/>\n")
            append("<key>playbackBufferEmpty</key><false/>\n")
            append("<key>playbackBufferFull</key><true/>\n")
            append("<key>playbackLikelyToKeepUp</key><true/>\n")
            append("</dict></plist>\n")
        }
    }

    // --- DIAL / Google Cast Discovery ---

    fun parseDialYouTubePayload(bodyText: String): String? {
        val params = parseQueryParams(bodyText.trim())
        val videoId = params["v"]?.trim()
        if (!videoId.isNullOrBlank()) {
            val t = params["t"]?.trim()
            return if (!t.isNullOrBlank()) {
                "https://www.youtube.com/watch?v=$videoId&t=$t"
            } else {
                "https://www.youtube.com/watch?v=$videoId"
            }
        }
        val directUrl = params["url"]?.trim() ?: bodyText.trim().takeIf {
            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
        }
        return directUrl
    }

    fun buildDialDeviceDescriptionXml(
        deviceName: String,
        udn: String,
        dialBaseUrl: String
    ): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<root xmlns=\"urn:schemas-upnp-org:device-1-0\">\n")
        append("<specVersion><major>1</major><minor>0</minor></specVersion>\n")
        append("<URLBase>${escapeXml(dialBaseUrl)}</URLBase>\n")
        append("<device>\n")
        append("<deviceType>urn:dial-multiscreen-org:device:dial:1</deviceType>\n")
        append("<friendlyName>${escapeXml(deviceName)}</friendlyName>\n")
        append("<manufacturer>DockLink</manufacturer>\n")
        append("<modelName>DockLink Cast Receiver</modelName>\n")
        append("<UDN>uuid:${escapeXml(udn)}</UDN>\n")
        append("</device>\n</root>\n")
    }

    fun buildEurekaInfoJson(deviceName: String, lanIp: String, udn: String): String {
        val safeName = deviceName.replace("\\", "\\\\").replace("\"", "\\\"")
        return """{"name":"$safeName","ip_address":"$lanIp","ssdp_udn":"$udn","cast_build_revision":"DockLink-1.0","connected":true,"version":11}"""
    }

    fun buildDialAppStatusXml(appName: String, isRunning: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<service xmlns=\"urn:dial-multiscreen-org:schemas:dial\" dialVer=\"2.1\">\n")
        append("<name>${escapeXml(appName)}</name>\n")
        append("<options allowStop=\"true\"/>\n")
        append("<state>${if (isRunning) "running" else "stopped"}</state>\n")
        if (isRunning) {
            append("<link rel=\"run\" href=\"run\"/>\n")
        }
        append("</service>\n")
    }

    // --- DLNA / UPnP MediaRenderer ---

    fun buildDlnaDeviceDescriptionXml(deviceName: String, udn: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<root xmlns=\"urn:schemas-upnp-org:device-1-0\">\n")
        append("<specVersion><major>1</major><minor>0</minor></specVersion>\n")
        append("<device>\n")
        append("<deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>\n")
        append("<friendlyName>${escapeXml(deviceName)}</friendlyName>\n")
        append("<manufacturer>DockLink</manufacturer>\n")
        append("<modelName>DockLink DLNA Renderer</modelName>\n")
        append("<UDN>uuid:${escapeXml(udn)}</UDN>\n")
        append("<serviceList>\n")
        append("<service>\n")
        append("<serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>\n")
        append("<serviceId>urn:upnp-org:serviceId:AVTransport</serviceId>\n")
        append("<SCPDURL>/dlna/avtransport.xml</SCPDURL>\n")
        append("<controlURL>/dlna/avtransport/control</controlURL>\n")
        append("<eventSubURL>/dlna/avtransport/event</eventSubURL>\n")
        append("</service>\n")
        append("<service>\n")
        append("<serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>\n")
        append("<serviceId>urn:upnp-org:serviceId:RenderingControl</serviceId>\n")
        append("<SCPDURL>/dlna/renderingcontrol.xml</SCPDURL>\n")
        append("<controlURL>/dlna/renderingcontrol/control</controlURL>\n")
        append("<eventSubURL>/dlna/renderingcontrol/event</eventSubURL>\n")
        append("</service>\n")
        append("</serviceList>\n</device>\n</root>\n")
    }

    fun buildDlnaAvTransportScpdXml(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<scpd xmlns=\"urn:schemas-upnp-org:service-1-0\">\n")
        append("<specVersion><major>1</major><minor>0</minor></specVersion>\n")
        append("<actionList>\n")
        listOf("SetAVTransportURI", "Play", "Pause", "Stop", "Seek", "GetTransportInfo", "GetPositionInfo").forEach {
            append("<action><name>$it</name></action>\n")
        }
        append("</actionList>\n</scpd>\n")
    }

    fun buildDlnaRenderingControlScpdXml(): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<scpd xmlns=\"urn:schemas-upnp-org:service-1-0\">\n")
        append("<specVersion><major>1</major><minor>0</minor></specVersion>\n")
        append("<actionList>\n")
        listOf("GetVolume", "SetVolume", "GetMute", "SetMute").forEach {
            append("<action><name>$it</name></action>\n")
        }
        append("</actionList>\n</scpd>\n")
    }

    fun parseDlnaSoapCommand(soapActionHeader: String?, bodyXml: String): DlnaSoapCommand? {
        val actionFromHeader = soapActionHeader
            ?.trim('"', ' ')
            ?.substringAfter('#', "")
            ?.takeIf { it.isNotBlank() }
        val actionFromBody = Regex("<(?:[a-zA-Z0-9_]+:)?(SetAVTransportURI|Play|Pause|Stop|Seek|GetTransportInfo|GetPositionInfo|SetVolume|GetVolume|SetMute|GetMute)\\b")
            .find(bodyXml)?.groupValues?.getOrNull(1)
        val action = actionFromHeader ?: actionFromBody ?: return null

        val uri = extractXmlTag(bodyXml, "CurrentURI")?.let { unescapeXml(it).trim() }
        val metaRaw = extractXmlTag(bodyXml, "CurrentURIMetaData")?.let { unescapeXml(it) }.orEmpty()
        val title = extractXmlTag(metaRaw, "dc:title")
            ?: extractXmlTag(metaRaw, "title")
        val mime = Regex("protocolInfo=\"[^\"]*:([^:\"]+):[^\"]*\"")
            .find(metaRaw)?.groupValues?.getOrNull(1)
        val seekTarget = extractXmlTag(bodyXml, "Target")?.trim()
        val vol = extractXmlTag(bodyXml, "DesiredVolume")?.trim()?.toIntOrNull()
        return DlnaSoapCommand(
            action = action,
            mediaUri = uri,
            title = title?.let { unescapeXml(it).trim() },
            mimeType = mime,
            seekTarget = seekTarget,
            volumePercent = vol
        )
    }

    fun buildDlnaSoapResponse(serviceUrn: String, actionName: String, innerXml: String = ""): String =
        buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">")
            append("<s:Body><u:${actionName}Response xmlns:u=\"$serviceUrn\">$innerXml</u:${actionName}Response></s:Body>")
            append("</s:Envelope>")
        }

    fun buildSsdpResponse(st: String, usn: String, locationUrl: String): String =
        "HTTP/1.1 200 OK\r\n" +
            "CACHE-CONTROL: max-age=1800\r\n" +
            "EXT:\r\n" +
            "LOCATION: $locationUrl\r\n" +
            "SERVER: Android/DockLink UPnP/1.1 CastReceiver/1.0\r\n" +
            "ST: $st\r\n" +
            "USN: $usn\r\n" +
            "\r\n"

    // --- AirPlay RAOP Audio SDP / RTSP Helpers ---

    fun parseRaopAnnounceSdp(bodyText: String): RaopStreamParams {
        var payloadType = 96
        var codecName = "L16"
        var sampleRate = 44100
        var channels = 2
        var sampleSizeBits = 16
        var codecType = 0
        var encryptionType = 0

        bodyText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("m=audio", ignoreCase = true) -> {
                    val tokens = line.split(Regex("\\s+"))
                    tokens.lastOrNull()?.toIntOrNull()?.let { payloadType = it }
                }
                line.startsWith("a=rtpmap:", ignoreCase = true) -> {
                    val spec = line.substringAfter(':').trim()
                    val parts = spec.split(Regex("\\s+"), limit = 2)
                    parts.getOrNull(0)?.toIntOrNull()?.let { payloadType = it }
                    val codecTokens = parts.getOrNull(1)?.split('/') ?: emptyList()
                    codecTokens.getOrNull(0)?.takeIf { it.isNotBlank() }?.let { name ->
                        codecName = name.uppercase(Locale.US)
                        codecType = if (codecName.contains("L16")) 0 else 1
                    }
                    codecTokens.getOrNull(1)?.toIntOrNull()?.let { sampleRate = it }
                    codecTokens.getOrNull(2)?.toIntOrNull()?.let { channels = it }
                }
                line.startsWith("a=fmtp:", ignoreCase = true) -> {
                    val fmtTokens = line.substringAfter(' ', "").trim().split(Regex("\\s+"))
                    // fmtp format for AppleLossless/RAOP often uses positional ints or key=value pairs
                    fmtTokens.forEach { token ->
                        if (token.contains('=')) {
                            val k = token.substringBefore('=').lowercase(Locale.US)
                            val v = token.substringAfter('=')
                            when (k) {
                                "cn" -> v.toIntOrNull()?.let { codecType = it }
                                "sr" -> v.toIntOrNull()?.let { sampleRate = it }
                                "ss" -> v.toIntOrNull()?.let { sampleSizeBits = it }
                                "ch" -> v.toIntOrNull()?.let { channels = it }
                                "et" -> v.toIntOrNull()?.let { encryptionType = it }
                            }
                        }
                    }
                }
                line.startsWith("a=rsaaeskey:", ignoreCase = true) -> {
                    encryptionType = maxOf(encryptionType, 1)
                }
            }
        }
        return RaopStreamParams(
            payloadType = payloadType,
            codecType = codecType,
            codecName = codecName,
            sampleRate = sampleRate.coerceIn(8000, 192000),
            channels = channels.coerceIn(1, 2),
            sampleSizeBits = sampleSizeBits,
            encryptionType = encryptionType
        )
    }

    fun parseRtspClientPorts(transportHeader: String?): Pair<Int?, Int?> {
        if (transportHeader.isNullOrBlank()) return null to null
        val control = Regex("control_port=(\\d+)", RegexOption.IGNORE_CASE)
            .find(transportHeader)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val timing = Regex("timing_port=(\\d+)", RegexOption.IGNORE_CASE)
            .find(transportHeader)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return control to timing
    }

    fun buildRaopSetupTransportHeader(
        serverPort: Int,
        controlPort: Int,
        timingPort: Int
    ): String = "RTP/AVP/UDP;unicast;mode=record;server_port=$serverPort;control_port=$controlPort;timing_port=$timingPort"

    // --- Built-in LAN Web Caster Page (GET / on port 8008) ---

    fun buildWebCasterHtml(deviceName: String, activeMedia: IncomingCastMedia?): String {
        val safeName = escapeXml(deviceName)
        val nowPlaying = activeMedia?.let { "${escapeXml(it.title)} (${it.protocol.displayName})" }
            ?: "Ready for cast"
        return """<!doctype html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>$safeName - DockLink Cast</title>
<style>
body{margin:0;font-family:system-ui,sans-serif;background:#0f131a;color:#eef3ff;padding:20px;max-width:560px;margin:auto}
.card{background:#18202c;border:1px solid #2b384c;border-radius:16px;padding:16px;margin-bottom:14px}
h1{font-size:20px;margin:0 0 6px}p{margin:0 0 10px;color:#9eb0cc;font-size:13px}
input,button{width:100%;box-sizing:border-box;border-radius:10px;padding:11px;font-size:14px;margin-top:8px}
input{background:#0d1219;color:#eef3ff;border:1px solid #304159}
button{background:#3b82f6;color:#fff;border:0;font-weight:600;cursor:pointer}
.row{display:flex;gap:8px}.row button{flex:1;background:#243145}
.pill{display:inline-block;padding:4px 10px;border-radius:99px;background:#1d2b40;color:#8cc4ff;font-size:12px}
</style></head><body>
<div class="card"><h1>$safeName</h1><p>DockLink Multi-Protocol Cast Receiver</p><span class="pill">$nowPlaying</span></div>
<div class="card"><strong>Cast Video, Audio, or YouTube URL</strong>
<input id="u" placeholder="https://... (.mp4, .m3u8, YouTube, web link)">
<input id="t" placeholder="Optional title">
<button onclick="castUrl()">Cast to Screen</button>
<div class="row"><button onclick="ctl('toggle')">Play / Pause</button><button onclick="ctl('stop')">Stop</button></div>
</div>
<div class="card"><strong>Cast Photo</strong>
<input id="f" type="file" accept="image/*">
<button onclick="castPhoto()">Send Photo</button>
</div>
<p id="msg"></p>
<script>
async function castUrl(){
  const u=document.getElementById('u').value.trim();
  const t=document.getElementById('t').value.trim();
  if(!u)return;
  const r=await fetch('/api/cast',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'url='+encodeURIComponent(u)+'&title='+encodeURIComponent(t)});
  document.getElementById('msg').textContent=r.ok?'Casting started!':'Cast failed';
}
async function castPhoto(){
  const f=document.getElementById('f').files[0];
  if(!f)return;
  const r=await fetch('/api/photo?title='+encodeURIComponent(f.name),{method:'POST',body:f});
  document.getElementById('msg').textContent=r.ok?'Photo sent!':'Photo upload failed';
}
async function ctl(action){await fetch('/api/control?action='+action,{method:'POST'});}
</script></body></html>"""
    }

    fun inferMediaType(url: String?, mimeType: String? = null): CastMediaType {
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        if (mime.startsWith("image/")) return CastMediaType.PHOTO
        if (mime.startsWith("audio/")) return CastMediaType.AUDIO
        if (mime.startsWith("video/") || mime.contains("mpegurl") || mime.contains("dash+xml")) {
            return CastMediaType.VIDEO
        }
        val clean = url?.substringBefore('?')?.substringBefore('#')?.lowercase(Locale.US).orEmpty()
        return when {
            clean.endsWith(".jpg") || clean.endsWith(".jpeg") || clean.endsWith(".png") ||
                clean.endsWith(".webp") || clean.endsWith(".gif") -> CastMediaType.PHOTO
            clean.endsWith(".mp3") || clean.endsWith(".m4a") || clean.endsWith(".aac") ||
                clean.endsWith(".ogg") || clean.endsWith(".wav") || clean.endsWith(".flac") -> CastMediaType.AUDIO
            clean.endsWith(".mp4") || clean.endsWith(".m3u8") || clean.endsWith(".mpd") ||
                clean.endsWith(".webm") || clean.endsWith(".mkv") || clean.endsWith(".mov") ||
                clean.endsWith(".m4v") || clean.endsWith(".ts") -> CastMediaType.VIDEO
            clean.contains("youtube.com") || clean.contains("youtu.be") -> CastMediaType.WEB_APP
            else -> CastMediaType.WEB_APP
        }
    }

    fun parseDlnaTimeToSeconds(raw: String): Float {
        val parts = raw.trim().split(':')
        if (parts.size != 3) return raw.toFloatOrNull() ?: 0f
        val h = parts[0].toFloatOrNull() ?: 0f
        val m = parts[1].toFloatOrNull() ?: 0f
        val s = parts[2].toFloatOrNull() ?: 0f
        return (h * 3600f) + (m * 60f) + s
    }

    fun formatSecondsToDlnaTime(seconds: Float): String {
        val total = seconds.toInt().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    private fun extractXmlTag(xml: String, tagName: String): String? {
        val escaped = Regex.escape(tagName)
        val regex = Regex("<(?:[a-zA-Z0-9_]+:)?$escaped(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[a-zA-Z0-9_]+:)?$escaped>", RegexOption.IGNORE_CASE)
        return regex.find(xml)?.groupValues?.getOrNull(1)
    }

    fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun unescapeXml(raw: String): String = raw
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}
