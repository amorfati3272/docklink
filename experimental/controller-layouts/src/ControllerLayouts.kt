package com.example.experimental.controller

import kotlin.math.round

// Normalized coordinates within the safe area. The toolbar is outside this coordinate system.
object ControllerLayouts {
    val generic = listOf(ControllerFamily.XBOX, ControllerFamily.NINTENDO, ControllerFamily.DUALSENSE, ControllerFamily.PLATFORMER)

    fun create(family: ControllerFamily, context: FullscreenContext, preset: LayoutPreset,
               asymmetric: Boolean, touchpad: Boolean, stickKeys: Boolean): FullscreenLayout {
        require(family in generic)
        val stream = context == FullscreenContext.STREAM
        val compact = stream || preset == LayoutPreset.SPLIT_TABLET || preset == LayoutPreset.STEAM_DECK_STYLE
        val pads = mutableListOf<ControlPlacement>()
        fun add(id: String, x: Float, y: Float, w: Float, h: Float, kind: ControlKind = ControlKind.BUTTON) {
            pads += ControlPlacement(id,kind,id,x,y,w,h)
        }
        val arcade = preset == LayoutPreset.ARCADE_6 || preset == LayoutPreset.ARCADE_8
        val retro = preset == LayoutPreset.RETRO
        val claw = preset == LayoutPreset.FPS_CLAW
        val one = preset == LayoutPreset.ACCESSIBILITY
        val triggerW = if (claw) .16f else .125f
        if (!arcade && !one) {
            add("L2",.01f,.01f,triggerW,if(claw) .21f else .16f,ControlKind.TRIGGER)
            add("R2",.99f-triggerW,.01f,triggerW,if(claw) .21f else .16f,ControlKind.TRIGGER)
            add("L1",.02f+triggerW,.01f,.12f,.16f)
            add("R1",.86f-triggerW,.01f,.12f,.16f)
        }
        if (one) {
            add("D-pad",.705f,.02f,.28f,.38f,ControlKind.DPAD)
            listOf("A","B","X","Y").forEachIndexed { i,id ->
                add(id,.705f+(i%2)*.145f,.42f+(i/2)*.20f,.13f,.185f)
            }
        } else if (arcade) {
            add("D-pad",.015f,.25f,.275f,.57f,ControlKind.DPAD)
            val count = if (preset == LayoutPreset.ARCADE_8) 4 else 3
            val keys = if (count==4) listOf("X","Y","L1","R1","A","B","L2","R2")
                       else listOf("X","Y","R1","A","B","R2")
            val span = if (stream) .35f else .53f
            keys.forEachIndexed { i,id ->
                add(id, .99f-span+(i%count)*span/count,.23f+(i/count)*.29f,span/count-.008f,.26f)
            }
        } else {
            val high = asymmetric && family != ControllerFamily.PLATFORMER && !retro
            val side = if (compact) .205f else .265f
            val inset = if (compact) .015f else .05f
            val offset = if (preset == LayoutPreset.SPLIT_TABLET) .085f else if (compact) .065f else .09f
            add(if(high)"LS" else "D-pad",inset,.235f,side,.345f,if(high) ControlKind.STICK else ControlKind.DPAD)
            if (!retro) {
                add(if(high)"D-pad" else "LS",inset+offset,.607f,side,.365f,if(high) ControlKind.DPAD else ControlKind.STICK)
                add("RS",1-inset-offset-side,.607f,side,.365f,ControlKind.STICK)
            }
            val x = 1-inset-side
            if (preset == LayoutPreset.FREEFORM) {
                listOf("X","Y","B","A").forEachIndexed { i,id ->
                    add(id,x+side*listOf(0f,.34f,.68f,.34f)[i],listOf(.32f,.173f,.32f,.46f)[i],side*.32f,.135f)
                }
            } else add("ABXY",x,.235f,side,.345f)
            if (stickKeys && !retro) {
                add("L3",.01f,.81f,if(compact) .065f else .12f,.16f)
                add("R3",if(compact) .925f else .87f,.81f,if(compact) .065f else .12f,.16f)
            }
            if (!stream && touchpad) add("Touch",.35f,.22f,.30f,.23f,ControlKind.TOUCHPAD)
        }
        val start = if (one) .70f else .365f
        listOf("Select","Home","Start").forEachIndexed { i,id -> add(id,start+i*.093f,.84f,.086f,.15f) }
        if (preset == LayoutPreset.STEAM_DECK_STYLE && touchpad && !stream) {
            pads.removeAll { it.id=="Touch" }
            add("Touch",.33f,.20f,.16f,.27f,ControlKind.TOUCHPAD)
            add("Touch2",.51f,.20f,.16f,.27f,ControlKind.TOUCHPAD)
        }
        return FullscreenLayout(family,context,preset,pads)
    }

    fun adjust(c: ControlPlacement, x: Float, y: Float, scale: Float, fade: Float,
               snap: Boolean, protect: Boolean): ControlPlacement {
        fun grid(v: Float) = if (snap) round(v*64)/64 else v
        val w = (c.width*scale).coerceIn(.04f,if(protect) .35f else .8f)
        val h = (c.height*scale).coerceIn(.08f,.8f)
        var left = grid(x).coerceIn(0f,1f-w)
        val top = grid(y).coerceIn(0f,1f-h)
        if (protect && top < .80f && top+h > .23f && left < .64f && left+w > .36f)
            left = if (left+w/2 < .5f) .36f-w else .64f
        return c.copy(x=left,y=top,width=w,height=h,opacity=fade.coerceIn(.2f,1f))
    }
}
