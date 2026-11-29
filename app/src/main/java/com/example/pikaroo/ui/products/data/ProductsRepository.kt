package com.example.pikaroo.ui.products.data

import com.example.pikaroo.ui.products.model.Product
import com.example.pikaroo.ui.cart.model.ComboDto

interface ProductsRepository {
    suspend fun getProducts(): List<Product>
    suspend fun getCategories(): List<String> = emptyList()
    suspend fun getPackages(): List<ComboDto> = emptyList()
}
