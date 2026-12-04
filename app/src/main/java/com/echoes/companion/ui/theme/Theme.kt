package com.echoes.companion.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EchoesDarkColorScheme = darkColorScheme(
    primary = Emerald,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = Emerald,
    secondary = Emerald,
    onSecondary = OnEmerald,
    background = Obsidian,
    onBackground = TextPrimary,
    surface = Obsidian,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCardSurface,
    surfaceContainer = ElevatedCardSurface,
    surfaceContainerHigh = ElevatedCardVariant,
    onSurfaceVariant = TextSecondary,
    error = Crimson,
    onError = OnCrimson,
    errorContainer = CrimsonContainer,
    onErrorContainer = Crimson,
    outline = SubtleOutline
)

private val EchoesExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun EchoesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EchoesDarkColorScheme,
        shapes = EchoesExpressiveShapes,
        content = content
    )
}
