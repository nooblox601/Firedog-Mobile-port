package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FiredogDarkColorScheme = darkColorScheme(
    primary = EmberOrangeDark,
    onPrimary = Color(0xFF1B0A02),
    primaryContainer = Color(0xFF5C1D04),
    onPrimaryContainer = Color(0xFFFFDBCD),
    secondary = CobaltPulse,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1F2D59),
    onSecondaryContainer = Color(0xFFD6E2FF),
    tertiary = SolarAmber,
    onTertiary = Color(0xFF281700),
    tertiaryContainer = Color(0xFF472C00),
    onTertiaryContainer = Color(0xFFFFDFB3),
    background = ObsidianBg,
    onBackground = ObsidianText,
    surface = ObsidianSurface,
    onSurface = ObsidianText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextMuted,
    surfaceContainerLowest = Color(0xFF0D0A14),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF3E3557),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF352D4B),
    error = WarningCoral,
    onError = Color.White
)

private val FiredogLightColorScheme = lightColorScheme(
    primary = EmberOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDD0),
    onPrimaryContainer = Color(0xFF3E1100),
    secondary = CobaltPulse,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE5FF),
    onSecondaryContainer = Color(0xFF091D52),
    tertiary = SolarAmber,
    onTertiary = Color(0xFF291800),
    tertiaryContainer = Color(0xFFFFE5C2),
    onTertiaryContainer = Color(0xFF382000),
    background = AlabasterBg,
    onBackground = AlabasterText,
    surface = AlabasterSurface,
    onSurface = AlabasterText,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = AlabasterTextMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = AlabasterSurface,
    surfaceContainer = AlabasterSurfaceHigh,
    surfaceContainerHigh = AlabasterSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD7C8BC),
    outline = AlabasterOutline,
    outlineVariant = Color(0xFFE0D4CA),
    error = Color(0xFFBA1A34),
    onError = Color.White
)

private val FiredogPrivateColorScheme = darkColorScheme(
    primary = PrivateViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3B1D6E),
    onPrimaryContainer = PrivateVioletSoft,
    secondary = EmberOrangeDark,
    onSecondary = Color(0xFF1B0A02),
    secondaryContainer = Color(0xFF4D1B09),
    onSecondaryContainer = Color(0xFFFFDBCD),
    tertiary = CobaltLight,
    onTertiary = Color(0xFF071A4A),
    background = PrivateDarkBg,
    onBackground = ObsidianText,
    surface = PrivateDarkSurface,
    onSurface = ObsidianText,
    surfaceVariant = PrivateDarkSurfaceHigh,
    onSurfaceVariant = Color(0xFFC7B8E6),
    surfaceContainerLowest = Color(0xFF0D0819),
    surfaceContainerLow = PrivateDarkSurface,
    surfaceContainer = PrivateDarkSurfaceHigh,
    surfaceContainerHigh = Color(0xFF372561),
    surfaceContainerHighest = Color(0xFF432E75),
    outline = Color(0xFF5D488C),
    outlineVariant = Color(0xFF3D2C66),
    error = WarningCoral,
    onError = Color.White
)

val FiredogShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FiredogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isPrivateMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        isPrivateMode -> FiredogPrivateColorScheme
        darkTheme -> FiredogDarkColorScheme
        else -> FiredogLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FiredogTypography,
        shapes = FiredogShapes,
        content = content
    )
}
