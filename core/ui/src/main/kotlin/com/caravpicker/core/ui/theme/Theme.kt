package com.caravpicker.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AmpRackColors = darkColorScheme(
    primary = Amber,
    onPrimary = OnAmber,
    primaryContainer = AmberDim,
    onPrimaryContainer = Amber,
    secondary = TextMuted,
    onSecondary = Background,
    secondaryContainer = AmberDim,
    onSecondaryContainer = Amber,
    tertiary = Green,
    onTertiary = Background,
    tertiaryContainer = GreenDim,
    onTertiaryContainer = Green,
    errorContainer = RedDim,
    onErrorContainer = Red,
    background = Background,
    onBackground = TextPrimary,
    surface = Background,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = Background,
    surfaceContainerLow = Surface,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHigh,
    outline = Outline,
    outlineVariant = Outline,
    error = Red,
    onError = Background,
)

private val AmpRackShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

@Composable
fun CarAVTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmpRackColors,
        typography = AmpRackTypography,
        shapes = AmpRackShapes,
        content = content,
    )
}
