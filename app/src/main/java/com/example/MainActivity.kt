package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CalibrationConfig
import com.example.data.LocalProgressStore
import com.example.engine.WorkoutGenerator
import com.example.ui.AppTab
import com.example.ui.RepForgeViewModel
import com.example.ui.components.BackupSheet
import com.example.ui.components.CustomWorkoutBuilderSheet
import com.example.ui.components.FitnessPassportSheet
import com.example.ui.components.QuickWorkoutLogSheet
import com.example.ui.components.WorkoutDetailsSheet
import com.example.ui.screens.ActiveWorkoutScreen
import com.example.ui.screens.CommandScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.TrainScreen
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.RepStandardTheme
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.WHITE, Color.WHITE)
        )
        setContent {
            RepStandardTheme {
                RepStandardApp()
            }
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItem(AppTab.HOME, R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavItem(AppTab.PROGRESS, R.string.tab_progress, Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_progress"),
    NavItem(AppTab.PROGRAM, R.string.tab_program, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, "nav_program"),
    NavItem(AppTab.PROFILE, R.string.tab_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun RepStandardApp(vm: RepForgeViewModel = viewModel()) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    val rankLadder by vm.rankLadder.collectAsStateWithLifecycle()
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val selectedExercise by vm.selectedExercise.collectAsStateWithLifecycle()
    val activeWorkout by vm.activeWorkout.collectAsStateWithLifecycle()
    val workoutDetailsPlan by vm.workoutDetailsPlan.collectAsStateWithLifecycle()
    val showDrinksSubTab by vm.showDrinksSubTab.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val showBackupSheet by vm.showBackupSheet.collectAsStateWithLifecycle()
    val backupFeedback by vm.backupFeedback.collectAsStateWithLifecycle()
    val showCustomBuilder by vm.showCustomBuilderSheet.collectAsStateWithLifecycle()
    val showQuickLog by vm.showQuickLogSheet.collectAsStateWithLifecycle()
    val showPassport by vm.showPassportSheet.collectAsStateWithLifecycle()
    val drinkEntries by vm.drinkEntries.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val evaluation = remember(progress.verifiedPersonalMax, progress.personalMax, rankLadder) {
        progress.bottleneckEvaluation(rankLadder)
    }
    val todayKey = remember { LocalProgressStore.todayDateKey() }
    val todayDrinksCount = remember(drinkEntries, todayKey) {
        drinkEntries.count { it.dateKey == todayKey }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearStatusBanner()
    }

    val workout = activeWorkout
    if (workout != null) {
        val cal = workout.currentSet.calibrationOverride
            ?: progress.calibrations[workout.currentExercise]
            ?: CalibrationConfig.defaultFor(workout.currentExercise)
        ActiveWorkoutScreen(
            state = workout,
            calibration = cal,
            voiceMuted = progress.voiceMuted,
            tempoChimesEnabled = progress.tempoChimesEnabled,
            announceRemainingReps = progress.announceRemainingReps,
            onBack = vm::exitWorkout,
            onToggleMute = vm::toggleVoiceMute,
            onToggleTempoChimes = vm::toggleTempoChimes,
            onToggleAnnounceRemaining = vm::toggleAnnounceRemainingReps,
            onToggleTrackingPause = vm::toggleTrackingPause,
            onInputModeChange = vm::setInputMode,
            onToggleCameraLens = vm::toggleCameraLens,
            onPickVideo = vm::setTestVideoUri,
            onPoseDetected = vm::onPoseDetected,
            onManualRep = vm::onManualRepTap,
            onResetSet = vm::resetCurrentSet,
            onCompleteSet = vm::completeCurrentSet,
            onSkipRest = vm::skipRest,
            onToggleCalibrationSheet = vm::setCalibrationSheetVisible,
            onToggleDebugDrawer = vm::setDebugDrawerVisible,
            onUpdateCalibration = vm::updateCalibration,
            onResetCalibration = vm::resetCalibration,
            onSetPlankMode = vm::setPlankMode,
            onToggleManualPlankHold = vm::toggleManualPlankHold
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = WarmCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(SurfaceWhite)
                    .navigationBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(CardBorder)
                )
                NavigationBar(
                    containerColor = SurfaceWhite,
                    tonalElevation = 0.dp
                ) {
                    NAV_ITEMS.forEach { item ->
                        val selected = currentTab == item.tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { vm.selectTab(item.tab) },
                            modifier = Modifier.testTag(item.testTag),
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = InkPrimary,
                                selectedTextColor = InkPrimary,
                                indicatorColor = AmberSoft,
                                unselectedIconColor = InkSecondary,
                                unselectedTextColor = InkSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                when (tab) {
                    AppTab.HOME -> CommandScreen(
                        progress = progress,
                        rankLadder = rankLadder,
                        selectedExercise = selectedExercise,
                        todayDrinksCount = todayDrinksCount,
                        onStartWorkout = vm::startWorkout,
                        onOpenWorkoutDetails = vm::openWorkoutDetails,
                        onOpenQuickLog = { vm.setQuickLogSheetVisible(true) },
                        onOpenPassport = { vm.setPassportSheetVisible(true) },
                        onOpenDrinks = vm::openDrinksInProgram,
                        onOpenProgress = { vm.selectTab(AppTab.PROGRESS) },
                        onOpenProfile = { vm.selectTab(AppTab.PROFILE) }
                    )

                    AppTab.PROGRESS -> HistoryScreen(
                        progress = progress,
                        evaluation = evaluation,
                        onOpenPassport = { vm.setPassportSheetVisible(true) },
                        onOpenBackupSheet = { vm.setBackupSheetVisible(true) },
                        onExportWorkoutsJson = vm::exportWorkoutsJson,
                        onExportWorkoutsCsv = vm::exportWorkoutsCsv,
                        onStatusMessage = vm::showMessage,
                        onSaveSessionAudit = vm::saveSessionAudit,
                        onTrainExerciseAgain = { ex ->
                            vm.selectExercise(ex)
                            vm.setProgramDrinksMode(false)
                            vm.selectTab(AppTab.PROGRAM)
                        }
                    )

                    AppTab.PROGRAM -> TrainScreen(
                        selectedExercise = selectedExercise,
                        progress = progress,
                        showDrinksSubTab = showDrinksSubTab,
                        drinkEntries = drinkEntries,
                        onSetProgramDrinksMode = vm::setProgramDrinksMode,
                        onSelectExercise = vm::selectExercise,
                        onStartWorkout = vm::startWorkout,
                        onOpenWorkoutDetails = vm::openWorkoutDetails,
                        onOpenQuickLog = { vm.setQuickLogSheetVisible(true) },
                        onOpenCustomBuilder = { vm.setCustomBuilderVisible(true) },
                        onUpdateCalibration = vm::updateCalibration,
                        onResetCalibration = vm::resetCalibration,
                        onAddDrink = vm::addDrinkEntry,
                        onRemoveDrink = vm::removeDrinkEntry,
                        onExportDrinksCsv = vm::exportDrinksCsv,
                        onExportDrinksJson = vm::exportDrinksJson,
                        onStatusMessage = vm::showMessage
                    )

                    AppTab.PROFILE -> RewardsScreen(
                        progress = progress,
                        rankLadder = rankLadder,
                        onSavePerk = vm::saveRewardPerk,
                        onToggleClaimPerk = vm::toggleClaimPerk,
                        onDeletePerk = vm::deleteRewardPerk,
                        onSelectAmbientTint = vm::selectAmbientTint,
                        onSelectCrestStyle = vm::selectCrestStyle,
                        onToggleCompactDensity = vm::toggleCompactDensity,
                        onToggleReducedMotion = vm::toggleReducedMotion,
                        onUpdateRankLadderJson = vm::updateRankLadderJson,
                        onResetRankLadder = vm::resetRankLadder,
                        onExportRankLadderJson = vm::exportRankLadderJson,
                        onOpenPassport = { vm.setPassportSheetVisible(true) },
                        onOpenBackupSheet = { vm.setBackupSheetVisible(true) }
                    )
                }
            }
        }
    }

    workoutDetailsPlan?.let { plan ->
        WorkoutDetailsSheet(
            plan = plan,
            onStartWorkout = vm::startWorkout,
            onDismiss = vm::closeWorkoutDetails
        )
    }

    if (showQuickLog) {
        QuickWorkoutLogSheet(
            progress = progress,
            initialExercise = selectedExercise,
            onSaveLog = vm::logQuickWorkout,
            onAbortSet = vm::logAbortedSet,
            onDismiss = { vm.setQuickLogSheetVisible(false) }
        )
    }

    if (showPassport) {
        FitnessPassportSheet(
            progress = progress,
            evaluation = evaluation,
            onStatusMessage = vm::showMessage,
            onDismiss = { vm.setPassportSheetVisible(false) }
        )
    }

    if (showCustomBuilder) {
        CustomWorkoutBuilderSheet(
            routines = progress.customRoutines,
            onStartRoutine = { routine -> vm.startWorkout(WorkoutGenerator.fromCustomRoutine(routine)) },
            onSaveRoutine = vm::saveCustomRoutine,
            onDuplicateRoutine = vm::duplicateCustomRoutine,
            onDeleteRoutine = vm::deleteCustomRoutine,
            onDismiss = { vm.setCustomBuilderVisible(false) }
        )
    }

    if (showBackupSheet) {
        BackupSheet(
            progress = progress,
            feedback = backupFeedback,
            onExportJson = vm::exportBackupJson,
            onExportSuccess = vm::notifyBackupExportSuccess,
            onImportJson = vm::importBackupJson,
            onError = vm::notifyBackupError,
            onDismiss = { vm.setBackupSheetVisible(false) }
        )
    }
}
