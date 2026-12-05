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

private val DaycraftLightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaSoft,
    onPrimaryContainer = TerracottaOnSoft,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageSoft,
    onSecondaryContainer = SageOnSoft,
    tertiary = OchreTertiary,
    onTertiary = Color.White,
    tertiaryContainer = OchreSoft,
    onTertiaryContainer = OchreOnSoft,
    background = PaperBackground,
    onBackground = EspressoInk,
    surface = LinenSurface,
    onSurface = EspressoInk,
    surfaceVariant = WarmSandVariant,
    onSurfaceVariant = WarmSlate,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LinenSurface,
    surfaceContainer = Color(0xFFF6EFE5),
    surfaceContainerHigh = WarmSandVariant,
    surfaceContainerHighest = Color(0xFFEBE1D2),
    outline = WarmSlate,
    outlineVariant = WarmBorder,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF5F1410)
)

private val DaycraftDarkColorScheme = darkColorScheme(
    primary = TerracottaDarkPrimary,
    onPrimary = TerracottaDarkOnPrimary,
    primaryContainer = TerracottaDarkContainer,
    onPrimaryContainer = TerracottaDarkOnContainer,
    secondary = SageDarkSecondary,
    onSecondary = SageDarkOnSecondary,
    secondaryContainer = SageDarkContainer,
    onSecondaryContainer = SageDarkOnContainer,
    tertiary = OchreDarkTertiary,
    onTertiary = OchreDarkOnTertiary,
    tertiaryContainer = OchreDarkContainer,
    onTertiaryContainer = OchreDarkOnContainer,
    background = DarkPaperBackground,
    onBackground = DarkInk,
    surface = DarkLinenSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = Color(0xFF110F0D),
    surfaceContainerLow = DarkLinenSurface,
    surfaceContainer = Color(0xFF23201C),
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF322D28),
    outline = DarkMutedInk,
    outlineVariant = DarkBorder,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val DaycraftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun DaycraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DaycraftDarkColorScheme else DaycraftLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DaycraftTypography,
        shapes = DaycraftShapes,
        content = content
    )
}
