package com.example.experimental.controller

fun main() {
    for (family in ControllerLayouts.generic)
    for (mode in FullscreenContext.values())
    for (preset in LayoutPreset.values())
    for (asym in listOf(true,false))
    for (touch in listOf(true,false))
    for (keys in listOf(true,false)) {
        val layout = ControllerLayouts.create(family,mode,preset,asym,touch,keys)
        for (c in layout.controls) {
            for (v in listOf(-1f,.4f,2f)) {
                val p = ControllerLayouts.adjust(c,v,v,1f,1f,true,layout.protectVideoCenter)
                if (mode == FullscreenContext.STREAM)
                    check(p.y >= .8f || p.y+p.height <= .23f || p.x+p.width <= .36001f || p.x >= .63999f)
            }
        }
    }
}
