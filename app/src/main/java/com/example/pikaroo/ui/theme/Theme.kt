package com.example.pikaroo.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Pill shape for buttons, chips and icon buttons. Cards never use it. */
val PillShape = CircleShape

/** 8dp inputs, 16dp for every card and the large CTA. */
val PikarooShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

private val DarkColorScheme = darkColorScheme(
    primary = Canvas,
    onPrimary = Ink,
    primaryContainer = BlackElevated,
    onPrimaryContainer = Canvas,
    secondary = BlackElevated,
    onSecondary = Canvas,
    secondaryContainer = BlackElevated,
    onSecondaryContainer = Canvas,
    tertiary = PikarooOrange,
    background = PikarooDarkBackground,
    onBackground = PikarooDarkText,
    surface = PikarooDarkBackground,
    onSurface = PikarooDarkText,
    surfaceVariant = PikarooDarkSurface,
    onSurfaceVariant = PikarooDarkTextGray,
    surfaceContainer = PikarooDarkSurface,
    surfaceContainerHigh = BlackElevated,
    outline = BlackElevated,
    outlineVariant = BlackElevated,
    error = Negative,
    onError = Canvas
)

private val LightColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Canvas,
    primaryContainer = Ink,
    onPrimaryContainer = Canvas,
    secondary = CanvasSoft,
    onSecondary = Ink,
    secondaryContainer = CanvasSoft,
    onSecondaryContainer = Ink,
    tertiary = PikarooOrange,
    onTertiary = Canvas,
    background = Canvas,
    onBackground = Ink,
    surface = Canvas,
    onSurface = Ink,
    surfaceVariant = CanvasSoft,
    onSurfaceVariant = Body,
    surfaceTint = Canvas,
    surfaceContainerLowest = Canvas,
    surfaceContainerLow = CanvasSofter,
    surfaceContainer = CanvasSoft,
    surfaceContainerHigh = CanvasSoft,
    surfaceContainerHighest = Pressed,
    outline = Pressed,
    outlineVariant = CanvasSoft,
    error = Negative,
    onError = Canvas,
    scrim = Ink
)

/** Primary pill colours with the spec's disabled style (soft fill, readable Body text). */
@Composable
fun pikarooButtonColors() = ButtonDefaults.buttonColors(
    disabledContainerColor = CanvasSoft,
    disabledContentColor = Body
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
        shapes = PikarooShapes,
        content = content
    )
}
