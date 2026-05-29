package com.example.traindesk.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkTrainDeskColorScheme = darkColorScheme(
    primary = LogoCyan,
    onPrimary = LogoInk,
    primaryContainer = Color(0xFF073E4B),
    onPrimaryContainer = LogoCyanSoft,
    secondary = LogoWhite,
    onSecondary = LogoInk,
    tertiary = LogoCyanSoft,
    error = LogoDanger,
    background = LogoDarkBackground,
    onBackground = LogoWhite,
    surface = LogoDarkSurface,
    onSurface = LogoWhite,
    surfaceVariant = LogoDarkSurfaceHigh,
    onSurfaceVariant = LogoMutedDark,
    outline = Color(0xFF2B3B4C),
    outlineVariant = Color(0xFF233142),
    errorContainer = Color(0xFF4B1C24),
    onErrorContainer = Color(0xFFFFD7DC),
    scrim = Color.Black
)

private val LightTrainDeskColorScheme = lightColorScheme(
    primary = LogoCyan,
    onPrimary = LogoInk,
    primaryContainer = Color(0xFFD8FBFF),
    onPrimaryContainer = Color(0xFF064A55),
    secondary = LogoInk,
    onSecondary = Color.White,
    tertiary = Color(0xFF008C9C),
    error = LogoDanger,
    background = LogoLightBackground,
    onBackground = LogoInk,
    surface = LogoLightSurface,
    onSurface = LogoInk,
    surfaceVariant = LogoLightSurfaceHigh,
    onSurfaceVariant = LogoMutedLight,
    outline = Color(0xFFC4D4DC),
    outlineVariant = Color(0xFFD7E4EA),
    errorContainer = Color(0xFFFFE0E4),
    onErrorContainer = Color(0xFF711925),
    scrim = Color.Black
)

@Composable
fun TraindeskandroidappTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkTrainDeskColorScheme else LightTrainDeskColorScheme,
        typography = Typography,
        content = content
    )
}
