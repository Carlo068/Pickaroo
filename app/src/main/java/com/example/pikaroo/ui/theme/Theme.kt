package com.example.pikaroo.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
    primary = PikarooOrange,
    onPrimary = TextDark,
    primaryContainer = PikarooOrange,
    onPrimaryContainer = TextDark,
    secondary = NightSoft,
    onSecondary = NightText,
    secondaryContainer = NightSoft,
    onSecondaryContainer = NightText,
    tertiary = PikarooOrange,
    onTertiary = TextDark,
    background = NightCanvas,
    onBackground = NightText,
    surface = NightCanvas,
    onSurface = NightText,
    surfaceVariant = NightSoft,
    onSurfaceVariant = NightTextSecondary,
    surfaceTint = NightSurface,
    surfaceContainerLowest = NightCanvas,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurface,
    surfaceContainerHighest = NightSoft,
    outline = NightControlBorder,
    outlineVariant = NightDivider,
    error = NightNegative,
    onError = TextDark,
    scrim = Color.Black
)

private val LightColorScheme = lightColorScheme(
    primary = PikarooOrange,
    onPrimary = TextDark,
    primaryContainer = PikarooOrange,
    onPrimaryContainer = TextDark,
    secondary = CanvasSoft,
    onSecondary = TextDark,
    secondaryContainer = CanvasSoft,
    onSecondaryContainer = TextDark,
    tertiary = PikarooOrange,
    onTertiary = TextDark,
    background = Canvas,
    onBackground = TextDark,
    surface = Canvas,
    onSurface = TextDark,
    surfaceVariant = CanvasSoft,
    onSurfaceVariant = TextSecondary,
    surfaceTint = Canvas,
    surfaceContainerLowest = Canvas,
    surfaceContainerLow = Canvas,
    surfaceContainer = CanvasSofter,
    surfaceContainerHigh = Canvas,
    surfaceContainerHighest = CanvasSoft,
    outline = ControlBorder,
    outlineVariant = Divider,
    error = Negative,
    onError = Canvas,
    scrim = Color.Black
)

/** Primary pill colours with a readable disabled style. */
@Composable
fun pikarooButtonColors() = ButtonDefaults.buttonColors(
    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Text and outlined buttons write with the text colour: the orange is too light for small text. */
@Composable
fun pikarooOutlinedButtonColors() = ButtonDefaults.outlinedButtonColors(
    contentColor = MaterialTheme.colorScheme.onSurface,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun pikarooTextButtonColors(content: Color = MaterialTheme.colorScheme.link) = ButtonDefaults.textButtonColors(
    contentColor = content,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Text fields: white with a visible border; orange marks focus, the text colour keeps label and cursor readable. */
@Composable
fun pikarooTextFieldColors() = OutlinedTextFieldDefaults.colors(
    cursorColor = MaterialTheme.colorScheme.onSurface,
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline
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
