package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Color_OnError = androidx.compose.ui.graphics.Color(0xFF2B0006)

private val KolkataDarkColorScheme = darkColorScheme(
    primary = CabAmber,
    onPrimary = OnCabAmber,
    primaryContainer = CabAmberContainer,
    onPrimaryContainer = OnCabAmberContainer,
    secondary = HooghlyTeal,
    onSecondary = OnHooghlyTeal,
    secondaryContainer = HooghlyTealContainer,
    onSecondaryContainer = OnHooghlyTealContainer,
    tertiary = TramCoral,
    onTertiary = OnTramCoral,
    tertiaryContainer = TramCoralContainer,
    onTertiaryContainer = OnTramCoralContainer,
    background = ObsidianNight,
    onBackground = CloudWhite,
    surface = TwilightSurface,
    onSurface = CloudWhite,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = MistGray,
    surfaceContainerLowest = ObsidianNight,
    surfaceContainerLow = TwilightSurface,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = HighestSlate,
    surfaceContainerHighest = GlassBorder,
    outline = OutlineSubtle,
    outlineVariant = GlassBorder,
    error = ErrorRed,
    onError = Color_OnError,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

private val KolkataLightColorScheme = lightColorScheme(
    primary = CabAmberDark,
    onPrimary = LightSurface,
    primaryContainer = OnCabAmberContainer,
    onPrimaryContainer = OnCabAmber,
    secondary = HooghlyTeal,
    onSecondary = LightSurface,
    secondaryContainer = OnHooghlyTealContainer,
    onSecondaryContainer = OnHooghlyTeal,
    tertiary = TramCoral,
    onTertiary = LightSurface,
    background = LightBg,
    onBackground = LightOnBg,
    surface = LightSurface,
    onSurface = LightOnBg,
    surfaceVariant = LightSurfaceVar,
    onSurfaceVariant = LightOnSurfaceVar,
    outline = SlateMuted,
)

val KolkataShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KolkataRideTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KolkataDarkColorScheme else KolkataLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = KolkataShapes,
        content = content
    )
}
