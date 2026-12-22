package com.example.experimental.controller

import org.junit.Test

class LayoutChecksTest {
    @Test
    fun allPresetsKeepStreamVideoCenterClear() {
        for (family in ControllerLayouts.generic) {
            for (mode in FullscreenContext.entries) {
                for (preset in LayoutPreset.entries) {
                    for (asym in listOf(true, false)) {
                        for (touch in listOf(true, false)) {
                            for (keys in listOf(true, false)) {
                                val layout = ControllerLayouts.create(family, mode, preset, asym, touch, keys)
                                for (c in layout.controls) {
                                    for (v in listOf(-1f, 0.4f, 2f)) {
                                        val p = ControllerLayouts.adjust(c, v, v, 1f, 1f, true, layout.protectVideoCenter)
                                        if (mode == FullscreenContext.STREAM) {
                                            check(p.y >= 0.8f || p.y + p.height <= 0.23f || p.x + p.width <= 0.36001f || p.x >= 0.63999f) {
                                                "Overlap in center for $family/$mode/$preset control=${c.id} -> $p"
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
