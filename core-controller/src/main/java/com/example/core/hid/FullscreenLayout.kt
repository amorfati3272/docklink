package com.example.core.hid

enum class ControllerFamily(val displayName: String) {
    XBOX("Xbox"),
    NINTENDO("Nintendo"),
    DUALSENSE("DualSense"),
    RACING_WHEEL("Racing Wheel"),
    FLIGHT_STICK("Flight Stick"),
    PLATFORMER("Platformer"),
    BUTTON_BOX("Button Box")
}

enum class FullscreenContext { CONTROL, STREAM }

enum class LayoutPreset {
    CLASSIC,
    FREEFORM,
    FPS_CLAW,
    ARCADE_6,
    ARCADE_8,
    RETRO,
    SPLIT_TABLET,
    ACCESSIBILITY,
    STEAM_DECK_STYLE
}

enum class ControlKind {
    BUTTON,
    STICK,
    DPAD,
    TRIGGER,
    TOUCHPAD,
    PEDAL,
    WHEEL,
    SHIFTER,
    ROTARY,
    TOGGLE,
    MFD
}

data class ControlPlacement(
    val id: String,
    val kind: ControlKind,
    val action: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotation: Float = 0f,
    val opacity: Float = 1f
) {
    init {
        require(id.isNotBlank() && action.isNotBlank())
        require(width > 0f && height > 0f && x >= 0f && y >= 0f)
        require(x + width <= 1.00001f && y + height <= 1.00001f)
        require(rotation.isFinite() && opacity in 0f..1f)
    }
}

data class FullscreenLayout(
    val family: ControllerFamily,
    val context: FullscreenContext,
    val preset: LayoutPreset = LayoutPreset.CLASSIC,
    val controls: List<ControlPlacement> = emptyList(),
    val opacity: Float = if (context == FullscreenContext.STREAM) 0.45f else 1f,
    val transparentBackground: Boolean = context == FullscreenContext.STREAM,
    val showReadouts: Boolean = context == FullscreenContext.CONTROL,
    val protectVideoCenter: Boolean = context == FullscreenContext.STREAM,
    val snapToGrid: Boolean = true
) {
    init {
        require(opacity in 0f..1f)
        require(controls.map { it.id }.distinct().size == controls.size)
    }

    fun move(id: String, x: Float, y: Float): FullscreenLayout = copy(
        controls = controls.map { c ->
            if (c.id != id) c else c.copy(
                x = x.coerceIn(0f, (1f - c.width).coerceAtLeast(0f)),
                y = y.coerceIn(0f, (1f - c.height).coerceAtLeast(0f))
            )
        }
    )
}

data class ControllerConfiguration(
    val transportId: String,
    val deviceProfileId: String,
    val styleId: String,
    val control: FullscreenLayout,
    val stream: FullscreenLayout
) {
    init {
        require(control.context == FullscreenContext.CONTROL)
        require(stream.context == FullscreenContext.STREAM)
        require(control.family == stream.family)
    }
}
