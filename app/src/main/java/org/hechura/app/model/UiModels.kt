package org.hechura.app.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull

@Serializable(with = TextRoleSerializer::class)
enum class TextRole {
    STYLIST,
    HEADING,
    BODY,
    ;

    val wire: String
        get() = when (this) {
            STYLIST -> "stylist"
            HEADING -> "heading"
            BODY -> "body"
        }
}

object TextRoleSerializer : KSerializer<TextRole> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("TextRole", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): TextRole = when (decoder.decodeString()) {
        "stylist" -> TextRole.STYLIST
        "heading" -> TextRole.HEADING
        else -> TextRole.BODY
    }

    override fun serialize(encoder: Encoder, value: TextRole) {
        encoder.encodeString(value.wire)
    }
}

@Serializable
data class TextComponent(
    val role: TextRole = TextRole.BODY,
    val text: String,
)

@Serializable
data class ChipsComponent(
    val id: String,
    val select: String? = null,
    val allowVoice: Boolean? = null,
    val options: List<ChatOption>,
)

@Serializable
data class SliderComponent(
    val id: String,
    val label: String,
    val min: Double,
    val max: Double,
    val step: Double? = null,
    @SerialName("default") val defaultValue: Double? = null,
    val unit: String? = null,
    val profileField: String? = null,
)

@Serializable
data class PaletteSwatch(
    val hex: String,
    val name: String? = null,
)

@Serializable
data class PaletteComponent(
    val swatches: List<PaletteSwatch>,
    val avoid: List<PaletteSwatch>? = null,
    val note: String? = null,
)

@Serializable
data class StepItem(
    val title: String,
    val detail: String? = null,
    val productIds: List<String>? = null,
)

@Serializable
data class StepsComponent(
    val items: List<StepItem>,
)

@Serializable
data class NearbyStore(
    val name: String,
    val distanceM: Double? = null,
)

@Serializable
data class ProductCardComponent(
    val productId: String? = null,
    val title: String,
    val priceMxn: Double? = null,
    val store: String? = null,
    val imageUrl: String? = null,
    val link: String? = null,
    val nearby: NearbyStore? = null,
)

@Serializable
data class BudgetBarComponent(
    val totalMxn: Double,
    val budgetMxn: Double? = null,
    val label: String? = null,
)

sealed interface UIComponent {
    val id: String

    data class Text(val component: TextComponent) : UIComponent {
        override val id: String get() = "text:${component.role.wire}:${component.text}"
    }

    data class Chips(val component: ChipsComponent) : UIComponent {
        override val id: String get() = "chips:${component.id}"
    }

    data class Slider(val component: SliderComponent) : UIComponent {
        override val id: String get() = "slider:${component.id}"
    }

    data class Palette(val component: PaletteComponent) : UIComponent {
        override val id: String get() = "palette:${component.swatches.joinToString(",") { it.hex }}"
    }

    data class Steps(val component: StepsComponent) : UIComponent {
        override val id: String get() = "steps:${component.items.joinToString("|") { it.title }}"
    }

    data class ProductCard(val component: ProductCardComponent) : UIComponent {
        override val id: String get() = "product:${component.productId ?: component.title}"
    }

    data class BudgetBar(val component: BudgetBarComponent) : UIComponent {
        override val id: String get() = "budget:${component.totalMxn}"
    }

    data class Unknown(val type: String) : UIComponent {
        override val id: String get() = "unknown:$type"
    }

    val isChipsWithVoice: Boolean
        get() = this is Chips && component.allowVoice == true
}

object LenientNullableIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LenientNullableInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int? {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.intOrNull
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }
}

/**
 * Decodes `ui` element by element. A malformed component is skipped; an
 * unknown `type` is kept so a newer catalog does not blank the turn.
 * A missing or non-array value becomes null / an empty list respectively
 * when the caller asks, matching the iOS `try?` around `LossyArray`.
 */
object LossyComponentListSerializer : KSerializer<List<UIComponent>?> {
    override val descriptor: SerialDescriptor = ListSerializer(TextComponent.serializer()).descriptor

    override fun deserialize(decoder: Decoder): List<UIComponent>? {
        val jsonDecoder = decoder as? JsonDecoder ?: return null
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val array = element as? JsonArray ?: return null
        return array.mapNotNull { item ->
            runCatching { decodeComponent(jsonDecoder.json, item) }.getOrNull()
        }
    }

    override fun serialize(encoder: Encoder, value: List<UIComponent>?) {
        val jsonEncoder = encoder as? JsonEncoder ?: return
        if (value == null) {
            jsonEncoder.encodeJsonElement(JsonNull)
            return
        }
        jsonEncoder.encodeJsonElement(
            buildJsonArray {
                value.forEach { add(encodeComponent(jsonEncoder.json, it)) }
            },
        )
    }
}

private fun decodeComponent(json: kotlinx.serialization.json.Json, element: JsonElement): UIComponent {
    val obj = element as? JsonObject ?: throw SerializationException("ui element is not an object")
    val type = (obj["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        ?: throw SerializationException("ui element has no type")
    return when (type) {
        "text" -> UIComponent.Text(json.decodeFromJsonElement(TextComponent.serializer(), obj))
        "chips" -> UIComponent.Chips(json.decodeFromJsonElement(ChipsComponent.serializer(), obj))
        "slider" -> UIComponent.Slider(json.decodeFromJsonElement(SliderComponent.serializer(), obj))
        "palette" -> UIComponent.Palette(json.decodeFromJsonElement(PaletteComponent.serializer(), obj))
        "steps" -> UIComponent.Steps(json.decodeFromJsonElement(StepsComponent.serializer(), obj))
        "product_card" -> UIComponent.ProductCard(json.decodeFromJsonElement(ProductCardComponent.serializer(), obj))
        "budget_bar" -> UIComponent.BudgetBar(json.decodeFromJsonElement(BudgetBarComponent.serializer(), obj))
        else -> UIComponent.Unknown(type)
    }
}

private fun encodeComponent(json: kotlinx.serialization.json.Json, component: UIComponent): JsonElement {
    return when (component) {
        is UIComponent.Text -> json.encodeToJsonElement(TextComponent.serializer(), component.component)
        is UIComponent.Chips -> json.encodeToJsonElement(ChipsComponent.serializer(), component.component)
        is UIComponent.Slider -> json.encodeToJsonElement(SliderComponent.serializer(), component.component)
        is UIComponent.Palette -> json.encodeToJsonElement(PaletteComponent.serializer(), component.component)
        is UIComponent.Steps -> json.encodeToJsonElement(StepsComponent.serializer(), component.component)
        is UIComponent.ProductCard -> json.encodeToJsonElement(ProductCardComponent.serializer(), component.component)
        is UIComponent.BudgetBar -> json.encodeToJsonElement(BudgetBarComponent.serializer(), component.component)
        is UIComponent.Unknown -> JsonObject(mapOf("type" to JsonPrimitive(component.type)))
    }
}
