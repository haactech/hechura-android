package org.hechura.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.hechura.app.HechuraApplication
import org.hechura.app.R
import org.hechura.app.data.EsMxSpeech
import org.hechura.app.data.LocationService
import org.hechura.app.data.SavedLooksStore
import org.hechura.app.data.StylistVoice
import org.hechura.app.domain.AnalyticsEventName
import org.hechura.app.domain.AnalyticsResult
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.merchantLinkProps
import org.hechura.app.domain.LocationStart
import org.hechura.app.domain.STT_FINAL_TIMEOUT_MS
import org.hechura.app.domain.SelectionMemory
import org.hechura.app.domain.VoiceCapture
import org.hechura.app.domain.canReviseSelection
import org.hechura.app.domain.isStalePreviewSelection
import org.hechura.app.domain.locationStart
import org.hechura.app.domain.rememberSelection
import org.hechura.app.domain.spokenLine
import org.hechura.app.model.ChatOption
import org.hechura.app.model.ChatRequest
import org.hechura.app.model.ChatResponse
import org.hechura.app.model.InputMode
import org.hechura.app.data.HechuraException
import org.hechura.app.model.LookItem
import org.hechura.app.model.LookPoll
import org.hechura.app.model.ShoppingItemDto
import org.hechura.app.model.StoreDto
import org.hechura.app.model.StyleDirectionDto
import org.hechura.app.model.UIComponent
import org.hechura.app.model.mergeLooks
import org.hechura.app.model.savedLookFromLook
import org.hechura.app.model.savedLookFromRecommendation

enum class ConversationPhase {
    LOCATION_CONSENT,
    LOADING_FIRST,
    THINKING,
    SPEAKING,
    WAITING,
    FINISHED,
    ERROR,
}

enum class LookPhase {
    HIDDEN,
    TEASER,
    READY,
    VIEWING,
}

data class ConversationUiState(
    val phase: ConversationPhase = ConversationPhase.LOADING_FIRST,
    val message: String = "",
    val turn: Int = 0,
    val inputMode: InputMode = InputMode.NONE,
    val options: List<ChatOption> = emptyList(),
    val ui: List<UIComponent> = emptyList(),
    val direction: StyleDirectionDto? = null,
    val selectedIdeaIds: Set<String> = emptySet(),
    val previewComment: String = "",
    val showPreview: Boolean = false,
    val isSendingSelection: Boolean = false,
    val previewError: String? = null,
    val errorMessage: String? = null,
    val lookPhase: LookPhase = LookPhase.HIDDEN,
    val looks: List<LookItem> = emptyList(),
    val lookTimeout: String? = null,
    val showLooks: Boolean = false,
    val shoppingList: List<ShoppingItemDto> = emptyList(),
    val stores: List<StoreDto> = emptyList(),
    val savedTick: Int = 0,
    val locationLabel: String? = null,
    val voiceListening: Boolean = false,
    val voiceTranscript: String = "",
    val voicePending: String? = null,
    val voiceDenied: Boolean = false,
    val voiceError: String? = null,
    val showAsk: Boolean = false,
    val polls: List<LookPoll> = emptyList(),
    val pollError: String? = null,
    val isCreatingPoll: Boolean = false,
) {
    val readyLooks: List<LookItem> get() = looks.filter { it.status == "ready" }
}

class ConversationViewModel(
    app: Application,
    private val sessionId: String,
    private val imageUrl: String,
) : AndroidViewModel(app) {
    private val graph = (app as HechuraApplication).graph
    private val savedLooks: SavedLooksStore = graph.savedLooks
    private val location = LocationService(app)
    private val stylistVoice = StylistVoice(app) { text -> graph.client.fetchTts(sessionId, text) }
    private val speech = EsMxSpeech(app)
    private var voice = VoiceCapture()
    private var voiceTimeout: Job? = null
    private val _state = MutableStateFlow(ConversationUiState())
    val state: StateFlow<ConversationUiState> = _state.asStateFlow()

    private var pollingJob: Job? = null
    private var started = false

    /**
     * One message to the stylist at a time: a double tap, or a second answer
     * while the first is on its way, is ignored instead of sent twice.
     */
    private var requestInFlight = false

    fun start() {
        if (started) return
        started = true
        val recent = graph.recent.current
        if (recent == null || recent.sessionId != sessionId) {
            begin()
            return
        }
        val response = recent.response
        val looks = recent.looks
        _state.value = ConversationUiState(
            phase = ConversationPhase.FINISHED, message = response.message, turn = response.turn,
            direction = recent.direction, selectedIdeaIds = recent.selected, previewComment = recent.comment,
            shoppingList = response.shoppingList.orEmpty(), stores = response.stores.orEmpty(), ui = response.ui.orEmpty(),
            looks = looks?.let(::mergeLooks).orEmpty(),
            lookPhase = if (response.looksGenerating == true) LookPhase.READY else LookPhase.HIDDEN,
        )
        if (response.looksGenerating == true && looks?.allReady != true) startLookPolling()
    }

    fun retry() {
        pollingJob?.cancel()
        pollingJob = null
        _state.value = ConversationUiState()
        begin()
    }

    /** Our screen was accepted. The system dialog's result decides the fix. */
    fun onLocationPermissionResult(granted: Boolean) {
        location.markAsked()
        viewModelScope.launch {
            _state.update { it.copy(phase = ConversationPhase.LOADING_FIRST) }
            if (granted) awaitFix()
            send(ChatRequest(type = "image", imageUrl = imageUrl))
        }
    }

    /** Without a device location the server asks for the area in the conversation. */
    fun skipLocation() {
        send(ChatRequest(type = "image", imageUrl = imageUrl))
    }

    private fun begin() {
        when (locationStart(location.canAsk(), location.isAuthorized())) {
            LocationStart.CONSENT -> _state.update { it.copy(phase = ConversationPhase.LOCATION_CONSENT) }
            LocationStart.FIX_THEN_CHAT -> {
                _state.update { it.copy(phase = ConversationPhase.LOADING_FIRST) }
                viewModelScope.launch {
                    awaitFix()
                    send(ChatRequest(type = "image", imageUrl = imageUrl))
                }
            }
            LocationStart.CHAT_ONLY -> send(ChatRequest(type = "image", imageUrl = imageUrl))
        }
    }

    private suspend fun awaitFix() {
        val fix = location.requestFix() ?: return
        _state.update { it.copy(locationLabel = fix.label) }
        viewModelScope.launch {
            val labeled = location.fillLabel(fix)
            val label = labeled?.label ?: return@launch
            _state.update { it.copy(locationLabel = label) }
        }
    }

    fun selectOption(option: ChatOption) {
        send(ChatRequest(type = "button_response", optionId = option.id))
    }

    fun sendText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        send(ChatRequest(type = "voice_response", transcript = trimmed))
    }

    fun sendUIAction(componentId: String, value: String) {
        send(ChatRequest(type = "ui_action", componentId = componentId, value = value))
    }

    fun sendUIValues(values: Map<String, String>) {
        if (values.isEmpty()) return
        send(ChatRequest(type = "ui_action", values = values))
    }

    fun toggleIdea(id: String) {
        _state.update { current ->
            if (current.isSendingSelection) return@update current
            val next = current.selectedIdeaIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            current.copy(selectedIdeaIds = next)
        }
    }

    fun updateComment(value: String) {
        _state.update { it.copy(previewComment = value) }
    }

    fun openPreview() {
        if (_state.value.direction == null) return
        _state.update { it.copy(showPreview = true) }
    }

    fun closePreview() {
        _state.update { it.copy(showPreview = false) }
    }

    /**
     * Back to the same ideas, with the marks and the comment still there.
     * Does not upload another photo and does not ask the stylist for new ideas.
     */
    fun reviseSelection() {
        _state.update { current ->
            if (!canReviseSelection(current.phase == ConversationPhase.FINISHED, current.direction)) {
                return@update current
            }
            current.copy(showPreview = true, showLooks = false, previewError = null)
        }
    }

    fun sendIdeaSelection(ids: List<String>? = null, comment: String? = null) {
        val current = _state.value
        val chosen = ids ?: current.direction?.ideas.orEmpty().map { it.id }
            .filter { it in current.selectedIdeaIds }
        val text = (comment ?: current.previewComment).trim()
        if ((chosen.isEmpty() && text.isEmpty()) || current.isSendingSelection) return
        send(
            ChatRequest(
                type = "idea_selection",
                selectedIdeas = chosen.takeIf { it.isNotEmpty() },
                text = text.takeIf { it.isNotEmpty() },
            ),
            selecting = true,
        )
    }

    /** A click on "Ver en tienda". The card opens the URL; this only records the click. */
    fun onMerchantLink(productId: String?, link: MerchantLink) {
        graph.analytics.track(
            name = AnalyticsEventName.MERCHANT_LINK_OPENED,
            sessionId = sessionId,
            flowId = sessionId,
            props = merchantLinkProps(productId, link.kind),
        )
    }

    fun openLooks() {
        graph.analytics.trackOnce("looks:$sessionId") {
            val first = _state.value.readyLooks.firstOrNull()
            graph.analytics.track(
                name = AnalyticsEventName.LOOK_VIEWED,
                sessionId = sessionId,
                flowId = sessionId,
                generationId = first?.let { "$sessionId/${it.id}" },
            )
        }
        _state.update { it.copy(showLooks = true, lookPhase = LookPhase.VIEWING) }
    }

    fun openAsk() {
        _state.update { it.copy(showAsk = true, pollError = null) }
        refreshPolls()
    }

    fun closeAsk() {
        _state.update { it.copy(showAsk = false) }
    }

    fun createPoll(lookIds: List<String>) {
        if (lookIds.size != 2 || _state.value.isCreatingPoll) return
        viewModelScope.launch {
            _state.update { it.copy(isCreatingPoll = true, pollError = null) }
            try {
                val poll = graph.client.createPoll(sessionId, lookIds)
                _state.update { current ->
                    current.copy(
                        isCreatingPoll = false,
                        polls = listOf(poll) + current.polls.filterNot { it.id == poll.id },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = if ((error as? HechuraException.Server)?.status == 429) {
                    text(R.string.poll_error_limit)
                } else {
                    text(R.string.poll_error_create)
                }
                _state.update { it.copy(isCreatingPoll = false, pollError = message) }
            }
        }
    }

    fun refreshPolls() {
        viewModelScope.launch {
            runCatching { graph.client.polls(sessionId) }
                .onSuccess { fresh -> _state.update { it.copy(polls = fresh) } }
        }
    }

    fun closeLooks() {
        _state.update { current ->
            val stillWorking = current.looks.any { it.status == "generating" || it.status == "pending" }
            current.copy(
                showLooks = false,
                lookPhase = if (stillWorking) LookPhase.TEASER else LookPhase.READY,
            )
        }
    }

    fun isSaved(look: LookItem): Boolean = savedLooks.isSaved(sessionId, look.name)

    fun saveLook(look: LookItem): Boolean {
        if (look.status != "ready") return false
        val current = _state.value
        savedLooks.add(
            savedLookFromLook(
                sessionId = sessionId,
                look = look,
                shoppingList = current.shoppingList,
                stores = current.stores,
                originalImageUrl = imageUrl,
            ),
        )
        _state.update { it.copy(savedTick = it.savedTick + 1) }
        graph.analytics.track(
            name = AnalyticsEventName.LOOK_SELECTED,
            sessionId = sessionId,
            flowId = sessionId,
            generationId = "$sessionId/${look.id}",
            result = AnalyticsResult.SELECTED,
        )
        return true
    }

    fun pressMic() {
        if (!speech.available()) {
            _state.update { it.copy(voiceError = text(R.string.voice_error)) }
            return
        }
        voiceTimeout?.cancel()
        voice = voice.press()
        publishVoice()
        speech.start(
            onPartial = { partial ->
                voice = voice.partial(partial)
                publishVoice()
            },
            onFinal = { final -> settleVoice(final) },
        )
    }

    fun releaseMic() {
        if (!voice.listening) return
        voice = voice.release()
        publishVoice()
        speech.stop()
        voiceTimeout?.cancel()
        voiceTimeout = viewModelScope.launch {
            delay(STT_FINAL_TIMEOUT_MS)
            if (!voice.finalized) settleVoice(voice.transcript)
        }
    }

    fun retryVoice() {
        voiceTimeout?.cancel()
        voice = voice.retry()
        publishVoice()
    }

    fun confirmVoice() {
        val said = voice.pending?.trim().orEmpty()
        if (said.isEmpty()) return
        voice = VoiceCapture()
        publishVoice()
        sendText(said)
    }

    fun onMicPermissionGranted() {
        if (voice.denied) {
            voice = voice.permissionGranted()
            publishVoice()
        }
    }

    fun denyMic() {
        voice = voice.deniedMic()
        publishVoice()
    }

    fun skipSpeaking() {
        stylistVoice.stop()
    }

    private fun settleVoice(text: String) {
        voiceTimeout?.cancel()
        if (voice.finalized) return
        voice = voice.finalText(text)
        publishVoice()
    }

    private fun publishVoice() {
        _state.update {
            it.copy(
                voiceListening = voice.listening,
                voiceTranscript = voice.transcript,
                voicePending = voice.pending,
                voiceDenied = voice.denied,
                voiceError = null,
            )
        }
    }

    private fun send(request: ChatRequest, selecting: Boolean = false) {
        if (requestInFlight) return
        requestInFlight = true
        val located = request.copy(location = location.fix ?: request.location)
        _state.update { current ->
            val phase = if (current.phase == ConversationPhase.WAITING || current.phase == ConversationPhase.SPEAKING || selecting) {
                ConversationPhase.THINKING
            } else {
                ConversationPhase.LOADING_FIRST
            }
            current.copy(phase = phase, isSendingSelection = selecting, previewError = null)
        }
        stylistVoice.stop()
        viewModelScope.launch {
            try {
                val response = graph.client.chat(sessionId, located)
                // Free before the answer is spoken: he may answer during the voice.
                requestInFlight = false
                apply(response)
            } catch (error: CancellationException) {
                requestInFlight = false
                throw error
            } catch (error: Exception) {
                requestInFlight = false
                val message = error.userFacing(
                    getApplication(),
                    if (selecting) R.string.preview_send_error else R.string.error_generic,
                )
                _state.update { current ->
                    if (selecting) {
                        val hadRecommendation = current.shoppingList.isNotEmpty() ||
                            current.looks.isNotEmpty() ||
                            current.lookPhase != LookPhase.HIDDEN
                        current.copy(
                            phase = if (hadRecommendation) ConversationPhase.FINISHED else ConversationPhase.WAITING,
                            isSendingSelection = false,
                            previewError = message,
                            showPreview = true,
                        )
                    } else {
                        current.copy(
                            phase = ConversationPhase.ERROR,
                            errorMessage = message,
                            isSendingSelection = false,
                        )
                    }
                }
            }
        }
    }

    private suspend fun apply(response: ChatResponse) {
        val preview = response.inputMode == InputMode.PREVIEW
        if (response.isFinal && !response.shoppingList.isNullOrEmpty()) {
            savedLooks.add(
                savedLookFromRecommendation(
                    sessionId = sessionId,
                    summary = response.message,
                    items = response.shoppingList,
                    stores = response.stores.orEmpty(),
                    totalMxn = response.totalMxn ?: 0.0,
                    originalImageUrl = imageUrl,
                    fallbackName = text(R.string.mylooks_default_plan_name),
                ),
            )
        }
        _state.update { current ->
            val memory = rememberSelection(
                current = SelectionMemory(current.direction, current.selectedIdeaIds, current.previewComment),
                preview = preview,
                incoming = response.direction,
            )
            current.copy(
                phase = ConversationPhase.SPEAKING,
                message = response.message,
                turn = response.turn,
                inputMode = response.inputMode,
                options = response.options.orEmpty(),
                ui = response.ui.orEmpty(),
                direction = memory.direction,
                showPreview = preview,
                selectedIdeaIds = memory.selectedIdeaIds,
                previewComment = memory.comment,
                isSendingSelection = false,
                previewError = null,
                shoppingList = response.shoppingList.orEmpty(),
                stores = response.stores.orEmpty(),
            )
        }
        if (response.isFinal && (response.looksGenerating == true || !response.shoppingList.isNullOrEmpty())) {
            val state = _state.value
            graph.recent.save(org.hechura.app.data.RecentRecommendation(sessionId, imageUrl, response,
                state.direction, state.selectedIdeaIds, state.previewComment))
        }
        val line = spokenLine(response.speech, response.message)
        if (line.isNotBlank()) runCatching { stylistVoice.speak(line) }
        if (_state.value.phase != ConversationPhase.SPEAKING) return
        _state.update {
            it.copy(phase = if (response.isFinal) ConversationPhase.FINISHED else ConversationPhase.WAITING)
        }
        if (response.isFinal && response.looksGenerating == true) {
            restartLookPolling()
        }
    }

    /**
     * A revised selection can ask for looks again after the first poll finished.
     * Drop the previous outfits first so the new recommendation replaces them.
     */
    private fun restartLookPolling() {
        pollingJob?.cancel()
        pollingJob = null
        _state.update {
            it.copy(looks = emptyList(), showLooks = false, lookPhase = LookPhase.HIDDEN, lookTimeout = null)
        }
        startLookPolling()
    }

    private fun startLookPolling() {
        if (pollingJob != null) return
        _state.update { it.copy(lookPhase = LookPhase.TEASER, lookTimeout = null) }
        pollingJob = viewModelScope.launch {
            var interval = 4_000L
            var elapsed = 0L
            while (true) {
                try {
                    val response = graph.client.looks(sessionId)
                    graph.recent.current?.takeIf { it.sessionId == sessionId }?.let {
                        graph.recent.save(it.copy(looks = response))
                    }
                    val items = mergeLooks(response)
                    val ready = response.lookResults.count { it.status == "ready" }
                    val allFailed = items.isNotEmpty() && items.all { it.status == "failed" }
                    if (allFailed) {
                        _state.update { it.copy(looks = items, lookPhase = LookPhase.TEASER, showLooks = false) }
                        return@launch
                    }
                    _state.update { current ->
                        val next = if (ready > 0 && current.lookPhase == LookPhase.TEASER) {
                            LookPhase.READY
                        } else {
                            current.lookPhase
                        }
                        current.copy(looks = items, lookPhase = next)
                    }
                    interval = 4_000L
                    if (response.allReady || (items.isNotEmpty() && items.all { it.status == "ready" || it.status == "failed" })) return@launch
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    interval = 8_000L
                }
                elapsed += interval
                val timeout = when {
                    elapsed >= 60_000L -> text(R.string.looks_timeout_retry)
                    elapsed >= 30_000L -> text(R.string.looks_timeout_slow)
                    else -> null
                }
                if (timeout != null) _state.update { it.copy(lookTimeout = timeout) }
                delay(interval)
            }
        }
    }

    private fun text(id: Int) = getApplication<Application>().getString(id)

    override fun onCleared() {
        pollingJob?.cancel()
        voiceTimeout?.cancel()
        stylistVoice.stop()
        speech.destroy()
        super.onCleared()
    }
}
