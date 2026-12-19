package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = FrostPrimaryDark,
    onPrimary = FrostOnPrimaryDark,
    primaryContainer = FrostPrimaryContainerDark,
    onPrimaryContainer = FrostOnPrimaryContainerDark,
    secondary = FrostSecondaryDark,
    onSecondary = FrostOnSecondaryDark,
    secondaryContainer = FrostSecondaryContainerDark,
    onSecondaryContainer = FrostOnSecondaryContainerDark,
    tertiary = FrostTertiaryDark,
    onTertiary = FrostOnTertiaryDark,
    tertiaryContainer = FrostTertiaryContainerDark,
    onTertiaryContainer = FrostOnTertiaryContainerDark,
    background = MidnightBackground,
    onBackground = FrostOnBackgroundDark,
    surface = MidnightSurface,
    onSurface = FrostOnSurfaceDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = FrostOnSurfaceVariantDark,
    surfaceContainerHigh = MidnightSurfaceContainerHigh,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = FrostErrorDark,
    errorContainer = FrostErrorContainerDark,
    onErrorContainer = FrostOnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = FrostPrimaryLight,
    onPrimary = FrostOnPrimaryLight,
    primaryContainer = FrostPrimaryContainerLight,
    onPrimaryContainer = FrostOnPrimaryContainerLight,
    secondary = FrostSecondaryLight,
    onSecondary = FrostOnSecondaryLight,
    secondaryContainer = FrostSecondaryContainerLight,
    onSecondaryContainer = FrostOnSecondaryContainerLight,
    tertiary = FrostTertiaryLight,
    onTertiary = FrostOnTertiaryLight,
    tertiaryContainer = FrostTertiaryContainerLight,
    onTertiaryContainer = FrostOnTertiaryContainerLight,
    background = DaylightBackground,
    onBackground = FrostOnBackgroundLight,
    surface = DaylightSurface,
    onSurface = FrostOnSurfaceLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = FrostOnSurfaceVariantLight,
    surfaceContainerHigh = DaylightSurfaceContainerHigh,
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineVariant,
    error = FrostErrorLight,
    errorContainer = FrostErrorContainerLight,
    onErrorContainer = FrostOnErrorContainerLight
)

val GlassShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TranslucentNotifyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = GlassShapes,
        content = content
    )
}
