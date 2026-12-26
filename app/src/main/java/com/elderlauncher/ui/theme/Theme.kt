package com.elderlauncher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ElderForestColorScheme = darkColorScheme(
    primary = NeonEmerald,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = NeonEmerald,
    secondary = AmberGold,
    onSecondary = GoldShadow,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberGold,
    tertiary = VineBright,
    onTertiary = ForestBgDeep,
    background = ForestBgDeep,
    onBackground = TextPrimary,
    surface = ForestSurface,
    onSurface = TextPrimary,
    surfaceVariant = ForestCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ForestBgDeep,
    surfaceContainerLow = ForestSurface,
    surfaceContainer = ForestCard,
    surfaceContainerHigh = ForestCardHigh,
    surfaceContainerHighest = ForestCardHighest,
    outline = ForestBorder,
    outlineVariant = ForestOutlineVariant,
    error = ErrorCoral,
    onError = ForestBgDeep,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorCoral
)

private val ElderShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun ElderLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ElderForestColorScheme,
        typography = ElderTypography,
        shapes = ElderShapes,
        content = content
    )
}
