package com.example.pikaroo.ui.products.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import com.example.pikaroo.common.money.Money

@Composable
internal fun formatMxn(amount: Money): String {
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val locale = remember(language) {
        if (language == "es") Locale.forLanguageTag("es-MX") else Locale.US
    }
    return remember(amount, locale) {
        NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance("MXN")
        }.format(amount.toMajorUnits())
    }
}
