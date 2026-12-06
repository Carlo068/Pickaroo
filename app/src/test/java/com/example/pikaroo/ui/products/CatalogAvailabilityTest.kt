package com.example.pikaroo.ui.products

import com.example.pikaroo.ui.products.model.isAvailableForPurchase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogAvailabilityTest {
    @Test
    fun `only positive known inventory is purchasable`() {
        assertTrue(isAvailableForPurchase(1))
        assertTrue(isAvailableForPurchase(12))
        assertFalse(isAvailableForPurchase(0))
        assertFalse(isAvailableForPurchase(-1))
        assertFalse(isAvailableForPurchase(null))
    }
}
