package org.hechura.app.model

/**
 * Street address of a store we already have. Matches the nearby place id first,
 * then the store name. Never guesses a store that is not in [stores].
 */
fun storeAddress(stores: List<StoreDto>, placeId: String?, storeName: String?): String? {
    val id = placeId?.trim()?.takeIf { it.isNotEmpty() }
    val byId = id?.let { wanted -> stores.firstOrNull { it.placeId == wanted }?.address }
    val name = storeName?.trim()?.takeIf { it.isNotEmpty() }
    val byName = if (byId.isNullOrBlank() && name != null) {
        stores.firstOrNull { it.name.equals(name, ignoreCase = true) }?.address
    } else {
        null
    }
    return (byId ?: byName)?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * Where to say the garment can be seen, using only fields that arrived:
 * the street address, or a nearby branch name that is not just the brand again.
 */
fun garmentPlace(store: String?, address: String?, nearbyName: String?): String? {
    val shop = store?.trim().orEmpty()
    val street = address?.trim().orEmpty()
    if (street.isNotEmpty()) return street
    val near = nearbyName?.trim().orEmpty()
    if (near.isNotEmpty() && !near.equals(shop, ignoreCase = true)) return near
    return null
}

/** Place line for a piece inside a look, joined with the shopping list and known stores. */
fun lookPiecePlace(
    productId: String?,
    store: String?,
    products: List<ProductDto>,
    stores: List<StoreDto>,
): String? {
    val product = productId?.takeIf { it.isNotBlank() }?.let { id -> products.firstOrNull { it.id == id } }
    val brand = store?.trim()?.takeIf { it.isNotEmpty() } ?: product?.store?.trim()?.takeIf { it.isNotEmpty() }
    val address = storeAddress(stores, product?.nearbyStore?.placeId, brand)
    return garmentPlace(brand, address, product?.nearbyStore?.name)
}
