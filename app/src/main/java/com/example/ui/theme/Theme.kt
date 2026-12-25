package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TicoDarkColorScheme = darkColorScheme(
    primary = TicoBlue,
    onPrimary = TextPrimary,
    primaryContainer = TicoBlueContainer,
    onPrimaryContainer = OnTicoBlueContainer,
    secondary = LiveCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = LiveCrimsonContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = SignalEmerald,
    onTertiary = MidnightCanvas,
    background = MidnightCanvas,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = MidnightCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardElevated,
    surfaceContainerHighest = Color(0xFF25324E),
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1D273B),
    error = LiveCrimson,
    onError = TextPrimary,
)

private fun Color(hex: Long) = androidx.compose.ui.graphics.Color(hex)

val TicoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TicoTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TicoDarkColorScheme,
        typography = TicoTypography,
        shapes = TicoShapes,
        content = content,
    )
}
