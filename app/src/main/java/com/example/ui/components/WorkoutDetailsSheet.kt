package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseType
import com.example.data.WorkoutPlan
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum
import kotlin.math.roundToInt

/**
 * Dedicated Workout Details sheet keeping Home buttons clean and scannable.
 * Displays sets, target reps/holds, rest intervals, form cues, and a secondary Start CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailsSheet(
    plan: WorkoutPlan,
    onStartWorkout: (WorkoutPlan) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val estimatedMinutes = estimateWorkoutMinutes(plan)
    val distinctExercises = plan.sets.map { it.exercise }.distinct()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WarmCanvas,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AmberBadge(text = plan.templateType.label.uppercase())
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "~$estimatedMinutes min • ${plan.sets.size} set${if (plan.sets.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodyMedium.tnum(),
                            color = InkSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("workout_details_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close details", tint = InkSecondary)
                }
            }

            // Sets Breakdown
            GlassCard(
                backgroundColor = SurfaceWhite,
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "SETS BREAKDOWN",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plan.sets.forEachIndexed { idx, set ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarmCanvasAlt)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceWhite)
                                    .border(1.dp, CardBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium.tnum(),
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = set.exercise.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = set.label,
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = InkSecondary
                                )
                            }
                            if (set.restSecondsAfter > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AmberSoft)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${set.restSecondsAfter}s rest",
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = AmberDeep
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Form Cues
            GlassCard(
                backgroundColor = SurfaceWhite,
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "FORM CUES",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    distinctExercises.forEach { ex ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = ex.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = InkPrimary
                            )
                            Text(
                                text = formCueFor(ex),
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onStartWorkout(plan)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CharcoalHero,
                    contentColor = InkOnDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("workout_details_start_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                Text("Start workout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

fun estimateWorkoutMinutes(plan: WorkoutPlan): Int {
    val totalRestSec = plan.sets.sumOf { it.restSecondsAfter }
    val totalWorkSec = plan.sets.sumOf { set ->
        when {
            set.isTimeLimitMode -> set.targetValue.coerceAtLeast(30)
            set.exercise.isHoldExercise -> set.targetValue.coerceAtLeast(25)
            set.targetValue <= 0 -> 90
            else -> (set.targetValue * 3)
        }
    }
    return ((totalRestSec + totalWorkSec) / 60f).roundToInt().coerceAtLeast(2)
}

private fun formCueFor(exercise: ExerciseType): String = when (exercise) {
    ExerciseType.PUSHUPS -> "Side view. Keep ribs tucked, lower chest near the floor (~90° elbow), press to full lockout."
    ExerciseType.SQUATS -> "Side or 45° angle. Keep heels planted, break parallel at the hips, drive up cleanly."
    ExerciseType.SITUPS -> "Side view with knees bent. Curl full torso upright without yanking your neck; return controlled."
    ExerciseType.CRUNCHES -> "Side view with knees bent and lower back anchored. Lift shoulder blades cleanly and lower with control."
    ExerciseType.PLANK -> "Side view on forearms. Level hips between shoulders and ankles; form breaks pause the timer without zeroing progress."
}
