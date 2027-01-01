package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CalibrationConfig
import com.example.data.CustomWorkoutBlock
import com.example.data.CustomWorkoutRoutine
import com.example.data.ExerciseType
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber950
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald950
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomWorkoutBuilderSheet(
    routines: List<CustomWorkoutRoutine>,
    onStartRoutine: (CustomWorkoutRoutine) -> Unit,
    onSaveRoutine: (CustomWorkoutRoutine) -> Unit,
    onDuplicateRoutine: (String) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingRoutine by remember { mutableStateOf<CustomWorkoutRoutine?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Slate950,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        val currentEdit = editingRoutine
        if (currentEdit == null) {
            RoutineListContent(
                routines = routines,
                onCreateNew = {
                    editingRoutine = CustomWorkoutRoutine(
                        name = "Routine ${routines.size + 1}",
                        blocks = listOf(
                            CustomWorkoutBlock(exercise = ExerciseType.PUSHUPS, targetValue = 12, sets = 3, restSeconds = 45)
                        )
                    )
                },
                onEdit = { editingRoutine = it },
                onDuplicate = onDuplicateRoutine,
                onDelete = onDeleteRoutine,
                onRun = {
                    onDismiss()
                    onStartRoutine(it)
                }
            )
        } else {
            RoutineEditorContent(
                initial = currentEdit,
                onCancel = { editingRoutine = null },
                onSave = { saved ->
                    onSaveRoutine(saved)
                    editingRoutine = null
                }
            )
        }
    }
}

@Composable
private fun RoutineListContent(
    routines: List<CustomWorkoutRoutine>,
    onCreateNew: () -> Unit,
    onEdit: (CustomWorkoutRoutine) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onRun: (CustomWorkoutRoutine) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CUSTOM WORKOUTS", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Build multi-block routines • stored locally",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onCreateNew,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("create_custom_routine_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald500,
                    contentColor = OledBlack
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New")
            }
        }

        if (routines.isEmpty()) {
            Surface(
                color = Slate900,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate800, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No custom routines yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tap New to combine push-ups, squats, sit-ups, and plank blocks with custom targets and rests.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            routines.forEach { routine ->
                Surface(
                    color = Slate900,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Slate800, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(routine.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${routine.blocks.size} block${if (routine.blocks.size == 1) "" else "s"} • ${routine.totalSetsCount} sets total",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald400
                                )
                            }
                            Button(
                                onClick = { onRun(routine) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("run_routine_${routine.id}"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Emerald500,
                                    contentColor = OledBlack
                                )
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("Run")
                            }
                        }

                        // Compact block summary strip
                        val preview = routine.blocks.joinToString(" → ") { b ->
                            val u = if (b.exercise.isHoldExercise) "s" else ""
                            "${b.exercise.shortName} ${b.sets}×${b.targetValue}$u"
                        }
                        Text(
                            text = preview,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { onEdit(routine) },
                                modifier = Modifier.testTag("edit_routine_${routine.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit routine", tint = Emerald400)
                            }
                            IconButton(
                                onClick = { onDuplicate(routine.id) },
                                modifier = Modifier.testTag("duplicate_routine_${routine.id}")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate routine", tint = Amber400)
                            }
                            IconButton(
                                onClick = { onDelete(routine.id) },
                                modifier = Modifier.testTag("delete_routine_${routine.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete routine", tint = Rose400)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineEditorContent(
    initial: CustomWorkoutRoutine,
    onCancel: () -> Unit,
    onSave: (CustomWorkoutRoutine) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var blocks by remember { mutableStateOf(initial.blocks) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("EDIT ROUTINE", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Routine Name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("routine_name_input")
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Notes / Focus (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        blocks.forEachIndexed { idx, block ->
            Surface(
                color = Slate900,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate800, RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BLOCK ${idx + 1}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = Emerald400
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val m = blocks.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx - 1, item)
                                        blocks = m
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Move block up")
                            }
                            IconButton(
                                onClick = {
                                    if (idx < blocks.lastIndex) {
                                        val m = blocks.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx + 1, item)
                                        blocks = m
                                    }
                                },
                                enabled = idx < blocks.lastIndex
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Move block down")
                            }
                            IconButton(
                                onClick = {
                                    val m = blocks.toMutableList()
                                    m.add(idx + 1, block.copy(id = UUID.randomUUID().toString()))
                                    blocks = m
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate block", tint = Amber400)
                            }
                            IconButton(
                                onClick = {
                                    if (blocks.size > 1) {
                                        blocks = blocks.filterNot { it.id == block.id }
                                    }
                                },
                                enabled = blocks.size > 1
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete block", tint = Rose400)
                            }
                        }
                    }

                    // Exercise selector row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ExerciseType.entries.forEach { ex ->
                            val selected = block.exercise == ex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Emerald500 else Slate950)
                                    .clickable {
                                        blocks = blocks.map {
                                            if (it.id == block.id) it.copy(exercise = ex) else it
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = ex.shortName,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = if (selected) OledBlack else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Steppers: Target | Sets | Rest(s)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniStepper(
                            label = if (block.exercise.isHoldExercise) "SEC" else "REPS",
                            value = block.targetValue,
                            step = if (block.exercise.isHoldExercise) 5 else 1,
                            min = if (block.exercise.isHoldExercise) 10 else 1,
                            modifier = Modifier.weight(1f)
                        ) { next ->
                            blocks = blocks.map { if (it.id == block.id) it.copy(targetValue = next) else it }
                        }
                        MiniStepper(
                            label = "SETS",
                            value = block.sets,
                            step = 1,
                            min = 1,
                            modifier = Modifier.weight(1f)
                        ) { next ->
                            blocks = blocks.map { if (it.id == block.id) it.copy(sets = next) else it }
                        }
                        MiniStepper(
                            label = "REST(S)",
                            value = block.restSeconds,
                            step = 5,
                            min = 0,
                            modifier = Modifier.weight(1f)
                        ) { next ->
                            blocks = blocks.map { if (it.id == block.id) it.copy(restSeconds = next) else it }
                        }
                    }

                    // Optional per-block calibration preset toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = Amber400, modifier = Modifier.size(16.dp))
                            val preset = block.calibrationPreset
                            Text(
                                text = if (preset == null) {
                                    "Use global calibration"
                                } else {
                                    "Preset: <${preset.downAngle.roundToInt()}° / >${preset.upAngle.roundToInt()}°"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (preset == null) MaterialTheme.colorScheme.onSurfaceVariant else Amber400
                            )
                        }
                        Switch(
                            checked = block.calibrationPreset != null,
                            onCheckedChange = { enabled ->
                                blocks = blocks.map {
                                    if (it.id == block.id) {
                                        it.copy(
                                            calibrationPreset = if (enabled) {
                                                CalibrationConfig.defaultFor(it.exercise)
                                            } else null
                                        )
                                    } else it
                                }
                            }
                        )
                    }
                }
            }
        }

        FilledTonalButton(
            onClick = {
                blocks = blocks + CustomWorkoutBlock(
                    exercise = ExerciseType.SQUATS,
                    targetValue = 15,
                    sets = 3,
                    restSeconds = 45
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_routine_block_button"),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Amber950,
                contentColor = Amber400
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Block")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Slate700)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val cleanName = name.trim().ifBlank { "Custom Routine" }
                    onSave(
                        initial.copy(
                            name = cleanName,
                            description = description.trim(),
                            blocks = blocks
                        )
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("save_custom_routine_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald500,
                    contentColor = OledBlack
                )
            ) {
                Text("Save Routine")
            }
        }
    }
}

@Composable
private fun MiniStepper(
    label: String,
    value: Int,
    step: Int,
    min: Int,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Slate950)
            .border(1.dp, Slate800, RoundedCornerShape(10.dp))
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onChange((value - step).coerceAtLeast(min)) }
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(16.dp))
            }
            Text(
                text = value.toString(),
                fontFamily = JetBrainsMonoFamily,
                fontSize = 14.sp,
                color = Emerald400
            )
            IconButton(
                onClick = { onChange(value + step) }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label", modifier = Modifier.size(16.dp))
            }
        }
    }
}
