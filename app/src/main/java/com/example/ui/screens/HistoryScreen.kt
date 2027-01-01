package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BottleneckEvaluation
import com.example.data.ExerciseType
import com.example.data.LocalProgressStore
import com.example.data.RepStandardRankEngine
import com.example.data.UserProgress
import com.example.data.WorkoutSessionLog
import com.example.data.WorkoutTemplateType
import com.example.ui.components.GlassCard
import com.example.ui.components.VerificationChip
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Progress tab combining 5-lift bottleneck breakdown, Streak Shields audit log,
 * atomic workouts.json/workouts.csv exports, and filterable session history.
 */
@Composable
fun HistoryScreen(
    progress: UserProgress,
    evaluation: BottleneckEvaluation,
    onOpenPassport: () -> Unit,
    onOpenBackupSheet: () -> Unit,
    onExportWorkoutsJson: () -> String,
    onExportWorkoutsCsv: () -> String,
    onStatusMessage: (String) -> Unit,
    onSaveSessionAudit: (sessionId: String, actualRepsOverride: Int?, auditNotes: String) -> Unit,
    onTrainExerciseAgain: (ExerciseType) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeExerciseFilter by remember { mutableStateOf<ExerciseType?>(null) }
    var activeModeFilter by remember { mutableStateOf<String?>(null) }
    var inspectedSession by remember { mutableStateOf<WorkoutSessionLog?>(null) }

    val workoutsCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val csv = onExportWorkoutsCsv()
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
        }.onSuccess { onStatusMessage("Exported workouts.csv") }
            .onFailure { onStatusMessage("CSV export failed: ${it.localizedMessage ?: "Error"}") }
    }

    val workoutsJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val json = onExportWorkoutsJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        }.onSuccess { onStatusMessage("Exported workouts.json") }
            .onFailure { onStatusMessage("JSON export failed: ${it.localizedMessage ?: "Error"}") }
    }

    val filtered = remember(progress.sessions, activeExerciseFilter, activeModeFilter) {
        progress.sessions.filter { s ->
            val exOk = activeExerciseFilter == null || s.exercise == activeExerciseFilter
            val modeOk = activeModeFilter == null || s.templateName.equals(activeModeFilter, ignoreCase = true)
            exOk && modeOk
        }
    }

    val groupedByDate = remember(filtered) {
        filtered.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
    }

    val todayKey = remember { LocalProgressStore.todayDateKey() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCanvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Progress",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary
                    )
                    Text(
                        text = "${progress.currentStreakDays}d streak • ${progress.activeDaysCount} active days",
                        style = MaterialTheme.typography.bodyMedium.tnum(),
                        color = InkSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenPassport,
                        modifier = Modifier.testTag("progress_open_passport")
                    ) {
                        Icon(Icons.Default.Badge, contentDescription = "Fitness Passport", tint = InkPrimary)
                    }
                    IconButton(
                        onClick = { workoutsCsvLauncher.launch("workouts.csv") },
                        modifier = Modifier.testTag("history_export_csv")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Export workouts CSV", tint = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = { workoutsJsonLauncher.launch("workouts.json") },
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("history_export_json")
                    ) {
                        Text("JSON", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                    }
                    IconButton(
                        onClick = onOpenBackupSheet,
                        modifier = Modifier.testTag("history_backup_action")
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = "Full backup", tint = InkSecondary)
                    }
                }
            }
        }

        // Streak Shields & Audit Log Summary
        item {
            GlassCard(
                borderColor = AmberAccent.copy(alpha = 0.45f),
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmberSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = AmberDeep, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Streak Shields",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = if (progress.streakShields >= progress.maxStreakShields) {
                                    "Full capacity (${progress.maxStreakShields} max)"
                                } else {
                                    "Next shield in ${progress.daysUntilNextShield}d"
                                },
                                style = MaterialTheme.typography.bodySmall.tnum(),
                                color = InkSecondary
                            )
                        }
                    }
                    Text(
                        text = "${progress.streakShields}/${progress.maxStreakShields}",
                        style = MaterialTheme.typography.headlineMedium.tnum(),
                        color = AmberDeep
                    )
                }

                if (progress.shieldAuditLog.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        progress.shieldAuditLog.take(3).forEach { entry ->
                            val isUsed = entry.eventType == "shield_used"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isUsed) AmberSoft else StatusSuccessSoft)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.eventType} • ${entry.dateKey}",
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = if (isUsed) AmberDeep else StatusSuccess,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5-Lift Bottleneck Breakdown
        item {
            GlassCard(contentPadding = PaddingValues(20.dp)) {
                Text("5-LIFT BOTTLENECK", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    evaluation.liftStandings.forEach { st ->
                        val isBn = st.exercise == evaluation.bottleneckExercise
                        val valStr = if (st.exercise.isHoldExercise) {
                            RepStandardRankEngine.formatPlankSeconds(st.verifiedValue)
                        } else {
                            "${st.verifiedValue}"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isBn) AmberSoft.copy(alpha = 0.7f) else WarmCanvasAlt)
                                .border(
                                    1.dp,
                                    if (isBn) AmberAccent.copy(alpha = 0.5f) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = st.exercise.displayName + if (isBn) " • Gate" else "",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isBn) FontWeight.Bold else FontWeight.Medium,
                                color = if (isBn) AmberDeep else InkPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = st.rank?.title ?: "Unranked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = valStr,
                                    style = MaterialTheme.typography.titleSmall.tnum(),
                                    fontWeight = FontWeight.Bold,
                                    color = InkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Exercise Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill("All", activeExerciseFilter == null, "filter_all") { activeExerciseFilter = null }
                ExerciseType.entries.forEach { ex ->
                    FilterPill(ex.displayName, activeExerciseFilter == ex, "filter_${ex.id}") {
                        activeExerciseFilter = ex
                    }
                }
            }
        }

        // Mode Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill("All Modes", activeModeFilter == null, "mode_filter_all") { activeModeFilter = null }
                WorkoutTemplateType.entries.forEach { tpl ->
                    FilterPill(tpl.label, activeModeFilter == tpl.label, "mode_filter_${tpl.name.lowercase()}") {
                        activeModeFilter = tpl.label
                    }
                }
            }
        }

        if (groupedByDate.isEmpty()) {
            item {
                GlassCard(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(32.dp))
                        Text("No matching sessions", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = "Start a workout from Home or log an offline session in Program.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            groupedByDate.forEach { (dateKey, daySessions) ->
                val daySp = daySessions.sumOf { it.spEarned }
                item(key = "header_$dateKey") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDateHeader(dateKey, todayKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        Text(
                            text = "${daySessions.size} logged • +$daySp SP",
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = AmberDeep
                        )
                    }
                }

                items(daySessions, key = { it.id }) { session ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectedSession = session }
                            .testTag("session_card_${session.id}"),
                        borderColor = if (session.isNewPr) AmberAccent else CardBorder,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (session.isNewPr) AmberSoft else WarmCanvasAlt),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = exerciseIcon(session.exercise),
                                    contentDescription = session.exercise.displayName,
                                    tint = when {
                                        session.isAborted -> StatusError
                                        session.isNewPr -> AmberDeep
                                        else -> InkPrimary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        session.exercise.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    VerificationChip(isVerified = session.isVerified, isAborted = session.isAborted)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${session.templateName} • ${formatTime(session.timestampMillis)}",
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = InkSecondary
                                    )
                                    if (session.rpe != null) {
                                        Text(
                                            text = "RPE ${session.rpe}",
                                            style = MaterialTheme.typography.labelSmall.tnum(),
                                            color = InkSecondary
                                        )
                                    }
                                    if (session.isNewPr && session.prDiff > 0) {
                                        Text(
                                            text = "PR +${session.prDiff}",
                                            style = MaterialTheme.typography.labelSmall.tnum(),
                                            color = AmberDeep
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                val units = session.effectiveUnits
                                Text(
                                    text = if (session.exercise.isHoldExercise) RepStandardRankEngine.formatPlankSeconds(units) else "$units reps",
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    color = InkPrimary
                                )
                                Text(
                                    text = if (session.isAborted) "Frozen" else "+${session.spEarned} SP",
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = if (session.isAborted) StatusError else AmberDeep
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedSession?.let { session ->
        SessionDetailSheet(
            session = session,
            onSaveAudit = { overrideVal, notes ->
                onSaveSessionAudit(session.id, overrideVal, notes)
                inspectedSession = null
            },
            onTrainAgain = {
                inspectedSession = null
                onTrainExerciseAgain(session.exercise)
            },
            onDismiss = { inspectedSession = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionDetailSheet(
    session: WorkoutSessionLog,
    onSaveAudit: (Int?, String) -> Unit,
    onTrainAgain: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var actualInput by remember(session.id) { mutableStateOf(session.actualRepsOverride?.toString() ?: "") }
    var notesInput by remember(session.id) { mutableStateOf(session.auditNotes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WarmCanvas,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    session.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                VerificationChip(isVerified = session.isVerified, isAborted = session.isAborted)
            }

            GlassCard(contentPadding = PaddingValues(16.dp)) {
                DetailRow("Exercise", session.exercise.displayName)
                DetailRow("Template", session.templateName)
                DetailRow(
                    if (session.exercise.isHoldExercise) "Hold" else "Reps",
                    if (session.exercise.isHoldExercise) RepStandardRankEngine.formatPlankSeconds(session.effectiveUnits) else "${session.effectiveUnits} reps"
                )
                DetailRow("Sets", session.setsCompleted.toString())
                if (session.rpe != null) DetailRow("RPE", "${session.rpe} / 10")
                DetailRow("Multiplier", RepStandardRankEngine.formatMultiplier(session.multiplierApplied))
                DetailRow("Standard Points", "+${session.spEarned} SP", AmberDeep)
                if (session.isNewPr && session.prDiff > 0) DetailRow("PR Delta", "+${session.prDiff}", AmberDeep)
            }

            OutlinedTextField(
                value = actualInput,
                onValueChange = { raw -> actualInput = raw.filter(Char::isDigit) },
                label = { Text(if (session.exercise.isHoldExercise) "Actual hold override (sec)" else "Actual reps override") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CharcoalHero,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedContainerColor = SurfaceWhite,
                    unfocusedContainerColor = SurfaceWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_actual_reps_input")
            )

            OutlinedTextField(
                value = notesInput,
                onValueChange = { notesInput = it },
                label = { Text("Audit notes (optional)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CharcoalHero,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedContainerColor = SurfaceWhite,
                    unfocusedContainerColor = SurfaceWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("audit_notes_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTrainAgain,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("session_detail_train_again"),
                    border = BorderStroke(1.dp, CardBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Again", color = InkPrimary)
                }

                Button(
                    onClick = { onSaveAudit(actualInput.toIntOrNull(), notesInput) },
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag("save_session_audit_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark)
                ) {
                    Text("Save Audit", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, valueColor: Color = InkPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium.tnum(), fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CharcoalHero else SurfaceWhite)
            .border(1.dp, if (selected) CharcoalHero else CardBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) InkOnDark else InkSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun exerciseIcon(exercise: ExerciseType): ImageVector = when (exercise) {
    ExerciseType.PUSHUPS -> Icons.Default.FitnessCenter
    ExerciseType.SQUATS -> Icons.Default.DirectionsRun
    ExerciseType.SITUPS -> Icons.Default.AccessibilityNew
    ExerciseType.CRUNCHES -> Icons.Default.AccessibilityNew
    ExerciseType.PLANK -> Icons.Default.Timer
}

private fun formatDateHeader(dateKey: String, todayKey: String): String {
    if (dateKey == todayKey) return "TODAY • $dateKey"
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) {
            SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(parsed).uppercase()
        } else dateKey
    } catch (_: Exception) {
        dateKey
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))
