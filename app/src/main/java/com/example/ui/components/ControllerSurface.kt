package com.example.ui.components

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadStyle

/**
 * The 6 controller presentation surfaces across DockLink. Every standard, custom-geometry,
 * and specialist Bluetooth HID layout automatically adapts its spacing, scale, surface tint,
 * border contrast, and chrome density for the active surface.
 */
enum class ControllerSurface(
    val displayLabel: String,
    val testTagSuffix: String,
    val isFullScreen: Boolean,
    val isLandscape: Boolean,
    val isAmoled: Boolean,
    val isStreamMidPanel: Boolean,
    val isStreamOverlay: Boolean
) {
    /** Control tab inline card container. */
    STANDARD(
        displayLabel = "Standard",
        testTagSuffix = "standard",
        isFullScreen = false,
        isLandscape = false,
        isAmoled = false,
        isStreamMidPanel = false,
        isStreamOverlay = false
    ),

    /** Portrait full-screen controller stage. */
    FULLSCREEN(
        displayLabel = "Full Screen",
        testTagSuffix = "fullscreen",
        isFullScreen = true,
        isLandscape = false,
        isAmoled = false,
        isStreamMidPanel = false,
        isStreamOverlay = false
    ),

    /** Rotated / landscape full-screen controller stage. */
    LANDSCAPE_FULLSCREEN(
        displayLabel = "Landscape FS",
        testTagSuffix = "landscape_fs",
        isFullScreen = true,
        isLandscape = true,
        isAmoled = false,
        isStreamMidPanel = false,
        isStreamOverlay = false
    ),

    /** True-black low-luminance hairline OLED full-screen stage. */
    AMOLED_FULLSCREEN(
        displayLabel = "AMOLED FS",
        testTagSuffix = "amoled_fs",
        isFullScreen = true,
        isLandscape = true,
        isAmoled = true,
        isStreamMidPanel = false,
        isStreamOverlay = false
    ),

    /** Stream tab docked mid-sized controller panel underneath the live video feed. */
    STREAM_MID_PANEL(
        displayLabel = "Stream Panel",
        testTagSuffix = "stream_mid",
        isFullScreen = false,
        isLandscape = false,
        isAmoled = false,
        isStreamMidPanel = true,
        isStreamOverlay = false
    ),

    /** Stream tab translucent screen-included overlay floating over live video. */
    STREAM_OVERLAY(
        displayLabel = "Stream Overlay",
        testTagSuffix = "stream_overlay",
        isFullScreen = true,
        isLandscape = true,
        isAmoled = false,
        isStreamMidPanel = false,
        isStreamOverlay = true
    );
}

/**
 * Resolves the active [ControllerSurface] from container flags.
 */
fun resolveControllerSurface(
    isFullScreen: Boolean,
    isPortrait: Boolean,
    amoledBlack: Boolean = false,
    overlayMode: Boolean = false,
    isStreamMidPanel: Boolean = false
): ControllerSurface = when {
    overlayMode -> ControllerSurface.STREAM_OVERLAY
    isFullScreen && amoledBlack -> ControllerSurface.AMOLED_FULLSCREEN
    isFullScreen && !isPortrait -> ControllerSurface.LANDSCAPE_FULLSCREEN
    isFullScreen -> ControllerSurface.FULLSCREEN
    isStreamMidPanel -> ControllerSurface.STREAM_MID_PANEL
    else -> ControllerSurface.STANDARD
}

/**
 * Visual & ergonomic metrics tuned per [ControllerSurface].
 */
@Immutable
internal data class ControllerSurfaceSpec(
    val surface: ControllerSurface,
    val scaleMultiplier: Float,
    val stagePaddingH: Dp,
    val stagePaddingV: Dp,
    val clusterGap: Dp,
    val showReadouts: Boolean,
    val idleFillAlpha: Float,
    val idleBorderAlpha: Float,
    val idleBorderWidth: Dp,
    val activeFillAlphaBoost: Float
)

/**
 * Controller visual themes:
 * - [DOCK]: clean Material 3 default Dock appearance (no hardcoded console colors or keycap skins).
 * - [REAL]: authentic console hardware finishes, legends, and textures (Xbox, DualSense, Switch).
 * - Keycap themes: mechanical keyboard color palettes shared with [MechKeycapTheme].
 */
enum class ControllerSkin(
    val id: String,
    val label: String,
    val keycapTheme: MechKeycapTheme? = null
) {
    DOCK("DOCK", "Dock (Default)", MechKeycapTheme.DOCK),
    REAL("REAL", "Real", null),
    BLUSH("BLUSH", "Blush", MechKeycapTheme.BLUSH),
    ESPRESSO("ESPRESSO", "Espresso", MechKeycapTheme.ESPRESSO),
    CLASSIC("CLASSIC", "Classic", MechKeycapTheme.CLASSIC),
    OBSIDIAN("OBSIDIAN", "Obsidian", MechKeycapTheme.OBSIDIAN),
    TERMINAL("TERMINAL", "Terminal", MechKeycapTheme.TERMINAL),
    BOTANICAL("BOTANICAL", "Botanical", MechKeycapTheme.BOTANICAL),
    OCEAN("OCEAN", "Ocean", MechKeycapTheme.OCEAN),
    SUNSET("SUNSET", "Sunset", MechKeycapTheme.SUNSET);

    val isDock: Boolean get() = this == DOCK
    val isReal: Boolean get() = this == REAL
    val isKeycapSkinned: Boolean get() = keycapTheme != null && keycapTheme != MechKeycapTheme.DOCK
    val resolvedKeycapTheme: MechKeycapTheme get() = keycapTheme ?: MechKeycapTheme.DOCK
}

/** Reactive persisted skin & tactile press state shared across all controller surfaces. */
object ControllerSkinState {
    private var loaded = false
    private var activeSkin by mutableStateOf(ControllerSkin.DOCK)
    private var tactileLoaded = false
    private var tactilePress by mutableStateOf(true)

    fun current(context: Context): ControllerSkin {
        if (!loaded) {
            activeSkin = loadControllerSkin(context)
            loaded = true
        }
        return activeSkin
    }

    fun update(context: Context, skin: ControllerSkin) {
        activeSkin = skin
        loaded = true
        saveControllerSkin(context, skin)
    }

    fun tactilePressEnabled(context: Context): Boolean {
        if (!tactileLoaded) {
            tactilePress = loadControllerTactilePress(context)
            tactileLoaded = true
        }
        return tactilePress
    }

    fun updateTactilePress(context: Context, enabled: Boolean) {
        tactilePress = enabled
        tactileLoaded = true
        saveControllerTactilePress(context, enabled)
    }
}

internal val LocalControllerSurface = compositionLocalOf { ControllerSurface.STANDARD }
internal val LocalControllerSkin = compositionLocalOf { ControllerSkin.DOCK }
internal val LocalControllerTactilePress = compositionLocalOf { true }
internal val LocalGamepadStyle = compositionLocalOf { GamepadStyle.XBOX }
internal val LocalGyroDrivenStickLabel = compositionLocalOf<String?> { null }

internal fun ControllerSurface.spec(): ControllerSurfaceSpec = when (this) {
    ControllerSurface.STANDARD -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 1.0f,
        stagePaddingH = 10.dp,
        stagePaddingV = 8.dp,
        clusterGap = 12.dp,
        showReadouts = true,
        idleFillAlpha = 1.0f,
        idleBorderAlpha = 1.0f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = 0f
    )
    ControllerSurface.FULLSCREEN -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 1.06f,
        stagePaddingH = 14.dp,
        stagePaddingV = 12.dp,
        clusterGap = 14.dp,
        showReadouts = true,
        idleFillAlpha = 1.0f,
        idleBorderAlpha = 0.92f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = 0.04f
    )
    ControllerSurface.LANDSCAPE_FULLSCREEN -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 1.10f,
        stagePaddingH = 22.dp,
        stagePaddingV = 10.dp,
        clusterGap = 20.dp,
        showReadouts = true,
        idleFillAlpha = 1.0f,
        idleBorderAlpha = 0.92f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = 0.05f
    )
    ControllerSurface.AMOLED_FULLSCREEN -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 1.06f,
        stagePaddingH = 16.dp,
        stagePaddingV = 10.dp,
        clusterGap = 16.dp,
        showReadouts = false,
        idleFillAlpha = 0.0f,
        idleBorderAlpha = 0.42f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = -0.06f
    )
    ControllerSurface.STREAM_MID_PANEL -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 0.88f,
        stagePaddingH = 6.dp,
        stagePaddingV = 4.dp,
        clusterGap = 8.dp,
        showReadouts = false,
        idleFillAlpha = 0.94f,
        idleBorderAlpha = 0.85f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = 0f
    )
    ControllerSurface.STREAM_OVERLAY -> ControllerSurfaceSpec(
        surface = this,
        scaleMultiplier = 0.92f,
        stagePaddingH = 14.dp,
        stagePaddingV = 6.dp,
        clusterGap = 10.dp,
        showReadouts = false,
        idleFillAlpha = 0.34f,
        idleBorderAlpha = 0.62f,
        idleBorderWidth = 1.dp,
        activeFillAlphaBoost = 0.08f
    )
}

/** Idle container fill tailored to the active surface and optional controller skin (DOCK & REAL keep clean base). */
@Composable
internal fun surfaceIdleFill(
    fallback: Color = MaterialTheme.colorScheme.surfaceContainerHigh
): Color {
    val surface = LocalControllerSurface.current
    val skin = LocalControllerSkin.current
    val keycapSkinned = skin.isKeycapSkinned && surface != ControllerSurface.AMOLED_FULLSCREEN
    val base = if (!keycapSkinned) fallback else skin.resolvedKeycapTheme.modFace
    return when (surface) {
        ControllerSurface.AMOLED_FULLSCREEN -> Color.Black
        ControllerSurface.STREAM_OVERLAY -> {
            if (!keycapSkinned) MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.40f)
            else skin.resolvedKeycapTheme.modSkirt.copy(alpha = 0.48f)
        }
        ControllerSurface.STREAM_MID_PANEL -> base.copy(alpha = 0.94f)
        else -> base
    }
}

/** Idle border color tailored to the active surface and optional controller skin (DOCK & REAL keep clean base). */
@Composable
internal fun surfaceIdleBorder(
    fallback: Color = MaterialTheme.colorScheme.outline
): Color {
    val surface = LocalControllerSurface.current
    val skin = LocalControllerSkin.current
    val keycapSkinned = skin.isKeycapSkinned && surface != ControllerSurface.AMOLED_FULLSCREEN
    val base = if (!keycapSkinned) fallback else skin.resolvedKeycapTheme.accentFace.copy(alpha = 0.65f)
    return when (surface) {
        ControllerSurface.AMOLED_FULLSCREEN -> MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)
        ControllerSurface.STREAM_OVERLAY -> {
            if (!keycapSkinned) MaterialTheme.colorScheme.outline.copy(alpha = 0.62f)
            else skin.resolvedKeycapTheme.accentFace.copy(alpha = 0.72f)
        }
        else -> base
    }
}

/** Active pressed fill alpha adjusted subtly for AMOLED (dimmer burn-in-safe glow) vs overlay (punchier). */
@Composable
internal fun surfaceActiveFillAlpha(base: Float): Float {
    val boost = LocalControllerSurface.current.spec().activeFillAlphaBoost
    return (base + boost).coerceIn(0.16f, 0.72f)
}

/**
 * Returns true if [layout] owns its full stage geometry (shoulders, clusters, and button layout)
 * instead of using the standard dual-stick header/body chrome.
 */
internal fun isStandaloneCustomGeometry(layout: GamepadGeometryLayout): Boolean =
    layout == GamepadGeometryLayout.RETRO ||
        layout == GamepadGeometryLayout.GAME_BOY ||
        layout == GamepadGeometryLayout.N64 ||
        layout == GamepadGeometryLayout.TWIN_STICK ||
        layout == GamepadGeometryLayout.ARCADE_6 ||
        layout == GamepadGeometryLayout.ARCADE_8 ||
        layout == GamepadGeometryLayout.LEVERLESS ||
        layout == GamepadGeometryLayout.ACCESSIBILITY ||
        layout == GamepadGeometryLayout.ACCESSIBILITY_LEFT

/**
 * Unified router for every custom non-specialist controller geometry across all 6 surfaces
 * (`Standard`, `Full Screen`, `Landscape FS`, `AMOLED FS`, `Stream Panel`, and `Stream Overlay`).
 * Eliminates duplicated stage dispatchers from panel and full-screen containers.
 */
@Composable
internal fun SharedCustomGeometryStage(
    geometryLayout: GamepadGeometryLayout,
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    abxyHoldLockEnabled: Boolean,
    freeSticksEnabled: Boolean,
    stickClickL3R3Enabled: Boolean,
    effectiveAnalogTriggers: Boolean,
    onPulseStickClick: (Boolean) -> Unit,
    controlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    editLayoutMode: Boolean = false,
    onOffsetChange: (String, GamepadControlOffset) -> Unit = { _, _ -> },
    onDragGuideChange: (GamepadDragGuideState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effectiveScale = (safeScale * LocalControllerSurface.current.spec().scaleMultiplier).coerceIn(0.75f, 1.32f)
    when (geometryLayout) {
        GamepadGeometryLayout.RETRO -> RetroPadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            hapticsEnabled = hapticsEnabled,
            abxyHoldLockEnabled = abxyHoldLockEnabled,
            includeShoulders = true,
            controlOffsets = controlOffsets,
            editLayoutMode = editLayoutMode,
            onOffsetChange = onOffsetChange,
            onDragGuideChange = onDragGuideChange,
            modifier = modifier
        )
        GamepadGeometryLayout.ARCADE_6, GamepadGeometryLayout.ARCADE_8 -> ArcadePadStage(
            buttonCount = if (geometryLayout == GamepadGeometryLayout.ARCADE_8) 8 else 6,
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            hapticsEnabled = hapticsEnabled,
            controlOffsets = controlOffsets,
            editLayoutMode = editLayoutMode,
            onOffsetChange = onOffsetChange,
            onDragGuideChange = onDragGuideChange,
            modifier = modifier
        )
        GamepadGeometryLayout.TWIN_STICK -> TwinStickPadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            freeSticksEnabled = freeSticksEnabled,
            stickClickL3R3Enabled = stickClickL3R3Enabled,
            effectiveAnalogTriggers = effectiveAnalogTriggers,
            hapticsEnabled = hapticsEnabled,
            onPulseStickClick = onPulseStickClick,
            modifier = modifier
        )
        GamepadGeometryLayout.GAME_BOY -> GameBoyPadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            hapticsEnabled = hapticsEnabled,
            modifier = modifier
        )
        GamepadGeometryLayout.N64 -> N64PadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            freeSticksEnabled = freeSticksEnabled,
            hapticsEnabled = hapticsEnabled,
            modifier = modifier
        )
        GamepadGeometryLayout.LEVERLESS -> LeverlessPadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            hapticsEnabled = hapticsEnabled,
            modifier = modifier
        )
        GamepadGeometryLayout.ACCESSIBILITY, GamepadGeometryLayout.ACCESSIBILITY_LEFT -> AccessibilityPadStage(
            gamepadState = gamepadState,
            gamepadStyle = gamepadStyle,
            palette = palette,
            safeScale = effectiveScale,
            hapticsEnabled = hapticsEnabled,
            leftHanded = geometryLayout == GamepadGeometryLayout.ACCESSIBILITY_LEFT,
            controlOffsets = controlOffsets,
            editLayoutMode = editLayoutMode,
            onOffsetChange = onOffsetChange,
            onDragGuideChange = onDragGuideChange,
            modifier = modifier
        )
        else -> Unit
    }
}
