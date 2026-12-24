package com.example.core.link

enum class LinkCategory(val id: String, val label: String) {
    QUICK_TOOLS("quick_tools", "Quick"),
    SOUND_MEDIA("sound_media", "Sound & Media"),
    DISPLAY("display", "Display"),
    POWER_SYSTEM("power_system", "System")
}

enum class VolumeStreamType(val streamId: Int, val label: String) {
    MEDIA(3, "Media"),
    RING(2, "Ring"),
    NOTIFICATION(5, "Notification"),
    ALARM(4, "Alarm"),
    CALL(0, "Call")
}

enum class RingerMode(val value: Int, val cmdArg: String, val label: String) {
    SILENT(0, "SILENT", "Silent"),
    VIBRATE(1, "VIBRATE", "Vibrate"),
    NORMAL(2, "NORMAL", "Normal");

    companion object {
        fun fromInt(v: Int): RingerMode = entries.firstOrNull { it.value == v } ?: NORMAL
    }
}

enum class DndMode(val zenValue: Int, val cmdArg: String, val label: String) {
    OFF(0, "off", "Off"),
    PRIORITY(1, "priority", "Priority"),
    ALARMS(3, "alarms", "Alarms"),
    SILENCE(2, "none", "Total Silence");

    companion object {
        fun fromZenInt(v: Int): DndMode = entries.firstOrNull { it.zenValue == v } ?: OFF
    }
}

enum class DarkModeState(val cmdArg: String, val label: String) {
    NO("no", "Light"),
    YES("yes", "Dark"),
    AUTO("auto", "Auto")
}

enum class ForcedOrientation(val rotationValue: Int, val label: String, val shortLabel: String) {
    PORTRAIT(0, "Portrait (0°)", "0°"),
    LANDSCAPE(1, "Landscape (90°)", "90°"),
    REVERSE_PORTRAIT(2, "Portrait (180°)", "180°"),
    REVERSE_LANDSCAPE(3, "Landscape (270°)", "270°");

    companion object {
        fun fromInt(v: Int): ForcedOrientation = entries.firstOrNull { it.rotationValue == v } ?: PORTRAIT
    }
}

enum class ThermalThrottleStatus(val level: Int, val label: String) {
    NONE(0, "Normal"),
    LIGHT(1, "Light"),
    MODERATE(2, "Moderate"),
    SEVERE(3, "Severe"),
    CRITICAL(4, "Critical"),
    EMERGENCY(5, "Emergency"),
    SHUTDOWN(6, "Shutdown"),
    UNKNOWN(-1, "Unavailable");

    companion object {
        fun fromLevel(level: Int): ThermalThrottleStatus =
            entries.firstOrNull { it.level == level } ?: UNKNOWN
    }
}

data class VolumeStreamState(
    val type: VolumeStreamType,
    val current: Int = 0,
    val min: Int = 0,
    val max: Int = 15
)

data class MediaSessionInfo(
    val packageName: String = "",
    val appLabel: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val capturedAtElapsedMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0 // 0=Off, 1=One, 2=All
) {
    val hasActiveTrack: Boolean
        get() = title.isNotBlank() || packageName.isNotBlank()
}

data class AudioOutputRoute(
    val id: String,
    val label: String,
    val type: String, // SPEAKER, BLUETOOTH, WIRED, USB, EARPIECE
    val isActive: Boolean
)

data class AppAudioState(
    val packageName: String,
    val label: String,
    val volumePercent: Int = 100,
    val isMuted: Boolean = false,
    val isPlaying: Boolean = false,
    val supportsFineVolume: Boolean = false
)

data class SoundMediaState(
    val volumes: Map<VolumeStreamType, VolumeStreamState> = VolumeStreamType.entries.associateWith {
        VolumeStreamState(type = it, current = 0, min = 0, max = if (it == VolumeStreamType.MEDIA) 15 else 7)
    },
    val ringerMode: RingerMode = RingerMode.NORMAL,
    val dndMode: DndMode = DndMode.OFF,
    val activeMedia: MediaSessionInfo = MediaSessionInfo(),
    val availableMediaApps: List<Pair<String, String>> = emptyList(), // packageName to label
    val audioOutputs: List<AudioOutputRoute> = emptyList(),
    val audioOutputSwitchingSupported: Boolean = false,
    val isFindingDevice: Boolean = false,
    val appVolumes: List<AppAudioState> = emptyList(),
    val perAppVolumeSupported: Boolean = false,
    val sleepTimerEndEpochMs: Long = 0L
)

data class DisplayControlState(
    val brightness: Int = 128, // 0..255
    val autoBrightness: Boolean = false,
    val screenTimeoutMs: Long = 60_000L,
    val autoRotation: Boolean = true,
    val forcedOrientation: ForcedOrientation = ForcedOrientation.PORTRAIT,
    val darkMode: DarkModeState = DarkModeState.AUTO,
    val nightLightEnabled: Boolean = false,
    val physicalResolution: String = "",
    val overrideResolution: String? = null,
    val physicalDensity: Int = 0,
    val overrideDensity: Int? = null,
    val activeRefreshRateHz: Float = 60f,
    val peakRefreshRateHz: Float = 0f,
    val supportedRefreshRatesHz: List<Int> = emptyList(),
    val isScreenAwake: Boolean = true,
    val keepScreenAwake: Boolean = false,
    val extraDimEnabled: Boolean = false,
    val extraDimIntensity: Int = 50, // 0..100
    val aodSupported: Boolean = false,
    val aodEnabled: Boolean = false
) {
    val effectiveResolution: String
        get() = overrideResolution?.takeIf { it.isNotBlank() } ?: physicalResolution.ifBlank { "Unknown" }

    val effectiveDensity: Int
        get() = overrideDensity ?: physicalDensity
}

data class ManagedAppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean = false,
    val isDisabled: Boolean = false
)

data class RunningServiceInfo(
    val packageName: String,
    val serviceClass: String,
    val processName: String,
    val pid: Int? = null,
    val isForeground: Boolean = false
)

data class PowerSystemState(
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val chargingSource: String = "Battery", // AC, USB, Wireless, Full, Discharging
    val batteryTempC: Float? = null,
    val estimatedBatteryDuration: String = "Unavailable",
    val batterySaverEnabled: Boolean = false,
    val storageUsedBytes: Long = 0L,
    val storageTotalBytes: Long = 0L,
    val ramUsedBytes: Long = 0L,
    val ramTotalBytes: Long = 0L,
    val cpuTempC: Float? = null,
    val thermalStatus: ThermalThrottleStatus = ThermalThrottleStatus.UNKNOWN,
    val uptimeSeconds: Long = 0L,
    val managedApps: List<ManagedAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val runningServices: List<RunningServiceInfo> = emptyList(),
    val isLoadingServices: Boolean = false
)

data class QuickTogglesState(
    val wifiEnabled: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val mobileDataEnabled: Boolean = false,
    val flashlightEnabled: Boolean = false,
    val tetherEnabled: Boolean = false,
    val wifiSsid: String = "",
    val localIp: String = ""
)

data class DeviceLinkState(
    val isRefreshing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val isPartialSync: Boolean = false,
    val syncSummary: String = "",
    val lastError: String? = null,
    val soundMedia: SoundMediaState = SoundMediaState(),
    val display: DisplayControlState = DisplayControlState(),
    val powerSystem: PowerSystemState = PowerSystemState(),
    val quickToggles: QuickTogglesState = QuickTogglesState(),
    val lastClipboardPreview: String = ""
)
