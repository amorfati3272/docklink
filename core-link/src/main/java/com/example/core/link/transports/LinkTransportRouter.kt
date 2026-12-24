package com.example.core.link.transports

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.adb.AdbTcpClient
import com.example.core.model.AdbConnectionState
import com.example.core.network.NetworkInspector
import com.example.core.power.PowerBudgetManager
import com.example.data.local.TargetDeviceEntity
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
import org.json.JSONObject

/**
 * Unified multi-transport router for DeviceLink peer-to-peer and remote control across:
 * - Nearby Connections (automatic P2P Wi-Fi Direct / BLE)
 * - Tailscale Mesh (long-distance 100.64.0.0/10 VPN)
 * - Wi-Fi + mDNS (Play-Services-free LAN discovery & TCP)
 * - Bluetooth RFCOMM (completely offline local fallback)
 * - Wear OS Data Layer (paired watch <-> phone via Play Services Wearable API)
 * - Wireless ADB (full shell privilege mode)
 */
class LinkTransportRouter(
    context: Context,
    private val adbClient: AdbTcpClient,
    private val networkInspector: NetworkInspector,
    shizukuBridge: com.example.core.adb.ShizukuBridge? = null
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val securityPolicy = LinkSecurityPolicy(appContext)
    val agent = LocalDeviceLinkAgent(
        appContext,
        securityPolicy,
        shizukuBridge,
        localShellChecker = {
            val host = adbClient.connectedEndpoint.value.orEmpty().substringBefore(":")
            adbClient.isConnected() && (host == "127.0.0.1" || host == "localhost" || host == "::1")
        },
        localShellExecutor = { cmd ->
            val host = adbClient.connectedEndpoint.value.orEmpty().substringBefore(":")
            if (adbClient.isConnected() && (host == "127.0.0.1" || host == "localhost" || host == "::1")) {
                adbClient.shell(cmd, 5_000L)
            } else {
                Result.failure(IllegalStateException("Local ADB not connected"))
            }
        }
    )
    val tcpChannel = LinkTcpChannel(agent, securityPolicy, appContext)
    val nearby = NearbyConnectionsTransport(appContext, agent, securityPolicy)
    val wifiMdns = WifiMdnsLinkTransport(appContext, tcpChannel)
    val tailscale = TailscaleLinkTransport(networkInspector)
    val rfcomm = BluetoothRfcommTransport(appContext, agent)
    val wearDataLayer = WearDataLayerTransport(appContext, agent)

    @Volatile
    private var peerAuthToken: String = ""

    fun updateLinkAuthToken(token: String) {
        val clean = token.trim()
        if (clean.isNotBlank()) {
            peerAuthToken = clean
            securityPolicy.updateAuthToken(clean)
        }
    }

    private val _state = MutableStateFlow(LinkTransportState())
    val state: StateFlow<LinkTransportState> = _state.asStateFlow()

    @Volatile
    private var activeTcpTransport: LinkTransportType? = null

    /**
     * When the user explicitly disconnects while viewing the watch, we detach the Link screen UI
     * from the watch target while keeping [wearDataLayer] connected in the background.
     */
    @Volatile
    private var linkViewDetachedFromWatch: Boolean = false

    @Volatile
    private var controllingLocalDevice: Boolean = false

    @Volatile
    private var cachedSavedDevices: List<TargetDeviceEntity> = emptyList()

    @Volatile
    private var cachedExtraTailscalePeers: List<Pair<String, String>> = emptyList()

    private var scanJob: Job? = null
    private var scanAutoStopJob: Job? = null
    @Volatile private var powerBudgetManager: PowerBudgetManager? = null

    fun setPowerBudgetManager(manager: PowerBudgetManager) {
        powerBudgetManager = manager
    }

    /**
     * Stops active BLE/Nearby/mDNS discovery and pauses heavy radio advertising when the app
     * moves to the background (unless a direct peer is actively connected).
     */
    fun onAppForegroundChanged(inForeground: Boolean) {
        if (!inForeground) {
            stopDiscovery()
            if (!_state.value.isDirectPeerConnected) {
                nearby.stopAdvertising()
                wifiMdns.stopAdvertising()
            }
        } else if (_state.value.hostServerRunning) {
            if (tcpChannel.isServerRunning()) {
                wifiMdns.startAdvertising()
            }
            if (nearby.isPlayServicesAvailable() && hasNearbyPermissions()) {
                nearby.startAdvertising()
            }
        }
    }

    init {
        scope.launch {
            kotlinx.coroutines.flow.combine(
                nearby.peers,
                wifiMdns.peers,
                tailscale.peers,
                rfcomm.peers,
                wearDataLayer.peers
            ) { nPeers, mPeers, tPeers, bPeers, wPeers ->
                (nPeers + mPeers + tPeers + bPeers + wPeers).distinctBy { it.id }
            }.collect { merged ->
                _state.update { it.copy(discoveredPeers = merged) }
                recomputeState()
            }
        }

        scope.launch {
            adbClient.connectionState.collect { recomputeState() }
        }
        scope.launch {
            nearby.connectedEndpointId.collect { recomputeState() }
        }
        scope.launch {
            rfcomm.connectedAddress.collect { recomputeState() }
        }
        scope.launch {
            wearDataLayer.connectedNodeId.collect { recomputeState() }
        }
        scope.launch {
            wearDataLayer.connectedNodeName.collect { recomputeState() }
        }
        scope.launch {
            nearby.isDiscovering.collect { recomputeState() }
        }
        scope.launch {
            wifiMdns.isScanning.collect { recomputeState() }
        }
        scope.launch {
            rfcomm.isScanning.collect { recomputeState() }
        }

        refreshAvailability()
        setHostServerEnabled(true)
    }

    fun selectTransport(type: LinkTransportType) {
        if (type != LinkTransportType.NEARBY) {
            nearby.stopAdvertising()
            nearby.stopDiscovery()
        }
        _state.update { it.copy(selectedTransport = type, lastError = null) }
        refreshAvailability()
        recomputeState()
    }

    fun cycleTransport(): LinkTransportType {
        val list = LinkTransportType.cycleOrder
        val curIdx = list.indexOf(_state.value.selectedTransport)
        val next = list[(curIdx + 1) % list.size]
        selectTransport(next)
        return next
    }

    fun setHostServerEnabled(enabled: Boolean) {
        if (enabled) {
            val port = runCatching { tcpChannel.startServer(LINK_TCP_PORT) }.getOrDefault(LINK_TCP_PORT)
            if (port > 0) {
                wifiMdns.startAdvertising()
            }
            if (rfcomm.isBluetoothEnabled() && rfcomm.hasConnectPermission()) {
                rfcomm.startServer()
            }
            if (wearDataLayer.isPlayServicesAvailable()) {
                wearDataLayer.startListening()
            }
            // Do NOT auto-start Google Nearby Connections advertising globally:
            // Nearby overwrites the device's Bluetooth Classic adapter name with a Base64 header
            // and disrupts normal Bluetooth pairing/connections. Only advertise when NEARBY is selected.
            if (_state.value.selectedTransport == LinkTransportType.NEARBY &&
                nearby.isPlayServicesAvailable() && hasNearbyPermissions()
            ) {
                nearby.startAdvertising()
            } else {
                nearby.stopAdvertising()
            }
        } else {
            wifiMdns.stopAdvertising()
            tcpChannel.stopServer()
            nearby.stopAdvertising()
            rfcomm.stopServer()
            // Keep Wear Data Layer companion listener alive so the watch stays always connected
        }
        _state.update { it.copy(hostServerRunning = enabled) }
        recomputeState()
    }

    fun updateCachedTargets(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList()
    ) {
        cachedSavedDevices = savedDevices
        if (extraTailscalePeers.isNotEmpty()) {
            cachedExtraTailscalePeers = extraTailscalePeers
        }
    }

    fun refreshAvailability(): TransportAvailability {
        val net = networkInspector.readSnapshot()
        val avail = TransportAvailability(
            playServicesAvailable = nearby.isPlayServicesAvailable(),
            nearbyPermissionsGranted = hasNearbyPermissions(),
            bluetoothPermissionsGranted = rfcomm.hasConnectPermission(),
            localNetworkPermissionGranted = hasLocalNetworkPermission(),
            bluetoothEnabled = rfcomm.isBluetoothEnabled(),
            tailscaleActive = net.isTailscaleActive,
            localTailscaleIp = net.tailscaleIp,
            localLanIp = net.lanIp
        )
        _state.update { it.copy(availability = avail) }
        return avail
    }

    fun scanForPeers(
        savedDevices: List<TargetDeviceEntity> = cachedSavedDevices,
        extraTailscalePeers: List<Pair<String, String>> = cachedExtraTailscalePeers,
        scanAllTransports: Boolean = false
    ) {
        cachedSavedDevices = savedDevices
        if (extraTailscalePeers.isNotEmpty()) {
            cachedExtraTailscalePeers = extraTailscalePeers
        }
        val avail = refreshAvailability()
        val target = _state.value.selectedTransport
        scanJob?.cancel()
        _state.update { it.copy(isScanning = true, lastError = null) }
        recomputeState()

        if (_state.value.hostServerRunning) {
            setHostServerEnabled(true)
        }

        scanJob = scope.launch {
            try {
                if (isActive && (scanAllTransports || target == LinkTransportType.NEARBY)) {
                    if (avail.playServicesAvailable && avail.nearbyPermissionsGranted) {
                        if (target == LinkTransportType.NEARBY) {
                            nearby.startAdvertising()
                        }
                        nearby.startDiscovery()
                    }
                }
                if (isActive && (scanAllTransports || target == LinkTransportType.AUTO || target == LinkTransportType.WIFI_MDNS || target == LinkTransportType.WIRELESS_ADB)) {
                    wifiMdns.startDiscovery()
                    tailscale.refreshTailscalePeers(cachedSavedDevices, cachedExtraTailscalePeers)
                }
                if (isActive && (scanAllTransports || target == LinkTransportType.AUTO || target == LinkTransportType.BT_RFCOMM)) {
                    rfcomm.startBluetoothDiscovery()
                }
                if (isActive && (scanAllTransports || target == LinkTransportType.AUTO || target == LinkTransportType.WEAR_DATA_LAYER)) {
                    if (avail.playServicesAvailable) {
                        wearDataLayer.refreshConnectedNodes()
                    }
                }
            } finally {
                scanJob = null
                recomputeState()
            }
        }

        // Automatically stop active BLE/Nearby/mDNS/BT radio scanning after power-aware window
        scanAutoStopJob?.cancel()
        val timeoutMs = powerBudgetManager?.current()?.discoveryTimeoutMs ?: 20_000L
        scanAutoStopJob = scope.launch {
            delay(timeoutMs)
            stopDiscovery()
        }
    }

    fun stopDiscovery() {
        scanJob?.cancel()
        scanJob = null
        scanAutoStopJob?.cancel()
        scanAutoStopJob = null
        nearby.stopDiscovery()
        if (_state.value.selectedTransport != LinkTransportType.NEARBY) {
            nearby.stopAdvertising()
        }
        wifiMdns.stopDiscovery()
        rfcomm.stopBluetoothDiscovery()
        _state.update { it.copy(isScanning = false) }
        recomputeState()
    }

    suspend fun connectPeer(peer: DiscoveredLinkPeer): Result<Unit> {
        _state.update {
            it.copy(
                status = TransportLinkStatus.CONNECTING,
                statusDetail = "Connecting to ${peer.name} via ${peer.transport.shortLabel}…",
                lastError = null
            )
        }

        // Disconnect any other non-wear direct P2P link first, keeping the Wear OS watch always connected
        controllingLocalDevice = false
        disconnectNonWearDirectPeers()
        linkViewDetachedFromWatch = false

        val result: Result<Unit> = when (peer.transport) {
            LinkTransportType.NEARBY -> nearby.connect(peer.address)
            LinkTransportType.WIFI_MDNS -> {
                val host = peer.address.substringBefore(":")
                val port = peer.address.substringAfter(":", LINK_TCP_PORT.toString()).toIntOrNull() ?: LINK_TCP_PORT
                activeTcpTransport = LinkTransportType.WIFI_MDNS
                tcpChannel.connectClient(
                    host = host,
                    port = port,
                    authToken = peerAuthToken.ifBlank { null }
                ).onFailure { activeTcpTransport = null }
            }
            LinkTransportType.BT_RFCOMM -> rfcomm.connect(peer.address)
            LinkTransportType.WEAR_DATA_LAYER -> {
                if (wearDataLayer.connectedNodeId.value == peer.address) {
                    Result.success(Unit)
                } else {
                    wearDataLayer.connect(peer.address)
                }
            }
            LinkTransportType.WIRELESS_ADB, LinkTransportType.AUTO ->
                Result.failure(IllegalArgumentException("Use ADB connection flow for Wireless ADB"))
        }

        result.onSuccess {
            _state.update {
                it.copy(
                    selectedTransport = if (it.selectedTransport == LinkTransportType.AUTO) LinkTransportType.AUTO else peer.transport,
                    activeTransport = peer.transport,
                    connectedPeer = peer,
                    status = TransportLinkStatus.CONNECTED,
                    lastError = null
                )
            }
            recomputeState()
        }.onFailure {
            _state.update {
                it.copy(
                    status = TransportLinkStatus.ERROR,
                    lastError = "Failed to connect (${peer.transport.shortLabel})"
                )
            }
            recomputeState()
        }
        return result
    }

    /**
     * Focuses the Link page back onto the already-connected Wear OS watch without dropping any session.
     */
    suspend fun switchActiveLinkToWatch(): Result<Unit> {
        val watchPeer = _state.value.connectedWatchPeer
            ?: wearDataLayer.peers.value.firstOrNull()
            ?: return Result.failure(IllegalStateException("No paired Wear OS watch available"))
        return connectPeer(watchPeer)
    }

    suspend fun connectManualTailscalePeer(host: String, label: String = ""): Result<Unit> {
        val clean = host.trim()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Enter a LAN, Tailscale, or WireGuard IP"))
        tailscale.addManualPeer(clean, label)
        val peer = DiscoveredLinkPeer(
            id = "wifi:$clean:$LINK_TCP_PORT",
            name = label.ifBlank { clean },
            transport = LinkTransportType.WIFI_MDNS,
            address = "$clean:$LINK_TCP_PORT",
            detail = "Direct TLS • $clean",
            isPlayServicesFree = true
        )
        return connectPeer(peer)
    }

    private fun disconnectNonWearDirectPeers() {
        nearby.disconnect()
        tcpChannel.disconnectClient()
        activeTcpTransport = null
        rfcomm.disconnect()
    }

    fun connectLocalDevice() {
        disconnectNonWearDirectPeers()
        if (wearDataLayer.connectedNodeId.value != null) {
            linkViewDetachedFromWatch = true
        }
        controllingLocalDevice = true
        agent.ensureStateObserversRegistered()
        _state.update { it.copy(connectedPeer = null, isControllingLocalDevice = true, lastError = null) }
        recomputeState()
    }

    fun disconnectDirectPeersOnly(includeWear: Boolean = false) {
        val wasViewingWatchOnly = currentLiveDirectTransport() == LinkTransportType.WEAR_DATA_LAYER
        controllingLocalDevice = false
        disconnectNonWearDirectPeers()
        if (includeWear) {
            wearDataLayer.disconnect()
            linkViewDetachedFromWatch = false
        } else if (wasViewingWatchOnly) {
            // Detach Link screen focus from the watch while keeping the watch companion live in background
            linkViewDetachedFromWatch = true
        }
        _state.update { it.copy(connectedPeer = null, isControllingLocalDevice = false) }
        recomputeState()
    }

    fun isUsingDirectPeerTransport(): Boolean {
        return controllingLocalDevice || currentLiveDirectTransport() != null
    }

    fun isAnyLinkConnected(): Boolean {
        return controllingLocalDevice || currentLiveDirectTransport() != null || adbClient.isConnected()
    }

    fun isWatchConnected(): Boolean {
        return wearDataLayer.connectedNodeId.value != null
    }

    private fun currentLiveDirectTransport(): LinkTransportType? {
        if (nearby.connectedEndpointId.value != null) return LinkTransportType.NEARBY
        if (tcpChannel.isClientConnected()) return activeTcpTransport ?: LinkTransportType.WIFI_MDNS
        if (rfcomm.connectedAddress.value != null) return LinkTransportType.BT_RFCOMM
        if (wearDataLayer.connectedNodeId.value != null && !linkViewDetachedFromWatch) {
            return LinkTransportType.WEAR_DATA_LAYER
        }
        return null
    }

    suspend fun sendRpc(op: String, args: JSONObject = JSONObject(), timeoutMs: Long = 8_000L): Result<LinkRpcResponse> {
        if (controllingLocalDevice) {
            val response = agent.handleRequest(
                LinkRpcRequest(
                    id = "local_${System.nanoTime()}",
                    op = op,
                    args = args
                )
            )
            return if (response.ok) {
                Result.success(response)
            } else {
                Result.failure(IllegalStateException(response.error ?: "Local device command failed"))
            }
        }
        return when (currentLiveDirectTransport()) {
            LinkTransportType.NEARBY -> nearby.sendRequest(op, args, timeoutMs)
            LinkTransportType.WIFI_MDNS -> tcpChannel.sendRequest(op, args, timeoutMs)
            LinkTransportType.BT_RFCOMM -> rfcomm.sendRequest(op, args, timeoutMs)
            LinkTransportType.WEAR_DATA_LAYER -> wearDataLayer.sendRequest(op, args, timeoutMs)
            else -> Result.failure(IllegalStateException("No direct Link peer transport connected"))
        }
    }

    private fun recomputeState() {
        val avail = _state.value.availability
        val selected = _state.value.selectedTransport
        val liveDirect = currentLiveDirectTransport()
        val adbConnected = adbClient.isConnected()
        val adbConnecting = adbClient.connectionState.value == AdbConnectionState.CONNECTING

        val active: LinkTransportType = when {
            liveDirect != null && (selected == LinkTransportType.AUTO || selected == liveDirect) -> liveDirect
            liveDirect != null && !adbConnected -> liveDirect
            adbConnected -> LinkTransportType.WIRELESS_ADB
            selected != LinkTransportType.AUTO -> selected
            avail.playServicesAvailable && avail.nearbyPermissionsGranted ->
                LinkTransportType.NEARBY
            !avail.playServicesAvailable || avail.tailscaleActive || !avail.localLanIp.isNullOrBlank() ->
                LinkTransportType.WIFI_MDNS
            else -> LinkTransportType.WIRELESS_ADB
        }

        val peer: DiscoveredLinkPeer? = when (liveDirect) {
            LinkTransportType.NEARBY -> DiscoveredLinkPeer(
                id = "nearby:${nearby.connectedEndpointId.value}",
                name = nearby.connectedPeerName.value ?: "Nearby Peer",
                transport = LinkTransportType.NEARBY,
                address = nearby.connectedEndpointId.value.orEmpty(),
                detail = "Nearby Connections P2P"
            )
            LinkTransportType.WIFI_MDNS -> DiscoveredLinkPeer(
                id = "wifi:${tcpChannel.connectedHostPort}",
                name = _state.value.connectedPeer?.name ?: tcpChannel.connectedHostPort ?: "Wi-Fi Peer",
                transport = LinkTransportType.WIFI_MDNS,
                address = tcpChannel.connectedHostPort.orEmpty(),
                detail = if (tcpChannel.tlsEnabled) "Wi-Fi TLS • ${tcpChannel.connectedHostPort}" else "Wi-Fi • ${tcpChannel.connectedHostPort}",
                isPlayServicesFree = true
            )
            LinkTransportType.BT_RFCOMM -> DiscoveredLinkPeer(
                id = "rfcomm:${rfcomm.connectedAddress.value}",
                name = rfcomm.connectedName.value ?: "BT RFCOMM Peer",
                transport = LinkTransportType.BT_RFCOMM,
                address = rfcomm.connectedAddress.value.orEmpty(),
                detail = "Offline Bluetooth RFCOMM",
                isPlayServicesFree = true
            )
            LinkTransportType.WEAR_DATA_LAYER -> DiscoveredLinkPeer(
                id = "wear:${wearDataLayer.connectedNodeId.value}",
                name = wearDataLayer.connectedNodeName.value ?: "Wear Peer",
                transport = LinkTransportType.WEAR_DATA_LAYER,
                address = wearDataLayer.connectedNodeId.value.orEmpty(),
                detail = "Wear OS Data Layer",
                isPlayServicesFree = false
            )
            else -> null
        }

        val activelyScanning = (scanJob?.isActive == true) || nearby.isDiscovering.value || wifiMdns.isScanning.value || rfcomm.isScanning.value

        val status = when {
            controllingLocalDevice || liveDirect != null || adbConnected -> TransportLinkStatus.CONNECTED
            adbConnecting -> TransportLinkStatus.CONNECTING
            activelyScanning -> TransportLinkStatus.DISCOVERING
            (selected == LinkTransportType.NEARBY || selected == LinkTransportType.WEAR_DATA_LAYER) && !avail.playServicesAvailable ->
                TransportLinkStatus.UNAVAILABLE
            selected == LinkTransportType.NEARBY && !avail.nearbyPermissionsGranted ->
                TransportLinkStatus.PERMISSION_REQUIRED
            selected == LinkTransportType.WIFI_MDNS && !avail.localNetworkPermissionGranted ->
                TransportLinkStatus.PERMISSION_REQUIRED
            selected == LinkTransportType.BT_RFCOMM && (!avail.bluetoothPermissionsGranted || !avail.bluetoothEnabled) ->
                if (!avail.bluetoothPermissionsGranted) TransportLinkStatus.PERMISSION_REQUIRED else TransportLinkStatus.UNAVAILABLE
            else -> TransportLinkStatus.IDLE
        }

        val detail = when {
            controllingLocalDevice -> "This Device • ${Build.MODEL.orEmpty().ifBlank { "Local Settings" }}"
            liveDirect != null && peer != null -> "${peer.transport.title} • ${peer.name}"
            adbConnected -> "Wireless ADB • ${adbClient.connectedEndpoint.value ?: "Connected"}"
            status == TransportLinkStatus.DISCOVERING -> "Searching for Link devices…"
            status == TransportLinkStatus.PERMISSION_REQUIRED && selected == LinkTransportType.WIFI_MDNS ->
                "Grant Local Network permission for Wi-Fi mDNS (Android 17+)"
            status == TransportLinkStatus.PERMISSION_REQUIRED -> "Grant Nearby/Bluetooth permissions in Link Settings"
            status == TransportLinkStatus.UNAVAILABLE && selected == LinkTransportType.NEARBY ->
                "Google Play Services missing — use Wi-Fi mDNS or RFCOMM"
            status == TransportLinkStatus.UNAVAILABLE && selected == LinkTransportType.WEAR_DATA_LAYER ->
                "Google Play Services Wearable API unavailable"
            status == TransportLinkStatus.UNAVAILABLE && selected == LinkTransportType.BT_RFCOMM ->
                "Enable Bluetooth to connect offline RFCOMM peers"
            else -> selected.subtitle
        }

        val watchNodeId = wearDataLayer.connectedNodeId.value
        val watchPeer: DiscoveredLinkPeer? = if (!watchNodeId.isNullOrBlank()) {
            DiscoveredLinkPeer(
                id = "wear:$watchNodeId",
                name = wearDataLayer.connectedNodeName.value ?: "Wear Watch",
                transport = LinkTransportType.WEAR_DATA_LAYER,
                address = watchNodeId,
                detail = "Wear OS Data Layer",
                isPlayServicesFree = false
            )
        } else {
            null
        }

        _state.update {
            it.copy(
                activeTransport = active,
                connectedPeer = peer,
                isControllingLocalDevice = controllingLocalDevice,
                isWatchConnected = watchPeer != null,
                connectedWatchPeer = watchPeer,
                tlsEnabled = tcpChannel.tlsEnabled,
                isScanning = activelyScanning,
                status = status,
                statusDetail = detail
            )
        }
    }

    fun hasLocalNetworkPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 37) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNearbyPermissions(): Boolean {
        return requiredNearbyPermissions().all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun requiredNearbyPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 37) {
            add(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun requiredBluetoothPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
    }

    fun release() {
        stopDiscovery()
        setHostServerEnabled(false)
        wearDataLayer.stopListening()
        disconnectDirectPeersOnly(includeWear = true)
        agent.release()
        tcpChannel.release()
        rfcomm.release()
        nearby.release()
    }
}
