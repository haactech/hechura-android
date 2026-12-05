package org.hechura.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import org.hechura.app.domain.Rgb
import org.hechura.app.domain.mxnRangeLabel
import org.hechura.app.domain.parseHexColor
import org.hechura.app.json.HechuraJson

@Serializable
data class ColorSwatchDto(
    val name: String,
    val hex: String? = null,
    val why: String? = null,
) {
    val rgb: Rgb? get() = parseHexColor(hex)
}

@Serializable
data class StyleBriefDto(
    val summary: String,
    @SerialName("color_season") val colorSeason: String? = null,
    val palette: List<ColorSwatchDto> = emptyList(),
    val avoid: List<ColorSwatchDto> = emptyList(),
    val silhouette: String? = null,
)

@Serializable
data class StyleIdeaDto(
    val id: String,
    val slot: String,
    val garment: String,
    val colors: List<ColorSwatchDto> = emptyList(),
    val textures: List<String> = emptyList(),
    val fit: String? = null,
    val why: String? = null,
    @SerialName("price_min_mxn") val priceMinMxn: Double? = null,
    @SerialName("price_max_mxn") val priceMaxMxn: Double? = null,
    val reference: ProductDto? = null,
    @SerialName("garment_type") val garmentType: String? = null,
) {
    fun priceRangeLabel(fromPrefix: String = "Desde", upToPrefix: String = "Hasta"): String? =
        mxnRangeLabel(priceMinMxn, priceMaxMxn, fromPrefix, upToPrefix)
}

data class StyleIdeaGroup(
    val slot: String,
    val ideas: List<StyleIdeaDto>,
)

val previewSlotOrder = listOf("upper_body", "lower_body", "outerwear", "footwear", "accessory")

@Serializable(with = StyleDirectionSerializer::class)
data class StyleDirectionDto(
    val brief: StyleBriefDto? = null,
    val ideas: List<StyleIdeaDto> = emptyList(),
    val round: Int = 1,
    val selected: List<String>? = null,
    val rejected: List<String>? = null,
    val feedback: String? = null,
    val createdAt: String? = null,
    val chosenAt: String? = null,
) {
    val ideasBySlot: List<StyleIdeaGroup>
        get() {
            val order = mutableListOf<String>()
            val groups = linkedMapOf<String, MutableList<StyleIdeaDto>>()
            for (idea in ideas) {
                if (idea.slot !in groups) order += idea.slot
                groups.getOrPut(idea.slot) { mutableListOf() } += idea
            }
            fun rank(slot: String) = previewSlotOrder.indexOf(slot).let { if (it < 0) previewSlotOrder.size else it }
            return order.withIndex()
                .sortedWith(compareBy({ rank(it.value) }, { it.index }))
                .map { StyleIdeaGroup(it.value, groups[it.value].orEmpty()) }
        }
}

object StyleDirectionSerializer : kotlinx.serialization.KSerializer<StyleDirectionDto> {
    override val descriptor: SerialDescriptor = HechuraJson.serializersModule
        .let { kotlinx.serialization.descriptors.buildClassSerialDescriptor("StyleDirectionDto") }

    override fun deserialize(decoder: Decoder): StyleDirectionDto {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("StyleDirection requires JSON")
        val element = jsonDecoder.decodeJsonElement()
        val obj = element as? JsonObject
            ?: throw SerializationException("direction is not an object")
        return decodeDirection(jsonDecoder.json, obj)
    }

    override fun serialize(encoder: Encoder, value: StyleDirectionDto) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("StyleDirection requires JSON")
        jsonEncoder.encodeJsonElement(
            buildJsonObject {
                val json = jsonEncoder.json
                value.brief?.let { put("brief", json.encodeToJsonElement(it)) }
                put("ideas", json.encodeToJsonElement(value.ideas))
                value.selected?.let { put("selected", json.encodeToJsonElement(it)) }
                value.rejected?.let { put("rejected", json.encodeToJsonElement(it)) }
                value.chosenAt?.let { put("chosen_at", it) }
                put("round", value.round)
                value.feedback?.let { put("feedback", it) }
                value.createdAt?.let { put("created_at", it) }
            },
        )
    }
}

private fun decodeDirection(json: kotlinx.serialization.json.Json, obj: JsonObject): StyleDirectionDto {
    val brief = obj["brief"]?.let { element ->
        (element as? JsonObject)?.let { decodeBrief(it) }
    }
    val ideas = when (val raw = obj["ideas"]) {
        null, is JsonNull -> emptyList()
        is JsonArray -> raw.mapNotNull { decodeIdeaOrNull(json, it) }
        else -> emptyList()
    }
    return StyleDirectionDto(
        brief = brief,
        ideas = ideas,
        round = obj.optInt("round") ?: 1,
        selected = obj.optStringListOrNull("selected"),
        rejected = obj.optStringListOrNull("rejected"),
        feedback = obj.optString("feedback"),
        createdAt = obj.optString("created_at"),
        chosenAt = obj.optString("chosen_at"),
    )
}

private fun decodeBrief(obj: JsonObject): StyleBriefDto = StyleBriefDto(
    summary = obj.optString("summary") ?: "",
    colorSeason = obj.optString("color_season"),
    palette = decodeSwatchList(obj["palette"]),
    avoid = decodeSwatchList(obj["avoid"]),
    silhouette = obj.optString("silhouette"),
)

private fun decodeSwatchList(element: JsonElement?): List<ColorSwatchDto> {
    val array = element as? JsonArray ?: return emptyList()
    if (array.any { it !is JsonObject }) return emptyList()
    return array.map { decodeSwatch(it as JsonObject) }
}

private fun decodeSwatch(obj: JsonObject): ColorSwatchDto = ColorSwatchDto(
    name = obj.optString("name") ?: "",
    hex = obj.optString("hex"),
    why = obj.optString("why"),
)

private fun decodeIdeaOrNull(json: kotlinx.serialization.json.Json, element: JsonElement): StyleIdeaDto? {
    val obj = element as? JsonObject ?: return null
    val id = obj.optString("id") ?: return null
    val slot = obj.optString("slot") ?: return null
    val garment = obj.optString("garment") ?: return null
    val reference = obj["reference"]?.let { raw ->
        if (raw is JsonNull) null
        else runCatching { json.decodeFromJsonElement(ProductDto.serializer(), raw) }.getOrNull()
    }
    return StyleIdeaDto(
        id = id,
        slot = slot,
        garment = garment,
        colors = decodeSwatchList(obj["colors"]),
        textures = obj.optStringList("textures"),
        fit = obj.optString("fit"),
        why = obj.optString("why"),
        priceMinMxn = obj.optDouble("price_min_mxn"),
        priceMaxMxn = obj.optDouble("price_max_mxn"),
        reference = reference,
        garmentType = obj.optString("garment_type"),
    )
}

private fun JsonObject.optString(key: String): String? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    if (primitive is JsonNull || !primitive.isString) return null
    return primitive.content
}

private fun JsonObject.optDouble(key: String): Double? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    // A string where a number was expected is a partial payload, not a value.
    if (primitive is JsonNull || primitive.isString) return null
    return primitive.doubleOrNull
}

private fun JsonObject.optInt(key: String): Int? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    if (primitive is JsonNull) return null
    return primitive.intOrNull ?: primitive.doubleOrNull?.toInt()
}

private fun JsonObject.optStringList(key: String): List<String> = optStringListOrNull(key).orEmpty()

/** Null when the key is missing, null, or not an array of strings (iOS `try?`). */
private fun JsonObject.optStringListOrNull(key: String): List<String>? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    val array = element as? JsonArray ?: return null
    if (array.any { it !is JsonPrimitive || !(it as JsonPrimitive).isString }) return null
    return array.map { (it as JsonPrimitive).content }
}
