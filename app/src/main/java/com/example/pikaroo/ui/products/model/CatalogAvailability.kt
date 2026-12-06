package com.example.pikaroo.ui.products.model

/** Unknown or non-positive inventory must not be presented as purchasable. */
fun isAvailableForPurchase(stock: Int?): Boolean = stock != null && stock > 0
