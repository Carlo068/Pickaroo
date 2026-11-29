package com.example.pikaroo.ui.products.data

import com.example.pikaroo.graphql.generated.MappingPackagesQuery
import com.example.pikaroo.ui.cart.model.ComboDto

fun MappingPackagesQuery.Package.toComboDto(): ComboDto = ComboDto(
    id = id,
    name = name,
    description = description.orEmpty(),
    price = price,
    imageUrl = imageUrl.orEmpty(),
    shopId = store.id,
    shopName = store.name,
)
