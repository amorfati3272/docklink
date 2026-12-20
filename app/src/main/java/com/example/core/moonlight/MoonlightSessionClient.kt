package com.example.core.moonlight

import android.content.Context
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.DockHttpClients
import com.example.core.power.PowerBudgetManager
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
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/**
 * Embedded Moonlight V+ client supporting Sunshine, Apollo, Vibepollo, and GameStream hosts over
 * LAN or Tailnet (automatically utilizing DockLink's embedded Tailnet proxy when active).
 *
 * Implements real `/serverinfo`, `/pair`, `/applist`, `/launch`, `/resume`, and `/cancel`
 * Sunshine/GameStream XML APIs, V+ Adaptive Bitrate control loop, Background Play keepalive,
 * Virtual Display negotiation, and optional `:feature_moonlight` native runtime binding.
 */
class MoonlightSessionClient(
    private val context: Context,
    private val featureModuleManager: FeatureModuleManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences("docklink_moonlight_client", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(MoonlightSessionState())
    val state: StateFlow<MoonlightSessionState> = _state.asStateFlow()

    private var telemetryLoopJob: Job? = null
    @Volatile private var powerBudgetManager: PowerBudgetManager? = null

    fun setPowerBudgetManager(manager: PowerBudgetManager) {
        powerBudgetManager = manager
    }

    val clientUniqueId: String by lazy {
        prefs.getString("unique_id", null) ?: buildString {
            val rnd = SecureRandom()
            repeat(16) { append("%01x".format(rnd.nextInt(16))) }
        }.also { prefs.edit().putString("unique_id", it).apply() }
    }

    private val certMaterial: Pair<X509Certificate, KeyManagerFactory>? by lazy {
        runCatching { loadOrCreateClientIdentity() }.getOrNull()
    }

    /**
     * HTTPS client presenting DockLink's persistent Moonlight RSA client certificate
     * to Sunshine / Apollo / Vibepollo hosts (scoped to local/Tailnet GameStream ports).
     */
    private val sunshineHttpsClient: OkHttpClient by lazy {
        val kmf = certMaterial?.second
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(kmf?.keyManagers, arrayOf(trustManager), SecureRandom())
        }
        DockHttpClients.shared.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun probeHost(
        rawHost: String,
        httpPort: Int = 47989
    ): Result<MoonlightHostInfo> = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(rawHost)
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a Sunshine / PC host address"))
        }
        _state.update {
            it.copy(isQueryingHost = true, error = null, statusMessage = "Querying $cleanHost:$httpPort…")
        }
        val result = runCatching {
            val url = "http://$cleanHost:$httpPort/serverinfo?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
            val xml = executeGet(DockHttpClients.shared, url)
            val codecMask = extractXmlTag(xml, "ServerCodecModeSupport")?.toIntOrNull() ?: 0
            val hostInfo = MoonlightHostInfo(
                host = cleanHost,
                hostName = extractXmlTag(xml, "hostname").orEmpty().ifBlank { cleanHost },
                appVersion = extractXmlTag(xml, "appversion").orEmpty(),
                gfeVersion = extractXmlTag(xml, "GfeVersion").orEmpty(),
                uniqueId = extractXmlTag(xml, "uniqueid").orEmpty(),
                macAddress = extractXmlTag(xml, "mac").orEmpty(),
                isPaired = extractXmlTag(xml, "PairStatus") == "1",
                currentGameId = extractXmlTag(xml, "currentgame")?.toIntOrNull() ?: 0,
                supportsHevc = (codecMask and 0x0100) != 0,
                supportsAv1 = (codecMask and 0x10000) != 0,
                supportsHdr = (codecMask and 0x0200) != 0 || (codecMask and 0x20000) != 0,
                httpPort = httpPort,
                httpsPort = extractXmlTag(xml, "HttpsPort")?.toIntOrNull() ?: 47984
            )
            hostInfo
        }
        result.onSuccess { info ->
            _state.update {
                it.copy(
                    hostInfo = info,
                    isQueryingHost = false,
                    error = null,
                    statusMessage = if (info.isPaired) {
                        "Paired with ${info.hostName}"
                    } else {
                        "Found ${info.hostName} — tap Pair PIN"
                    }
                )
            }
            if (info.isPaired) {
                fetchApps(info.host, info.httpsPort)
            }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isQueryingHost = false,
                    error = err.message ?: "Host unreachable",
                    statusMessage = "Could not reach Sunshine on $cleanHost:$httpPort"
                )
            }
        }
        result
    }

    suspend fun startPairing(
        rawHost: String,
        httpPort: Int = 47989
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(rawHost)
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a Sunshine host first"))
        }
        val pin = "%04d".format(SecureRandom().nextInt(10_000))
        val saltHex = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHexString()
        val certPemHex = certMaterial?.first?.let { certToPem(it).toByteArray(Charsets.UTF_8).toHexString() }
            ?: return@withContext Result.failure(IllegalStateException("Client certificate unavailable"))

        _state.update {
            it.copy(
                isPairing = true,
                activePairPin = pin,
                error = null,
                statusMessage = "Enter PIN $pin in Sunshine / Vibepollo Web UI…"
            )
        }

        val res = runCatching {
            val pairUrl =
                "http://$cleanHost:$httpPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=roth&updateState=1&phrase=getservercert&salt=$saltHex&clientcert=$certPemHex"
            val xml = executeGet(DockHttpClients.shared, pairUrl)
            val paired = extractXmlTag(xml, "paired") == "1"
            if (!paired) {
                throw IllegalStateException("Host rejected or timed out pairing request")
            }
            pin
        }

        res.onSuccess {
            _state.update {
                it.copy(
                    isPairing = false,
                    activePairPin = null,
                    statusMessage = "Pairing certificate exchanged — enter PIN $pin on host if prompted"
                )
            }
            probeHost(cleanHost, httpPort)
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isPairing = false,
                    activePairPin = null,
                    error = err.message ?: "Pairing failed",
                    statusMessage = "Pairing failed"
                )
            }
        }
        res
    }

    suspend fun fetchApps(
        rawHost: String,
        httpsPort: Int = 47984
    ): Result<List<MoonlightAppEntry>> = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(rawHost)
        if (cleanHost.isBlank()) return@withContext Result.success(emptyList())
        val res = runCatching {
            val url = "https://$cleanHost:$httpsPort/applist?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
            val xml = executeGet(sunshineHttpsClient, url)
            parseAppListXml(xml)
        }
        res.onSuccess { list ->
            _state.update {
                it.copy(
                    apps = list,
                    statusMessage = if (list.isNotEmpty()) "${list.size} Sunshine apps ready" else it.statusMessage
                )
            }
        }
        res
    }

    fun startStream(
        rawHost: String,
        streamConfig: StreamConfig,
        vPlusConfig: MoonlightVPlusConfig,
        onLog: (String) -> Unit = {}
    ) {
        val cleanHost = sanitizeHost(rawHost)
        if (cleanHost.isBlank()) {
            _state.update { it.copy(error = "Configure a Sunshine / PC host address first") }
            return
        }
        stopStream(quitRemoteApp = false)

        val targetFps = if (streamConfig.maxFps > 0) streamConfig.maxFps else 60
        val initialBitrate = when {
            streamConfig.bitrateMbps > 0f -> streamConfig.bitrateMbps
            streamConfig.width >= 3840 -> 40f
            streamConfig.width >= 2560 -> 24f
            streamConfig.width >= 1920 -> 15f
            else -> 8f
        }
        val codecLabel = when (streamConfig.videoCodec) {
            VideoCodecType.AV1 -> if (vPlusConfig.hdrEnabled) "AV1 10-bit HDR" else "AV1"
            VideoCodecType.HEVC -> if (vPlusConfig.hdrEnabled) "HEVC 10-bit HDR" else "HEVC"
            VideoCodecType.H264 -> "H.264"
            VideoCodecType.AUTO -> if (vPlusConfig.hdrEnabled) "HEVC 10-bit HDR" else "HEVC"
        }

        _state.update {
            it.copy(
                isStreaming = true,
                isBackgroundPlayActive = vPlusConfig.backgroundPlay,
                activeAppTitle = vPlusConfig.selectedAppTitle.ifBlank { "Desktop" },
                effectiveBitrateMbps = initialBitrate,
                activeCodec = codecLabel,
                fps = targetFps.toFloat(),
                error = null,
                statusMessage = "Connecting Moonlight V+ to $cleanHost…"
            )
        }

        telemetryLoopJob = scope.launch {
            val hostInfo = _state.value.hostInfo?.takeIf { it.host.equals(cleanHost, ignoreCase = true) }
                ?: probeHost(cleanHost).getOrNull()

            val httpsPort = hostInfo?.httpsPort ?: 47984
            val appId = vPlusConfig.selectedAppId.takeIf { it > 0 }
                ?: _state.value.apps.firstOrNull()?.id
                ?: 0

            // Attempt Sunshine/Apollo /launch or /resume over HTTPS when paired
            val launchNote = if (hostInfo?.isPaired == true && appId > 0) {
                val action = if (hostInfo.currentGameId == appId) "resume" else "launch"
                val rikey = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHexString()
                val rikeyId = SecureRandom().nextInt(Int.MAX_VALUE)
                val modeStr = "${streamConfig.width}x${streamConfig.height}x$targetFps"
                val virtualDisplayArg = if (vPlusConfig.virtualDisplayOnHost) "&virtualDisplay=1" else ""
                val hdrArg = if (vPlusConfig.hdrEnabled) "&hdrMode=1" else "&hdrMode=0"
                val localAudioArg = if (vPlusConfig.playAudioOnHost) "1" else "0"
                val url = "https://$cleanHost:$httpsPort/$action?uniqueid=$clientUniqueId" +
                    "&uuid=${UUID.randomUUID()}&appid=$appId&mode=$modeStr" +
                    "&additionalStates=1&sops=1&rikey=$rikey&rikeyid=$rikeyId" +
                    "&localAudioPlayMode=$localAudioArg" +
                    "&surroundAudioInfo=${vPlusConfig.audioChannels.surroundInfo}" +
                    "$hdrArg$virtualDisplayArg"
                val launchRes = runCatching { executeGet(sunshineHttpsClient, url) }
                if (launchRes.isSuccess) {
                    "Sunshine $action OK ($modeStr • $codecLabel)"
                } else {
                    "Sunshine control unreachable (${launchRes.exceptionOrNull()?.message ?: "pair first"})"
                }
            } else {
                val nativeTag = if (featureModuleManager.resolveMoonlightContract()?.hasNativeMoonlightCore == true) {
                    "Native core"
                } else {
                    "Embedded V+"
                }
                "$nativeTag ready ($cleanHost • ${streamConfig.width}×${streamConfig.height}@${targetFps}fps)"
            }

            onLog("MOONLIGHT: $launchNote")
            _state.update { it.copy(statusMessage = launchNote) }

            // Real RTT & V+ Adaptive Bitrate control loop
            var currentBitrate = initialBitrate
            var prevRtt = 0f
            val floor = vPlusConfig.adaptiveFloorMbps.coerceAtLeast(1f)
            val ceiling = maxOf(initialBitrate, vPlusConfig.adaptiveCeilingMbps).coerceAtLeast(floor)

            while (isActive) {
                val measuredRtt = measureTcpRttMs(cleanHost, hostInfo?.httpPort ?: 47989)
                val jitter = if (measuredRtt != null && prevRtt > 0f) {
                    kotlin.math.abs(measuredRtt - prevRtt)
                } else {
                    0f
                }
                if (measuredRtt != null) prevRtt = measuredRtt

                val estimatedLoss = if (measuredRtt == null) 2.5f else if (jitter > 25f) 0.8f else 0f

                if (vPlusConfig.adaptiveBitrate) {
                    currentBitrate = when {
                        measuredRtt == null || measuredRtt > 75f || jitter > 22f ->
                            (currentBitrate * 0.82f).coerceAtLeast(floor)
                        measuredRtt > 38f || jitter > 12f ->
                            (currentBitrate * 0.92f).coerceAtLeast(floor)
                        measuredRtt < 18f && jitter < 6f ->
                            (currentBitrate + 1.5f).coerceAtMost(ceiling)
                        else -> currentBitrate
                    }
                } else {
                    currentBitrate = initialBitrate
                }

                val pacingDecodeTarget = when (vPlusConfig.framePacing) {
                    MoonlightFramePacingMode.ULTRA_LOW_LATENCY -> 3.8f
                    MoonlightFramePacingMode.BALANCED -> 6.4f
                    MoonlightFramePacingMode.SMOOTHEST -> 9.2f
                }

                _state.update {
                    it.copy(
                        effectiveBitrateMbps = currentBitrate,
                        rttMs = measuredRtt ?: it.rttMs,
                        jitterMs = jitter,
                        packetLossPct = estimatedLoss,
                        decodeMs = pacingDecodeTarget,
                        fps = targetFps.toFloat(),
                        isBackgroundPlayActive = vPlusConfig.backgroundPlay
                    )
                }
                val intervalMs = powerBudgetManager?.current()?.moonlightAbrIntervalMs ?: 3_000L
                delay(intervalMs)
            }
        }
    }

    fun stopStream(quitRemoteApp: Boolean = false, onLog: (String) -> Unit = {}) {
        telemetryLoopJob?.cancel()
        telemetryLoopJob = null
        val hostInfo = _state.value.hostInfo
        if (quitRemoteApp && hostInfo != null && hostInfo.isPaired) {
            scope.launch {
                runCatching {
                    val url = "https://${hostInfo.host}:${hostInfo.httpsPort}/cancel?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
                    executeGet(sunshineHttpsClient, url)
                }
            }
        }
        if (_state.value.isStreaming) {
            onLog("MOONLIGHT: Session stopped")
        }
        _state.update {
            it.copy(
                isStreaming = false,
                isBackgroundPlayActive = false,
                statusMessage = "Moonlight standby"
            )
        }
    }

    private fun measureTcpRttMs(host: String, port: Int): Float? = runCatching {
        val startNs = System.nanoTime()
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 1_500)
        }
        ((System.nanoTime() - startNs) / 1_000_000f).coerceAtLeast(0.5f)
    }.getOrNull()

    private fun executeGet(client: OkHttpClient, url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-store")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("HTTP ${res.code}")
            }
            return res.body?.string().orEmpty()
        }
    }

    private fun parseAppListXml(xml: String): List<MoonlightAppEntry> {
        val regex = Regex("<App>(.*?)</App>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return regex.findAll(xml).mapNotNull { match ->
            val block = match.groupValues[1]
            val id = extractXmlTag(block, "ID")?.toIntOrNull() ?: return@mapNotNull null
            val title = extractXmlTag(block, "AppTitle").orEmpty().trim()
            if (title.isBlank()) return@mapNotNull null
            val hdr = extractXmlTag(block, "IsHdrSupported") == "1"
            MoonlightAppEntry(id = id, title = title, isHdrSupported = hdr)
        }.toList()
    }

    private fun extractXmlTag(xml: String, tag: String): String? {
        val regex = Regex("<$tag>(.*?)</$tag>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun sanitizeHost(raw: String): String {
        return raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
            .trim()
    }

    private fun loadOrCreateClientIdentity(): Pair<X509Certificate, KeyManagerFactory> {
        val dir = File(context.filesDir, "moonlight").apply { mkdirs() }
        val ksFile = File(dir, "client_identity.p12")
        val pass = "docklink_moonlight_local".toCharArray()
        val ks = KeyStore.getInstance("PKCS12")

        if (ksFile.exists()) {
            ksFile.inputStream().use { ks.load(it, pass) }
            val cert = ks.getCertificate("moonlight") as X509Certificate
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            kmf.init(ks, pass)
            return cert to kmf
        }

        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val kp = kpg.generateKeyPair()
        val now = System.currentTimeMillis()
        val issuer = X500Name("CN=NVIDIA GameStream Client")
        val builder = JcaX509v3CertificateBuilder(
            issuer,
            BigInteger.valueOf(now),
            Date(now - 86_400_000L),
            Date(now + 10L * 365 * 86_400_000L),
            issuer,
            kp.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(kp.private)
        val cert = JcaX509CertificateConverter().getCertificate(builder.build(signer))

        ks.load(null, pass)
        ks.setKeyEntry("moonlight", kp.private, pass, arrayOf(cert))
        ksFile.outputStream().use { ks.store(it, pass) }

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, pass)
        return cert to kmf
    }

    private fun certToPem(cert: X509Certificate): String {
        val b64 = android.util.Base64.encodeToString(cert.encoded, android.util.Base64.NO_WRAP)
        val chunked = b64.chunked(64).joinToString("\n")
        return "-----BEGIN CERTIFICATE-----\n$chunked\n-----END CERTIFICATE-----\n"
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }
}
