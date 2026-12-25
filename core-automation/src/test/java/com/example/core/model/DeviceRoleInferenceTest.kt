package com.example.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceRoleInferenceTest {

    @Test
    fun infer_prioritizesHardwareFeatureFlagsForTvWatchAndTablet() {
        assertEquals(
            DeviceRole.TV,
            DeviceRole.infer(name = "Living Room", model = "UnknownBox", isTvFeature = true)
        )
        assertEquals(
            DeviceRole.WATCH,
            DeviceRole.infer(name = "Wrist", model = "SM-R910", isWatchFeature = true)
        )
        assertEquals(
            DeviceRole.TABLET,
            DeviceRole.infer(name = "Desk Screen", model = "SM-X710", isTabletFeature = true)
        )
    }

    @Test
    fun infer_detectsCommonAndroidTvModelNames() {
        assertEquals(DeviceRole.TV, DeviceRole.infer(name = "Mi Box S", model = "MIBOX4"))
        assertEquals(DeviceRole.TV, DeviceRole.infer(name = "AFTMM", model = "AFTMM"))
        assertEquals(DeviceRole.TV, DeviceRole.infer(name = "Vestel SmartTV", model = "MB180"))
    }
}
