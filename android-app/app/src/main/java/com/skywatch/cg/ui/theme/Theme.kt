package com.skywatch.cg.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SkyWatchColors.ArrivalAccent,
    onPrimary = SkyWatchColors.ArrivalAccentContainer,
    primaryContainer = SkyWatchColors.SurfaceContainer,
    onPrimaryContainer = SkyWatchColors.OnBackground,
    secondary = SkyWatchColors.DepartureAccent,
    onSecondary = SkyWatchColors.DepartureAccentContainer,
    // Alertas e avisos do radar usam o container terciário: âmbar escuro com texto claro.
    tertiary = SkyWatchColors.DepartureAccent,
    onTertiary = SkyWatchColors.DepartureAccentContainer,
    tertiaryContainer = SkyWatchColors.DepartureAccentContainer,
    onTertiaryContainer = SkyWatchColors.OnDepartureAccentContainer,
    background = SkyWatchColors.Background,
    onBackground = SkyWatchColors.OnBackground,
    surface = SkyWatchColors.Surface,
    onSurface = SkyWatchColors.OnSurface,
    surfaceVariant = SkyWatchColors.SurfaceContainer,
    onSurfaceVariant = SkyWatchColors.OnSurfaceVariant,
    // Sem mistura de cor por elevação: cartões e barra de baixo mantêm o tom exato do tema.
    surfaceTint = SkyWatchColors.Surface,
    outline = SkyWatchColors.Border,
    error = SkyWatchColors.Error,
    onError = SkyWatchColors.OnBackground,
    errorContainer = SkyWatchColors.ErrorContainer,
    onErrorContainer = SkyWatchColors.OnBackground
)

private val SkyWatchShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun SkyWatchTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = SkyWatchTypography,
        shapes = SkyWatchShapes,
        content = content
    )
}
