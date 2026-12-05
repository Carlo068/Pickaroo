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

private val BricolageStaticFamily = FontFamily(
    Font(R.font.bricolage_grotesque_regular, FontWeight.W400),
    Font(R.font.bricolage_grotesque_bold, FontWeight.W700)
)

@OptIn(ExperimentalTextApi::class)
private fun onestVariable(weight: FontWeight) = Font(
    resId = R.font.onest_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

@OptIn(ExperimentalTextApi::class)
private fun bricolageVariable(weight: FontWeight) = Font(
    resId = R.font.bricolage_grotesque_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.width(100f),
        FontVariation.opticalSizing(14.sp)
    )
)

@OptIn(ExperimentalTextApi::class)
private val OnestFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        onestVariable(FontWeight.W400),
        onestVariable(FontWeight.W500),
        onestVariable(FontWeight.W600),
        onestVariable(FontWeight.W700),
        onestVariable(FontWeight.W800)
    )
} else {
    OnestStaticFamily
}

@OptIn(ExperimentalTextApi::class)
private val BricolageFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        bricolageVariable(FontWeight.W400),
        bricolageVariable(FontWeight.W500),
        bricolageVariable(FontWeight.W600),
        bricolageVariable(FontWeight.W700),
        bricolageVariable(FontWeight.W800)
    )
} else {
    BricolageStaticFamily
}

private val BaseTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = OnestFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
)

// Keep display and headings expressive while commerce details and controls stay easy to scan.
val Typography = BaseTypography.copy(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.ExtraBold),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.Bold),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.Bold),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.SemiBold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.SemiBold),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = BricolageFamily, fontWeight = FontWeight.Medium),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = OnestFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = OnestFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = OnestFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = OnestFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = OnestFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = OnestFamily)
)
