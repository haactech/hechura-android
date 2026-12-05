package org.hechura.app.ui

import android.content.Context
import android.util.Size
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import org.hechura.app.R
import org.hechura.app.domain.BodyJoint
import org.hechura.app.domain.CaptureLens
import org.hechura.app.domain.GuideInstruction
import org.hechura.app.domain.JointPoint
import org.hechura.app.domain.PoseSample
import org.hechura.app.domain.PositioningState
import org.hechura.app.domain.availableLens
import org.hechura.app.domain.guideInstruction
import org.hechura.app.domain.mlKitToVision
import org.hechura.app.domain.syntheticNeck
import org.hechura.app.ui.theme.HechuraColors

/**
 * One CameraX bind for the pose guide and the still capture. [setLens] rebinds
 * the same preview when the person switches cameras. The front preview is
 * mirrored, so pose samples are mirrored to match it.
 */
class PoseCameraSession(
    private val context: Context,
    private val previewView: PreviewView,
    private val lifecycleOwner: LifecycleOwner,
    private val imageCapture: ImageCapture,
    private val onFrame: (PoseSample?) -> Unit,
    private val onCameras: (hasFront: Boolean, hasBack: Boolean) -> Unit,
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainExecutor = androidx.core.content.ContextCompat.getMainExecutor(context)
    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build(),
    )
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var analysis: ImageAnalysis? = null
    private var lens = CaptureLens.BACK
    private var bound: CaptureLens? = null
    private var hasFront = false
    private var hasBack = false

    @Volatile
    private var mirrorX = false

    @Volatile
    private var closed = false

    fun start(initial: CaptureLens) {
        lens = initial
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                if (closed) return@addListener
                val opened = runCatching { future.get() }.getOrNull() ?: return@addListener
                provider = opened
                hasFront = runCatching { opened.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
                hasBack = runCatching { opened.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
                onCameras(hasFront, hasBack)
                lens = availableLens(lens, hasFront, hasBack)
                bind()
            },
            mainExecutor,
        )
    }

    fun setLens(next: CaptureLens) {
        lens = availableLens(next, hasFront, hasBack)
        if (provider == null || lens == bound) return
        bind()
    }

    fun close() {
        closed = true
        executor.shutdown()
        detector.close()
    }

    private fun bind() {
        val opened = provider ?: return
        if (closed) return
        val displayRotation = previewView.display?.rotation ?: Surface.ROTATION_0
        imageCapture.targetRotation = displayRotation
        val previewUse = preview ?: Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
            preview = it
        }
        previewUse.targetRotation = displayRotation
        val analysisUse = analysis ?: ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(480, 640), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .build()
            .also { created ->
                created.setAnalyzer(executor) { proxy ->
                    val media = proxy.image
                    if (media == null) {
                        proxy.close()
                        return@setAnalyzer
                    }
                    val rotation = proxy.imageInfo.rotationDegrees
                    val uprightWidth = if (rotation == 90 || rotation == 270) proxy.height else proxy.width
                    val uprightHeight = if (rotation == 90 || rotation == 270) proxy.width else proxy.height
                    val input = InputImage.fromMediaImage(media, rotation)
                    val mirror = mirrorX
                    detector.process(input)
                        .addOnSuccessListener { pose ->
                            onFrame(pose.toSample(uprightWidth.toFloat(), uprightHeight.toFloat(), mirror))
                        }
                        .addOnFailureListener { onFrame(null) }
                        .addOnCompleteListener { proxy.close() }
                }
                analysis = created
            }
        analysisUse.targetRotation = displayRotation
        mirrorX = lens == CaptureLens.FRONT
        val selector = lens.selector()
        val boundOk = runCatching {
            opened.unbindAll()
            opened.bindToLifecycle(lifecycleOwner, selector, previewUse, imageCapture, analysisUse)
        }.isSuccess || runCatching {
            opened.unbindAll()
            opened.bindToLifecycle(lifecycleOwner, selector, previewUse, imageCapture)
        }.isSuccess
        if (boundOk) bound = lens
    }

    private fun CaptureLens.selector(): CameraSelector {
        val facing = if (this == CaptureLens.FRONT) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        return CameraSelector.Builder().requireLensFacing(facing).build()
    }
}

/**
 * ML Kit has no neck landmark. The base of the neck is estimated one third of
 * the way from the shoulder midpoint toward the nose, then flipped into
 * Vision's bottom-up coordinates.
 */
internal fun Pose.toSample(width: Float, height: Float, mirrorX: Boolean = false): PoseSample? {
    if (width <= 0f || height <= 0f || allPoseLandmarks.isEmpty()) return null
    val joints = mutableMapOf<BodyJoint, JointPoint>()
    fun put(type: Int, joint: BodyJoint) {
        val landmark = getPoseLandmark(type) ?: return
        joints[joint] = landmarkPoint(
            landmark.position.x,
            landmark.position.y,
            landmark.inFrameLikelihood,
            width,
            height,
            mirrorX,
        )
    }
    put(PoseLandmark.NOSE, BodyJoint.NOSE)
    put(PoseLandmark.LEFT_SHOULDER, BodyJoint.LEFT_SHOULDER)
    put(PoseLandmark.RIGHT_SHOULDER, BodyJoint.RIGHT_SHOULDER)
    put(PoseLandmark.LEFT_HIP, BodyJoint.LEFT_HIP)
    put(PoseLandmark.RIGHT_HIP, BodyJoint.RIGHT_HIP)
    put(PoseLandmark.LEFT_KNEE, BodyJoint.LEFT_KNEE)
    put(PoseLandmark.RIGHT_KNEE, BodyJoint.RIGHT_KNEE)
    val left = getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
    val right = getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
    if (left != null && right != null) {
        val nose = getPoseLandmark(PoseLandmark.NOSE)
        joints[BodyJoint.NECK] = syntheticNeck(
            leftX = left.position.x,
            leftY = left.position.y,
            leftConfidence = left.inFrameLikelihood,
            rightX = right.position.x,
            rightY = right.position.y,
            rightConfidence = right.inFrameLikelihood,
            noseX = nose?.position?.x,
            noseY = nose?.position?.y,
            width = width,
            height = height,
            mirrorX = mirrorX,
        )
    }
    return PoseSample(joints, width, height)
}

private fun landmarkPoint(
    x: Float,
    y: Float,
    confidence: Float,
    width: Float,
    height: Float,
    mirrorX: Boolean,
): JointPoint = mlKitToVision(x, y, confidence, width, height, mirrorX)

@Composable
fun CameraGuideOverlay(
    state: PositioningState,
    countdownActive: Boolean,
    phoneLevel: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val instruction = guideInstruction(state, countdownActive, phoneLevel)
    val aligned = instruction == GuideInstruction.STAY_STILL || instruction == GuideInstruction.HOLD_STILL
    val ink = when {
        !phoneLevel -> HechuraColors.Warning
        aligned -> HechuraColors.Success
        else -> HechuraColors.TextPrimary
    }
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val figureH = size.height * 0.62f
            val figureW = figureH * 0.45f
            val left = (size.width - figureW) / 2f
            val top = size.height * 0.16f
            drawPath(guideFigure(left, top, figureW, figureH), ink.copy(alpha = if (aligned) 0.9f else 0.55f), style = Stroke(width = 4f))
        }
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 24.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(instruction.stringRes()),
                color = ink,
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(HechuraColors.Bg.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
            if (!countdownActive) {
                Text(
                    stringResource(R.string.camera_hint),
                    color = HechuraColors.TextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val arrow = when (instruction) {
                GuideInstruction.TOO_FAR -> "↓"
                GuideInstruction.TOO_CLOSE -> "↑"
                GuideInstruction.MOVE_RIGHT -> "→"
                GuideInstruction.MOVE_LEFT -> "←"
                else -> null
            }
            if (arrow != null) {
                Text(arrow, color = HechuraColors.TextPrimary, fontSize = 36.sp, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

private fun GuideInstruction.stringRes(): Int = when (this) {
    GuideInstruction.NO_PERSON -> R.string.no_person
    GuideInstruction.TOO_FAR -> R.string.too_far
    GuideInstruction.TOO_CLOSE -> R.string.too_close
    GuideInstruction.MOVE_RIGHT -> R.string.move_right
    GuideInstruction.MOVE_LEFT -> R.string.move_left
    GuideInstruction.STAY_STILL -> R.string.stay_still
    GuideInstruction.HOLD_STILL -> R.string.hold_still
    GuideInstruction.LEVEL_PHONE -> R.string.level_phone
}

private fun guideFigure(left: Float, top: Float, width: Float, height: Float): Path {
    val path = Path()
    val cx = left + width / 2f
    path.moveTo(cx, top + height * 0.02f)
    path.cubicTo(cx + width * 0.22f, top, cx + width * 0.22f, top + height * 0.16f, cx, top + height * 0.18f)
    path.cubicTo(cx - width * 0.22f, top + height * 0.16f, cx - width * 0.22f, top, cx, top + height * 0.02f)
    path.moveTo(cx - width * 0.34f, top + height * 0.28f)
    path.lineTo(cx + width * 0.34f, top + height * 0.28f)
    path.lineTo(cx + width * 0.42f, top + height * 0.62f)
    path.lineTo(cx + width * 0.16f, top + height * 0.62f)
    path.lineTo(cx + width * 0.14f, top + height * 0.98f)
    path.lineTo(cx + width * 0.02f, top + height * 0.98f)
    path.lineTo(cx, top + height * 0.58f)
    path.lineTo(cx - width * 0.02f, top + height * 0.98f)
    path.lineTo(cx - width * 0.14f, top + height * 0.98f)
    path.lineTo(cx - width * 0.16f, top + height * 0.62f)
    path.lineTo(cx - width * 0.42f, top + height * 0.62f)
    path.close()
    return path
}
