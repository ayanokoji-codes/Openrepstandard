package com.example

import com.example.data.BodyLandmark
import com.example.data.CalibrationConfig
import com.example.data.ExerciseType
import com.example.data.JointPoint
import com.example.data.RepPhase
import com.example.engine.PlankHoldTracker
import com.example.engine.PlankIntegrityStatus
import com.example.engine.PlankMode
import com.example.engine.PoseEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseEngineTest {

    @Test
    fun angleBetweenPoints_returnsExactRightAndStraightAngles() {
        val right = PoseEngine.angleBetweenPoints(
            JointPoint(0f, 1f, 1f),
            JointPoint(0f, 0f, 1f),
            JointPoint(1f, 0f, 1f)
        )
        assertEquals(90f, right, 0.01f)

        val straight = PoseEngine.angleBetweenPoints(
            JointPoint(0f, 0f, 1f),
            JointPoint(0.5f, 0f, 1f),
            JointPoint(1f, 0f, 1f)
        )
        assertEquals(180f, straight, 0.01f)
    }

    @Test
    fun pushupStateMachine_countsFullRepAndIgnoresPartialBounce() {
        val engine = PoseEngine(
            initialExercise = ExerciseType.PUSHUPS,
            initialConfig = CalibrationConfig(downAngle = 95f, upAngle = 155f, smoothingAlpha = 1.0f, minConfidence = 0.45f)
        )

        val up = buildPushupPose(elbowAngleDeg = 170f, hipStraight = true)
        engine.processFrame(up, 0L)
        assertEquals(0, engine.repCount)
        assertEquals(RepPhase.UP, engine.phase)

        val partial = buildPushupPose(elbowAngleDeg = 120f, hipStraight = true)
        engine.processFrame(partial, 150L)
        val partialReturn = engine.processFrame(up, 300L)
        assertEquals(0, engine.repCount)
        assertFalse(partialReturn.justCompletedRep)

        val bottom = buildPushupPose(elbowAngleDeg = 80f, hipStraight = true)
        engine.processFrame(partial, 450L)
        engine.processFrame(bottom, 600L)
        assertEquals(RepPhase.BOTTOM, engine.phase)
        engine.processFrame(partial, 750L)
        val completed = engine.processFrame(up, 900L)
        assertTrue(completed.justCompletedRep)
        assertEquals(1, engine.repCount)
    }

    @Test
    fun plankHoldTracker_preservesTimeOnSagAndPikeBreaks() {
        var fakeClockMs = 1000L
        val tracker = PlankHoldTracker(elapsedRealtimeMs = { fakeClockMs })
        val engine = PoseEngine(
            initialExercise = ExerciseType.PLANK,
            initialConfig = CalibrationConfig(downAngle = 115f, upAngle = 155f, smoothingAlpha = 1.0f, minConfidence = 0.45f),
            plankTracker = tracker
        )

        val goodPlank = mapOf(
            BodyLandmark.LEFT_SHOULDER to JointPoint(0.2f, 0.4f, 0.9f),
            BodyLandmark.LEFT_ELBOW to JointPoint(0.2f, 0.6f, 0.9f),
            BodyLandmark.LEFT_WRIST to JointPoint(0.35f, 0.6f, 0.9f),
            BodyLandmark.LEFT_HIP to JointPoint(0.5f, 0.42f, 0.9f),
            BodyLandmark.LEFT_KNEE to JointPoint(0.65f, 0.44f, 0.9f),
            BodyLandmark.LEFT_ANKLE to JointPoint(0.8f, 0.46f, 0.9f)
        )

        engine.processFrame(goodPlank, fakeClockMs)
        fakeClockMs = 1200L
        val tick = engine.processFrame(goodPlank, fakeClockMs)
        assertEquals(RepPhase.HOLD, tick.snapshot.phase)
        assertEquals(PlankIntegrityStatus.CAMERA_HOLDING, tracker.status)
        assertEquals(0.2f, tick.snapshot.holdSeconds, 0.01f)

        // Hip sag pauses timer and increments break count WITHOUT zeroing holdSeconds
        fakeClockMs = 1400L
        val saggingPlank = goodPlank + (BodyLandmark.LEFT_HIP to JointPoint(0.5f, 0.68f, 0.9f))
        val paused = engine.processFrame(saggingPlank, fakeClockMs)
        assertEquals(RepPhase.PAUSED, paused.snapshot.phase)
        assertEquals(PlankIntegrityStatus.PAUSED_HIP_SAG, tracker.status)
        assertEquals(1, tracker.breakCount)
        assertEquals(0.4f, paused.snapshot.holdSeconds, 0.01f)

        // Resume good form then test hip pike
        fakeClockMs = 1800L
        engine.processFrame(goodPlank, fakeClockMs)
        fakeClockMs = 2300L
        val pikedPlank = goodPlank + (BodyLandmark.LEFT_HIP to JointPoint(0.5f, 0.16f, 0.9f))
        engine.processFrame(pikedPlank, fakeClockMs)
        assertEquals(PlankIntegrityStatus.PAUSED_HIP_PIKE, tracker.status)
        assertEquals(2, tracker.breakCount)
        assertEquals(0.9f, tracker.holdSeconds, 0.01f)
    }

    @Test
    fun plankHoldTracker_manualModeSurvivesCameraGaps() {
        var fakeClockMs = 5000L
        val tracker = PlankHoldTracker(elapsedRealtimeMs = { fakeClockMs })
        tracker.setMode(PlankMode.MANUAL)
        tracker.startManualHold()

        fakeClockMs = 10000L
        // Missing landmarks in manual mode must NEVER pause or reset timer
        val diag = tracker.processCameraFrame(null, null, null, null, null)
        assertEquals(PlankIntegrityStatus.MANUAL_RUNNING, diag.status)
        assertEquals(5.0f, diag.holdSeconds, 0.01f)
    }

    @Test
    fun lowConfidence_triggersStepBackWarning() {
        val engine = PoseEngine(ExerciseType.PUSHUPS)
        val lowConfidence = mapOf(
            BodyLandmark.LEFT_SHOULDER to JointPoint(0.2f, 0.4f, 0.2f),
            BodyLandmark.LEFT_ELBOW to JointPoint(0.2f, 0.6f, 0.1f)
        )
        val res = engine.processFrame(lowConfidence, 1000L)
        assertFalse(res.snapshot.isBodyVisible)
        assertEquals("Step back — full body not visible", res.snapshot.warningMessage)
    }

    private fun buildPushupPose(elbowAngleDeg: Float, hipStraight: Boolean): Map<BodyLandmark, JointPoint> {
        val wrist = JointPoint(0.3f, 0.6f, 0.95f)
        val elbow = JointPoint(0.2f, 0.6f, 0.95f)
        val rad = Math.toRadians(elbowAngleDeg.toDouble())
        val shoulder = JointPoint(
            x = elbow.x + (Math.cos(rad) * 0.2).toFloat(),
            y = elbow.y - (Math.sin(rad) * 0.2).toFloat(),
            score = 0.95f
        )
        val hipY = if (hipStraight) shoulder.y else shoulder.y + 0.35f
        return mapOf(
            BodyLandmark.LEFT_SHOULDER to shoulder,
            BodyLandmark.LEFT_ELBOW to elbow,
            BodyLandmark.LEFT_WRIST to wrist,
            BodyLandmark.LEFT_HIP to JointPoint(shoulder.x + 0.3f, hipY, 0.95f),
            BodyLandmark.LEFT_KNEE to JointPoint(shoulder.x + 0.45f, shoulder.y, 0.95f),
            BodyLandmark.LEFT_ANKLE to JointPoint(shoulder.x + 0.6f, shoulder.y, 0.95f)
        )
    }
}
