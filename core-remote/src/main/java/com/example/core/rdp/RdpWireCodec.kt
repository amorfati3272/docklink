package com.example.core.rdp

import android.view.KeyEvent
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin MS-RDPBCGR wire protocol encoder/decoder:
 * - X.224 Connection Request / Confirm
 * - TPKT & Fast-Path Output / Input framing
 * - MCS Connect-Initial / Erect-Domain / Attach-User / Channel-Join / Send-Data
 * - Client Info PDU, License handling, Demand Active parser, Confirm Active builder
 * - Fast-Path & Slow-Path mouse/keyboard input PDUs
 */
internal object RdpWireCodec {
    const val PROTO_RDP = 0x00
    const val PROTO_SSL = 0x01
    const val PROTO_HYBRID = 0x02

    const val MCS_USER_CHANNEL_BASE = 1001
    const val MCS_GLOBAL_CHANNEL = 1003

    sealed class IncomingPdu {
        data class Tpkt(val payload: ByteArray) : IncomingPdu()
        data class FastPath(val secFlags: Int, val payload: ByteArray) : IncomingPdu()
    }

    data class DemandActiveInfo(
        val shareId: Int,
        val sourceDescriptorLen: Int
    )

    data class BitmapRectUpdate(
        val destLeft: Int,
        val destTop: Int,
        val destRight: Int,
        val destBottom: Int,
        val width: Int,
        val height: Int,
        val bpp: Int,
        val flags: Int,
        val bitmapData: ByteArray
    )

    fun readNextPdu(inp: InputStream): IncomingPdu {
        val b0 = inp.read()
        if (b0 < 0) throw IllegalStateException("RDP connection closed by server")
        if ((b0 and 0x03) == 0x03) {
            // TPKT: version=3, reserved(1), lengthBE(2)
            val hdr = ByteArray(3)
            readFully(inp, hdr, 0, 3)
            val totalLen = ((hdr[1].toInt() and 0xFF) shl 8) or (hdr[2].toInt() and 0xFF)
            if (totalLen < 4) throw IllegalStateException("Invalid TPKT length: $totalLen")
            val payload = ByteArray(totalLen - 4)
            readFully(inp, payload, 0, payload.size)
            return IncomingPdu.Tpkt(payload)
        } else {
            // Fast-Path Output Update PDU: action=(b0 and 0x03)==0, secFlags=(b0 ushr 6)
            val secFlags = (b0 ushr 6) and 0x03
            val len1 = inp.read()
            if (len1 < 0) throw IllegalStateException("Truncated Fast-Path length")
            val totalLen: Int
            val hdrBytes: Int
            if ((len1 and 0x80) != 0) {
                val len2 = inp.read()
                if (len2 < 0) throw IllegalStateException("Truncated Fast-Path extended length")
                totalLen = ((len1 and 0x7F) shl 8) or len2
                hdrBytes = 3
            } else {
                totalLen = len1
                hdrBytes = 2
            }
            val payloadLen = (totalLen - hdrBytes).coerceAtLeast(0)
            val payload = ByteArray(payloadLen)
            if (payloadLen > 0) readFully(inp, payload, 0, payloadLen)
            return IncomingPdu.FastPath(secFlags, payload)
        }
    }

    fun wrapTpkt(payload: ByteArray): ByteArray {
        val total = payload.size + 4
        val out = ByteArray(total)
        out[0] = 0x03; out[1] = 0x00
        out[2] = ((total ushr 8) and 0xFF).toByte()
        out[3] = (total and 0xFF).toByte()
        System.arraycopy(payload, 0, out, 4, payload.size)
        return out
    }

    fun wrapX224Data(payload: ByteArray): ByteArray {
        val tpkt = ByteArray(payload.size + 7)
        val total = tpkt.size
        tpkt[0] = 0x03; tpkt[1] = 0x00
        tpkt[2] = ((total ushr 8) and 0xFF).toByte()
        tpkt[3] = (total and 0xFF).toByte()
        tpkt[4] = 0x02 // X.224 Data header length
        tpkt[5] = 0xF0.toByte() // DT Data
        tpkt[6] = 0x80.toByte() // EOT
        System.arraycopy(payload, 0, tpkt, 7, payload.size)
        return tpkt
    }

    fun buildX224ConnectionRequest(requestedProtocols: Int): ByteArray {
        val cookie = "Cookie: mstshash=docklink\r\n".toByteArray(Charsets.US_ASCII)
        val negReq = byteArrayOf(
            0x01, 0x00, 0x08, 0x00,
            requestedProtocols.toByte(), 0x00, 0x00, 0x00
        )
        val x224Len = 6 + cookie.size + negReq.size
        val out = ByteArray(x224Len + 1)
        var i = 0
        out[i++] = x224Len.toByte()
        out[i++] = 0xE0.toByte()
        out[i++] = 0x00; out[i++] = 0x00
        out[i++] = 0x00; out[i++] = 0x00
        out[i++] = 0x00
        System.arraycopy(cookie, 0, out, i, cookie.size); i += cookie.size
        System.arraycopy(negReq, 0, out, i, negReq.size)
        return wrapTpkt(out)
    }

    fun parseX224ConnectionConfirm(payload: ByteArray): Pair<Boolean, Int> {
        if (payload.size < 7 || payload[1] != 0xD0.toByte()) {
            throw IllegalStateException("Expected X.224 Connection Confirm")
        }
        if (payload.size >= 15) {
            val type = payload[7].toInt() and 0xFF
            val selectedOrCode = payload[11].toInt() and 0xFF
            if (type == 0x02) return true to selectedOrCode
            if (type == 0x03) {
                val msg = when (selectedOrCode) {
                    1 -> "Server requires NLA (SSL/TLS required)"
                    2 -> "Server disallows SSL"
                    5 -> "Server requires CredSSP/NLA authentication"
                    else -> "RDP negotiation failed (code $selectedOrCode)"
                }
                throw IllegalStateException(msg)
            }
        }
        return true to PROTO_RDP
    }

    fun buildMcsConnectInitial(
        desktopWidth: Int,
        desktopHeight: Int,
        bpp: Int,
        selectedProtocol: Int
    ): ByteArray {
        val csCore = buildClientCoreData(desktopWidth, desktopHeight, bpp, selectedProtocol)
        val csSec = buildClientSecurityData()
        val csNet = buildClientNetworkData()
        val gccBytes = buildGccConferenceCreateRequest(csCore + csSec + csNet)

        val mcsBody = ByteArrayOutputStream().apply {
            write(berOctetString(byteArrayOf(0x01))) // callingDomainSelector
            write(berOctetString(byteArrayOf(0x01))) // calledDomainSelector
            write(byteArrayOf(0x01, 0x01, 0xFF.toByte())) // upwardFlag = TRUE
            write(buildDomainParams(34, 2, 0, 1, 0, 1, 0xFFFF, 2)) // targetParameters
            write(buildDomainParams(1, 1, 1, 1, 0, 1, 0x0420, 2)) // minimumParameters
            write(buildDomainParams(0xFFFF, 0xFC17, 0xFFFF, 1, 0, 1, 0xFFFF, 2)) // maximumParameters
            write(berOctetString(gccBytes))
        }.toByteArray()

        val connectInitial = byteArrayOf(0x7F, 0x65) + berLength(mcsBody.size) + mcsBody
        return wrapX224Data(connectInitial)
    }

    private fun buildGccConferenceCreateRequest(userData: ByteArray): ByteArray {
        val t124Header = byteArrayOf(0x00, 0x05, 0x00, 0x14, 0x7C, 0x00, 0x01)
        val ccrBodyPrefix = byteArrayOf(
            0x00, 0x08, 0x00, 0x10, 0x00, 0x01, 0xC0.toByte(), 0x00,
            0x44, 0x75, 0x63, 0x61 // H.221 key "Duca"
        )
        val userLenBytes = perLength(userData.size)
        val outerLenBytes = perLength(ccrBodyPrefix.size + userLenBytes.size + userData.size + 2)
        return ByteArrayOutputStream().apply {
            write(t124Header)
            write(outerLenBytes)
            write(ccrBodyPrefix)
            write(userLenBytes)
            write(userData)
        }.toByteArray()
    }

    private fun buildClientCoreData(w: Int, h: Int, bpp: Int, selectedProto: Int): ByteArray {
        val bb = ByteBuffer.allocate(216).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(0xC001.toShort()) // CS_CORE
        bb.putShort(216)
        bb.putInt(0x00080004) // RDP 5.0+ version
        bb.putShort(w.toShort())
        bb.putShort(h.toShort())
        bb.putShort(0xCA01.toShort()) // colorDepth = 8bpp compatibility (actual via highColorDepth)
        bb.putShort(0xAA03.toShort()) // SASSequence
        bb.putInt(0x00000409) // US keyboard layout
        bb.putInt(2600) // clientBuild
        val clientNameBytes = "DockLink".toByteArray(Charsets.UTF_16LE)
        bb.put(clientNameBytes.copyOf(32)) // 16 UTF-16 chars = 32 bytes
        bb.putInt(4) // keyboardType
        bb.putInt(0) // keyboardSubType
        bb.putInt(12) // keyboardFunctionKey
        bb.put(ByteArray(64)) // imeFileName
        bb.putShort(0xCA01.toShort()) // postBeta2ColorDepth
        bb.putShort(1) // clientProductId
        bb.putInt(0) // serialNumber
        bb.putShort(bpp.toShort()) // highColorDepth
        val supportedDepths = 0x0001 or 0x0002 or 0x0004 or 0x0008 // 24, 16, 15, 32
        bb.putShort(supportedDepths.toShort())
        val earlyCaps = 0x0001 or 0x0002 // RNS_UD_CS_SUPPORT_ERRINFO_PDU | RNS_UD_CS_WANT_32BPP_SESSION
        bb.putShort(earlyCaps.toShort())
        bb.put(ByteArray(64)) // clientDigProductId
        bb.put(0) // connectionType
        bb.put(0) // pad1octet
        bb.putInt(selectedProto) // serverSelectedProtocol
        return bb.array()
    }

    private fun buildClientSecurityData(): ByteArray {
        val bb = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(0xC002.toShort()) // CS_SECURITY
        bb.putShort(12)
        bb.putInt(0) // encryptionMethods = 0 (TLS/NLA)
        bb.putInt(0) // extEncryptionMethods
        return bb.array()
    }

    private fun buildClientNetworkData(): ByteArray {
        val bb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(0xC003.toShort()) // CS_NET
        bb.putShort(8)
        bb.putInt(0) // channelCount = 0
        return bb.array()
    }

    fun buildMcsErectDomain(): ByteArray = wrapX224Data(byteArrayOf(0x04, 0x01, 0x00, 0x01, 0x00))

    fun buildMcsAttachUserRequest(): ByteArray = wrapX224Data(byteArrayOf(0x28))

    fun parseMcsAttachUserConfirm(tpktPayload: ByteArray): Int {
        // X224 Data header = 3 bytes (02 F0 80), then MCS AttachUserConfirm (0x2E, result, initiatorHigh, initiatorLow)
        val mcsOffset = 3
        if (tpktPayload.size < mcsOffset + 4 || (tpktPayload[mcsOffset].toInt() and 0xFF) ushr 2 != 11) {
            throw IllegalStateException("Expected MCS AttachUserConfirm")
        }
        val result = tpktPayload[mcsOffset + 1].toInt() and 0xFF
        if (result != 0) throw IllegalStateException("MCS AttachUser failed (code=$result)")
        val initiator = ((tpktPayload[mcsOffset + 2].toInt() and 0xFF) shl 8) or (tpktPayload[mcsOffset + 3].toInt() and 0xFF)
        return MCS_USER_CHANNEL_BASE + initiator
    }

    fun buildMcsChannelJoinRequest(userId: Int, channelId: Int): ByteArray {
        val initiator = userId - MCS_USER_CHANNEL_BASE
        return wrapX224Data(
            byteArrayOf(
                0x38,
                (initiator ushr 8).toByte(),
                (initiator and 0xFF).toByte(),
                (channelId ushr 8).toByte(),
                (channelId and 0xFF).toByte()
            )
        )
    }

    fun buildMcsSendData(userId: Int, channelId: Int, payload: ByteArray): ByteArray {
        val initiator = userId - MCS_USER_CHANNEL_BASE
        val lenBytes = perLength(payload.size)
        val mcs = ByteArray(7 + lenBytes.size + payload.size)
        var i = 0
        mcs[i++] = 0x64 // SendDataRequest
        mcs[i++] = (initiator ushr 8).toByte()
        mcs[i++] = (initiator and 0xFF).toByte()
        mcs[i++] = (channelId ushr 8).toByte()
        mcs[i++] = (channelId and 0xFF).toByte()
        mcs[i++] = 0x70 // dataPriority = high, segmentation = begin|end
        System.arraycopy(lenBytes, 0, mcs, i, lenBytes.size); i += lenBytes.size
        System.arraycopy(payload, 0, mcs, i, payload.size)
        return wrapX224Data(mcs)
    }

    /** Extracts user-data payload from an incoming MCS SendDataIndication TPKT packet, or null if not SendDataIndication. */
    fun extractMcsSendDataPayload(tpktPayload: ByteArray): ByteArray? {
        if (tpktPayload.size < 10 || tpktPayload[0] != 0x02.toByte() || tpktPayload[1] != 0xF0.toByte()) return null
        val mcsType = (tpktPayload[3].toInt() and 0xFF) ushr 2
        if (mcsType != 26) return null // SendDataIndication = 26 (0x68 >> 2)
        // Skip initiator(2), channelId(2), flags(1) -> offset 9 is PER length
        var pos = 9
        if (pos >= tpktPayload.size) return null
        val len0 = tpktPayload[pos++].toInt() and 0xFF
        val dataLen = if ((len0 and 0x80) != 0) {
            if (pos >= tpktPayload.size) return null
            val len1 = tpktPayload[pos++].toInt() and 0xFF
            ((len0 and 0x3F) shl 8) or len1
        } else {
            len0
        }
        val avail = (tpktPayload.size - pos).coerceAtLeast(0)
        return tpktPayload.copyOfRange(pos, pos + minOf(dataLen, avail))
    }

    fun buildClientInfoPdu(userId: Int, domain: String, username: String, password: String, compress: Boolean): ByteArray {
        val domainBytes = domain.toByteArray(Charsets.UTF_16LE)
        val userBytes = username.toByteArray(Charsets.UTF_16LE)
        val passBytes = password.toByteArray(Charsets.UTF_16LE)
        val shellBytes = ByteArray(0)
        val dirBytes = ByteArray(0)

        var flags = 0x0001 or // INFO_MOUSE
            0x0002 or // INFO_DISABLECTRLALTDEL
            0x0008 or // INFO_AUTOLOGON
            0x0010 or // INFO_UNICODE
            0x0020 or // INFO_MAXIMIZESHELL
            0x0040    // INFO_LOGONNOTIFY
        if (compress) {
            flags = flags or 0x0080 or (1 shl 9) // INFO_COMPRESSION + PACKET_COMPR_TYPE_64K
        }

        val bb = ByteBuffer.allocate(
            4 + 4 + 4 + 10 +
                domainBytes.size + 2 +
                userBytes.size + 2 +
                passBytes.size + 2 +
                shellBytes.size + 2 +
                dirBytes.size + 2
        ).order(ByteOrder.LITTLE_ENDIAN)

        // TS_SECURITY_HEADER (INFO_PKT = 0x0040)
        bb.putInt(0x0040)
        // TS_INFO_PACKET
        bb.putInt(0) // CodePage
        bb.putInt(flags)
        bb.putShort(domainBytes.size.toShort())
        bb.putShort(userBytes.size.toShort())
        bb.putShort(passBytes.size.toShort())
        bb.putShort(shellBytes.size.toShort())
        bb.putShort(dirBytes.size.toShort())
        bb.put(domainBytes); bb.putShort(0)
        bb.put(userBytes); bb.putShort(0)
        bb.put(passBytes); bb.putShort(0)
        bb.put(shellBytes); bb.putShort(0)
        bb.put(dirBytes); bb.putShort(0)

        return buildMcsSendData(userId, MCS_GLOBAL_CHANNEL, bb.array())
    }

    fun parseShareControlHeader(rdpPayload: ByteArray): Pair<Int, Int>? {
        if (rdpPayload.size < 6) return null
        val bb = ByteBuffer.wrap(rdpPayload).order(ByteOrder.LITTLE_ENDIAN)
        val pduType = bb.getShort(2).toInt() and 0x0F
        val shareId = if (rdpPayload.size >= 10) bb.getInt(6) else 0
        return pduType to shareId
    }

    fun buildConfirmActivePdu(userId: Int, shareId: Int, w: Int, h: Int, bpp: Int): ByteArray {
        val caps = buildClientCapabilitySets(w, h, bpp)
        val sourceDesc = "MSTSC".toByteArray(Charsets.US_ASCII) + byteArrayOf(0)
        val bodyLen = 4 + 2 + 2 + 2 + sourceDesc.size + 2 + 2 + caps.data.size
        val totalLen = 6 + bodyLen

        val bb = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        // ShareControlHeader
        bb.putShort(totalLen.toShort())
        bb.putShort((0x0010 or 0x0003).toShort()) // version=1 | PDUTYPE_CONFIRMACTIVEPDU (3)
        bb.putShort(userId.toShort())
        // ConfirmActive body
        bb.putInt(shareId)
        bb.putShort(0x03EA) // originatorId
        bb.putShort(sourceDesc.size.toShort())
        bb.putShort((caps.data.size + 4).toShort()) // lengthCombinedCapabilities
        bb.put(sourceDesc)
        bb.putShort(caps.count.toShort())
        bb.putShort(0) // pad2Octets
        bb.put(caps.data)
        return buildMcsSendData(userId, MCS_GLOBAL_CHANNEL, bb.array())
    }

    private data class CapsBundle(val count: Int, val data: ByteArray)

    private fun buildClientCapabilitySets(w: Int, h: Int, bpp: Int): CapsBundle {
        val out = ByteArrayOutputStream()
        var count = 0

        fun addCap(type: Int, body: ByteArray) {
            count++
            val len = body.size + 4
            out.write(type and 0xFF); out.write((type ushr 8) and 0xFF)
            out.write(len and 0xFF); out.write((len ushr 8) and 0xFF)
            out.write(body)
        }

        // 1. CAPSTYPE_GENERAL (20 bytes body)
        addCap(0x0001, ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(1) // osMajorType = Windows
            putShort(3) // osMinorType = WindowsNT
            putShort(0x0200) // protocolVersion
            putShort(0)
            putShort(0) // generalCompressionTypes
            putShort((0x0001 or 0x0400 or 0x0004 or 0x0008 or 0x0010).toShort()) // extraFlags: FASTPATH_OUTPUT | NO_BITMAP_COMPRESSION_HDR | LONG_CREDS
            putShort(0); putShort(0); putShort(0); putShort(0)
        }.array())

        // 2. CAPSTYPE_BITMAP (24 bytes body)
        addCap(0x0002, ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(bpp.toShort())
            putShort(1); putShort(1); putShort(1) // R/G/B receive 1..8
            putShort(w.toShort())
            putShort(h.toShort())
            putShort(0) // pad
            putShort(1) // desktopResizeFlag
            putShort(1) // bitmapCompressionFlag
            put(0) // highColorFlags
            put(0x08) // drawingFlags: DRAW_ALLOW_DYNAMIC_COLOR_FIDELITY
            putShort(1) // multipleRectangleSupport
            putShort(0)
        }.array())

        // 3. CAPSTYPE_ORDER (84 bytes body - all zeros -> forces server to use Bitmap Updates!)
        addCap(0x0003, ByteBuffer.allocate(84).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(ByteArray(16)) // terminalDescriptor
            putInt(0)
            putShort(1); putShort(20) // desktopSaveX/YGranularity
            putShort(0)
            putShort(1); putShort(2000) // maxOrderLevel, numFonts
            putShort((0x0008 or 0x0002).toShort()) // orderFlags: ZEROBOUNDSDELTAS | NEGOTIATEORDERSUPPORT
            put(ByteArray(32)) // orderSupport = 0 (no GDI orders!)
            putShort(0); putShort(0); putInt(0); putShort(0) // textFlags, desktopSaveSize, pad
        }.array())

        // 4. CAPSTYPE_POINTER (6 bytes body)
        addCap(0x0008, ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(1) // colorPointerFlag
            putShort(20) // colorPointerCacheSize
            putShort(20) // pointerCacheSize
        }.array())

        // 5. CAPSTYPE_INPUT (84 bytes body)
        addCap(0x000D, ByteBuffer.allocate(84).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort((0x0001 or 0x0004 or 0x0008 or 0x0010 or 0x0020).toShort()) // SCANCODES | MOUSEX | FASTPATH_INPUT | UNICODE | FASTPATH_INPUT2
            putShort(0)
            putInt(0x00000409) // keyboardLayout
            putInt(4) // keyboardType
            putInt(0)
            putInt(12)
            put(ByteArray(64))
        }.array())

        // 6. CAPSTYPE_VIRTUALCHANNEL (8 bytes body)
        addCap(0x0014, ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0)
            putInt(1600)
        }.array())

        // 7. CAPSTYPE_FONT (4 bytes body)
        addCap(0x000E, ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x0001) // FONTSUPPORT_FONTLIST
            putShort(0)
        }.array())

        // 8. CAPSTYPE_MULTIFRAGMENTUPDATE (4 bytes body)
        addCap(0x001A, ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(65536) // MaxRequestSize 64 KB
        }.array())

        return CapsBundle(count, out.toByteArray())
    }

    fun buildSynchronizePdu(userId: Int, shareId: Int): ByteArray {
        val bb = buildShareDataHeader(userId, shareId, pduType2 = 31, bodySize = 4)
        bb.putShort(1) // messageType = SYNCMSGTYPE_SYNC
        bb.putShort(userId.toShort())
        return buildMcsSendData(userId, MCS_GLOBAL_CHANNEL, bb.array())
    }

    fun buildControlPdu(userId: Int, shareId: Int, action: Int): ByteArray {
        val bb = buildShareDataHeader(userId, shareId, pduType2 = 20, bodySize = 8)
        bb.putShort(action.toShort())
        bb.putShort(0) // grantId
        bb.putInt(0) // controlId
        return buildMcsSendData(userId, MCS_GLOBAL_CHANNEL, bb.array())
    }

    fun buildFontListPdu(userId: Int, shareId: Int): ByteArray {
        val bb = buildShareDataHeader(userId, shareId, pduType2 = 39, bodySize = 8)
        bb.putShort(0); bb.putShort(0); bb.putShort(0x0003); bb.putShort(0x0032)
        return buildMcsSendData(userId, MCS_GLOBAL_CHANNEL, bb.array())
    }

    fun parseSlowPathBitmapUpdates(rdpPayload: ByteArray): List<BitmapRectUpdate> {
        // ShareDataHeader starts at offset 0 (18 bytes) + updateType (2 bytes)
        if (rdpPayload.size < 22) return emptyList()
        val bb = ByteBuffer.wrap(rdpPayload).order(ByteOrder.LITTLE_ENDIAN)
        val pduType = bb.getShort(2).toInt() and 0x0F
        if (pduType != 0x07) return emptyList() // PDUTYPE_DATAPDU
        val pduType2 = rdpPayload[14].toInt() and 0xFF
        if (pduType2 != 0x02) return emptyList() // PDUTYPE2_UPDATE
        val updateType = bb.getShort(18).toInt() and 0xFFFF
        if (updateType != 0x0001) return emptyList() // UPDATETYPE_BITMAP
        return parseBitmapDataRects(rdpPayload, 20)
    }

    fun parseFastPathBitmapUpdates(payload: ByteArray): List<BitmapRectUpdate> {
        val out = mutableListOf<BitmapRectUpdate>()
        var pos = 0
        while (pos < payload.size) {
            val header = payload[pos++].toInt() and 0xFF
            val updateCode = header and 0x0F
            val frag = (header ushr 4) and 0x03
            val compression = (header ushr 6) and 0x03
            if (compression != 0 && pos < payload.size) {
                pos++ // compressionFlags
            }
            if (pos + 2 > payload.size) break
            val size = (payload[pos].toInt() and 0xFF) or ((payload[pos + 1].toInt() and 0xFF) shl 8)
            pos += 2
            val end = (pos + size).coerceAtMost(payload.size)
            if (updateCode == 0x01 && frag == 0x00 && pos + 2 <= end) {
                // FASTPATH_UPDATETYPE_BITMAP: updateType(2) + numberRectangles(2) + rectangles...
                out.addAll(parseBitmapDataRects(payload.copyOfRange(pos, end), 2))
            }
            pos = end
        }
        return out
    }

    private fun parseBitmapDataRects(data: ByteArray, startOffset: Int): List<BitmapRectUpdate> {
        if (startOffset + 2 > data.size) return emptyList()
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val count = bb.getShort(startOffset).toInt() and 0xFFFF
        var pos = startOffset + 2
        val rects = ArrayList<BitmapRectUpdate>(count.coerceAtMost(64))
        repeat(count) {
            if (pos + 18 > data.size) return rects
            val left = bb.getShort(pos).toInt() and 0xFFFF
            val top = bb.getShort(pos + 2).toInt() and 0xFFFF
            val right = bb.getShort(pos + 4).toInt() and 0xFFFF
            val bottom = bb.getShort(pos + 6).toInt() and 0xFFFF
            val w = bb.getShort(pos + 8).toInt() and 0xFFFF
            val h = bb.getShort(pos + 10).toInt() and 0xFFFF
            val bpp = bb.getShort(pos + 12).toInt() and 0xFFFF
            val flags = bb.getShort(pos + 14).toInt() and 0xFFFF
            val bufLen = bb.getShort(pos + 16).toInt() and 0xFFFF
            pos += 18
            if (pos + bufLen > data.size) return rects
            rects.add(
                BitmapRectUpdate(
                    destLeft = left,
                    destTop = top,
                    destRight = right,
                    destBottom = bottom,
                    width = w,
                    height = h,
                    bpp = bpp,
                    flags = flags,
                    bitmapData = data.copyOfRange(pos, pos + bufLen)
                )
            )
            pos += bufLen
        }
        return rects
    }

    /** Fast-Path Mouse Event (MS-RDPBCGR §2.2.8.1.2.2.3). */
    fun buildFastPathMouseInput(x: Int, y: Int, pointerFlags: Int): ByteArray = byteArrayOf(
        0x04, // action=0 (fastpath), numEvents=1 -> (1 << 2)
        0x0A, // length = 10
        (0x01 shl 5).toByte(), // eventHeader: FASTPATH_INPUT_EVENT_MOUSE (1) << 5
        (pointerFlags and 0xFF).toByte(),
        ((pointerFlags ushr 8) and 0xFF).toByte(),
        (x and 0xFF).toByte(),
        ((x ushr 8) and 0xFF).toByte(),
        (y and 0xFF).toByte(),
        ((y ushr 8) and 0xFF).toByte()
    ).let { raw ->
        // length byte at index 1 must match exact array size (9 bytes!)
        raw[1] = raw.size.toByte()
        raw
    }

    fun buildFastPathKeyScancode(scanCode: Int, extended: Boolean, release: Boolean): ByteArray {
        var flags = 0
        if (release) flags = flags or 0x01 // FASTPATH_INPUT_KBDFLAGS_RELEASE
        if (extended) flags = flags or 0x02 // FASTPATH_INPUT_KBDFLAGS_EXTENDED
        return byteArrayOf(
            0x04, // numEvents = 1
            0x04, // length = 4
            ((0x00 shl 5) or (flags and 0x1F)).toByte(),
            (scanCode and 0xFF).toByte()
        )
    }

    fun buildFastPathUnicodeKey(utf16CodeUnit: Int, release: Boolean): ByteArray {
        val flags = if (release) 0x01 else 0x00
        return byteArrayOf(
            0x04,
            0x05,
            ((0x04 shl 5) or (flags and 0x1F)).toByte(),
            (utf16CodeUnit and 0xFF).toByte(),
            ((utf16CodeUnit ushr 8) and 0xFF).toByte()
        )
    }

    /** Maps Android KeyEvent codes to AT PS/2 scancode + extended flag for Fast-Path input. */
    fun androidKeyToRdpScancode(keyCode: Int): Pair<Int, Boolean>? = when (keyCode) {
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> 0x01 to false
        KeyEvent.KEYCODE_1 -> 0x02 to false
        KeyEvent.KEYCODE_2 -> 0x03 to false
        KeyEvent.KEYCODE_3 -> 0x04 to false
        KeyEvent.KEYCODE_4 -> 0x05 to false
        KeyEvent.KEYCODE_5 -> 0x06 to false
        KeyEvent.KEYCODE_6 -> 0x07 to false
        KeyEvent.KEYCODE_7 -> 0x08 to false
        KeyEvent.KEYCODE_8 -> 0x09 to false
        KeyEvent.KEYCODE_9 -> 0x0A to false
        KeyEvent.KEYCODE_0 -> 0x0B to false
        KeyEvent.KEYCODE_DEL -> 0x0E to false // Backspace
        KeyEvent.KEYCODE_TAB -> 0x0F to false
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x1C to false
        KeyEvent.KEYCODE_CTRL_LEFT -> 0x1D to false
        KeyEvent.KEYCODE_SHIFT_LEFT -> 0x2A to false
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x36 to false
        KeyEvent.KEYCODE_ALT_LEFT -> 0x38 to false
        KeyEvent.KEYCODE_SPACE -> 0x39 to false
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x3A to false
        KeyEvent.KEYCODE_F1 -> 0x3B to false
        KeyEvent.KEYCODE_F2 -> 0x3C to false
        KeyEvent.KEYCODE_F3 -> 0x3D to false
        KeyEvent.KEYCODE_F4 -> 0x3E to false
        KeyEvent.KEYCODE_F5 -> 0x3F to false
        KeyEvent.KEYCODE_F6 -> 0x40 to false
        KeyEvent.KEYCODE_F7 -> 0x41 to false
        KeyEvent.KEYCODE_F8 -> 0x42 to false
        KeyEvent.KEYCODE_F9 -> 0x43 to false
        KeyEvent.KEYCODE_F10 -> 0x44 to false
        KeyEvent.KEYCODE_F11 -> 0x57 to false
        KeyEvent.KEYCODE_F12 -> 0x58 to false
        KeyEvent.KEYCODE_DPAD_UP -> 0x48 to true
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x4B to true
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0x4D to true
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x50 to true
        KeyEvent.KEYCODE_MOVE_HOME -> 0x47 to true
        KeyEvent.KEYCODE_MOVE_END -> 0x4F to true
        KeyEvent.KEYCODE_PAGE_UP -> 0x49 to true
        KeyEvent.KEYCODE_PAGE_DOWN -> 0x51 to true
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x53 to true
        KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_HOME -> 0x5B to true // Left Win
        else -> null
    }

    private fun buildShareDataHeader(userId: Int, shareId: Int, pduType2: Int, bodySize: Int): ByteBuffer {
        val totalLen = 18 + bodySize
        return ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(totalLen.toShort())
            putShort((0x0010 or 0x0007).toShort()) // PDUTYPE_DATAPDU
            putShort(userId.toShort())
            putInt(shareId)
            put(0) // pad1
            put(1) // streamId = STREAM_LOW
            putShort((bodySize + 4).toShort()) // uncompressedLength
            put(pduType2.toByte())
            put(0) // compressedType
            putShort(0) // compressedLength
        }
    }

    private fun buildDomainParams(
        maxChannels: Int,
        maxUsers: Int,
        maxTokens: Int,
        numPriorities: Int,
        minThroughput: Int,
        maxHeight: Int,
        maxMcspduSize: Int,
        protocolVersion: Int
    ): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write(berInteger(maxChannels))
            write(berInteger(maxUsers))
            write(berInteger(maxTokens))
            write(berInteger(numPriorities))
            write(berInteger(minThroughput))
            write(berInteger(maxHeight))
            write(berInteger(maxMcspduSize))
            write(berInteger(protocolVersion))
        }.toByteArray()
        return byteArrayOf(0x30) + berLength(body.size) + body
    }

    private fun berLength(len: Int): ByteArray = when {
        len < 0x80 -> byteArrayOf(len.toByte())
        len <= 0xFF -> byteArrayOf(0x81.toByte(), len.toByte())
        else -> byteArrayOf(0x82.toByte(), (len ushr 8).toByte(), len.toByte())
    }

    private fun berInteger(v: Int): ByteArray {
        val bytes = when {
            v in 0..0x7F -> byteArrayOf(v.toByte())
            v in 0x80..0x7FFF -> byteArrayOf((v ushr 8).toByte(), v.toByte())
            else -> byteArrayOf(0x00, (v ushr 8).toByte(), v.toByte())
        }
        return byteArrayOf(0x02, bytes.size.toByte()) + bytes
    }

    private fun berOctetString(bytes: ByteArray): ByteArray =
        byteArrayOf(0x04) + berLength(bytes.size) + bytes

    private fun perLength(len: Int): ByteArray = if (len < 0x80) {
        byteArrayOf(len.toByte())
    } else {
        byteArrayOf(((len ushr 8) or 0x80).toByte(), (len and 0xFF).toByte())
    }

    private fun readFully(inp: InputStream, buf: ByteArray, offset: Int, len: Int) {
        var read = 0
        while (read < len) {
            val n = inp.read(buf, offset + read, len - read)
            if (n <= 0) throw IllegalStateException("Unexpected EOF reading RDP stream")
            read += n
        }
    }
}
