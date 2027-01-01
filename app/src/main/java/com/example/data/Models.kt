package com.example.data

import java.util.UUID
import kotlin.math.roundToInt

enum class ExerciseType(
    val id: String,
    val displayName: String,
    val shortName: String,
    val cameraViewHint: String,
    val isHoldExercise: Boolean,
    val defaultDownThreshold: Float,
    val defaultUpThreshold: Float,
    val defaultMax: Int,
    val xpPerUnit: Int,
    val jointLabel: String
) {
    PUSHUPS(
        id = "pushups",
        displayName = "Push-ups",
        shortName = "PUSH",
        cameraViewHint = "Side view • full body & chest depth",
        isHoldExercise = false,
        defaultDownThreshold = 95f,
        defaultUpThreshold = 155f,
        defaultMax = 20,
        xpPerUnit = 10,
        jointLabel = "Elbow"
    ),
    SQUATS(
        id = "squats",
        displayName = "Squats",
        shortName = "SQUAT",
        cameraViewHint = "Side or 45° • hip crease below knee",
        isHoldExercise = false,
        defaultDownThreshold = 95f,
        defaultUpThreshold = 160f,
        defaultMax = 25,
        xpPerUnit = 8,
        jointLabel = "Knee"
    ),
    SITUPS(
        id = "situps",
        displayName = "Sit-ups",
        shortName = "SITUP",
        cameraViewHint = "Side view • full torso travel",
        isHoldExercise = false,
        defaultDownThreshold = 75f,
        defaultUpThreshold = 135f,
        defaultMax = 25,
        xpPerUnit = 9,
        jointLabel = "Hip"
    ),
    CRUNCHES(
        id = "crunches",
        displayName = "Crunches",
        shortName = "CRUNCH",
        cameraViewHint = "Side view • knees bent, shoulder blades lift",
        isHoldExercise = false,
        defaultDownThreshold = 105f,
        defaultUpThreshold = 148f,
        defaultMax = 30,
        xpPerUnit = 7,
        jointLabel = "Core"
    ),
    PLANK(
        id = "plank",
        displayName = "Plank",
        shortName = "PLANK",
        cameraViewHint = "Side view • unbroken straight body",
        isHoldExercise = true,
        defaultDownThreshold = 120f,
        defaultUpThreshold = 152f,
        defaultMax = 60,
        xpPerUnit = 4,
        jointLabel = "Core"
    );

    companion object {
        fun fromId(id: String): ExerciseType = entries.firstOrNull { it.id == id } ?: PUSHUPS
    }
}

enum class RepPhase(val badge: String) {
    UP("UP"),
    DESCENDING("DOWN"),
    BOTTOM("BOTTOM"),
    ASCENDING("ASCEND"),
    REP_COMPLETE("REP!"),
    HOLD("HOLD"),
    PAUSED("PAUSED"),
    NO_POSE("ALIGN")
}

enum class InputMode(val label: String) {
    LIVE_CAMERA("Live Camera"),
    TEST_VIDEO("Test Video")
}

enum class RankTier(
    val title: String,
    val minXp: Int,
    val nextXp: Int?,
    val code: String
) {
    RECRUIT("Recruit", 0, 500, "R-01"),
    VINDICATOR("Vindicator", 500, 1500, "V-02"),
    VANGUARD("Vanguard", 1500, 3500, "VG-03"),
    CENTURION("Centurion", 3500, 7500, "C-04"),
    TITAN("Titan", 7500, null, "T-05");

    companion object {
        fun fromXp(xp: Int): RankTier = entries.lastOrNull { xp >= it.minXp } ?: RECRUIT
    }
}

enum class WorkoutTemplateType(val label: String, val subtitle: String) {
    STEADY_SETS("Steady Sets", "4 sets at 60% max • 60s rest"),
    LADDER("Ladder", "1-2-3-4-3-2-1 pyramid • 20s rest"),
    DAILY_CHALLENGE("Daily Challenge", "Randomized 3-exercise circuit"),
    BASELINE_TEST("60s Max Test", "Verify PR & unlock new rank"),
    FREE_COUNT("Free Counter", "Open tracking • no set limit"),
    CUSTOM("Custom", "Multi-block custom routine")
}

data class CalibrationConfig(
    val downAngle: Float,
    val upAngle: Float,
    val smoothingAlpha: Float = 0.40f,
    val minConfidence: Float = 0.45f
) {
    companion object {
        fun defaultFor(exercise: ExerciseType): CalibrationConfig = CalibrationConfig(
            downAngle = exercise.defaultDownThreshold,
            upAngle = exercise.defaultUpThreshold,
            smoothingAlpha = 0.40f,
            minConfidence = 0.45f
        )
    }
}

data class CustomWorkoutBlock(
    val id: String = UUID.randomUUID().toString(),
    val exercise: ExerciseType = ExerciseType.PUSHUPS,
    val targetValue: Int = 12,
    val sets: Int = 3,
    val restSeconds: Int = 45,
    val calibrationPreset: CalibrationConfig? = null
)

data class CustomWorkoutRoutine(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val blocks: List<CustomWorkoutBlock> = listOf(CustomWorkoutBlock()),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val totalSetsCount: Int get() = blocks.sumOf { it.sets.coerceAtLeast(1) }
}

data class ShieldAuditEntry(
    val id: String = UUID.randomUUID().toString(),
    val eventType: String, // "shield_earned" or "shield_used"
    val dateKey: String,
    val note: String
)

enum class BodyLandmark {
    NOSE,
    LEFT_SHOULDER, RIGHT_SHOULDER,
    LEFT_ELBOW, RIGHT_ELBOW,
    LEFT_WRIST, RIGHT_WRIST,
    LEFT_HIP, RIGHT_HIP,
    LEFT_KNEE, RIGHT_KNEE,
    LEFT_ANKLE, RIGHT_ANKLE
}

data class JointPoint(
    val x: Float,
    val y: Float,
    val score: Float
)

data class SkeletonFrame(
    val landmarks: Map<BodyLandmark, JointPoint>,
    val primaryAngleDeg: Float?,
    val rawAngleDeg: Float?,
    val alignmentAngleDeg: Float?,
    val elbowAngleDeg: Float?,
    val pivotLandmark: BodyLandmark?,
    val trackedSide: String,
    val activeBones: List<Pair<BodyLandmark, BodyLandmark>>,
    val phase: RepPhase,
    val reps: Int,
    val holdSeconds: Float,
    val warningMessage: String?,
    val isBodyVisible: Boolean,
    val isFormGood: Boolean,
    val fps: Int = 0
) {
    val rejectionReason: String?
        get() = warningMessage
}

data class WorkoutSetPlan(
    val exercise: ExerciseType,
    val targetValue: Int,
    val restSecondsAfter: Int,
    val label: String,
    val isTimeLimitMode: Boolean = false,
    val calibrationOverride: CalibrationConfig? = null
)

data class WorkoutPlan(
    val title: String,
    val templateType: WorkoutTemplateType,
    val sets: List<WorkoutSetPlan>
)

data class WorkoutSessionLog(
    val id: String,
    val timestampMillis: Long,
    val dateKey: String,
    val title: String,
    val templateName: String,
    val exercise: ExerciseType,
    val totalRepsOrSeconds: Int,
    val setsCompleted: Int,
    val xpEarned: Int,
    val isNewPr: Boolean,
    val actualRepsOverride: Int? = null,
    val auditNotes: String = "",
    val isVerified: Boolean = true,
    val rpe: Int? = null,
    val spEarned: Int = xpEarned,
    val multiplierApplied: Float = 1.0f,
    val isAborted: Boolean = false,
    val prDiff: Int = 0
) {
    val effectiveUnits: Int get() = actualRepsOverride ?: totalRepsOrSeconds
}

data class UserProgress(
    val totalXp: Int = 0,
    val totalReps: Int = 0,
    val totalPlankSeconds: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val earnedRestDays: Int = 0,
    val activeWorkoutDates: List<String> = emptyList(),
    val personalMax: Map<ExerciseType, Int> = ExerciseType.entries.associateWith { 0 },
    val sessions: List<WorkoutSessionLog> = emptyList(),
    val voiceMuted: Boolean = false,
    val calibrations: Map<ExerciseType, CalibrationConfig> = ExerciseType.entries.associateWith {
        CalibrationConfig.defaultFor(it)
    },
    val customRoutines: List<CustomWorkoutRoutine> = emptyList(),
    val tempoChimesEnabled: Boolean = true,
    val announceRemainingReps: Boolean = true,
    val verifiedPersonalMax: Map<ExerciseType, Int> = ExerciseType.entries.associateWith { 0 },
    val totalSp: Int = 0,
    val weeklySp: Int = 0,
    val weeklySpWeekKey: String = "",
    val consistencyMultiplier: Float = 1.0f,
    val multiplierFrozen: Boolean = false,
    val consecutiveCleanDays: Int = 0,
    val rewardPerks: List<RewardPerk> = RepStandardRankEngine.DEFAULT_REWARD_PERKS,
    val activeAmbientTint: AmbientTintOption = AmbientTintOption.TIER_AUTO,
    val activeCrestStyle: CrestEngravingStyle = CrestEngravingStyle.MINIMAL,
    val compactDensity: Boolean = false,
    val reducedMotion: Boolean = false,
    // Streak Shields reward system
    val streakShields: Int = 1,
    val maxStreakShields: Int = 3,
    val shieldAuditLog: List<ShieldAuditEntry> = emptyList()
) {
    val rank: RankTier get() = RankTier.fromXp(totalXp)

    val rankProgressFraction: Float
        get() {
            val r = rank
            val next = r.nextXp ?: return 1f
            val span = (next - r.minXp).coerceAtLeast(1)
            return ((totalXp - r.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    val steadySetTargetFor: (ExerciseType) -> Int
        get() = { ex ->
            val max = (personalMax[ex] ?: 0).takeIf { it > 0 } ?: ex.defaultMax
            (max * 0.6f).roundToInt().coerceAtLeast(if (ex.isHoldExercise) 15 else 5)
        }

    val activeDaysCount: Int get() = activeWorkoutDates.size

    fun completedSessionsOnDate(dateKey: String): Int =
        sessions.count { it.dateKey == dateKey && !it.isAborted }

    fun dailyQuestProgress(todayKey: String): Float =
        (completedSessionsOnDate(todayKey).coerceAtLeast(0).toFloat() / 1f).coerceIn(0f, 1f)

    fun bottleneckEvaluation(ladder: List<RankEntry> = RepStandardRankEngine.DEFAULT_LADDER): BottleneckEvaluation =
        RepStandardRankEngine.evaluateBottleneck(verifiedPersonalMax, personalMax, ladder)

    fun modeResultSummary(template: WorkoutTemplateType, exercise: ExerciseType): String {
        val matching = sessions.filter { it.templateName.equals(template.label, ignoreCase = true) }
        return when (template) {
            WorkoutTemplateType.BASELINE_TEST -> {
                val pr = verifiedPersonalMax[exercise] ?: 0
                val unit = if (exercise.isHoldExercise) "s" else " reps"
                if (pr > 0) "Verified: $pr$unit" else "Unverified"
            }
            WorkoutTemplateType.CUSTOM -> {
                val count = customRoutines.size
                if (count == 0) "Build routine" else "$count saved"
            }
            WorkoutTemplateType.DAILY_CHALLENGE -> {
                val last = matching.firstOrNull()
                if (last != null) {
                    val unit = if (last.exercise.isHoldExercise) "s" else " reps"
                    "Last: ${last.effectiveUnits}$unit"
                } else {
                    "3-exercise circuit"
                }
            }
            else -> {
                val exMatch = matching.firstOrNull { it.exercise == exercise } ?: matching.firstOrNull()
                if (exMatch != null) {
                    val unit = if (exMatch.exercise.isHoldExercise) "s" else " reps"
                    "Last: ${exMatch.effectiveUnits}$unit"
                } else {
                    val best = personalMax[exercise] ?: 0
                    val unit = if (exercise.isHoldExercise) "s" else " reps"
                    if (best > 0) "Best: $best$unit" else "Ready"
                }
            }
        }
    }

    val daysUntilNextRestDay: Int
        get() {
            val mod = activeWorkoutDates.size % 5
            return if (mod == 0 && activeWorkoutDates.isNotEmpty()) 0 else 5 - mod
        }

    val daysUntilNextShield: Int
        get() {
            val mod = activeWorkoutDates.size % 7
            return if (mod == 0 && activeWorkoutDates.isNotEmpty()) 0 else 7 - mod
        }
}
