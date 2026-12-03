package org.hechura.app.data

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import org.hechura.app.json.StorageJson
import org.hechura.app.model.SavedLook
import org.hechura.app.model.SavedShoppingList
import org.hechura.app.model.savedLookFromRecommendation

/**
 * Looks the person kept on the device. Newest first. A look from the same
 * session with the same name replaces the previous one and keeps purchases.
 */
class SavedLooksStore(directory: File) {
    private val file = File(directory, "saved_looks.json")
    private val legacyFile = File(directory, "shopping_list.json")
    private val _looks = MutableStateFlow<List<SavedLook>>(emptyList())
    val looks: StateFlow<List<SavedLook>> = _looks.asStateFlow()

    val hasLooks: Boolean get() = _looks.value.isNotEmpty()

    init {
        directory.mkdirs()
        load()
        migrateLegacyList()
    }

    fun isSaved(sessionId: String, name: String): Boolean =
        _looks.value.any { it.sessionId == sessionId && it.name == name }

    fun add(look: SavedLook) {
        val existing = _looks.value.firstOrNull { it.sessionId == look.sessionId && it.name == look.name }
        val kept = if (existing == null) {
            look
        } else {
            look.copy(purchased = existing.purchased + look.purchased)
        }
        _looks.value = listOf(kept) + _looks.value.filterNot {
            it.sessionId == look.sessionId && it.name == look.name
        }
        persist()
    }

    fun remove(id: String) {
        _looks.value = _looks.value.filterNot { it.id == id }
        persist()
    }

    fun togglePurchased(lookId: String, productId: String) {
        _looks.value = _looks.value.map { look ->
            if (look.id != lookId) look
            else if (productId in look.purchased) look.copy(purchased = look.purchased - productId)
            else look.copy(purchased = look.purchased + productId)
        }
        persist()
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            _looks.value = StorageJson.decodeFromString(ListSerializer(SavedLook.serializer()), file.readText())
        }
    }

    private fun persist() {
        runCatching {
            val json = StorageJson.encodeToString(ListSerializer(SavedLook.serializer()), _looks.value)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) {
                file.writeText(json)
                tmp.delete()
            }
        }
    }

    /** One time: the old single shopping list becomes a look, then the file goes away. */
    private fun migrateLegacyList() {
        if (!legacyFile.exists()) return
        val old = runCatching {
            StorageJson.decodeFromString(SavedShoppingList.serializer(), legacyFile.readText())
        }.getOrNull() ?: return
        val migrated = savedLookFromRecommendation(
            sessionId = old.sessionId,
            summary = old.summary,
            items = old.items,
            stores = old.stores,
            totalMxn = old.totalMxn,
            originalImageUrl = null,
            fallbackName = "Tu plan de estilo",
        ).copy(savedAt = old.savedAt, purchased = old.purchased)
        if (_looks.value.none { it.sessionId == migrated.sessionId && it.name == migrated.name }) {
            _looks.value = (_looks.value + migrated).sortedByDescending { it.savedAt }
            persist()
        }
        legacyFile.delete()
    }
}
