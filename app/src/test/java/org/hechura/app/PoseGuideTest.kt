package org.hechura.app

import org.hechura.app.domain.BodyJoint
import org.hechura.app.domain.CaptureCountdown
import org.hechura.app.domain.CountdownSignal
import org.hechura.app.domain.GuideInstruction
import org.hechura.app.domain.JointPoint
import org.hechura.app.domain.OffCenterDirection
import org.hechura.app.domain.PoseSample
import org.hechura.app.domain.PoseTracker
import org.hechura.app.domain.PositioningConfig
import org.hechura.app.domain.PositioningState
import org.hechura.app.domain.classifyPose
import org.hechura.app.domain.guideInstruction
import org.hechura.app.domain.mlKitToVision
import org.hechura.app.domain.syntheticNeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseGuideTest {
    @Test
    fun missingShouldersMeansNobody() {
        val sample = pose(shoulders = false)
        assertEquals(PositioningState.NoPerson, classifyPose(sample).state)
    }

    @Test
    fun hipsMissingMeansTooClose() {
        assertEquals(PositioningState.TooClose, classifyPose(pose(hips = false)).state)
    }

    @Test
    fun aLowNeckMeansTooFar() {
        assertEquals(PositioningState.TooFar, classifyPose(pose(neckY = 0.2f)).state)
    }

    @Test
    fun centeringMatchesTheIosDirections() {
        val leftOfFrame = classifyPose(pose(midX = 0.2f)).state
        val rightOfFrame = classifyPose(pose(midX = 0.8f)).state
        assertEquals(PositioningState.OffCenter(OffCenterDirection.RIGHT), leftOfFrame)
        assertEquals(PositioningState.OffCenter(OffCenterDirection.LEFT), rightOfFrame)
        assertEquals(PositioningState.Aligned, classifyPose(pose()).state)
    }

    @Test
    fun theGuideWaitsForEightAnalyzedFrames() {
        val tracker = PoseTracker()
        repeat(14) { tracker.onCameraFrame(pose(midX = 0.2f)) }
        assertEquals(PositioningState.NoPerson, tracker.confirmed)
        tracker.onCameraFrame(pose(midX = 0.2f))
        tracker.onCameraFrame(pose(midX = 0.2f))
        assertEquals(PositioningState.OffCenter(OffCenterDirection.RIGHT), tracker.confirmed)
    }

    @Test
    fun stillnessConfirmsOnlyAfterTheWindowAndTheHysteresis() {
        val tracker = PoseTracker()
        var sawStill = false
        repeat(80) {
            if (tracker.onCameraFrame(pose()) == PositioningState.StillConfirmed) sawStill = true
        }
        assertTrue(sawStill)
        assertEquals(PositioningState.StillConfirmed, tracker.confirmed)
        assertTrue(tracker.displacement < PositioningConfig.STILLNESS_THRESHOLD_PX)
    }

    @Test
    fun countdownFollowsStillnessAndMovement() {
        val countdown = CaptureCountdown()
        assertEquals(CountdownSignal.STARTED, countdown.onState(PositioningState.StillConfirmed))
        assertEquals(3, countdown.remaining)
        assertEquals(CountdownSignal.NONE, countdown.onState(PositioningState.Aligned))
        assertEquals(CountdownSignal.NONE, countdown.tick())
        assertEquals(2, countdown.remaining)
        assertEquals(CountdownSignal.CANCELLED, countdown.onDisplacement(16f))
        assertEquals(CountdownSignal.STARTED, countdown.onState(PositioningState.StillConfirmed))
        assertEquals(CountdownSignal.CANCELLED, countdown.onState(PositioningState.TooFar))
        assertEquals(CountdownSignal.STARTED, countdown.onState(PositioningState.StillConfirmed))
        assertEquals(CountdownSignal.NONE, countdown.tick())
        assertEquals(CountdownSignal.NONE, countdown.tick())
        assertEquals(CountdownSignal.FIRE, countdown.tick())
        assertEquals(CountdownSignal.NONE, countdown.onState(PositioningState.StillConfirmed))
    }

    @Test
    fun countdownDoesNotStartWhileThePhoneIsTilted() {
        val countdown = CaptureCountdown()
        assertEquals(CountdownSignal.NONE, countdown.onState(PositioningState.StillConfirmed, phoneLevel = false))
        assertEquals(false, countdown.active)
        assertEquals(CountdownSignal.STARTED, countdown.onState(PositioningState.StillConfirmed, phoneLevel = true))
        assertEquals(CountdownSignal.CANCELLED, countdown.onState(PositioningState.StillConfirmed, phoneLevel = false))
        assertEquals(false, countdown.active)
    }

    @Test
    fun instructionsMatchTheCameraCopy() {
        assertEquals(GuideInstruction.HOLD_STILL, guideInstruction(PositioningState.Aligned, countdownActive = true))
        assertEquals(GuideInstruction.MOVE_RIGHT, guideInstruction(PositioningState.OffCenter(OffCenterDirection.LEFT), false))
        assertEquals(GuideInstruction.MOVE_LEFT, guideInstruction(PositioningState.OffCenter(OffCenterDirection.RIGHT), false))
        assertEquals(GuideInstruction.STAY_STILL, guideInstruction(PositioningState.Aligned, false))
        assertEquals(GuideInstruction.NO_PERSON, guideInstruction(PositioningState.NoPerson, false))
        assertEquals(GuideInstruction.LEVEL_PHONE, guideInstruction(PositioningState.StillConfirmed, false, phoneLevel = false))
        assertEquals(GuideInstruction.LEVEL_PHONE, guideInstruction(PositioningState.Aligned, true, phoneLevel = false))
    }

    @Test
    fun mlKitTopLeftBecomesVisionUpAndTheNeckSitsAboveTheShoulders() {
        val top = mlKitToVision(x = 100f, y = 0f, confidence = 1f, width = 200f, height = 400f)
        assertEquals(0.5f, top.x, 0.001f)
        assertEquals(1f, top.y, 0.001f)
        val neck = syntheticNeck(
            leftX = 80f, leftY = 200f, leftConfidence = 0.9f,
            rightX = 120f, rightY = 200f, rightConfidence = 0.8f,
            noseX = 100f, noseY = 80f,
            width = 200f, height = 400f,
        )
        val shoulders = mlKitToVision(100f, 200f, 1f, 200f, 400f)
        assertTrue(neck.y > shoulders.y)
        assertEquals(0.8f, neck.confidence, 0.001f)
    }

    private fun pose(
        shoulders: Boolean = true,
        hips: Boolean = true,
        neckY: Float = 0.75f,
        midX: Float = 0.5f,
    ): PoseSample {
        val joints = mutableMapOf<BodyJoint, JointPoint>()
        if (shoulders) {
            joints[BodyJoint.LEFT_SHOULDER] = JointPoint(midX - 0.1f, 0.7f, 0.9f)
            joints[BodyJoint.RIGHT_SHOULDER] = JointPoint(midX + 0.1f, 0.7f, 0.9f)
            joints[BodyJoint.NECK] = JointPoint(midX, neckY, 0.9f)
            joints[BodyJoint.NOSE] = JointPoint(midX, 0.9f, 0.9f)
        }
        if (hips) {
            joints[BodyJoint.LEFT_HIP] = JointPoint(midX - 0.08f, 0.4f, 0.9f)
            joints[BodyJoint.RIGHT_HIP] = JointPoint(midX + 0.08f, 0.4f, 0.9f)
        }
        return PoseSample(joints, imageWidth = 1080f, imageHeight = 1920f)
    }
}
