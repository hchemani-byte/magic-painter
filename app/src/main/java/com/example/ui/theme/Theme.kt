package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AirDrawColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = MidnightDeep,
    primaryContainer = IndigoCard,
    onPrimaryContainer = NeonCyan,
    secondary = NeonGold,
    onSecondary = MidnightDeep,
    secondaryContainer = IndigoSurfaceVariant,
    onSecondaryContainer = NeonGold,
    tertiary = NeonMagenta,
    onTertiary = TextPrimary,
    background = MidnightDeep,
    onBackground = TextPrimary,
    surface = IndigoSurface,
    onSurface = TextPrimary,
    surfaceVariant = IndigoSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = IndigoBorder,
    error = NeonRed,
    onError = TextPrimary,
)

private val AirDrawShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AirDrawTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AirDrawColorScheme,
            typography = AppTypography,
            shapes = AirDrawShapes,
            content = content,
        )
    }
}
