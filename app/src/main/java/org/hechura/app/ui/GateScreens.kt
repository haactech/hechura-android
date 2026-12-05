package org.hechura.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.hechura.app.domain.CaptureCountdown
import org.hechura.app.domain.CountdownSignal
import org.hechura.app.domain.PoseTracker
import org.hechura.app.domain.PositioningState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import org.hechura.app.R
import org.hechura.app.data.CameraLensStore
import org.hechura.app.data.PhotoConsentStore
import org.hechura.app.domain.CaptureLens
import org.hechura.app.domain.InviteCode
import org.hechura.app.domain.TiltGate
import org.hechura.app.domain.pitchFromVerticalDegrees
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.SecondaryButton
import org.hechura.app.ui.theme.SectionLabel
import org.hechura.app.ui.theme.TexturedBackground

@Composable
fun InviteScreen(
    rejected: Boolean,
    checking: Boolean,
    error: String?,
    onCodeChange: () -> Unit,
    onSubmit: (code: String, consented: Boolean) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var consented by remember { mutableStateOf(false) }
    val context = LocalContext.current
    TexturedBackground {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 32.dp),
        ) {
            Spacer(Modifier.heightIn(min = 32.dp))
            Text("Hechura", color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 34.sp)
            Text(
                stringResource(R.string.invite_title),
                color = HechuraColors.TextPrimary,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                stringResource(R.string.invite_body),
                color = HechuraColors.TextSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
            SectionLabel(
                stringResource(R.string.invite_field_label),
                Modifier.padding(top = 32.dp, bottom = 8.dp),
            )
            TextField(
                value = code,
                onValueChange = { raw ->
                    code = InviteCode.formatted(raw)
                    onCodeChange()
                },
                singleLine = true,
                placeholder = { Text("HECH-XXXX-XXXX", color = HechuraColors.TextTertiary) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 22.sp,
                    color = HechuraColors.TextPrimary,
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = HechuraColors.Surface,
                    unfocusedContainerColor = HechuraColors.Surface,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    cursorColor = HechuraColors.Accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        1.dp,
                        if (error == null && !rejected) HechuraColors.StrokeStrong else HechuraColors.Danger,
                        RoundedCornerShape(8.dp),
                    ),
            )
            val message = error ?: if (rejected) stringResource(R.string.invite_error_rejected) else null
            if (message != null) {
                Text(message, color = HechuraColors.Danger, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
            ConsentToggle(consented) { consented = !consented }
            Text(
                stringResource(R.string.consent_read_notice),
                color = HechuraColors.Accent,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 16.dp)
                    .clickable { openUrl(context, PhotoConsentStore.NOTICE_URL) },
            )
            PrimaryButton(
                text = stringResource(if (checking) R.string.invite_checking else R.string.invite_enter),
                enabled = InviteCode.isComplete(code) && consented && !checking,
                onClick = { onSubmit(code, consented) },
            )
            Text(
                stringResource(R.string.invite_footnote),
                color = HechuraColors.TextTertiary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
    }
}

@Composable
fun ConsentScreen(onAccept: (Boolean) -> Unit) {
    var accepted by remember { mutableStateOf(false) }
    val context = LocalContext.current
    TexturedBackground {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 32.dp),
        ) {
            Spacer(Modifier.heightIn(min = 32.dp))
            Text("Hechura", color = HechuraColors.TextPrimary, fontFamily = FontFamily.Serif, fontSize = 34.sp)
            Text(
                stringResource(R.string.consent_title),
                color = HechuraColors.TextPrimary,
                fontFamily = FontFamily.Serif,
                fontSize = 22.sp,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                stringResource(R.string.consent_body),
                color = HechuraColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(Modifier.weight(1f))
            ConsentToggle(accepted) { accepted = !accepted }
            Text(
                stringResource(R.string.consent_read_notice),
                color = HechuraColors.Accent,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .clickable { openUrl(context, PhotoConsentStore.NOTICE_URL) },
            )
            PrimaryButton(
                text = stringResource(R.string.consent_continue),
                enabled = accepted,
                onClick = { onAccept(true) },
            )
        }
    }
}

@Composable
private fun ConsentToggle(checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .padding(end = 12.dp)
                .size(22.dp)
                .border(1.dp, if (checked) HechuraColors.Accent else HechuraColors.TextSecondary, RoundedCornerShape(4.dp))
                .background(if (checked) HechuraColors.Accent else androidx.compose.ui.graphics.Color.Transparent),
        )
        Text(stringResource(R.string.consent_photo_label), color = HechuraColors.TextPrimary, fontSize = 13.sp)
    }
}

@Composable
fun CameraScreen(onCapture: (Bitmap) -> Unit, onSaved: () -> Unit, showSaved: Boolean, onHelp: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted) launcher.launch(Manifest.permission.CAMERA)
    }
    if (!granted) {
        TexturedBackground {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    stringResource(R.string.camera_permission_title),
                    color = HechuraColors.TextPrimary,
                    fontFamily = FontFamily.Serif,
                    fontSize = 28.sp,
                )
                Text(
                    stringResource(R.string.camera_permission_message),
                    color = HechuraColors.TextSecondary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                )
                PrimaryButton(
                    text = stringResource(R.string.open_settings),
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                )
            }
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val lensStore = remember { CameraLensStore(context) }
    var lens by remember { mutableStateOf(lensStore.current()) }
    var canSwitch by remember { mutableStateOf(false) }
    val tracker = remember { PoseTracker() }
    val countdown = remember { CaptureCountdown() }
    var pose by remember { mutableStateOf<PositioningState>(PositioningState.NoPerson) }
    var displacement by remember { mutableFloatStateOf(0f) }
    var counting by remember { mutableStateOf(false) }
    var countLabel by remember { mutableIntStateOf(0) }
    var phoneLevel by remember { mutableStateOf(true) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(1080, 1920), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .build()
    }
    fun syncCountdown() {
        counting = countdown.active
        countLabel = countdown.remaining
    }
    val shutter = remember { ShutterCue(context) }
    DisposableEffect(shutter) {
        onDispose { shutter.release() }
    }
    val flashAlpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun feedback() {
        shutter.play()
        scope.launch {
            flashAlpha.snapTo(0.92f)
            flashAlpha.animateTo(0f, tween(ShutterCue.FLASH_MS))
        }
    }
    fun capture() {
        feedback()
        val file = File(context.cacheDir, "capture.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        imageCapture.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val decoded = decodeCaptureJpeg(file)
                    file.delete()
                    if (decoded != null) onCapture(decoded)
                }

                override fun onError(exception: ImageCaptureException) {
                    countdown.reset()
                    syncCountdown()
                }
            },
        )
    }
    DisposableEffect(context) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) {
            onDispose { }
        } else {
            val gate = TiltGate()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val pitch = pitchFromVerticalDegrees(event.values[0], event.values[1], event.values[2]) ?: return
                    val level = !gate.onPitch(pitch)
                    if (level != phoneLevel) phoneLevel = level
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { manager.unregisterListener(listener) }
        }
    }
    LaunchedEffect(pose, phoneLevel) {
        when (countdown.onState(pose, phoneLevel = phoneLevel)) {
            CountdownSignal.STARTED, CountdownSignal.CANCELLED -> syncCountdown()
            else -> Unit
        }
    }
    LaunchedEffect(counting) {
        if (!counting) return@LaunchedEffect
        while (countdown.active) {
            delay(1_000)
            if (countdown.tick() == CountdownSignal.FIRE) {
                syncCountdown()
                capture()
                return@LaunchedEffect
            }
            syncCountdown()
        }
    }
    LaunchedEffect(displacement) {
        if (countdown.onDisplacement(displacement) == CountdownSignal.CANCELLED) syncCountdown()
    }
    Box(Modifier.fillMaxSize().background(HechuraColors.Bg)) {
        val poseUpdates = remember { AtomicBoolean(true) }
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).also { previewView ->
                    val session = PoseCameraSession(
                        context = ctx,
                        previewView = previewView,
                        lifecycleOwner = lifecycleOwner,
                        imageCapture = imageCapture,
                        onFrame = { sample ->
                            if (!poseUpdates.get()) return@PoseCameraSession
                            tracker.onCameraFrame(sample)
                            pose = tracker.confirmed
                            displacement = tracker.displacement
                        },
                        onCameras = { front, back -> canSwitch = front && back },
                    )
                    previewView.tag = session
                    session.start(lens)
                }
            },
            update = { previewView ->
                (previewView.tag as? PoseCameraSession)?.setLens(lens)
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { view ->
                poseUpdates.set(false)
                (view.tag as? PoseCameraSession)?.close()
            },
        )
        CameraGuideOverlay(state = pose, countdownActive = counting, phoneLevel = phoneLevel)
        if (showSaved) {
            Text(
                stringResource(R.string.shopping_view),
                color = HechuraColors.TextPrimary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .clickable(onClick = onSaved)
                    .padding(8.dp),
            )
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(HechuraColors.Bg.copy(alpha = 0.6f))
                .border(1.dp, HechuraColors.StrokeStrong, CircleShape)
                .clickable(onClick = onHelp),
            contentAlignment = Alignment.Center,
        ) {
            Text("?", color = HechuraColors.TextPrimary, fontSize = 20.sp)
        }
        if (canSwitch) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 28.dp, bottom = 52.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(HechuraColors.Bg.copy(alpha = 0.6f))
                    .border(1.dp, HechuraColors.StrokeStrong, CircleShape)
                    .clickable {
                        val next = lens.toggled()
                        lensStore.save(next)
                        tracker.reset()
                        countdown.reset()
                        syncCountdown()
                        pose = PositioningState.NoPerson
                        displacement = 0f
                        lens = next
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Cameraswitch,
                    contentDescription = stringResource(
                        if (lens == CaptureLens.FRONT) R.string.camera_switch_to_back else R.string.camera_switch_to_front,
                    ),
                    tint = HechuraColors.TextPrimary,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp)
                .size(82.dp)
                .border(4.dp, if (counting) HechuraColors.Success else HechuraColors.TextPrimary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (counting) {
                Text("$countLabel", color = HechuraColors.TextPrimary, fontSize = 32.sp)
            } else {
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(HechuraColors.TextPrimary)
                        .clickable { capture() },
                )
            }
        }
        if (flashAlpha.value > 0.01f) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flashAlpha.value)))
        }
    }
}

@Composable
fun PhotoPreviewScreen(
    photo: Bitmap,
    uploading: Boolean,
    error: String?,
    hasUpload: Boolean,
    onRetake: () -> Unit,
    onUse: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(HechuraColors.Bg)) {
        Image(
            bitmap = photo.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (error != null) {
                Text(error, color = HechuraColors.TextPrimary, modifier = Modifier.fillMaxWidth())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryButton(text = stringResource(R.string.retake), emphasized = true, onClick = onRetake, enabled = !uploading)
                Box(Modifier.weight(1f)) {
                    if (uploading) {
                        CircularProgressIndicator(color = HechuraColors.OnAccent, modifier = Modifier.align(Alignment.Center))
                    } else {
                        PrimaryButton(
                            text = stringResource(if (hasUpload) R.string.continue_session else R.string.analyze_outfit),
                            onClick = onUse,
                        )
                    }
                }
            }
        }
    }
}

internal fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
