package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CalibrationConfig
import com.example.data.DrinkEntry
import com.example.data.ExerciseType
import com.example.data.RepPhase
import com.example.data.RepStandardRankEngine
import com.example.data.SkeletonFrame
import com.example.data.UserProgress
import com.example.data.WorkoutPlan
import com.example.data.WorkoutTemplateType
import com.example.engine.WorkoutGenerator
import com.example.ui.components.CalibrationSheet
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum

/**
 * Program tab hosting both Workouts (5 exercises including Crunches) and Drinks
 * via a clean top segmented switch, with no explanatory subtitles under mode/tab labels.
 */
@Composable
fun TrainScreen(
    selectedExercise: ExerciseType,
    progress: UserProgress,
    showDrinksSubTab: Boolean,
    drinkEntries: List<DrinkEntry>,
    onSetProgramDrinksMode: (Boolean) -> Unit,
    onSelectExercise: (ExerciseType) -> Unit,
    onStartWorkout: (WorkoutPlan) -> Unit,
    onOpenWorkoutDetails: (WorkoutPlan) -> Unit,
    onOpenQuickLog: () -> Unit,
    onOpenCustomBuilder: () -> Unit,
    onUpdateCalibration: (ExerciseType, CalibrationConfig) -> Unit,
    onResetCalibration: (ExerciseType) -> Unit,
    onAddDrink: (DrinkEntry) -> Unit,
    onRemoveDrink: (String) -> Unit,
    onExportDrinksCsv: () -> String,
    onExportDrinksJson: () -> String,
    onStatusMessage: (String) -> Unit
) {
    var showCalibration by remember { mutableStateOf(false) }
    val cal = progress.calibrations[selectedExercise] ?: CalibrationConfig.defaultFor(selectedExercise)
    val verifiedPr = progress.verifiedPersonalMax[selectedExercise] ?: 0
    val overallPr = progress.personalMax[selectedExercise] ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCanvas)
            .statusBarsPadding()
    ) {
        // Header + clean segmented switch (Workouts | Drinks)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Program",
                    style = MaterialTheme.typography.headlineLarge,
                    color = InkPrimary
                )
                if (!showDrinksSubTab) {
                    OutlinedButton(
                        onClick = { showCalibration = true },
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("train_calibration_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Tune thresholds", tint = InkPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WarmCanvasAlt)
                    .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to "Workouts", true to "Drinks").forEach { (isDrinks, label) ->
                    val selected = showDrinksSubTab == isDrinks
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) CharcoalHero else Color.Transparent)
                            .clickable { onSetProgramDrinksMode(isDrinks) }
                            .testTag(if (isDrinks) "program_tab_drinks" else "program_tab_workouts"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) InkOnDark else InkSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (showDrinksSubTab) {
            DrinksScreen(
                entries = drinkEntries,
                onAddDrink = onAddDrink,
                onRemoveDrink = onRemoveDrink,
                onExportCsv = onExportDrinksCsv,
                onExportJson = onExportDrinksJson,
                onStatusMessage = onStatusMessage,
                reducedMotion = progress.reducedMotion,
                embeddedInProgram = true,
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick Manual / Offline Logger CTA
            item {
                GlassCard(
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quick Log", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            Text("Offline entry • unverified", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                        Button(
                            onClick = onOpenQuickLog,
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("train_quick_log_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                            Text("Log", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Scrollable 5-Exercise Picker (Push-ups, Squats, Sit-ups, Crunches, Plank)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExerciseType.entries.forEach { ex ->
                        val selected = ex == selectedExercise
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectExercise(ex) },
                            label = {
                                Text(
                                    ex.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("train_ex_${ex.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CharcoalHero,
                                selectedLabelColor = InkOnDark,
                                containerColor = SurfaceWhite,
                                labelColor = InkSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CardBorder,
                                selectedBorderColor = CharcoalHero
                            )
                        )
                    }
                }
            }

            // Verified vs Overall PR strip
            item {
                GlassCard(contentPadding = PaddingValues(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("VERIFIED PR", style = MaterialTheme.typography.labelSmall, color = AmberDeep)
                            Text(
                                text = if (selectedExercise.isHoldExercise) RepStandardRankEngine.formatPlankSeconds(verifiedPr) else "$verifiedPr reps",
                                style = MaterialTheme.typography.headlineMedium.tnum(),
                                color = InkPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("OVERALL BEST", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            Text(
                                text = if (selectedExercise.isHoldExercise) RepStandardRankEngine.formatPlankSeconds(overallPr) else "$overallPr reps",
                                style = MaterialTheme.typography.headlineMedium.tnum(),
                                color = InkSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = selectedExercise.cameraViewHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            item {
                Text(
                    text = "MODES",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Clean Mode Cards — NO explanatory subtitles under mode labels
            WorkoutTemplateType.entries.forEach { template ->
                item(key = template.name) {
                    val summary = progress.modeResultSummary(template, selectedExercise)
                    val plan = when (template) {
                        WorkoutTemplateType.CUSTOM -> null
                        WorkoutTemplateType.FREE_COUNT -> WorkoutGenerator.generateFreeCounter(selectedExercise)
                        WorkoutTemplateType.BASELINE_TEST -> WorkoutGenerator.generateBaselineTest(selectedExercise)
                        WorkoutTemplateType.STEADY_SETS -> WorkoutGenerator.generateSteadySets(selectedExercise, progress)
                        WorkoutTemplateType.LADDER -> WorkoutGenerator.generateLadder(selectedExercise)
                        WorkoutTemplateType.DAILY_CHALLENGE -> WorkoutGenerator.generateDailyChallenge(progress)
                    }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (plan == null) onOpenCustomBuilder()
                                else onOpenWorkoutDetails(plan)
                            }
                            .testTag("mode_card_${template.name.lowercase()}"),
                        borderColor = if (template == WorkoutTemplateType.BASELINE_TEST) AmberAccent else CardBorder,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Filled.Videocam,
                                    contentDescription = null,
                                    tint = if (template == WorkoutTemplateType.BASELINE_TEST) AmberDeep else InkSecondary
                                )
                                Text(
                                    text = template.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = if (template == WorkoutTemplateType.BASELINE_TEST) AmberDeep else InkSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = InkSecondary)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCalibration) {
        CalibrationSheet(
            exercise = selectedExercise,
            config = cal,
            skeleton = SkeletonFrame(
                landmarks = emptyMap(),
                primaryAngleDeg = null,
                rawAngleDeg = null,
                alignmentAngleDeg = null,
                elbowAngleDeg = null,
                pivotLandmark = null,
                trackedSide = "--",
                activeBones = emptyList(),
                phase = RepPhase.NO_POSE,
                reps = 0,
                holdSeconds = 0f,
                warningMessage = null,
                isBodyVisible = false,
                isFormGood = true,
                fps = 0
            ),
            onConfigChange = { updated -> onUpdateCalibration(selectedExercise, updated) },
            onResetDefaults = { onResetCalibration(selectedExercise) },
            onDismiss = { showCalibration = false }
        )
    }
}
