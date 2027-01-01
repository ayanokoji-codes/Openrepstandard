package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AmbientTintOption
import com.example.data.BodyLandmark
import com.example.data.CalibrationConfig
import com.example.data.CrestEngravingStyle
import com.example.data.CustomWorkoutRoutine
import com.example.data.DrinkEntry
import com.example.data.DrinksStore
import com.example.data.ExerciseType
import com.example.data.InputMode
import com.example.data.JointPoint
import com.example.data.LocalProgressStore
import com.example.data.RankEntry
import com.example.data.RankLadderStore
import com.example.data.RepPhase
import com.example.data.RepStandardRankEngine
import com.example.data.RewardPerk
import com.example.data.SkeletonFrame
import com.example.data.UserProgress
import com.example.data.WorkoutPlan
import com.example.data.WorkoutSessionLog
import com.example.data.WorkoutSetPlan
import com.example.data.WorkoutTemplateType
import com.example.engine.PlankDiagnostics
import com.example.engine.PlankIntegrityStatus
import com.example.engine.PlankMode
import com.example.engine.PoseEngine
import com.example.engine.VoiceCoach
import com.example.engine.WorkoutGenerator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

enum class AppTab { HOME, PROGRESS, PROGRAM, PROFILE }

data class ActiveWorkoutState(
    val plan: WorkoutPlan,
    val currentSetIndex: Int = 0,
    val totalSessionUnitsByExercise: Map<ExerciseType, Int> = emptyMap(),
    val completedSetsCount: Int = 0,
    val isResting: Boolean = false,
    val isTrackingPaused: Boolean = false,
    val restSecondsRemaining: Int = 0,
    val timeLimitRemaining: Int? = null,
    val isFinished: Boolean = false,
    val summaryLogs: List<WorkoutSessionLog> = emptyList(),
    val inputMode: InputMode = InputMode.LIVE_CAMERA,
    val useFrontCamera: Boolean = true,
    val selectedVideoUri: Uri? = null,
    val showCalibrationSheet: Boolean = false,
    val showDebugDrawer: Boolean = false,
    val usedManualUnverifiedTap: Boolean = false,
    val plankDiagnostics: PlankDiagnostics = PlankDiagnostics(
        mode = PlankMode.CAMERA_ASSISTED,
        status = PlankIntegrityStatus.IDLE,
        holdSeconds = 0f,
        accumulatedHoldMs = 0L,
        breakCount = 0,
        bodyAngleDeg = null,
        elbowAngleDeg = null,
        warningMessage = null
    ),
    val skeleton: SkeletonFrame = emptySkeleton(plan.sets.first().exercise)
) {
    val currentSet: WorkoutSetPlan
        get() = plan.sets[currentSetIndex.coerceIn(0, plan.sets.lastIndex)]

    val currentExercise: ExerciseType
        get() = currentSet.exercise

    val displayCount: Int
        get() = if (currentExercise.isHoldExercise) plankDiagnostics.holdSeconds.roundToInt() else skeleton.reps

    val remainingInSet: Int?
        get() {
            if (plan.templateType == WorkoutTemplateType.FREE_COUNT || currentSet.isTimeLimitMode) return null
            if (currentSet.targetValue <= 0) return null
            return (currentSet.targetValue - displayCount).coerceAtLeast(0)
        }

    val setsRemaining: Int
        get() = (plan.sets.size - currentSetIndex).coerceAtLeast(0)
}

private fun emptySkeleton(exercise: ExerciseType) = SkeletonFrame(
    landmarks = emptyMap(),
    primaryAngleDeg = null,
    rawAngleDeg = null,
    alignmentAngleDeg = null,
    elbowAngleDeg = null,
    pivotLandmark = null,
    trackedSide = "--",
    activeBones = emptyList(),
    phase = if (exercise.isHoldExercise) RepPhase.PAUSED else RepPhase.NO_POSE,
    reps = 0,
    holdSeconds = 0f,
    warningMessage = null,
    isBodyVisible = false,
    isFormGood = true,
    fps = 0
)

class RepForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LocalProgressStore(application)
    private val rankLadderStore = RankLadderStore(application)
    private val drinksStore = DrinksStore(application)
    private val voiceCoach = VoiceCoach(application)
    private val poseEngine = PoseEngine()

    private val _progress = MutableStateFlow(store.load())
    val progress: StateFlow<UserProgress> = _progress.asStateFlow()

    private val _rankLadder = MutableStateFlow(rankLadderStore.load())
    val rankLadder: StateFlow<List<RankEntry>> = _rankLadder.asStateFlow()

    private val _drinkEntries = MutableStateFlow(drinksStore.load())
    val drinkEntries: StateFlow<List<DrinkEntry>> = _drinkEntries.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _selectedExercise = MutableStateFlow(ExerciseType.PUSHUPS)
    val selectedExercise: StateFlow<ExerciseType> = _selectedExercise.asStateFlow()

    private val _activeWorkout = MutableStateFlow<ActiveWorkoutState?>(null)
    val activeWorkout: StateFlow<ActiveWorkoutState?> = _activeWorkout.asStateFlow()

    private val _workoutDetailsPlan = MutableStateFlow<WorkoutPlan?>(null)
    val workoutDetailsPlan: StateFlow<WorkoutPlan?> = _workoutDetailsPlan.asStateFlow()

    private val _showDrinksSubTab = MutableStateFlow(false)
    val showDrinksSubTab: StateFlow<Boolean> = _showDrinksSubTab.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _showBackupSheet = MutableStateFlow(false)
    val showBackupSheet: StateFlow<Boolean> = _showBackupSheet.asStateFlow()

    private val _backupFeedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    val backupFeedback: StateFlow<Pair<String, Boolean>?> = _backupFeedback.asStateFlow()

    private val _showCustomBuilderSheet = MutableStateFlow(false)
    val showCustomBuilderSheet: StateFlow<Boolean> = _showCustomBuilderSheet.asStateFlow()

    private val _showQuickLogSheet = MutableStateFlow(false)
    val showQuickLogSheet: StateFlow<Boolean> = _showQuickLogSheet.asStateFlow()

    private val _showPassportSheet = MutableStateFlow(false)
    val showPassportSheet: StateFlow<Boolean> = _showPassportSheet.asStateFlow()

    private var timerJob: Job? = null
    private var plankTickJob: Job? = null

    init {
        voiceCoach.isMuted = _progress.value.voiceMuted
        voiceCoach.chimesEnabled = _progress.value.tempoChimesEnabled
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun openDrinksInProgram() {
        _showDrinksSubTab.value = true
        _currentTab.value = AppTab.PROGRAM
    }

    fun setProgramDrinksMode(showDrinks: Boolean) {
        _showDrinksSubTab.value = showDrinks
    }

    fun selectExercise(exercise: ExerciseType) {
        _selectedExercise.value = exercise
    }

    fun openWorkoutDetails(plan: WorkoutPlan) {
        _workoutDetailsPlan.value = plan
    }

    fun closeWorkoutDetails() {
        _workoutDetailsPlan.value = null
    }

    fun setQuickLogSheetVisible(visible: Boolean) {
        _showQuickLogSheet.value = visible
    }

    fun setPassportSheetVisible(visible: Boolean) {
        _showPassportSheet.value = visible
    }

    fun setPlankMode(mode: PlankMode) {
        poseEngine.plankTracker.setMode(mode)
        if (mode == PlankMode.MANUAL) {
            _activeWorkout.update { it?.copy(usedManualUnverifiedTap = true) }
        }
        syncPlankDiagnostics()
    }

    fun toggleManualPlankHold() {
        val current = _activeWorkout.value ?: return
        if (!current.currentExercise.isHoldExercise) return
        poseEngine.plankTracker.toggleManualHold()
        _activeWorkout.update { it?.copy(usedManualUnverifiedTap = true) }
        syncPlankDiagnostics()
        if (poseEngine.plankTracker.status == PlankIntegrityStatus.MANUAL_RUNNING) {
            startPlankUiTicker()
            voiceCoach.playTempoChime()
        } else {
            plankTickJob?.cancel()
        }
    }

    private fun startPlankUiTicker() {
        plankTickJob?.cancel()
        plankTickJob = viewModelScope.launch {
            while (true) {
                delay(200L)
                val current = _activeWorkout.value ?: break
                if (current.isFinished || current.isResting || !current.currentExercise.isHoldExercise) break
                syncPlankDiagnostics()
                val snap = poseEngine.plankTracker.snapshot()
                if (!current.currentSet.isTimeLimitMode && current.currentSet.targetValue > 0 &&
                    snap.holdSeconds.roundToInt() >= current.currentSet.targetValue
                ) {
                    completeCurrentSet()
                    break
                }
            }
        }
    }

    private fun syncPlankDiagnostics() {
        val diag = poseEngine.plankTracker.snapshot()
        _activeWorkout.update { state ->
            state?.copy(
                plankDiagnostics = diag,
                skeleton = state.skeleton.copy(
                    holdSeconds = diag.holdSeconds,
                    phase = if (diag.status.isHolding) RepPhase.HOLD else RepPhase.PAUSED,
                    isFormGood = diag.status.isHolding,
                    warningMessage = diag.warningMessage
                )
            )
        }
    }

    fun toggleVoiceMute() {
        val nextMuted = !_progress.value.voiceMuted
        voiceCoach.isMuted = nextMuted
        val updated = _progress.value.copy(voiceMuted = nextMuted)
        _progress.value = updated
        store.save(updated)
        if (!nextMuted) voiceCoach.speakCoachCue("Voice coach active")
    }

    fun toggleTempoChimes() {
        val next = !_progress.value.tempoChimesEnabled
        voiceCoach.chimesEnabled = next
        val updated = _progress.value.copy(tempoChimesEnabled = next)
        _progress.value = updated
        store.save(updated)
        if (next) voiceCoach.playTempoChime()
    }

    fun toggleAnnounceRemainingReps() {
        val next = !_progress.value.announceRemainingReps
        val updated = _progress.value.copy(announceRemainingReps = next)
        _progress.value = updated
        store.save(updated)
    }

    fun toggleReducedMotion() {
        val next = !_progress.value.reducedMotion
        val updated = _progress.value.copy(reducedMotion = next)
        _progress.value = updated
        store.save(updated)
    }

    fun toggleCompactDensity() {
        val next = !_progress.value.compactDensity
        val updated = _progress.value.copy(compactDensity = next)
        _progress.value = updated
        store.save(updated)
    }

    fun selectAmbientTint(option: AmbientTintOption) {
        val updated = _progress.value.copy(activeAmbientTint = option)
        _progress.value = updated
        store.save(updated)
    }

    fun selectCrestStyle(style: CrestEngravingStyle) {
        val updated = _progress.value.copy(activeCrestStyle = style)
        _progress.value = updated
        store.save(updated)
    }

    fun saveRewardPerk(perk: RewardPerk) {
        val list = _progress.value.rewardPerks.toMutableList()
        val idx = list.indexOfFirst { it.id == perk.id }
        if (idx >= 0) list[idx] = perk else list.add(0, perk)
        val updated = _progress.value.copy(rewardPerks = list)
        _progress.value = updated
        store.save(updated)
        _statusBanner.value = "Saved reward: ${perk.title}"
    }

    fun toggleClaimPerk(perkId: String) {
        val list = _progress.value.rewardPerks.map {
            if (it.id == perkId) it.copy(isClaimed = !it.isClaimed) else it
        }
        val updated = _progress.value.copy(rewardPerks = list)
        _progress.value = updated
        store.save(updated)
    }

    fun deleteRewardPerk(perkId: String) {
        val updated = _progress.value.copy(
            rewardPerks = _progress.value.rewardPerks.filterNot { it.id == perkId }
        )
        _progress.value = updated
        store.save(updated)
        _statusBanner.value = "Reward removed"
    }

    fun updateRankLadderJson(rawJson: String): Result<Unit> {
        val parsed = RepStandardRankEngine.parseLadderJson(rawJson)
        return parsed.mapCatching { list ->
            rankLadderStore.saveAtomic(list).getOrThrow()
            _rankLadder.value = list
            _statusBanner.value = "Updated rank_ladder.json (${list.size} ranks)"
        }
    }

    fun resetRankLadder() {
        val defaults = rankLadderStore.resetToDefault()
        _rankLadder.value = defaults
        _statusBanner.value = "Rank ladder reset to defaults"
    }

    fun exportRankLadderJson(): String = rankLadderStore.exportJson(_rankLadder.value)

    fun setCustomBuilderVisible(visible: Boolean) {
        _showCustomBuilderSheet.value = visible
    }

    fun saveCustomRoutine(routine: CustomWorkoutRoutine) {
        val existing = _progress.value.customRoutines.toMutableList()
        val idx = existing.indexOfFirst { it.id == routine.id }
        val stamped = routine.copy(updatedAtMillis = System.currentTimeMillis())
        if (idx >= 0) existing[idx] = stamped else existing.add(0, stamped)
        val updated = _progress.value.copy(customRoutines = existing)
        _progress.value = updated
        store.save(updated)
        _statusBanner.value = "Saved \"${stamped.name}\""
    }

    fun duplicateCustomRoutine(routineId: String) {
        val src = _progress.value.customRoutines.firstOrNull { it.id == routineId } ?: return
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} (Copy)",
            blocks = src.blocks.map { it.copy(id = UUID.randomUUID().toString()) },
            updatedAtMillis = System.currentTimeMillis()
        )
        saveCustomRoutine(copy)
    }

    fun deleteCustomRoutine(routineId: String) {
        val updated = _progress.value.copy(
            customRoutines = _progress.value.customRoutines.filterNot { it.id == routineId }
        )
        _progress.value = updated
        store.save(updated)
        _statusBanner.value = "Routine deleted"
    }

    fun saveSessionAudit(sessionId: String, actualRepsOverride: Int?, auditNotes: String) {
        val updated = store.updateSessionAudit(_progress.value, sessionId, actualRepsOverride, auditNotes)
        _progress.value = updated
        _statusBanner.value = "Audit saved locally"
    }

    fun logQuickWorkout(
        exercise: ExerciseType,
        sets: Int,
        repsOrSeconds: Int,
        rpe: Int,
        notes: String
    ) {
        val (updated, log) = store.recordSession(
            current = _progress.value,
            title = "Quick Log • ${exercise.displayName}",
            templateName = "Quick Log",
            exercise = exercise,
            totalUnits = repsOrSeconds.coerceAtLeast(1),
            setsCompleted = sets.coerceAtLeast(1),
            updatePersonalMax = false,
            isVerified = false,
            rpe = rpe,
            isAborted = false,
            auditNotes = notes
        )
        _progress.value = updated
        val unit = if (exercise.isHoldExercise) "s" else " reps"
        val prSuffix = if (log.isNewPr && log.prDiff > 0) " • PR +${log.prDiff}" else ""
        _statusBanner.value = "Logged ${log.totalRepsOrSeconds}$unit (unverified) • +${log.spEarned} SP$prSuffix"
    }

    fun logAbortedSet(exercise: ExerciseType) {
        val (updated, _) = store.recordSession(
            current = _progress.value,
            title = "Aborted Set • ${exercise.displayName}",
            templateName = "Aborted",
            exercise = exercise,
            totalUnits = 0,
            setsCompleted = 1,
            updatePersonalMax = false,
            isVerified = false,
            rpe = null,
            isAborted = true,
            auditNotes = "Set aborted — multiplier frozen until next clean session"
        )
        _progress.value = updated
        _statusBanner.value = "Multiplier frozen at ${RepStandardRankEngine.formatMultiplier(updated.consistencyMultiplier)}"
    }

    fun exportWorkoutsJson(): String = store.exportWorkoutsJson(_progress.value)

    fun exportWorkoutsCsv(): String = store.exportWorkoutsCsv(_progress.value)

    fun addDrinkEntry(entry: DrinkEntry) {
        val updated = listOf(entry) + _drinkEntries.value
        drinksStore.saveAtomic(updated).onSuccess {
            _drinkEntries.value = updated
            _statusBanner.value = "Logged ${entry.brand} ${entry.variant} (${entry.volumeMl} ml)"
        }.onFailure { err ->
            _statusBanner.value = "Failed to save drink: ${err.localizedMessage ?: "Storage error"}"
        }
    }

    fun removeDrinkEntry(entryId: String) {
        val updated = _drinkEntries.value.filterNot { it.id == entryId }
        drinksStore.saveAtomic(updated).onSuccess {
            _drinkEntries.value = updated
            _statusBanner.value = "Removed 1 drink entry"
        }.onFailure { err ->
            _statusBanner.value = "Failed to update log: ${err.localizedMessage ?: "Storage error"}"
        }
    }

    fun exportDrinksCsv(): String = drinksStore.exportCsv(_drinkEntries.value)

    fun exportDrinksJson(): String = drinksStore.exportJson(_drinkEntries.value)

    fun startWorkout(plan: WorkoutPlan) {
        timerJob?.cancel()
        plankTickJob?.cancel()
        _workoutDetailsPlan.value = null
        val firstSet = plan.sets.first()
        val cal = firstSet.calibrationOverride
            ?: _progress.value.calibrations[firstSet.exercise]
            ?: CalibrationConfig.defaultFor(firstSet.exercise)
        poseEngine.configure(firstSet.exercise, cal, resetCounters = true)
        if (firstSet.exercise.isHoldExercise) {
            poseEngine.plankTracker.setMode(PlankMode.CAMERA_ASSISTED)
        }

        _activeWorkout.value = ActiveWorkoutState(
            plan = plan,
            currentSetIndex = 0,
            timeLimitRemaining = if (firstSet.isTimeLimitMode) firstSet.targetValue else null,
            plankDiagnostics = poseEngine.plankTracker.snapshot(),
            skeleton = emptySkeleton(firstSet.exercise)
        )
        voiceCoach.playRestChime(isStartingRest = false)
        voiceCoach.speakCoachCue("Starting ${firstSet.exercise.displayName}.")
        if (firstSet.isTimeLimitMode) {
            startTimeLimitCountdown(firstSet.targetValue)
        }
    }

    fun exitWorkout() {
        val current = _activeWorkout.value
        timerJob?.cancel()
        plankTickJob?.cancel()
        poseEngine.plankTracker.pause()
        if (current != null && !current.isFinished && current.displayCount == 0 && current.completedSetsCount == 0) {
            _activeWorkout.value = null
            return
        }
        if (current != null && !current.isFinished) {
            logAbortedSet(current.currentExercise)
        }
        _activeWorkout.value = null
    }

    fun setInputMode(mode: InputMode) {
        _activeWorkout.update { it?.copy(inputMode = mode) }
        poseEngine.resetCounters()
        syncPlankDiagnostics()
    }

    fun toggleCameraLens() {
        _activeWorkout.update { it?.copy(useFrontCamera = !it.useFrontCamera) }
    }

    fun setTestVideoUri(uri: Uri?) {
        poseEngine.resetCounters()
        _activeWorkout.update { state ->
            state?.copy(
                selectedVideoUri = uri,
                inputMode = if (uri != null) InputMode.TEST_VIDEO else state.inputMode
            )
        }
        syncPlankDiagnostics()
    }

    fun setCalibrationSheetVisible(visible: Boolean) {
        _activeWorkout.update { it?.copy(showCalibrationSheet = visible) }
    }

    fun setDebugDrawerVisible(visible: Boolean) {
        _activeWorkout.update { it?.copy(showDebugDrawer = visible) }
    }

    fun toggleTrackingPause() {
        val current = _activeWorkout.value ?: return
        val nextPaused = !current.isTrackingPaused
        if (nextPaused && current.currentExercise.isHoldExercise) {
            poseEngine.plankTracker.pause()
        }
        _activeWorkout.update { it?.copy(isTrackingPaused = nextPaused) }
        syncPlankDiagnostics()
        voiceCoach.playTempoChime()
        voiceCoach.speakCoachCue(if (nextPaused) "Paused" else "Tracking active")
    }

    fun setBackupSheetVisible(visible: Boolean) {
        _showBackupSheet.value = visible
        if (!visible) _backupFeedback.value = null
    }

    fun updateCalibration(exercise: ExerciseType, config: CalibrationConfig) {
        val nextMap = _progress.value.calibrations.toMutableMap()
        nextMap[exercise] = config
        val updated = _progress.value.copy(calibrations = nextMap)
        _progress.value = updated
        store.save(updated)
        if (_activeWorkout.value?.currentExercise == exercise) {
            poseEngine.updateCalibration(config)
        }
    }

    fun resetCalibration(exercise: ExerciseType) {
        updateCalibration(exercise, CalibrationConfig.defaultFor(exercise))
    }

    fun onPoseDetected(rawLandmarks: Map<BodyLandmark, JointPoint>, timestampMs: Long = System.currentTimeMillis()) {
        val current = _activeWorkout.value ?: return
        if (current.isResting || current.isFinished || current.isTrackingPaused) return

        val result = poseEngine.processFrame(rawLandmarks, timestampMs)
        val diag = poseEngine.plankTracker.snapshot()
        _activeWorkout.update { it?.copy(skeleton = result.snapshot, plankDiagnostics = diag) }

        if (result.justCompletedRep) {
            val remaining = if (current.plan.templateType != WorkoutTemplateType.FREE_COUNT &&
                !current.currentSet.isTimeLimitMode && current.currentSet.targetValue > 0
            ) {
                (current.currentSet.targetValue - result.snapshot.reps).coerceAtLeast(0)
            } else null

            voiceCoach.playTempoChime()
            voiceCoach.speakRepWithPacing(
                repNumber = result.snapshot.reps,
                remainingInSet = remaining,
                announceRemaining = _progress.value.announceRemainingReps
            )
            checkAutoSetCompletion(result.snapshot.reps)
        } else if (current.currentExercise.isHoldExercise && !current.currentSet.isTimeLimitMode && current.currentSet.targetValue > 0) {
            if (diag.holdSeconds.roundToInt() >= current.currentSet.targetValue) {
                completeCurrentSet()
            }
        }

        result.newWarningSpoken?.let { voiceCoach.speakWarning(it) }
    }

    fun onManualRepTap() {
        val current = _activeWorkout.value ?: return
        if (current.isResting || current.isFinished) return

        if (current.currentExercise.isHoldExercise) {
            poseEngine.plankTracker.addManualSeconds(5)
            _activeWorkout.update { it?.copy(usedManualUnverifiedTap = true) }
            syncPlankDiagnostics()
            val sec = poseEngine.plankTracker.holdSeconds.roundToInt()
            voiceCoach.playTempoChime()
            voiceCoach.speakCoachCue("$sec seconds")
            if (!current.currentSet.isTimeLimitMode && current.currentSet.targetValue > 0 && sec >= current.currentSet.targetValue) {
                completeCurrentSet()
            }
        } else {
            poseEngine.incrementManualRep()
            val newReps = poseEngine.repCount
            _activeWorkout.update { state ->
                state?.copy(
                    usedManualUnverifiedTap = true,
                    skeleton = state.skeleton.copy(
                        reps = newReps,
                        phase = RepPhase.REP_COMPLETE,
                        isFormGood = true
                    )
                )
            }
            val remaining = if (current.plan.templateType != WorkoutTemplateType.FREE_COUNT &&
                !current.currentSet.isTimeLimitMode && current.currentSet.targetValue > 0
            ) {
                (current.currentSet.targetValue - newReps).coerceAtLeast(0)
            } else null
            voiceCoach.playTempoChime()
            voiceCoach.speakRepWithPacing(newReps, remaining, _progress.value.announceRemainingReps)
            checkAutoSetCompletion(newReps)
        }
    }

    fun resetCurrentSet() {
        val current = _activeWorkout.value ?: return
        plankTickJob?.cancel()
        poseEngine.resetCounters()
        _activeWorkout.update { state ->
            state?.copy(
                skeleton = emptySkeleton(current.currentExercise),
                plankDiagnostics = poseEngine.plankTracker.snapshot(),
                timeLimitRemaining = if (current.currentSet.isTimeLimitMode) current.currentSet.targetValue else null
            )
        }
        if (current.currentSet.isTimeLimitMode) {
            startTimeLimitCountdown(current.currentSet.targetValue)
        }
    }

    private fun checkAutoSetCompletion(reps: Int) {
        val current = _activeWorkout.value ?: return
        if (current.plan.templateType == WorkoutTemplateType.FREE_COUNT) return
        if (current.currentSet.isTimeLimitMode) return
        if (current.currentSet.targetValue > 0 && reps >= current.currentSet.targetValue) {
            completeCurrentSet()
        }
    }

    fun completeCurrentSet() {
        val current = _activeWorkout.value ?: return
        if (current.isFinished) return
        timerJob?.cancel()
        plankTickJob?.cancel()
        poseEngine.plankTracker.pause()

        val unitsThisSet = current.displayCount
        val ex = current.currentExercise
        val updatedTotals = current.totalSessionUnitsByExercise.toMutableMap()
        updatedTotals[ex] = (updatedTotals[ex] ?: 0) + unitsThisSet

        val nextCompletedSets = current.completedSetsCount + 1
        val isLastSet = current.currentSetIndex >= current.plan.sets.lastIndex

        if (isLastSet || current.plan.templateType == WorkoutTemplateType.FREE_COUNT) {
            finishWorkout(updatedTotals, nextCompletedSets)
        } else {
            val restSec = current.currentSet.restSecondsAfter
            voiceCoach.playRestChime(isStartingRest = true)
            if (restSec > 0) {
                _activeWorkout.update {
                    it?.copy(
                        totalSessionUnitsByExercise = updatedTotals,
                        completedSetsCount = nextCompletedSets,
                        isResting = true,
                        restSecondsRemaining = restSec,
                        timeLimitRemaining = null
                    )
                }
                startRestCountdown(restSec)
            } else {
                advanceToNextSet(updatedTotals, nextCompletedSets)
            }
        }
    }

    fun skipRest() {
        val current = _activeWorkout.value ?: return
        if (!current.isResting) return
        timerJob?.cancel()
        advanceToNextSet(current.totalSessionUnitsByExercise, current.completedSetsCount)
    }

    private fun advanceToNextSet(updatedTotals: Map<ExerciseType, Int>, completedSets: Int) {
        val current = _activeWorkout.value ?: return
        val nextIndex = (current.currentSetIndex + 1).coerceAtMost(current.plan.sets.lastIndex)
        val nextSet = current.plan.sets[nextIndex]
        val cal = nextSet.calibrationOverride
            ?: _progress.value.calibrations[nextSet.exercise]
            ?: CalibrationConfig.defaultFor(nextSet.exercise)
        poseEngine.configure(nextSet.exercise, cal, resetCounters = true)

        _activeWorkout.update {
            it?.copy(
                currentSetIndex = nextIndex,
                totalSessionUnitsByExercise = updatedTotals,
                completedSetsCount = completedSets,
                isResting = false,
                restSecondsRemaining = 0,
                timeLimitRemaining = if (nextSet.isTimeLimitMode) nextSet.targetValue else null,
                plankDiagnostics = poseEngine.plankTracker.snapshot(),
                skeleton = emptySkeleton(nextSet.exercise)
            )
        }
        voiceCoach.playRestChime(isStartingRest = false)
        if (nextSet.isTimeLimitMode) startTimeLimitCountdown(nextSet.targetValue)
    }

    private fun finishWorkout(totalsByExercise: Map<ExerciseType, Int>, completedSets: Int) {
        val current = _activeWorkout.value ?: return
        val logs = mutableListOf<WorkoutSessionLog>()
        var progressSnapshot = _progress.value
        val isBaseline = current.plan.templateType == WorkoutTemplateType.BASELINE_TEST
        val isVerifiedSession = !current.usedManualUnverifiedTap

        val nonZeroEntries = totalsByExercise.entries.filter { it.value > 0 }
        if (nonZeroEntries.isEmpty()) {
            _activeWorkout.update { it?.copy(isFinished = true, isResting = false, summaryLogs = emptyList()) }
            return
        }

        nonZeroEntries.forEach { (exercise, total) ->
            val (updated, log) = store.recordSession(
                current = progressSnapshot,
                title = current.plan.title,
                templateName = current.plan.templateType.label,
                exercise = exercise,
                totalUnits = total,
                setsCompleted = if (nonZeroEntries.size == 1) completedSets else 1,
                updatePersonalMax = isBaseline,
                isVerified = isVerifiedSession
            )
            progressSnapshot = updated
            logs += log
        }

        _progress.value = progressSnapshot
        _activeWorkout.update {
            it?.copy(
                totalSessionUnitsByExercise = totalsByExercise,
                completedSetsCount = completedSets,
                isResting = false,
                isFinished = true,
                summaryLogs = logs
            )
        }
        voiceCoach.playRestChime(isStartingRest = false)
        voiceCoach.speakCoachCue("Workout complete.")
    }

    private fun startRestCountdown(seconds: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _activeWorkout.update { it?.copy(restSecondsRemaining = remaining) }
                if (remaining in 1..3) voiceCoach.playTempoChime()
            }
            val current = _activeWorkout.value ?: return@launch
            if (current.isResting) {
                advanceToNextSet(current.totalSessionUnitsByExercise, current.completedSetsCount)
            }
        }
    }

    private fun startTimeLimitCountdown(seconds: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _activeWorkout.update { it?.copy(timeLimitRemaining = remaining) }
                if (remaining in 1..3) voiceCoach.playTempoChime()
            }
            completeCurrentSet()
        }
    }

    fun exportBackupJson(): String = store.exportJson(_progress.value)

    fun notifyBackupExportSuccess() {
        _backupFeedback.value = "Exported backup JSON successfully." to false
        _statusBanner.value = "Backup exported"
    }

    fun notifyBackupError(message: String) {
        _backupFeedback.value = message to true
        _statusBanner.value = message
    }

    fun importBackupJson(json: String) {
        if (!json.contains("\"version\"")) {
            val msg = "Invalid file: missing schema version field."
            _backupFeedback.value = msg to true
            _statusBanner.value = msg
            return
        }
        store.importJson(json).onSuccess { restored ->
            _progress.value = restored
            voiceCoach.isMuted = restored.voiceMuted
            voiceCoach.chimesEnabled = restored.tempoChimesEnabled
            val msg = "Restored ${restored.sessions.size} sessions."
            _backupFeedback.value = msg to false
            _statusBanner.value = msg
        }.onFailure { err ->
            val msg = "Import failed: ${err.message ?: "Invalid JSON"}"
            _backupFeedback.value = msg to true
            _statusBanner.value = msg
        }
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        plankTickJob?.cancel()
        poseEngine.plankTracker.pause()
        voiceCoach.release()
    }
}
