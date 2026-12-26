package com.example.ui.icons.filled

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import com.example.ui.icons.buildAppIcon
import com.example.ui.icons.iconPath

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcTo(
        horizontalEllipseRadius = r,
        verticalEllipseRadius = r,
        theta = 0f,
        isMoreThanHalf = false,
        isPositiveArc = true,
        x1 = cx - r,
        y1 = cy
    )
    arcTo(
        horizontalEllipseRadius = r,
        verticalEllipseRadius = r,
        theta = 0f,
        isMoreThanHalf = false,
        isPositiveArc = true,
        x1 = cx + r,
        y1 = cy
    )
    close()
}

private var _DualSenseIcon: ImageVector? = null

/**
 * Custom Material-style DualSense icon featuring the four geometric
 * face-button symbols (triangle, circle, cross, square) in a diamond layout.
 */
val Icons.Filled.DualSense: ImageVector
    get() {
        _DualSenseIcon?.let { return it }
        return buildAppIcon("Filled.DualSense") {
            iconPath(fillType = PathFillType.EvenOdd) {
                // Top: Triangle
                moveTo(12f, 1.6f)
                lineTo(16.0f, 8.2f)
                lineTo(8.0f, 8.2f)
                close()
                moveTo(12f, 4.4f)
                lineTo(13.6f, 6.95f)
                lineTo(10.4f, 6.95f)
                close()

                // Left: Square
                moveTo(2.1f, 8.8f)
                lineTo(8.5f, 8.8f)
                lineTo(8.5f, 15.2f)
                lineTo(2.1f, 15.2f)
                close()
                moveTo(3.6f, 10.3f)
                lineTo(7.0f, 10.3f)
                lineTo(7.0f, 13.7f)
                lineTo(3.6f, 13.7f)
                close()

                // Right: Circle
                circle(cx = 18.7f, cy = 12.0f, r = 3.3f)
                circle(cx = 18.7f, cy = 12.0f, r = 1.8f)
            }
            iconPath(fillType = PathFillType.NonZero) {
                // Bottom: Cross (X)
                val cx = 12.0f
                val cy = 18.7f
                val s = 2.55f
                val p = 0.62f

                moveTo(cx - s + p, cy - s - p)
                lineTo(cx + s + p, cy + s - p)
                lineTo(cx + s - p, cy + s + p)
                lineTo(cx - s - p, cy - s + p)
                close()

                moveTo(cx - s - p, cy + s - p)
                lineTo(cx + s - p, cy - s - p)
                lineTo(cx + s + p, cy - s + p)
                lineTo(cx - s + p, cy + s + p)
                close()
            }
        }.also { _DualSenseIcon = it }
    }
