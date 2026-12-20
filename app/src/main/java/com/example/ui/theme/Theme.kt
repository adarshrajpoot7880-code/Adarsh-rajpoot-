package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArcadeDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = AbyssNavy,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = CrimsonFire,
    onSecondary = TextPrimary,
    secondaryContainer = CrimsonDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = SolarAmber,
    onTertiary = AbyssNavy,
    background = AbyssNavy,
    onBackground = TextPrimary,
    surface = ConsoleSlate,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceBorder,
    error = CrimsonFire,
    onError = TextPrimary
)

private val ArcadeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun CarFireBattleTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ArcadeDarkColorScheme,
        typography = AppTypography,
        shapes = ArcadeShapes,
        content = content
    )
}
