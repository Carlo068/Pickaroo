package com.example.pikaroo.common.money

import com.google.gson.TypeAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import java.math.BigDecimal
import java.math.RoundingMode

/** Exact currency amount stored as minor units (centavos). */
class Money private constructor(val cents: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(Math.addExact(cents, other.cents))
    operator fun minus(other: Money) = Money(Math.subtractExact(cents, other.cents))
    operator fun times(quantity: Int): Money = Money(Math.multiplyExact(cents, quantity.toLong()))
    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)
    override fun equals(other: Any?): Boolean = other is Money && cents == other.cents
    override fun hashCode(): Int = cents.hashCode()
    override fun toString(): String = toDecimalString()

    fun toMajorUnits(): Double = BigDecimal.valueOf(cents, 2).toDouble()
    fun toDecimalString(): String = BigDecimal.valueOf(cents, 2).toPlainString()

    companion object {
        val ZERO = Money(0)
        fun fromCents(cents: Long): Money {
            require(cents >= 0) { "Money amount cannot be negative" }
            return Money(cents)
        }
        fun fromMajorUnits(amount: Number): Money = fromDecimal(amount.toString())
        fun fromDecimal(amount: String): Money {
            val decimal = amount.toBigDecimalOrNull() ?: throw IllegalArgumentException("Invalid money amount")
            require(decimal >= BigDecimal.ZERO) { "Money amount cannot be negative" }
            val cents = decimal.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
            return Money(cents)
        }
    }
}

/** GraphQL and legacy JSON expose decimal major units; convert at that boundary. */
class MoneyTypeAdapter : TypeAdapter<Money>() {
    override fun read(reader: JsonReader): Money {
        if (reader.peek() == JsonToken.NULL) {
            reader.nextNull()
            throw IllegalStateException("Money cannot be null")
        }
        return Money.fromDecimal(reader.nextString())
    }

    override fun write(writer: JsonWriter, value: Money?) {
        if (value == null) writer.nullValue() else writer.jsonValue(value.toDecimalString())
    }
}
