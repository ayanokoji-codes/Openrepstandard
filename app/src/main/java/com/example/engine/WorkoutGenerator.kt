package com.example.engine

import com.example.data.CustomWorkoutRoutine
import com.example.data.ExerciseType
import com.example.data.UserProgress
import com.example.data.WorkoutPlan
import com.example.data.WorkoutSetPlan
import com.example.data.WorkoutTemplateType
import kotlin.math.roundToInt
import kotlin.random.Random

object WorkoutGenerator {

    fun generateSteadySets(exercise: ExerciseType, progress: UserProgress): WorkoutPlan {
        val target = progress.steadySetTargetFor(exercise)
        val unitLabel = if (exercise.isHoldExercise) "${target}s" else "$target reps"
        val sets = (1..4).map { idx ->
            WorkoutSetPlan(
                exercise = exercise,
                targetValue = target,
                restSecondsAfter = if (idx < 4) 60 else 0,
                label = "Set $idx of 4 • $unitLabel"
            )
        }
        return WorkoutPlan(
            title = "${exercise.displayName} Steady Sets",
            templateType = WorkoutTemplateType.STEADY_SETS,
            sets = sets
        )
    }

    fun generateLadder(exercise: ExerciseType): WorkoutPlan {
        val rungs = listOf(1, 2, 3, 4, 3, 2, 1)
        val scale = if (exercise.isHoldExercise) 10 else 1
        val sets = rungs.mapIndexed { idx, rung ->
            val target = rung * scale
            val unitLabel = if (exercise.isHoldExercise) "${target}s" else "$target"
            WorkoutSetPlan(
                exercise = exercise,
                targetValue = target,
                restSecondsAfter = if (idx < rungs.lastIndex) 20 else 0,
                label = "Rung ${idx + 1}/${rungs.size} • $unitLabel"
            )
        }
        return WorkoutPlan(
            title = "${exercise.displayName} Ladder",
            templateType = WorkoutTemplateType.LADDER,
            sets = sets
        )
    }

    fun generateDailyChallenge(progress: UserProgress, seed: Long = System.currentTimeMillis()): WorkoutPlan {
        val rng = Random(seed)
        val picked = ExerciseType.entries.shuffled(rng).take(3)
        val sets = picked.mapIndexed { idx, ex ->
            val baseMax = progress.personalMax[ex] ?: ex.defaultMax
            val target = (baseMax * 0.65f).roundToInt().coerceAtLeast(if (ex.isHoldExercise) 20 else 8)
            val unitLabel = if (ex.isHoldExercise) "${target}s" else "$target reps"
            WorkoutSetPlan(
                exercise = ex,
                targetValue = target,
                restSecondsAfter = if (idx < picked.lastIndex) 35 else 0,
                label = "Circuit ${idx + 1}/3 • $unitLabel"
            )
        }
        return WorkoutPlan(
            title = "Daily Challenge Circuit",
            templateType = WorkoutTemplateType.DAILY_CHALLENGE,
            sets = sets
        )
    }

    fun generateBaselineTest(exercise: ExerciseType): WorkoutPlan {
        return WorkoutPlan(
            title = "${exercise.displayName} 60s Max Test",
            templateType = WorkoutTemplateType.BASELINE_TEST,
            sets = listOf(
                WorkoutSetPlan(
                    exercise = exercise,
                    targetValue = 60,
                    restSecondsAfter = 0,
                    label = if (exercise.isHoldExercise) "Max hold (up to 60s)" else "Max clean reps in 60s",
                    isTimeLimitMode = true
                )
            )
        )
    }

    fun generateFreeCounter(exercise: ExerciseType): WorkoutPlan {
        return WorkoutPlan(
            title = "${exercise.displayName} Free Counter",
            templateType = WorkoutTemplateType.FREE_COUNT,
            sets = listOf(
                WorkoutSetPlan(
                    exercise = exercise,
                    targetValue = 0,
                    restSecondsAfter = 0,
                    label = "Open session • track at your pace"
                )
            )
        )
    }

    fun fromCustomRoutine(routine: CustomWorkoutRoutine): WorkoutPlan {
        val expanded = mutableListOf<WorkoutSetPlan>()
        routine.blocks.forEachIndexed { blockIdx, block ->
            val numSets = block.sets.coerceAtLeast(1)
            val unitLabel = if (block.exercise.isHoldExercise) "${block.targetValue}s" else "${block.targetValue} reps"
            for (s in 1..numSets) {
                expanded += WorkoutSetPlan(
                    exercise = block.exercise,
                    targetValue = block.targetValue.coerceAtLeast(1),
                    restSecondsAfter = block.restSeconds.coerceAtLeast(0),
                    label = "Block ${blockIdx + 1} • Set $s/$numSets • $unitLabel",
                    calibrationOverride = block.calibrationPreset
                )
            }
        }
        if (expanded.isEmpty()) {
            return generateFreeCounter(ExerciseType.PUSHUPS)
        }
        // Zero out rest after the very last set
        val last = expanded.last()
        expanded[expanded.lastIndex] = last.copy(restSecondsAfter = 0)

        return WorkoutPlan(
            title = routine.name,
            templateType = WorkoutTemplateType.CUSTOM,
            sets = expanded
        )
    }
}
