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
    primary = GangaNavy,
    onPrimary = PorcelainSurface,
    primaryContainer = GangaNavyLight,
    onPrimaryContainer = PorcelainSurface,
    secondary = GangaTurquoise,
    onSecondary = PorcelainSurface,
    secondaryContainer = GangaTurquoiseContainer,
    onSecondaryContainer = GangaNavy,
    tertiary = KashiGoldDeep,
    onTertiary = PorcelainSurface,
    tertiaryContainer = KashiGoldContainer,
    onTertiaryContainer = GangaNavy,
    background = IvoryBackground,
    onBackground = SlateInk,
    surface = PorcelainSurface,
    onSurface = SlateInk,
    surfaceVariant = SoftSandSurface,
    onSurfaceVariant = MutedRiverGray,
    outline = DividerSand,
    error = CrimsonAlert,
    onError = PorcelainSurface,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert
)

private val DarkColorScheme = darkColorScheme(
    primary = GangaTurquoise,
    onPrimary = GangaNavy,
    primaryContainer = GangaNavyLight,
    onPrimaryContainer = DarkInk,
    secondary = KashiGold,
    onSecondary = GangaNavy,
    secondaryContainer = DarkRiverCard,
    onSecondaryContainer = KashiGoldContainer,
    tertiary = KashiGold,
    onTertiary = GangaNavy,
    background = DarkRiverBackground,
    onBackground = DarkInk,
    surface = DarkRiverSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkRiverCard,
    onSurfaceVariant = Color(0xFFA7B7CB),
    outline = Color(0xFF284366),
    error = Color(0xFFF87171),
    onError = GangaNavy
)

val GangaSailShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GangaSailTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GangaSailTypography,
        shapes = GangaSailShapes,
        content = content
    )
}
