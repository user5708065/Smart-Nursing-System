package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ClinicalTeal,
    onPrimary = Color.White,
    primaryContainer = MintSurface,
    onPrimaryContainer = DeepPineText,
    secondary = WarmCoral,
    onSecondary = Color.White,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralText,
    tertiary = EmeraldActive,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldText,
    background = IvoryBackground,
    onBackground = CharcoalText,
    surface = PureSurface,
    onSurface = CharcoalText,
    surfaceVariant = SoftMintVariant,
    onSurfaceVariant = MutedSlateText,
    outline = SlateOutline,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = ClinicalTealLight,
    onPrimary = DeepPineText,
    primaryContainer = ClinicalTealDark,
    onPrimaryContainer = MintSurface,
    secondary = WarmCoralLight,
    onSecondary = CoralText,
    secondaryContainer = Color(0xFF5D2315),
    onSecondaryContainer = CoralContainer,
    tertiary = Color(0xFF7BE0B2),
    onTertiary = EmeraldText,
    tertiaryContainer = Color(0xFF0E4A32),
    onTertiaryContainer = EmeraldContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF425451),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun RiaayatiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
