package com.example.core.tailnet

import android.content.Context
import android.content.Intent
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.DockHttpClients
import com.example.core.network.NetworkEndpointUtils
import com.example.core.vpn.CidrExclusionUtils
import com.example.core.vpn.DockVpnBackendHost
import com.example.core.vpn.WireGuardKeyUtils
import com.wireguard.config.Config
import com.wireguard.config.InetEndpoint
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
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
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.atomic.AtomicLong

/**
 * Full Embedded Tailnet / Headscale node manager.
 *
 * Supports:
 * 1. **Tailscale Cloud & Headscale Control Plane (`/key?v=109`, `/ts2021` Noise_IK_25519_ChaChaPoly_BLAKE2s
 *    over HTTP/2, `/machine/register`, `/machine/map`)**:
 *    - Persistent X25519 Machine Key, Node Key, and Disco Key
 *    - Pre-Auth Key registration (`tskey-auth-...` / Headscale preauthkey) AND interactive
 *      browser `AuthURL` login flow
 *    - Real multi-peer WireGuard mesh via [DockVpnBackendHost] (`GoBackend`), including MagicDNS,
 *      Tailnet CGNAT (`100.64.0.0/10`), Headscale custom base domains, accepted subnet routes,
 *      Exit Node routing (`0.0.0.0/0` minus local RFC1918 LAN when `bypassLocalLan = true`), and DERP regions
 * 2. **Userspace SOCKS5 / HTTP Proxy Bridge**:
 *    - Automatically bridges requests through an upstream `tailscaled` SOCKS5 daemon (e.g.
 *      `127.0.0.1:1055`) when operating alongside an external userspace daemon or when VPN consent
 *      is unavailable.
 */
class EmbeddedTailnetManager(
    private val context: Context,
    private val featureModuleManager: FeatureModuleManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val keyPrefs = context.getSharedPreferences("docklink_tailnet_keys", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(EmbeddedTailnetState())
    val state: StateFlow<EmbeddedTailnetState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var serverSocket: ServerSocket? = null
    private var connectJob: Job? = null
    private var acceptJob: Job? = null
    private var statsJob: Job? = null
    private val sessionGen = AtomicLong(0L)

    @Volatile
    private var pendingConsentConfig: EmbeddedTailnetConfig? = null
    private var pendingConsentLog: ((String) -> Unit)? = null

    init {
        val keys = loadOrCreateNodeKeys()
        _state.update {
            it.copy(
                machineKeyPublic = "mkey:${keys.machinePubHex}",
                nodeKeyPublic = "nodekey:${keys.nodePubHex}"
            )
        }
    }

    fun hasPendingConsent(): Boolean = pendingConsentConfig != null

    fun resumePendingConsent(granted: Boolean) {
        val cfg = pendingConsentConfig
        val log = pendingConsentLog
        pendingConsentConfig = null
        pendingConsentLog = null
        if (cfg == null) return
        if (!granted) {
            _state.update {
                it.copy(
                    isConnecting = false,
                    isConnected = false,
                    statusDetail = "VPN permission denied",
                    error = "Grant Android VPN permission to activate the Tailnet tunnel"
                )
            }
            return
        }
        connect(cfg) { msg -> log?.invoke(msg) }
    }

    fun resolveEffectiveSource(
        preference: ClientRoutingPreference,
        tailscaleAppInstalled: Boolean,
        systemTailscaleActive: Boolean
    ): TailnetEffectiveSource {
        val moduleReady = featureModuleManager.state.value.tailnet.isReady
        val embeddedConnected = _state.value.isConnected
        return when (preference) {
            ClientRoutingPreference.EXTERNAL_APP -> {
                if (tailscaleAppInstalled || systemTailscaleActive) TailnetEffectiveSource.TAILSCALE_APP
                else TailnetEffectiveSource.INSTALL_NEEDED
            }
            ClientRoutingPreference.EMBEDDED -> {
                when {
                    embeddedConnected -> TailnetEffectiveSource.EMBEDDED_ACTIVE
                    moduleReady -> TailnetEffectiveSource.EMBEDDED_READY
                    else -> TailnetEffectiveSource.INSTALL_NEEDED
                }
            }
            ClientRoutingPreference.AUTO_PREFER_APP -> {
                when {
                    tailscaleAppInstalled && !embeddedConnected -> TailnetEffectiveSource.TAILSCALE_APP
                    embeddedConnected -> TailnetEffectiveSource.EMBEDDED_ACTIVE
                    moduleReady -> TailnetEffectiveSource.EMBEDDED_READY
                    else -> TailnetEffectiveSource.INSTALL_NEEDED
                }
            }
        }
    }

    fun connect(
        config: EmbeddedTailnetConfig,
        onNeedVpnConsent: ((Intent) -> Unit)? = null,
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        val gen = sessionGen.incrementAndGet()
        val keys = loadOrCreateNodeKeys()
        val normalizedControl = config.controlUrl.trim()
            .trimEnd('/')
            .ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL }
        val isHeadscale = config.isHeadscale

        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                isHeadscaleControl = isHeadscale,
                machineKeyPublic = "mkey:${keys.machinePubHex}",
                nodeKeyPublic = "nodekey:${keys.nodePubHex}",
                pendingAuthUrl = "",
                statusDetail = if (isHeadscale) {
                    "Contacting Headscale control ($normalizedControl)…"
                } else {
                    "Contacting Tailscale control…"
                },
                error = null
            )
        }

        connectJob = scope.launch {
            try {
                val (upstreamHost, upstreamPort) = parseHostPort(config.upstreamProxyAddress)

                val startMs = System.currentTimeMillis()
                val controlKeyResult = fetchControlPublicKey(normalizedControl)
                val controlKeyHex = controlKeyResult.getOrNull()
                val controlOk = controlKeyHex != null || probeControlPlane(normalizedControl)
                val latencyMs = if (controlOk) (System.currentTimeMillis() - startMs).coerceAtLeast(1L) else null

                val upstreamReachable = upstreamHost.isNotBlank() && upstreamPort in 1..65535 &&
                    probeSocks5Upstream(upstreamHost, upstreamPort)
                val hasNativeTsnet = featureModuleManager.resolveTailnetContract()?.hasNativeTsnetCore == true

                if (!isActive || gen != sessionGen.get()) return@launch

                // Attempt genuine TS2021 Noise control registration + WireGuard mesh when control key is present
                var mapSnapshot: TailnetControlMapSnapshot? = null
                var registrationError: String? = null
                var pendingAuthUrl = ""

                if (controlKeyHex != null) {
                    val regAndMap = performControlRegistrationAndMap(
                        controlUrl = normalizedControl,
                        serverPubKeyHex = controlKeyHex,
                        keys = keys,
                        config = config,
                        onLog = onLog
                    )
                    if (!isActive || gen != sessionGen.get()) return@launch
                    regAndMap.onSuccess { outcome ->
                        pendingAuthUrl = outcome.pendingAuthUrl
                        mapSnapshot = outcome.map
                        registrationError = outcome.error
                    }.onFailure { err ->
                        registrationError = err.message ?: "TS2021 control handshake failed"
                    }
                }

                // If interactive browser AuthURL approval is required (Tailscale OAuth or Headscale web auth)
                if (pendingAuthUrl.isNotBlank() && mapSnapshot == null && !upstreamReachable && !hasNativeTsnet) {
                    _state.update {
                        it.copy(
                            isConnecting = false,
                            isConnected = false,
                            controlPlaneReachable = controlOk,
                            controlLatencyMs = latencyMs,
                            isHeadscaleControl = isHeadscale,
                            assignedLabel = config.hostname.ifBlank { "docklink-android" },
                            machineKeyPublic = "mkey:${keys.machinePubHex}",
                            nodeKeyPublic = "nodekey:${keys.nodePubHex}",
                            pendingAuthUrl = pendingAuthUrl,
                            statusDetail = "Login approval required — open AuthURL",
                            error = registrationError?.takeIf { e -> e.isNotBlank() }
                        )
                    }
                    onLog("TAILNET: Approval required at $pendingAuthUrl")
                    return@launch
                }

                // If control returned node IP + peers, activate real WireGuard TUN via GoBackend
                var vpnActive = false
                var vpnError: String? = null
                val snap = mapSnapshot
                if (snap != null && snap.nodeIpV4.isNotBlank()) {
                    val consent = DockVpnBackendHost.prepareVpnConsentIntent(context)
                    if (consent != null && onNeedVpnConsent != null) {
                        pendingConsentConfig = config
                        pendingConsentLog = onLog
                        _state.update {
                            it.copy(
                                isConnecting = true,
                                isConnected = false,
                                controlPlaneReachable = true,
                                controlLatencyMs = latencyMs,
                                nodeIpV4 = snap.nodeIpV4,
                                nodeIpV6 = snap.nodeIpV6,
                                magicDnsName = snap.magicDnsName,
                                magicDnsSuffix = snap.magicDnsSuffix,
                                tailnetPeers = snap.peers,
                                derpRegionCount = snap.derpRegions.size,
                                statusDetail = "Requesting Android VPN permission…",
                                error = null
                            )
                        }
                        onNeedVpnConsent(consent)
                        return@launch
                    }

                    if (DockVpnBackendHost.hasVpnConsent(context)) {
                        val wgRes = buildTailnetWireGuardConfig(keys, config, snap).mapCatching { wgCfg ->
                            DockVpnBackendHost.bringUp(
                                context = context,
                                owner = TUNNEL_OWNER,
                                tunnelName = if (isHeadscale) "docklink-hs" else "docklink-ts",
                                config = wgCfg
                            ).getOrThrow()
                        }
                        if (wgRes.isSuccess) {
                            vpnActive = true
                        } else {
                            vpnError = wgRes.exceptionOrNull()?.message ?: "Failed to activate Tailnet WireGuard tunnel"
                        }
                    } else {
                        vpnError = "Android VPN permission is required for Tailnet TUN routing"
                    }
                }

                if (!vpnActive && !hasNativeTsnet && !upstreamReachable) {
                    DockHttpClients.clearTailnetProxy()
                    val cleanExit = config.exitNode.trim()
                    val cleanRoutes = config.advertiseRoutes.trim()
                    val clampedMtu = config.mtu.coerceIn(1100, 1500)
                    val detail = when {
                        !vpnError.isNullOrBlank() -> vpnError
                        !registrationError.isNullOrBlank() -> registrationError!!
                        controlOk && isHeadscale ->
                            "Headscale reachable, authorize nodekey:${keys.nodePubHex.take(12)}… or add Auth Key"
                        controlOk ->
                            "Control reachable — enter an Auth Key (tskey-auth-...) or sign in"
                        else ->
                            "Tailnet control unreachable ($normalizedControl) and no local SOCKS5 (${config.upstreamProxyAddress})"
                    }
                    _state.value = EmbeddedTailnetState(
                        isConnected = false,
                        isConnecting = false,
                        localBridgePort = 0,
                        localProxyAvailable = false,
                        upstreamProxyActive = false,
                        hasNativeTsnet = false,
                        vpnTunnelActive = false,
                        controlPlaneReachable = controlOk,
                        controlLatencyMs = latencyMs,
                        isHeadscaleControl = isHeadscale,
                        assignedLabel = config.hostname.ifBlank { "docklink-android" },
                        nodeIpV4 = snap?.nodeIpV4.orEmpty(),
                        nodeIpV6 = snap?.nodeIpV6.orEmpty(),
                        magicDnsName = snap?.magicDnsName.orEmpty(),
                        magicDnsSuffix = snap?.magicDnsSuffix.orEmpty(),
                        machineKeyPublic = "mkey:${keys.machinePubHex}",
                        nodeKeyPublic = "nodekey:${keys.nodePubHex}",
                        pendingAuthUrl = pendingAuthUrl,
                        tailnetPeers = snap?.peers.orEmpty(),
                        derpRegionCount = snap?.derpRegions?.size ?: 0,
                        acceptDnsActive = config.acceptDns,
                        acceptRoutesActive = config.acceptRoutes,
                        bypassLocalLanActive = config.bypassLocalLan,
                        activeExitNode = cleanExit,
                        activeAdvertiseRoutes = cleanRoutes,
                        effectiveMtu = clampedMtu,
                        statusDetail = detail,
                        error = detail
                    )
                    onLog("Embedded Tailnet did not connect: $detail")
                    return@launch
                }

                // Start local HTTP/CONNECT proxy listener so built-in WebView & OkHttp seamlessly route MagicDNS
                val boundSocket = runCatching {
                    ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
                }.getOrNull()

                val localPort = boundSocket?.localPort ?: 0
                if (boundSocket != null) {
                    synchronized(socketLock) {
                        if (!isActive || gen != sessionGen.get()) {
                            runCatching { boundSocket.close() }
                            return@launch
                        }
                        runCatching { serverSocket?.close() }
                        serverSocket = boundSocket
                    }
                }

                if (localPort > 0 && (upstreamReachable || hasNativeTsnet || vpnActive)) {
                    DockHttpClients.setTailnetProxy("127.0.0.1", localPort, Proxy.Type.HTTP)
                }

                val cleanExit = config.exitNode.trim()
                val cleanRoutes = config.advertiseRoutes.trim()
                val clampedMtu = config.mtu.coerceIn(1100, 1500)
                val peerCount = snap?.peers?.size ?: 0
                val selfIp = snap?.nodeIpV4.orEmpty()
                val modeSummary = buildString {
                    append(if (isHeadscale) "Headscale" else "Tailnet")
                    when {
                        vpnActive -> {
                            append(" VPN")
                            if (selfIp.isNotBlank()) append(" $selfIp")
                            if (peerCount > 0) append(" ($peerCount peers)")
                        }
                        hasNativeTsnet -> append(" tsnet node online (:$localPort)")
                        else -> append(" proxy via $upstreamHost:$upstreamPort (:$localPort)")
                    }
                    if (config.acceptDns && !snap?.magicDnsSuffix.isNullOrBlank()) {
                        append(" · *.${snap?.magicDnsSuffix}")
                    }
                }

                _state.value = EmbeddedTailnetState(
                    isConnected = true,
                    isConnecting = false,
                    localBridgePort = localPort,
                    localProxyAvailable = localPort > 0,
                    upstreamProxyActive = upstreamReachable,
                    hasNativeTsnet = hasNativeTsnet,
                    vpnTunnelActive = vpnActive,
                    controlPlaneReachable = controlOk,
                    controlLatencyMs = latencyMs,
                    isHeadscaleControl = isHeadscale,
                    assignedLabel = config.hostname.ifBlank { "docklink-android" },
                    nodeIpV4 = selfIp,
                    nodeIpV6 = snap?.nodeIpV6.orEmpty(),
                    magicDnsName = snap?.magicDnsName.orEmpty(),
                    magicDnsSuffix = snap?.magicDnsSuffix.orEmpty(),
                    machineKeyPublic = "mkey:${keys.machinePubHex}",
                    nodeKeyPublic = "nodekey:${keys.nodePubHex}",
                    pendingAuthUrl = "",
                    tailnetPeers = snap?.peers.orEmpty(),
                    derpRegionCount = snap?.derpRegions?.size ?: 0,
                    acceptDnsActive = config.acceptDns,
                    acceptRoutesActive = config.acceptRoutes,
                    bypassLocalLanActive = config.bypassLocalLan,
                    activeExitNode = cleanExit,
                    activeAdvertiseRoutes = cleanRoutes,
                    effectiveMtu = clampedMtu,
                    statusDetail = modeSummary,
                    error = null
                )
                onLog("Embedded Tailnet connected: $modeSummary (MTU $clampedMtu)")

                if (vpnActive) {
                    startStatsLoop(gen, modeSummary, peerCount)
                }

                if (boundSocket != null) {
                    val peerDnsTable = buildMagicDnsMap(snap?.peers.orEmpty())
                    acceptJob = scope.launch {
                        while (isActive && !boundSocket.isClosed && gen == sessionGen.get()) {
                            val client = runCatching { boundSocket.accept() }.getOrNull() ?: break
                            launch {
                                handleProxyClient(
                                    client = client,
                                    upstreamHost = if (upstreamReachable) upstreamHost else null,
                                    upstreamPort = upstreamPort,
                                    bypassLocalLan = config.bypassLocalLan,
                                    magicDnsTable = peerDnsTable,
                                    vpnDirect = vpnActive
                                )
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    private fun startStatsLoop(gen: Long, baseStatus: String, peerCount: Int) {
        statsJob?.cancel()
        statsJob = scope.launch {
            var zeroHandshakePolls = 0
            while (isActive && gen == sessionGen.get()) {
                delay(2_000L)
                if (!isActive || gen != sessionGen.get()) break
                val stats = DockVpnBackendHost.readStatistics(TUNNEL_OWNER) ?: continue
                val handshakeOk = stats.latestHandshakeEpochMs > 0L
                if (handshakeOk) {
                    zeroHandshakePolls = 0
                } else {
                    zeroHandshakePolls++
                }
                val rxKb = stats.rxBytes / 1024L
                val txKb = stats.txBytes / 1024L
                val natHint = if (!handshakeOk && peerCount > 0 && zeroHandshakePolls >= 5) {
                    " · Direct WG waiting for NAT traversal (use upstream SOCKS5 or Tailscale app behind symmetric NAT)"
                } else {
                    ""
                }
                _state.update {
                    if (!it.isConnected) it
                    else it.copy(
                        handshakeEstablished = handshakeOk,
                        rxBytes = stats.rxBytes,
                        txBytes = stats.txBytes,
                        statusDetail = "$baseStatus · ↓${rxKb}KB ↑${txKb}KB$natHint"
                    )
                }
            }
        }
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        sessionGen.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        acceptJob?.cancel()
        acceptJob = null
        statsJob?.cancel()
        statsJob = null
        synchronized(socketLock) {
            runCatching { serverSocket?.close() }
            serverSocket = null
        }
        DockVpnBackendHost.bringDown(TUNNEL_OWNER)
        DockHttpClients.clearTailnetProxy()
        if (_state.value.isConnected || _state.value.isConnecting) {
            onLog("Embedded Tailnet disconnected")
        }
        val keys = loadOrCreateNodeKeys()
        _state.value = EmbeddedTailnetState(
            isConnected = false,
            isConnecting = false,
            machineKeyPublic = "mkey:${keys.machinePubHex}",
            nodeKeyPublic = "nodekey:${keys.nodePubHex}",
            statusDetail = "Disconnected"
        )
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    private data class NodeKeys(
        val machinePrivB64: String,
        val machinePriv32: ByteArray,
        val machinePubHex: String,
        val nodePrivB64: String,
        val nodePubHex: String,
        val discoPubHex: String
    )

    @Synchronized
    private fun loadOrCreateNodeKeys(): NodeKeys {
        val mPriv = keyPrefs.getString("machine_priv_b64", null)?.takeIf { WireGuardKeyUtils.isValidKey(it) }
            ?: WireGuardKeyUtils.generateKeyPair().first.also { keyPrefs.edit().putString("machine_priv_b64", it).apply() }
        val nPriv = keyPrefs.getString("node_priv_b64", null)?.takeIf { WireGuardKeyUtils.isValidKey(it) }
            ?: WireGuardKeyUtils.generateKeyPair().first.also { keyPrefs.edit().putString("node_priv_b64", it).apply() }
        val dPriv = keyPrefs.getString("disco_priv_b64", null)?.takeIf { WireGuardKeyUtils.isValidKey(it) }
            ?: WireGuardKeyUtils.generateKeyPair().first.also { keyPrefs.edit().putString("disco_priv_b64", it).apply() }

        val mPriv32 = WireGuardKeyUtils.base64ToBytes(mPriv) ?: ByteArray(32)
        val mPubHex = WireGuardKeyUtils.derivePublicKey(mPriv)?.let { WireGuardKeyUtils.base64ToHexKey(it) }.orEmpty()
        val nPubHex = WireGuardKeyUtils.derivePublicKey(nPriv)?.let { WireGuardKeyUtils.base64ToHexKey(it) }.orEmpty()
        val dPubHex = WireGuardKeyUtils.derivePublicKey(dPriv)?.let { WireGuardKeyUtils.base64ToHexKey(it) }.orEmpty()
        return NodeKeys(
            machinePrivB64 = mPriv,
            machinePriv32 = mPriv32,
            machinePubHex = mPubHex,
            nodePrivB64 = nPriv,
            nodePubHex = nPubHex,
            discoPubHex = dPubHex
        )
    }

    private data class ControlOutcome(
        val map: TailnetControlMapSnapshot? = null,
        val pendingAuthUrl: String = "",
        val error: String = ""
    )

    private fun performControlRegistrationAndMap(
        controlUrl: String,
        serverPubKeyHex: String,
        keys: NodeKeys,
        config: EmbeddedTailnetConfig,
        onLog: (String) -> Unit
    ): Result<ControlOutcome> = runCatching {
        TailnetControlProtocol.openTs2021Session(
            controlUrl = controlUrl,
            machinePrivKey32 = keys.machinePriv32,
            serverPubKeyHex = serverPubKeyHex
        ).getOrThrow().use { conn ->
            val regReq = TailnetControlProtocol.buildRegisterRequestJson(
                nodeKeyHex = keys.nodePubHex,
                hostname = config.hostname,
                authKey = config.authKey
            )
            val regRespJson = conn.postJson("/machine/register", regReq)
            val regResp = TailnetControlProtocol.parseRegisterResponse(regRespJson.toString())
            if (regResp.error.isNotBlank()) {
                return@runCatching ControlOutcome(error = regResp.error)
            }
            if (!regResp.machineAuthorized && regResp.authUrl.isNotBlank()) {
                onLog("TAILNET: Interactive AuthURL received: ${regResp.authUrl}")
                return@runCatching ControlOutcome(pendingAuthUrl = regResp.authUrl)
            }
            if (!regResp.machineAuthorized) {
                return@runCatching ControlOutcome(
                    error = if (config.isHeadscale) {
                        "Node pending on Headscale — approve nodekey:${keys.nodePubHex} or provide a pre-auth key"
                    } else {
                        "Node not authorized — sign in or provide a Tailscale Auth Key"
                    }
                )
            }
            val mapReq = TailnetControlProtocol.buildMapRequestJson(
                nodeKeyHex = keys.nodePubHex,
                discoKeyHex = keys.discoPubHex,
                config = config,
                stream = false
            )
            val mapJson = conn.postJson("/machine/map", mapReq)
            val map = TailnetControlProtocol.parseMapResponse(mapJson.toString())
            ControlOutcome(map = map)
        }
    }

    private fun buildTailnetWireGuardConfig(
        keys: NodeKeys,
        config: EmbeddedTailnetConfig,
        map: TailnetControlMapSnapshot
    ): Result<Config> = runCatching {
        val mtu = config.mtu.coerceIn(1100, 1500)
        val ifBuilder = Interface.Builder()
            .parsePrivateKey(keys.nodePrivB64)
            .setMtu(mtu)
        val addrs = map.assignedAddresses.ifEmpty {
            listOfNotNull(map.nodeIpV4.takeIf { it.isNotBlank() }?.let { "$it/32" })
        }
        addrs.forEach { addr ->
            runCatching { ifBuilder.addAddress(InetNetwork.parse(addr)) }
        }
        if (config.acceptDns) {
            map.dnsServers.forEach { dns ->
                runCatching { ifBuilder.addDnsServer(InetAddress.getByName(dns)) }
            }
            if (map.magicDnsSuffix.isNotBlank()) {
                runCatching { ifBuilder.addDnsSearchDomain(map.magicDnsSuffix) }
            }
        }

        val exitTarget = config.exitNode.trim()
        val cfgBuilder = Config.Builder().setInterface(ifBuilder.build())
        for (peer in map.peers) {
            val wgPub = WireGuardKeyUtils.hexToBase64Key(peer.nodeKeyHex) ?: continue
            val endpoint = peer.endpoints.firstOrNull { !it.startsWith("[::1]") && !it.startsWith("127.") }
                ?: continue
            val peerBuilder = Peer.Builder().parsePublicKey(wgPub)
            runCatching { peerBuilder.setEndpoint(InetEndpoint.parse(endpoint)) }
            val isChosenExit = exitTarget.isNotBlank() && (
                peer.tailnetIp.equals(exitTarget, ignoreCase = true) ||
                    peer.hostname.equals(exitTarget, ignoreCase = true) ||
                    peer.dnsName.equals(exitTarget, ignoreCase = true)
                )
            val rawAllowed = if (isChosenExit) {
                "0.0.0.0/0"
            } else {
                peer.allowedIps.filter { cidr ->
                    if (config.acceptRoutes) true
                    else cidr.startsWith("100.") || cidr.contains("/32") || cidr.contains("/128")
                }.joinToString(",")
            }
            val effectiveCidrs = CidrExclusionUtils.computeEffectiveAllowedIps(rawAllowed, config.bypassLocalLan)
            effectiveCidrs.forEach { cidr ->
                runCatching { peerBuilder.addAllowedIp(InetNetwork.parse(cidr)) }
            }
            peerBuilder.setPersistentKeepalive(25)
            cfgBuilder.addPeer(peerBuilder.build())
        }
        cfgBuilder.build()
    }

    private fun buildMagicDnsMap(peers: List<TailnetPeerInfo>): Map<String, String> = buildMap {
        peers.forEach { p ->
            if (p.tailnetIp.isNotBlank()) {
                if (p.dnsName.isNotBlank()) put(p.dnsName.lowercase(), p.tailnetIp)
                if (p.hostname.isNotBlank()) put(p.hostname.lowercase(), p.tailnetIp)
            }
        }
    }

    private fun fetchControlPublicKey(controlUrl: String): Result<String> = runCatching {
        val url = "${controlUrl.trimEnd('/')}/key?v=109"
        val req = Request.Builder().url(url).get().build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IllegalStateException("HTTP ${res.code} on /key")
            val body = res.body?.string().orEmpty()
            TailnetControlProtocol.parseControlPublicKeyHex(body)
                ?: throw IllegalStateException("Unrecognized control server key payload")
        }
    }

    private fun probeControlPlane(url: String): Boolean = runCatching {
        val req = Request.Builder().url(url).head().build()
        DockHttpClients.shared.newCall(req).execute().use { res -> res.code in 200..499 }
    }.getOrDefault(false)

    private fun handleProxyClient(
        client: Socket,
        upstreamHost: String?,
        upstreamPort: Int,
        bypassLocalLan: Boolean,
        magicDnsTable: Map<String, String>,
        vpnDirect: Boolean
    ) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()
            val headerBytes = readHttpHeaderBlock(input) ?: return
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val requestLine = headerText.lineSequence().firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0].uppercase()
            val target = parts[1]

            if (method == "CONNECT") {
                val hostPort = target.split(":")
                val rawHost = hostPort.getOrNull(0).orEmpty()
                val resolvedHost = magicDnsTable[rawHost.trim().trimEnd('.').lowercase()] ?: rawHost
                val targetPort = hostPort.getOrNull(1)?.toIntOrNull() ?: 443
                val remote = openTargetSocket(resolvedHost, targetPort, upstreamHost, upstreamPort, bypassLocalLan, vpnDirect)
                if (remote == null) {
                    output.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    output.flush()
                    return
                }
                remote.use { upstream ->
                    output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                    output.flush()
                    relayBidirectional(input, output, upstream.getInputStream(), upstream.getOutputStream())
                }
            } else {
                val uri = runCatching { URI(target) }.getOrNull() ?: return
                val rawHost = uri.host.orEmpty()
                val resolvedHost = magicDnsTable[rawHost.trim().trimEnd('.').lowercase()] ?: rawHost
                val targetPort = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
                val pathWithQuery = buildString {
                    append(uri.rawPath?.ifBlank { "/" } ?: "/")
                    if (!uri.rawQuery.isNullOrBlank()) append('?').append(uri.rawQuery)
                }
                val remote = openTargetSocket(resolvedHost, targetPort, upstreamHost, upstreamPort, bypassLocalLan, vpnDirect)
                if (remote == null) {
                    output.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    output.flush()
                    return
                }
                remote.use { upstream ->
                    val rewrittenHeaders = buildString {
                        append("$method $pathWithQuery ${parts.getOrNull(2) ?: "HTTP/1.1"}\r\n")
                        headerText.lineSequence().drop(1).forEach { line ->
                            if (!line.startsWith("Proxy-Connection:", ignoreCase = true) &&
                                !line.startsWith("Proxy-Authorization:", ignoreCase = true)
                            ) {
                                append(line).append("\r\n")
                            }
                        }
                        append("\r\n")
                    }
                    val upOut = upstream.getOutputStream()
                    upOut.write(rewrittenHeaders.toByteArray(Charsets.ISO_8859_1))
                    upOut.flush()
                    relayBidirectional(input, output, upstream.getInputStream(), upOut)
                }
            }
        }
    }

    private fun openTargetSocket(
        targetHost: String,
        targetPort: Int,
        upstreamHost: String?,
        upstreamPort: Int,
        bypassLocalLan: Boolean,
        vpnDirect: Boolean
    ): Socket? {
        if (targetHost.isBlank() || targetPort !in 1..65535) return null
        val shouldDirect = vpnDirect || (bypassLocalLan && isLocalLanTarget(targetHost))
        if (shouldDirect) {
            return runCatching {
                Socket().apply {
                    connect(InetSocketAddress(targetHost, targetPort), 6_000)
                    soTimeout = 15_000
                }
            }.getOrNull()
        }
        if (upstreamHost.isNullOrBlank() || upstreamPort !in 1..65535) return null
        return openViaSocks5(upstreamHost, upstreamPort, targetHost, targetPort)
    }

    private fun isLocalLanTarget(host: String): Boolean {
        val h = host.trim().lowercase().removeSurrounding("[", "]")
        if (h == "localhost" || h == "127.0.0.1" || h == "::1" || h.endsWith(".local")) return true
        val parts = h.split('.')
        if (parts.size == 4) {
            val a = parts[0].toIntOrNull() ?: return false
            val b = parts[1].toIntOrNull() ?: return false
            val c = parts[2].toIntOrNull() ?: return false
            val d = parts[3].toIntOrNull() ?: return false
            if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
            if (a == 10 || a == 127) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
        }
        return false
    }

    private fun openViaSocks5(
        proxyHost: String,
        proxyPort: Int,
        targetHost: String,
        targetPort: Int
    ): Socket? = runCatching {
        val socket = Socket()
        socket.connect(InetSocketAddress(proxyHost, proxyPort), 4_000)
        socket.soTimeout = 12_000
        val out = socket.getOutputStream()
        val inp = socket.getInputStream()

        out.write(byteArrayOf(0x05, 0x01, 0x00))
        out.flush()
        val greetResp = ByteArray(2)
        if (inp.read(greetResp) != 2 || greetResp[0] != 0x05.toByte() || greetResp[1] != 0x00.toByte()) {
            socket.close()
            return null
        }

        val hostBytes = targetHost.toByteArray(Charsets.UTF_8)
        val req = ByteArrayOutputStream().apply {
            write(0x05); write(0x01); write(0x00); write(0x03)
            write(hostBytes.size); write(hostBytes)
            write((targetPort shr 8) and 0xFF); write(targetPort and 0xFF)
        }.toByteArray()
        out.write(req)
        out.flush()

        val head = ByteArray(4)
        if (inp.read(head) != 4 || head[1] != 0x00.toByte()) {
            socket.close()
            return null
        }
        val skipLen = when (head[3].toInt() and 0xFF) {
            0x01 -> 4 + 2
            0x04 -> 16 + 2
            0x03 -> (inp.read().coerceAtLeast(0)) + 2
            else -> 0
        }
        if (skipLen > 0) inp.readNBytesCompat(skipLen)
        socket
    }.getOrNull()

    private fun InputStream.readNBytesCompat(count: Int) {
        var rem = count
        val buf = ByteArray(minOf(count, 64))
        while (rem > 0) {
            val n = read(buf, 0, minOf(rem, buf.size))
            if (n <= 0) break
            rem -= n
        }
    }

    private fun readHttpHeaderBlock(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var state = 0
        while (out.size() < 16_384) {
            val b = input.read()
            if (b < 0) return if (out.size() > 0) out.toByteArray() else null
            out.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return out.toByteArray()
                else -> 0
            }
        }
        return out.toByteArray()
    }

    private fun relayBidirectional(
        clientIn: InputStream,
        clientOut: OutputStream,
        serverIn: InputStream,
        serverOut: OutputStream
    ) {
        val t1 = Thread {
            runCatching {
                val buf = ByteArray(8192)
                while (true) {
                    val n = clientIn.read(buf)
                    if (n <= 0) break
                    serverOut.write(buf, 0, n)
                    serverOut.flush()
                }
            }
        }
        t1.start()
        runCatching {
            val buf = ByteArray(8192)
            while (true) {
                val n = serverIn.read(buf)
                if (n <= 0) break
                clientOut.write(buf, 0, n)
                clientOut.flush()
            }
        }
        t1.join(500)
    }

    private fun probeSocks5Upstream(proxyHost: String, proxyPort: Int): Boolean {
        if (!NetworkEndpointUtils.isTcpReachable(proxyHost, proxyPort, timeoutMs = 1_200)) return false
        return runCatching {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(proxyHost, proxyPort), 1_500)
                sock.soTimeout = 1_500
                val out = sock.getOutputStream()
                val inp = sock.getInputStream()
                out.write(byteArrayOf(0x05, 0x01, 0x00))
                out.flush()
                val resp = ByteArray(2)
                inp.read(resp) == 2 && resp[0] == 0x05.toByte() && resp[1] != 0xFF.toByte()
            }
        }.getOrDefault(false)
    }

    private fun parseHostPort(raw: String): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(raw, defaultPort = 1055)

    companion object {
        private const val TUNNEL_OWNER = "tailnet"
    }
}
