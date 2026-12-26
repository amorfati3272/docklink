package com.example

import com.example.core.model.StreamConfig
import com.example.ui.WearInstallHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Core app-level unit sanity checks.
 */
class DockCoreUnitTest {
    @Test
    fun streamConfig_alignToStep_alignsToMultiple() {
        assertEquals(1920, StreamConfig.alignToStep(1920, 8))
        assertEquals(1080, StreamConfig.alignToStep(1082, 8))
        assertTrue(StreamConfig.alignToStep(100, 16) >= StreamConfig.MIN_STREAM_EDGE)
    }

    @Test
    fun wearInstallHelper_selectReleaseApkAsset_distinguishesWatchVsPhone() {
        val assets = listOf(
            WearInstallHelper.GitHubApkAsset("v1.0", "docklink-v1.0.apk", "https://github.com/a/1.apk", 100L),
            WearInstallHelper.GitHubApkAsset("v1.0", "docklink-playstore-v1.0.apk", "https://github.com/a/2.apk", 100L),
            WearInstallHelper.GitHubApkAsset("v1.0", "docklink-wear-v1.0.apk", "https://github.com/a/3.apk", 100L),
            WearInstallHelper.GitHubApkAsset("v1.0", "docklink-wear-playstore-v1.0.apk", "https://github.com/a/4.apk", 100L),
            WearInstallHelper.GitHubApkAsset("v1.0", "docklink-control-v1.0.apk", "https://github.com/a/5.apk", 100L)
        )

        assertEquals(
            "docklink-wear-playstore-v1.0.apk",
            WearInstallHelper.selectReleaseApkAsset(assets, isWatchTarget = true, preferPlayStoreVariant = true)?.fileName
        )
        assertEquals(
            "docklink-wear-v1.0.apk",
            WearInstallHelper.selectReleaseApkAsset(assets, isWatchTarget = true, preferPlayStoreVariant = false)?.fileName
        )
        assertEquals(
            "docklink-playstore-v1.0.apk",
            WearInstallHelper.selectReleaseApkAsset(assets, isWatchTarget = false, preferPlayStoreVariant = true)?.fileName
        )
        assertEquals(
            "docklink-v1.0.apk",
            WearInstallHelper.selectReleaseApkAsset(assets, isWatchTarget = false, preferPlayStoreVariant = false)?.fileName
        )
    }
}
