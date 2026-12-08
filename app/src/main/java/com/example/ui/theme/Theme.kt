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
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = BrassTertiary,
    onTertiary = Color.White,
    tertiaryContainer = BrassContainer,
    onTertiaryContainer = OnBrassContainer,
    background = IvoryBackground,
    onBackground = EspressoInk,
    surface = IvorySurface,
    onSurface = EspressoInk,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = WarmOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = EmberPrimary,
    onPrimary = Color(0xFF2D1004),
    primaryContainer = EmberContainer,
    onPrimaryContainer = OnEmberContainer,
    secondary = DarkSageSecondary,
    onSecondary = Color(0xFF0A241A),
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = OnDarkSageContainer,
    tertiary = DarkBrassTertiary,
    onTertiary = Color(0xFF2A1B04),
    tertiaryContainer = DarkBrassContainer,
    onTertiaryContainer = OnDarkBrassContainer,
    background = NightBackground,
    onBackground = ParchmentInk,
    surface = NightSurface,
    onSurface = ParchmentInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = ParchmentMuted,
    outline = NightOutline
)

val CronoLivroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CronoLivroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CronoLivroTypography,
        shapes = CronoLivroShapes,
        content = content
    )
}
