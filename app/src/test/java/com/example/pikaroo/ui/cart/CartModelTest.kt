package com.example.pikaroo.ui.cart

import com.example.pikaroo.ui.cart.model.CartItem
import com.example.pikaroo.ui.cart.model.CartUiState
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.common.formatting.formatMxn
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CartModelTest {

    private val apple = CartItem("1", "Manzana", 2.50, "url", quantity = 2)
    private val bread = CartItem("2", "Pan", 3.00, "url", quantity = 1)

    @Test
    fun `empty cart has zero totals and no delivery fee`() {
        val state = CartUiState()

        assertTrue(state.isEmpty)
        assertEquals(0, state.itemCount)
        assertEquals(Money.ZERO, state.subtotal)
        assertEquals(Money.ZERO, state.deliveryFee)
        assertEquals(Money.ZERO, state.total)
    }

    @Test
    fun `totals are derived from items`() {
        val state = CartUiState(listOf(apple, bread))

        assertFalse(state.isEmpty)
        assertEquals(3, state.itemCount)
        assertEquals(Money.fromMajorUnits(8.00), state.subtotal)
        assertEquals(CartUiState.DELIVERY_FEE, state.deliveryFee)
        assertEquals(Money.fromMajorUnits(10.99), state.total)
    }

    @Test
    fun `line total multiplies price by quantity`() {
        assertEquals(Money.fromMajorUnits(5.00), apple.lineTotal)
    }

    @Test
    fun `discounted cart totals use exact cents and expose total savings`() {
        val product = Product(
            id = "sale",
            name = "Carne",
            description = "",
            price = 8.49,
            imageUrl = "",
            category = "Carnes",
            activeDiscountPercent = 15.0,
            originalPrice = 9.99,
            stock = 3,
        )
        val item = CartItem.from(product, quantity = 3)
        val state = CartUiState(listOf(item))

        assertEquals(Money.fromCents(2_547), item.lineTotal)
        assertEquals(Money.fromCents(450), item.lineDiscount)
        assertEquals(Money.fromCents(2_997), state.subtotal)
        assertEquals(Money.fromCents(450), state.discountTotal)
        assertEquals(Money.fromCents(2_547), state.payableSubtotal)
        assertEquals(Money.fromCents(2_846), state.total)
    }

    @Test
    fun `server quote discount and line totals remain authoritative`() {
        val item = CartItem(
            productId = "sale",
            name = "Carne",
            price = Money.fromCents(849),
            imageUrl = "",
            quantity = 3,
            originalPrice = Money.fromCents(999),
            discountPercent = 15.0,
            quotedLineDiscount = Money.fromCents(450),
            quotedLineTotal = Money.fromCents(2_547),
        )
        val state = CartUiState(
            items = listOf(item),
            quoteSubtotal = Money.fromCents(2_997),
            quoteDiscountTotal = Money.fromCents(450),
            quoteTotal = Money.fromCents(2_846),
            isServerBacked = true,
        )

        assertEquals(Money.fromCents(2_547), item.lineTotal)
        assertEquals(Money.fromCents(450), state.discountTotal)
        assertEquals(Money.fromCents(2_846), state.total)
    }

    @Test
    fun `cart subtotal adds decimal prices and many lines exactly`() {
        val smallLines = CartUiState(listOf(
            CartItem("a", "A", 0.10, "", 1),
            CartItem("b", "B", 0.20, "", 1)
        ))
        assertEquals(Money.fromCents(30), smallLines.subtotal)

        val repeatedLines = List(1_000) { CartItem("p$it", "Item", 0.10, "", 3) }
        assertEquals(Money.fromCents(30_000), CartUiState(repeatedLines).subtotal)
    }

    @Test
    fun `cart item is built from a product with quantity one`() {
        val product = Product("p9", "Leche", "Entera", 1.99, "img", "Lácteos")

        val item = CartItem.from(product)

        assertEquals(CartItem("p9", "Leche", 1.99, "img", 1), item)
    }

    @Test
    fun `prices are formatted with two decimals`() {
        val locale = Locale.forLanguageTag("es-MX")
        assertEquals("$2.50", formatMxn(Money.fromMajorUnits(2.5), locale))
        assertEquals("$10.99", formatMxn(Money.fromMajorUnits(10.989), locale))
        assertEquals("$0.00", formatMxn(Money.ZERO, locale))
    }
}
