package com.example.core.terminal

import com.example.core.model.AudioCodecType
import com.example.core.model.AudioSourceType
import com.example.core.model.CameraFacing
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.RdpAudioMode
import com.example.core.rdp.RdpColorDepth
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.SteamAudioChannels
import com.example.core.remotedesktop.SteamStreamQuality
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncEncoding
import com.example.core.vnc.VncScaleMode

/**
 * Built-in mode packages managed by the DockLink Terminal (`pkg` / `dockpkg`).
 * All packages map to compiled in-app modes/modules (zero dynamic code loading).
 */
data class DockModePackage(
    val pkgName: String,
    val mode: RemoteMode,
    val category: String,
    val aliases: Set<String> = emptySet(),
    val summary: String
)

object DockPackageRegistry {
    val packages: List<DockModePackage> = listOf(
        DockModePackage(
            pkgName = "scrcpy-dock",
            mode = RemoteMode.VIRTUAL_DISPLAY,
            category = "android",
            aliases = setOf("dock", "virtual", "virtual_display", "scrcpy"),
            summary = "Virtual display dock session (--new-display)"
        ),
        DockModePackage(
            pkgName = "scrcpy-mirror",
            mode = RemoteMode.MIRROR,
            category = "android",
            aliases = setOf("mirror"),
            summary = "Primary Android screen mirror"
        ),
        DockModePackage(
            pkgName = "scrcpy-game",
            mode = RemoteMode.GAME_MODE,
            category = "android",
            aliases = setOf("game", "game_mode"),
            summary = "Low-latency Android game + UHID gamepad"
        ),
        DockModePackage(
            pkgName = "scrcpy-cam",
            mode = RemoteMode.REMOTE_CAM,
            category = "android",
            aliases = setOf("cam", "camera", "remote_cam"),
            summary = "Live rear/front camera stream"
        ),
        DockModePackage(
            pkgName = "scrcpy-audio",
            mode = RemoteMode.MIC_AUDIO,
            category = "android",
            aliases = setOf("audio", "mic", "mic_audio"),
            summary = "Device audio & mic stream"
        ),
        DockModePackage(
            pkgName = "moonlight",
            mode = RemoteMode.MOONLIGHT,
            category = "pc-stream",
            aliases = setOf("sunshine", "apollo", "ml"),
            summary = "PC game & desktop stream (Sunshine / Apollo)"
        ),
        DockModePackage(
            pkgName = "steamlink",
            mode = RemoteMode.STEAM_REMOTE,
            category = "pc-stream",
            aliases = setOf("steam", "steam-link", "steam_remote", "bigpicture"),
            summary = "Steam Remote Play & Big Picture embed"
        ),
        DockModePackage(
            pkgName = "xfreerdp",
            mode = RemoteMode.RDP,
            category = "remote-desktop",
            aliases = setOf("rdp", "freerdp", "windows-rd", "winrd"),
            summary = "Windows Remote Desktop (FreeRDP)"
        ),
        DockModePackage(
            pkgName = "vncviewer",
            mode = RemoteMode.VNC,
            category = "remote-desktop",
            aliases = setOf("vnc", "rfb", "avnc"),
            summary = "RFB / VNC remote desktop"
        ),
        DockModePackage(
            pkgName = "crd",
            mode = RemoteMode.CHROME_REMOTE,
            category = "remote-desktop",
            aliases = setOf("chrome-rd", "chrome_remote", "chromeremote"),
            summary = "Chrome Remote Desktop web & app bridge"
        ),
        DockModePackage(
            pkgName = "rustdesk",
            mode = RemoteMode.RUSTDESK,
            category = "remote-desktop",
            aliases = setOf("rd-peer", "hbb"),
            summary = "RustDesk P2P / relay remote desktop"
        ),
        DockModePackage(
            pkgName = "xpra",
            mode = RemoteMode.XPRA,
            category = "remote-desktop",
            aliases = setOf("xpra-html5"),
            summary = "Xpra HTML5 seamless X11 apps & desktop"
        ),
        DockModePackage(
            pkgName = "selkies",
            mode = RemoteMode.SELKIES,
            category = "remote-desktop",
            aliases = setOf("selkies-webrtc", "webrtc"),
            summary = "Selkies WebRTC low-latency desktop"
        ),
        DockModePackage(
            pkgName = "nxplayer",
            mode = RemoteMode.NOMACHINE,
            category = "remote-desktop",
            aliases = setOf("nomachine", "nx"),
            summary = "NoMachine NX remote desktop"
        ),
        DockModePackage(
            pkgName = "deskflow",
            mode = RemoteMode.DESKFLOW,
            category = "kvm",
            aliases = setOf("deskflow-core", "synergy", "kvm"),
            summary = "Deskflow software KVM over TCP :24800"
        )
    )

    fun resolve(query: String): DockModePackage? {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return null
        return packages.firstOrNull { pkg ->
            pkg.pkgName == clean ||
                pkg.mode.id == clean ||
                clean in pkg.aliases
        }
    }

    fun forMode(mode: RemoteMode): DockModePackage =
        packages.firstOrNull { it.mode == mode } ?: packages.first()
}

/**
 * Generates a live, human-readable CLI command preview reflecting the exact
 * active mode and every configured chip across all 15 DockLink modes.
 */
object DockCommandBuilder {

    fun buildModeCommand(
        config: StreamConfig,
        serial: String,
        sunshineHost: String = "",
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
        freeRdpConfig: FreeRdpConfig = FreeRdpConfig(),
        vncConfig: VncConfig = VncConfig(),
        extraRemoteConfig: ExtraRemoteConfig = ExtraRemoteConfig()
    ): String {
        val bitrateArg = StreamConfig.formatBitrateArg(config.bitrateMbps)
        val codecArg = config.videoCodec.scrcpyArg
        return when (config.mode) {
            RemoteMode.VIRTUAL_DISPLAY,
            RemoteMode.MIRROR,
            RemoteMode.GAME_MODE,
            RemoteMode.REMOTE_CAM,
            RemoteMode.MIC_AUDIO -> config.buildScrcpyCommand(serial)

            RemoteMode.MOONLIGHT -> {
                val host = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                    lanHost = sunshineHost.ifBlank { fallbackLan },
                    tailnetHost = moonlightVPlusConfig.tailnetHost.ifBlank { fallbackTailnet },
                    wireguardHost = moonlightVPlusConfig.wireguardHost.ifBlank { fallbackWg }
                ).ifBlank { "192.168.1.100" }
                val appTitle = moonlightVPlusConfig.selectedAppTitle.ifBlank { "Desktop" }
                val effectiveCodec = when (moonlightVPlusConfig.preferredCodec) {
                    MoonlightPreferredCodec.AUTO -> codecArg
                    MoonlightPreferredCodec.H264 -> "h264"
                    MoonlightPreferredCodec.HEVC -> "hevc"
                    MoonlightPreferredCodec.AV1 -> "av1"
                }
                buildList {
                    add("moonlight stream $host")
                    if (appTitle.contains(' ')) add("\"$appTitle\"") else add(appTitle)
                    add("--res=${config.width}x${config.height}")
                    if (config.maxFps > 0) add("--fps=${config.maxFps}")
                    if (bitrateArg != null) add("--bitrate=$bitrateArg")
                    if (effectiveCodec != null) add("--codec=$effectiveCodec")
                    add("--pacing=${moonlightVPlusConfig.framePacing.id}")
                    if (moonlightVPlusConfig.hostRoute != com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL) {
                        add("--route=${moonlightVPlusConfig.hostRoute.id}")
                    }
                    if (moonlightVPlusConfig.videoStretchMode != com.example.core.moonlight.MoonlightVideoStretchMode.FIT) {
                        add("--stretch=${moonlightVPlusConfig.videoStretchMode.id}")
                    }
                    if (moonlightVPlusConfig.hdrEnabled) add("--hdr")
                    if (moonlightVPlusConfig.chroma444) add("--444")
                    if (moonlightVPlusConfig.fullColorRange) add("--full-range")
                    if (moonlightVPlusConfig.unlockFps) add("--unlock-fps")
                    if (moonlightVPlusConfig.lowLatencyDecode) add("--low-lat-decode")
                    if (moonlightVPlusConfig.virtualDisplayOnHost) add("--vdisplay")
                    if (moonlightVPlusConfig.sopsEnabled) add("--sops")
                    if (moonlightVPlusConfig.adaptiveBitrate) add("--abr")
                    if (moonlightVPlusConfig.backgroundPlay) add("--bg-play")
                    if (moonlightVPlusConfig.clipboardSync) add("--clipboard")
                    if (moonlightVPlusConfig.audioChannels != MoonlightAudioChannels.STEREO) {
                        add("--audio=${moonlightVPlusConfig.audioChannels.id}")
                    }
                    add("--audio-rate=${moonlightVPlusConfig.audioBitrate.id}")
                    add("--audio-buf=${moonlightVPlusConfig.audioLatency.id}")
                    if (moonlightVPlusConfig.muteClientAudio) add("--mute-client")
                    if (moonlightVPlusConfig.playAudioOnHost) add("--host-audio")
                    if (moonlightVPlusConfig.micPassthrough) add("--mic")
                    if (moonlightVPlusConfig.touchMode != com.example.core.moonlight.MoonlightTouchMode.NATIVE_MULTITOUCH) {
                        add("--touch=${moonlightVPlusConfig.touchMode.id}")
                    }
                    if (moonlightVPlusConfig.controllerSpoof != com.example.core.moonlight.MoonlightControllerSpoof.AUTO) {
                        add("--pad=${moonlightVPlusConfig.controllerSpoof.queryValue}")
                    }
                    if (moonlightVPlusConfig.rumbleEnabled) add("--rumble")
                    if (moonlightVPlusConfig.gyroAimEnabled) add("--gyro")
                    if (moonlightVPlusConfig.brightnessSyncMode != com.example.core.moonlight.MoonlightBrightnessSyncMode.OFF) {
                        add("--ddc=${moonlightVPlusConfig.brightnessSyncMode.id}:${moonlightVPlusConfig.syncedBrightnessPct}%")
                    }
                    if (moonlightVPlusConfig.showStatsOverlay) add("--perf-hud")
                }.joinToString(" ")
            }

            RemoteMode.STEAM_REMOTE -> {
                val host = extraRemoteConfig.resolveHost(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ).ifBlank { "192.168.1.100" }
                val port = extraRemoteConfig.steamPort.coerceIn(1, 65535)
                val cleanApp = extraRemoteConfig.steamAppId.trim().filter(Char::isDigit)
                val resolvedCodec = codecArg ?: if (extraRemoteConfig.steamHevc) "hevc" else "h264"
                buildList {
                    add("steamlink connect $host:$port")
                    add("--quality=${extraRemoteConfig.steamQuality.id}")
                    add("--res=${config.width}x${config.height}")
                    if (config.maxFps > 0) add("--fps=${config.maxFps}")
                    if (bitrateArg != null) add("--bitrate=$bitrateArg")
                    add("--codec=$resolvedCodec")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                    if (extraRemoteConfig.steamHardwareDecode) add("--hw-decode")
                    if (extraRemoteConfig.steamLowLatencyNetwork) add("--low-latency")
                    if (extraRemoteConfig.steamMatchDisplayResolution) add("--match-display")
                    if (extraRemoteConfig.steamPerformanceOverlay) add("--perf-hud")
                    if (extraRemoteConfig.steamStartDesktop) {
                        add("--desktop")
                    } else if (cleanApp.isNotBlank()) {
                        add("--app=$cleanApp")
                    } else {
                        add("--big-picture")
                    }
                    if (extraRemoteConfig.steamAudioChannels == SteamAudioChannels.SURROUND_51) {
                        add("--audio=5.1")
                    } else {
                        add("--audio=stereo")
                    }
                    if (extraRemoteConfig.steamHostAudio) add("--host-audio")
                    if (extraRemoteConfig.steamMicPassthrough) add("--mic")
                    if (extraRemoteConfig.steamTouchControls) add("--touch-overlay")
                }.joinToString(" ")
            }

            RemoteMode.RDP -> {
                val base = freeRdpConfig.buildFreeRdpCommand(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                )
                if (freeRdpConfig.hostRoute != com.example.core.rdp.RdpHostRoute.AUTO) {
                    "$base --route=${freeRdpConfig.hostRoute.id}"
                } else base
            }

            RemoteMode.VNC -> {
                val host = vncConfig.resolveEndpoint(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ).ifBlank { "192.168.1.100" }
                val cleanHost = host.substringBefore(':')
                val parsedPort = host.substringAfter(':', "").toIntOrNull() ?: vncConfig.port.coerceIn(1, 65535)
                buildList {
                    add("vncviewer $cleanHost:$parsedPort")
                    add("--encoding=${vncConfig.encoding.id}")
                    add("--bpp=${vncConfig.colorDepth.bpp}")
                    add("--scale=${vncConfig.scaleMode.id}")
                    add("--input=${vncConfig.inputMode.id}")
                    add("--quality=${vncConfig.jpegQuality}")
                    add("--compress=${vncConfig.compressionLevel}")
                    if (vncConfig.hostRoute != com.example.core.vnc.VncHostRoute.AUTO) {
                        add("--route=${vncConfig.hostRoute.id}")
                    }
                    if (vncConfig.viewOnly) add("--view-only")
                    if (vncConfig.sharedSession) add("--shared")
                    if (vncConfig.useTls) add("--tls")
                    if (vncConfig.clipboardSync) add("--clipboard")
                    if (vncConfig.showRemoteCursor) add("--remote-cursor")
                    if (vncConfig.lowLatencyNoDelay) add("--nodelay")
                }.joinToString(" ")
            }

            RemoteMode.CHROME_REMOTE -> {
                "crd connect https://remotedesktop.google.com/access --mode=web"
            }

            RemoteMode.RUSTDESK -> {
                val host = extraRemoteConfig.resolveHost(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                )
                val target = extraRemoteConfig.rustdeskId.trim().ifBlank { host.ifBlank { "peer-id" } }
                buildList {
                    add("rustdesk --connect $target")
                    add("--port=${extraRemoteConfig.rustdeskPort.coerceIn(1, 65535)}")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                    if (extraRemoteConfig.rustdeskRelayHost.isNotBlank()) {
                        add("--relay=${extraRemoteConfig.rustdeskRelayHost.trim()}")
                    }
                }.joinToString(" ")
            }

            RemoteMode.XPRA -> {
                val host = extraRemoteConfig.resolveHost(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ).ifBlank { "192.168.1.100" }
                val scheme = if (extraRemoteConfig.xpraUseHttps) "https" else "http"
                buildList {
                    add("xpra attach $scheme://$host:${extraRemoteConfig.xpraPort.coerceIn(1, 65535)}/")
                    if (extraRemoteConfig.xpraDisplay.isNotBlank()) add("--display=${extraRemoteConfig.xpraDisplay.trim()}")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                    add("--sound=${if (extraRemoteConfig.xpraSound) "on" else "off"}")
                    add("--clipboard=${if (extraRemoteConfig.xpraClipboard) "on" else "off"}")
                }.joinToString(" ")
            }

            RemoteMode.SELKIES -> {
                val url = extraRemoteConfig.buildWebClientUrl(
                    protocolOverride = ExtraRemoteProtocol.SELKIES,
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ) ?: "http://192.168.1.100:${extraRemoteConfig.selkiesPort.coerceIn(1, 65535)}/"
                buildList {
                    add("selkies-webrtc --url=$url")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                }.joinToString(" ")
            }

            RemoteMode.NOMACHINE -> {
                val host = extraRemoteConfig.resolveHost(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ).ifBlank { "192.168.1.100" }
                buildList {
                    add("nxplayer --host=$host --port=${extraRemoteConfig.nomachinePort.coerceIn(1, 65535)} --web-port=${extraRemoteConfig.nomachineWebPort.coerceIn(1, 65535)}")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                }.joinToString(" ")
            }

            RemoteMode.DESKFLOW -> {
                val host = extraRemoteConfig.resolveHost(
                    fallbackLan = fallbackLan.ifBlank { sunshineHost },
                    fallbackTailnet = fallbackTailnet,
                    fallbackWg = fallbackWg
                ).ifBlank { "192.168.1.100" }
                val screen = extraRemoteConfig.deskflowScreenName.trim().ifBlank { "DockLink-Android" }
                buildList {
                    add("deskflow-core client $host:${extraRemoteConfig.deskflowPort.coerceIn(1, 65535)}")
                    add("--name=$screen")
                    if (extraRemoteConfig.route != com.example.core.remotedesktop.ExtraRemoteRoute.AUTO) {
                        add("--route=${extraRemoteConfig.route.id}")
                    }
                    if (extraRemoteConfig.deskflowUseTls) add("--tls")
                }.joinToString(" ")
            }
        }
    }
}

/**
 * Identifies which tab/subsystem owns a terminal session so prompts, quick chips,
 * `status`, `help`, and native commands stay directly compatible with that screen.
 */
enum class DockTerminalContext(
    val id: String,
    val badge: String,
    val eyebrow: String,
    val title: String,
    val placeholder: String
) {
    DOCK(
        id = "dock",
        badge = "dock",
        eyebrow = "DOCK TERMINAL",
        title = "Dock, Packages & Wireless ADB",
        placeholder = "devices · pkg list · mode dock · adb shell..."
    ),
    STREAM(
        id = "stream",
        badge = "stream",
        eyebrow = "STREAM TERMINAL",
        title = "Stream Pipeline & Video CLI",
        placeholder = "stream start|stop|fps 60|res 1920x1080 · moonlight..."
    ),
    CONTROL(
        id = "control",
        badge = "control",
        eyebrow = "CONTROL TERMINAL",
        title = "Input, BT HID & Remote Keys",
        placeholder = "hid status · key home|back|play · type <text>..."
    ),
    LINK(
        id = "link",
        badge = "link",
        eyebrow = "LINK TERMINAL",
        title = "Device Link & Target Diagnostics",
        placeholder = "link status · vol 10 · bright 80 · battery..."
    )
}

/**
 * Callback bridge allowing [DockTerminalInterpreter] to inspect state,
 * mutate stream/protocol configs, manage mode packages, dispatch Control/Link actions,
 * and run Wireless ADB commands.
 */
interface DockTerminalBridge {
    val context: DockTerminalContext get() = DockTerminalContext.DOCK
    val activeMode: RemoteMode
    val streamConfig: StreamConfig
    val adbConnectedEndpoint: String?
    val termuxInstalled: Boolean
    val hiddenModeIds: Set<String>
    val disabledModeIds: Set<String>
    val activeNetworkSummary: String

    // Dock context
    val savedDevicesSummary: List<String> get() = emptyList()
    fun resetTargetDisplay() {}

    // Stream context
    val isStreaming: Boolean get() = false
    val streamTransportLabel: String get() = ""
    fun stopActiveStream() {}

    // Control context
    val controlTransportSummary: String get() = "BT HID / ADB"
    val hidHostSummary: String get() = "offline"
    fun sendControlKey(keyCode: Int) {}
    fun sendControlText(text: String) {}
    fun sendControlMediaAction(action: String) {}
    fun releaseAllControlInputs() {}

    // Link context
    val linkPeerSummary: String get() = "offline"
    val linkBatterySummary: String get() = "unknown"
    val linkVolumeSummary: String get() = "unknown"
    val linkBrightnessSummary: String get() = "unknown"
    fun linkSetVolume(level: Int) {}
    fun linkSetBrightness(pct: Int) {}
    fun linkMediaAction(action: String) {}
    fun linkToggleFindDevice() {}
    fun linkRefreshAll() {}

    fun appendLine(line: String)
    fun clearOutput()

    fun selectMode(mode: RemoteMode)
    fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig)
    fun updateMoonlightConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig)
    fun updateSunshineHost(host: String)
    fun updateFreeRdpConfig(transform: (FreeRdpConfig) -> FreeRdpConfig)
    fun updateVncConfig(transform: (VncConfig) -> VncConfig)
    fun updateExtraRemoteConfig(transform: (ExtraRemoteConfig) -> ExtraRemoteConfig)

    fun startActiveStream()
    fun launchSteamEmbedded()
    fun probeExtraRemote(protocol: ExtraRemoteProtocol)
    fun openExternalTermux(): Boolean
    fun openExternalApp(target: String): Result<String> =
        Result.failure(UnsupportedOperationException("External app launcher unavailable in this context"))

    fun installModePackage(mode: RemoteMode)
    fun removeModePackage(mode: RemoteMode)
    fun setModePackageDisabled(mode: RemoteMode, disabled: Boolean)
    fun restoreAllModePackages()

    suspend fun runAdbShell(command: String): Result<String>
}

/**
 * Built-in command interpreter for the DockLink Terminal.
 * Understands all generated mode commands, `pkg` mode package commands,
 * diagnostics (`status`, `help`, `clear`, `mode`, `termux`), and Wireless ADB shell.
 */
object DockTerminalInterpreter {

    suspend fun execute(rawInput: String, bridge: DockTerminalBridge) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return
        val tokens = tokenize(trimmed)
        if (tokens.isEmpty()) return

        val cmd = tokens.first().lowercase()
        val args = tokens.drop(1)

        if (cmd == "clear" || cmd == "cls") {
            bridge.clearOutput()
            return
        }

        bridge.appendLine("$ $trimmed")

        when {
            cmd == "help" || cmd == "?" -> printHelp(bridge)
            cmd == "status" || cmd == "info" -> printStatus(bridge)
            cmd == "devices" || cmd == "targets" -> handleDevices(bridge)
            cmd == "reset-display" -> {
                bridge.resetTargetDisplay()
                bridge.appendLine("[ok] Requested target display recovery / reset.")
            }
            cmd == "stream" -> handleStreamCommand(args, bridge)
            cmd == "hid" || cmd == "control" -> handleControlCommand(args, bridge)
            cmd == "key" || cmd == "keyevent" -> handleKeyCommand(args, bridge)
            cmd == "type" || cmd == "text" -> handleTypeCommand(args, bridge)
            cmd == "input" -> handleInputCommand(args, trimmed, bridge)
            cmd == "link" -> handleLinkCommand(args, bridge)
            cmd == "vol" || cmd == "volume" -> handleVolumeCommand(args, bridge)
            cmd == "bright" || cmd == "brightness" -> handleBrightnessCommand(args, bridge)
            cmd == "media" -> handleMediaCommand(args, bridge)
            cmd == "find" -> {
                bridge.linkToggleFindDevice()
                bridge.appendLine("[ok] Toggled Find My Device ring on linked target.")
            }
            cmd == "pkg" || cmd == "dockpkg" || cmd == "apt" -> handlePkg(args, bridge)
            cmd == "mode" || cmd == "use" -> handleModeSwitch(args, bridge)
            cmd == "termux" -> handleTermux(bridge)
            cmd == "open" || cmd == "launch" || cmd == "app" -> handleOpenExternal(args, bridge)
            cmd == "scrcpy" -> handleScrcpy(args, bridge)
            cmd == "moonlight" -> handleMoonlight(args, bridge)
            cmd == "steamlink" || cmd == "steam" || trimmed.startsWith("steam://", ignoreCase = true) ->
                handleSteamLink(args, trimmed, bridge)
            cmd == "xfreerdp" || cmd == "freerdp" || cmd == "rdp" -> handleFreeRdp(args, bridge)
            cmd == "vncviewer" || cmd == "vnc" || trimmed.startsWith("vnc://", ignoreCase = true) ->
                handleVnc(args, trimmed, bridge)
            cmd == "crd" || cmd == "chrome-rd" || trimmed.startsWith("https://remotedesktop.google.com", ignoreCase = true) ->
                handleChromeRd(bridge)
            cmd == "rustdesk" || trimmed.startsWith("rustdesk://", ignoreCase = true) ->
                handleRustDesk(args, trimmed, bridge)
            cmd == "xpra" -> handleXpra(args, bridge)
            cmd == "selkies" || cmd == "selkies-webrtc" -> handleSelkies(args, bridge)
            cmd == "nxplayer" || cmd == "nomachine" || trimmed.startsWith("nx://", ignoreCase = true) ->
                handleNoMachine(args, trimmed, bridge)
            cmd == "deskflow" || cmd == "deskflow-core" -> handleDeskflow(args, bridge)
            cmd == "adb" -> {
                val sub = if (args.firstOrNull()?.equals("shell", ignoreCase = true) == true) {
                    args.drop(1).joinToString(" ")
                } else {
                    args.joinToString(" ")
                }
                if (sub.isBlank()) {
                    bridge.appendLine("usage: adb shell <command>")
                } else {
                    runAdbForward(sub, bridge)
                }
            }
            else -> {
                if (bridge.adbConnectedEndpoint != null) {
                    runAdbForward(trimmed, bridge)
                } else {
                    bridge.appendLine("error: unknown command '$cmd'. Type 'help' (connect Wireless ADB for shell passthrough).")
                }
            }
        }
    }

    private fun printHelp(bridge: DockTerminalBridge) {
        when (bridge.context) {
            DockTerminalContext.DOCK -> {
                bridge.appendLine("Dock Terminal · Targets, Mode Packages & Wireless ADB")
                bridge.appendLine("  devices | status | reset-display")
                bridge.appendLine("  pkg list | install <pkg> | remove <pkg> | disable <pkg> | restore-all")
                bridge.appendLine("  mode <name>           Switch active deck mode (e.g. mode moonlight)")
                bridge.appendLine("  adb shell <cmd>       Run shell command on connected ADB target")
            }
            DockTerminalContext.STREAM -> {
                bridge.appendLine("Stream Terminal · Live Pipeline Tuning & Mode CLIs")
                bridge.appendLine("  stream status | start | stop | fps <n> | bitrate <M> | res <WxH> | codec <h264|hevc|av1|auto>")
                bridge.appendLine("  scrcpy [flags] | moonlight [flags] | steamlink [flags] | xfreerdp | vncviewer | rustdesk")
                bridge.appendLine("  mode <name> | pkg list | status")
            }
            DockTerminalContext.CONTROL -> {
                bridge.appendLine("Control Terminal · BT HID, GameStream & Remote Input")
                bridge.appendLine("  hid status | hid release")
                bridge.appendLine("  key <home|back|enter|esc|power|play|next|prev|volup|voldown|mute|code>")
                bridge.appendLine("  type <text>           Type text via active BT HID or ADB target")
                bridge.appendLine("  media <play|next|prev|volup|voldown|mute>")
            }
            DockTerminalContext.LINK -> {
                bridge.appendLine("Link Terminal · Connected Device Controls & Diagnostics")
                bridge.appendLine("  link status | link refresh")
                bridge.appendLine("  vol <0-15> | bright <0-100> | media <play|pause|next|prev> | find")
                bridge.appendLine("  wm size | wm density | dumpsys battery | pm list packages -3")
            }
        }
        bridge.appendLine("  open <app|pkg|url>    Launch external app (moonlight, steam, tailscale, wireguard, bt, wifi, settings, or pkg)")
        bridge.appendLine("  termux | clear")
    }

    private fun handleOpenExternal(args: List<String>, bridge: DockTerminalBridge) {
        val target = args.joinToString(" ").trim()
        if (target.isBlank()) {
            bridge.appendLine("usage: open <alias|package|url>")
            bridge.appendLine("  aliases: moonlight, steam, tailscale, wireguard, syncthing, rustdesk, nomachine, vnc, rdp, crd, termux, bt, wifi, settings")
            return
        }
        bridge.openExternalApp(target)
            .onSuccess { msg -> bridge.appendLine("[ok] $msg") }
            .onFailure { err -> bridge.appendLine("error: ${err.message ?: "could not open '$target'"}") }
    }

    private fun printStatus(bridge: DockTerminalBridge) {
        val cfg = bridge.streamConfig
        val hiddenCount = bridge.hiddenModeIds.size
        val disabledCount = bridge.disabledModeIds.size
        val activeCount = DockPackageRegistry.packages.size - hiddenCount
        when (bridge.context) {
            DockTerminalContext.DOCK -> {
                bridge.appendLine("[ok] Dock Deck · Active mode: ${bridge.activeMode.title} (${DockPackageRegistry.forMode(bridge.activeMode).pkgName})")
                bridge.appendLine("     Wireless ADB: ${bridge.adbConnectedEndpoint ?: "offline"} · Saved targets: ${bridge.savedDevicesSummary.size}")
                bridge.appendLine("     Net: ${bridge.activeNetworkSummary} · Packages: $activeCount/${DockPackageRegistry.packages.size} ($disabledCount off, $hiddenCount hidden)")
            }
            DockTerminalContext.STREAM -> {
                bridge.appendLine("[ok] Stream Pipeline · ${bridge.activeMode.title} (${if (bridge.isStreaming) "LIVE" else "STANDBY"})")
                bridge.appendLine("     Video: ${cfg.width}x${cfg.height} @ ${StreamConfig.formatFpsLabel(cfg.maxFps)} · ${StreamConfig.formatBitrateLabel(cfg.bitrateMbps)} · ${cfg.videoCodec.label}")
                bridge.appendLine("     Route: ${bridge.streamTransportLabel.ifBlank { bridge.activeNetworkSummary }} · ADB: ${bridge.adbConnectedEndpoint ?: "offline"}")
            }
            DockTerminalContext.CONTROL -> {
                bridge.appendLine("[ok] Control Input · Transport: ${bridge.controlTransportSummary}")
                bridge.appendLine("     BT HID Host: ${bridge.hidHostSummary}")
                bridge.appendLine("     Wireless ADB: ${bridge.adbConnectedEndpoint ?: "offline"}")
            }
            DockTerminalContext.LINK -> {
                bridge.appendLine("[ok] Device Link · Peer: ${bridge.linkPeerSummary}")
                bridge.appendLine("     Battery: ${bridge.linkBatterySummary} · Media Vol: ${bridge.linkVolumeSummary} · Brightness: ${bridge.linkBrightnessSummary}")
                bridge.appendLine("     Wireless ADB: ${bridge.adbConnectedEndpoint ?: "offline"}")
            }
        }
    }

    private fun handleDevices(bridge: DockTerminalBridge) {
        val list = bridge.savedDevicesSummary
        bridge.appendLine("Wireless ADB active: ${bridge.adbConnectedEndpoint ?: "none"}")
        if (list.isEmpty()) {
            bridge.appendLine("Saved targets: none (tap Pair or Add IP in Dock)")
        } else {
            bridge.appendLine("Saved targets (${list.size}):")
            list.forEachIndexed { idx, summary ->
                bridge.appendLine("  ${idx + 1}. $summary")
            }
        }
    }

    private fun handleStreamCommand(args: List<String>, bridge: DockTerminalBridge) {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        val value = args.getOrNull(1)
        when (sub) {
            "status", "info" -> {
                val cfg = bridge.streamConfig
                bridge.appendLine("[ok] Stream: ${bridge.activeMode.title} · ${if (bridge.isStreaming) "LIVE" else "IDLE"}")
                bridge.appendLine("     ${cfg.width}x${cfg.height} @ ${StreamConfig.formatFpsLabel(cfg.maxFps)} · ${StreamConfig.formatBitrateLabel(cfg.bitrateMbps)} · ${cfg.videoCodec.label}")
            }
            "start", "run", "connect" -> {
                bridge.startActiveStream()
                bridge.appendLine("[ok] Starting ${bridge.activeMode.title} stream...")
            }
            "stop", "disconnect" -> {
                bridge.stopActiveStream()
                bridge.appendLine("[ok] Stopped active stream.")
            }
            "fps" -> {
                val fps = value?.toIntOrNull()
                if (fps == null || fps < 0 || fps > 240) {
                    bridge.appendLine("usage: stream fps <0|30|60|90|120>")
                } else {
                    bridge.updateStreamConfig { it.copy(maxFps = fps) }
                    bridge.appendLine("[ok] Stream FPS -> ${StreamConfig.formatFpsLabel(fps)}")
                }
            }
            "bitrate", "mbps" -> {
                val mbps = value?.let(::parseBitrateMbps)
                if (mbps == null) {
                    bridge.appendLine("usage: stream bitrate <4M|12M|20M|40M>")
                } else {
                    bridge.updateStreamConfig { it.copy(bitrateMbps = mbps) }
                    bridge.appendLine("[ok] Stream bitrate -> ${StreamConfig.formatBitrateLabel(mbps)}")
                }
            }
            "res", "size" -> {
                val parsed = value?.let(::parseWxH)
                if (parsed == null) {
                    bridge.appendLine("usage: stream res <WIDTHxHEIGHT> (e.g. stream res 1920x1080)")
                } else {
                    bridge.updateStreamConfig { it.copy(width = parsed.first, height = parsed.second, isCustomResolution = true) }
                    bridge.appendLine("[ok] Stream resolution -> ${parsed.first}x${parsed.second}")
                }
            }
            "codec" -> {
                val codec = value?.let(::parseCodec)
                if (codec == null) {
                    bridge.appendLine("usage: stream codec <auto|h264|hevc|av1>")
                } else {
                    bridge.updateStreamConfig { it.copy(videoCodec = codec) }
                    bridge.appendLine("[ok] Stream codec -> ${codec.label}")
                }
            }
            else -> bridge.appendLine("usage: stream [status | start | stop | fps <n> | bitrate <M> | res <WxH> | codec <c>]")
        }
    }

    private fun handleControlCommand(args: List<String>, bridge: DockTerminalBridge) {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        when (sub) {
            "status", "info" -> {
                bridge.appendLine("[ok] Control Transport: ${bridge.controlTransportSummary}")
                bridge.appendLine("     BT HID Host: ${bridge.hidHostSummary}")
                bridge.appendLine("     Wireless ADB: ${bridge.adbConnectedEndpoint ?: "offline"}")
            }
            "release", "reset" -> {
                bridge.releaseAllControlInputs()
                bridge.appendLine("[ok] Released all pressed HID keys, buttons, and axes.")
            }
            else -> bridge.appendLine("usage: hid [status | release]")
        }
    }

    private fun handleKeyCommand(args: List<String>, bridge: DockTerminalBridge) {
        val raw = args.firstOrNull()?.lowercase()
        if (raw.isNullOrBlank()) {
            bridge.appendLine("usage: key <home|back|enter|esc|power|play|next|prev|volup|voldown|mute|up|down|left|right|keycode>")
            return
        }
        val mediaAlias = when (raw) {
            "play", "pause", "playpause", "play_pause" -> "play_pause"
            "next" -> "next"
            "prev", "previous" -> "prev"
            "volup", "vol+" -> "vol_up"
            "voldown", "vol-" -> "vol_down"
            "mute" -> "mute"
            else -> null
        }
        if (mediaAlias != null) {
            bridge.sendControlMediaAction(mediaAlias)
            bridge.appendLine("[ok] Sent media key -> $mediaAlias")
            return
        }
        val keyCode = raw.toIntOrNull() ?: when (raw) {
            "home" -> 3
            "back" -> 4
            "up" -> 19
            "down" -> 20
            "left" -> 21
            "right" -> 22
            "center", "ok" -> 23
            "power" -> 26
            "enter", "return" -> 66
            "del", "backspace" -> 67
            "menu" -> 82
            "esc", "escape" -> 111
            "recents", "apps" -> 187
            else -> null
        }
        if (keyCode == null) {
            bridge.appendLine("error: unknown key '$raw'. Try home, back, enter, power, play, volup, or an Android keycode.")
            return
        }
        bridge.sendControlKey(keyCode)
        bridge.appendLine("[ok] Dispatched key '$raw' (code $keyCode)")
    }

    private fun handleTypeCommand(args: List<String>, bridge: DockTerminalBridge) {
        val text = args.joinToString(" ")
        if (text.isBlank()) {
            bridge.appendLine("usage: type <text to send>")
            return
        }
        bridge.sendControlText(text)
        bridge.appendLine("[ok] Sent text (${text.length} chars)")
    }

    private suspend fun handleInputCommand(args: List<String>, raw: String, bridge: DockTerminalBridge) {
        val sub = args.firstOrNull()?.lowercase()
        if (bridge.context == DockTerminalContext.CONTROL && bridge.adbConnectedEndpoint == null) {
            when (sub) {
                "keyevent" -> handleKeyCommand(args.drop(1), bridge)
                "text" -> handleTypeCommand(args.drop(1), bridge)
                else -> bridge.appendLine("note: Connect Wireless ADB for raw 'input $sub', or use 'key' / 'type' over BT HID.")
            }
        } else if (bridge.adbConnectedEndpoint != null) {
            runAdbForward(raw, bridge)
        } else {
            when (sub) {
                "keyevent" -> handleKeyCommand(args.drop(1), bridge)
                "text" -> handleTypeCommand(args.drop(1), bridge)
                else -> bridge.appendLine("error: Wireless ADB offline. Connect a target or use 'key' / 'type'.")
            }
        }
    }

    private fun handleLinkCommand(args: List<String>, bridge: DockTerminalBridge) {
        val sub = args.firstOrNull()?.lowercase() ?: "status"
        when (sub) {
            "status", "info" -> {
                bridge.appendLine("[ok] Link Peer: ${bridge.linkPeerSummary}")
                bridge.appendLine("     Battery: ${bridge.linkBatterySummary}")
                bridge.appendLine("     Media Vol: ${bridge.linkVolumeSummary} · Brightness: ${bridge.linkBrightnessSummary}")
            }
            "refresh", "sync" -> {
                bridge.linkRefreshAll()
                bridge.appendLine("[ok] Refreshed Link sound, display & power telemetry.")
            }
            else -> bridge.appendLine("usage: link [status | refresh]")
        }
    }

    private fun handleVolumeCommand(args: List<String>, bridge: DockTerminalBridge) {
        val level = args.firstOrNull()?.toIntOrNull()
        if (level == null || level !in 0..15) {
            bridge.appendLine("usage: vol <0-15> (current: ${bridge.linkVolumeSummary})")
            return
        }
        bridge.linkSetVolume(level)
        bridge.appendLine("[ok] Set linked media volume -> $level/15")
    }

    private fun handleBrightnessCommand(args: List<String>, bridge: DockTerminalBridge) {
        val pct = args.firstOrNull()?.removeSuffix("%")?.toIntOrNull()
        if (pct == null || pct !in 0..100) {
            bridge.appendLine("usage: bright <0-100> (current: ${bridge.linkBrightnessSummary})")
            return
        }
        bridge.linkSetBrightness(pct)
        bridge.appendLine("[ok] Set linked screen brightness -> $pct%")
    }

    private fun handleMediaCommand(args: List<String>, bridge: DockTerminalBridge) {
        val action = args.firstOrNull()?.lowercase()
        if (action.isNullOrBlank()) {
            bridge.appendLine("usage: media <play|pause|next|prev|volup|voldown|mute>")
            return
        }
        if (bridge.context == DockTerminalContext.CONTROL) {
            val mapped = when (action) {
                "play", "pause", "toggle" -> "play_pause"
                "next" -> "next"
                "prev", "previous" -> "prev"
                "volup", "vol+" -> "vol_up"
                "voldown", "vol-" -> "vol_down"
                "mute" -> "mute"
                else -> action
            }
            bridge.sendControlMediaAction(mapped)
            bridge.appendLine("[ok] Dispatched Control media -> $mapped")
        } else {
            val mapped = when (action) {
                "play", "pause", "toggle" -> "play_pause"
                "prev", "previous" -> "previous"
                else -> action
            }
            bridge.linkMediaAction(mapped)
            bridge.appendLine("[ok] Sent Link media action -> $mapped")
        }
    }

    private fun handlePkg(args: List<String>, bridge: DockTerminalBridge) {
        val sub = args.firstOrNull()?.lowercase() ?: "list"
        val target = args.getOrNull(1)
        when (sub) {
            "list", "ls", "status" -> {
                val hidden = bridge.hiddenModeIds
                val disabled = bridge.disabledModeIds
                bridge.appendLine("DockLink Mode Packages (${DockPackageRegistry.packages.size}):")
                DockPackageRegistry.packages.forEach { pkg ->
                    val stateTag = when {
                        pkg.mode.id in hidden -> "[removed]"
                        pkg.mode.id in disabled -> "[disabled]"
                        else -> "[installed]"
                    }
                    bridge.appendLine("  ${pkg.pkgName.padEnd(14)} ${stateTag.padEnd(11)} ${pkg.summary}")
                }
            }
            "install", "add", "enable" -> {
                if (target.isNullOrBlank()) {
                    bridge.appendLine("usage: pkg $sub <package-name>  (try 'pkg list')")
                    return
                }
                if (target.equals("all", ignoreCase = true)) {
                    bridge.restoreAllModePackages()
                    bridge.appendLine("[pkg] Restored and enabled all mode packages.")
                    return
                }
                val pkg = DockPackageRegistry.resolve(target)
                if (pkg == null) {
                    bridge.appendLine("error: package '$target' not found. Run 'pkg list'.")
                    return
                }
                if (sub == "enable") {
                    bridge.setModePackageDisabled(pkg.mode, false)
                    bridge.appendLine("[pkg] Enabled ${pkg.pkgName} (${pkg.mode.title}).")
                } else {
                    bridge.installModePackage(pkg.mode)
                    bridge.appendLine("[pkg] Installed ${pkg.pkgName} (${pkg.mode.title}).")
                }
            }
            "remove", "uninstall", "rm" -> {
                if (target.isNullOrBlank()) {
                    bridge.appendLine("usage: pkg remove <package-name>")
                    return
                }
                val pkg = DockPackageRegistry.resolve(target)
                if (pkg == null) {
                    bridge.appendLine("error: package '$target' not found. Run 'pkg list'.")
                    return
                }
                bridge.removeModePackage(pkg.mode)
                bridge.appendLine("[pkg] Removed ${pkg.pkgName} from stream mode list (restore anytime via 'pkg install ${pkg.pkgName}').")
            }
            "disable" -> {
                if (target.isNullOrBlank()) {
                    bridge.appendLine("usage: pkg disable <package-name>")
                    return
                }
                val pkg = DockPackageRegistry.resolve(target)
                if (pkg == null) {
                    bridge.appendLine("error: package '$target' not found. Run 'pkg list'.")
                    return
                }
                bridge.setModePackageDisabled(pkg.mode, true)
                bridge.appendLine("[pkg] Disabled ${pkg.pkgName} (${pkg.mode.title}).")
            }
            "restore", "restore-all" -> {
                bridge.restoreAllModePackages()
                bridge.appendLine("[pkg] Restored all hidden & disabled mode packages.")
            }
            else -> {
                bridge.appendLine("usage: pkg [list | install <pkg> | remove <pkg> | disable <pkg> | enable <pkg> | restore-all]")
            }
        }
    }

    private fun handleModeSwitch(args: List<String>, bridge: DockTerminalBridge) {
        val target = args.firstOrNull()
        if (target.isNullOrBlank()) {
            bridge.appendLine("Active mode: ${bridge.activeMode.title}. Try: mode moonlight | mode steamlink | mode dock")
            return
        }
        val pkg = DockPackageRegistry.resolve(target)
        if (pkg == null) {
            bridge.appendLine("error: unknown mode '$target'. Run 'pkg list' for valid names.")
            return
        }
        if (pkg.mode.id in bridge.hiddenModeIds) {
            bridge.installModePackage(pkg.mode)
        }
        bridge.selectMode(pkg.mode)
        bridge.appendLine("[ok] Switched mode -> ${pkg.mode.title} (${pkg.pkgName})")
    }

    private fun handleTermux(bridge: DockTerminalBridge) {
        if (bridge.termuxInstalled) {
            val opened = bridge.openExternalTermux()
            if (opened) {
                bridge.appendLine("[ok] Launched external Termux app.")
            } else {
                bridge.appendLine("error: could not open Termux intent.")
            }
        } else {
            bridge.appendLine("note: Full Termux binary execution cannot be embedded inside Google Play apps (Play Dynamic Code Loading policy).")
            bridge.appendLine("      Use built-in 'pkg list' here for DockLink mode packages, or install Termux externally to launch it from this terminal.")
        }
    }

    private fun handleScrcpy(args: List<String>, bridge: DockTerminalBridge) {
        val parsedMode = when {
            args.any { it.equals("--no-video", true) } -> RemoteMode.MIC_AUDIO
            args.any { it.startsWith("--video-source=camera", true) } -> RemoteMode.REMOTE_CAM
            args.any { it.startsWith("--gamepad=", true) || it.startsWith("--start-app=", true) } -> RemoteMode.GAME_MODE
            args.any { it.startsWith("--new-display=", true) } -> RemoteMode.VIRTUAL_DISPLAY
            else -> RemoteMode.MIRROR
        }
        bridge.selectMode(parsedMode)
        bridge.updateStreamConfig { cur ->
            var next = cur.copy(mode = parsedMode)
            args.forEach { arg ->
                when {
                    arg.startsWith("--new-display=", true) -> {
                        val spec = arg.substringAfter("=")
                        val dims = spec.substringBefore("/")
                        val dpiVal = spec.substringAfter("/", "").toIntOrNull()
                        parseWxH(dims)?.let { (w, h) -> next = next.withCustomResolution(w, h) }
                        if (dpiVal != null && dpiVal in 72..640) next = next.copy(dpi = dpiVal)
                    }
                    arg.startsWith("--camera-size=", true) -> {
                        parseWxH(arg.substringAfter("="))?.let { (w, h) -> next = next.withCustomResolution(w, h) }
                    }
                    arg.startsWith("--max-fps=", true) || arg.startsWith("--camera-fps=", true) -> {
                        arg.substringAfter("=").toIntOrNull()?.let { fps ->
                            next = next.copy(maxFps = fps.coerceIn(0, 240))
                        }
                    }
                    arg.startsWith("--video-bit-rate=", true) -> {
                        parseBitrateMbps(arg.substringAfter("="))?.let { mbps ->
                            next = next.copy(bitrateMbps = mbps)
                        }
                    }
                    arg.startsWith("--video-codec=", true) -> {
                        parseCodec(arg.substringAfter("="))?.let { codec ->
                            next = next.copy(videoCodec = codec)
                        }
                    }
                    arg.startsWith("--audio-codec=", true) -> {
                        val ac = AudioCodecType.fromId(arg.substringAfter("=").lowercase())
                        next = next.copy(audioCodec = ac)
                    }
                    arg.startsWith("--audio-source=", true) -> {
                        val src = AudioSourceType.fromId(arg.substringAfter("=").lowercase())
                        next = next.copy(audioSource = src)
                    }
                    arg.startsWith("--camera-facing=", true) -> {
                        val facing = if (arg.substringAfter("=").equals("front", true)) CameraFacing.FRONT else CameraFacing.BACK
                        next = next.copy(cameraFacing = facing)
                    }
                    arg.startsWith("--start-app=", true) -> {
                        next = next.copy(launchAppPackage = arg.substringAfter("="))
                    }
                    arg.equals("--turn-screen-off", true) -> next = next.copy(turnScreenOff = true)
                    arg.equals("--stay-awake", true) -> next = next.copy(stayAwake = true)
                }
            }
            next
        }
        if (bridge.adbConnectedEndpoint != null) {
            bridge.appendLine("[ok] Applied ${parsedMode.title} pipeline flags — launching stream...")
            bridge.startActiveStream()
        } else {
            bridge.appendLine("[ok] Applied ${parsedMode.title} flags (connect a Wireless ADB target in Dock tab to start streaming).")
        }
    }

    private fun handleMoonlight(args: List<String>, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.MOONLIGHT)
        val positional = args.filterNot { it.startsWith("-") }
        val hostCandidate = positional.dropWhile { it.equals("stream", true) }.firstOrNull()
        val appCandidate = positional.dropWhile { it.equals("stream", true) }.getOrNull(1)
        if (!hostCandidate.isNullOrBlank() && hostCandidate != "192.168.1.100") {
            bridge.updateSunshineHost(hostCandidate)
        }
        bridge.updateStreamConfig { cur ->
            var next = cur.copy(mode = RemoteMode.MOONLIGHT)
            var widthOverride: Int? = null
            var heightOverride: Int? = null
            args.forEach { arg ->
                when {
                    arg.startsWith("--res=", true) -> parseWxH(arg.substringAfter("="))?.let { (w, h) ->
                        widthOverride = w; heightOverride = h
                    }
                    arg.startsWith("--width=", true) -> widthOverride = arg.substringAfter("=").toIntOrNull()
                    arg.startsWith("--height=", true) -> heightOverride = arg.substringAfter("=").toIntOrNull()
                    arg.startsWith("--fps=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(maxFps = it.coerceIn(0, 240))
                    }
                    arg.startsWith("--bitrate=", true) -> parseBitrateMbps(arg.substringAfter("="))?.let {
                        next = next.copy(bitrateMbps = it)
                    }
                    arg.startsWith("--codec=", true) -> parseCodec(arg.substringAfter("="))?.let {
                        next = next.copy(videoCodec = it)
                    }
                }
            }
            if (widthOverride != null && heightOverride != null) {
                next = next.withCustomResolution(widthOverride!!, heightOverride!!)
            }
            next
        }
        bridge.updateMoonlightConfig { cfg ->
            var next = cfg
            if (!appCandidate.isNullOrBlank()) next = next.copy(selectedAppTitle = appCandidate)
            args.forEach { arg ->
                when {
                    arg.startsWith("--codec=", true) -> {
                        val c = when (arg.substringAfter("=").lowercase()) {
                            "h264" -> MoonlightPreferredCodec.H264
                            "hevc", "h265" -> MoonlightPreferredCodec.HEVC
                            "av1" -> MoonlightPreferredCodec.AV1
                            else -> MoonlightPreferredCodec.AUTO
                        }
                        next = next.copy(preferredCodec = c)
                    }
                    arg.startsWith("--pacing=", true) -> {
                        next = next.copy(framePacing = MoonlightFramePacingMode.fromId(arg.substringAfter("=")))
                    }
                    arg.equals("--hdr", true) -> next = next.copy(hdrEnabled = true)
                    arg.equals("--no-hdr", true) -> next = next.copy(hdrEnabled = false)
                    arg.equals("--444", true) -> next = next.copy(chroma444 = true)
                    arg.equals("--vdisplay", true) -> next = next.copy(virtualDisplayOnHost = true)
                    arg.equals("--host-audio", true) -> next = next.copy(playAudioOnHost = true)
                    arg.equals("--mic", true) -> next = next.copy(micPassthrough = true)
                    arg.equals("--perf-hud", true) -> next = next.copy(showStatsOverlay = true)
                    arg.startsWith("--audio=", true) -> {
                        next = next.copy(audioChannels = MoonlightAudioChannels.fromId(arg.substringAfter("=").replace('.', '_')))
                    }
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured Moonlight (${hostCandidate ?: "saved host"}) — launching session...")
        bridge.startActiveStream()
    }

    private fun handleSteamLink(args: List<String>, raw: String, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.STEAM_REMOTE)
        val positional = args.filterNot { it.startsWith("-") }
        val hostSpec = positional.dropWhile { it.equals("connect", true) }.firstOrNull()
        val hostPart = hostSpec?.substringBefore(':')?.takeIf { it.isNotBlank() && it != "192.168.1.100" }
        val portPart = hostSpec?.substringAfter(':', "")?.toIntOrNull()
        val appFromUri = Regex("rungameid/(\\d+)").find(raw)?.groupValues?.getOrNull(1)
        val embedRequested = args.any { it.equals("--embed", true) || it.equals("--embedded", true) }

        bridge.updateStreamConfig { cur ->
            var next = cur.copy(mode = RemoteMode.STEAM_REMOTE)
            args.forEach { arg ->
                when {
                    arg.startsWith("--res=", true) -> parseWxH(arg.substringAfter("="))?.let { (w, h) ->
                        next = next.withCustomResolution(w, h)
                    }
                    arg.startsWith("--fps=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(maxFps = it.coerceIn(0, 240))
                    }
                    arg.startsWith("--bitrate=", true) -> parseBitrateMbps(arg.substringAfter("="))?.let {
                        next = next.copy(bitrateMbps = it)
                    }
                    arg.startsWith("--codec=", true) -> parseCodec(arg.substringAfter("="))?.let {
                        next = next.copy(videoCodec = it)
                    }
                }
            }
            next
        }
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.STEAM_REMOTE)
            if (hostPart != null) next = next.copy(lanHost = hostPart)
            if (portPart != null) next = next.copy(steamPort = portPart.coerceIn(1, 65535))
            if (appFromUri != null) next = next.copy(steamAppId = appFromUri, steamStartDesktop = false)
            args.forEach { arg ->
                when {
                    arg.startsWith("--quality=", true) -> {
                        next = next.copy(steamQuality = SteamStreamQuality.fromId(arg.substringAfter("=").lowercase()))
                    }
                    arg.startsWith("--codec=", true) -> {
                        val c = arg.substringAfter("=").lowercase()
                        next = next.copy(steamHevc = c == "hevc" || c == "h265")
                    }
                    arg.equals("--hw-decode", true) -> next = next.copy(steamHardwareDecode = true)
                    arg.equals("--low-latency", true) -> next = next.copy(steamLowLatencyNetwork = true)
                    arg.equals("--match-display", true) -> next = next.copy(steamMatchDisplayResolution = true)
                    arg.equals("--perf-hud", true) -> next = next.copy(steamPerformanceOverlay = true)
                    arg.equals("--desktop", true) -> next = next.copy(steamStartDesktop = true)
                    arg.equals("--big-picture", true) -> next = next.copy(steamStartDesktop = false)
                    arg.startsWith("--app=", true) -> next = next.copy(
                        steamAppId = arg.substringAfter("=").filter(Char::isDigit),
                        steamStartDesktop = false
                    )
                    arg.startsWith("--audio=", true) -> {
                        val ch = if (arg.substringAfter("=").contains("5")) SteamAudioChannels.SURROUND_51 else SteamAudioChannels.STEREO
                        next = next.copy(steamAudioChannels = ch)
                    }
                    arg.equals("--host-audio", true) -> next = next.copy(steamHostAudio = true)
                    arg.equals("--mic", true) -> next = next.copy(steamMicPassthrough = true)
                    arg.equals("--touch-overlay", true) -> next = next.copy(steamTouchControls = true)
                }
            }
            next
        }
        if (embedRequested) {
            bridge.appendLine("[ok] Launching Embedded Steam Big Picture with synced display settings...")
            bridge.launchSteamEmbedded()
        } else {
            bridge.appendLine("[ok] Applied Steam Link settings — probing/connecting...")
            bridge.probeExtraRemote(ExtraRemoteProtocol.STEAM_REMOTE)
        }
    }

    private fun handleFreeRdp(args: List<String>, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.RDP)
        bridge.updateFreeRdpConfig { cfg ->
            var next = cfg
            args.forEach { arg ->
                when {
                    arg.startsWith("/v:", true) -> {
                        val spec = arg.substringAfter(":")
                        val h = spec.substringBefore(':').trim()
                        val p = spec.substringAfter(':', "").toIntOrNull()
                        if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                        if (p != null) next = next.copy(port = p.coerceIn(1, 65535))
                    }
                    arg.startsWith("/u:", true) -> next = next.copy(username = arg.substringAfter(":"))
                    arg.startsWith("/d:", true) -> next = next.copy(domain = arg.substringAfter(":"))
                    arg.startsWith("/bpp:", true) -> {
                        val bpp = arg.substringAfter(":").toIntOrNull()
                        val cd = RdpColorDepth.entries.firstOrNull { it.bpp == bpp }
                        if (cd != null) next = next.copy(colorDepth = cd)
                    }
                    arg.equals("/dynamic-resolution", true) -> next = next.copy(dynamicResize = true)
                    arg.equals("+clipboard", true) -> next = next.copy(clipboardSync = true)
                    arg.equals("-clipboard", true) -> next = next.copy(clipboardSync = false)
                    arg.startsWith("/gfx", true) -> next = next.copy(gfxRemoteFx = true)
                    arg.equals("+fonts", true) -> next = next.copy(fontSmoothing = true)
                    arg.equals("+home-drive", true) -> next = next.copy(driveRedirect = true)
                    arg.equals("/microphone", true) -> next = next.copy(micRedirect = true)
                    arg.equals("/multimon", true) -> next = next.copy(multiMonitor = true)
                    arg.startsWith("/sound", true) -> next = next.copy(audioMode = RdpAudioMode.LOCAL)
                    arg.equals("/audio-mode:1", true) -> next = next.copy(audioMode = RdpAudioMode.REMOTE)
                    arg.equals("/audio-mode:2", true) -> next = next.copy(audioMode = RdpAudioMode.OFF)
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured FreeRDP — launching session...")
        bridge.startActiveStream()
    }

    private fun handleVnc(args: List<String>, raw: String, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.VNC)
        val targetSpec = if (raw.startsWith("vnc://", ignoreCase = true)) {
            raw.removePrefix("vnc://").removePrefix("VNC://").substringBefore(' ')
        } else {
            args.firstOrNull { !it.startsWith("-") }
        }
        bridge.updateVncConfig { cfg ->
            var next = cfg
            if (!targetSpec.isNullOrBlank()) {
                val h = targetSpec.substringBefore(':').trim()
                val p = targetSpec.substringAfter(':', "").toIntOrNull()
                if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                if (p != null) next = next.copy(port = p.coerceIn(1, 65535))
            }
            args.forEach { arg ->
                when {
                    arg.startsWith("--encoding=", true) -> next = next.copy(encoding = VncEncoding.fromId(arg.substringAfter("=")))
                    arg.startsWith("--scale=", true) -> next = next.copy(scaleMode = VncScaleMode.fromId(arg.substringAfter("=")))
                    arg.startsWith("--quality=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(jpegQuality = it.coerceIn(1, 9))
                    }
                    arg.equals("--view-only", true) -> next = next.copy(viewOnly = true)
                    arg.equals("--shared", true) -> next = next.copy(sharedSession = true)
                    arg.equals("--tls", true) -> next = next.copy(useTls = true)
                    arg.equals("--clipboard", true) -> next = next.copy(clipboardSync = true)
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured VNC — launching session...")
        bridge.startActiveStream()
    }

    private fun handleChromeRd(bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.CHROME_REMOTE)
        bridge.appendLine("[ok] Opening Chrome Remote Desktop...")
        bridge.startActiveStream()
    }

    private fun handleRustDesk(args: List<String>, raw: String, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.RUSTDESK)
        val uriTarget = if (raw.startsWith("rustdesk://", true)) raw.substringAfter("://").substringBefore(' ') else null
        val connectIdx = args.indexOfFirst { it.equals("--connect", true) }
        val connectArg = if (connectIdx >= 0) args.getOrNull(connectIdx + 1) else uriTarget
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.RUSTDESK)
            if (!connectArg.isNullOrBlank() && connectArg != "peer-id") {
                next = next.copy(rustdeskId = connectArg)
            }
            args.forEach { arg ->
                when {
                    arg.startsWith("--port=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(rustdeskPort = it.coerceIn(1, 65535))
                    }
                    arg.startsWith("--relay=", true) -> next = next.copy(rustdeskRelayHost = arg.substringAfter("="))
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured RustDesk — probing/connecting...")
        bridge.probeExtraRemote(ExtraRemoteProtocol.RUSTDESK)
    }

    private fun handleXpra(args: List<String>, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.XPRA)
        val urlArg = args.firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.XPRA)
            if (urlArg != null) {
                val https = urlArg.startsWith("https://", true)
                val hostPort = urlArg.substringAfter("://").substringBefore('/')
                val h = hostPort.substringBefore(':')
                val p = hostPort.substringAfter(':', "").toIntOrNull()
                next = next.copy(xpraUseHttps = https)
                if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                if (p != null) next = next.copy(xpraPort = p.coerceIn(1, 65535))
            }
            args.forEach { arg ->
                when {
                    arg.startsWith("--display=", true) -> next = next.copy(xpraDisplay = arg.substringAfter("="))
                    arg.startsWith("--sound=", true) -> next = next.copy(xpraSound = arg.substringAfter("=").equals("on", true))
                    arg.startsWith("--clipboard=", true) -> next = next.copy(xpraClipboard = arg.substringAfter("=").equals("on", true))
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured Xpra HTML5 — probing endpoint...")
        bridge.probeExtraRemote(ExtraRemoteProtocol.XPRA)
    }

    private fun handleSelkies(args: List<String>, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.SELKIES)
        val urlArg = args.firstOrNull { it.startsWith("--url=", true) }?.substringAfter("=")
            ?: args.firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.SELKIES)
            if (urlArg != null) {
                val https = urlArg.startsWith("https://", true)
                val withoutScheme = urlArg.substringAfter("://")
                val hostPort = withoutScheme.substringBefore('/')
                val path = "/" + withoutScheme.substringAfter('/', "")
                val h = hostPort.substringBefore(':')
                val p = hostPort.substringAfter(':', "").toIntOrNull()
                next = next.copy(selkiesUseHttps = https, selkiesPath = path)
                if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                if (p != null) next = next.copy(selkiesPort = p.coerceIn(1, 65535))
            }
            next
        }
        bridge.appendLine("[ok] Configured Selkies WebRTC — probing endpoint...")
        bridge.probeExtraRemote(ExtraRemoteProtocol.SELKIES)
    }

    private fun handleNoMachine(args: List<String>, raw: String, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.NOMACHINE)
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.NOMACHINE)
            if (raw.startsWith("nx://", true)) {
                val spec = raw.substringAfter("://").substringBefore(' ')
                val h = spec.substringBefore(':')
                val p = spec.substringAfter(':', "").toIntOrNull()
                if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                if (p != null) next = next.copy(nomachinePort = p.coerceIn(1, 65535))
            }
            args.forEach { arg ->
                when {
                    arg.startsWith("--host=", true) -> {
                        val h = arg.substringAfter("=")
                        if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                    }
                    arg.startsWith("--port=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(nomachinePort = it.coerceIn(1, 65535))
                    }
                    arg.startsWith("--web-port=", true) -> arg.substringAfter("=").toIntOrNull()?.let {
                        next = next.copy(nomachineWebPort = it.coerceIn(1, 65535))
                    }
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured NoMachine NX — probing endpoint...")
        bridge.probeExtraRemote(ExtraRemoteProtocol.NOMACHINE)
    }

    private fun handleDeskflow(args: List<String>, bridge: DockTerminalBridge) {
        bridge.selectMode(RemoteMode.DESKFLOW)
        val positional = args.filterNot { it.startsWith("-") }.dropWhile { it.equals("client", true) }
        val hostSpec = positional.firstOrNull()
        bridge.updateExtraRemoteConfig { cfg ->
            var next = cfg.copy(protocol = ExtraRemoteProtocol.DESKFLOW)
            if (!hostSpec.isNullOrBlank()) {
                val h = hostSpec.substringBefore(':')
                val p = hostSpec.substringAfter(':', "").toIntOrNull()
                if (h.isNotBlank() && h != "192.168.1.100" && h != "host") next = next.copy(lanHost = h)
                if (p != null) next = next.copy(deskflowPort = p.coerceIn(1, 65535))
            }
            args.forEach { arg ->
                when {
                    arg.startsWith("--name=", true) -> next = next.copy(deskflowScreenName = arg.substringAfter("="))
                    arg.equals("--tls", true) -> next = next.copy(deskflowUseTls = true)
                    arg.equals("--no-tls", true) -> next = next.copy(deskflowUseTls = false)
                }
            }
            next
        }
        bridge.appendLine("[ok] Configured Deskflow KVM — connecting...")
        bridge.probeExtraRemote(ExtraRemoteProtocol.DESKFLOW)
    }

    private suspend fun runAdbForward(command: String, bridge: DockTerminalBridge) {
        val result = bridge.runAdbShell(command)
        result.onSuccess { out ->
            bridge.appendLine(out.ifBlank { "(ok)" })
        }.onFailure { err ->
            bridge.appendLine("error: ${err.message ?: "ADB command failed"}")
        }
    }

    private fun parseWxH(spec: String): Pair<Int, Int>? {
        val parts = spec.lowercase().split("x")
        if (parts.size != 2) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        if (w < 160 || h < 160) return null
        return w to h
    }

    private fun parseBitrateMbps(raw: String): Float? {
        val upper = raw.trim().uppercase()
        return when {
            upper.endsWith("M") -> upper.removeSuffix("M").toFloatOrNull()?.coerceIn(0f, 150f)
            upper.endsWith("K") -> upper.removeSuffix("K").toFloatOrNull()?.div(1000f)?.coerceIn(0f, 150f)
            else -> upper.toFloatOrNull()?.coerceIn(0f, 150f)
        }
    }

    private fun parseCodec(raw: String): VideoCodecType? = when (raw.trim().lowercase()) {
        "auto" -> VideoCodecType.AUTO
        "h264", "avc" -> VideoCodecType.H264
        "h265", "hevc" -> VideoCodecType.HEVC
        "av1" -> VideoCodecType.AV1
        else -> null
    }

    private fun tokenize(input: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var quoteChar = '"'
        for (ch in input) {
            when {
                inQuotes -> {
                    if (ch == quoteChar) inQuotes = false else cur.append(ch)
                }
                ch == '"' || ch == '\'' -> {
                    inQuotes = true
                    quoteChar = ch
                }
                ch.isWhitespace() -> {
                    if (cur.isNotEmpty()) {
                        out += cur.toString()
                        cur.clear()
                    }
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }
}
