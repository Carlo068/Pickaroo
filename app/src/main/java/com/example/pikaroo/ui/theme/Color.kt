package com.example.pikaroo.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Orange and white on neutral greys. Screens read colours from MaterialTheme.colorScheme.

/** Brand orange: primary buttons, selected controls and icons. Too light for small text on white. */
val PikarooOrange = Color(0xFFF15A24)

/** Petrol, the complement of the orange: dark bands only, never buttons. */
val DarkBand = Color(0xFF0F4457)

internal val TextDark = Color(0xFF1A1A1A)
internal val TextSecondary = Color(0xFF4F5F66)
internal val Canvas = Color(0xFFFFFFFF)
internal val CanvasSoft = Color(0xFFEFEFEF)
internal val CanvasSofter = Color(0xFFF3F3F3)
internal val Divider = Color(0xFFE2E2E2)
internal val ControlBorder = Color(0xFF757575)
internal val Negative = Color(0xFFE11900)

internal val NightCanvas = Color(0xFF101010)
internal val NightSurface = Color(0xFF1B1B1B)
internal val NightSoft = Color(0xFF2A2A2A)
internal val NightText = Color(0xFFF5F5F5)
internal val NightTextSecondary = Color(0xFFC4C4C4)
internal val NightDivider = Color(0xFF333333)
internal val NightControlBorder = Color(0xFF8A8A8A)
internal val NightNegative = Color(0xFFFF8A7A)

private val ColorScheme.isDark get() = background.luminance() < 0.5f

/** Small links and prices: the orange darkened (or lightened, at night) until it reads as text. */
val ColorScheme.link: Color get() = if (isDark) Color(0xFFFFA27A) else Color(0xFF8A3F00)

/** Discounts and confirmations, dark enough for small text and as a fill behind [onPositive]. */
val ColorScheme.positive: Color get() = if (isDark) Color(0xFF5FD39A) else Color(0xFF047A41)

val ColorScheme.onPositive: Color get() = if (isDark) TextDark else Canvas
