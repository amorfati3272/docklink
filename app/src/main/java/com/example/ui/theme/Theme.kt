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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.webhub.WebHubServer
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
    AppAccentPreset.DUCKLING -> SignalCyan
    AppAccentPreset.CORAL -> DucklingBlush
    AppAccentPreset.AMBER -> TelemetryAmber
    AppAccentPreset.EMERALD -> MeshEmerald
    AppAccentPreset.VIOLET -> DucklingPeriwinkle
}

private fun paletteFor(preset: AppAccentPreset): AccentPalette = when (preset) {
    AppAccentPreset.DUCKLING -> AccentPalette(
        darkPrimary = SignalCyan,
        darkOnPrimary = DucklingInk,
        darkContainer = SignalCyanContainer,
        darkOnContainer = OnSignalCyanContainer,
        lightPrimary = LightCyanPrimary,
        lightContainer = Color(0xFFFFF2B2),
        lightOnContainer = Color(0xFF3B2800)
    )
    AppAccentPreset.CORAL -> AccentPalette(
        darkPrimary = DucklingBlush,
        darkOnPrimary = DucklingInk,
        darkContainer = Color(0xFF3E222B),
        darkOnContainer = Color(0xFFFFE4EC),
        lightPrimary = Color(0xFFC94A6D),
        lightContainer = Color(0xFFFFE4EC),
        lightOnContainer = Color(0xFF5E172B)
    )
    AppAccentPreset.AMBER -> AccentPalette(
        darkPrimary = TelemetryAmber,
        darkOnPrimary = DucklingInk,
        darkContainer = TelemetryAmberContainer,
        darkOnContainer = OnTelemetryAmberContainer,
        lightPrimary = Color(0xFFC86D1F),
        lightContainer = Color(0xFFFFECD6),
        lightOnContainer = Color(0xFF5A2B06)
    )
    AppAccentPreset.EMERALD -> AccentPalette(
        darkPrimary = MeshEmerald,
        darkOnPrimary = DucklingInk,
        darkContainer = MeshEmeraldContainer,
        darkOnContainer = OnMeshEmeraldContainer,
        lightPrimary = Color(0xFF158A65),
        lightContainer = Color(0xFFD6FCEE),
        lightOnContainer = Color(0xFF0A4735)
    )
    AppAccentPreset.VIOLET -> AccentPalette(
        darkPrimary = DucklingPeriwinkle,
        darkOnPrimary = DucklingInk,
        darkContainer = Color(0xFF1E2D4A),
        darkOnContainer = Color(0xFFDBE9FF),
        lightPrimary = Color(0xFF3B6FD4),
        lightContainer = Color(0xFFDBE9FF),
        lightOnContainer = Color(0xFF142D61)
    )
}

private fun buildDarkColorScheme(accent: AccentPalette, amoledBlack: Boolean): ColorScheme = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = accent.darkOnPrimary,
    primaryContainer = accent.darkContainer,
    onPrimaryContainer = accent.darkOnContainer,
    secondary = MeshEmerald,
    onSecondary = DucklingInk,
    secondaryContainer = MeshEmeraldContainer,
    onSecondaryContainer = OnMeshEmeraldContainer,
    tertiary = TelemetryAmber,
    onTertiary = DucklingInk,
    tertiaryContainer = TelemetryAmberContainer,
    onTertiaryContainer = OnTelemetryAmberContainer,
    error = AlertCoral,
    onError = DucklingInk,
    errorContainer = AlertCoralContainer,
    onErrorContainer = OnAlertCoralContainer,
    background = if (amoledBlack) Color.Black else ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = if (amoledBlack) Color(0xFF070709) else ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = if (amoledBlack) Color(0xFF141518) else ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = if (amoledBlack) Color.Black else ObsidianBg,
    surfaceContainerLow = if (amoledBlack) Color(0xFF0B0C0E) else ObsidianSurface,
    surfaceContainer = if (amoledBlack) Color(0xFF111215) else ObsidianSurfaceContainer,
    surfaceContainerHigh = if (amoledBlack) Color(0xFF191B20) else ObsidianSurfaceHigh,
    outline = if (amoledBlack) Color(0xFF2E3038) else ObsidianOutline,
    outlineVariant = if (amoledBlack) Color(0xFF202228) else ObsidianOutlineVariant,
    inverseSurface = if (amoledBlack) Color(0xFF191B20) else ObsidianSurfaceHigh,
    inverseOnSurface = TextPrimaryDark,
    inversePrimary = accent.darkPrimary
)

private fun buildLightColorScheme(accent: AccentPalette): ColorScheme = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.lightContainer,
    onPrimaryContainer = accent.lightOnContainer,
    secondary = Color(0xFF158A65),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6FCEE),
    onSecondaryContainer = Color(0xFF0A4735),
    tertiary = Color(0xFFC86D1F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFECD6),
    onTertiaryContainer = Color(0xFF5A2B06),
    error = Color(0xFFD43B54),
    onError = Color.White,
    errorContainer = Color(0xFFFFDFE4),
    onErrorContainer = Color(0xFF691423),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF7EE),
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceContainer,
    outline = Color(0xFFDDD5C3),
    outlineVariant = Color(0xFFEDE7D8),
    inverseSurface = LightSurfaceContainer,
    inverseOnSurface = LightTextPrimary,
    inversePrimary = accent.lightPrimary
)

private val DockShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DockLinkTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentPreset: AppAccentPreset = AppAccentPreset.DUCKLING,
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

    val webHubCss = remember(colorScheme) { colorScheme.toWebHubCss() }
    SideEffect { WebHubServer.updateThemeCss(webHubCss) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DockTypography,
        shapes = DockShapes,
        content = content
    )
}

private fun Color.toWebHex(): String =
    "#" + (toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

private fun ColorScheme.toWebHubCss(): String {
    val isDark = background.luminance() < 0.5f
    return buildString {
        append(if (isDark) "color-scheme:dark;" else "color-scheme:light;")
        append("--bg:").append(background.toWebHex()).append(';')
        append("--surface:").append(surface.toWebHex()).append(';')
        append("--surface2:").append(surfaceContainer.toWebHex()).append(';')
        append("--border:").append(outline.toWebHex()).append(';')
        append("--primary:").append(primary.toWebHex()).append(';')
        append("--on-primary:").append(onPrimary.toWebHex()).append(';')
        append("--selected:").append(primaryContainer.toWebHex()).append(';')
        append("--on-selected:").append(onPrimaryContainer.toWebHex()).append(';')
        append("--secondary:").append(secondary.toWebHex()).append(';')
        append("--on-secondary:").append(onSecondary.toWebHex()).append(';')
        append("--tertiary:").append(tertiary.toWebHex()).append(';')
        append("--error:").append(error.toWebHex()).append(';')
        append("--text:").append(onSurface.toWebHex()).append(';')
        append("--muted:").append(onSurfaceVariant.toWebHex()).append(';')
    }
}
