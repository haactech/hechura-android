package org.hechura.app.domain

/**
 * Framing rules copied from the iOS client (`PositioningConfig` and
 * `BodyPoseDetector`). Vision's y grows upward; the camera adapter converts
 * ML Kit's top-left pixels into that space before calling in.
 */
object PositioningConfig {
    const val STILLNESS_WINDOW_FRAMES = 30
    const val STILLNESS_THRESHOLD_PX = 8f
    const val MOVEMENT_CANCEL_THRESHOLD_PX = 15f
    const val SHOULDER_WIDTH_MIN_PX = 160f
    const val SHOULDER_WIDTH_MAX_PX = 240f
    const val CENTER_TOLERANCE = 0.10f
    const val NECK_Y_MIN = 0.40f
    const val JOINT_CONFIDENCE_MIN = 0.2f
    const val STATE_CONFIRMATION_FRAMES = 8
    const val COUNTDOWN_SECONDS = 3
    const val TRACKED_JOINT_COUNT = 6
}

enum class OffCenterDirection { LEFT, RIGHT }

sealed interface PositioningState {
    data object NoPerson : PositioningState
    data object TooClose : PositioningState
    data object TooFar : PositioningState
    data class OffCenter(val direction: OffCenterDirection) : PositioningState
    data object Aligned : PositioningState
    data object StillConfirmed : PositioningState
}

enum class BodyJoint {
    NOSE, NECK, LEFT_SHOULDER, RIGHT_SHOULDER, LEFT_HIP, RIGHT_HIP, LEFT_KNEE, RIGHT_KNEE
}

data class JointPoint(val x: Float, val y: Float, val confidence: Float)

/** Joints in Vision-normalized space: x grows right, y grows up. */
data class PoseSample(
    val joints: Map<BodyJoint, JointPoint>,
    val imageWidth: Float,
    val imageHeight: Float,
)

data class Point(val x: Float, val y: Float)

private val stillnessJoints = listOf(
    BodyJoint.NOSE,
    BodyJoint.NECK,
    BodyJoint.LEFT_SHOULDER,
    BodyJoint.RIGHT_SHOULDER,
    BodyJoint.LEFT_HIP,
    BodyJoint.RIGHT_HIP,
)

/**
 * Priority, same as iOS: shoulders, then a hip, then neck height, then
 * centering. Shoulder-width thresholds are recorded on iOS for debug only;
 * they do not change the state.
 */
fun classifyPose(sample: PoseSample): PoseClassification {
    val conf = PositioningConfig.JOINT_CONFIDENCE_MIN
    fun joint(name: BodyJoint) = sample.joints[name]?.takeIf { it.confidence > conf }
    val left = joint(BodyJoint.LEFT_SHOULDER)
    val right = joint(BodyJoint.RIGHT_SHOULDER)
    if (left == null || right == null) return PoseClassification(PositioningState.NoPerson, null)
    val hipVisible = joint(BodyJoint.LEFT_HIP) != null || joint(BodyJoint.RIGHT_HIP) != null
    if (!hipVisible) return PoseClassification(PositioningState.TooClose, null)
    val neck = joint(BodyJoint.NECK)
    if (neck != null && neck.y < PositioningConfig.NECK_Y_MIN) {
        return PoseClassification(PositioningState.TooFar, null)
    }
    val midX = (left.x + right.x) / 2f
    val centerMin = 0.5f - PositioningConfig.CENTER_TOLERANCE
    val centerMax = 0.5f + PositioningConfig.CENTER_TOLERANCE
    if (midX < centerMin) return PoseClassification(PositioningState.OffCenter(OffCenterDirection.RIGHT), null)
    if (midX > centerMax) return PoseClassification(PositioningState.OffCenter(OffCenterDirection.LEFT), null)
    val pixels = stillnessJoints.map { name ->
        val point = joint(name)
        if (point == null) Point(0f, 0f) else Point(point.x * sample.imageWidth, point.y * sample.imageHeight)
    }
    return PoseClassification(PositioningState.Aligned, pixels)
}

data class PoseClassification(val state: PositioningState, val trackedPixels: List<Point>?)

class StillnessBuffer {
    private val window = PositioningConfig.STILLNESS_WINDOW_FRAMES
    private val joints = PositioningConfig.TRACKED_JOINT_COUNT
    private val samples = Array(joints) { FloatArray(window * 2) }
    private var index = 0
    private var filled = false

    fun reset() {
        index = 0
        filled = false
    }

    fun push(pixels: List<Point>): Stillness {
        for (joint in pixels.indices) {
            samples[joint][index * 2] = pixels[joint].x
            samples[joint][index * 2 + 1] = pixels[joint].y
        }
        index = (index + 1) % window
        if (index == 0) filled = true
        if (!filled) return Stillness(isStill = false, averagePx = 0f)
        var total = 0f
        var valid = 0
        for (joint in pixels.indices) {
            if (pixels[joint].x == 0f && pixels[joint].y == 0f) continue
            var displacement = 0f
            var steps = 0
            for (i in 1 until window) {
                val prev = (index + i - 1) % window
                val curr = (index + i) % window
                val px = samples[joint][prev * 2]
                val py = samples[joint][prev * 2 + 1]
                val cx = samples[joint][curr * 2]
                val cy = samples[joint][curr * 2 + 1]
                if ((px == 0f && py == 0f) || (cx == 0f && cy == 0f)) continue
                val dx = cx - px
                val dy = cy - py
                displacement += kotlin.math.sqrt(dx * dx + dy * dy)
                steps += 1
            }
            if (steps == 0) continue
            total += displacement / (window - 1)
            valid += 1
        }
        if (valid == 0) return Stillness(false, 0f)
        val average = total / valid
        return Stillness(average < PositioningConfig.STILLNESS_THRESHOLD_PX, average)
    }
}

data class Stillness(val isStill: Boolean, val averagePx: Float)

/**
 * One analyzed frame out of every two, then eight agreeing frames before the
 * guide changes. Leaving the aligned states clears the stillness window.
 */
class PoseTracker {
    private var frameCounter = 0
    private val buffer = StillnessBuffer()
    private var candidate: PositioningState = PositioningState.NoPerson
    private var candidateFrames = 0
    var confirmed: PositioningState = PositioningState.NoPerson
        private set
    var displacement: Float = 0f
        private set

    fun reset() {
        frameCounter = 0
        buffer.reset()
        candidate = PositioningState.NoPerson
        candidateFrames = 0
        confirmed = PositioningState.NoPerson
        displacement = 0f
    }

    /** Returns the newly confirmed state, or null when the guide should stay put. */
    fun onCameraFrame(sample: PoseSample?): PositioningState? {
        frameCounter += 1
        if (frameCounter % 2 != 0) return null
        val raw = if (sample == null) {
            displacement = 0f
            PositioningState.NoPerson
        } else {
            val classified = classifyPose(sample)
            val pixels = classified.trackedPixels
            if (pixels == null) {
                displacement = 0f
                classified.state
            } else {
                val still = buffer.push(pixels)
                displacement = still.averagePx
                if (still.isStill) PositioningState.StillConfirmed else PositioningState.Aligned
            }
        }
        if (raw == candidate) {
            candidateFrames += 1
        } else {
            candidate = raw
            candidateFrames = 1
        }
        if (candidateFrames < PositioningConfig.STATE_CONFIRMATION_FRAMES || candidate == confirmed) {
            return null
        }
        val previous = confirmed
        confirmed = candidate
        val wasAligned = previous == PositioningState.Aligned || previous == PositioningState.StillConfirmed
        val isAligned = confirmed == PositioningState.Aligned || confirmed == PositioningState.StillConfirmed
        if (wasAligned && !isAligned) buffer.reset()
        return confirmed
    }
}

enum class CountdownSignal { NONE, STARTED, CANCELLED, FIRE }

class CaptureCountdown(private val seconds: Int = PositioningConfig.COUNTDOWN_SECONDS) {
    var active: Boolean = false
        private set
    var remaining: Int = 0
        private set
    var progress: Float = 0f
        private set
    private var consumed = false

    fun onState(state: PositioningState, phoneLevel: Boolean = true): CountdownSignal {
        if (consumed) return CountdownSignal.NONE
        if (!phoneLevel) return cancel()
        return when (state) {
            PositioningState.StillConfirmed -> if (active) CountdownSignal.NONE else start()
            PositioningState.Aligned -> CountdownSignal.NONE
            else -> cancel()
        }
    }

    fun onDisplacement(px: Float): CountdownSignal {
        if (!active || px <= PositioningConfig.MOVEMENT_CANCEL_THRESHOLD_PX) return CountdownSignal.NONE
        return cancel()
    }

    /** One second elapsed. */
    fun tick(): CountdownSignal {
        if (!active) return CountdownSignal.NONE
        remaining -= 1
        progress = (seconds - remaining).coerceAtLeast(0) / seconds.toFloat()
        if (remaining <= 0) {
            active = false
            consumed = true
            return CountdownSignal.FIRE
        }
        return CountdownSignal.NONE
    }

    fun reset() {
        active = false
        remaining = 0
        progress = 0f
        consumed = false
    }

    private fun start(): CountdownSignal {
        active = true
        remaining = seconds
        progress = 1f / seconds
        return CountdownSignal.STARTED
    }

    private fun cancel(): CountdownSignal {
        if (!active) return CountdownSignal.NONE
        active = false
        remaining = 0
        progress = 0f
        return CountdownSignal.CANCELLED
    }
}

enum class GuideInstruction {
    NO_PERSON, TOO_FAR, TOO_CLOSE, MOVE_RIGHT, MOVE_LEFT, STAY_STILL, HOLD_STILL, LEVEL_PHONE
}

/**
 * ML Kit pixels (origin top-left) into Vision space (y grows up).
 * The front-camera preview is mirrored; [mirrorX] flips the sample so the
 * guide matches what the person sees.
 */
fun mlKitToVision(
    x: Float,
    y: Float,
    confidence: Float,
    width: Float,
    height: Float,
    mirrorX: Boolean = false,
): JointPoint {
    val sx = if (mirrorX) width - x else x
    val nx = (sx / width).coerceIn(0f, 1f)
    val ny = 1f - (y / height).coerceIn(0f, 1f)
    return JointPoint(nx, ny, confidence)
}

/**
 * ML Kit has no neck. Estimate the base of the neck a third of the way from
 * the shoulder midpoint toward the nose, still in pixel space, then convert.
 */
fun syntheticNeck(
    leftX: Float,
    leftY: Float,
    leftConfidence: Float,
    rightX: Float,
    rightY: Float,
    rightConfidence: Float,
    noseX: Float?,
    noseY: Float?,
    width: Float,
    height: Float,
    mirrorX: Boolean = false,
): JointPoint {
    val midX = (leftX + rightX) / 2f
    val midY = (leftY + rightY) / 2f
    val x = if (noseX != null && noseY != null) midX + (noseX - midX) * 0.35f else midX
    val y = if (noseX != null && noseY != null) midY + (noseY - midY) * 0.35f else midY
    return mlKitToVision(x, y, minOf(leftConfidence, rightConfidence), width, height, mirrorX)
}

fun guideInstruction(
    state: PositioningState,
    countdownActive: Boolean,
    phoneLevel: Boolean = true,
): GuideInstruction {
    if (!phoneLevel) return GuideInstruction.LEVEL_PHONE
    if (countdownActive) return GuideInstruction.HOLD_STILL
    return when (state) {
        PositioningState.NoPerson -> GuideInstruction.NO_PERSON
        PositioningState.TooFar -> GuideInstruction.TOO_FAR
        PositioningState.TooClose -> GuideInstruction.TOO_CLOSE
        is PositioningState.OffCenter -> when (state.direction) {
            OffCenterDirection.LEFT -> GuideInstruction.MOVE_RIGHT
            OffCenterDirection.RIGHT -> GuideInstruction.MOVE_LEFT
        }
        PositioningState.Aligned -> GuideInstruction.STAY_STILL
        PositioningState.StillConfirmed -> GuideInstruction.HOLD_STILL
    }
}
