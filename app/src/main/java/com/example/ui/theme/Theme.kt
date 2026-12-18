package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode

private data class AccentPalette(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val lightPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color
)

fun accentPreviewColor(preset: AppAccentPreset): Color = when (preset) {
    AppAccentPreset.CYAN -> SignalCyan
    AppAccentPreset.EMERALD -> MeshEmerald
    AppAccentPreset.AMBER -> TelemetryAmber
    AppAccentPreset.VIOLET -> Color(0xFFA855F7)
    AppAccentPreset.CORAL -> AlertCoral
}

private fun paletteFor(preset: AppAccentPreset): AccentPalette = when (preset) {
    AppAccentPreset.CYAN -> AccentPalette(
        darkPrimary = SignalCyan,
        darkOnPrimary = ObsidianBg,
        darkContainer = SignalCyanContainer,
        darkOnContainer = OnSignalCyanContainer,
        lightPrimary = LightCyanPrimary,
        lightContainer = Color(0xFFE0F2FE),
        lightOnContainer = Color(0xFF0C4A6E)
    )
    AppAccentPreset.EMERALD -> AccentPalette(
        darkPrimary = MeshEmerald,
        darkOnPrimary = ObsidianBg,
        darkContainer = MeshEmeraldContainer,
        darkOnContainer = OnMeshEmeraldContainer,
        lightPrimary = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF064E3B)
    )
    AppAccentPreset.AMBER -> AccentPalette(
        darkPrimary = TelemetryAmber,
        darkOnPrimary = ObsidianBg,
        darkContainer = TelemetryAmberContainer,
        darkOnContainer = OnTelemetryAmberContainer,
        lightPrimary = Color(0xFFD97706),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF78350F)
    )
    AppAccentPreset.VIOLET -> AccentPalette(
        darkPrimary = Color(0xFFA855F7),
        darkOnPrimary = Color.White,
        darkContainer = Color(0xFF3B1A63),
        darkOnContainer = Color(0xFFE9D5FF),
        lightPrimary = Color(0xFF7C3AED),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF4C1D95)
    )
    AppAccentPreset.CORAL -> AccentPalette(
        darkPrimary = AlertCoral,
        darkOnPrimary = Color.White,
        darkContainer = AlertCoralContainer,
        darkOnContainer = OnAlertCoralContainer,
        lightPrimary = Color(0xFFE11D48),
        lightContainer = Color(0xFFFFE4E6),
        lightOnContainer = Color(0xFF881337)
    )
}

private fun buildDarkColorScheme(accent: AccentPalette, amoledBlack: Boolean): ColorScheme = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkOnContainer,
    secondary = MeshEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = MeshEmeraldContainer,
    onSecondaryContainer = OnMeshEmeraldContainer,
    tertiary = TelemetryAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = TelemetryAmberContainer,
    onTertiaryContainer = OnTelemetryAmberContainer,
    error = AlertCoral,
    onError = Color.White,
    errorContainer = AlertCoralContainer,
    onErrorContainer = OnAlertCoralContainer,
    background = if (amoledBlack) Color.Black else ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = if (amoledBlack) Color(0xFF050507) else ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = if (amoledBlack) Color(0xFF101116) else ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = if (amoledBlack) Color.Black else ObsidianBg,
    surfaceContainerLow = if (amoledBlack) Color(0xFF06070A) else ObsidianSurface,
    surfaceContainer = if (amoledBlack) Color(0xFF0A0C10) else ObsidianSurfaceContainer,
    surfaceContainerHigh = if (amoledBlack) Color(0xFF12151C) else ObsidianSurfaceHigh,
    outline = if (amoledBlack) Color(0xFF262A34) else ObsidianOutline,
    outlineVariant = if (amoledBlack) Color(0xFF181C24) else ObsidianOutlineVariant
)

private fun buildLightColorScheme(accent: AccentPalette): ColorScheme = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightContainer,
    onPrimaryContainer = accent.lightOnContainer,
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceContainer,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

private val DockShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DockLinkTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentPreset: AppAccentPreset = AppAccentPreset.CYAN,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val amoledBlack = themeMode == AppThemeMode.AMOLED
    val accent = paletteFor(accentPreset)

    val colorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (useDark) {
            val base = dynamicDarkColorScheme(context)
            if (amoledBlack) {
                base.copy(
                    background = Color.Black,
                    surface = Color(0xFF050507),
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF06070A),
                    surfaceContainer = Color(0xFF0A0C10),
                    surfaceContainerHigh = Color(0xFF12151C)
                )
            } else base
        } else {
            dynamicLightColorScheme(context)
        }
    } else {
        if (useDark) buildDarkColorScheme(accent, amoledBlack) else buildLightColorScheme(accent)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DockTypography,
        shapes = DockShapes,
        content = content
    )
}
