package org.hechura.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import org.hechura.app.ui.theme.TexturedBackground

@Composable
fun RootScreen(viewModel: RootViewModel = viewModel()) {
    val saved by viewModel.savedLooks.collectAsState()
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
        Route.Camera -> CameraScreen(
            onCapture = viewModel::onPhoto,
            onSaved = viewModel::openSaved,
            showSaved = saved.isNotEmpty(),
        )
        Route.Preview -> {
            val photo = viewModel.photo
            if (photo == null) {
                CameraScreen(viewModel::onPhoto, viewModel::openSaved, saved.isNotEmpty())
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
                CameraScreen(viewModel::onPhoto, viewModel::openSaved, saved.isNotEmpty())
            }
        }
        Route.Saved -> SavedLooksScreen(
            looks = saved,
            onClose = viewModel::closeSaved,
            onDelete = viewModel::removeSaved,
        )
    }
}
