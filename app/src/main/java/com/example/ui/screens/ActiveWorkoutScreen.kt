package com.example.ui.screens

import android.app.Activity
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BodyLandmark
import com.example.data.CalibrationConfig
import com.example.data.ExerciseType
import com.example.data.InputMode
import com.example.data.JointPoint
import com.example.engine.PlankIntegrityStatus
import com.example.engine.PlankMode
import com.example.ui.ActiveWorkoutState
import com.example.ui.components.CalibrationSheet
import com.example.ui.components.CameraPosePreview
import com.example.ui.components.DebugReplaySheet
import com.example.ui.components.PoseSkeletonOverlay
import com.example.ui.components.TestVideoPosePreview
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkOnDarkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.tnum
import kotlin.math.roundToInt

/**
 * Rear-camera friendly live viewfinder.
 * For Planks, exposes a clear Manual / Camera-Assisted toggle, monotonic MM:SS timer,
 * hold-integrity status pill (framing, hip sag, hip pike, elbows), and break counter
 * so holds never silently reset to 0.
 */
@Composable
fun ActiveWorkoutScreen(
    state: ActiveWorkoutState,
    calibration: CalibrationConfig,
    voiceMuted: Boolean,
    tempoChimesEnabled: Boolean,
    announceRemainingReps: Boolean,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTempoChimes: () -> Unit,
    onToggleAnnounceRemaining: () -> Unit,
    onToggleTrackingPause: () -> Unit,
    onInputModeChange: (InputMode) -> Unit,
    onToggleCameraLens: () -> Unit,
    onPickVideo: (Uri?) -> Unit,
    onPoseDetected: (Map<BodyLandmark, JointPoint>, Long) -> Unit,
    onManualRep: () -> Unit,
    onResetSet: () -> Unit,
    onCompleteSet: () -> Unit,
    onSkipRest: () -> Unit,
    onToggleCalibrationSheet: (Boolean) -> Unit,
    onToggleDebugDrawer: (Boolean) -> Unit,
    onUpdateCalibration: (ExerciseType, CalibrationConfig) -> Unit,
    onResetCalibration: (ExerciseType) -> Unit,
    onSetPlankMode: (PlankMode) -> Unit = {},
    onToggleManualPlankHold: () -> Unit = {}
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(onBack = onBack)

    if (state.isFinished) {
        WorkoutSummaryOverlay(
            state = state,
            onDone = onBack
        )
        return
    }

    val isPlank = state.currentExercise.isHoldExercise
    val diag = state.plankDiagnostics
    val isManualPlank = isPlank && diag.mode == PlankMode.MANUAL

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalHero)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Viewfinder: dark calm matte canvas in Manual Plank mode; live camera/video otherwise
        if (isManualPlank) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalHero),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Text(
                        text = "MANUAL PLANK HOLD",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberAccent
                    )
                    Text(
                        text = formatTimer(diag.holdSeconds.roundToInt()),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 72.sp,
                        color = InkOnDark
                    )
                    Text(
                        text = "${diag.status.badge} • Breaks: ${diag.breakCount}",
                        style = MaterialTheme.typography.bodyMedium.tnum(),
                        color = InkOnDarkSecondary
                    )
                    Text(
                        text = "Monotonic timer • never resets on pauses",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkOnDarkSecondary.copy(alpha = 0.75f)
                    )
                }
            }
        } else if (state.inputMode == InputMode.LIVE_CAMERA) {
            CameraPosePreview(
                useFrontCamera = state.useFrontCamera,
                onPoseDetected = onPoseDetected,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            TestVideoPosePreview(
                videoUri = state.selectedVideoUri,
                onVideoPicked = onPickVideo,
                onPoseDetected = onPoseDetected,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Skeleton overlay only in camera/video mode
        if (!isManualPlank && !state.isResting && !state.isTrackingPaused) {
            PoseSkeletonOverlay(skeleton = state.skeleton)
        }

        // Top Bar: Back + Status Pill + Corner Actions
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = CharcoalHero.copy(alpha = 0.84f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("workout_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit workout",
                                tint = InkOnDark
                            )
                        }
                    }

                    Surface(
                        color = CharcoalHero.copy(alpha = 0.84f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            when {
                                state.isResting -> AmberAccent.copy(alpha = 0.7f)
                                isPlank && !diag.status.isHolding -> AmberAccent.copy(alpha = 0.6f)
                                state.isTrackingPaused -> Color.White.copy(alpha = 0.16f)
                                voiceMuted -> AmberAccent.copy(alpha = 0.6f)
                                else -> StatusSuccess.copy(alpha = 0.7f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            state.isResting -> AmberAccent
                                            isPlank && !diag.status.isHolding -> AmberAccent
                                            state.isTrackingPaused -> InkOnDarkSecondary
                                            else -> Color(0xFF4ADE80)
                                        }
                                    )
                            )
                            Column {
                                Text(
                                    text = "${state.currentExercise.shortName} • " + when {
                                        state.isResting -> "REST"
                                        isPlank -> diag.status.badge
                                        state.isTrackingPaused -> "PAUSED"
                                        voiceMuted -> "MUTED"
                                        else -> "COACH ON"
                                    },
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (voiceMuted || state.isResting || (isPlank && !diag.status.isHolding)) AmberAccent else Color(0xFF6EE7A8)
                                )
                                val rem = state.remainingInSet
                                val pacingText = when {
                                    isPlank -> "${formatTimer(diag.holdSeconds.roundToInt())} • Breaks: ${diag.breakCount}"
                                    rem != null && state.plan.sets.size > 1 -> "$rem left • ${state.setsRemaining} sets"
                                    rem != null -> "$rem reps left"
                                    state.timeLimitRemaining != null -> "${state.displayCount} • ${formatTimer(state.timeLimitRemaining)}"
                                    else -> "${state.displayCount} reps"
                                }
                                Text(
                                    text = pacingText,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = InkOnDark
                                )
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isManualPlank && state.inputMode == InputMode.LIVE_CAMERA) {
                        CornerIconPill(
                            icon = Icons.Default.Cameraswitch,
                            contentDescription = "Flip camera",
                            tint = InkOnDark,
                            testTag = "switch_camera_button",
                            onClick = onToggleCameraLens
                        )
                    }
                    CornerIconPill(
                        icon = if (voiceMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (voiceMuted) "Unmute voice coach" else "Mute voice coach",
                        tint = if (voiceMuted) AmberAccent else Color(0xFF6EE7A8),
                        testTag = "voice_mute_button",
                        onClick = onToggleMute
                    )
                    CornerIconPill(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Reset set",
                        tint = InkOnDark,
                        testTag = "reset_set_button",
                        onClick = onResetSet
                    )
                }
            }

            // Plank Mode Switch: Manual / Camera-Assisted
            if (isPlank && !state.isResting) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CharcoalHero.copy(alpha = 0.88f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PlankMode.entries.forEach { mode ->
                        val selected = diag.mode == mode
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) AmberAccent else Color.Transparent)
                                .clickable { onSetPlankMode(mode) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("plank_mode_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) CharcoalHero else InkOnDarkSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Form break warning pill in Camera mode (never wipes hold time)
                if (!isManualPlank && !diag.warningMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        color = CharcoalHero.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = diag.warningMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberAccent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Rest Interval Overlay
        if (state.isResting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CharcoalHero.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(36.dp))
                    Text("REST INTERVAL", style = MaterialTheme.typography.labelLarge, color = AmberAccent)
                    Text(
                        text = formatTimer(state.restSecondsRemaining),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 56.sp,
                        color = InkOnDark
                    )
                    Text(
                        text = "Next: ${state.plan.sets.getOrNull(state.currentSetIndex + 1)?.label.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkOnDarkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onSkipRest,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("skip_rest_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberAccent,
                            contentColor = CharcoalHero
                        )
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Skip Rest", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Bottom Controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = CharcoalHero.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                onClick = { onToggleDebugDrawer(true) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("open_debug_drawer_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                    Text("Debug", style = MaterialTheme.typography.labelLarge, color = InkOnDark)
                }
            }

            if (isManualPlank) {
                val running = diag.status == PlankIntegrityStatus.MANUAL_RUNNING
                Button(
                    onClick = onToggleManualPlankHold,
                    enabled = !state.isResting,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("plank_manual_hold_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) AmberAccent else Color(0xFF4ADE80),
                        contentColor = CharcoalHero
                    )
                ) {
                    Icon(
                        imageVector = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (running) "Pause Hold" else "Start Hold", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onToggleTrackingPause,
                    enabled = !state.isResting,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("start_stop_tracking_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isTrackingPaused) Color(0xFF4ADE80) else AmberAccent,
                        contentColor = CharcoalHero
                    )
                ) {
                    Icon(
                        imageVector = if (state.isTrackingPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.isTrackingPaused) "Start" else "Stop", fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                color = CharcoalElevated.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.65f)),
                onClick = onCompleteSet,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("done_set_corner_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF6EE7A8), modifier = Modifier.size(18.dp))
                    val isLast = state.currentSetIndex >= state.plan.sets.lastIndex
                    Text(
                        text = if (isLast) "Save" else "Next",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF6EE7A8)
                    )
                }
            }
        }
    }

    if (state.showDebugDrawer) {
        DebugReplaySheet(
            state = state,
            tempoChimesEnabled = tempoChimesEnabled,
            announceRemainingReps = announceRemainingReps,
            onToggleTempoChimes = onToggleTempoChimes,
            onToggleAnnounceRemaining = onToggleAnnounceRemaining,
            onInputModeChange = onInputModeChange,
            onManualRep = onManualRep,
            onCompleteSet = onCompleteSet,
            onOpenCalibration = { onToggleCalibrationSheet(true) },
            onDismiss = { onToggleDebugDrawer(false) }
        )
    }

    if (state.showCalibrationSheet) {
        CalibrationSheet(
            exercise = state.currentExercise,
            config = calibration,
            skeleton = state.skeleton,
            onConfigChange = { onUpdateCalibration(state.currentExercise, it) },
            onResetDefaults = { onResetCalibration(state.currentExercise) },
            onDismiss = { onToggleCalibrationSheet(false) }
        )
    }
}

@Composable
private fun CornerIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = CharcoalHero.copy(alpha = 0.84f),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
        }
    }
}

@Composable
private fun WorkoutSummaryOverlay(
    state: ActiveWorkoutState,
    onDone: () -> Unit
) {
    val totalSp = state.summaryLogs.sumOf { it.spEarned }
    val anyPr = state.summaryLogs.any { it.isNewPr }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalHero)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(CharcoalElevated)
                .border(2.dp, AmberAccent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = AmberAccent,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (anyPr) "New Personal Record" else "Session Complete",
            style = MaterialTheme.typography.headlineLarge,
            color = InkOnDark
        )
        Text(
            text = state.plan.title,
            style = MaterialTheme.typography.titleMedium,
            color = InkOnDarkSecondary
        )
        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            color = CharcoalElevated,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("STANDARD POINTS", style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
                    Text(
                        text = "+$totalSp SP",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = AmberAccent
                    )
                }
                if (state.summaryLogs.isEmpty()) {
                    Text(
                        text = "No reps or holds logged this session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkOnDarkSecondary
                    )
                } else {
                    state.summaryLogs.forEach { log ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = log.exercise.displayName, style = MaterialTheme.typography.titleMedium, color = InkOnDark)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (log.isNewPr) {
                                    Text(
                                        text = "PR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CharcoalHero,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(AmberAccent)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = if (log.exercise.isHoldExercise) "${log.totalRepsOrSeconds}s" else "${log.totalRepsOrSeconds} reps",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (log.isVerified) InkOnDark else InkOnDarkSecondary
                                )
                            }
                        }
                    }
                }
                if (state.currentExercise.isHoldExercise && state.plankDiagnostics.breakCount > 0) {
                    Text(
                        text = "Form breaks paused: ${state.plankDiagnostics.breakCount} (hold time preserved)",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = AmberAccent
                    )
                }
                if (state.usedManualUnverifiedTap) {
                    Text(
                        text = "Tagged unverified (manual input used)",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkOnDarkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("summary_done_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberAccent,
                contentColor = CharcoalHero
            )
        ) {
            Text("Back to Home", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}
