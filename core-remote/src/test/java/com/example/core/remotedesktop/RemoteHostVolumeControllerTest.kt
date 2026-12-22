package com.example.core.remotedesktop

import com.example.core.remotetools.RemoteToolsConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteHostVolumeControllerTest {

    @Test
    fun parseOsName_detectsLinuxMacAndWindows() {
        assertEquals(RemoteHostOs.MACOS, RemoteHostVolumeController.parseOsName("Darwin"))
        assertEquals(RemoteHostOs.LINUX, RemoteHostVolumeController.parseOsName("Linux\n"))
        assertEquals(RemoteHostOs.WINDOWS, RemoteHostVolumeController.parseOsName("MINGW64_NT-10.0"))
        assertEquals(
            RemoteHostOs.WINDOWS,
            RemoteHostVolumeController.parseOsName("'uname' is not recognized as an internal or external command")
        )
        assertEquals(RemoteHostOs.WINDOWS, RemoteHostVolumeController.parseOsName(""))
    }

    @Test
    fun buildVolumeCommand_clampsAndMatchesTargetOs() {
        val macCmd = RemoteHostVolumeController.buildVolumeCommand(RemoteHostOs.MACOS, 140)
        assertTrue(macCmd.contains("osascript"))
        assertTrue(macCmd.contains("100"))

        val linuxCmd = RemoteHostVolumeController.buildVolumeCommand(RemoteHostOs.LINUX, -5)
        assertTrue(linuxCmd.contains("wpctl set-volume"))
        assertTrue(linuxCmd.contains("pactl set-sink-volume"))
        assertTrue(linuxCmd.contains("amixer"))
        assertTrue(linuxCmd.contains("0%"))

        val winCmd = RemoteHostVolumeController.buildVolumeCommand(RemoteHostOs.WINDOWS, 50)
        assertTrue(winCmd.contains("Set-AudioDevice"))
        assertTrue(winCmd.contains("nircmd.exe setsysvolume"))
        assertTrue(winCmd.contains("32767"))
    }

    @Test
    fun buildMuteCommand_targetsCorrectPlatform() {
        assertTrue(RemoteHostVolumeController.buildMuteCommand(RemoteHostOs.MACOS, true).contains("muted true"))
        assertTrue(RemoteHostVolumeController.buildMuteCommand(RemoteHostOs.MACOS, false).contains("muted false"))
        assertTrue(RemoteHostVolumeController.buildMuteCommand(RemoteHostOs.LINUX, true).contains("set-mute"))
        assertTrue(RemoteHostVolumeController.buildMuteCommand(RemoteHostOs.LINUX, false).contains("unmute"))
        assertTrue(RemoteHostVolumeController.buildMuteCommand(RemoteHostOs.WINDOWS, true).contains("PlaybackMute"))
    }

    @Test
    fun parseVolumeBridgeResponse_handlesJsonAndPlainInt() {
        assertEquals(65 to null, RemoteHostVolumeController.parseVolumeBridgeResponse("65"))
        assertEquals(42 to true, RemoteHostVolumeController.parseVolumeBridgeResponse("""{"volume":42,"muted":true}"""))
        assertEquals(100 to false, RemoteHostVolumeController.parseVolumeBridgeResponse("""{"value":150,"muted":false}"""))
    }

    @Test
    fun parseOsVolumeOutputs_handlesPipeWireAlsaMacAndWindows() {
        assertEquals(65 to true, RemoteHostVolumeController.parseLinuxVolumeOutput("Volume: 0.65 [MUTED]"))
        assertEquals(80 to false, RemoteHostVolumeController.parseLinuxVolumeOutput("[80%] [on]"))
        assertEquals(30 to true, RemoteHostVolumeController.parseLinuxVolumeOutput("Mono: 30% [off]"))
        assertEquals(55 to false, RemoteHostVolumeController.parseMacOsVolumeOutput("55\nfalse\n"))
        assertEquals(72 to true, RemoteHostVolumeController.parseWindowsVolumeOutput("72,True"))
    }

    @Test
    fun setVolume_usesSshRunnerAndDetectsOsAutomatically() = runBlocking {
        val ranCommands = mutableListOf<String>()
        val controller = RemoteHostVolumeController(
            sshRunner = { _, _, cmd ->
                ranCommands += cmd
                when {
                    cmd == "uname -s" -> Result.success("Darwin")
                    else -> Result.success("")
                }
            },
            bridgePort = 1 // avoid accidentally reaching a real service
        )
        val sshCfg = RemoteToolsConfig(username = "tester")
        controller.setVolume(host = "127.0.0.1", pct = 45, sshConfig = sshCfg)

        val state = controller.state.value
        assertEquals(45, state.volumePct)
        assertFalse(state.isSyncing)
        assertEquals(RemoteHostOs.MACOS, state.detectedOs)
        assertTrue(ranCommands.any { it == "uname -s" })
        assertTrue(ranCommands.any { it.contains("osascript") && it.contains("45") })
    }
}
