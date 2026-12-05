package org.hechura.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import org.hechura.app.ui.theme.TexturedBackground

@Composable
fun RootScreen(viewModel: RootViewModel = viewModel()) {
    val saved by viewModel.savedLooks.collectAsState()
    Box(Modifier.fillMaxSize()) {
        when (val route = viewModel.route) {
            Route.Loading -> TexturedBackground { Box(Modifier.fillMaxSize()) }
            is Route.Invite -> InviteScreen(
                rejected = route.rejected,
                checking = viewModel.checkingInvite,
                error = viewModel.inviteError,
                onCodeChange = viewModel::clearInviteError,
                onSubmit = viewModel::submitInvite,
            )
            Route.Consent -> ConsentScreen { viewModel.acceptConsent() }
            is Route.Onboarding -> OnboardingScreen(
                startPage = route.startPage,
                onFinish = viewModel::finishOnboarding,
            )
            Route.Home -> LooksHome(saved, viewModel)
            Route.Camera -> CameraScreen(
                onCapture = viewModel::onPhoto,
                onSaved = viewModel::openSaved,
                showSaved = saved.isNotEmpty(),
                onHelp = viewModel::openHelp,
            )
            Route.Preview -> {
                val photo = viewModel.photo
                if (photo == null) {
                    CameraScreen(viewModel::onPhoto, viewModel::openSaved, saved.isNotEmpty(), viewModel::openHelp)
                } else {
                    PhotoPreviewScreen(
                        photo = photo,
                        uploading = viewModel.uploading,
                        error = viewModel.uploadError,
                        hasUpload = viewModel.hasUpload,
                        onRetake = viewModel::retake,
                        onUse = viewModel::usePhoto,
                    )
                }
            }
            Route.Chat -> {
                val sessionId = viewModel.sessionId
                val imageUrl = viewModel.imageUrl
                if (sessionId != null && imageUrl != null) {
                    ChatRoute(
                        sessionId = sessionId,
                        imageUrl = imageUrl,
                        photo = viewModel.photo,
                        onClose = viewModel::closeChat,
                        onSaved = viewModel::openSaved,
                    )
                } else {
                    CameraScreen(viewModel::onPhoto, viewModel::openSaved, saved.isNotEmpty(), viewModel::openHelp)
                }
            }
            Route.Saved -> SavedLooksScreen(
                looks = saved,
                onClose = viewModel::closeSaved,
                onDelete = viewModel::removeSaved,
                onMerchantLink = viewModel::onMerchantLink,
            )
        }
        if (viewModel.route == Route.Camera && viewModel.canReuseLastPhoto) {
            LastPhotoPrompt(
                onUse = viewModel::useLastPhoto,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        DebugShoppingHost()
    }
}
