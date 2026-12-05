package org.hechura.app.domain

import org.hechura.app.model.ProductDto

/**
 * The product the recommendation leads with, and the other listings already
 * searched for that garment. Nothing here asks the stylist for a new look.
 */
data class GarmentOptions(
    val chosen: ProductDto?,
    val others: List<ProductDto>,
)

fun garmentOptions(products: List<ProductDto>): GarmentOptions {
    val unique = products.distinctBy { it.id }
    return GarmentOptions(
        chosen = unique.firstOrNull(),
        others = unique.drop(1),
    )
}

/** "Ver otras opciones" appears once a garment already has another listing. */
fun hasOtherOptions(products: List<ProductDto>): Boolean = garmentOptions(products).others.isNotEmpty()
