package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.hid.HidControllerProfile
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadStyle
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.DualSense
import com.example.ui.icons.filled.Gamepad
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.MyLocation
import com.example.ui.icons.filled.PanToolAlt
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports

/**
 * Selectable quick-switch slots for the Gamepad tab tap-to-cycle rotation.
 * Users can pick up to 4 slots (default: Xbox, Switch, DualSense).
 */
enum class GamepadQuickSlot(
    val id: String,
    val label: String,
    val shortLabel: String,
    val isSpecialistStage: Boolean = false
) {
    XBOX("xbox", "Xbox", "Xbox"),
    SWITCH("switch", "Switch", "Switch"),
    DUALSENSE("dualsense", "DualSense", "DualSense"),
    BUTTON_BOX("button_box", "Button Box", "Btn Box", isSpecialistStage = true),
    FLIGHT("flight", "Flight Stick", "Flight", isSpecialistStage = true),
    WHEEL("wheel", "Racing Wheel", "Wheel", isSpecialistStage = true),
    MOTION_GYRO("motion_gyro", "Motion Gyro", "Gyro", isSpecialistStage = true),
    PLATFORMER("platformer", "Platformer", "Platformer"),
    ARCADE("arcade", "Arcade 6", "Arcade"),
    RETRO("retro", "SNES Retro", "SNES");

    fun iconVector(): ImageVector = when (this) {
        XBOX -> androidx.compose.material.icons.Icons.Filled.SportsEsports
        SWITCH -> androidx.compose.material.icons.Icons.Filled.Gamepad
        DUALSENSE -> androidx.compose.material.icons.Icons.Filled.DualSense
        BUTTON_BOX -> androidx.compose.material.icons.Icons.Filled.GridView
        FLIGHT -> androidx.compose.material.icons.Icons.Filled.MyLocation
        WHEEL -> androidx.compose.material.icons.Icons.Filled.Speed
        MOTION_GYRO -> androidx.compose.material.icons.Icons.Filled.ScreenRotation
        PLATFORMER -> androidx.compose.material.icons.Icons.Filled.PanToolAlt
        ARCADE -> androidx.compose.material.icons.Icons.Filled.Apps
        RETRO -> androidx.compose.material.icons.Icons.Filled.Dashboard
    }

    val mappedStyle: GamepadStyle?
        get() = when (this) {
            XBOX -> GamepadStyle.XBOX
            SWITCH -> GamepadStyle.NINTENDO
            DUALSENSE -> GamepadStyle.DUALSENSE
            else -> null
        }

    val mappedGeometry: GamepadGeometryLayout?
        get() = when (this) {
            XBOX, SWITCH, DUALSENSE, PLATFORMER -> GamepadGeometryLayout.STANDARD
            ARCADE -> GamepadGeometryLayout.ARCADE_6
            RETRO -> GamepadGeometryLayout.RETRO
            BUTTON_BOX, FLIGHT, WHEEL, MOTION_GYRO -> null
        }

    val mappedHidProfile: HidControllerProfile
        get() = when (this) {
            BUTTON_BOX -> HidControllerProfile.BUTTON_BOX
            FLIGHT -> HidControllerProfile.FLIGHT_STICK
            WHEEL -> HidControllerProfile.RACING_WHEEL
            MOTION_GYRO -> HidControllerProfile.MOTION_CONTROLLER
            else -> HidControllerProfile.WINDOWS_DINPUT
        }

    val mappedGenrePreset: GamepadGenrePreset?
        get() = when (this) {
            PLATFORMER -> GamepadGenrePreset.PLATFORMER
            else -> null
        }

    companion object {
        const val MIN_SLOTS = 2
        const val MAX_SLOTS = 5

        val DEFAULT_SLOTS: List<GamepadQuickSlot> = listOf(XBOX, SWITCH, DUALSENSE)

        fun fromId(id: String?): GamepadQuickSlot? = entries.firstOrNull { it.id == id }
    }
}

private const val PREFS_NAME = "docklink_gamepad_quick_slots"
private const val KEY_SLOT_IDS = "slot_ids"

fun loadGamepadQuickSlots(context: Context): List<GamepadQuickSlot> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_SLOT_IDS, null)
        ?.split(',')
        ?.mapNotNull { GamepadQuickSlot.fromId(it.trim()) }
        ?.distinct()
        ?.take(GamepadQuickSlot.MAX_SLOTS)
    return if (raw != null && raw.size >= GamepadQuickSlot.MIN_SLOTS) raw else GamepadQuickSlot.DEFAULT_SLOTS
}

fun saveGamepadQuickSlots(context: Context, slots: List<GamepadQuickSlot>) {
    val clean = slots.distinct().take(GamepadQuickSlot.MAX_SLOTS)
        .ifEmpty { GamepadQuickSlot.DEFAULT_SLOTS }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SLOT_IDS, clean.joinToString(",") { it.id })
        .apply()
}

@Composable
fun GamepadQuickSlotsDialog(
    selectedSlots: List<GamepadQuickSlot>,
    onSave: (List<GamepadQuickSlot>) -> Unit,
    onDismiss: () -> Unit
) {
    QuickSlotsPickerDialog(
        title = androidx.compose.ui.res.stringResource(com.example.R.string.gamepad_slots_dialog_title),
        hint = androidx.compose.ui.res.stringResource(
            com.example.R.string.gamepad_slots_dialog_hint,
            GamepadQuickSlot.MIN_SLOTS,
            GamepadQuickSlot.MAX_SLOTS
        ),
        allOptions = GamepadQuickSlot.entries,
        selectedSlots = selectedSlots,
        defaultSlots = GamepadQuickSlot.DEFAULT_SLOTS,
        minSlots = GamepadQuickSlot.MIN_SLOTS,
        maxSlots = GamepadQuickSlot.MAX_SLOTS,
        optionId = { it.id },
        optionLabel = { it.shortLabel },
        optionIcon = { it.iconVector() },
        optionTagPrefix = "gamepad_slot_option_",
        tagPrefix = "gamepad_slots",
        onSave = onSave,
        onDismiss = onDismiss
    )
}
