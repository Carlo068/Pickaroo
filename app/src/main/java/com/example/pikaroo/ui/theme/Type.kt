package com.example.pikaroo.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.sp
import com.example.pikaroo.R

private val OnestStaticFamily = FontFamily(
    Font(R.font.onest_regular, FontWeight.W400),
    Font(R.font.onest_bold, FontWeight.W700)
)

@OptIn(ExperimentalTextApi::class)
private fun onestVariable(weight: FontWeight) = Font(
    resId = R.font.onest_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

@OptIn(ExperimentalTextApi::class)
private val OnestFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        onestVariable(FontWeight.W400),
        onestVariable(FontWeight.W500),
        onestVariable(FontWeight.W700)
    )
} else {
    OnestStaticFamily
}

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = OnestFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp
)

// Uber-style scale: bold sentence-case display, 400/500 text, no letter-spacing.
val Typography = Typography(
    displayLarge = style(52, 64, FontWeight.Bold),
    displayMedium = style(36, 44, FontWeight.Bold),
    displaySmall = style(32, 40, FontWeight.Bold),
    headlineLarge = style(32, 40, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(24, 32, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(18, 24, FontWeight.Medium),
    titleSmall = style(16, 20, FontWeight.Medium),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 20, FontWeight.Normal),
    labelLarge = style(16, 20, FontWeight.Medium),
    labelMedium = style(14, 16, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium)
)
