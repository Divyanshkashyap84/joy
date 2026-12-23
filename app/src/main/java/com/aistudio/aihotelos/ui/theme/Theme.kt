package com.aistudio.aihotelos.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp

val LocalIsDarkTheme = compositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = CreamOnPrimary,
    primaryContainer = SageSecondary,
    onPrimaryContainer = ForestForeground,
    secondary = GoldHighlight,
    onSecondary = CreamOnPrimary,
    secondaryContainer = ChampagneAccent,
    onSecondaryContainer = ForestForeground,
    tertiary = FocusRing,
    onTertiary = CreamOnPrimary,
    background = IvoryBackground,
    onBackground = ForestForeground,
    surface = WarmWhiteCard,
    onSurface = ForestForeground,
    surfaceVariant = MistMuted,
    onSurfaceVariant = SlateMutedForeground,
    outline = SoftBorder,
    outlineVariant = SoftBorder,
    error = StatusCoralText,
    onError = CreamOnPrimary,
    errorContainer = StatusCoralBg,
    onErrorContainer = StatusCoralText
)

private val DarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSecondary,
    onPrimaryContainer = DarkForeground,
    secondary = ChampagneGold,
    onSecondary = DeepSidebarForest,
    secondaryContainer = DarkSecondary,
    onSecondaryContainer = ChampagneAccent,
    tertiary = DarkRing,
    onTertiary = DarkOnPrimary,
    background = DarkBackground,
    onBackground = DarkForeground,
    surface = DarkCard,
    onSurface = DarkForeground,
    surfaceVariant = DarkSecondary,
    onSurfaceVariant = DarkMutedForeground,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DarkStatusCoralText,
    onError = DarkStatusCoralBg,
    errorContainer = DarkStatusCoralBg,
    onErrorContainer = DarkStatusCoralText
)

val HotelShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AiHotelOsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = HotelTypography,
            shapes = HotelShapes,
            content = content
        )
    }
}
