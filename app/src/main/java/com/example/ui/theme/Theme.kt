package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShivamDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = ElevatedNavy,
    onPrimaryContainer = NeonCyan,
    secondary = ElectricPurple,
    onSecondary = TextPrimary,
    secondaryContainer = ColorTokens.PurpleContainer,
    onSecondaryContainer = ElectricPurpleSoft,
    tertiary = CyberBlue,
    onTertiary = TextPrimary,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightSurface,
    surfaceContainerHigh = ElevatedNavy,
    outline = GlassBorder,
    outlineVariant = ColorTokens.SubtleBorder,
    error = StatusCrimson,
    onError = TextPrimary
)

private object ColorTokens {
    val PurpleContainer = androidx.compose.ui.graphics.Color(0xFF21174A)
    val SubtleBorder = androidx.compose.ui.graphics.Color(0xFF182447)
}

val ShivamShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShivamAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ShivamDarkColorScheme,
        typography = ShivamTypography,
        shapes = ShivamShapes,
        content = content
    )
}
