package org.hechura.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.hechura.app.domain.cleanStylistCopy

@Serializable
data class UploadResponse(
    val sessionId: String,
    val url: String,
)

@Serializable
data class DeviceLocation(
    val lat: Double,
    val lng: Double,
    val label: String? = null,
)

@Serializable
data class TtsRequest(val text: String)

@Serializable
data class ChatRequest(
    val type: String,
    val imageUrl: String? = null,
    val optionId: String? = null,
    val transcript: String? = null,
    val selectedIdeas: List<String>? = null,
    val text: String? = null,
    val location: DeviceLocation? = null,
    val componentId: String? = null,
    val value: String? = null,
    val values: Map<String, String>? = null,
)

@Serializable
enum class InputMode {
    @SerialName("buttons") BUTTONS,
    @SerialName("voice") VOICE,
    @SerialName("preview") PREVIEW,
    @SerialName("ui") UI,
    @SerialName("none") NONE,
}

@Serializable
data class ChatOption(
    val id: String,
    val label: String,
)

@Serializable
data class PriorityAction(
    val id: String,
    val title: String,
    val description: String,
    val impact: String,
    val effort: String,
)

@Serializable
data class NearbyStoreRef(
    val placeId: String,
    val name: String,
    val distanceM: Int,
)

@Serializable
data class ProductDto(
    val id: String,
    val title: String,
    val store: String,
    val price: Double,
    val currency: String,
    val link: String? = null,
    val thumbnail: String? = null,
    val largeImage: String? = null,
    val delivery: String? = null,
    val availability: String? = null,
    val nearbyStore: NearbyStoreRef? = null,
) {
    val imageUrl: String? get() = largeImage ?: thumbnail
}

@Serializable
data class StoreDto(
    val placeId: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val distanceM: Int,
    val rating: Double? = null,
    val openState: String? = null,
    val website: String? = null,
    val phone: String? = null,
) {
    val id: String get() = placeId
}

@Serializable
data class ShoppingItemDto(
    val slot: String,
    val description: String,
    val why: String? = null,
    val priority: Int? = null,
    val products: List<ProductDto>,
    val garmentType: String? = null,
) {
    val displayDescription: String get() = cleanStylistCopy(description)
}

@Serializable
data class ChatResponse(
    val sessionId: String,
    val phase: String,
    val turn: Int,
    val message: String,
    val inputMode: InputMode,
    val options: List<ChatOption>? = null,
    val isFinal: Boolean,
    val priorityActions: List<PriorityAction>? = null,
    val looksGenerating: Boolean? = null,
    val shoppingList: List<ShoppingItemDto>? = null,
    val stores: List<StoreDto>? = null,
    val totalMxn: Double? = null,
    val locationKnown: Boolean? = null,
    val matrixAvailable: Boolean? = null,
    val direction: StyleDirectionDto? = null,
    @Serializable(with = LenientNullableIntSerializer::class)
    val uiVersion: Int? = null,
    val speech: String? = null,
    @Serializable(with = LossyComponentListSerializer::class)
    val ui: List<UIComponent>? = null,
)
