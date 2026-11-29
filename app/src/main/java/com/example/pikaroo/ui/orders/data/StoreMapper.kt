package com.example.pikaroo.ui.orders.data

import com.example.pikaroo.graphql.generated.MappingStoresQuery
import com.example.pikaroo.ui.orders.model.ShopSummaryDto

fun MappingStoresQuery.Store.toShopSummaryDto(): ShopSummaryDto = ShopSummaryDto(
    id = id,
    name = name,
    address = listOfNotNull(address.street, address.city).joinToString(", "),
    lat = address.lat ?: 0.0,
    lng = address.lng ?: 0.0,
)
