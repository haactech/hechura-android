package org.hechura.app.model

import kotlinx.serialization.Serializable

@Serializable
data class LooksResponse(
    val sessionId: String,
    val status: String,
    val allReady: Boolean,
    val readyCount: Int,
    val totalCount: Int,
    val looks: List<LookDto>,
    val lookResults: List<LookResultDto>,
)

@Serializable
data class LookDto(
    val id: String,
    val name: String,
    val description: String,
    val vibe: String,
    val pieces: List<LookPieceDto> = emptyList(),
)

@Serializable
data class LookPieceDto(
    val slot: String,
    val description: String,
    val category: String,
    val productId: String? = null,
    val productName: String? = null,
    val productImageUrl: String? = null,
    val productLink: String? = null,
    val price: Double? = null,
    val store: String? = null,
)

/**
 * `pieces` and `generation_time_ms` are omitted while a look is still
 * generating. Requiring them made the whole answer unreadable.
 */
@Serializable
data class LookResultDto(
    val lookId: String,
    val status: String,
    val pieces: List<PieceResultDto> = emptyList(),
    val finalImageUrl: String? = null,
    val errorMessage: String? = null,
    val generationTimeMs: Long = 0,
)

@Serializable
data class PieceResultDto(
    val slot: String,
    val category: String,
    val productId: String? = null,
    val productName: String? = null,
    val productImageUrl: String? = null,
    val tryonImageUrl: String? = null,
    val generationTimeMs: Long? = null,
)

data class LookItem(
    val id: String,
    val name: String,
    val description: String,
    val vibe: String,
    val status: String,
    val finalImageUrl: String?,
    val errorMessage: String?,
    val pieces: List<LookPieceItem>,
)

data class LookPieceItem(
    val slot: String,
    val slotDescription: String,
    val category: String,
    val productId: String?,
    val productName: String?,
    val productImageUrl: String?,
    val tryonImageUrl: String?,
    val productLink: String?,
    val price: Double?,
    val store: String?,
)

/** Joins `looks[]` (copy) with `look_results[]` (try-on) the way the iOS client does. */
fun mergeLooks(response: LooksResponse): List<LookItem> {
    val resultsById = response.lookResults.associateBy { it.lookId }
    return response.looks.map { look ->
        val result = resultsById[look.id]
        val piecesBySlot = result?.pieces.orEmpty().associateBy { it.slot }
        LookItem(
            id = look.id,
            name = look.name,
            description = look.description,
            vibe = look.vibe,
            status = result?.status ?: "pending",
            finalImageUrl = result?.finalImageUrl,
            errorMessage = result?.errorMessage,
            pieces = look.pieces.map { piece ->
                val rendered = piecesBySlot[piece.slot]
                LookPieceItem(
                    slot = piece.slot,
                    slotDescription = piece.description,
                    category = piece.category,
                    productId = piece.productId ?: rendered?.productId,
                    productName = piece.productName ?: rendered?.productName,
                    productImageUrl = piece.productImageUrl ?: rendered?.productImageUrl,
                    tryonImageUrl = rendered?.tryonImageUrl,
                    productLink = piece.productLink,
                    price = piece.price,
                    store = piece.store,
                )
            },
        )
    }
}
