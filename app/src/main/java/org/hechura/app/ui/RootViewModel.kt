package org.hechura.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.hechura.app.HechuraApplication
import org.hechura.app.R
import org.hechura.app.data.HechuraException
import org.hechura.app.data.OnboardingStore
import org.hechura.app.domain.AnalyticsEventName
import org.hechura.app.domain.AnalyticsResult
import org.hechura.app.domain.MerchantLink
import org.hechura.app.domain.merchantLinkProps
import org.hechura.app.domain.AnalyticsStep
import org.hechura.app.domain.analyticsErrorReason
import org.hechura.app.domain.InviteCode
import org.hechura.app.domain.onboardingStartPage
import org.hechura.app.domain.InviteOutcome
import org.hechura.app.model.SavedLook

sealed interface Route {
    data object Loading : Route
    data class Invite(val rejected: Boolean) : Route
    data object Consent : Route
    data class Onboarding(val startPage: Int, val fromHelp: Boolean) : Route
    data object Home : Route
    data object Camera : Route
    data object Preview : Route
    data object Chat : Route
    data object Saved : Route
}

class RootViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = (app as HechuraApplication).graph
    private val onboarding = OnboardingStore(app)
    val savedLooks: StateFlow<List<SavedLook>> = graph.savedLooks.looks

    var route by mutableStateOf<Route>(Route.Loading)
        private set
    var photo by mutableStateOf<Bitmap?>(null)
        private set
    var sessionId by mutableStateOf<String?>(null)
        private set
    var imageUrl by mutableStateOf<String?>(null)
        private set
    var uploading by mutableStateOf(false)
        private set
    var uploadError by mutableStateOf<String?>(null)
        private set
    var checkingInvite by mutableStateOf(false)
        private set
    var inviteError by mutableStateOf<String?>(null)
        private set
    var canReuseLastPhoto by mutableStateOf(graph.lastPhoto.available())
        private set

    val recommendations = graph.recent.updates
    private val recent get() = recommendations.value
    private var savedReturn: Route = Route.Camera
    val hasUpload: Boolean get() = sessionId != null && imageUrl != null

    init {
        route = when {
            graph.inviteStore.current() != null && graph.consentStore.isGiven() -> cameraOrOnboarding()
            graph.inviteStore.current() != null -> Route.Consent
            else -> Route.Invite(rejected = false)
        }
        viewModelScope.launch {
            graph.unauthorizedEvents.collect {
                sessionId = null
                imageUrl = null
                route = Route.Invite(rejected = true)
            }
        }
    }

    fun submitInvite(raw: String, consented: Boolean) {
        if (!InviteCode.isComplete(raw) || !consented || checkingInvite) return
        viewModelScope.launch {
            checkingInvite = true
            inviteError = null
            when (graph.client.verifyInvite(raw)) {
                InviteOutcome.VALID -> {
                    graph.inviteStore.save(raw)
                    graph.consentStore.give()
                    route = cameraOrOnboarding()
                }
                InviteOutcome.INVALID -> inviteError = text(R.string.invite_error_invalid)
                InviteOutcome.UNREACHABLE -> inviteError = text(R.string.invite_error_unreachable)
            }
            checkingInvite = false
        }
    }

    fun clearInviteError() {
        inviteError = null
    }

    fun acceptConsent() {
        graph.consentStore.give()
        route = cameraOrOnboarding()
    }

    fun openHelp() {
        route = Route.Onboarding(onboardingStartPage(fromHelp = true), fromHelp = true)
    }

    fun finishOnboarding() {
        onboarding.markSeen()
        route = Route.Camera
    }

    private fun cameraOrOnboarding(): Route =
        when {
            !onboarding.hasSeen() -> Route.Onboarding(onboardingStartPage(fromHelp = false), fromHelp = false)
            graph.savedLooks.hasLooks || recent != null -> Route.Home
            else -> Route.Camera
        }

    fun newLook() = retake()

    fun resumeRecommendation() {
        val last = recent ?: return
        photo = null
        sessionId = last.sessionId
        imageUrl = last.imageUrl
        route = Route.Chat
    }

    fun togglePurchase(lookId: String, productId: String) = graph.savedLooks.togglePurchased(lookId, productId)


    fun onPhoto(bitmap: Bitmap) {
        photo = bitmap
        sessionId = null
        imageUrl = null
        uploadError = null
        route = Route.Preview
    }

    fun retake() {
        photo = null
        sessionId = null
        imageUrl = null
        uploadError = null
        canReuseLastPhoto = graph.lastPhoto.available()
        route = Route.Camera
    }

    /** One tap: a new session from the photo already on this phone. No camera. */
    fun useLastPhoto() {
        val jpeg = graph.lastPhoto.load()
        val bitmap = jpeg?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        if (bitmap == null) {
            canReuseLastPhoto = false
            return
        }
        photo = bitmap
        sessionId = null
        imageUrl = null
        uploadError = null
        route = Route.Preview
        usePhoto()
    }

    fun usePhoto() {
        val bitmap = photo ?: return
        if (hasUpload) {
            route = Route.Chat
            return
        }
        viewModelScope.launch {
            uploading = true
            uploadError = null
            try {
                val jpeg = bitmap.toJpeg()
                graph.lastPhoto.save(jpeg)
                canReuseLastPhoto = true
                val id = UUID.randomUUID().toString()
                val response = graph.client.uploadImage(id, jpeg)
                sessionId = response.sessionId
                imageUrl = response.url
                graph.analytics.trackOnce("session:${response.sessionId}") {
                    graph.analytics.track(
                        name = AnalyticsEventName.SESSION_STARTED,
                        sessionId = response.sessionId,
                        flowId = response.sessionId,
                    )
                }
                graph.analytics.track(
                    name = AnalyticsEventName.STEP_COMPLETED,
                    sessionId = response.sessionId,
                    flowId = response.sessionId,
                    step = AnalyticsStep.PHOTO_UPLOAD,
                    result = AnalyticsResult.SUCCESS,
                )
                route = Route.Chat
            } catch (error: Exception) {
                graph.analytics.track(
                    name = AnalyticsEventName.STEP_COMPLETED,
                    step = AnalyticsStep.PHOTO_UPLOAD,
                    result = AnalyticsResult.ERROR,
                    errorReason = analyticsErrorReason(error),
                )
                uploadError = error.userFacing(getApplication(), R.string.upload_failed)
            } finally {
                uploading = false
            }
        }
    }

    fun closeChat() {
        route = if (recent != null || graph.savedLooks.hasLooks) Route.Home else Route.Preview
    }

    fun openSaved() {
        savedReturn = route
        route = Route.Saved
    }

    fun closeSaved() {
        route = savedReturn
    }

    fun removeSaved(id: String) {
        graph.savedLooks.remove(id)
    }

    /** A click on "Ver en tienda" from a saved look. */
    fun onMerchantLink(sessionId: String?, productId: String?, link: MerchantLink) {
        graph.analytics.track(
            name = AnalyticsEventName.MERCHANT_LINK_OPENED,
            sessionId = sessionId,
            flowId = sessionId,
            props = merchantLinkProps(productId, link.kind),
        )
    }

    private fun text(id: Int) = getApplication<Application>().getString(id)

    private fun Bitmap.toJpeg(quality: Int = 85): ByteArray {
        val stream = ByteArrayOutputStream()
        if (!compress(Bitmap.CompressFormat.JPEG, quality, stream)) {
            throw HechuraException.Encoding()
        }
        return stream.toByteArray()
    }
}
