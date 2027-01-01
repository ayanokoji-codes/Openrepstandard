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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.InputMode
import com.example.ui.ActiveWorkoutState
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber950
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald950
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.Rose400
import com.example.ui.theme.Rose950
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugReplaySheet(
    state: ActiveWorkoutState,
    tempoChimesEnabled: Boolean,
    announceRemainingReps: Boolean,
    onToggleTempoChimes: () -> Unit,
    onToggleAnnounceRemaining: () -> Unit,
    onInputModeChange: (InputMode) -> Unit,
    onManualRep: () -> Unit,
    onCompleteSet: () -> Unit,
    onOpenCalibration: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val skel = state.skeleton

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Slate950,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = Amber400)
                    Column {
                        Text("DEBUG & REPLAY", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${state.currentExercise.displayName} • ${skel.trackedSide} side • ${if (skel.fps > 0) "${skel.fps} FPS" else "-- FPS"}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = if (state.currentExercise.isHoldExercise) "${state.displayCount}s" else "${state.displayCount} reps",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.titleLarge,
                    color = Emerald400
                )
            }

            // Dual Input Mode Switcher (Live Camera | Test Video Replay)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate900)
                    .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InputMode.entries.forEach { mode ->
                    val selected = state.inputMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) Emerald500 else Color.Transparent)
                            .clickable { onInputModeChange(mode) }
                            .testTag("debug_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) OledBlack else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Telemetry Angles & Phase Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate900)
                    .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DebugMetric("PHASE", skel.phase.badge, if (skel.isFormGood) Emerald400 else Amber400)
                DebugMetric("SMOOTH", skel.primaryAngleDeg?.let { "${it.roundToInt()}°" } ?: "--", Emerald400)
                DebugMetric("RAW", skel.rawAngleDeg?.let { "${it.roundToInt()}°" } ?: "--", MaterialTheme.colorScheme.onSurface)
                DebugMetric("ALIGN", skel.alignmentAngleDeg?.let { "${it.roundToInt()}°" } ?: "--", Amber400)
            }

            // Explicit rejectionReason readout
            val reason = skel.rejectionReason
            val isCritical = !skel.isBodyVisible
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        when {
                            reason == null -> Emerald950.copy(alpha = 0.7f)
                            isCritical -> Rose950
                            else -> Amber950
                        }
                    )
                    .border(
                        1.dp,
                        when {
                            reason == null -> Emerald400.copy(alpha = 0.5f)
                            isCritical -> Rose400
                            else -> Amber400
                        },
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (reason == null) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = when {
                        reason == null -> Emerald400
                        isCritical -> Rose400
                        else -> Amber400
                    },
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (reason == null) "STATUS: ACCEPTED" else "REJECTION REASON",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            reason == null -> Emerald400
                            isCritical -> Rose400
                            else -> Amber400
                        }
                    )
                    Text(
                        text = reason ?: "Pose locked • clean form tracking active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Pacing & Chime Toggles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate900)
                    .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Remaining-rep voice cues", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = announceRemainingReps,
                        onCheckedChange = { onToggleAnnounceRemaining() },
                        modifier = Modifier.testTag("toggle_remaining_rep_cues")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tempo & rest chimes", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = tempoChimesEnabled,
                        onCheckedChange = { onToggleTempoChimes() },
                        modifier = Modifier.testTag("toggle_tempo_chimes")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onManualRep,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("manual_rep_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.currentExercise.isHoldExercise) "+5s" else "+1 Rep")
                }

                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onOpenCalibration()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("debug_open_calibration_button")
                ) {
                    Text("Thresholds")
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onCompleteSet()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("finish_set_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald500,
                    contentColor = OledBlack
                )
            ) {
                val isLast = state.currentSetIndex >= state.plan.sets.lastIndex
                Text(if (isLast) "Finish & Save Session" else "Complete Set & Next")
            }
        }
    }
}

@Composable
private fun DebugMetric(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}
