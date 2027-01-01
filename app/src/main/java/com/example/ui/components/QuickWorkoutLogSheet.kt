package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ExerciseType
import com.example.data.UserProgress
import com.example.ui.theme.AmberAccent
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
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Manual / offline quick workout logger (sets, reps or hold seconds, RPE 1-10, rest timer, notes).
 * Entries are transparently tagged `unverified` so they record cleanly without promoting verified bottleneck ranks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickWorkoutLogSheet(
    progress: UserProgress,
    initialExercise: ExerciseType,
    onSaveLog: (ExerciseType, Int, Int, Int, String) -> Unit,
    onAbortSet: (ExerciseType) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var exercise by remember { mutableStateOf(initialExercise) }
    var setsText by remember { mutableStateOf("3") }
    var unitsText by remember { mutableStateOf(if (initialExercise.isHoldExercise) "45" else "15") }
    var rpe by remember { mutableIntStateOf(7) }
    var notes by remember { mutableStateOf("") }
    var restSeconds by remember { mutableIntStateOf(0) }
    var timerActive by remember { mutableStateOf(false) }

    LaunchedEffect(timerActive, restSeconds) {
        if (timerActive && restSeconds > 0) {
            delay(1000L)
            restSeconds -= 1
            if (restSeconds == 0) timerActive = false
        }
    }

    val parsedUnits = unitsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val currentOverallPr = progress.personalMax[exercise] ?: 0
    val prDiff = if (parsedUnits > currentOverallPr) parsedUnits - currentOverallPr else 0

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quick Workout Log",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Manual entries are tagged unverified",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("quick_log_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = InkSecondary)
                }
            }

            // Scrollable 5-exercise picker so nothing cramps on narrow screens
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExerciseType.entries.forEach { ex ->
                    val selected = ex == exercise
                    FilterChip(
                        selected = selected,
                        onClick = {
                            exercise = ex
                            unitsText = if (ex.isHoldExercise) "45" else "15"
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("quick_log_ex_${ex.id}"),
                        label = {
                            Text(
                                text = ex.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = setsText,
                    onValueChange = { setsText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Sets") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleMedium.tnum(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_log_sets_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CharcoalHero,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedLabelColor = InkPrimary,
                        unfocusedLabelColor = InkSecondary,
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite
                    )
                )
                OutlinedTextField(
                    value = unitsText,
                    onValueChange = { unitsText = it.filter(Char::isDigit).take(4) },
                    label = { Text(if (exercise.isHoldExercise) "Hold (sec)" else "Total reps") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.titleMedium.tnum(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_log_units_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CharcoalHero,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedLabelColor = InkPrimary,
                        unfocusedLabelColor = InkSecondary,
                        focusedContainerColor = SurfaceWhite,
                        unfocusedContainerColor = SurfaceWhite
                    )
                )
            }

            if (prDiff > 0) {
                GlassCard(
                    backgroundColor = AmberSoft,
                    borderColor = AmberAccent.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = "New personal best (unverified): +$prDiff over $currentOverallPr",
                        style = MaterialTheme.typography.labelMedium.tnum(),
                        color = AmberDeep
                    )
                }
            }

            // RPE slider
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "RPE (EFFORT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    Text(
                        text = "$rpe / 10",
                        style = MaterialTheme.typography.titleMedium.tnum(),
                        color = InkPrimary
                    )
                }
                Slider(
                    value = rpe.toFloat(),
                    onValueChange = { rpe = it.roundToInt().coerceIn(1, 10) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = CharcoalHero,
                        activeTrackColor = AmberAccent,
                        inactiveTrackColor = CardBorder
                    ),
                    modifier = Modifier.testTag("quick_log_rpe_slider")
                )
            }

            // Rest Timer block
            GlassCard(
                backgroundColor = SurfaceWhite,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = AmberDeep)
                        Text(
                            text = if (restSeconds > 0) "REST ${restSeconds}s" else "REST TIMER",
                            style = MaterialTheme.typography.labelMedium.tnum(),
                            color = InkPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90).forEach { sec ->
                            OutlinedButton(
                                onClick = {
                                    restSeconds = sec
                                    timerActive = true
                                },
                                border = BorderStroke(1.dp, CardBorder),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_log_rest_$sec")
                            ) {
                                Text("${sec}s", style = MaterialTheme.typography.labelSmall.tnum(), color = InkPrimary)
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(160) },
                label = { Text("Notes (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_log_notes_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CharcoalHero,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedLabelColor = InkPrimary,
                    unfocusedLabelColor = InkSecondary,
                    focusedContainerColor = SurfaceWhite,
                    unfocusedContainerColor = SurfaceWhite
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onAbortSet(exercise)
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, CardBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .heightIn(min = 48.dp)
                        .testTag("quick_log_abort_button")
                ) {
                    Text("Abort", color = InkSecondary)
                }
                Button(
                    onClick = {
                        val sets = (setsText.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val units = parsedUnits.coerceAtLeast(1)
                        onSaveLog(exercise, sets, units, rpe, notes)
                        onDismiss()
                    },
                    enabled = parsedUnits > 0,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalHero,
                        contentColor = InkOnDark
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .heightIn(min = 48.dp)
                        .testTag("quick_log_save_button")
                ) {
                    Text("Save (Unverified)", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
