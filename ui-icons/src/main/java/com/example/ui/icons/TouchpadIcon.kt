package com.example.ui.icons.filled

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.example.ui.icons.buildAppIcon
import com.example.ui.icons.iconPath

private fun PathBuilder.roundedRect(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float
) {
    val r = radius.coerceAtMost(minOf(right - left, bottom - top) / 2f)
    moveTo(left + r, top)
    lineTo(right - r, top)
    quadTo(right, top, right, top + r)
    lineTo(right, bottom - r)
    quadTo(right, bottom, right - r, bottom)
    lineTo(left + r, bottom)
    quadTo(left, bottom, left, bottom - r)
    lineTo(left, top + r)
    quadTo(left, top, left + r, top)
    close()
}

private var _TouchpadIcon: ImageVector? = null

/**
 * Custom Material-style touchpad icon featuring a wide tracking pad
 * with split left/right click buttons along the bottom edge.
 */
val Icons.Filled.Touchpad: ImageVector
    get() {
        _TouchpadIcon?.let { return it }
        return buildAppIcon("Filled.Touchpad") {
            iconPath(fillType = PathFillType.EvenOdd) {
                // Outer rounded frame
                roundedRect(left = 2f, top = 4f, right = 22f, bottom = 20f, radius = 2.4f)
                // Upper multi-touch tracking surface cutout
                roundedRect(left = 4f, top = 6f, right = 20f, bottom = 13.8f, radius = 0.8f)
                // Bottom-left click zone cutout
                roundedRect(left = 4f, top = 15.4f, right = 11.2f, bottom = 18f, radius = 0.5f)
                // Bottom-right click zone cutout
                roundedRect(left = 12.8f, top = 15.4f, right = 20f, bottom = 18f, radius = 0.5f)
            }
        }.also { _TouchpadIcon = it }
    }
