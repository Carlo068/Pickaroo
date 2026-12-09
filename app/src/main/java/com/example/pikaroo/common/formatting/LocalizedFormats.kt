package com.example.pikaroo.common.formatting

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.example.pikaroo.common.money.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

/** Maps the app's language-only setting to stable regional conventions for MXN and dates. */
fun pickarooLocale(languageTag: String?, fallback: Locale = Locale.getDefault()): Locale = when (
    languageTag?.substringBefore('-')?.lowercase(Locale.ROOT)
) {
    "es" -> languageTag?.takeIf { '-' in it }?.let(Locale::forLanguageTag)
        ?: Locale.forLanguageTag("es-MX")
    "en" -> languageTag?.takeIf { '-' in it }?.let(Locale::forLanguageTag)
        ?: Locale.forLanguageTag("en-US")
    else -> languageTag?.takeIf(String::isNotBlank)?.let(Locale::forLanguageTag) ?: fallback
}

/** Formats exact minor-unit money using the selected language while always retaining MXN. */
fun formatMxn(amount: Money, locale: Locale): String = NumberFormat.getCurrencyInstance(locale).apply {
    currency = Currency.getInstance("MXN")
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}.format(BigDecimal(amount.toDecimalString()))

/** Formats an ISO-8601 instant in the chosen language and the requested or device time zone. */
fun formatLocalizedDateTime(value: String?, locale: Locale, timeZoneId: String? = null): String? {
    if (value.isNullOrBlank()) return null
    return runCatching {
        val instant = Instant.parse(value)
        val zone = timeZoneId?.let(ZoneId::of) ?: ZoneId.systemDefault()
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
            .withLocale(locale)
            .format(instant.atZone(zone))
    }.getOrNull()
}

@Composable
private fun currentPickarooLocale(): Locale {
    val languageTag = LocalConfiguration.current.locales[0]?.toLanguageTag()
    return remember(languageTag) { pickarooLocale(languageTag) }
}

@Composable
fun localizedMxn(amount: Money): String {
    val locale = currentPickarooLocale()
    return remember(amount, locale) { formatMxn(amount, locale) }
}

@Composable
fun localizedMxn(amount: Double): String = localizedMxn(Money.fromMajorUnits(amount))

@Composable
fun localizedDateTime(value: String?, timeZoneId: String? = null): String? {
    val locale = currentPickarooLocale()
    return remember(value, locale, timeZoneId) { formatLocalizedDateTime(value, locale, timeZoneId) }
}
