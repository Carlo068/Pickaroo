package com.example.pikaroo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PikarooOrange,
    onPrimary = PikarooOnPrimary,
    secondary = PikarooLightOrange,
    onSecondary = PikarooOnPrimary,
    tertiary = PikarooOrange,
    background = PikarooDarkBackground,
    onBackground = PikarooDarkText,
    surface = PikarooDarkSurface,
    onSurface = PikarooDarkText,
    surfaceVariant = PikarooDarkSurface,
    onSurfaceVariant = PikarooDarkTextGray,
    outline = PikarooBorder
)

private val LightColorScheme = lightColorScheme(
    primary = PikarooOrange,
    onPrimary = PikarooOnPrimary,
    secondary = PikarooLightOrange,
    onSecondary = PikarooOnPrimary,
    tertiary = PikarooTextGray,
    background = PikarooBackground,
    onBackground = PikarooOnPrimary,
    surface = PikarooSurface,
    onSurface = PikarooOnPrimary,
    surfaceVariant = PikarooGray,
    onSurfaceVariant = PikarooTextGray,
    outline = PikarooBorder
)

@Composable
fun PikarooTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
