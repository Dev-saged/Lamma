package com.devsaged.lamma.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Premium card-table identity: deep felt green, brass gold, warm ivory.
val FeltDeep = Color(0xFF0B3D2E)
val FeltMid = Color(0xFF14573F)
val FeltLight = Color(0xFF1E7A58)
val BrassGold = Color(0xFFC9A227)
val BrassSoft = Color(0xFFE6C65C)
val IvoryWarm = Color(0xFFF7F2E7)
val InkNight = Color(0xFF101613)
val CardRed = Color(0xFFB23A48)
val SageWin = Color(0xFF7FB069)

private val DarkScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = InkNight,
    primaryContainer = FeltMid,
    onPrimaryContainer = IvoryWarm,
    secondary = FeltLight,
    onSecondary = IvoryWarm,
    background = InkNight,
    onBackground = IvoryWarm,
    surface = Color(0xFF182420),
    onSurface = IvoryWarm,
    surfaceVariant = Color(0xFF22332C),
    onSurfaceVariant = Color(0xFFCBD8CF),
    error = CardRed,
)

private val LightScheme = lightColorScheme(
    primary = FeltMid,
    onPrimary = IvoryWarm,
    primaryContainer = Color(0xFFD8EBE0),
    onPrimaryContainer = FeltDeep,
    secondary = BrassGold,
    onSecondary = InkNight,
    background = IvoryWarm,
    onBackground = InkNight,
    surface = Color(0xFFFFFDF7),
    onSurface = InkNight,
    surfaceVariant = Color(0xFFE9EFE6),
    onSurfaceVariant = Color(0xFF3D4A41),
    error = CardRed,
)

@Composable
fun LammaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content,
    )
}
