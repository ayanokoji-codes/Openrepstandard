package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CalibrationConfig
import com.example.data.ExerciseType
import com.example.data.SkeletonFrame
import com.example.ui.theme.Amber400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationSheet(
    exercise: ExerciseType,
    config: CalibrationConfig,
    skeleton: SkeletonFrame,
    onConfigChange: (CalibrationConfig) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 28.dp)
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
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = Emerald400
                    )
                    Column {
                        Text(
                            text = "TUNE THRESHOLDS",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${exercise.displayName} • ${exercise.jointLabel} Tracking",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("calibration_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null)
                    Text("Reset", modifier = Modifier.padding(start = 4.dp))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Angle Readout Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Slate900)
                    .border(1.dp, Slate800, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LiveMetricMini("RAW ANGLE", skeleton.rawAngleDeg?.let { "${it.roundToInt()}°" } ?: "--")
                LiveMetricMini("SMOOTHED", skeleton.primaryAngleDeg?.let { "${it.roundToInt()}°" } ?: "--", Emerald400)
                LiveMetricMini("STATE", skeleton.phase.badge, Amber400)
                LiveMetricMini("FPS", if (skeleton.fps > 0) "${skeleton.fps}" else "--")
            }

            Spacer(modifier = Modifier.height(18.dp))

            val downLabel = if (exercise.isHoldExercise) "Max Elbow Angle" else "Down Angle Threshold"
            val downRange = if (exercise.isHoldExercise) 80f..135f else 50f..125f
            ThresholdSlider(
                label = downLabel,
                valueLabel = "${config.downAngle.roundToInt()}°",
                value = config.downAngle.coerceIn(downRange.start, downRange.endInclusive),
                valueRange = downRange,
                onValueChange = { onConfigChange(config.copy(downAngle = it)) },
                testTag = "slider_down_angle"
            )

            Spacer(modifier = Modifier.height(12.dp))

            val upLabel = if (exercise.isHoldExercise) "Min Core Alignment" else "Up Lockout Threshold"
            val upRange = if (exercise.isHoldExercise) 135f..175f else 115f..178f
            ThresholdSlider(
                label = upLabel,
                valueLabel = "${config.upAngle.roundToInt()}°",
                value = config.upAngle.coerceIn(upRange.start, upRange.endInclusive),
                valueRange = upRange,
                onValueChange = { onConfigChange(config.copy(upAngle = it)) },
                testTag = "slider_up_angle"
            )

            Spacer(modifier = Modifier.height(12.dp))

            ThresholdSlider(
                label = "EMA Smoothing Alpha",
                valueLabel = String.format(Locale.US, "%.2f", config.smoothingAlpha),
                value = config.smoothingAlpha.coerceIn(0.10f, 0.90f),
                valueRange = 0.10f..0.90f,
                onValueChange = { onConfigChange(config.copy(smoothingAlpha = it)) },
                testTag = "slider_smoothing_alpha"
            )

            Spacer(modifier = Modifier.height(12.dp))

            ThresholdSlider(
                label = "Min Joint Confidence",
                valueLabel = String.format(Locale.US, "%.2f", config.minConfidence),
                value = config.minConfidence.coerceIn(0.20f, 0.80f),
                valueRange = 0.20f..0.80f,
                onValueChange = { onConfigChange(config.copy(minConfidence = it)) },
                testTag = "slider_min_confidence"
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Lower alpha = smoother angle with slightly slower reaction. Default 0.40 balances jitter rejection and snappy rep detection.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LiveMetricMini(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor
        )
    }
}

@Composable
private fun ThresholdSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = valueLabel,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.titleMedium,
                color = Emerald400
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = Emerald400,
                activeTrackColor = Emerald400,
                inactiveTrackColor = Slate800
            )
        )
    }
}
