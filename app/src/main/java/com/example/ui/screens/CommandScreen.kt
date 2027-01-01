package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExerciseType
import com.example.data.LocalProgressStore
import com.example.data.RankEntry
import com.example.data.RepStandardRankEngine
import com.example.data.UserProgress
import com.example.data.WorkoutPlan
import com.example.engine.WorkoutGenerator
import com.example.ui.components.AmberBadge
import com.example.ui.components.CharcoalHeroCard
import com.example.ui.components.CrestMark
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassHudPill
import com.example.ui.components.TierBadge
import com.example.ui.components.VerificationChip
import com.example.ui.components.estimateWorkoutMinutes
import com.example.ui.components.tierAccentColor
import com.example.ui.components.tierAccentOnDark
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkOnDarkSecondary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val DAILY_QUOTES = listOf(
    "Standards rise one clean rep at a time.",
    "Your lowest lift sets your rank. Train the weak link.",
    "Consistency beats spikes. Protect your streak.",
    "Full depth, calm breath, honest logs.",
    "Every clean session earns momentum toward your next crest."
)

private data class WeekDayChip(
    val dateKey: String,
    val letter: String,
    val dayNumber: String,
    val isToday: Boolean,
    val isCompleted: Boolean
)

@Composable
fun CommandScreen(
    progress: UserProgress,
    rankLadder: List<RankEntry>,
    selectedExercise: ExerciseType,
    todayDrinksCount: Int = 0,
    onStartWorkout: (WorkoutPlan) -> Unit,
    onOpenWorkoutDetails: (WorkoutPlan) -> Unit,
    onOpenQuickLog: () -> Unit,
    onOpenPassport: () -> Unit,
    onOpenDrinks: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val evaluation = remember(progress.verifiedPersonalMax, progress.personalMax, rankLadder) {
        progress.bottleneckEvaluation(rankLadder)
    }
    val todayKey = remember { LocalProgressStore.todayDateKey() }
    val questDone = progress.completedSessionsOnDate(todayKey) > 0
    val dailyPlan = remember(progress.personalMax, evaluation.bottleneckExercise) {
        WorkoutGenerator.generateDailyChallenge(progress)
    }
    val bottleneckPlan = remember(progress.personalMax, evaluation.bottleneckExercise) {
        WorkoutGenerator.generateBaselineTest(evaluation.bottleneckExercise)
    }
    val dailyMinutes = remember(dailyPlan) { estimateWorkoutMinutes(dailyPlan) }
    val weekDays = remember(progress.activeWorkoutDates, todayKey) {
        buildCurrentWeekStrip(progress.activeWorkoutDates.toSet(), todayKey)
    }

    val rankLevel = (evaluation.currentRankIndex + 1).coerceAtLeast(1)
    val rankPillLabel = if (evaluation.isBelowFirstRank) {
        "${evaluation.currentRank.emoji} UNRANKED · LVL 0"
    } else {
        "${evaluation.currentRank.emoji} ${evaluation.currentRank.title.uppercase()} · LVL $rankLevel"
    }
    val sectionGap = if (progress.compactDensity) 16.dp else 24.dp
    val cardPad = if (progress.compactDensity) 16.dp else 20.dp

    val dailyQuote = remember {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        DAILY_QUOTES[day % DAILY_QUOTES.size]
    }
    val statusLine = remember(progress.multiplierFrozen, progress.consistencyMultiplier, dailyQuote) {
        if (progress.multiplierFrozen) {
            "Multiplier frozen at ${RepStandardRankEngine.formatMultiplier(progress.consistencyMultiplier)} — complete one recovery session to resume."
        } else {
            dailyQuote
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCanvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(sectionGap)
    ) {
        // 1. Top Hero Row: Rank (left) + Streak & Streak Shields (right)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassHudPill(
                        text = rankPillLabel,
                        accent = InkPrimary,
                        backgroundColor = SurfaceWhite,
                        borderColor = CardBorder,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_top_rank_pill")
                    )
                    GlassHudPill(
                        text = "🔥 ${progress.currentStreakDays}",
                        accent = AmberDeep,
                        backgroundColor = AmberSoft,
                        borderColor = AmberAccent.copy(alpha = 0.45f),
                        modifier = Modifier
                            .clickable(onClick = onOpenProgress)
                            .testTag("home_top_streak_pill")
                    )
                    GlassHudPill(
                        text = "🛡️ ${progress.streakShields}",
                        accent = InkPrimary,
                        backgroundColor = SurfaceWhite,
                        borderColor = CardBorder,
                        modifier = Modifier
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_top_shields_pill")
                    )
                }

                // 2. Week Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekDays.forEach { day ->
                        val bgColor = when {
                            day.isToday -> AmberAccent
                            day.isCompleted -> CharcoalHero
                            else -> SurfaceWhite
                        }
                        val fgColor = when {
                            day.isToday -> CharcoalHero
                            day.isCompleted -> InkOnDark
                            else -> InkSecondary
                        }
                        val borderColor = when {
                            day.isToday -> AmberDeep
                            day.isCompleted -> CharcoalHero
                            else -> CardBorder
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = day.letter,
                                style = MaterialTheme.typography.labelSmall,
                                color = fgColor.copy(alpha = if (day.isToday || day.isCompleted) 0.9f else 0.75f),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = day.dayNumber,
                                style = MaterialTheme.typography.titleSmall.tnum(),
                                fontWeight = FontWeight.Bold,
                                color = fgColor,
                                maxLines = 1,
                                softWrap = false
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day.isCompleted) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Completed",
                                        tint = if (day.isToday) CharcoalHero else AmberAccent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else if (day.isToday) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(CharcoalHero)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Prominent Dark Primary CTA directly below hero / week strip
                Button(
                    onClick = { onStartWorkout(dailyPlan) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalHero,
                        contentColor = InkOnDark
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("home_start_workout_cta")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = AmberAccent,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = "Start workout",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 4. Clean Home Workout Card (with Details button -> WorkoutDetailsSheet)
        item {
            GlassCard(
                contentPadding = PaddingValues(cardPad)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmberBadge(text = if (questDone) "DONE TODAY" else "TODAY'S SESSION")
                    Text(
                        text = "~$dailyMinutes min",
                        style = MaterialTheme.typography.labelMedium.tnum(),
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = dailyPlan.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${dailyPlan.sets.size} exercises • Bodyweight circuit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenWorkoutDetails(dailyPlan) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_workout_details_button")
                    ) {
                        Text(
                            text = "Details",
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenQuickLog,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_quick_log_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp).padding(end = 2.dp))
                        Text(
                            text = "Quick log",
                            color = InkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 5. Deep Charcoal Bottleneck & Rank Hero Card
        item {
            val bn = evaluation.liftStandings.first { it.exercise == evaluation.bottleneckExercise }
            val accentOnDark = tierAccentOnDark(evaluation.tier)
            CharcoalHeroCard(
                contentPadding = PaddingValues(cardPad),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenWorkoutDetails(bottleneckPlan) }
                    .testTag("home_bottleneck_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TierBadge(tier = evaluation.tier, onDark = true)
                        Text(
                            text = if (evaluation.isBelowFirstRank) "Unranked" else evaluation.currentRank.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkOnDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val targetText = bn.nextRank?.let { next ->
                            val tVal = if (bn.exercise.isHoldExercise) {
                                RepStandardRankEngine.formatPlankSeconds(next.thresholdFor(bn.exercise))
                            } else {
                                "${next.thresholdFor(bn.exercise)}"
                            }
                            "Bottleneck: ${bn.exercise.displayName} → $tVal"
                        } ?: "Top standard reached"
                        Text(
                            text = targetText,
                            style = MaterialTheme.typography.bodyMedium.tnum(),
                            color = InkOnDarkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CrestMark(
                        emoji = evaluation.currentRank.emoji,
                        tier = evaluation.tier,
                        style = progress.activeCrestStyle,
                        onDark = true,
                        size = 64.dp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenPassport)
                            .testTag("home_passport_crest")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { evaluation.overallProgressToNext },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = AmberAccent,
                    trackColor = Color.White.copy(alpha = 0.14f)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${evaluation.currentRank.percentileLabel} • ${progress.totalSp} SP",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = InkOnDarkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = evaluation.nextRank?.let { "NEXT: ${it.title.uppercase()}" } ?: "MAX",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentOnDark,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 6. 5-Lift Standards Overview (Push-ups, Squats, Sit-ups, Crunches, Plank)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FIVE STANDARD LIFTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                    Text(
                        text = "5-GATE RANK",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted
                    )
                }

                evaluation.liftStandings.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { st ->
                            val isBn = st.exercise == evaluation.bottleneckExercise
                            val valText = if (st.exercise.isHoldExercise) {
                                RepStandardRankEngine.formatPlankSeconds(st.verifiedValue)
                            } else {
                                "${st.verifiedValue}"
                            }
                            val liftAccent = st.rank?.let { tierAccentColor(it.tier) } ?: InkSecondary

                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onOpenWorkoutDetails(WorkoutGenerator.generateSteadySets(st.exercise, progress))
                                    }
                                    .testTag("home_lift_card_${st.exercise.id}"),
                                borderColor = if (isBn) AmberAccent else CardBorder,
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = st.exercise.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isBn) AmberDeep else InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    VerificationChip(isVerified = st.verifiedValue > 0)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = valText,
                                    style = MaterialTheme.typography.headlineLarge.tnum(),
                                    color = InkPrimary
                                )
                                Text(
                                    text = st.rank?.let { "${it.emoji} ${it.title}" } ?: "Unranked",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = liftAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) {
                            // Pair 5th lift (Plank) with Drinks shortcut card for clean balanced grid
                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = onOpenDrinks)
                                    .testTag("home_drinks_tile"),
                                backgroundColor = AmberSoft.copy(alpha = 0.65f),
                                borderColor = AmberAccent.copy(alpha = 0.4f),
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Drinks",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AmberDeep
                                    )
                                    Icon(Icons.Filled.LocalCafe, contentDescription = null, tint = AmberDeep, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "$todayDrinksCount",
                                    style = MaterialTheme.typography.headlineLarge.tnum(),
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Logged today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberDeep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Secondary Shortcut Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeShortcutTile(
                    title = "Passport",
                    meta = "PNG & JSON",
                    icon = Icons.Filled.Badge,
                    onClick = onOpenPassport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_passport_tile")
                )
                HomeShortcutTile(
                    title = "Shields",
                    meta = "${progress.streakShields}/${progress.maxStreakShields} ready",
                    icon = Icons.Filled.ChevronRight,
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_shields_tile")
                )
            }
        }

        // 8. Calm Bottom Status / Quote Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_bottom_status_quote"),
                shape = RoundedCornerShape(16.dp),
                color = WarmCanvasAlt,
                border = BorderStroke(
                    1.dp,
                    if (progress.multiplierFrozen) AmberAccent.copy(alpha = 0.55f) else CardBorder
                )
            ) {
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = if (progress.multiplierFrozen) AmberDeep else InkSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeShortcutTile(
    title: String,
    meta: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WarmCanvasAlt),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun buildCurrentWeekStrip(activeDates: Set<String>, todayKey: String): List<WeekDayChip> {
    val sdfKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val sdfLetter = SimpleDateFormat("EEEEE", Locale.US)
    val sdfDay = SimpleDateFormat("d", Locale.US)
    val cal = Calendar.getInstance()
    cal.firstDayOfWeek = Calendar.MONDAY
    val dow = cal.get(Calendar.DAY_OF_WEEK)
    val offsetFromMonday = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
    cal.add(Calendar.DAY_OF_YEAR, offsetFromMonday)

    return (0..6).map {
        val date = cal.time
        val key = sdfKey.format(date)
        val chip = WeekDayChip(
            dateKey = key,
            letter = sdfLetter.format(date).uppercase(Locale.US),
            dayNumber = sdfDay.format(date),
            isToday = key == todayKey,
            isCompleted = activeDates.contains(key)
        )
        cal.add(Calendar.DAY_OF_YEAR, 1)
        chip
    }
}
