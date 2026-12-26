package com.example.core.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastReceiverProtocolHandlersTest {

    @Test
    fun airPlayPlayBody_parsesTextParametersAndXmlPlist() {
        val textBody = "Content-Location: https://cdn.example.com/movie.mp4\nStart-Position: 0.25\n"
        val parsedText = CastReceiverProtocolHandlers.parseAirPlayPlayBody(textBody)
        assertNotNull(parsedText)
        assertEquals("https://cdn.example.com/movie.mp4", parsedText?.url)
        assertEquals(0.25f, parsedText?.startPositionFraction ?: 0f, 0.001f)

        val plistBody = """
            <?xml version="1.0" encoding="UTF-8"?>
            <plist version="1.0"><dict>
            <key>Content-Location</key><string>https://cdn.example.com/live.m3u8?a=1&amp;b=2</string>
            <key>Start-Position</key><real>0.5</real>
            </dict></plist>
        """.trimIndent()
        val parsedPlist = CastReceiverProtocolHandlers.parseAirPlayPlayBody(plistBody)
        assertNotNull(parsedPlist)
        assertEquals("https://cdn.example.com/live.m3u8?a=1&b=2", parsedPlist?.url)
        assertEquals(0.5f, parsedPlist?.startPositionFraction ?: 0f, 0.001f)
    }

    @Test
    fun dialYouTubePayload_buildsWatchUrl() {
        val url = CastReceiverProtocolHandlers.parseDialYouTubePayload("v=dQw4w9WgXcQ&t=42")
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42", url)
    }

    @Test
    fun dlnaSoap_parsesSetAvTransportUriAndMetadata() {
        val soap = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                  <InstanceID>0</InstanceID>
                  <CurrentURI>http://192.168.1.10:8096/stream.mp4?token=abc&amp;x=1</CurrentURI>
                  <CurrentURIMetaData>&lt;DIDL-Lite&gt;&lt;item&gt;&lt;dc:title&gt;Space Doc&lt;/dc:title&gt;&lt;res protocolInfo="http-get:*:video/mp4:*"&gt;http://192.168.1.10:8096/stream.mp4&lt;/res&gt;&lt;/item&gt;&lt;/DIDL-Lite&gt;</CurrentURIMetaData>
                </u:SetAVTransportURI>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        val cmd = CastReceiverProtocolHandlers.parseDlnaSoapCommand(
            soapActionHeader = "\"urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI\"",
            bodyXml = soap
        )
        assertNotNull(cmd)
        assertEquals("SetAVTransportURI", cmd?.action)
        assertEquals("http://192.168.1.10:8096/stream.mp4?token=abc&x=1", cmd?.mediaUri)
        assertEquals("Space Doc", cmd?.title)
        assertEquals("video/mp4", cmd?.mimeType)
    }

    @Test
    fun raopSdpAndTransport_parsesPcmStreamAndClientPorts() {
        val sdp = """
            v=0
            o=iTunes 3425059200 0 IN IP4 192.168.1.40
            s=iTunes
            c=IN IP4 192.168.1.10
            t=0 0
            m=audio 0 RTP/AVP 96
            a=rtpmap:96 L16/44100/2
            a=fmtp:96 cn=0 sr=44100 ss=16 ch=2 et=0
        """.trimIndent()
        val params = CastReceiverProtocolHandlers.parseRaopAnnounceSdp(sdp)
        assertEquals(96, params.payloadType)
        assertEquals(0, params.codecType)
        assertEquals(44100, params.sampleRate)
        assertEquals(2, params.channels)
        assertEquals(16, params.sampleSizeBits)
        assertEquals(0, params.encryptionType)

        val (ctrl, timing) = CastReceiverProtocolHandlers.parseRtspClientPorts(
            "RTP/AVP/UDP;unicast;interleaved=0-1;mode=record;control_port=6001;timing_port=6002"
        )
        assertEquals(6001, ctrl)
        assertEquals(6002, timing)

        val reply = CastReceiverProtocolHandlers.buildRaopSetupTransportHeader(55100, 55101, 55102)
        assertTrue(reply.contains("server_port=55100"))
        assertTrue(reply.contains("control_port=55101"))
        assertTrue(reply.contains("timing_port=55102"))
    }

    @Test
    fun webVideoStreamSniffer_detectsStreamsSubtitlesAndBlocksAds() {
        val hls = WebVideoStreamSniffer.classifyUrl(
            rawUrl = "https://video.example.com/hls/master_1080p.m3u8?sig=123",
            pageTitle = "Big Buck Bunny"
        )
        assertNotNull(hls)
        assertEquals("HLS", hls?.formatBadge)
        assertEquals("1080P", hls?.qualityHint)
        assertFalse(hls?.isSubtitle == true)

        val sub = WebVideoStreamSniffer.classifyUrl(
            rawUrl = "https://video.example.com/subs/english.vtt",
            pageTitle = "Big Buck Bunny"
        )
        assertNotNull(sub)
        assertTrue(sub?.isSubtitle == true)
        assertEquals("VTT", sub?.formatBadge)

        // Segment files should be ignored
        assertNull(WebVideoStreamSniffer.classifyUrl("https://video.example.com/hls/seg-001.ts"))
        // Ad domains should be flagged and ignored
        assertTrue(WebVideoStreamSniffer.isLikelyAdOrPopupUrl("https://ads.doubleclick.net/video.mp4"))
        assertNull(WebVideoStreamSniffer.classifyUrl("https://ads.doubleclick.net/video.mp4"))
    }
}
