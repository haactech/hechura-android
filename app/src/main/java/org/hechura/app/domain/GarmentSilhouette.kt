package org.hechura.app.domain

/**
 * A cut the app can draw. [garmentType] from the server wins; otherwise the
 * name is matched. More specific words are checked first so "sobrecamisa"
 * is not a shirt and "chino" is not just "recto".
 */
enum class GarmentSilhouette {
    STRAIGHT_PANTS,
    CHINO,
    DRESS_PANTS,
    CARGO,
    JEANS,
    BOMBER,
    TRUCKER,
    BLAZER,
    OVERSHIRT,
    POLO,
    OXFORD,
    TEE,
    GENERIC,
}

fun garmentSilhouette(garmentType: String?, label: String): GarmentSilhouette {
    val fromType = classify(foldGarment(garmentType.orEmpty()))
    if (fromType != null) return fromType
    return classify(foldGarment(label)) ?: GarmentSilhouette.GENERIC
}

private fun classify(text: String): GarmentSilhouette? {
    if (text.isBlank()) return null
    return when {
        text.hasAny("cargo") -> GarmentSilhouette.CARGO
        text.hasAny("chino") -> GarmentSilhouette.CHINO
        text.hasAny("vestir", "dress_pants", "dress pants", "sastre") -> GarmentSilhouette.DRESS_PANTS
        text.hasAny("jeans", "mezclilla", "denim") -> GarmentSilhouette.JEANS
        text.hasAny("bomber") -> GarmentSilhouette.BOMBER
        text.hasAny("trucker") -> GarmentSilhouette.TRUCKER
        text.hasAny("saco", "blazer") -> GarmentSilhouette.BLAZER
        text.hasAny("sobrecamisa", "overshirt") -> GarmentSilhouette.OVERSHIRT
        text.hasAny("polo") -> GarmentSilhouette.POLO
        text.hasAny("oxford") -> GarmentSilhouette.OXFORD
        text.hasAny("playera", "camiseta", "t-shirt", "tshirt", "tee") -> GarmentSilhouette.TEE
        text.hasAny("recto", "straight_pants", "straight pants") -> GarmentSilhouette.STRAIGHT_PANTS
        text.hasAny("pantalon", "pants") -> GarmentSilhouette.STRAIGHT_PANTS
        text.hasAny("camisa", "shirt") -> GarmentSilhouette.OXFORD
        else -> null
    }
}

private fun foldGarment(value: String): String = value.lowercase()
    .replace('á', 'a')
    .replace('é', 'e')
    .replace('í', 'i')
    .replace('ó', 'o')
    .replace('ú', 'u')
    .replace('ü', 'u')

private fun String.hasAny(vararg needles: String): Boolean = needles.any { it in this }
