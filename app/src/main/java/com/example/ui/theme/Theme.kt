package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ForgeDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = IdeBackground,
    primaryContainer = CyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldSecondary,
    onSecondary = IdeBackground,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = VioletTertiary,
    onTertiary = IdeBackground,
    background = IdeBackground,
    onBackground = TextPrimary,
    surface = IdeSurface,
    onSurface = TextPrimary,
    surfaceVariant = IdeSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = IdeSurface,
    surfaceContainerHigh = IdeSurfaceElevated,
    surfaceContainerHighest = IdeSurfaceHighest,
    outline = IdeBorder,
    outlineVariant = IdeSurfaceHighest,
    error = CrimsonError,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary
)

val ForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ForgeIDETheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ForgeDarkColorScheme,
        typography = ForgeTypography,
        shapes = ForgeShapes,
        content = content
    )
}
