package com.example.engine

import com.example.data.BodyLandmark
import com.example.data.CalibrationConfig
import com.example.data.ExerciseType
import com.example.data.JointPoint
import com.example.data.RepPhase
import com.example.data.SkeletonFrame
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Dedicated local pose-math and rep-counting engine.
 * - Pure Kotlin (zero Android runtime dependency) for easy JVM unit testing.
 * - Separates cyclic rep counting (Push-ups, Squats, Sit-ups, Crunches) from
 *   monotonic isometric Plank holds via [PlankHoldTracker].
 */
class PoseEngine(
    initialExercise: ExerciseType = ExerciseType.PUSHUPS,
    initialConfig: CalibrationConfig = CalibrationConfig.defaultFor(initialExercise),
    val plankTracker: PlankHoldTracker = PlankHoldTracker()
) {
    var exercise: ExerciseType = initialExercise
        private set

    var config: CalibrationConfig = initialConfig
        private set

    private val smoothedLandmarks = mutableMapOf<BodyLandmark, JointPoint>()
    private var smoothedPrimaryAngle: Float? = null

    var phase: RepPhase = RepPhase.NO_POSE
        private set
    var repCount: Int = 0
        private set

    val holdSeconds: Float
        get() = plankTracker.holdSeconds

    private var sawPartialDescent: Boolean = false
    private var lastRepCompletionMs: Long = 0L
    private var wasAlignmentBad: Boolean = false

    private var frameCounter = 0
    private var fpsWindowStartMs = 0L
    private var currentFps = 0

    data class EngineResult(
        val snapshot: SkeletonFrame,
        val justCompletedRep: Boolean,
        val newWarningSpoken: String?
    )

    fun configure(exercise: ExerciseType, config: CalibrationConfig, resetCounters: Boolean = false) {
        val exerciseChanged = this.exercise != exercise
        this.exercise = exercise
        this.config = config
        if (exerciseChanged || resetCounters) {
            smoothedLandmarks.clear()
            smoothedPrimaryAngle = null
            sawPartialDescent = false
            wasAlignmentBad = false
            phase = if (exercise.isHoldExercise) RepPhase.PAUSED else RepPhase.UP
            if (resetCounters) {
                repCount = 0
                plankTracker.reset()
            }
        }
    }

    fun updateCalibration(newConfig: CalibrationConfig) {
        this.config = newConfig
    }

    fun resetCounters() {
        repCount = 0
        plankTracker.reset()
        sawPartialDescent = false
        wasAlignmentBad = false
        smoothedPrimaryAngle = null
        phase = if (exercise.isHoldExercise) RepPhase.PAUSED else RepPhase.UP
    }

    fun incrementManualRep() {
        repCount += 1
        phase = RepPhase.REP_COMPLETE
    }

    fun processFrame(
        rawLandmarks: Map<BodyLandmark, JointPoint>,
        timestampMs: Long = System.currentTimeMillis()
    ): EngineResult {
        updateFps(timestampMs)

        val alpha = config.smoothingAlpha.coerceIn(0.1f, 0.95f)
        val minScore = config.minConfidence.coerceIn(0.15f, 0.9f)

        val effectiveMap = mutableMapOf<BodyLandmark, JointPoint>()
        for ((landmark, rawPoint) in rawLandmarks) {
            if (rawPoint.score >= minScore) {
                val prev = smoothedLandmarks[landmark]
                val smoothed = if (prev == null) {
                    rawPoint
                } else {
                    JointPoint(
                        x = alpha * rawPoint.x + (1f - alpha) * prev.x,
                        y = alpha * rawPoint.y + (1f - alpha) * prev.y,
                        score = alpha * rawPoint.score + (1f - alpha) * prev.score
                    )
                }
                smoothedLandmarks[landmark] = smoothed
                effectiveMap[landmark] = smoothed
            } else {
                smoothedLandmarks.remove(landmark)
            }
        }

        val leftScore = sideConfidence(effectiveMap, isLeft = true)
        val rightScore = sideConfidence(effectiveMap, isLeft = false)
        val useLeft = leftScore >= rightScore
        val sideLabel = if (useLeft) "LEFT" else "RIGHT"

        val shoulder = effectiveMap[if (useLeft) BodyLandmark.LEFT_SHOULDER else BodyLandmark.RIGHT_SHOULDER]
        val elbow = effectiveMap[if (useLeft) BodyLandmark.LEFT_ELBOW else BodyLandmark.RIGHT_ELBOW]
        val wrist = effectiveMap[if (useLeft) BodyLandmark.LEFT_WRIST else BodyLandmark.RIGHT_WRIST]
        val hip = effectiveMap[if (useLeft) BodyLandmark.LEFT_HIP else BodyLandmark.RIGHT_HIP]
        val knee = effectiveMap[if (useLeft) BodyLandmark.LEFT_KNEE else BodyLandmark.RIGHT_KNEE]
        val ankle = effectiveMap[if (useLeft) BodyLandmark.LEFT_ANKLE else BodyLandmark.RIGHT_ANKLE]

        val shoulderLm = if (useLeft) BodyLandmark.LEFT_SHOULDER else BodyLandmark.RIGHT_SHOULDER
        val elbowLm = if (useLeft) BodyLandmark.LEFT_ELBOW else BodyLandmark.RIGHT_ELBOW
        val wristLm = if (useLeft) BodyLandmark.LEFT_WRIST else BodyLandmark.RIGHT_WRIST
        val hipLm = if (useLeft) BodyLandmark.LEFT_HIP else BodyLandmark.RIGHT_HIP
        val kneeLm = if (useLeft) BodyLandmark.LEFT_KNEE else BodyLandmark.RIGHT_KNEE
        val ankleLm = if (useLeft) BodyLandmark.LEFT_ANKLE else BodyLandmark.RIGHT_ANKLE

        var warning: String? = null
        var spokenWarning: String? = null
        var justCompletedRep = false
        var isFormGood = true
        var primaryAngleRaw: Float? = null
        var alignmentAngle: Float? = null
        var elbowAngle: Float? = null
        var pivotLm: BodyLandmark? = null
        var activeBones: List<Pair<BodyLandmark, BodyLandmark>> = emptyList()

        when (exercise) {
            ExerciseType.PUSHUPS -> {
                pivotLm = elbowLm
                activeBones = listOf(
                    shoulderLm to elbowLm,
                    elbowLm to wristLm,
                    shoulderLm to hipLm,
                    hipLm to ankleLm
                )
                if (shoulder == null || elbow == null || wrist == null || hip == null || ankle == null) {
                    phase = RepPhase.NO_POSE
                    warning = "Step back — full body not visible"
                    isFormGood = false
                } else {
                    val rawElbow = angleBetweenPoints(shoulder, elbow, wrist)
                    elbowAngle = rawElbow
                    primaryAngleRaw = rawElbow
                    val smoothedElbow = emaAngle(rawElbow, alpha)

                    val bodyAlign = angleBetweenPoints(shoulder, hip, ankle)
                    alignmentAngle = bodyAlign
                    if (bodyAlign < 145f) {
                        warning = "Keep core straight"
                        isFormGood = false
                        if (!wasAlignmentBad) {
                            spokenWarning = "Straighten back"
                            wasAlignmentBad = true
                        }
                    } else {
                        wasAlignmentBad = false
                    }

                    val step = updateStandardRepMachine(smoothedElbow, config.downAngle, config.upAngle, timestampMs)
                    justCompletedRep = step.completedRep
                    if (step.warnGoLower && warning == null) {
                        warning = "Go lower"
                        spokenWarning = "Go lower"
                        isFormGood = false
                    }
                }
            }

            ExerciseType.SQUATS -> {
                pivotLm = kneeLm
                activeBones = listOf(shoulderLm to hipLm, hipLm to kneeLm, kneeLm to ankleLm)
                if (hip == null || knee == null || ankle == null) {
                    phase = RepPhase.NO_POSE
                    warning = "Step back — full body not visible"
                    isFormGood = false
                } else {
                    val rawKnee = angleBetweenPoints(hip, knee, ankle)
                    primaryAngleRaw = rawKnee
                    val smoothedKnee = emaAngle(rawKnee, alpha)
                    if (shoulder != null) alignmentAngle = angleBetweenPoints(shoulder, hip, knee)

                    val step = updateStandardRepMachine(smoothedKnee, config.downAngle, config.upAngle, timestampMs)
                    justCompletedRep = step.completedRep
                    if (step.warnGoLower) {
                        warning = "Go lower"
                        spokenWarning = "Go lower"
                        isFormGood = false
                    }
                }
            }

            ExerciseType.SITUPS -> {
                pivotLm = hipLm
                activeBones = listOf(shoulderLm to hipLm, hipLm to kneeLm, kneeLm to ankleLm)
                if (shoulder == null || hip == null || knee == null) {
                    phase = RepPhase.NO_POSE
                    warning = "Step back — full body not visible"
                    isFormGood = false
                } else {
                    val rawHip = angleBetweenPoints(shoulder, hip, knee)
                    primaryAngleRaw = rawHip
                    val smoothedHip = emaAngle(rawHip, alpha)
                    val step = updateStandardRepMachine(smoothedHip, config.downAngle, config.upAngle, timestampMs)
                    justCompletedRep = step.completedRep
                    if (step.warnGoLower) {
                        warning = "Crunch higher"
                        spokenWarning = "Go higher"
                        isFormGood = false
                    }
                }
            }

            ExerciseType.CRUNCHES -> {
                pivotLm = hipLm
                activeBones = listOf(shoulderLm to hipLm, hipLm to kneeLm)
                if (shoulder == null || hip == null || knee == null) {
                    phase = RepPhase.NO_POSE
                    warning = "Step back — side profile needed"
                    isFormGood = false
                } else {
                    // Crunches: shorter ROM than full sit-ups (shoulder blades lift off floor)
                    val rawHip = angleBetweenPoints(shoulder, hip, knee)
                    primaryAngleRaw = rawHip
                    val smoothedHip = emaAngle(rawHip, alpha)
                    val step = updateStandardRepMachine(smoothedHip, config.downAngle, config.upAngle, timestampMs)
                    justCompletedRep = step.completedRep
                    if (step.warnGoLower) {
                        warning = "Lift shoulder blades"
                        spokenWarning = "Curl higher"
                        isFormGood = false
                    }
                }
            }

            ExerciseType.PLANK -> {
                pivotLm = hipLm
                activeBones = listOf(
                    shoulderLm to elbowLm,
                    elbowLm to wristLm,
                    shoulderLm to hipLm,
                    hipLm to ankleLm
                )
                val diag = plankTracker.processCameraFrame(
                    shoulder = shoulder,
                    elbow = elbow,
                    wrist = wrist,
                    hip = hip,
                    ankle = ankle,
                    minAlignDeg = config.upAngle,
                    maxElbowDeg = config.downAngle
                )
                primaryAngleRaw = diag.bodyAngleDeg
                alignmentAngle = diag.bodyAngleDeg
                elbowAngle = diag.elbowAngleDeg
                diag.bodyAngleDeg?.let { emaAngle(it, alpha) }
                phase = if (diag.status.isHolding) RepPhase.HOLD else RepPhase.PAUSED
                isFormGood = diag.status.isHolding
                warning = diag.warningMessage
                if (!diag.status.isHolding && diag.warningMessage != null && !wasAlignmentBad) {
                    spokenWarning = when (diag.status) {
                        PlankIntegrityStatus.PAUSED_HIP_SAG -> "Lift hips"
                        PlankIntegrityStatus.PAUSED_HIP_PIKE -> "Lower hips"
                        PlankIntegrityStatus.PAUSED_ELBOWS -> "Check elbows"
                        else -> "Adjust camera"
                    }
                    wasAlignmentBad = true
                } else if (diag.status.isHolding) {
                    wasAlignmentBad = false
                }
            }
        }

        val visibleFlag = warning == null || !warning.contains("framing", ignoreCase = true) &&
            !warning.contains("not visible", ignoreCase = true)

        return EngineResult(
            snapshot = SkeletonFrame(
                landmarks = effectiveMap,
                primaryAngleDeg = smoothedPrimaryAngle,
                rawAngleDeg = primaryAngleRaw,
                alignmentAngleDeg = alignmentAngle,
                elbowAngleDeg = elbowAngle,
                pivotLandmark = pivotLm,
                trackedSide = sideLabel,
                activeBones = activeBones,
                phase = phase,
                reps = repCount,
                holdSeconds = plankTracker.holdSeconds,
                warningMessage = warning,
                isBodyVisible = visibleFlag,
                isFormGood = isFormGood,
                fps = currentFps
            ),
            justCompletedRep = justCompletedRep,
            newWarningSpoken = spokenWarning
        )
    }

    private data class MachineStep(val completedRep: Boolean, val warnGoLower: Boolean)

    private fun updateStandardRepMachine(
        angle: Float,
        downThreshold: Float,
        upThreshold: Float,
        timestampMs: Long
    ): MachineStep {
        val midRange = (downThreshold + upThreshold) / 2f
        val startDescentAngle = upThreshold - ((upThreshold - downThreshold) * 0.25f).coerceAtLeast(10f)
        val leaveBottomAngle = downThreshold + ((upThreshold - downThreshold) * 0.20f).coerceAtLeast(8f)

        var completedRep = false
        var warnGoLower = false

        when (phase) {
            RepPhase.NO_POSE, RepPhase.PAUSED, RepPhase.HOLD -> {
                phase = if (angle <= downThreshold) RepPhase.BOTTOM else RepPhase.UP
            }
            RepPhase.REP_COMPLETE -> {
                if (timestampMs - lastRepCompletionMs > 280L) {
                    phase = if (angle < startDescentAngle) RepPhase.DESCENDING else RepPhase.UP
                }
            }
            RepPhase.UP -> {
                if (angle < startDescentAngle) {
                    phase = RepPhase.DESCENDING
                    sawPartialDescent = false
                }
            }
            RepPhase.DESCENDING -> {
                if (angle < midRange) sawPartialDescent = true
                if (angle <= downThreshold) {
                    phase = RepPhase.BOTTOM
                    sawPartialDescent = false
                } else if (angle >= upThreshold) {
                    if (sawPartialDescent) warnGoLower = true
                    sawPartialDescent = false
                    phase = RepPhase.UP
                }
            }
            RepPhase.BOTTOM -> {
                if (angle > leaveBottomAngle) phase = RepPhase.ASCENDING
            }
            RepPhase.ASCENDING -> {
                if (angle >= upThreshold) {
                    repCount += 1
                    phase = RepPhase.REP_COMPLETE
                    lastRepCompletionMs = timestampMs
                    completedRep = true
                } else if (angle <= downThreshold) {
                    phase = RepPhase.BOTTOM
                }
            }
        }
        return MachineStep(completedRep = completedRep, warnGoLower = warnGoLower)
    }

    private fun emaAngle(raw: Float, alpha: Float): Float {
        val prev = smoothedPrimaryAngle
        val next = if (prev == null) raw else alpha * raw + (1f - alpha) * prev
        smoothedPrimaryAngle = next
        return next
    }

    private fun sideConfidence(map: Map<BodyLandmark, JointPoint>, isLeft: Boolean): Float {
        val keys = if (isLeft) {
            listOf(
                BodyLandmark.LEFT_SHOULDER, BodyLandmark.LEFT_ELBOW, BodyLandmark.LEFT_WRIST,
                BodyLandmark.LEFT_HIP, BodyLandmark.LEFT_KNEE, BodyLandmark.LEFT_ANKLE
            )
        } else {
            listOf(
                BodyLandmark.RIGHT_SHOULDER, BodyLandmark.RIGHT_ELBOW, BodyLandmark.RIGHT_WRIST,
                BodyLandmark.RIGHT_HIP, BodyLandmark.RIGHT_KNEE, BodyLandmark.RIGHT_ANKLE
            )
        }
        return keys.sumOf { (map[it]?.score ?: 0f).toDouble() }.toFloat() / keys.size
    }

    private fun updateFps(timestampMs: Long) {
        if (fpsWindowStartMs == 0L) fpsWindowStartMs = timestampMs
        frameCounter += 1
        val elapsed = timestampMs - fpsWindowStartMs
        if (elapsed >= 1000L) {
            currentFps = ((frameCounter * 1000f) / elapsed.toFloat()).roundToInt().coerceIn(0, 120)
            frameCounter = 0
            fpsWindowStartMs = timestampMs
        }
    }

    companion object {
        fun angleBetweenPoints(a: JointPoint, b: JointPoint, c: JointPoint): Float {
            val bax = a.x - b.x
            val bay = a.y - b.y
            val bcx = c.x - b.x
            val bcy = c.y - b.y

            val magBA = hypot(bax.toDouble(), bay.toDouble())
            val magBC = hypot(bcx.toDouble(), bcy.toDouble())
            if (magBA < 1e-6 || magBC < 1e-6) return 0f

            val dot = (bax * bcx + bay * bcy).toDouble()
            val cosTheta = (dot / (magBA * magBC)).coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(cosTheta)).toFloat()
        }

        val FULL_BODY_BONES: List<Pair<BodyLandmark, BodyLandmark>> = listOf(
            BodyLandmark.LEFT_SHOULDER to BodyLandmark.RIGHT_SHOULDER,
            BodyLandmark.LEFT_SHOULDER to BodyLandmark.LEFT_ELBOW,
            BodyLandmark.LEFT_ELBOW to BodyLandmark.LEFT_WRIST,
            BodyLandmark.RIGHT_SHOULDER to BodyLandmark.RIGHT_ELBOW,
            BodyLandmark.RIGHT_ELBOW to BodyLandmark.RIGHT_WRIST,
            BodyLandmark.LEFT_SHOULDER to BodyLandmark.LEFT_HIP,
            BodyLandmark.RIGHT_SHOULDER to BodyLandmark.RIGHT_HIP,
            BodyLandmark.LEFT_HIP to BodyLandmark.RIGHT_HIP,
            BodyLandmark.LEFT_HIP to BodyLandmark.LEFT_KNEE,
            BodyLandmark.LEFT_KNEE to BodyLandmark.LEFT_ANKLE,
            BodyLandmark.RIGHT_HIP to BodyLandmark.RIGHT_KNEE,
            BodyLandmark.RIGHT_KNEE to BodyLandmark.RIGHT_ANKLE
        )
    }
}
