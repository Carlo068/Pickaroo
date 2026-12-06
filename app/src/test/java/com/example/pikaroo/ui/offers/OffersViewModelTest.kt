package com.example.pikaroo.ui.offers

import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.ui.offers.viewmodel.OffersViewModel
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.model.CatalogGroupDto
import com.example.pikaroo.ui.products.model.Product
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OffersViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val activeGroup = group("offer-collection", "ACTIVE_OFFERS", storeId = "store-a")
    private val discounted = product("discounted", "store-a", price = 8.49, original = 9.99, percent = 15.0)
    private val regular = product("regular", "store-a", price = 20.0)
    private val otherStoreOffer = product("other-store", "store-b", price = 4.0, original = 5.0, percent = 20.0)

    private class FakeRepository(
        private val fullProducts: List<Product> = emptyList(),
        private val collectionPages: Map<Int, List<Product>> = emptyMap(),
    ) : ProductsRepository {
        val requestedOffsets = mutableListOf<Int>()
        var fullCatalogRequests = 0

        override suspend fun getProducts(storeId: String?): List<Product> {
            fullCatalogRequests++
            return fullProducts
        }

        override suspend fun getCollectionProducts(
            collectionId: String,
            storeId: String,
            limit: Int,
            offset: Int,
        ): List<Product> {
            requestedOffsets += offset
            return collectionPages[offset].orEmpty()
        }
    }

    @Test
    fun `loads only active offer collections for the selected store and keeps API prices`() {
        val repository = FakeRepository(
            collectionPages = mapOf(0 to listOf(discounted, regular, otherStoreOffer)),
        )
        val model = OffersViewModel(repository)
        val inactive = group("future", "ACTIVE_OFFERS", "store-a", startsAt = "2999-01-01T00:00:00Z")
        val otherRule = group("curated", "CURATED", "store-a")

        model.load("store-a", listOf(otherRule, inactive, activeGroup), catalogLoading = false)

        assertEquals(listOf(activeGroup.id), model.state.groups.map { it.id })
        assertEquals(listOf(discounted), model.state.products)
        assertEquals(8.49, model.state.products.single().price.toMajorUnits(), 0.0)
        assertEquals(9.99, model.state.products.single().originalPrice?.toMajorUnits())
        assertEquals(listOf(0), repository.requestedOffsets)
        assertEquals(0, repository.fullCatalogRequests)
    }

    @Test
    fun `paginates active offer collections and filters selected group products`() {
        val firstPage = (1..48).map { product("p$it", "store-a", 5.0, 10.0, 50.0) }
        val finalPage = listOf(discounted)
        val repository = FakeRepository(collectionPages = mapOf(0 to firstPage, 48 to finalPage))
        val model = OffersViewModel(repository)

        model.load("store-a", listOf(activeGroup), catalogLoading = false)
        model.selectGroup(activeGroup.id)

        assertEquals(listOf(0, 48), repository.requestedOffsets)
        assertEquals(49, model.state.products.size)
        assertEquals("discounted", model.state.products.last().id)
        model.selectGroup(null)
        assertEquals(49, model.state.products.size)
    }

    @Test
    fun `falls back to all API products when no active offers collection exists`() {
        val repository = FakeRepository(fullProducts = listOf(discounted, regular, otherStoreOffer))
        val model = OffersViewModel(repository)

        model.load("store-a", listOf(group("curated", "CURATED", "store-a")), catalogLoading = false)

        assertEquals(listOf(discounted), model.state.products)
        assertEquals(1, repository.fullCatalogRequests)
        assertTrue(repository.requestedOffsets.isEmpty())
        assertFalse(model.state.isLoading)
    }

    private fun group(
        id: String,
        rule: String,
        storeId: String?,
        startsAt: String? = null,
    ) = CatalogGroupDto(
        id = id,
        name = id,
        slug = id,
        description = "",
        storeId = storeId,
        rule = rule,
        categoryId = null,
        productIds = emptyList(),
        imageUrl = "",
        imageAlt = id,
        priority = 0,
        position = 0,
        startsAt = startsAt,
        endsAt = null,
    )

    private fun product(
        id: String,
        storeId: String,
        price: Double,
        original: Double? = null,
        percent: Double = 0.0,
    ) = Product(id, id, "", price, "", "", storeId, percent, original)
}
