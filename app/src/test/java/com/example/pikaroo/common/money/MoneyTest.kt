package com.example.pikaroo.common.money

import org.junit.Assert.assertEquals
import org.junit.Test
import com.google.gson.GsonBuilder

class MoneyTest {
    @Test fun decimalFractionsAddWithoutFloatingPointDrift() {
        val total = Money.fromDecimal("0.10") + Money.fromDecimal("0.20")
        assertEquals(Money.fromCents(30), total)
    }

    @Test fun repeatedLineTotalsRemainExact() {
        val unitPrice = Money.fromDecimal("0.10")
        val total = (1..1000).fold(Money.ZERO) { sum, _ -> sum + unitPrice * 3 }
        assertEquals(Money.fromCents(30_000), total)
    }

    @Test fun roundsInputToTheCurrencyMinorUnitOnce() {
        assertEquals(Money.fromCents(101), Money.fromDecimal("1.005"))
    }

    @Test fun jsonAdapterConvertsMajorUnitsToCentsAndBack() {
        val gson = GsonBuilder().registerTypeAdapter(Money::class.java, MoneyTypeAdapter()).create()
        val decoded = gson.fromJson("0.10", Money::class.java)

        assertEquals(Money.fromCents(10), decoded)
        assertEquals("0.10", gson.toJson(decoded))
    }
}
