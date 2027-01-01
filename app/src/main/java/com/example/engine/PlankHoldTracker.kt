package com.example.engine

import android.os.SystemClock
import com.example.data.BodyLandmark
import com.example.data.JointPoint
import kotlin.math.roundToInt

enum class PlankMode(val label: String) {
    MANUAL("Manual"),
    CAMERA_ASSISTED("Camera")
}

enum class PlankIntegrityStatus(val badge: String, val isHolding: Boolean) {
    IDLE("READY", false),
    MANUAL_RUNNING("HOLDING", true),
    MANUAL_PAUSED("PAUSED", false),
    CAMERA_HOLDING("GOOD FORM", true),
    PAUSED_FRAMING("FRAMING LOST", false),
    PAUSED_HIP_SAG("HIP SAG", false),
    PAUSED_HIP_PIKE("HIP PIKE", false),
    PAUSED_ELBOWS("CHECK ELBOWS", false)
}

data class PlankDiagnostics(
    val mode: PlankMode,
    val status: PlankIntegrityStatus,
    val holdSeconds: Float,
    val accumulatedHoldMs: Long,
    val breakCount: Int,
    val bodyAngleDeg: Float?,
    val elbowAngleDeg: Float?,
    val warningMessage: String?
)

/**
 * Dedicated monotonic isometric hold tracker for Planks.
 *
 * Completely decoupled from cyclic RepCounter oscillation so valid hold time
 * NEVER resets to 0 on brief framing drops or form breaks.
 * Uses an injectable monotonic clock (defaulting to [SystemClock.elapsedRealtime])
 * so JVM unit tests remain deterministic without Android runtime dependencies.
 */
class PlankHoldTracker(
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    var mode: PlankMode = PlankMode.CAMERA_ASSISTED
        private set

    var status: PlankIntegrityStatus = PlankIntegrityStatus.IDLE
        private set

    var accumulatedHoldMs: Long = 0L
        private set

    var breakCount: Int = 0
        private set

    private var activeSegmentStartMs: Long? = null
    private var lastBodyAngleDeg: Float? = null
    private var lastElbowAngleDeg: Float? = null
    private var lastWarning: String? = null
    private var wasHoldingBeforeBreak: Boolean = false

    val holdSeconds: Float
        get() = currentTotalHoldMs() / 1000f

    fun setMode(newMode: PlankMode) {
        if (mode == newMode) return
        // Commit any active hold interval before switching modes without losing seconds.
        commitActiveSegment()
        mode = newMode
        status = if (newMode == PlankMode.MANUAL) {
            if (accumulatedHoldMs > 0L) PlankIntegrityStatus.MANUAL_PAUSED else PlankIntegrityStatus.IDLE
        } else {
            PlankIntegrityStatus.IDLE
        }
        lastWarning = null
    }

    fun startManualHold() {
        if (mode != PlankMode.MANUAL) {
            setMode(PlankMode.MANUAL)
        }
        if (activeSegmentStartMs == null) {
            activeSegmentStartMs = elapsedRealtimeMs()
        }
        status = PlankIntegrityStatus.MANUAL_RUNNING
        lastWarning = null
    }

    fun pauseManualHold() {
        commitActiveSegment()
        if (status == PlankIntegrityStatus.MANUAL_RUNNING || status == PlankIntegrityStatus.CAMERA_HOLDING) {
            breakCount += if (accumulatedHoldMs > 0L) 1 else 0
        }
        status = PlankIntegrityStatus.MANUAL_PAUSED
    }

    fun toggleManualHold() {
        if (status == PlankIntegrityStatus.MANUAL_RUNNING) {
            pauseManualHold()
        } else {
            startManualHold()
        }
    }

    /**
     * Evaluates a camera pose frame strictly for **hold integrity**:
     * - Checks framing (shoulder, elbow, wrist, hip, ankle visible).
     * - Differentiates **hip sag** (hip below shoulder–ankle line) vs **hip pike** (hip raised above line).
     * - Pauses timer cleanly and increments [breakCount] without ever wiping accumulated time.
     */
    fun processCameraFrame(
        shoulder: JointPoint?,
        elbow: JointPoint?,
        wrist: JointPoint?,
        hip: JointPoint?,
        ankle: JointPoint?,
        minAlignDeg: Float = 152f,
        maxElbowDeg: Float = 120f
    ): PlankDiagnostics {
        if (mode == PlankMode.MANUAL) {
            // In manual mode, never let camera gaps override the user's running monotonic timer.
            return snapshot()
        }

        val hasRequiredLandmarks = shoulder != null && elbow != null && wrist != null &&
            hip != null && ankle != null

        if (!hasRequiredLandmarks) {
            handleBreak(PlankIntegrityStatus.PAUSED_FRAMING, "Side view framing lost — hold paused")
            lastBodyAngleDeg = null
            lastElbowAngleDeg = null
            return snapshot()
        }

        val bodyAngle = PoseEngine.angleBetweenPoints(shoulder!!, hip!!, ankle!!)
        val elbowAngle = PoseEngine.angleBetweenPoints(shoulder, elbow!!, wrist!!)
        lastBodyAngleDeg = bodyAngle
        lastElbowAngleDeg = elbowAngle

        // Determine sag vs pike relative to shoulder -> ankle line (Y grows downward in image coords).
        val lineT = ((hip.x - shoulder.x) / ((ankle.x - shoulder.x).takeIf { kotlin.math.abs(it) > 1e-4f } ?: 1f))
            .coerceIn(0f, 1f)
        val expectedHipY = shoulder.y + lineT * (ankle.y - shoulder.y)
        val deviationY = hip.y - expectedHipY // positive = sagging downward, negative = piking upward

        val safeMinAlign = minAlignDeg.coerceIn(135f, 172f)
        val safeMaxElbow = maxElbowDeg.coerceIn(75f, 145f)

        return when {
            bodyAngle < safeMinAlign && deviationY > 0.03f -> {
                handleBreak(PlankIntegrityStatus.PAUSED_HIP_SAG, "Hips sagging — brace core to resume")
                snapshot()
            }
            bodyAngle < safeMinAlign && deviationY < -0.03f -> {
                handleBreak(PlankIntegrityStatus.PAUSED_HIP_PIKE, "Hips too high — lower glutes to level")
                snapshot()
            }
            bodyAngle < safeMinAlign -> {
                handleBreak(PlankIntegrityStatus.PAUSED_HIP_SAG, "Level hips (${bodyAngle.roundToInt()}°) to hold")
                snapshot()
            }
            elbowAngle > safeMaxElbow -> {
                handleBreak(PlankIntegrityStatus.PAUSED_ELBOWS, "Drop onto elbows (<${safeMaxElbow.roundToInt()}°)")
                snapshot()
            }
            else -> {
                if (activeSegmentStartMs == null) {
                    activeSegmentStartMs = elapsedRealtimeMs()
                }
                status = PlankIntegrityStatus.CAMERA_HOLDING
                wasHoldingBeforeBreak = true
                lastWarning = null
                snapshot()
            }
        }
    }

    fun addManualSeconds(seconds: Int) {
        accumulatedHoldMs += seconds.coerceAtLeast(0) * 1000L
        status = PlankIntegrityStatus.MANUAL_PAUSED
    }

    fun pause() {
        commitActiveSegment()
        if (status.isHolding) {
            status = if (mode == PlankMode.MANUAL) PlankIntegrityStatus.MANUAL_PAUSED else PlankIntegrityStatus.IDLE
        }
    }

    fun reset() {
        activeSegmentStartMs = null
        accumulatedHoldMs = 0L
        breakCount = 0
        lastBodyAngleDeg = null
        lastElbowAngleDeg = null
        lastWarning = null
        wasHoldingBeforeBreak = false
        status = PlankIntegrityStatus.IDLE
    }

    fun snapshot(): PlankDiagnostics = PlankDiagnostics(
        mode = mode,
        status = status,
        holdSeconds = holdSeconds,
        accumulatedHoldMs = currentTotalHoldMs(),
        breakCount = breakCount,
        bodyAngleDeg = lastBodyAngleDeg,
        elbowAngleDeg = lastElbowAngleDeg,
        warningMessage = lastWarning
    )

    private fun handleBreak(breakStatus: PlankIntegrityStatus, message: String) {
        commitActiveSegment()
        if (wasHoldingBeforeBreak) {
            breakCount += 1
            wasHoldingBeforeBreak = false
        }
        status = breakStatus
        lastWarning = message
    }

    private fun commitActiveSegment() {
        val start = activeSegmentStartMs ?: return
        val now = elapsedRealtimeMs()
        if (now > start) {
            accumulatedHoldMs += (now - start)
        }
        activeSegmentStartMs = null
    }

    private fun currentTotalHoldMs(): Long {
        val start = activeSegmentStartMs ?: return accumulatedHoldMs
        val now = elapsedRealtimeMs()
        val delta = (now - start).coerceAtLeast(0L)
        return accumulatedHoldMs + delta
    }
}
