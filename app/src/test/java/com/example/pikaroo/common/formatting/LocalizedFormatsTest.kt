package com.example.pikaroo.common.formatting

import com.example.pikaroo.common.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocalizedFormatsTest {

    @Test
    fun `currency remains MXN and follows Spanish and English conventions`() {
        val amount = Money.fromDecimal("1234.50")

        val spanish = formatMxn(amount, Locale.forLanguageTag("es-MX"))
        val english = formatMxn(amount, Locale.forLanguageTag("en-US"))

        assertTrue(spanish.contains("$"))
        assertTrue(english.contains("MX$"))
        assertNotEquals(spanish, english)
    }

    @Test
    fun `date and time follow selected language and use explicit store zone when supplied`() {
        val instant = "2026-12-08T14:05:00Z"

        val spanish = formatLocalizedDateTime(instant, Locale.forLanguageTag("es-MX"), "America/Chihuahua")
        val english = formatLocalizedDateTime(instant, Locale.forLanguageTag("en-US"), "America/Chihuahua")
        val utc = formatLocalizedDateTime(instant, Locale.forLanguageTag("en-US"), "UTC")

        assertTrue(requireNotNull(spanish).startsWith("08/12/26"))
        assertTrue(requireNotNull(spanish).contains(":05"))
        assertTrue(requireNotNull(english).startsWith("12/8/26"))
        assertTrue(requireNotNull(english).contains(":05"))
        assertTrue(requireNotNull(english).endsWith("AM"))
        assertNotEquals(utc, english)
    }

    @Test
    fun `language-only preferences resolve to stable MX and US regional conventions`() {
        assertEquals(Locale.forLanguageTag("es-MX"), pickarooLocale("es"))
        assertEquals(Locale.forLanguageTag("en-US"), pickarooLocale("en"))
        assertEquals(Locale.forLanguageTag("es-ES"), pickarooLocale("es-ES"))
        assertEquals(Locale.forLanguageTag("en-GB"), pickarooLocale("en-GB"))
    }
}
