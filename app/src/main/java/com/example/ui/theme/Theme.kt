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

private val SalonLightColorScheme = lightColorScheme(
    primary = AtelierPlum,
    onPrimary = Color.White,
    primaryContainer = AtelierPlumSoft,
    onPrimaryContainer = AtelierPlumDark,
    secondary = ChampagneGold,
    onSecondary = Color.White,
    secondaryContainer = ChampagneSoft,
    onSecondaryContainer = Color(0xFF4B3715),
    tertiary = RoseQuartz,
    onTertiary = Color.White,
    tertiaryContainer = RoseSoft,
    onTertiaryContainer = Color(0xFF5D1D34),
    background = PearlBackground,
    onBackground = AtelierInk,
    surface = PearlSurface,
    onSurface = AtelierInk,
    surfaceVariant = PearlSurfaceVariant,
    onSurfaceVariant = MutedSlate,
    outline = PearlOutline,
    outlineVariant = PearlOutlineVariant,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF690005),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFAFE),
    surfaceContainer = Color(0xFFF4F1FA),
    surfaceContainerHigh = Color(0xFFECE8F6),
    surfaceContainerHighest = Color(0xFFE4DFF2)
)

private val SalonDarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightPrimaryContainer,
    onPrimaryContainer = AtelierPlumSoft,
    secondary = NightSecondary,
    onSecondary = Color(0xFF3E2D0D),
    secondaryContainer = Color(0xFF53401F),
    onSecondaryContainer = ChampagneSoft,
    tertiary = Color(0xFFF3B2C5),
    onTertiary = Color(0xFF51182C),
    background = NightBackground,
    onBackground = NightText,
    surface = NightSurface,
    onSurface = NightText,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF2E2942),
    surfaceContainerLowest = Color(0xFF0E0C17),
    surfaceContainerLow = Color(0xFF171423),
    surfaceContainer = Color(0xFF1E1A2D),
    surfaceContainerHigh = Color(0xFF27223A),
    surfaceContainerHighest = Color(0xFF322C49)
)

val SalonShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AIHairSalonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SalonDarkColorScheme else SalonLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SalonTypography,
        shapes = SalonShapes,
        content = content
    )
}
