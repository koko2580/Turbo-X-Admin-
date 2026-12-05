package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TurboDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = NeonEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = NeonEmeraldContainer,
    onSecondaryContainer = NeonEmerald,
    tertiary = TacticalAmber,
    onTertiary = ObsidianBg,
    tertiaryContainer = TacticalAmberContainer,
    onTertiaryContainer = TacticalAmber,
    error = CrimsonAlert,
    onError = TextPrimary,
    errorContainer = CrimsonAlertContainer,
    onErrorContainer = CrimsonAlert,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CommandSurface,
    onSurface = TextPrimary,
    surfaceVariant = CommandSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CommandSurface,
    surfaceContainer = CommandSurfaceVariant,
    surfaceContainerHigh = CommandSurfaceElevated,
    surfaceContainerHighest = CommandSurfaceElevated,
    outline = CommandBorder,
    outlineVariant = CommandBorder.copy(alpha = 0.55f),
)

private val TurboShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TurboXAdminTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = TurboDarkColorScheme,
        typography = Typography,
        shapes = TurboShapes,
        content = content,
    )
}
