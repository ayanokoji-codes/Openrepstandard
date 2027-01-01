package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.ExerciseType
import com.example.data.LocalProgressStore
import com.example.data.MetallicTier
import com.example.data.RepStandardRankEngine
import com.example.data.RewardPerk
import com.example.data.RewardUnlockConditionType
import com.example.data.UserProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepStandardRankTest {

    @Test
    fun bottleneckRule_usesLowestVerifiedLiftIncludingCrunches() {
        // Push-ups 50, Squats 40, Sit-ups 30, Crunches 20 (Cub), Plank 60s
        val eval = RepStandardRankEngine.evaluateBottleneck(
            verifiedPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 50,
                ExerciseType.SQUATS to 40,
                ExerciseType.SITUPS to 30,
                ExerciseType.CRUNCHES to 20,
                ExerciseType.PLANK to 60
            )
        )
        assertEquals("cub", eval.currentRank.id)
        assertEquals(MetallicTier.NO_STANDARD, eval.tier)
        assertEquals(ExerciseType.CRUNCHES, eval.bottleneckExercise)
        assertEquals("boar", eval.nextRank?.id)
    }

    @Test
    fun eliteTier_requiresCrunchesAndPlankUpToFiveMinutesForSigma() {
        val almostSigma = RepStandardRankEngine.evaluateBottleneck(
            verifiedPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 100,
                ExerciseType.SQUATS to 150,
                ExerciseType.SITUPS to 120,
                ExerciseType.CRUNCHES to 160,
                ExerciseType.PLANK to 270
            )
        )
        assertEquals("final_boss", almostSigma.currentRank.id)
        assertEquals(MetallicTier.ELITE, almostSigma.tier)
        assertEquals(ExerciseType.PLANK, almostSigma.bottleneckExercise)

        val sigma = RepStandardRankEngine.evaluateBottleneck(
            verifiedPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 100,
                ExerciseType.SQUATS to 150,
                ExerciseType.SITUPS to 120,
                ExerciseType.CRUNCHES to 160,
                ExerciseType.PLANK to 300
            )
        )
        assertEquals("sigma", sigma.currentRank.id)
        assertEquals(MetallicTier.ELITE, sigma.tier)
        assertEquals(1f, sigma.overallProgressToNext, 0.001f)
    }

    @Test
    fun unverifiedBestDoesNotPromoteVerifiedBottleneckRank() {
        val eval = RepStandardRankEngine.evaluateBottleneck(
            verifiedPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 10,
                ExerciseType.SQUATS to 25,
                ExerciseType.SITUPS to 15,
                ExerciseType.CRUNCHES to 20,
                ExerciseType.PLANK to 30
            ),
            overallPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 60,
                ExerciseType.SQUATS to 90,
                ExerciseType.SITUPS to 75,
                ExerciseType.CRUNCHES to 100,
                ExerciseType.PLANK to 210
            )
        )
        assertEquals("cub", eval.currentRank.id)
    }

    @Test
    fun multiplier_rampsFreezesOnAbortAndRecoversWithoutWipe() {
        val (m1, f1, d1) = RepStandardRankEngine.nextMultiplierState(1.0f, false, 2, sessionAborted = false, isNewCleanDay = true)
        assertEquals(1.25f, m1, 0.001f)
        assertFalse(f1)
        assertEquals(3, d1)

        val (m2, f2, d2) = RepStandardRankEngine.nextMultiplierState(1.25f, false, 6, sessionAborted = false, isNewCleanDay = true)
        assertEquals(1.5f, m2, 0.001f)
        assertFalse(f2)
        assertEquals(7, d2)

        val (m3, f3, d3) = RepStandardRankEngine.nextMultiplierState(m2, false, d2, sessionAborted = true, isNewCleanDay = false)
        assertEquals(1.5f, m3, 0.001f)
        assertTrue(f3)
        assertEquals(7, d3)

        val (m4, f4, _) = RepStandardRankEngine.nextMultiplierState(m3, f3, d3, sessionAborted = false, isNewCleanDay = true)
        assertEquals(1.5f, m4, 0.001f)
        assertFalse(f4)
    }

    @Test
    fun rankLadderJson_roundTripsFiveLiftsCleanly() {
        val json = RepStandardRankEngine.ladderToJson(RepStandardRankEngine.DEFAULT_LADDER)
        val parsed = RepStandardRankEngine.parseLadderJson(json).getOrThrow()
        assertEquals(18, parsed.size)
        assertEquals("sheep", parsed.first().id)
        assertEquals(8, parsed.first().crunches)
        assertEquals("sigma", parsed.last().id)
        assertEquals(160, parsed.last().crunches)
        assertEquals(300, parsed.last().plankSeconds)
    }

    @Test
    fun streakShields_earnEverySevenDaysAndAutoProtectMissedDay() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LocalProgressStore(ctx)

        // Start with 6 prior active days, 1 shield -> recording today hits day 7 -> earns +1 shield (total 2)
        val priorSixDays = (6 downTo 1).map { LocalProgressStore.dateKeyDaysAgo(it) }
        val base = UserProgress(
            activeWorkoutDates = priorSixDays,
            streakShields = 1,
            maxStreakShields = 3
        )
        val (afterSeventh, _) = store.recordSession(
            current = base,
            title = "Day 7 Crunches",
            templateName = "Steady Sets",
            exercise = ExerciseType.CRUNCHES,
            totalUnits = 25,
            setsCompleted = 1,
            updatePersonalMax = false,
            isVerified = true
        )
        assertEquals(2, afterSeventh.streakShields)
        assertEquals("shield_earned", afterSeventh.shieldAuditLog.first().eventType)

        // Simulate missing yesterday (last workout was 2 days ago) with 2 shields -> auto-consumes 1 shield
        val twoDaysAgo = LocalProgressStore.dateKeyDaysAgo(2)
        val threeDaysAgo = LocalProgressStore.dateKeyDaysAgo(3)
        val gapProgress = UserProgress(
            activeWorkoutDates = listOf(threeDaysAgo, twoDaysAgo),
            streakShields = 2,
            maxStreakShields = 3
        )
        val protected = store.evaluateMissedDayShieldProtection(gapProgress)
        assertEquals(1, protected.streakShields)
        assertTrue(protected.shieldAuditLog.any { it.eventType == "shield_used" })
    }

    @Test
    fun rewardsVault_unlocksByGoldTierOrWeeklySp() {
        val goldEval = RepStandardRankEngine.evaluateBottleneck(
            verifiedPersonalMax = mapOf(
                ExerciseType.PUSHUPS to 40,
                ExerciseType.SQUATS to 65,
                ExerciseType.SITUPS to 50,
                ExerciseType.CRUNCHES to 65,
                ExerciseType.PLANK to 135
            )
        )
        assertEquals(MetallicTier.PROVEN, goldEval.tier)

        val goldPerk = RewardPerk(title = "Gear", conditionType = RewardUnlockConditionType.GOLD_TIER)
        val spPerk = RewardPerk(title = "Rest Pass", conditionType = RewardUnlockConditionType.WEEKLY_SP, targetSp = 500)

        assertTrue(RepStandardRankEngine.isPerkUnlocked(goldPerk, goldEval, weeklySp = 100))
        assertFalse(RepStandardRankEngine.isPerkUnlocked(spPerk, goldEval, weeklySp = 499))
        assertTrue(RepStandardRankEngine.isPerkUnlocked(spPerk, goldEval, weeklySp = 500))
    }
}
