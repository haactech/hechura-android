package org.hechura.app.model

import java.time.Instant
import java.util.UUID
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import org.hechura.app.domain.cleanStylistCopy
import org.hechura.app.domain.planName

object InstantIsoSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

@Serializable
enum class SavedLookSource {
    @SerialName("recommendation") RECOMMENDATION,
    @SerialName("look") LOOK,
}

@Serializable
data class SavedLookPiece(
    val slot: String,
    val slotDescription: String,
    val productName: String? = null,
)

@Serializable
data class SavedLook(
    val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    @Serializable(with = InstantIsoSerializer::class)
    val savedAt: Instant = Instant.now(),
    val name: String,
    val description: String,
    val finalImageUrl: String? = null,
    val originalImageUrl: String? = null,
    val pieces: List<SavedLookPiece> = emptyList(),
    val products: List<ProductDto> = emptyList(),
    val stores: List<StoreDto> = emptyList(),
    val totalMxn: Double = 0.0,
    val purchased: Set<String> = emptySet(),
    val source: SavedLookSource,
    val missing: List<String> = emptyList(),
) {
    val coverImageUrl: String? get() = finalImageUrl ?: originalImageUrl
}

@Serializable
data class SavedShoppingList(
    val sessionId: String,
    @Serializable(with = InstantIsoSerializer::class)
    val savedAt: Instant,
    val summary: String,
    val items: List<ShoppingItemDto>,
    val stores: List<StoreDto> = emptyList(),
    val totalMxn: Double = 0.0,
    val purchased: Set<String> = emptySet(),
    val liked: Boolean? = null,
)

fun savedLookFromRecommendation(
    sessionId: String,
    summary: String,
    items: List<ShoppingItemDto>,
    stores: List<StoreDto>,
    totalMxn: Double,
    originalImageUrl: String?,
    fallbackName: String,
): SavedLook {
    val pieces = items.map { item ->
        SavedLookPiece(
            slot = item.slot,
            slotDescription = item.displayDescription,
            productName = item.products.firstOrNull()?.title,
        )
    }
    return SavedLook(
        sessionId = sessionId,
        name = planName(summary, fallbackName),
        description = cleanStylistCopy(summary),
        finalImageUrl = null,
        originalImageUrl = originalImageUrl,
        pieces = pieces,
        products = items.mapNotNull { it.products.firstOrNull() },
        stores = stores,
        totalMxn = totalMxn,
        source = SavedLookSource.RECOMMENDATION,
        missing = items.filter { it.products.isEmpty() }.map { it.displayDescription },
    )
}

fun savedLookFromLook(
    sessionId: String,
    look: LookItem,
    shoppingList: List<ShoppingItemDto>,
    stores: List<StoreDto>,
    originalImageUrl: String?,
): SavedLook {
    val catalog = shoppingList.flatMap { it.products }
    val products = look.pieces.mapNotNull { piece ->
        val productId = piece.productId ?: return@mapNotNull null
        catalog.firstOrNull { it.id == productId }
            ?: ProductDto(
                id = productId,
                title = piece.productName ?: piece.slotDescription,
                store = piece.store.orEmpty(),
                price = piece.price ?: 0.0,
                currency = "MXN",
                link = piece.productLink,
                thumbnail = piece.productImageUrl,
            )
    }
    return SavedLook(
        sessionId = sessionId,
        name = look.name,
        description = cleanStylistCopy(look.description),
        finalImageUrl = look.finalImageUrl,
        originalImageUrl = originalImageUrl,
        pieces = look.pieces.map {
            SavedLookPiece(slot = it.slot, slotDescription = it.slotDescription, productName = it.productName)
        },
        products = products,
        stores = stores,
        totalMxn = products.sumOf { it.price },
        source = SavedLookSource.LOOK,
        missing = look.pieces.filter { it.productId == null }.map { it.slotDescription },
    )
}
