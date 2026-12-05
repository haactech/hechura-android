package org.hechura.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import org.hechura.app.json.StorageJson
import org.hechura.app.model.ChatResponse
import org.hechura.app.model.LooksResponse
import org.hechura.app.model.StyleDirectionDto

/** Only the latest recommendation is resumable. Explicitly saved looks have their own store. */
@Serializable
data class RecentRecommendation(
    val sessionId: String,
    val imageUrl: String,
    val response: ChatResponse,
    val direction: StyleDirectionDto?,
    val selected: Set<String>,
    val comment: String,
    val looks: LooksResponse? = null,
)

class RecentRecommendationStore(context: Context) {
    private val prefs = context.getSharedPreferences("recent_recommendation", Context.MODE_PRIVATE)
    private val latest = MutableStateFlow(prefs.getString("latest", null)?.let {
        runCatching { StorageJson.decodeFromString<RecentRecommendation>(it) }.getOrNull()
    })
    val updates = latest.asStateFlow()
    val current get() = latest.value

    fun save(value: RecentRecommendation) {
        if (value == current) return
        prefs.edit().putString("latest", StorageJson.encodeToString(RecentRecommendation.serializer(), value)).apply()
        latest.value = value
    }

    fun clear() {
        latest.value = null
        prefs.edit().clear().apply()
    }
}
