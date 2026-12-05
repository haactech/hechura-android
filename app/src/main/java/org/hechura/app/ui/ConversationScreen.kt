package org.hechura.app.ui

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import org.hechura.app.HechuraApplication
import org.hechura.app.R
import org.hechura.app.domain.mxnAmount
import org.hechura.app.model.InputMode
import org.hechura.app.model.LookItem
import org.hechura.app.model.garmentPlace
import org.hechura.app.model.storeAddress
import org.hechura.app.ui.theme.HechuraChip
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.SecondaryButton
import org.hechura.app.ui.theme.TexturedBackground
import org.hechura.app.ui.theme.ThinkingIndicator

@Composable
fun ChatRoute(
    sessionId: String,
    imageUrl: String,
    photo: Bitmap?,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as HechuraApplication
    val vm: ConversationViewModel = viewModel(
        key = sessionId,
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ConversationViewModel(app, sessionId, imageUrl) as T
            }
        },
    )
    LaunchedEffect(sessionId) { vm.start() }
    ConversationScreen(vm, photo, imageUrl, onClose, onSaved)
}

@Composable
fun ConversationScreen(
    viewModel: ConversationViewModel,
    photo: Bitmap?,
    imageUrl: String,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.onLocationPermissionResult(result.values.any { it })
    }
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.savedTick) {
        if (state.savedTick > 0) {
            toast = context.getString(R.string.mylooks_saved_toast)
            delay(2200)
            toast = null
        }
    }
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.preview_close), tint = HechuraColors.TextPrimary)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.session_title),
                        color = HechuraColors.TextPrimary,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                    val label = state.locationLabel
                    if (!label.isNullOrBlank()) {
                        Text(label, color = HechuraColors.TextTertiary, fontSize = 12.sp, maxLines = 1)
                    }
                }
                Box(Modifier.padding(12.dp))
            }
            when (state.phase) {
                ConversationPhase.LOCATION_CONSENT -> LocationConsentPane(
                    photo = photo,
                    imageUrl = imageUrl,
                    onAllow = {
                        locationPermission.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                        )
                    },
                    onSkip = viewModel::skipLocation,
                    modifier = Modifier.weight(1f),
                )
                ConversationPhase.LOADING_FIRST -> ThinkingIndicator(stringResource(R.string.thinking_first), Modifier.weight(1f))
                ConversationPhase.ERROR -> ErrorPane(state.errorMessage.orEmpty(), viewModel::retry, Modifier.weight(1f))
                ConversationPhase.FINISHED -> FinishedPane(
                    state = state,
                    onSaved = onSaved,
                    onOpenLooks = viewModel::openLooks,
                    onRevise = viewModel::reviseSelection,
                    onMerchantLink = viewModel::onMerchantLink,
                    modifier = Modifier.weight(1f),
                )
                ConversationPhase.THINKING -> {
                    if (photo != null || imageUrl.isNotBlank()) {
                        PhotoThumb(photo, imageUrl, Modifier.padding(horizontal = 16.dp).height(220.dp))
                    }
                    ThinkingIndicator(stringResource(R.string.thinking_next), Modifier.weight(1f))
                }
                ConversationPhase.SPEAKING, ConversationPhase.WAITING -> {
                    val interactive = state.phase == ConversationPhase.WAITING
                    val hasCanvas = state.ui.isNotEmpty()
                    if (photo != null || imageUrl.isNotBlank()) {
                        PhotoThumb(
                            photo,
                            imageUrl,
                            Modifier.padding(horizontal = 16.dp).height(if (hasCanvas) 88.dp else 280.dp),
                        )
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (state.ui.isNotEmpty()) {
                            GenerativeCanvas(
                                components = state.ui,
                                interactive = interactive,
                                onChip = { id, label -> viewModel.selectOption(org.hechura.app.model.ChatOption(id, label)) },
                                onSliderConfirm = viewModel::sendUIAction,
                                onSubmitValues = viewModel::sendUIValues,
                                onMerchantLink = viewModel::onMerchantLink,
                            )
                        } else if (state.message.isNotBlank()) {
                            Text(
                                state.message,
                                color = HechuraColors.TextPrimary,
                                fontSize = 22.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (interactive) {
                            WaitingInput(state, viewModel)
                        } else {
                            SecondaryButton(
                                text = stringResource(R.string.tts_skip),
                                onClick = viewModel::skipSpeaking,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        if (state.showPreview && state.direction != null) {
            StylePreviewSheet(state, viewModel)
        }
        if (state.showLooks) {
            LooksPager(
                looks = listOf(null) + state.readyLooks,
                originalUrl = imageUrl,
                photo = photo,
                isSaved = { look -> viewModel.isSaved(look) },
                onSave = viewModel::saveLook,
                onClose = viewModel::closeLooks,
                onAsk = if (state.readyLooks.size >= 2) viewModel::openAsk else null,
                onRevise = if (state.direction?.ideas?.isNotEmpty() == true) viewModel::reviseSelection else null,
                stores = state.stores,
                products = state.shoppingList.flatMap { it.products },
                onMerchantLink = viewModel::onMerchantLink,
            )
        }
        if (state.showAsk) {
            AskPollScreen(
                looks = state.readyLooks,
                polls = state.polls,
                error = state.pollError,
                creating = state.isCreatingPoll,
                onCreate = viewModel::createPoll,
                onRefresh = viewModel::refreshPolls,
                onClose = viewModel::closeAsk,
            )
        }
        if (toast != null) {
            Text(
                toast!!,
                color = HechuraColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp)
                    .background(HechuraColors.SurfaceRaised, RoundedCornerShape(6.dp))
                    .border(1.dp, HechuraColors.Stroke, RoundedCornerShape(6.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun WaitingInput(state: ConversationUiState, viewModel: ConversationViewModel) {
    when (state.inputMode) {
        InputMode.BUTTONS -> {
            if (state.ui.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    state.options.forEach { option ->
                        HechuraChip(label = option.label, selected = false, onClick = { viewModel.selectOption(option) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        InputMode.VOICE, InputMode.UI -> {
            VoiceAnswer(viewModel)
            TypedAnswer(viewModel::sendText)
        }
        InputMode.PREVIEW -> PrimaryButton(text = stringResource(R.string.preview_open), onClick = viewModel::openPreview)
        InputMode.NONE -> Unit
    }
    val canvasWantsText = state.ui.isNotEmpty() && (
        state.inputMode == InputMode.VOICE ||
            state.inputMode == InputMode.UI ||
            state.ui.any { it.isChipsWithVoice }
        )
    if (canvasWantsText && state.inputMode != InputMode.VOICE && state.inputMode != InputMode.UI) {
        VoiceAnswer(viewModel)
        TypedAnswer(viewModel::sendText)
    }
}

@Composable
private fun VoiceAnswer(viewModel: ConversationViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    fun hasMicPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    var micGranted by remember { mutableStateOf(hasMicPermission()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        micGranted = hasMicPermission()
        if (micGranted) viewModel.onMicPermissionGranted()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (granted) viewModel.onMicPermissionGranted() else viewModel.denyMic()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        when {
            state.voiceDenied && !micGranted -> {
                Text(stringResource(R.string.mic_denied), color = HechuraColors.TextSecondary, textAlign = TextAlign.Center)
                PrimaryButton(text = stringResource(R.string.open_settings), onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                })
            }
            state.voiceError != null -> {
                Text(state.voiceError.orEmpty(), color = HechuraColors.TextSecondary)
                SecondaryButton(text = stringResource(R.string.voice_retry), onClick = viewModel::retryVoice)
            }
            state.voicePending != null -> {
                Text(state.voicePending.orEmpty(), color = HechuraColors.TextPrimary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryButton(text = stringResource(R.string.voice_retry), onClick = viewModel::retryVoice)
                    PrimaryButton(text = stringResource(R.string.voice_send), onClick = viewModel::confirmVoice, modifier = Modifier.weight(1f))
                }
            }
            else -> {
                if (state.voiceListening && state.voiceTranscript.isNotBlank()) {
                    Text(state.voiceTranscript, color = HechuraColors.TextSecondary, textAlign = TextAlign.Center)
                }
                Box(
                    Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(if (state.voiceListening) HechuraColors.Danger.copy(alpha = 0.2f) else HechuraColors.SurfaceRaised)
                        .border(1.dp, if (state.voiceListening) HechuraColors.Danger else HechuraColors.StrokeStrong, CircleShape)
                        .pointerInput(micGranted) {
                            detectTapGestures(
                                onPress = {
                                    if (!micGranted) {
                                        permission.launch(Manifest.permission.RECORD_AUDIO)
                                        tryAwaitRelease()
                                    } else {
                                        viewModel.pressMic()
                                        tryAwaitRelease()
                                        viewModel.releaseMic()
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (state.voiceListening) "●" else "🎤", color = if (state.voiceListening) HechuraColors.Danger else HechuraColors.TextPrimary, fontSize = 28.sp)
                }
                Text(
                    stringResource(if (state.voiceListening) R.string.voice_listening else R.string.voice_hold_hint),
                    color = HechuraColors.TextTertiary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun TypedAnswer(onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(stringResource(R.string.input_type_placeholder), color = HechuraColors.TextTertiary) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = {
                onSend(text)
                text = ""
            }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = HechuraColors.Surface,
                unfocusedContainerColor = HechuraColors.Surface,
                focusedTextColor = HechuraColors.TextPrimary,
                unfocusedTextColor = HechuraColors.TextPrimary,
                cursorColor = HechuraColors.Accent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .border(1.dp, HechuraColors.StrokeStrong, RoundedCornerShape(4.dp)),
        )
        PrimaryButton(
            text = stringResource(R.string.voice_send),
            enabled = text.isNotBlank(),
            onClick = {
                onSend(text)
                text = ""
            },
        )
    }
}

@Composable
internal fun FinishedPane(
    state: ConversationUiState,
    onSaved: () -> Unit,
    onOpenLooks: () -> Unit,
    onRevise: () -> Unit,
    onMerchantLink: (String?, org.hechura.app.domain.MerchantLink) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            if (state.ui.isNotEmpty()) {
                GenerativeCanvas(
                    components = state.ui,
                    interactive = false,
                    onChip = { _, _ -> },
                    onSliderConfirm = { _, _ -> },
                    onSubmitValues = {},
                    onMerchantLink = onMerchantLink,
                )
            } else {
                Text(state.message, color = HechuraColors.TextPrimary, fontSize = 22.sp)
            }
        }
        val hasLooks = state.lookPhase != LookPhase.HIDDEN
        val canRevise = state.direction?.ideas?.isNotEmpty() == true
        if (canRevise || hasLooks || state.shoppingList.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(HechuraColors.Bg)
                    .border(width = 1.dp, color = HechuraColors.Stroke)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canRevise) {
                    Text(
                        stringResource(R.string.preview_revise_hint),
                        color = HechuraColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                    SecondaryButton(
                        text = stringResource(R.string.preview_revise),
                        onClick = onRevise,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (hasLooks) LookIndicator(state, onOpenLooks)
                state.shoppingList.forEach { item ->
                    ShoppingItemLine(
                        item = item,
                        stores = state.stores,
                        onMerchantLink = onMerchantLink,
                    )
                }
                if (state.shoppingList.isNotEmpty()) {
                    if (hasLooks) {
                        SecondaryButton(text = stringResource(R.string.shopping_view), onClick = onSaved, modifier = Modifier.fillMaxWidth())
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.shopping_view),
                            onClick = onSaved,
                            container = HechuraColors.TextPrimary,
                            content = HechuraColors.Bg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LookIndicator(state: ConversationUiState, onOpen: () -> Unit) {
    val ready = state.readyLooks.size
    val total = state.looks.size
    val generating = ready < total || total == 0
    val status = when {
        state.lookTimeout != null && ready == 0 -> state.lookTimeout
        ready == 0 -> stringResource(R.string.looks_preparing)
        generating -> stringResource(R.string.looks_first_ready)
        else -> stringResource(R.string.looks_all_ready)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(if (total > 0) total else 3) { index ->
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(8.dp)
                    .background(if (index < ready) HechuraColors.Accent else HechuraColors.Stroke, RoundedCornerShape(50)),
            )
        }
        Text(status.orEmpty(), color = if (state.lookTimeout != null && ready == 0) HechuraColors.Warning else HechuraColors.TextSecondary, fontSize = 12.sp)
        if (generating) {
            CircularProgressIndicator(
                Modifier.padding(start = 4.dp).height(16.dp),
                color = HechuraColors.TextTertiary,
                strokeWidth = 2.dp,
            )
        }
    }
    if (ready > 0) {
        PrimaryButton(
            text = stringResource(if (ready > 1) R.string.looks_see_many else R.string.looks_see_one),
            onClick = onOpen,
        )
    }
}

@Composable
private fun LocationConsentPane(
    photo: Bitmap?,
    imageUrl: String,
    onAllow: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (photo != null || imageUrl.isNotBlank()) {
            PhotoThumb(photo, imageUrl, Modifier.padding(bottom = 24.dp).height(180.dp))
        }
        Text(
            stringResource(R.string.location_consent_title),
            color = HechuraColors.TextPrimary,
            fontFamily = FontFamily.Serif,
            fontSize = 22.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.location_consent_body),
            color = HechuraColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
        )
        PrimaryButton(text = stringResource(R.string.location_allow), onClick = onAllow)
        SecondaryButton(
            text = stringResource(R.string.location_skip),
            onClick = onSkip,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun ErrorPane(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = HechuraColors.TextSecondary, textAlign = TextAlign.Center)
        PrimaryButton(text = stringResource(R.string.error_retry), onClick = onRetry, modifier = Modifier.padding(top = 20.dp))
    }
}

@Composable
private fun PhotoThumb(photo: Bitmap?, imageUrl: String, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HechuraColors.Surface)
            .border(1.dp, HechuraColors.Stroke, shape),
    ) {
        if (photo != null) {
            Image(photo.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            AsyncImage(model = imageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}
