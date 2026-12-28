package com.example.core.link

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkAndroidCompatibilityTest {

    @Test
    fun wifiAndBluetoothTiersAdaptAutomaticallyAcrossAndroidVersions() {
        val oreo = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.O_MR1,
            releaseLabel = "8.1",
            privilegedShellActive = false
        )
        val oreoWifi = oreo.features.first { it.id == "wifi" }
        val oreoBt = oreo.features.first { it.id == "bt" }
        assertEquals(LinkSupportTier.DIRECT_API, oreoWifi.tier)
        assertEquals(LinkSupportTier.DIRECT_API, oreoBt.tier)

        val android12WithPerm = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.S,
            releaseLabel = "12",
            hasBluetoothConnect = true
        )
        assertEquals(
            LinkSupportTier.SYSTEM_PANEL,
            android12WithPerm.features.first { it.id == "wifi" }.tier
        )
        assertEquals(
            LinkSupportTier.DIRECT_API,
            android12WithPerm.features.first { it.id == "bt" }.tier
        )

        val android14 = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            hasBluetoothConnect = true
        )
        assertEquals(
            LinkSupportTier.SYSTEM_PANEL,
            android14.features.first { it.id == "bt" }.tier
        )
    }

    @Test
    fun privilegedShellUpgradesRestrictedTogglesAndHotspotRequiresAndroid11Plus() {
        val qPrivileged = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.Q,
            releaseLabel = "10",
            privilegedShellActive = true
        )
        assertEquals(
            LinkSupportTier.PRIVILEGED_BRIDGE,
            qPrivileged.features.first { it.id == "wifi" }.tier
        )
        // SoftAP CLI command starts on Android 11+ (API 30)
        assertEquals(
            LinkSupportTier.SYSTEM_PANEL,
            qPrivileged.features.first { it.id == "tether" }.tier
        )

        val uPrivileged = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = true
        )
        assertEquals(
            LinkSupportTier.PRIVILEGED_BRIDGE,
            uPrivileged.features.first { it.id == "tether" }.tier
        )
        assertTrue(uPrivileged.privilegedCount >= 3)
    }

    @Test
    fun grantedReadyReflectsGrantedPermissionsAndPrivilegedShell() {
        val restricted14 = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = false,
            canWriteSettings = false,
            hasDndPolicyAccess = false,
            hasBluetoothConnect = false
        )
        val brightnessRestricted = restricted14.features.first { it.id == "brightness_display" }
        val dndRestricted = restricted14.features.first { it.id == "ringer_dnd" }
        val flashlightRestricted = restricted14.features.first { it.id == "flashlight" }
        assertEquals(false, brightnessRestricted.isGrantedReady)
        assertEquals(false, dndRestricted.isGrantedReady)
        assertEquals(true, flashlightRestricted.isGrantedReady)

        val granted14 = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = false,
            canWriteSettings = true,
            hasDndPolicyAccess = true,
            hasBluetoothConnect = true
        )
        assertEquals(true, granted14.features.first { it.id == "brightness_display" }.isGrantedReady)
        assertEquals(true, granted14.features.first { it.id == "ringer_dnd" }.isGrantedReady)
        assertTrue(granted14.grantedReadyCount > restricted14.grantedReadyCount)

        val privileged14 = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = true
        )
        assertEquals(privileged14.features.size, privileged14.grantedReadyCount)
    }

    @Test
    fun remoteFlashlightIsDirectForPeerAppAndLimitedForRawAdb() {
        val remotePeer = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = true,
            isControllingLocalDevice = false,
            isDirectPeerConnected = true
        )
        val peerTorch = remotePeer.features.first { it.id == "flashlight" }
        assertEquals(LinkSupportTier.DIRECT_API, peerTorch.tier)
        assertEquals(true, peerTorch.isGrantedReady)

        val remoteRawAdb = LinkAndroidCompatibilityResolver.resolveForDevice(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            releaseLabel = "14",
            privilegedShellActive = true,
            isControllingLocalDevice = false,
            isDirectPeerConnected = false
        )
        val adbTorch = remoteRawAdb.features.first { it.id == "flashlight" }
        assertEquals(LinkSupportTier.LIMITED, adbTorch.tier)
        assertEquals(false, adbTorch.isGrantedReady)
    }
}
