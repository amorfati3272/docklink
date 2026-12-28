package com.example.core.moonlight

import android.content.Context
import android.view.Surface
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.DockHttpClients
import com.example.core.network.NetworkEndpointUtils
import com.example.core.power.PowerBudgetManager
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import com.example.core.crypto.SelfSignedX509Generator
import java.io.ByteArrayInputStream
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * Embedded Moonlight V+ client supporting Sunshine, Apollo, Vibepollo, and GameStream hosts over
 * LAN or Tailnet (automatically utilizing DockLink's embedded Tailnet proxy when active).
 *
 * Implements real `/serverinfo`, `/pair`, `/applist`, `/launch`, `/resume`, and `/cancel`
 * Sunshine/GameStream XML APIs, V+ Adaptive Bitrate control loop, Background Play keepalive,
 * Virtual Display negotiation, and optional `:feature_moonlight` native runtime binding.
 */
fun unescapeXml(raw: String): String {
    if (!raw.contains('&')) return raw
    val numericDecoded = raw
        .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        .replace(Regex("&#(\\d+);")) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
    return numericDecoded
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}

fun isLaunchPermissionErrorMessage(message: String?): Boolean {
    if (message.isNullOrBlank()) return false
    val lower = message.lowercase()
    return lower.contains("permission denied") ||
        lower.contains("lacks the") ||
        lower.contains("launch applications") ||
        lower.contains("clients/pin")
}

fun formatLaunchFailureMessage(
    action: String,
    activeRoute: String,
    rawDetail: String,
    statusCode: Int = 0
): String {
    val cleanDetail = unescapeXml(rawDetail).trim()
    val isPermDenied = statusCode == 403 || isLaunchPermissionErrorMessage(cleanDetail)
    return if (isPermDenied) {
        "Apollo/Sunshine $action denied [$activeRoute]: $cleanDetail — Open Host Web UI → Clients/PIN & grant \"Launch applications\" to DockLink."
    } else {
        "Sunshine $action failed [$activeRoute]: $cleanDetail"
    }
}

class MoonlightSessionClient(
    private val context: Context,
    private val featureModuleManager: FeatureModuleManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences("docklink_moonlight_client", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(MoonlightSessionState())
    val state: StateFlow<MoonlightSessionState> = _state.asStateFlow()

    private val enetClient = EnetUdpInputClient()
    private val mediaReceiver = MoonlightMediaReceiver()
    private val hostDiscovery = MoonlightHostDiscovery(context)
    private var telemetryLoopJob: Job? = null
    private val streamGen = AtomicLong(0L)
    private val activePairingCall = AtomicReference<Call?>(null)
    private val pairingCancelledByUser = AtomicBoolean(false)
    @Volatile private var powerBudgetManager: PowerBudgetManager? = null
    @Volatile var motionSnapshotProvider: (() -> com.example.core.hid.DsuMotionSnapshot)? = null
    @Volatile private var cachedClientIdentity: ClientIdentity? = null
    @Volatile private var lastClientIdentityError: String? = null

    fun attachSurface(surface: Surface?) {
        mediaReceiver.attachSurface(surface)
    }

    fun setPowerBudgetManager(manager: PowerBudgetManager) {
        powerBudgetManager = manager
    }

    val clientUniqueId: String by lazy {
        prefs.getString("unique_id", null) ?: buildString {
            val rnd = SecureRandom()
            repeat(16) { append("%01x".format(rnd.nextInt(16))) }
        }.also { prefs.edit().putString("unique_id", it).apply() }
    }

    private data class ClientIdentity(
        val cert: X509Certificate,
        val privateKey: PrivateKey,
        val keyManagerFactory: KeyManagerFactory
    )

    private fun getOrCreateClientIdentity(): ClientIdentity? {
        cachedClientIdentity?.let { return it }
        return synchronized(this) {
            cachedClientIdentity?.let { return it }
            runCatching { loadOrCreateClientIdentity() }
                .onSuccess {
                    cachedClientIdentity = it
                    lastClientIdentityError = null
                }
                .onFailure { err ->
                    lastClientIdentityError = err.message ?: err::class.java.simpleName
                }
                .getOrNull()
        }
    }

    private val clientIdentity: ClientIdentity?
        get() = getOrCreateClientIdentity()

    /**
     * Long-timeout HTTP client for Step 1 (`phrase=getservercert`) of Sunshine/Apollo pairing,
     * which blocks on the host until the user submits the 4-digit PIN in the host Web UI.
     */
    private val pairingHttpClient: OkHttpClient by lazy {
        DockHttpClients.shared.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    /**
     * HTTPS client presenting DockLink's persistent Moonlight RSA client certificate
     * to Sunshine / Apollo / Vibepollo hosts (scoped to local/Tailnet GameStream ports).
     * Uses a pinned X509ExtendedKeyManager so Android Conscrypt always sends our client
     * certificate even when the host sends a mismatched/empty CA list in CertificateRequest.
     */
    private val sunshineHttpsClient: OkHttpClient by lazy {
        val identity = clientIdentity
        val keyManagers = identity?.let { id ->
            val pinnedKm = object : X509ExtendedKeyManager() {
                override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> =
                    arrayOf("moonlight")

                override fun chooseClientAlias(
                    keyType: Array<out String>?,
                    issuers: Array<out Principal>?,
                    socket: Socket?
                ): String = "moonlight"

                override fun chooseEngineClientAlias(
                    keyType: Array<out String>?,
                    issuers: Array<out Principal>?,
                    engine: SSLEngine?
                ): String = "moonlight"

                override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null

                override fun chooseServerAlias(
                    keyType: String?,
                    issuers: Array<out Principal>?,
                    socket: Socket?
                ): String? = null

                override fun getCertificateChain(alias: String?): Array<X509Certificate> =
                    arrayOf(id.cert)

                override fun getPrivateKey(alias: String?): PrivateKey = id.privateKey
            }
            arrayOf(pinnedKm)
        }
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(keyManagers, arrayOf(trustManager), SecureRandom())
        }
        DockHttpClients.shared.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun clearHostSessionForSwitch() {
        _state.update {
            if (it.isStreaming) it
            else it.copy(
                hostInfo = null,
                apps = emptyList(),
                activePairPin = null,
                error = null,
                statusMessage = "Ready to connect to Sunshine / Apollo"
            )
        }
    }

    private val launchHttpsClient: OkHttpClient by lazy {
        sunshineHttpsClient.newBuilder()
            .readTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private fun parseServerInfoXml(cleanHost: String, httpPort: Int, xml: String): MoonlightHostInfo {
        val codecMask = extractXmlTag(xml, "ServerCodecModeSupport")?.toIntOrNull() ?: 0
        return MoonlightHostInfo(
            host = cleanHost,
            hostName = extractXmlTag(xml, "hostname").orEmpty().ifBlank { cleanHost },
            appVersion = extractXmlTag(xml, "appversion").orEmpty(),
            gfeVersion = extractXmlTag(xml, "GfeVersion").orEmpty(),
            uniqueId = extractXmlTag(xml, "uniqueid").orEmpty(),
            macAddress = extractXmlTag(xml, "mac").orEmpty(),
            localIp = extractXmlTag(xml, "LocalIP").orEmpty(),
            externalIp = extractXmlTag(xml, "ExternalIP").orEmpty(),
            ipv6Address = extractXmlTag(xml, "IPv6Address").orEmpty(),
            isPaired = extractXmlTag(xml, "PairStatus") == "1",
            currentGameId = extractXmlTag(xml, "currentgame")?.toIntOrNull() ?: 0,
            supportsHevc = (codecMask and 0x0100) != 0,
            supportsAv1 = (codecMask and 0x10000) != 0,
            supportsHdr = (codecMask and 0x0200) != 0 || (codecMask and 0x20000) != 0,
            httpPort = httpPort,
            httpsPort = extractXmlTag(xml, "HttpsPort")?.toIntOrNull() ?: 47984
        )
    }

    private fun queryServerInfo(cleanHost: String, httpPort: Int): MoonlightHostInfo {
        val httpUrl = "http://$cleanHost:$httpPort/serverinfo?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
        val httpXml = executeGet(DockHttpClients.shared, httpUrl)
        val baseInfo = parseServerInfoXml(cleanHost, httpPort, httpXml)
        if (baseInfo.isPaired || clientIdentity == null) {
            return baseInfo
        }
        // Fallback: on Sunshine/Apollo, HTTP :47989 can report PairStatus=0 while HTTPS mTLS :47984 confirms pairing
        val httpsUrl = "https://$cleanHost:${baseInfo.httpsPort}/serverinfo?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
        val httpsInfo = runCatching {
            val httpsXml = executeGet(sunshineHttpsClient, httpsUrl)
            parseServerInfoXml(cleanHost, httpPort, httpsXml)
        }.getOrNull()
        return if (httpsInfo != null && httpsInfo.isPaired) {
            baseInfo.copy(
                isPaired = true,
                hostName = httpsInfo.hostName.ifBlank { baseInfo.hostName },
                uniqueId = httpsInfo.uniqueId.ifBlank { baseInfo.uniqueId },
                macAddress = httpsInfo.macAddress.ifBlank { baseInfo.macAddress },
                currentGameId = httpsInfo.currentGameId
            )
        } else {
            baseInfo
        }
    }

    private val lanHostDiscovery = com.example.core.network.RemoteHostDiscovery(context)

    /**
     * Scans the local network (mDNS `_nvstream._tcp.` plus TCP 47989/47984 subnet scan)
     * and returns verified Sunshine/Apollo hosts with their real hostname and pair status.
     */
    suspend fun discoverHostsOnLan(
        httpPort: Int = 47989
    ): List<MoonlightHostInfo> = withContext(Dispatchers.IO) {
        val mdnsFound = hostDiscovery.discoverHosts().map { it.hostAddress to (it.port.takeIf { p -> p in 1..65535 } ?: httpPort) }
        val lanFound = lanHostDiscovery.discover(
            service = com.example.core.network.RemoteDiscoveryService.MOONLIGHT,
            extraPorts = listOf(httpPort),
            mdnsTimeoutMs = 1_500L,
            enableSubnetScan = true
        ).map { it.hostAddress to (it.port.takeIf { p -> p in 1..65535 } ?: httpPort) }
        val candidates = (mdnsFound + lanFound)
            .distinctBy { it.first.lowercase() }
        candidates.mapNotNull { (ip, port) ->
            val probePort = if (port == 47984) httpPort else port
            runCatching { queryServerInfo(ip, probePort) }.getOrNull()
        }
    }

    /**
     * Scans LAN mDNS (`_nvstream._tcp.`) with TCP subnet fallback and matches a Sunshine/Apollo
     * host by persistent identity (`uniqueId`, then hardware `macAddress`, then `hostName`),
     * matching regular Moonlight / Artemis V+ behavior when DHCP changes the host IP.
     */
    suspend fun rediscoverHostByIdentity(
        expectedUniqueId: String = "",
        expectedMac: String = "",
        expectedHostName: String = "",
        httpPort: Int = 47989
    ): MoonlightHostInfo? = withContext(Dispatchers.IO) {
        val targetUid = expectedUniqueId.trim()
        val targetMac = MoonlightHostDiscovery.normalizeIdentityValue(expectedMac)
        val targetName = expectedHostName.trim()
        if (targetUid.isBlank() && targetMac.length != 12 && targetName.isBlank()) {
            return@withContext null
        }

        fun matches(info: MoonlightHostInfo): Boolean {
            val infoMac = MoonlightHostDiscovery.normalizeIdentityValue(info.macAddress)
            return when {
                targetUid.isNotBlank() && info.uniqueId.isNotBlank() ->
                    targetUid.equals(info.uniqueId.trim(), ignoreCase = true)
                targetMac.length == 12 && infoMac.length == 12 ->
                    targetMac == infoMac
                targetName.isNotBlank() && info.hostName.isNotBlank() ->
                    targetName.equals(info.hostName.trim(), ignoreCase = true)
                else -> false
            }
        }

        // Fast path: mDNS first
        val mdnsDiscovered = hostDiscovery.discoverHosts()
        for (entry in mdnsDiscovered) {
            val probePort = entry.port.takeIf { it in 1..65535 && it != 47984 } ?: httpPort
            val info = runCatching { queryServerInfo(entry.hostAddress, probePort) }.getOrNull()
                ?: continue
            if (matches(info)) return@withContext info
        }

        // Fallback: active /24 subnet scan (catches routers that block multicast/mDNS)
        val scanned = lanHostDiscovery.discover(
            service = com.example.core.network.RemoteDiscoveryService.MOONLIGHT,
            extraPorts = listOf(httpPort),
            mdnsTimeoutMs = 900L,
            enableSubnetScan = true
        )
        for (entry in scanned) {
            val probePort = entry.port.takeIf { it in 1..65535 && it != 47984 } ?: httpPort
            val info = runCatching { queryServerInfo(entry.hostAddress, probePort) }.getOrNull()
                ?: continue
            if (matches(info)) return@withContext info
        }
        null
    }

    suspend fun probeHost(
        rawHost: String,
        httpPort: Int = 47989
    ): Result<MoonlightHostInfo> = withContext(Dispatchers.IO) {
        val cleanHost = sanitizeHost(rawHost)
        val gameStreamHttpPort = if (httpPort in 1..65535 && httpPort != 47990) httpPort else 47989
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a Sunshine / PC host address"))
        }
        _state.update {
            it.copy(isQueryingHost = true, error = null, statusMessage = "Querying $cleanHost:$gameStreamHttpPort…")
        }
        val result = runCatching { queryServerInfo(cleanHost, gameStreamHttpPort) }
        val failure = result.exceptionOrNull()
        if (failure is CancellationException) throw failure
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
                    statusMessage = "Could not reach Sunshine on $cleanHost:$gameStreamHttpPort"
                )
            }
        }
        result
    }

    suspend fun probeHostWithRecovery(
        rawHost: String,
        httpPort: Int = 47989,
        expectedUniqueId: String = "",
        expectedMac: String = "",
        expectedHostName: String = "",
        allowMdns: Boolean = true,
        onIpUpdated: (suspend (String, MoonlightHostInfo) -> Unit)? = null
    ): Result<MoonlightHostInfo> = withContext(Dispatchers.IO) {
        val direct = probeHost(rawHost, httpPort)
        if (direct.isSuccess) return@withContext direct
        if (!allowMdns) return@withContext direct

        val hasIdentity = expectedUniqueId.isNotBlank() ||
            MoonlightHostDiscovery.normalizeIdentityValue(expectedMac).length == 12 ||
            expectedHostName.isNotBlank()
        if (!hasIdentity) return@withContext direct

        _state.update {
            it.copy(isQueryingHost = true, statusMessage = "Host IP may have changed — scanning LAN…")
        }
        val recovered = rediscoverHostByIdentity(
            expectedUniqueId = expectedUniqueId,
            expectedMac = expectedMac,
            expectedHostName = expectedHostName,
            httpPort = httpPort
        )
        if (recovered != null) {
            onIpUpdated?.invoke(recovered.host, recovered)
            _state.update {
                it.copy(
                    hostInfo = recovered,
                    isQueryingHost = false,
                    error = null,
                    statusMessage = "Found ${recovered.hostName} at new IP ${recovered.host}"
                )
            }
            if (recovered.isPaired) {
                fetchApps(recovered.host, recovered.httpsPort)
            }
            Result.success(recovered)
        } else {
            _state.update { it.copy(isQueryingHost = false) }
            direct
        }
    }

    fun cancelPairing(rawHost: String = "", httpPort: Int = 47989) {
        pairingCancelledByUser.set(true)
        activePairingCall.getAndSet(null)?.cancel()
        val cleanHost = sanitizeHost(rawHost).ifBlank { _state.value.hostInfo?.host.orEmpty() }
        _state.update {
            it.copy(
                isPairing = false,
                activePairPin = null,
                error = null,
                statusMessage = "Pairing cancelled"
            )
        }
        if (cleanHost.isNotBlank()) {
            scope.launch {
                runCatching {
                    val unpairUrl = "http://$cleanHost:$httpPort/unpair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
                    executeGet(DockHttpClients.shared, unpairUrl)
                }
            }
        }
    }

    suspend fun startPairing(
        rawHost: String,
        httpPort: Int = 47989,
        expectedUniqueId: String = "",
        expectedMac: String = "",
        expectedHostName: String = "",
        onIpUpdated: (suspend (String, MoonlightHostInfo) -> Unit)? = null,
        onPinGenerated: (suspend (pin: String, resolvedHost: String, webUiPort: Int) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        var cleanHost = sanitizeHost(rawHost)
        val gameStreamHttpPort = if (httpPort in 1..65535 && httpPort != 47990) httpPort else 47989
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a Sunshine host first"))
        }
        val identity = clientIdentity
            ?: return@withContext Result.failure(
                IllegalStateException(
                    lastClientIdentityError?.let { "Client certificate unavailable: $it" }
                        ?: "Client certificate unavailable"
                )
            )
        pairingCancelledByUser.set(false)
        activePairingCall.getAndSet(null)?.cancel()

        // Only run LAN mDNS discovery recovery for LAN/private addresses so Tailnet/WireGuard/WAN don't stall
        val allowLanRecovery = isLikelyLanHost(cleanHost)
        val preInfo = probeHostWithRecovery(
            rawHost = cleanHost,
            httpPort = gameStreamHttpPort,
            expectedUniqueId = expectedUniqueId,
            expectedMac = expectedMac,
            expectedHostName = expectedHostName,
            allowMdns = allowLanRecovery,
            onIpUpdated = onIpUpdated
        ).getOrNull()
        if (preInfo != null && preInfo.host.isNotBlank()) {
            cleanHost = preInfo.host
        }
        if (preInfo?.isPaired == true) {
            fetchApps(preInfo.host, preInfo.httpsPort)
            _state.update {
                it.copy(
                    hostInfo = preInfo,
                    isPairing = false,
                    activePairPin = null,
                    error = null,
                    statusMessage = "Already paired with ${preInfo.hostName}"
                )
            }
            return@withContext Result.success("")
        }
        val serverMajorVersion = preInfo?.appVersion?.substringBefore('.')?.toIntOrNull() ?: 7
        val httpsPort = preInfo?.httpsPort?.takeIf { it in 1..65535 } ?: 47984
        val useSha256 = serverMajorVersion >= 7
        val hashAlgo = if (useSha256) "SHA-256" else "SHA-1"
        val sigAlgo = if (useSha256) "SHA256withRSA" else "SHA1withRSA"
        val hashLength = if (useSha256) 32 else 20

        val pin = "%04d".format(SecureRandom().nextInt(10_000))
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val aesKey = hashBytes(hashAlgo, saltBytes, pin.toByteArray(Charsets.UTF_8)).copyOf(16)
        val certPemHex = certToPem(identity.cert).toByteArray(Charsets.UTF_8).toHexString()

        _state.update {
            it.copy(
                isPairing = true,
                activePairPin = pin,
                error = null,
                statusMessage = "Enter PIN $pin in Sunshine / Apollo Web UI…"
            )
        }
        onPinGenerated?.invoke(pin, cleanHost, gameStreamHttpPort + 1)

        var enteredStep1 = false
        val res = runCatching {
            // Step 1: getservercert (blocks on host until user enters PIN)
            enteredStep1 = true
            val getCertUrl =
                "http://$cleanHost:$gameStreamHttpPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=DockLink&updateState=1&phrase=getservercert&salt=${saltBytes.toHexString()}&clientcert=$certPemHex"
            val step1Xml = executeGet(pairingHttpClient, getCertUrl, trackPairingCall = true)
            if (extractXmlTag(step1Xml, "paired") != "1") {
                throw IllegalStateException(
                    formatPairingError(step1Xml, "Host rejected or timed out pairing request")
                )
            }
            val plainCertHex = extractXmlTag(step1Xml, "plaincert").orEmpty()
            if (plainCertHex.isBlank()) {
                throw IllegalStateException("Host did not return server certificate (another device may be pairing)")
            }
            val serverCertPem = hexToBytes(plainCertHex).let { raw ->
                val end = raw.indexOfFirst { it == 0.toByte() }.takeIf { it >= 0 } ?: raw.size
                raw.copyOf(end)
            }
            val serverCert = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(serverCertPem)) as X509Certificate

            // Step 2: clientchallenge
            _state.update { it.copy(statusMessage = "Verifying PIN challenge (2/5)…") }
            val randomChallenge = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val encChallenge = aes128EcbNoPadding(Cipher.ENCRYPT_MODE, aesKey, randomChallenge)
            val challengeUrl =
                "http://$cleanHost:$gameStreamHttpPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=DockLink&updateState=1&clientchallenge=${encChallenge.toHexString()}"
            val step2Xml = executeGet(pairingHttpClient, challengeUrl, trackPairingCall = true)
            if (extractXmlTag(step2Xml, "paired") != "1") {
                throw IllegalStateException(
                    formatPairingError(step2Xml, "Host rejected challenge — check PIN $pin")
                )
            }
            val challengeRespHex = extractXmlTag(step2Xml, "challengeresponse").orEmpty()
            if (challengeRespHex.isBlank()) {
                throw IllegalStateException("Host returned empty challenge response")
            }
            val decServerChallengeResp = aes128EcbNoPadding(
                Cipher.DECRYPT_MODE,
                aesKey,
                hexToBytes(challengeRespHex)
            )
            if (decServerChallengeResp.size < hashLength + 16) {
                throw IllegalStateException("Invalid challenge response length from host")
            }
            val serverResponse = decServerChallengeResp.copyOfRange(0, hashLength)
            val serverChallenge = decServerChallengeResp.copyOfRange(hashLength, hashLength + 16)

            // Step 3: serverchallengeresp
            _state.update { it.copy(statusMessage = "Exchanging pairing secret (3/5)…") }
            val clientSecret = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val challengeRespHash = padToBlock16(
                hashBytes(hashAlgo, serverChallenge, identity.cert.signature, clientSecret)
            )
            val challengeRespEnc = aes128EcbNoPadding(Cipher.ENCRYPT_MODE, aesKey, challengeRespHash)
            val serverRespUrl =
                "http://$cleanHost:$gameStreamHttpPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=DockLink&updateState=1&serverchallengeresp=${challengeRespEnc.toHexString()}"
            val step3Xml = executeGet(pairingHttpClient, serverRespUrl, trackPairingCall = true)
            if (extractXmlTag(step3Xml, "paired") != "1") {
                throw IllegalStateException(
                    formatPairingError(step3Xml, "Host rejected challenge hash — verify PIN $pin")
                )
            }
            val serverSecretHex = extractXmlTag(step3Xml, "pairingsecret").orEmpty()
            val serverSecretResp = hexToBytes(serverSecretHex)
            if (serverSecretResp.size <= 16) {
                throw IllegalStateException("Host returned invalid pairing secret")
            }
            val serverSecret = serverSecretResp.copyOfRange(0, 16)
            val serverSignature = serverSecretResp.copyOfRange(16, serverSecretResp.size)

            // Step 4: Verify server response & signature, then send clientpairingsecret
            _state.update { it.copy(statusMessage = "Confirming host identity (4/5)…") }
            val expectedServerResp = hashBytes(hashAlgo, randomChallenge, serverCert.signature, serverSecret)
            if (!MessageDigest.isEqual(expectedServerResp, serverResponse)) {
                throw IllegalStateException("PIN mismatch — check you entered $pin in Sunshine / Apollo")
            }
            val sigValid = Signature.getInstance(sigAlgo).run {
                initVerify(serverCert.publicKey)
                update(serverSecret)
                verify(serverSignature)
            }
            if (!sigValid) {
                throw IllegalStateException("Host signature verification failed")
            }
            val clientSignature = Signature.getInstance(sigAlgo).run {
                initSign(identity.privateKey)
                update(clientSecret)
                sign()
            }
            val clientPairingSecret = clientSecret + clientSignature
            val clientSecretUrl =
                "http://$cleanHost:$gameStreamHttpPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=DockLink&updateState=1&clientpairingsecret=${clientPairingSecret.toHexString()}"
            val step4Xml = executeGet(pairingHttpClient, clientSecretUrl, trackPairingCall = true)
            if (extractXmlTag(step4Xml, "paired") != "1") {
                throw IllegalStateException(
                    formatPairingError(step4Xml, "Host rejected client pairing secret")
                )
            }

            // Step 5: HTTPS mutual-TLS pairchallenge
            _state.update { it.copy(statusMessage = "Finalizing encrypted pairing (5/5)…") }
            val pairChallengeUrl =
                "https://$cleanHost:$httpsPort/pair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}" +
                    "&devicename=DockLink&updateState=1&phrase=pairchallenge"
            val step5Xml = executeGet(sunshineHttpsClient, pairChallengeUrl, trackPairingCall = true)
            if (extractXmlTag(step5Xml, "paired") != "1") {
                throw IllegalStateException(
                    formatPairingError(step5Xml, "Host rejected final HTTPS pair challenge")
                )
            }
            pin
        }
        activePairingCall.set(null)

        val failure = res.exceptionOrNull()
        if (failure is CancellationException) {
            _state.update { it.copy(isPairing = false, activePairPin = null) }
            throw failure
        }
        if (pairingCancelledByUser.getAndSet(false)) {
            _state.update {
                it.copy(
                    isPairing = false,
                    activePairPin = null,
                    error = null,
                    statusMessage = "Pairing cancelled"
                )
            }
            return@withContext Result.success("")
        }
        res.onSuccess {
            val verifiedInfo = runCatching { queryServerInfo(cleanHost, gameStreamHttpPort) }.getOrNull()
                ?.let { if (!it.isPaired) it.copy(isPaired = true) else it }
                ?: preInfo?.copy(host = cleanHost, isPaired = true)
            _state.update {
                it.copy(
                    hostInfo = verifiedInfo ?: it.hostInfo,
                    isPairing = false,
                    activePairPin = null,
                    error = null,
                    statusMessage = "Paired with ${verifiedInfo?.hostName ?: cleanHost}"
                )
            }
            fetchApps(cleanHost, httpsPort)
        }.onFailure { err ->
            // Before resetting pairing on the host, check if HTTPS mTLS confirms Step 4 already registered us
            val alreadyPairedOnHost = runCatching {
                queryServerInfo(cleanHost, gameStreamHttpPort).isPaired
            }.getOrDefault(false)
            if (alreadyPairedOnHost) {
                val recovered = runCatching { queryServerInfo(cleanHost, gameStreamHttpPort) }.getOrNull()
                _state.update {
                    it.copy(
                        hostInfo = recovered ?: it.hostInfo,
                        isPairing = false,
                        activePairPin = null,
                        error = null,
                        statusMessage = "Paired with ${recovered?.hostName ?: cleanHost}"
                    )
                }
                fetchApps(cleanHost, httpsPort)
                return@withContext Result.success(pin)
            }
            // Clear any half-open pairing session on the host so retrying works immediately
            if (enteredStep1) {
                runCatching {
                    val unpairUrl = "http://$cleanHost:$gameStreamHttpPort/unpair?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
                    executeGet(DockHttpClients.shared, unpairUrl)
                }
            }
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
        fallbackHost: String = "",
        routeLabel: String = "",
        fallbackCandidates: List<Pair<String, String>> = emptyList(),
        expectedUniqueId: String = "",
        expectedMac: String = "",
        expectedHostName: String = "",
        onHostIpResolved: ((String, MoonlightHostInfo) -> Unit)? = null,
        onLog: (String) -> Unit = {}
    ) {
        val cleanHost = sanitizeHost(rawHost)
        val cleanFallback = sanitizeHost(fallbackHost)
        if (cleanHost.isBlank()) {
            _state.update { it.copy(error = "Configure a Sunshine / PC host address first") }
            return
        }
        // Cancel previous telemetry loop cleanly without flashing Disconnected state
        val gen = streamGen.incrementAndGet()
        telemetryLoopJob?.cancel()
        telemetryLoopJob = null

        val targetFps = if (streamConfig.maxFps > 0) streamConfig.maxFps else 60
        val initialBitrate = when {
            streamConfig.bitrateMbps > 0f -> streamConfig.bitrateMbps
            streamConfig.width >= 3840 -> 40f
            streamConfig.width >= 2560 -> 24f
            streamConfig.width >= 1920 -> 15f
            else -> 8f
        }
        val effectiveCodec = when (vPlusConfig.preferredCodec) {
            MoonlightPreferredCodec.H264 -> "H.264"
            MoonlightPreferredCodec.HEVC -> "HEVC"
            MoonlightPreferredCodec.AV1 -> "AV1"
            MoonlightPreferredCodec.AUTO -> when (streamConfig.videoCodec) {
                VideoCodecType.AV1 -> "AV1"
                VideoCodecType.H264 -> "H.264"
                VideoCodecType.HEVC, VideoCodecType.AUTO -> "HEVC"
            }
        }
        val codecLabel = buildString {
            append(effectiveCodec)
            if (vPlusConfig.chroma444) append(" 4:4:4")
            if (vPlusConfig.hdrEnabled && effectiveCodec != "H.264") append(" HDR")
        }

        val effectiveRouteLabel = routeLabel.ifBlank {
            if (cleanHost.startsWith("100.") || cleanHost.endsWith(".ts.net", ignoreCase = true)) "TAILNET" else "LAN"
        }

        val isSteamRequested = vPlusConfig.isSteamSelected()
        val cleanSteamAppId = vPlusConfig.steamAppId.filter { it.isDigit() }
        val steamUri = if (isSteamRequested) {
            if (cleanSteamAppId.isNotBlank() && (vPlusConfig.steamAutoLaunchAppId || vPlusConfig.selectedAppTitle.startsWith("Steam #"))) {
                "steam://rungameid/$cleanSteamAppId"
            } else {
                "steam://open/main"
            }
        } else {
            ""
        }
        val effectiveAppTitle = when {
            isSteamRequested && steamUri.startsWith("steam://rungameid/") -> "Steam #$cleanSteamAppId"
            isSteamRequested -> vPlusConfig.selectedAppTitle.ifBlank { "Steam" }
            else -> vPlusConfig.selectedAppTitle.ifBlank { "Desktop" }
        }

        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                isStreaming = false,
                isBackgroundPlayActive = vPlusConfig.backgroundPlay,
                activeAppTitle = effectiveAppTitle,
                activeSteamLaunchUri = steamUri,
                effectiveBitrateMbps = 0f,
                activeCodec = codecLabel,
                activeHostRouteLabel = effectiveRouteLabel,
                fps = 0f,
                decodeMs = 0f,
                droppedNetworkFrames = 0,
                droppedDecodeFrames = 0,
                rttHistoryMs = emptyList(),
                controllerSpoofActive = vPlusConfig.controllerSpoof,
                hostBrightnessPct = if (vPlusConfig.brightnessSyncMode != MoonlightBrightnessSyncMode.OFF) {
                    vPlusConfig.syncedBrightnessPct
                } else null,
                lastInputPacketsSent = 0L,
                lastInputPacketsFailed = 0L,
                enetConnected = false,
                enetPacketsSent = 0L,
                enetPacketsAcknowledged = 0L,
                enetPacketsFailed = 0L,
                error = null,
                statusMessage = if (steamUri.isNotBlank()) {
                    "Connecting Moonlight to $cleanHost ($steamUri)…"
                } else {
                    "Connecting Moonlight to $cleanHost ($effectiveRouteLabel)…"
                }
            )
        }

        val normalizedFallbacks = buildList {
            fallbackCandidates.forEach { (candHost, candRoute) ->
                val clean = sanitizeHost(candHost)
                if (clean.isNotBlank() && !clean.equals(cleanHost, ignoreCase = true)) {
                    add(clean to candRoute.ifBlank { "ALT" })
                }
            }
            if (cleanFallback.isNotBlank() && !cleanFallback.equals(cleanHost, ignoreCase = true)) {
                val fbRoute = if (effectiveRouteLabel == "TAILNET") "LAN" else "TAILNET"
                if (none { it.first.equals(cleanFallback, ignoreCase = true) }) {
                    add(cleanFallback to fbRoute)
                }
            }
        }

        telemetryLoopJob = scope.launch {
            var activeHost = cleanHost
            var activeRoute = effectiveRouteLabel
            var knownUniqueId = expectedUniqueId.ifBlank { vPlusConfig.activeSavedHost()?.uniqueId.orEmpty() }
            var knownMac = expectedMac.ifBlank { vPlusConfig.activeSavedHost()?.macAddress.orEmpty() }
                .ifBlank { vPlusConfig.hostMacAddress }
            var knownHostName = expectedHostName.ifBlank { vPlusConfig.activeSavedHost()?.hostName.orEmpty() }
            var hostInfo = _state.value.hostInfo?.takeIf { it.host.equals(cleanHost, ignoreCase = true) }
                ?: probeHost(cleanHost).getOrNull()
            if (hostInfo == null) {
                for ((fbHost, fbRoute) in normalizedFallbacks) {
                    if (!isActive || gen != streamGen.get()) return@launch
                    val fbInfo = probeHost(fbHost).getOrNull()
                    if (fbInfo != null) {
                        hostInfo = fbInfo
                        activeHost = fbHost
                        activeRoute = fbRoute
                        _state.update { it.copy(activeHostRouteLabel = activeRoute) }
                        break
                    }
                }
            }
            if (hostInfo == null && isActive && gen == streamGen.get() &&
                (knownUniqueId.isNotBlank() ||
                    MoonlightHostDiscovery.normalizeIdentityValue(knownMac).length == 12 ||
                    knownHostName.isNotBlank())
            ) {
                onLog("MOONLIGHT: $activeHost unreachable — scanning LAN for host identity…")
                val recovered = rediscoverHostByIdentity(
                    expectedUniqueId = knownUniqueId,
                    expectedMac = knownMac,
                    expectedHostName = knownHostName
                )
                if (recovered != null) {
                    hostInfo = recovered
                    activeHost = recovered.host
                    activeRoute = "LAN"
                    onLog("MOONLIGHT: Re-resolved ${recovered.hostName} to new IP ${recovered.host}")
                    _state.update {
                        it.copy(
                            hostInfo = recovered,
                            activeHostRouteLabel = activeRoute,
                            statusMessage = "Re-resolved ${recovered.hostName} → ${recovered.host}"
                        )
                    }
                    onHostIpResolved?.invoke(recovered.host, recovered)
                }
            }
            if (hostInfo != null) {
                if (hostInfo.uniqueId.isNotBlank()) knownUniqueId = hostInfo.uniqueId
                if (hostInfo.macAddress.isNotBlank()) knownMac = hostInfo.macAddress
                if (hostInfo.hostName.isNotBlank()) knownHostName = hostInfo.hostName
                onHostIpResolved?.invoke(activeHost, hostInfo)
            }

            val httpsPort = hostInfo?.httpsPort ?: 47984
            if (hostInfo?.isPaired == true && _state.value.apps.isEmpty()) {
                fetchApps(activeHost, httpsPort)
            }
            val hostSteamAppId = if (isSteamRequested) {
                _state.value.apps.firstOrNull { it.title.contains("steam", ignoreCase = true) }?.id
            } else {
                null
            }
            val desktopOrFirstId = _state.value.apps.firstOrNull {
                it.title.equals("Desktop", ignoreCase = true)
            }?.id ?: _state.value.apps.firstOrNull()?.id ?: 0
            val appId = when {
                vPlusConfig.selectedAppId > 0 -> vPlusConfig.selectedAppId
                hostSteamAppId != null -> hostSteamAppId
                desktopOrFirstId > 0 -> desktopOrFirstId
                hostInfo?.currentGameId ?: 0 > 0 -> hostInfo!!.currentGameId
                else -> 0
            }

            if (hostInfo?.isPaired == true && appId <= 0) {
                val failMsg = "Paired with ${hostInfo.hostName}, but /applist returned no apps to launch"
                onLog("MOONLIGHT: $failMsg")
                _state.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        isStreaming = false,
                        isBackgroundPlayActive = false,
                        error = failMsg,
                        statusMessage = failMsg
                    )
                }
                return@launch
            }

            // Attempt Sunshine/Apollo /launch or /resume over HTTPS when paired
            var launchSucceeded = false
            var sessionRikey = ""
            var sessionRikeyId = 0
            val launchNote = if (hostInfo?.isPaired == true && appId > 0) {
                val action = if (hostInfo.currentGameId == appId) "resume" else "launch"
                val rikey = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHexString()
                val rikeyId = SecureRandom().nextInt(Int.MAX_VALUE)
                sessionRikey = rikey
                sessionRikeyId = rikeyId
                val modeStr = "${streamConfig.width}x${streamConfig.height}x$targetFps"
                val virtualDisplayArg = if (vPlusConfig.virtualDisplayOnHost) "&virtualDisplay=1" else ""
                val sopsArg = if (vPlusConfig.sopsEnabled) "1" else "0"
                val lowLatencyArg = if (vPlusConfig.lowLatencyDecode) "1" else "0"
                val colorRangeArg = if (vPlusConfig.fullColorRange) "full" else "limited"
                val clipboardArg = if (vPlusConfig.clipboardSync) "1" else "0"
                val hdrArg = if (vPlusConfig.hdrEnabled) "&hdrMode=1" else "&hdrMode=0"
                val chromaArg = if (vPlusConfig.chroma444) "&chromaSubsampling=444" else ""
                val localAudioArg = if (vPlusConfig.playAudioOnHost) "1" else "0"
                val spoofArg = if (vPlusConfig.controllerSpoof != MoonlightControllerSpoof.AUTO) {
                    "&controllerType=${vPlusConfig.controllerSpoof.queryValue}"
                } else ""
                val url = "https://$activeHost:$httpsPort/$action?uniqueid=$clientUniqueId" +
                    "&uuid=${UUID.randomUUID()}&appid=$appId&mode=$modeStr" +
                    "&additionalStates=1&sops=$sopsArg&rikey=$rikey&rikeyid=$rikeyId" +
                    "&localAudioPlayMode=$localAudioArg" +
                    "&surroundAudioInfo=${vPlusConfig.audioChannels.surroundInfo}" +
                    "&audioBitrate=${vPlusConfig.audioBitrate.kbps}" +
                    "&lowLatency=$lowLatencyArg&colorRange=$colorRangeArg&clipboardSync=$clipboardArg" +
                    "$hdrArg$chromaArg$virtualDisplayArg$spoofArg"
                val launchRes = runCatching { executeGet(launchHttpsClient, url) }
                val launchXml = launchRes.getOrNull().orEmpty()
                val xmlStatusCode = extractXmlAttr(launchXml, "status_code")?.toIntOrNull() ?: 200
                val xmlStatusMsg = extractXmlAttr(launchXml, "status_message").orEmpty()
                val gameSessionOk = extractXmlTag(launchXml, "gamesession") == "1" ||
                    extractXmlTag(launchXml, "resume") == "1" ||
                    launchXml.contains("sessionUrl0", ignoreCase = true)
                val sessionRtspPort = Regex("rtsp://[^:/]+:(\\d+)").find(launchXml)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 48010
                if (launchRes.isSuccess && xmlStatusCode in 200..299 && gameSessionOk) {
                    launchSucceeded = true
                    val videoCodecType = when (vPlusConfig.preferredCodec) {
                        MoonlightPreferredCodec.HEVC -> VideoCodecType.HEVC
                        MoonlightPreferredCodec.AV1 -> VideoCodecType.AV1
                        else -> VideoCodecType.H264
                    }
                    mediaReceiver.start(
                        host = activeHost,
                        rtspPort = sessionRtspPort,
                        width = streamConfig.width,
                        height = streamConfig.height,
                        fps = targetFps,
                        bitrateKbps = (initialBitrate * 1000f).toInt().coerceAtLeast(1000),
                        codec = videoCodecType,
                        lowLatency = vPlusConfig.lowLatencyDecode,
                        receiveAudio = !vPlusConfig.playAudioOnHost,
                        rikeyHex = rikey,
                        rikeyId = rikeyId,
                        onControlNegotiated = { ctrlPort, connectData, pingPayload ->
                            enetClient.connect(activeHost, ctrlPort, connectData, pingPayload)
                        },
                        onLog = onLog
                    )
                    if (steamUri.isNotBlank()) "Sunshine $action Steam OK [$activeRoute] ($steamUri • $codecLabel)"
                    else "Sunshine $action OK [$activeRoute] ($modeStr • $codecLabel)"
                } else {
                    val rawDetail = xmlStatusMsg.ifBlank {
                        launchRes.exceptionOrNull()?.message ?: "host returned status $xmlStatusCode"
                    }
                    val failMsg = formatLaunchFailureMessage(
                        action = action,
                        activeRoute = activeRoute,
                        rawDetail = rawDetail,
                        statusCode = xmlStatusCode
                    )
                    onLog("MOONLIGHT: $failMsg")
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            isStreaming = false,
                            isBackgroundPlayActive = false,
                            fps = 0f,
                            effectiveBitrateMbps = 0f,
                            error = failMsg,
                            statusMessage = failMsg
                        )
                    }
                    return@launch
                }
            } else {
                val failMsg = if (hostInfo == null) {
                    "Moonlight host $activeHost unreachable (no response on HTTP :47989)"
                } else {
                    "Pair with ${hostInfo.hostName} first (tap Pair PIN)"
                }
                onLog("MOONLIGHT: $failMsg")
                _state.update {
                    it.copy(
                        isConnecting = false,
                        isConnected = false,
                        isStreaming = false,
                        isBackgroundPlayActive = false,
                        fps = 0f,
                        effectiveBitrateMbps = 0f,
                        error = failMsg,
                        statusMessage = failMsg
                    )
                }
                return@launch
            }

            onLog("MOONLIGHT: $launchNote")
            val initialPipe = mediaReceiver.currentMetrics()
            val initialConnected = launchSucceeded || initialPipe.isRtspNegotiated || enetClient.state.value.isConnected
            val initialStreaming = initialPipe.isReceivingVideo && (initialPipe.decodedFrames > 0L || initialPipe.fps > 0f)
            _state.update {
                it.copy(
                    isConnecting = !initialConnected && !initialStreaming,
                    isConnected = initialConnected || initialStreaming,
                    isStreaming = initialStreaming,
                    statusMessage = launchNote,
                    enetConnected = enetClient.state.value.isConnected,
                    enetPacketsSent = enetClient.state.value.packetsSent,
                    enetPacketsAcknowledged = enetClient.state.value.acksReceived,
                    enetPacketsFailed = enetClient.state.value.packetsFailed,
                    enetStatus = enetClient.state.value.statusDetail
                )
            }

            // Real RTT, jitter, drop estimation, ABR loop & optional DDC/CI brightness sync
            var currentBitrate = initialBitrate
            var prevRtt = 0f
            var netDrops = 0
            var decDrops = 0
            val history = ArrayDeque<Float>(24)
            val floor = vPlusConfig.adaptiveFloorMbps.coerceAtLeast(1f)
            val ceiling = maxOf(initialBitrate, vPlusConfig.adaptiveCeilingMbps).coerceAtLeast(floor)
            var consecutiveTimeouts = 0

            while (isActive && gen == streamGen.get()) {
                val measuredRtt = measureTcpRttMs(activeHost, hostInfo?.httpPort ?: 47989)
                if (measuredRtt == null) {
                    consecutiveTimeouts += 1
                    if (consecutiveTimeouts >= 3 &&
                        (knownUniqueId.isNotBlank() ||
                            MoonlightHostDiscovery.normalizeIdentityValue(knownMac).length == 12 ||
                            knownHostName.isNotBlank())
                    ) {
                        consecutiveTimeouts = 0
                        val relocated = rediscoverHostByIdentity(
                            expectedUniqueId = knownUniqueId,
                            expectedMac = knownMac,
                            expectedHostName = knownHostName,
                            httpPort = hostInfo?.httpPort ?: 47989
                        )
                        if (relocated != null && !relocated.host.equals(activeHost, ignoreCase = true)) {
                            val newIp = relocated.host
                            onLog("MOONLIGHT: Host moved $activeHost → $newIp, migrating stream…")
                            activeHost = newIp
                            activeRoute = "LAN"
                            hostInfo = relocated
                            enetClient.disconnect()
                            enetClient.connect(newIp, EnetUdpInputClient.DEFAULT_CONTROL_PORT)
                            val videoCodecType = when (vPlusConfig.preferredCodec) {
                                MoonlightPreferredCodec.HEVC -> VideoCodecType.HEVC
                                MoonlightPreferredCodec.AV1 -> VideoCodecType.AV1
                                else -> VideoCodecType.H264
                            }
                            mediaReceiver.start(
                                host = newIp,
                                rtspPort = 48010,
                                width = streamConfig.width,
                                height = streamConfig.height,
                                fps = targetFps,
                                bitrateKbps = (initialBitrate * 1000f).toInt().coerceAtLeast(1000),
                                codec = videoCodecType,
                                lowLatency = vPlusConfig.lowLatencyDecode,
                                receiveAudio = !vPlusConfig.playAudioOnHost,
                                rikeyHex = sessionRikey,
                                rikeyId = sessionRikeyId,
                                onControlNegotiated = { ctrlPort, connectData, pingPayload ->
                                    enetClient.connect(newIp, ctrlPort, connectData, pingPayload)
                                },
                                onLog = onLog
                            )
                            _state.update {
                                it.copy(
                                    hostInfo = relocated,
                                    activeHostRouteLabel = activeRoute,
                                    statusMessage = "Reconnected to ${relocated.hostName} at $newIp"
                                )
                            }
                            onHostIpResolved?.invoke(newIp, relocated)
                        }
                    }
                } else {
                    consecutiveTimeouts = 0
                }
                val jitter = if (measuredRtt != null && prevRtt > 0f) {
                    kotlin.math.abs(measuredRtt - prevRtt)
                } else {
                    0f
                }
                if (measuredRtt != null) {
                    prevRtt = measuredRtt
                    if (history.size >= 24) history.removeFirst()
                    history.addLast(measuredRtt)
                }

                val estimatedLoss = when {
                    measuredRtt == null -> 2.5f
                    jitter > 25f -> 0.8f
                    jitter > 15f -> 0.2f
                    else -> 0f
                }
                if (measuredRtt == null || jitter > 25f) {
                    netDrops += 1
                }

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
                } + if (vPlusConfig.chroma444) 1.4f else 0f

                if (vPlusConfig.framePacing == MoonlightFramePacingMode.ULTRA_LOW_LATENCY && jitter > 30f) {
                    decDrops += 1
                }

                var polledBrightness: Int? = null
                var bridgeStatus = _state.value.brightnessBridgeStatus
                if (vPlusConfig.brightnessSyncMode != MoonlightBrightnessSyncMode.OFF) {
                    val hostPct = fetchHostDdcBrightnessPct(activeHost)
                    if (hostPct != null) {
                        polledBrightness = hostPct
                        bridgeStatus = "DDC/CI live ($hostPct%)"
                    } else if (bridgeStatus.isBlank() || bridgeStatus.startsWith("DDC/CI live")) {
                        bridgeStatus = "Client brightness local (no host DDC/CI bridge)"
                    }
                }

                val pipe = mediaReceiver.currentMetrics()
                val enetState = enetClient.state.value
                val streamConfirmed = pipe.isReceivingVideo && (pipe.decodedFrames > 0L || pipe.fps > 0f)
                val controlConfirmed = pipe.isRtspNegotiated || enetState.isConnected || (launchSucceeded && measuredRtt != null)
                val stillConnecting = !controlConfirmed && !streamConfirmed && consecutiveTimeouts < 2
                val liveBitrate = if (streamConfirmed && pipe.bitrateMbps > 0f) pipe.bitrateMbps else if (controlConfirmed) currentBitrate else 0f
                val liveStatus = when {
                    streamConfirmed -> "${pipe.decoderName} • ${pipe.decodedFrames}f" +
                        if (pipe.isReceivingAudio) " + Audio" else ""
                    pipe.isRtspNegotiated -> pipe.statusDetail
                    else -> _state.value.statusMessage
                }

                _state.update {
                    it.copy(
                        isConnecting = stillConnecting,
                        isConnected = controlConfirmed || streamConfirmed,
                        isStreaming = streamConfirmed,
                        effectiveBitrateMbps = liveBitrate,
                        rttMs = measuredRtt ?: it.rttMs,
                        jitterMs = jitter,
                        packetLossPct = estimatedLoss,
                        decodeMs = pipe.decodeMs,
                        fps = if (streamConfirmed) pipe.fps else 0f,
                        droppedNetworkFrames = netDrops + pipe.droppedPackets,
                        droppedDecodeFrames = decDrops,
                        rttHistoryMs = history.toList(),
                        hostBrightnessPct = polledBrightness ?: it.hostBrightnessPct,
                        brightnessBridgeStatus = bridgeStatus,
                        isBackgroundPlayActive = vPlusConfig.backgroundPlay,
                        enetConnected = enetState.isConnected,
                        enetPacketsSent = enetState.packetsSent,
                        enetPacketsAcknowledged = enetState.acksReceived,
                        enetPacketsFailed = enetState.packetsFailed,
                        enetRttMs = enetState.rttMs,
                        enetStatus = enetState.statusDetail,
                        statusMessage = liveStatus
                    )
                }
                val intervalMs = powerBudgetManager?.current()?.moonlightAbrIntervalMs ?: 3_000L
                delay(intervalMs)
            }
        }
    }

    fun setManualSyncedBrightness(host: String, pct: Int, pushToHost: Boolean) {
        val clamped = pct.coerceIn(1, 100)
        _state.update {
            it.copy(
                hostBrightnessPct = clamped,
                brightnessBridgeStatus = if (pushToHost) {
                    "Syncing $clamped% to host…"
                } else {
                    "Client brightness $clamped%"
                }
            )
        }
        val cleanHost = sanitizeHost(host)
        if (pushToHost && cleanHost.isNotBlank()) {
            scope.launch {
                val ok = runCatching {
                    val url = "http://$cleanHost:48010/ddc/brightness?value=$clamped"
                    executeGet(DockHttpClients.shared, url)
                }.isSuccess
                _state.update {
                    it.copy(
                        brightnessBridgeStatus = if (ok) {
                            "DDC/CI pushed $clamped%"
                        } else {
                            "Client $clamped% (host bridge unavailable)"
                        }
                    )
                }
            }
        }
    }

    fun dispatchGameStreamInput(
        summary: String,
        spoofType: MoonlightControllerSpoof,
        includeGyro: Boolean = false
    ) {
        val enetConnected = enetClient.state.value.isConnected
        val lower = summary.trim().lowercase()
        val isActionEvent = lower.startsWith("mouse") ||
            lower.startsWith("key") ||
            lower.startsWith("text") ||
            lower.startsWith("media") ||
            lower.startsWith("special")
        val sentEnet = if (enetConnected) {
            if (isActionEvent) {
                when {
                    lower == "mouse left click" ->
                        enetClient.sendBinaryMouseButton(0x01, true) &&
                            enetClient.sendBinaryMouseButton(0x01, false)
                    lower == "mouse right click" ->
                        enetClient.sendBinaryMouseButton(0x02, true) &&
                            enetClient.sendBinaryMouseButton(0x02, false)
                    lower == "mouse middle click" ->
                        enetClient.sendBinaryMouseButton(0x04, true) &&
                            enetClient.sendBinaryMouseButton(0x04, false)
                    lower == "mouse left down" -> enetClient.sendBinaryMouseButton(0x01, true)
                    lower == "mouse left up" -> enetClient.sendBinaryMouseButton(0x01, false)
                    lower == "mouse right down" -> enetClient.sendBinaryMouseButton(0x02, true)
                    lower == "mouse right up" -> enetClient.sendBinaryMouseButton(0x02, false)
                    lower == "mouse middle down" -> enetClient.sendBinaryMouseButton(0x04, true)
                    lower == "mouse middle up" -> enetClient.sendBinaryMouseButton(0x04, false)
                    lower.startsWith("mouse wheel ") -> {
                        val wheel = lower.removePrefix("mouse wheel ").trim().toIntOrNull() ?: 0
                        if (wheel != 0) enetClient.sendBinaryMouseWheel(wheel) else false
                    }
                    lower.startsWith("mouse zoom wheel=") -> {
                        val wheel = lower.removePrefix("mouse zoom wheel=").trim().toIntOrNull() ?: 0
                        if (wheel != 0) enetClient.sendBinaryMouseWheel(wheel) else false
                    }
                    lower.startsWith("mouse (") -> {
                        val match = Regex("""mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(lower)
                        if (match != null) {
                            val dx = match.groupValues[1].toIntOrNull() ?: 0
                            val dy = match.groupValues[2].toIntOrNull() ?: 0
                            val wheel = match.groupValues[3].toIntOrNull() ?: 0
                            when {
                                dx != 0 || dy != 0 -> enetClient.sendBinaryMouseRelative(dx, dy, wheel)
                                wheel != 0 -> enetClient.sendBinaryMouseWheel(wheel)
                                else -> false
                            }
                        } else {
                            enetClient.sendReliableAction(summary)
                        }
                    }
                    lower.startsWith("keyevent ") -> {
                        val code = lower.removePrefix("keyevent ").trim().toIntOrNull()
                        if (code != null) {
                            enetClient.sendBinaryKeyEvent(code, pressed = true) &&
                                enetClient.sendBinaryKeyEvent(code, pressed = false)
                        } else {
                            enetClient.sendReliableAction(summary)
                        }
                    }
                    lower.startsWith("key adb=") -> {
                        val code = lower.removePrefix("key adb=").trim().toIntOrNull()
                        if (code != null) {
                            enetClient.sendBinaryKeyEvent(code, pressed = true) &&
                                enetClient.sendBinaryKeyEvent(code, pressed = false)
                        } else {
                            enetClient.sendReliableAction(summary)
                        }
                    }
                    lower.startsWith("key usage=") -> {
                        val match = Regex("""key usage=(\d+)\s+mod=(\d+)""").find(lower)
                        val usage = match?.groupValues?.get(1)?.toIntOrNull()
                        val hidMods = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
                        val keyCode = usage?.let(::hidUsageToAndroidKeyCode)
                        if (keyCode != null) {
                            val metaState = hidModsToAndroidMeta(hidMods)
                            enetClient.sendBinaryKeyEvent(keyCode, pressed = true, modifiers = metaState) &&
                                enetClient.sendBinaryKeyEvent(keyCode, pressed = false, modifiers = metaState)
                        } else {
                            enetClient.sendReliableAction(summary)
                        }
                    }
                    lower.startsWith("media ") -> {
                        val keyCode = mediaNameToAndroidKeyCode(lower.removePrefix("media ").trim())
                        if (keyCode != null) {
                            enetClient.sendBinaryKeyEvent(keyCode, pressed = true) &&
                                enetClient.sendBinaryKeyEvent(keyCode, pressed = false)
                        } else {
                            enetClient.sendReliableAction(summary)
                        }
                    }
                    lower.startsWith("text: ") -> {
                        val payload = summary.trim().substring(6)
                        if (payload.isNotEmpty()) enetClient.sendBinaryText(payload) else false
                    }
                    else -> enetClient.sendReliableAction(summary)
                }
            } else {
                val snapshot = motionSnapshotProvider?.invoke()
                if (snapshot != null) {
                    enetClient.sendControllerInput(spoofType, snapshot, includeGyro)
                } else {
                    false
                }
            }
        } else {
            false
        }
        val enetState = enetClient.state.value
        _state.update {
            it.copy(
                lastInputPacketsSent = if (sentEnet) it.lastInputPacketsSent + 1L else it.lastInputPacketsSent,
                lastInputPacketsFailed = if (sentEnet) it.lastInputPacketsFailed else it.lastInputPacketsFailed + 1L,
                lastInputSummary = if (sentEnet) "$summary [ENet UDP]" else "Failed (ENet offline): $summary",
                controllerSpoofActive = spoofType,
                enetConnected = enetState.isConnected,
                enetPacketsSent = enetState.packetsSent,
                enetPacketsAcknowledged = enetState.acksReceived,
                enetPacketsFailed = enetState.packetsFailed,
                enetRttMs = enetState.rttMs,
                enetStatus = enetState.statusDetail
            )
        }
    }

    fun sendNormalizedTouch(action: Int, normX: Float, normY: Float): Boolean {
        val sent = enetClient.sendBinaryMouseAbs(action, normX, normY)
        syncEnetTelemetry(sent, "Mouse abs (${"%.2f".format(normX)},${"%.2f".format(normY)})")
        return sent
    }

    fun sendRelativeMouse(dx: Int, dy: Int, wheel: Int = 0): Boolean {
        val sent = enetClient.sendBinaryMouseRelative(dx, dy, wheel)
        syncEnetTelemetry(sent, "Mouse rel ($dx,$dy) wheel=$wheel")
        return sent
    }

    fun sendMouseButton(buttonBit: Int, pressed: Boolean): Boolean {
        val sent = enetClient.sendBinaryMouseButton(buttonBit, pressed)
        syncEnetTelemetry(sent, "Mouse btn=0x${buttonBit.toString(16)} ${if (pressed) "down" else "up"}")
        return sent
    }

    fun sendMouseWheel(delta: Int): Boolean {
        val sent = enetClient.sendBinaryMouseWheel(delta)
        syncEnetTelemetry(sent, "Mouse wheel=$delta")
        return sent
    }

    fun sendAdbKey(keyCode: Int, modifiers: Int = 0): Boolean {
        val sent = enetClient.sendBinaryKeyEvent(keyCode, pressed = true, modifiers = modifiers) &&
            enetClient.sendBinaryKeyEvent(keyCode, pressed = false, modifiers = modifiers)
        syncEnetTelemetry(sent, "Key code=$keyCode mod=$modifiers")
        return sent
    }

    fun sendKeyAction(keyCode: Int, pressed: Boolean, modifiers: Int = 0): Boolean {
        val sent = enetClient.sendBinaryKeyEvent(keyCode, pressed = pressed, modifiers = modifiers)
        syncEnetTelemetry(sent, "Key code=$keyCode ${if (pressed) "down" else "up"}")
        return sent
    }

    fun sendText(text: String): Boolean {
        val sent = enetClient.sendBinaryText(text)
        syncEnetTelemetry(sent, "Text (${text.length} chars)")
        return sent
    }

    fun sendMediaAction(name: String): Boolean {
        val sent = enetClient.sendReliableAction("Media $name")
        syncEnetTelemetry(sent, "Media $name")
        return sent
    }

    private fun syncEnetTelemetry(sent: Boolean, summary: String) {
        val enetState = enetClient.state.value
        _state.update {
            it.copy(
                lastInputPacketsSent = if (sent) it.lastInputPacketsSent + 1L else it.lastInputPacketsSent,
                lastInputPacketsFailed = if (sent) it.lastInputPacketsFailed else it.lastInputPacketsFailed + 1L,
                lastInputSummary = if (sent) "$summary [ENet UDP]" else "Failed (ENet offline): $summary",
                enetConnected = enetState.isConnected,
                enetPacketsSent = enetState.packetsSent,
                enetPacketsAcknowledged = enetState.acksReceived,
                enetPacketsFailed = enetState.packetsFailed,
                enetRttMs = enetState.rttMs,
                enetStatus = enetState.statusDetail
            )
        }
    }

    fun sendPad(pad: com.example.core.hid.PadFrame): Boolean {
        val enetState = enetClient.state.value
        if (!enetState.isConnected) {
            _state.update {
                it.copy(
                    lastInputPacketsFailed = it.lastInputPacketsFailed + 1L,
                    lastInputSummary = "Failed pad btn=0x${pad.buttons.toString(16)} (ENet offline)",
                    enetConnected = false,
                    enetPacketsSent = enetState.packetsSent,
                    enetPacketsAcknowledged = enetState.acksReceived,
                    enetPacketsFailed = enetState.packetsFailed
                )
            }
            return false
        }
        val spoof = _state.value.controllerSpoofActive
        val sent = enetClient.sendPadFrame(spoof, pad)
        val updated = enetClient.state.value
        _state.update {
            it.copy(
                lastInputPacketsSent = if (sent) it.lastInputPacketsSent + 1L else it.lastInputPacketsSent,
                lastInputPacketsFailed = if (sent) it.lastInputPacketsFailed else it.lastInputPacketsFailed + 1L,
                lastInputSummary = if (sent) {
                    "Pad btn=0x${pad.buttons.toString(16)} [ENet UDP]"
                } else {
                    "Failed pad btn=0x${pad.buttons.toString(16)}"
                },
                enetConnected = updated.isConnected,
                enetPacketsSent = updated.packetsSent,
                enetPacketsAcknowledged = updated.acksReceived,
                enetPacketsFailed = updated.packetsFailed,
                enetRttMs = updated.rttMs,
                enetStatus = updated.statusDetail
            )
        }
        return sent
    }

    private fun fetchHostDdcBrightnessPct(cleanHost: String): Int? = runCatching {
        val url = "http://$cleanHost:48010/ddc/brightness"
        val body = executeGet(DockHttpClients.shared, url).trim()
        val parsed = body.toIntOrNull()
            ?: Regex("\"brightness\"\\s*:\\s*(\\d+)").find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()
        parsed?.coerceIn(1, 100)
    }.getOrNull()

    fun stopStream(quitRemoteApp: Boolean = false, onLog: (String) -> Unit = {}) {
        streamGen.incrementAndGet()
        telemetryLoopJob?.cancel()
        telemetryLoopJob = null
        mediaReceiver.stop()
        enetClient.disconnect()
        val hostInfo = _state.value.hostInfo
        if (quitRemoteApp && hostInfo != null && hostInfo.isPaired) {
            scope.launch {
                runCatching {
                    val url = "https://${hostInfo.host}:${hostInfo.httpsPort}/cancel?uniqueid=$clientUniqueId&uuid=${UUID.randomUUID()}"
                    executeGet(sunshineHttpsClient, url)
                }
            }
        }
        if (_state.value.isStreaming || _state.value.isConnected || _state.value.isConnecting) {
            if (quitRemoteApp) {
                onLog("MOONLIGHT: Quit remote app requested")
            } else {
                onLog("MOONLIGHT: Disconnected (host app kept running)")
            }
        }
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                isStreaming = false,
                isBackgroundPlayActive = false,
                activeSteamLaunchUri = "",
                fps = 0f,
                decodeMs = 0f,
                effectiveBitrateMbps = 0f,
                enetConnected = false,
                enetStatus = "Idle",
                statusMessage = if (quitRemoteApp) {
                    "Quit remote app on host"
                } else {
                    "Disconnected (app kept running on host)"
                }
            )
        }
    }

    fun release() {
        stopStream(quitRemoteApp = false)
        mediaReceiver.release()
        enetClient.release()
        scope.cancel()
    }

    private fun measureTcpRttMs(host: String, port: Int): Float? = runCatching {
        val startNs = System.nanoTime()
        Socket().use { s ->
            s.connect(InetSocketAddress(host, port), 1_500)
        }
        ((System.nanoTime() - startNs) / 1_000_000f).coerceAtLeast(0.5f)
    }.getOrNull()

    private fun executeGet(
        client: OkHttpClient,
        url: String,
        trackPairingCall: Boolean = false
    ): String {
        val req = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-store")
            .header("Connection", "close")
            .get()
            .build()
        val call = client.newCall(req)
        if (trackPairingCall) {
            activePairingCall.set(call)
        }
        try {
            call.execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val hostMsg = extractXmlAttr(body, "status_message")
                    throw IllegalStateException(
                        if (!hostMsg.isNullOrBlank()) "Host error (${res.code}): $hostMsg" else "HTTP ${res.code}"
                    )
                }
                return body
            }
        } finally {
            if (trackPairingCall) {
                activePairingCall.compareAndSet(call, null)
            }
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
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()?.let(::unescapeXml)
    }

    private fun extractXmlAttr(xml: String, attr: String): String? {
        val regex = Regex("$attr=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()?.let(::unescapeXml)
    }

    private fun formatPairingError(xml: String, fallback: String): String {
        val statusMsg = extractXmlAttr(xml, "status_message").orEmpty()
        return if (statusMsg.isNotBlank()) statusMsg else fallback
    }

    private fun isLikelyLanHost(host: String): Boolean {
        val lower = host.trim().lowercase().removeSurrounding("[", "]")
        if (lower.endsWith(".ts.net")) return false
        if (lower.endsWith(".local")) return true
        val parts = lower.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            return a == 192 && b == 168 ||
                a == 10 ||
                (a == 172 && b in 16..31)
        }
        return false
    }

    private fun sanitizeHost(raw: String): String =
        NetworkEndpointUtils.sanitizeHost(raw)

    @Synchronized
    private fun loadOrCreateClientIdentity(): ClientIdentity {
        val dir = File(context.filesDir, "moonlight").apply { mkdirs() }
        val ksFile = File(dir, "client_identity.p12")
        val pass = "docklink_moonlight_local".toCharArray()
        val ks = KeyStore.getInstance("PKCS12")

        if (ksFile.exists()) {
            val loaded = runCatching {
                ksFile.inputStream().use { ks.load(it, pass) }
                val cert = ks.getCertificate("moonlight") as X509Certificate
                val key = ks.getKey("moonlight", pass) as PrivateKey
                val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
                kmf.init(ks, pass)
                ClientIdentity(cert = cert, privateKey = key, keyManagerFactory = kmf)
            }.getOrNull()
            if (loaded != null) return loaded
            ksFile.delete()
        }

        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val kp = kpg.generateKeyPair()
        val now = System.currentTimeMillis()
        val cert = SelfSignedX509Generator.generate(
            keyPair = kp,
            serialNumber = BigInteger.valueOf(now),
            notBefore = Date(now - 86_400_000L),
            notAfter = Date(now + 10L * 365 * 86_400_000L),
            rdns = listOf("CN" to "NVIDIA GameStream Client")
        )

        ks.load(null, pass)
        ks.setKeyEntry("moonlight", kp.private, pass, arrayOf(cert))
        val tmpFile = File(dir, "client_identity.p12.tmp")
        tmpFile.outputStream().use { ks.store(it, pass) }
        if (!tmpFile.renameTo(ksFile)) {
            ksFile.outputStream().use { ks.store(it, pass) }
            tmpFile.delete()
        }

        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, pass)
        return ClientIdentity(cert = cert, privateKey = kp.private, keyManagerFactory = kmf)
    }

    private fun hashBytes(algo: String, vararg chunks: ByteArray): ByteArray {
        val md = MessageDigest.getInstance(algo)
        chunks.forEach { md.update(it) }
        return md.digest()
    }

    private fun padToBlock16(data: ByteArray): ByteArray {
        val rem = data.size % 16
        return if (rem == 0) data else data.copyOf(data.size + (16 - rem))
    }

    private fun aes128EcbNoPadding(mode: Int, key16: ByteArray, data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(mode, SecretKeySpec(key16, "AES"))
        return cipher.doFinal(data)
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.filter { !it.isWhitespace() }
        require(clean.length % 2 == 0) { "Odd-length hex string from host" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun certToPem(cert: X509Certificate): String {
        val b64 = android.util.Base64.encodeToString(cert.encoded, android.util.Base64.NO_WRAP)
        val chunked = b64.chunked(64).joinToString("\n")
        return "-----BEGIN CERTIFICATE-----\n$chunked\n-----END CERTIFICATE-----\n"
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun hidUsageToAndroidKeyCode(usage: Int): Int? = when (usage) {
        in 0x04..0x1D -> 29 + (usage - 0x04) // KEYCODE_A..KEYCODE_Z
        in 0x1E..0x26 -> 8 + (usage - 0x1E) // KEYCODE_1..KEYCODE_9
        0x27 -> 7 // KEYCODE_0
        0x28 -> 66 // KEYCODE_ENTER
        0x29 -> 111 // KEYCODE_ESCAPE
        0x2A -> 67 // KEYCODE_DEL
        0x2B -> 61 // KEYCODE_TAB
        0x2C -> 62 // KEYCODE_SPACE
        0x2D -> 69 // KEYCODE_MINUS
        0x2E -> 70 // KEYCODE_EQUALS
        0x2F -> 71 // KEYCODE_LEFT_BRACKET
        0x30 -> 72 // KEYCODE_RIGHT_BRACKET
        0x31 -> 73 // KEYCODE_BACKSLASH
        0x33 -> 74 // KEYCODE_SEMICOLON
        0x34 -> 75 // KEYCODE_APOSTROPHE
        0x35 -> 68 // KEYCODE_GRAVE
        0x36 -> 55 // KEYCODE_COMMA
        0x37 -> 56 // KEYCODE_PERIOD
        0x38 -> 76 // KEYCODE_SLASH
        in 0x3A..0x45 -> 131 + (usage - 0x3A) // KEYCODE_F1..KEYCODE_F12
        0x49 -> 124 // KEYCODE_INSERT
        0x4A -> 122 // KEYCODE_MOVE_HOME
        0x4B -> 92 // KEYCODE_PAGE_UP
        0x4C -> 112 // KEYCODE_FORWARD_DEL
        0x4D -> 123 // KEYCODE_MOVE_END
        0x4E -> 93 // KEYCODE_PAGE_DOWN
        0x4F -> 22 // KEYCODE_DPAD_RIGHT
        0x50 -> 21 // KEYCODE_DPAD_LEFT
        0x51 -> 20 // KEYCODE_DPAD_DOWN
        0x52 -> 19 // KEYCODE_DPAD_UP
        0x54 -> 154 // KEYCODE_NUMPAD_DIVIDE
        0x55 -> 155 // KEYCODE_NUMPAD_MULTIPLY
        0x56 -> 156 // KEYCODE_NUMPAD_SUBTRACT
        0x57 -> 157 // KEYCODE_NUMPAD_ADD
        0x58 -> 160 // KEYCODE_NUMPAD_ENTER
        in 0x59..0x61 -> 145 + (usage - 0x59) // KEYCODE_NUMPAD_1..9
        0x62 -> 144 // KEYCODE_NUMPAD_0
        0x63 -> 158 // KEYCODE_NUMPAD_DOT
        0x65 -> 82 // KEYCODE_MENU
        else -> null
    }

    private fun hidModsToAndroidMeta(hidMods: Int): Int {
        var meta = 0
        if ((hidMods and 0x01) != 0 || (hidMods and 0x10) != 0) meta = meta or 0x00003000 // META_CTRL_ON | META_CTRL_LEFT_ON
        if ((hidMods and 0x02) != 0 || (hidMods and 0x20) != 0) meta = meta or 0x00000041 // META_SHIFT_ON | META_SHIFT_LEFT_ON
        if ((hidMods and 0x04) != 0 || (hidMods and 0x40) != 0) meta = meta or 0x00000012 // META_ALT_ON | META_ALT_LEFT_ON
        if ((hidMods and 0x08) != 0 || (hidMods and 0x80) != 0) meta = meta or 0x00030000 // META_META_ON | META_META_LEFT_ON
        return meta
    }

    private fun mediaNameToAndroidKeyCode(name: String): Int? = when (name.lowercase()) {
        "prevtrack" -> 88 // KEYCODE_MEDIA_PREVIOUS
        "playpause" -> 85 // KEYCODE_MEDIA_PLAY_PAUSE
        "nexttrack" -> 87 // KEYCODE_MEDIA_NEXT
        "voldown" -> 25 // KEYCODE_VOLUME_DOWN
        "volup" -> 24 // KEYCODE_VOLUME_UP
        "mute" -> 164 // KEYCODE_VOLUME_MUTE
        "stop" -> 86 // KEYCODE_MEDIA_STOP
        "back" -> 4 // KEYCODE_BACK
        "home" -> 3 // KEYCODE_HOME
        "power" -> 26 // KEYCODE_POWER
        "input" -> 178 // KEYCODE_TV_INPUT
        else -> null
    }
}
