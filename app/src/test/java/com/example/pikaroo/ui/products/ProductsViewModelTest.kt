package com.example.pikaroo.ui.products

import com.example.pikaroo.MainDispatcherRule
import com.example.pikaroo.R
import com.example.pikaroo.common.text.UiText
import com.example.pikaroo.common.network.ApiErrorMessageMapper
import com.example.pikaroo.ui.products.model.ALL_CATEGORIES
import com.example.pikaroo.ui.products.data.ProductsRepository
import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.products.model.CatalogStoreDto
import com.example.pikaroo.ui.products.model.HomeBannerDto
import com.example.pikaroo.ui.products.model.PortfolioDto
import com.example.pikaroo.ui.products.model.StorefrontContentDto
import com.example.pikaroo.ui.products.viewmodel.ProductsViewModel
import com.example.pikaroo.ui.shop.data.ShopRepository
import com.example.pikaroo.ui.shop.model.Shop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProductsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val apple = Product("1", "Manzana", "Roja", 2.5, "img", "Frutas")
    private val bread = Product("2", "Pan", "Integral", 3.0, "img", "Panadería")
    private val banana = Product("3", "Plátano", "Maduro", 1.2, "img", "Frutas")

    private class FakeProductsRepository(
        private val products: List<Product> = emptyList(),
        private val failure: Exception? = null,
        private val stores: List<CatalogStoreDto> = emptyList(),
        private val content: StorefrontContentDto = StorefrontContentDto(emptyList(), emptyList()),
        private val destinationProduct: Product? = null
    ) : ProductsRepository {
        var calls = 0
            private set
        val requestedShopIds = mutableListOf<String?>()

        override suspend fun getProducts(storeId: String?): List<Product> {
            calls++
            requestedShopIds += storeId
            failure?.let { throw it }
            return products
        }

        override suspend fun getStores() = stores
        override suspend fun getStorefrontContent(storeId: String) = content
        override suspend fun getProduct(id: String) = destinationProduct?.takeIf { it.id == id }
    }

    private class FakeShopRepository(var selectedId: String? = null) : ShopRepository {
        override suspend fun getActiveShops() = emptyList<Shop>()
        override fun selectedShopId() = selectedId
        override fun selectShop(shopId: String) { selectedId = shopId }
        override fun clearSelection() { selectedId = null }
    }

    @Test
    fun `loads products from the repository`() {
        val repository = FakeProductsRepository(listOf(apple, bread, banana))

        val viewModel = ProductsViewModel(repository)

        assertEquals(1, repository.calls)
        assertEquals(listOf(apple, bread, banana), viewModel.state.products)
        assertEquals(listOf(apple, bread, banana), viewModel.state.filteredProducts)
        assertFalse(viewModel.state.isLoading)
        assertNull(viewModel.state.error)
    }

    @Test
    fun `categories start with the all-categories entry and are sorted without duplicates`() {
        val viewModel = ProductsViewModel(FakeProductsRepository(listOf(bread, apple, banana)))

        assertEquals(listOf(ALL_CATEGORIES, "Frutas", "Panadería"), viewModel.state.categories)
    }

    @Test
    fun `repository failure sets the error and stops loading`() {
        val viewModel = ProductsViewModel(
            FakeProductsRepository(failure = IllegalStateException("sin conexión"))
        )

        assertEquals(ApiErrorMessageMapper.fromCode(null), viewModel.state.error)
        assertFalse(viewModel.state.isLoading)
        assertTrue(viewModel.state.products.isEmpty())
    }

    @Test
    fun `a failure without a message falls back to a generic error text`() {
        val viewModel = ProductsViewModel(FakeProductsRepository(failure = IllegalStateException()))

        assertEquals(UiText.Res(R.string.common_error_generic), viewModel.state.error)
    }

    @Test
    fun `selecting a category filters the products`() {
        val viewModel = ProductsViewModel(FakeProductsRepository(listOf(apple, bread, banana)))

        viewModel.selectCategory("Frutas")

        assertEquals("Frutas", viewModel.state.selectedCategory)
        assertEquals(listOf(apple, banana), viewModel.state.filteredProducts)
    }

    @Test
    fun `selecting all categories shows every product again`() {
        val viewModel = ProductsViewModel(FakeProductsRepository(listOf(apple, bread, banana)))
        viewModel.selectCategory("Panadería")

        viewModel.selectCategory(ALL_CATEGORIES)

        assertEquals(listOf(apple, bread, banana), viewModel.state.filteredProducts)
    }

    @Test
    fun `store selection loads branch-specific products banners and portfolios`() {
        val centroApple = apple.copy(storeId = "centro", storeName = "Centro")
        val norteBread = bread.copy(storeId = "norte", storeName = "Norte")
        val northContent = StorefrontContentDto(
            portfolios = listOf(PortfolioDto("pf-1", "Despensa", "Lo básico", "https://img.test/pf.webp", "col-1", "norte")),
            banners = listOf(HomeBannerDto("bn-1", 2, "https://img.test/bn.webp", "Promo", "Ver oferta", "p-1", null))
        )
        val repository = FakeProductsRepository(
            products = listOf(centroApple, norteBread),
            stores = listOf(CatalogStoreDto("centro", "Centro"), CatalogStoreDto("norte", "Norte")),
            content = northContent
        )
        val viewModel = ProductsViewModel(repository)

        assertEquals("centro", viewModel.state.selectedStoreId)
        assertEquals(listOf(centroApple), viewModel.state.filteredProducts)
        viewModel.selectStore("norte")

        assertEquals(listOf(norteBread), viewModel.state.filteredProducts)
        assertEquals(northContent.portfolios, viewModel.state.portfolios)
        assertEquals(northContent.banners, viewModel.state.homeBanners)
    }

    @Test
    fun `store selection is persisted restored and reloads the matching catalog`() {
        val first = apple.copy(storeId = "centro", storeName = "Centro")
        val second = bread.copy(storeId = "norte", storeName = "Norte")
        val repository = FakeProductsRepository(
            products = listOf(first, second),
            stores = listOf(CatalogStoreDto("centro", "Centro"), CatalogStoreDto("norte", "Norte")),
        )
        val selection = FakeShopRepository()
        val firstViewModel = ProductsViewModel(repository, shopRepository = selection)

        firstViewModel.selectStore("norte")

        assertEquals("norte", selection.selectedShopId())
        assertEquals("norte", repository.requestedShopIds.last())
        assertEquals(listOf(second), firstViewModel.state.filteredProducts)

        val relaunchedViewModel = ProductsViewModel(repository, shopRepository = selection)
        assertEquals("norte", relaunchedViewModel.state.selectedStoreId)
        assertEquals("norte", repository.requestedShopIds.last())
    }

    @Test
    fun `product banner destination loads the selected product even outside the first catalog page`() {
        val target = Product("target", "Producto destino", "Detalle", 10.0, "img", "Abarrotes", "norte", storeName = "Norte")
        val repository = FakeProductsRepository(
            products = listOf(apple.copy(storeId = "centro", storeName = "Centro")),
            stores = listOf(CatalogStoreDto("centro", "Centro"), CatalogStoreDto("norte", "Norte")),
            destinationProduct = target
        )
        val viewModel = ProductsViewModel(repository)

        viewModel.openProduct("target")

        assertEquals("target", viewModel.state.selectedProductId)
        assertEquals("norte", viewModel.state.selectedStoreId)
        assertEquals(listOf(target), viewModel.state.filteredProducts)
    }
}
