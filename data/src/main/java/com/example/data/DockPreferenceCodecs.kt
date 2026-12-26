package com.example.data

import com.example.core.moonlight.MoonlightAudioBitrate
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.tailnet.EmbeddedTailnetConfig
import org.json.JSONObject

internal fun encodeTailnetConfig(cfg: EmbeddedTailnetConfig): String = JSONObject().apply {
    put("controlUrl", cfg.controlUrl)
    put("hostname", cfg.hostname)
    put("authKey", cfg.authKey)
    put("upstreamProxyAddress", cfg.upstreamProxyAddress)
    put("useBuiltInBrowserForTailnet", cfg.useBuiltInBrowserForTailnet)
    put("acceptDns", cfg.acceptDns)
    put("acceptRoutes", cfg.acceptRoutes)
    put("exitNode", cfg.exitNode)
    put("advertiseRoutes", cfg.advertiseRoutes)
    put("bypassLocalLan", cfg.bypassLocalLan)
    put("mtu", cfg.mtu)
}.toString()

internal fun decodeTailnetConfig(raw: String): EmbeddedTailnetConfig {
    if (raw.isBlank()) return EmbeddedTailnetConfig()
    return runCatching {
        val o = JSONObject(raw)
        EmbeddedTailnetConfig(
            controlUrl = o.optString("controlUrl", EmbeddedTailnetConfig.DEFAULT_CONTROL_URL)
                .ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL },
            hostname = o.optString("hostname", "docklink-android").ifBlank { "docklink-android" },
            authKey = o.optString("authKey", ""),
            upstreamProxyAddress = o.optString("upstreamProxyAddress", "127.0.0.1:1055"),
            useBuiltInBrowserForTailnet = o.optBoolean("useBuiltInBrowserForTailnet", true),
            acceptDns = o.optBoolean("acceptDns", true),
            acceptRoutes = o.optBoolean("acceptRoutes", true),
            exitNode = o.optString("exitNode", ""),
            advertiseRoutes = o.optString("advertiseRoutes", ""),
            bypassLocalLan = o.optBoolean("bypassLocalLan", true),
            mtu = o.optInt("mtu", 1280).coerceIn(1100, 1500)
        )
    }.getOrDefault(EmbeddedTailnetConfig())
}

internal fun encodeMoonlightVPlusConfig(cfg: MoonlightVPlusConfig): String = JSONObject().apply {
    put("backgroundPlay", cfg.backgroundPlay)
    put("adaptiveBitrate", cfg.adaptiveBitrate)
    put("adaptiveFloorMbps", cfg.adaptiveFloorMbps.toDouble())
    put("adaptiveCeilingMbps", cfg.adaptiveCeilingMbps.toDouble())
    put("framePacing", cfg.framePacing.id)
    put("preferredCodec", cfg.preferredCodec.id)
    put("chroma444", cfg.chroma444)
    put("hdrEnabled", cfg.hdrEnabled)
    put("virtualDisplayOnHost", cfg.virtualDisplayOnHost)
    put("audioChannels", cfg.audioChannels.id)
    put("audioBitrate", cfg.audioBitrate.id)
    put("audioLatency", cfg.audioLatency.id)
    put("muteClientAudio", cfg.muteClientAudio)
    put("micPassthrough", cfg.micPassthrough)
    put("playAudioOnHost", cfg.playAudioOnHost)
    put("touchMode", cfg.touchMode.id)
    put("controllerSpoof", cfg.controllerSpoof.id)
    put("brightnessSyncMode", cfg.brightnessSyncMode.id)
    put("syncedBrightnessPct", cfg.syncedBrightnessPct)
    put("wolEnabled", cfg.wolEnabled)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("hostRoute", cfg.hostRoute.id)
    put("showStatsOverlay", cfg.showStatsOverlay)
    put("rumbleEnabled", cfg.rumbleEnabled)
    put("gyroAimEnabled", cfg.gyroAimEnabled)
    put("selectedAppId", cfg.selectedAppId)
    put("selectedAppTitle", cfg.selectedAppTitle)
    put("activeHostId", cfg.activeHostId)
    put("lowLatencyDecode", cfg.lowLatencyDecode)
    put("unlockFps", cfg.unlockFps)
    put("fullColorRange", cfg.fullColorRange)
    put("sopsEnabled", cfg.sopsEnabled)
    put("clipboardSync", cfg.clipboardSync)
    put("quitOnDisconnect", cfg.quitOnDisconnect)
    put("swapFaceButtons", cfg.swapFaceButtons)
    put("invertScroll", cfg.invertScroll)
    put("stickDeadzonePct", cfg.stickDeadzonePct)
    put("volumeKeysRemote", cfg.volumeKeysRemote)
    put("hostMacAddress", cfg.hostMacAddress)
    put("videoStretchMode", cfg.videoStretchMode.id)
    put("backButtonAction", cfg.backButtonAction.id)
    put("steamAppId", cfg.steamAppId)
    put("steamAutoLaunchAppId", cfg.steamAutoLaunchAppId)
    put("savedSteamGames", com.example.core.steam.SteamGameShortcut.encodeList(cfg.savedSteamGames))
    put(
        "savedHosts",
        org.json.JSONArray().apply {
            cfg.savedHosts.forEach { host ->
                put(
                    JSONObject().apply {
                        put("id", host.id)
                        put("name", host.name)
                        put("lanHost", host.lanHost)
                        put("tailnetHost", host.tailnetHost)
                        put("wireguardHost", host.wireguardHost)
                        put("isPaired", host.isPaired)
                        put("macAddress", host.macAddress)
                        put("uniqueId", host.uniqueId)
                        put("hostName", host.hostName)
                        put("externalHost", host.externalHost)
                        put("ipv6Host", host.ipv6Host)
                    }
                )
            }
        }
    )
}.toString()

internal fun decodeMoonlightVPlusConfig(raw: String): MoonlightVPlusConfig {
    if (raw.isBlank()) return MoonlightVPlusConfig()
    return runCatching {
        val o = JSONObject(raw)
        val hostsArr = o.optJSONArray("savedHosts")
        val parsedHosts = buildList {
            if (hostsArr != null) {
                for (i in 0 until hostsArr.length()) {
                    val h = hostsArr.optJSONObject(i) ?: continue
                    val id = h.optString("id", "").trim()
                    if (id.isNotBlank()) {
                        add(
                            com.example.core.moonlight.SunshineHostProfile(
                                id = id,
                                name = h.optString("name", ""),
                                lanHost = h.optString("lanHost", ""),
                                tailnetHost = h.optString("tailnetHost", ""),
                                wireguardHost = h.optString("wireguardHost", ""),
                                isPaired = h.optBoolean("isPaired", false),
                                macAddress = h.optString("macAddress", ""),
                                uniqueId = h.optString("uniqueId", ""),
                                hostName = h.optString("hostName", ""),
                                externalHost = h.optString("externalHost", ""),
                                ipv6Host = h.optString("ipv6Host", "")
                            )
                        )
                    }
                }
            }
        }
        MoonlightVPlusConfig(
            backgroundPlay = o.optBoolean("backgroundPlay", true),
            adaptiveBitrate = o.optBoolean("adaptiveBitrate", true),
            adaptiveFloorMbps = o.optDouble("adaptiveFloorMbps", 4.0).toFloat().coerceIn(1f, 100f),
            adaptiveCeilingMbps = o.optDouble("adaptiveCeilingMbps", 50.0).toFloat().coerceIn(4f, 150f),
            framePacing = MoonlightFramePacingMode.fromId(o.optString("framePacing")),
            preferredCodec = MoonlightPreferredCodec.fromId(o.optString("preferredCodec")),
            chroma444 = o.optBoolean("chroma444", false),
            hdrEnabled = o.optBoolean("hdrEnabled", false),
            virtualDisplayOnHost = o.optBoolean("virtualDisplayOnHost", true),
            audioChannels = MoonlightAudioChannels.fromId(o.optString("audioChannels")),
            audioBitrate = MoonlightAudioBitrate.fromId(o.optString("audioBitrate")),
            audioLatency = MoonlightAudioLatency.fromId(o.optString("audioLatency")),
            muteClientAudio = o.optBoolean("muteClientAudio", false),
            micPassthrough = o.optBoolean("micPassthrough", false),
            playAudioOnHost = o.optBoolean("playAudioOnHost", false),
            touchMode = MoonlightTouchMode.fromId(o.optString("touchMode")),
            controllerSpoof = MoonlightControllerSpoof.fromId(o.optString("controllerSpoof")),
            brightnessSyncMode = MoonlightBrightnessSyncMode.fromId(o.optString("brightnessSyncMode")),
            syncedBrightnessPct = o.optInt("syncedBrightnessPct", 70).coerceIn(1, 100),
            wolEnabled = o.optBoolean("wolEnabled", false),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            hostRoute = MoonlightHostRoute.fromId(o.optString("hostRoute")),
            showStatsOverlay = o.optBoolean("showStatsOverlay", true),
            rumbleEnabled = o.optBoolean("rumbleEnabled", true),
            gyroAimEnabled = o.optBoolean("gyroAimEnabled", false),
            selectedAppId = o.optInt("selectedAppId", 0),
            selectedAppTitle = o.optString("selectedAppTitle", "Desktop").ifBlank { "Desktop" },
            savedHosts = parsedHosts,
            activeHostId = o.optString("activeHostId", ""),
            lowLatencyDecode = o.optBoolean("lowLatencyDecode", true),
            unlockFps = o.optBoolean("unlockFps", false),
            fullColorRange = o.optBoolean("fullColorRange", false),
            sopsEnabled = o.optBoolean("sopsEnabled", true),
            clipboardSync = o.optBoolean("clipboardSync", true),
            quitOnDisconnect = o.optBoolean("quitOnDisconnect", false),
            swapFaceButtons = o.optBoolean("swapFaceButtons", false),
            invertScroll = o.optBoolean("invertScroll", false),
            stickDeadzonePct = o.optInt("stickDeadzonePct", 5).coerceIn(0, 30),
            volumeKeysRemote = o.optBoolean("volumeKeysRemote", false),
            hostMacAddress = o.optString("hostMacAddress", ""),
            videoStretchMode = com.example.core.moonlight.MoonlightVideoStretchMode.fromId(
                o.optString("videoStretchMode")
            ),
            backButtonAction = com.example.core.moonlight.MoonlightBackButtonAction.fromId(
                o.optString("backButtonAction")
            ),
            steamAppId = o.optString("steamAppId", "").filter { it.isDigit() },
            steamAutoLaunchAppId = o.optBoolean("steamAutoLaunchAppId", false),
            savedSteamGames = com.example.core.steam.SteamGameShortcut.decodeList(o.optJSONArray("savedSteamGames"))
        )
    }.getOrDefault(MoonlightVPlusConfig())
}

internal fun encodeVncConfig(cfg: com.example.core.vnc.VncConfig): String = JSONObject().apply {
    put("hostRoute", cfg.hostRoute.id)
    put("lanHost", cfg.lanHost)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("port", cfg.port)
    put("username", cfg.username)
    put("password", cfg.password)
    put("preferredAppPackage", cfg.preferredAppPackage)
    put("encoding", cfg.encoding.id)
    put("colorDepth", cfg.colorDepth.id)
    put("scaleMode", cfg.scaleMode.id)
    put("inputMode", cfg.inputMode.id)
    put("compressionLevel", cfg.compressionLevel)
    put("jpegQuality", cfg.jpegQuality)
    put("viewOnly", cfg.viewOnly)
    put("sharedSession", cfg.sharedSession)
    put("clipboardSync", cfg.clipboardSync)
    put("useTls", cfg.useTls)
    put("showRemoteCursor", cfg.showRemoteCursor)
    put("ignoreBell", cfg.ignoreBell)
    put("keepScreenAwake", cfg.keepScreenAwake)
    put("autoReconnect", cfg.autoReconnect)
    put("lowLatencyNoDelay", cfg.lowLatencyNoDelay)
}.toString()

internal fun decodeVncConfig(raw: String): com.example.core.vnc.VncConfig {
    if (raw.isBlank()) return com.example.core.vnc.VncConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.vnc.VncConfig(
            hostRoute = com.example.core.vnc.VncHostRoute.fromId(o.optString("hostRoute")),
            lanHost = o.optString("lanHost", ""),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            port = o.optInt("port", 5900).coerceIn(1, 65535),
            username = o.optString("username", ""),
            password = o.optString("password", ""),
            preferredAppPackage = o.optString("preferredAppPackage", ""),
            encoding = com.example.core.vnc.VncEncoding.fromId(o.optString("encoding")),
            colorDepth = com.example.core.vnc.VncColorDepth.fromId(o.optString("colorDepth")),
            scaleMode = com.example.core.vnc.VncScaleMode.fromId(o.optString("scaleMode")),
            inputMode = com.example.core.vnc.VncInputMode.fromId(o.optString("inputMode")),
            compressionLevel = o.optInt("compressionLevel", 6).coerceIn(0, 9),
            jpegQuality = o.optInt("jpegQuality", 6).coerceIn(0, 9),
            viewOnly = o.optBoolean("viewOnly", false),
            sharedSession = o.optBoolean("sharedSession", true),
            clipboardSync = o.optBoolean("clipboardSync", true),
            useTls = o.optBoolean("useTls", false),
            showRemoteCursor = o.optBoolean("showRemoteCursor", true),
            ignoreBell = o.optBoolean("ignoreBell", false),
            keepScreenAwake = o.optBoolean("keepScreenAwake", true),
            autoReconnect = o.optBoolean("autoReconnect", true),
            lowLatencyNoDelay = o.optBoolean("lowLatencyNoDelay", true)
        )
    }.getOrDefault(com.example.core.vnc.VncConfig())
}

internal fun encodeFreeRdpConfig(cfg: com.example.core.rdp.FreeRdpConfig): String = JSONObject().apply {
    put("hostRoute", cfg.hostRoute.id)
    put("lanHost", cfg.lanHost)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("port", cfg.port)
    put("username", cfg.username)
    put("domain", cfg.domain)
    put("password", cfg.password)
    put("securityMode", cfg.securityMode.id)
    put("colorDepth", cfg.colorDepth.id)
    put("audioMode", cfg.audioMode.id)
    put("gfxRemoteFx", cfg.gfxRemoteFx)
    put("dynamicResize", cfg.dynamicResize)
    put("clipboardSync", cfg.clipboardSync)
    put("driveRedirect", cfg.driveRedirect)
    put("micRedirect", cfg.micRedirect)
    put("multiMonitor", cfg.multiMonitor)
    put("ignoreCertErrors", cfg.ignoreCertErrors)
    put("fontSmoothing", cfg.fontSmoothing)
    put("compression", cfg.compression)
    put("keepAliveSec", cfg.keepAliveSec)
}.toString()

internal fun decodeFreeRdpConfig(raw: String): com.example.core.rdp.FreeRdpConfig {
    if (raw.isBlank()) return com.example.core.rdp.FreeRdpConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.rdp.FreeRdpConfig(
            hostRoute = com.example.core.rdp.RdpHostRoute.fromId(o.optString("hostRoute")),
            lanHost = o.optString("lanHost", ""),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            port = o.optInt("port", 3389).coerceIn(1, 65535),
            username = o.optString("username", ""),
            domain = o.optString("domain", ""),
            password = o.optString("password", ""),
            securityMode = com.example.core.rdp.RdpSecurityMode.fromId(o.optString("securityMode")),
            colorDepth = com.example.core.rdp.RdpColorDepth.fromId(o.optString("colorDepth")),
            audioMode = com.example.core.rdp.RdpAudioMode.fromId(o.optString("audioMode")),
            gfxRemoteFx = o.optBoolean("gfxRemoteFx", true),
            dynamicResize = o.optBoolean("dynamicResize", true),
            clipboardSync = o.optBoolean("clipboardSync", true),
            driveRedirect = o.optBoolean("driveRedirect", false),
            micRedirect = o.optBoolean("micRedirect", false),
            multiMonitor = o.optBoolean("multiMonitor", false),
            ignoreCertErrors = o.optBoolean("ignoreCertErrors", true),
            fontSmoothing = o.optBoolean("fontSmoothing", true),
            compression = o.optBoolean("compression", true),
            keepAliveSec = o.optInt("keepAliveSec", 30).coerceIn(0, 120)
        )
    }.getOrDefault(com.example.core.rdp.FreeRdpConfig())
}

internal fun encodeWireGuardConfig(cfg: com.example.core.wireguard.EmbeddedWireGuardConfig): String = JSONObject().apply {
    put("endpoint", cfg.endpoint)
    put("peerPublicKey", cfg.peerPublicKey)
    put("privateKey", cfg.privateKey)
    put("presharedKey", cfg.presharedKey)
    put("tunnelIp", cfg.tunnelIp)
    put("peerIp", cfg.peerIp)
    put("allowedIps", cfg.allowedIps)
    put("dnsServers", cfg.dnsServers)
    put("persistentKeepaliveSec", cfg.persistentKeepaliveSec)
    put("mtu", cfg.mtu)
    put("upstreamProxyAddress", cfg.upstreamProxyAddress)
    put("bypassLocalLan", cfg.bypassLocalLan)
    put("useBuiltInBrowserForWg", cfg.useBuiltInBrowserForWg)
}.toString()

internal fun decodeWireGuardConfig(raw: String): com.example.core.wireguard.EmbeddedWireGuardConfig {
    if (raw.isBlank()) return com.example.core.wireguard.EmbeddedWireGuardConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.wireguard.EmbeddedWireGuardConfig(
            endpoint = o.optString("endpoint", ""),
            peerPublicKey = o.optString("peerPublicKey", ""),
            privateKey = o.optString("privateKey", ""),
            presharedKey = o.optString("presharedKey", ""),
            tunnelIp = o.optString("tunnelIp", "10.8.0.2").ifBlank { "10.8.0.2" },
            peerIp = o.optString("peerIp", ""),
            allowedIps = o.optString("allowedIps", "10.8.0.0/24").ifBlank { "10.8.0.0/24" },
            dnsServers = o.optString("dnsServers", "1.1.1.1"),
            persistentKeepaliveSec = o.optInt("persistentKeepaliveSec", 25).coerceIn(0, 120),
            mtu = o.optInt("mtu", 1420).coerceIn(1100, 1500),
            upstreamProxyAddress = o.optString("upstreamProxyAddress", "127.0.0.1:1080"),
            bypassLocalLan = o.optBoolean("bypassLocalLan", true),
            useBuiltInBrowserForWg = o.optBoolean("useBuiltInBrowserForWg", true)
        )
    }.getOrDefault(com.example.core.wireguard.EmbeddedWireGuardConfig())
}

internal fun encodeSyncthingConfig(cfg: com.example.core.syncthing.SyncthingConfig): String = JSONObject().apply {
    put("route", cfg.route.id)
    put("lanHost", cfg.lanHost)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("port", cfg.port)
    put("useHttps", cfg.useHttps)
    put("apiKey", cfg.apiKey)
    put("preferredAppPackage", cfg.preferredAppPackage)
}.toString()

internal fun decodeSyncthingConfig(raw: String): com.example.core.syncthing.SyncthingConfig {
    if (raw.isBlank()) return com.example.core.syncthing.SyncthingConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.syncthing.SyncthingConfig(
            route = com.example.core.syncthing.SyncthingRoute.fromId(o.optString("route")),
            lanHost = o.optString("lanHost", ""),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            port = o.optInt("port", 8384).coerceIn(1, 65535),
            useHttps = o.optBoolean("useHttps", false),
            apiKey = o.optString("apiKey", ""),
            preferredAppPackage = o.optString("preferredAppPackage", "")
        )
    }.getOrDefault(com.example.core.syncthing.SyncthingConfig())
}

internal fun encodeSelfHostedAltIps(cfg: com.example.core.integrations.SelfHostedAltIpsConfig): String = JSONObject().apply {
    put("lanIp", cfg.lanIp)
    put("tailnetIp", cfg.tailnetIp)
    put("wireguardIp", cfg.wireguardIp)
    put("route", cfg.route.id)
}.toString()

internal fun decodeSelfHostedAltIps(raw: String): com.example.core.integrations.SelfHostedAltIpsConfig {
    if (raw.isBlank()) return com.example.core.integrations.SelfHostedAltIpsConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.integrations.SelfHostedAltIpsConfig(
            lanIp = o.optString("lanIp", ""),
            tailnetIp = o.optString("tailnetIp", ""),
            wireguardIp = o.optString("wireguardIp", ""),
            route = com.example.core.integrations.SelfHostedRoute.fromId(o.optString("route"))
        )
    }.getOrDefault(com.example.core.integrations.SelfHostedAltIpsConfig())
}

internal fun encodeRemoteToolsConfig(cfg: com.example.core.remotetools.RemoteToolsConfig): String = JSONObject().apply {
    put("protocol", cfg.protocol.id)
    put("route", cfg.route.id)
    put("lanHost", cfg.lanHost)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("port", cfg.port)
    put("username", cfg.username)
    put("password", cfg.password)
    put("remotePath", cfg.remotePath)
    put("useHttpsForWebDav", cfg.useHttpsForWebDav)
}.toString()

internal fun decodeRemoteToolsConfig(raw: String): com.example.core.remotetools.RemoteToolsConfig {
    if (raw.isBlank()) return com.example.core.remotetools.RemoteToolsConfig()
    return runCatching {
        val o = JSONObject(raw)
        com.example.core.remotetools.RemoteToolsConfig(
            protocol = com.example.core.remotetools.RemoteToolProtocol.fromId(o.optString("protocol")),
            route = com.example.core.remotetools.RemoteToolRoute.fromId(o.optString("route")),
            lanHost = o.optString("lanHost", ""),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            port = o.optInt("port", 22).coerceIn(1, 65535),
            username = o.optString("username", ""),
            password = o.optString("password", ""),
            remotePath = o.optString("remotePath", "/").ifBlank { "/" },
            useHttpsForWebDav = o.optBoolean("useHttpsForWebDav", false)
        )
    }.getOrDefault(com.example.core.remotetools.RemoteToolsConfig())
}

internal fun encodeExtraRemoteConfig(cfg: com.example.core.remotedesktop.ExtraRemoteConfig): String = JSONObject().apply {
    put("protocol", cfg.protocol.id)
    put("routingPreference", cfg.routingPreference.id)
    put("route", cfg.route.id)
    put("lanHost", cfg.lanHost)
    put("tailnetHost", cfg.tailnetHost)
    put("wireguardHost", cfg.wireguardHost)
    put("rustdeskId", cfg.rustdeskId)
    put("rustdeskPassword", cfg.rustdeskPassword)
    put("rustdeskRelayHost", cfg.rustdeskRelayHost)
    put("rustdeskPort", cfg.rustdeskPort)
    put("rustdeskWebUrl", cfg.rustdeskWebUrl)
    put("xpraPort", cfg.xpraPort)
    put("xpraUseHttps", cfg.xpraUseHttps)
    put("xpraDisplay", cfg.xpraDisplay)
    put("xpraSound", cfg.xpraSound)
    put("xpraClipboard", cfg.xpraClipboard)
    put("selkiesPort", cfg.selkiesPort)
    put("selkiesUseHttps", cfg.selkiesUseHttps)
    put("selkiesPath", cfg.selkiesPath)
    put("nomachinePort", cfg.nomachinePort)
    put("nomachineWebPort", cfg.nomachineWebPort)
    put("deskflowPort", cfg.deskflowPort)
    put("deskflowScreenName", cfg.deskflowScreenName)
    put("deskflowUseTls", cfg.deskflowUseTls)
    put("steamPort", cfg.steamPort)
    put("steamAppId", cfg.steamAppId)
    put("steamQuality", cfg.steamQuality.id)
    put("steamHevc", cfg.steamHevc)
    put("steamHardwareDecode", cfg.steamHardwareDecode)
    put("steamLowLatencyNetwork", cfg.steamLowLatencyNetwork)
    put("steamPerformanceOverlay", cfg.steamPerformanceOverlay)
    put("steamMatchDisplayResolution", cfg.steamMatchDisplayResolution)
    put("steamStartDesktop", cfg.steamStartDesktop)
    put("steamHostAudio", cfg.steamHostAudio)
    put("steamAudioChannels", cfg.steamAudioChannels.id)
    put("steamMicPassthrough", cfg.steamMicPassthrough)
    put("steamTouchControls", cfg.steamTouchControls)
    put("chromeRemoteRouting", cfg.chromeRemoteRouting.id)
    put("chromeRemoteWebUrl", cfg.chromeRemoteWebUrl)
    put("chromeRemotePin", cfg.chromeRemotePin)
    put("chromeRemoteClipboardSync", cfg.chromeRemoteClipboardSync)
    put("chromeRemoteFullScreen", cfg.chromeRemoteFullScreen)
    put("chromeRemoteAudio", cfg.chromeRemoteAudio)
    put("disabledProtocols", org.json.JSONArray(cfg.disabledProtocols.toList()))
    put("hiddenProtocols", org.json.JSONArray(cfg.hiddenProtocols.toList()))
    if (cfg.routingByProtocol.isNotEmpty()) {
        val routingObj = JSONObject()
        cfg.routingByProtocol.forEach { (protoId, pref) -> routingObj.put(protoId, pref.id) }
        put("routingByProtocol", routingObj)
    }
}.toString()

internal fun decodeExtraRemoteConfig(raw: String): com.example.core.remotedesktop.ExtraRemoteConfig {
    if (raw.isBlank()) return com.example.core.remotedesktop.ExtraRemoteConfig()
    return runCatching {
        val o = JSONObject(raw)
        val disabledSet = if (o.has("disabledProtocols")) {
            val disabledArr = o.optJSONArray("disabledProtocols")
            buildSet {
                if (disabledArr != null) {
                    for (i in 0 until disabledArr.length()) {
                        disabledArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                }
            }
        } else {
            com.example.core.remotedesktop.ExtraRemoteConfig.DEFAULT_DISABLED_PROTOCOLS
        }
        val hiddenArr = o.optJSONArray("hiddenProtocols")
        val hiddenSet = buildSet {
            if (hiddenArr != null) {
                for (i in 0 until hiddenArr.length()) {
                    hiddenArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                }
            }
        }
        com.example.core.remotedesktop.ExtraRemoteConfig(
            protocol = com.example.core.remotedesktop.ExtraRemoteProtocol.fromId(o.optString("protocol")),
            routingPreference = com.example.core.modules.ClientRoutingPreference.fromId(o.optString("routingPreference")),
            route = com.example.core.remotedesktop.ExtraRemoteRoute.fromId(o.optString("route")),
            lanHost = o.optString("lanHost", ""),
            tailnetHost = o.optString("tailnetHost", ""),
            wireguardHost = o.optString("wireguardHost", ""),
            rustdeskId = o.optString("rustdeskId", ""),
            rustdeskPassword = o.optString("rustdeskPassword", ""),
            rustdeskRelayHost = o.optString("rustdeskRelayHost", ""),
            rustdeskPort = o.optInt("rustdeskPort", 21118).coerceIn(1, 65535),
            rustdeskWebUrl = o.optString("rustdeskWebUrl", "https://web.rustdesk.com").ifBlank { "https://web.rustdesk.com" },
            xpraPort = o.optInt("xpraPort", 14500).coerceIn(1, 65535),
            xpraUseHttps = o.optBoolean("xpraUseHttps", false),
            xpraDisplay = o.optString("xpraDisplay", ":100"),
            xpraSound = o.optBoolean("xpraSound", true),
            xpraClipboard = o.optBoolean("xpraClipboard", true),
            selkiesPort = o.optInt("selkiesPort", 8080).coerceIn(1, 65535),
            selkiesUseHttps = o.optBoolean("selkiesUseHttps", false),
            selkiesPath = o.optString("selkiesPath", "/").ifBlank { "/" },
            nomachinePort = o.optInt("nomachinePort", 4000).coerceIn(1, 65535),
            nomachineWebPort = o.optInt("nomachineWebPort", 4443).coerceIn(1, 65535),
            deskflowPort = o.optInt("deskflowPort", 24800).coerceIn(1, 65535),
            deskflowScreenName = o.optString("deskflowScreenName", "DockLink-Android").ifBlank { "DockLink-Android" },
            deskflowUseTls = o.optBoolean("deskflowUseTls", false),
            steamPort = o.optInt("steamPort", 27036).coerceIn(1, 65535),
            steamAppId = o.optString("steamAppId", ""),
            steamQuality = com.example.core.remotedesktop.SteamStreamQuality.fromId(o.optString("steamQuality")),
            steamHevc = o.optBoolean("steamHevc", true),
            steamHardwareDecode = o.optBoolean("steamHardwareDecode", true),
            steamLowLatencyNetwork = o.optBoolean("steamLowLatencyNetwork", true),
            steamPerformanceOverlay = o.optBoolean("steamPerformanceOverlay", false),
            steamMatchDisplayResolution = o.optBoolean("steamMatchDisplayResolution", true),
            steamStartDesktop = o.optBoolean("steamStartDesktop", false),
            steamHostAudio = o.optBoolean("steamHostAudio", false),
            steamAudioChannels = com.example.core.remotedesktop.SteamAudioChannels.fromId(o.optString("steamAudioChannels")),
            steamMicPassthrough = o.optBoolean("steamMicPassthrough", false),
            steamTouchControls = o.optBoolean("steamTouchControls", true),
            chromeRemoteRouting = com.example.core.modules.ClientRoutingPreference.fromId(o.optString("chromeRemoteRouting")),
            chromeRemoteWebUrl = o.optString("chromeRemoteWebUrl", "https://remotedesktop.google.com/access")
                .ifBlank { "https://remotedesktop.google.com/access" },
            chromeRemotePin = o.optString("chromeRemotePin", ""),
            chromeRemoteClipboardSync = o.optBoolean("chromeRemoteClipboardSync", true),
            chromeRemoteFullScreen = o.optBoolean("chromeRemoteFullScreen", true),
            chromeRemoteAudio = o.optBoolean("chromeRemoteAudio", true),
            disabledProtocols = disabledSet,
            hiddenProtocols = hiddenSet,
            routingByProtocol = buildMap {
                val routingObj = o.optJSONObject("routingByProtocol")
                if (routingObj != null) {
                    val keys = routingObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = routingObj.optString(k)
                        if (k.isNotBlank() && v.isNotBlank()) {
                            put(k, com.example.core.modules.ClientRoutingPreference.fromId(v))
                        }
                    }
                }
            }
        )
    }.getOrDefault(com.example.core.remotedesktop.ExtraRemoteConfig())
}

internal fun encodeButtonBoxLabels(map: Map<Int, String>): String {
    if (map.isEmpty()) return ""
    val obj = JSONObject()
    map.forEach { (k, v) -> obj.put(k.toString(), v) }
    return obj.toString()
}

internal fun decodeButtonBoxLabels(raw: String): Map<Int, String> {
    if (raw.isBlank()) return emptyMap()
    return runCatching {
        val obj = JSONObject(raw)
        val out = LinkedHashMap<Int, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val keyStr = keys.next()
            val idx = keyStr.toIntOrNull() ?: continue
            val label = obj.optString(keyStr).trim().take(12)
            if (idx in 1..128 && label.isNotBlank()) {
                out[idx] = label
            }
        }
        out
    }.getOrDefault(emptyMap())
}
