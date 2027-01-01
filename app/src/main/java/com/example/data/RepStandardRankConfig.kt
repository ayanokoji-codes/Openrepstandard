package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

enum class MetallicTier(
    val id: String,
    val label: String,
    val accentLabel: String
) {
    NO_STANDARD("no_standard", "No Standard", "Bronze"),
    BUILDING("building", "Building", "Silver"),
    PROVEN("proven", "Proven", "Gold"),
    ELITE("elite", "Elite", "Platinum");

    val isGoldOrHigher: Boolean get() = this == PROVEN || this == ELITE

    companion object {
        fun fromId(id: String): MetallicTier =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NO_STANDARD
    }
}

data class RankEntry(
    val id: String,
    val title: String,
    val emoji: String,
    val tier: MetallicTier,
    val percentileLabel: String,
    val pushups: Int,
    val squats: Int,
    val situps: Int,
    val crunches: Int,
    val plankSeconds: Int
) {
    fun thresholdFor(exercise: ExerciseType): Int = when (exercise) {
        ExerciseType.PUSHUPS -> pushups
        ExerciseType.SQUATS -> squats
        ExerciseType.SITUPS -> situps
        ExerciseType.CRUNCHES -> crunches
        ExerciseType.PLANK -> plankSeconds
    }

    fun meets(exercise: ExerciseType, value: Int): Boolean = value >= thresholdFor(exercise)

    fun meetsAll(verifiedMax: Map<ExerciseType, Int>): Boolean =
        ExerciseType.entries.all { ex -> (verifiedMax[ex] ?: 0) >= thresholdFor(ex) }
}

data class LiftRankStanding(
    val exercise: ExerciseType,
    val verifiedValue: Int,
    val unverifiedBestValue: Int,
    val rankIndex: Int, // -1 if below Sheep
    val rank: RankEntry?,
    val nextRank: RankEntry?,
    val gapToNext: Int,
    val progressToNext: Float
)

data class BottleneckEvaluation(
    val currentRank: RankEntry,
    val currentRankIndex: Int,
    val nextRank: RankEntry?,
    val isBelowFirstRank: Boolean,
    val bottleneckExercise: ExerciseType,
    val liftStandings: List<LiftRankStanding>,
    val overallProgressToNext: Float,
    val rankSummaryLabel: String
) {
    val tier: MetallicTier get() = currentRank.tier
}

enum class RewardUnlockConditionType(val id: String, val label: String) {
    GOLD_TIER("gold_tier", "Reach Gold Tier"),
    WEEKLY_SP("weekly_sp", "Weekly SP Quota");

    companion object {
        fun fromId(id: String): RewardUnlockConditionType =
            entries.firstOrNull { it.id == id } ?: WEEKLY_SP
    }
}

data class RewardPerk(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String = "",
    val conditionType: RewardUnlockConditionType = RewardUnlockConditionType.WEEKLY_SP,
    val targetSp: Int = 500,
    val targetRankId: String = "stoic",
    val isClaimed: Boolean = false
)

enum class AmbientTintOption(val id: String, val label: String, val unlockRule: String) {
    TIER_AUTO("tier_auto", "Tier Auto", "Default"),
    OBSIDIAN_NEUTRAL("obsidian", "Charcoal Slate", "Default"),
    BRUSHED_BRONZE("bronze", "Brushed Bronze", "Complete 3 sessions"),
    FORGED_SILVER("silver", "Forged Silver", "Reach Building tier"),
    SOVEREIGN_GOLD("gold", "Sovereign Gold", "Reach Proven tier");

    companion object {
        fun fromId(id: String): AmbientTintOption =
            entries.firstOrNull { it.id == id } ?: TIER_AUTO
    }
}

enum class CrestEngravingStyle(val id: String, val label: String, val unlockRule: String) {
    MINIMAL("minimal", "Minimal Line", "Default"),
    DOUBLE_BEVEL("bevel", "Double Bevel", "500 total SP"),
    MEDALLION("medallion", "Stamped Medallion", "Reach Proven tier");

    companion object {
        fun fromId(id: String): CrestEngravingStyle =
            entries.firstOrNull { it.id == id } ?: MINIMAL
    }
}

object RepStandardRankEngine {

    /**
     * 5-lift RepStandard bottleneck ladder across Push-ups, Squats, Sit-ups, Crunches, and Plank.
     */
    val DEFAULT_LADDER: List<RankEntry> = listOf(
        // No Standard — Bronze
        RankEntry("sheep", "Sheep", "🐑", MetallicTier.NO_STANDARD, "Top 99%", 3, 10, 5, 8, 15),
        RankEntry("stray", "Stray", "🐱", MetallicTier.NO_STANDARD, "Top 97%", 5, 15, 8, 12, 20),
        RankEntry("cub", "Cub", "🧸", MetallicTier.NO_STANDARD, "Top 92%", 10, 25, 15, 20, 30),
        RankEntry("boar", "Boar", "🐗", MetallicTier.NO_STANDARD, "Top 85%", 13, 30, 18, 25, 40),
        RankEntry("wolf", "Wolf", "🐺", MetallicTier.NO_STANDARD, "Top 75%", 16, 35, 22, 30, 50),

        // Building — Silver
        RankEntry("standard", "Standard", "🔩", MetallicTier.BUILDING, "Top 60%", 20, 40, 26, 35, 60),
        RankEntry("focused", "Focused", "🎯", MetallicTier.BUILDING, "Top 45%", 24, 45, 30, 40, 75),
        RankEntry("locked", "Locked", "🔒", MetallicTier.BUILDING, "Top 35%", 28, 50, 35, 45, 90),
        RankEntry("committed", "Committed", "⚓", MetallicTier.BUILDING, "Top 25%", 32, 55, 40, 52, 105),
        RankEntry("solid", "Solid", "🧱", MetallicTier.BUILDING, "Top 18%", 36, 60, 45, 60, 120),

        // Proven — Gold
        RankEntry("stoic", "Stoic", "🏛️", MetallicTier.PROVEN, "Top 12%", 40, 65, 50, 65, 135),
        RankEntry("grinder", "Grinder", "⚙️", MetallicTier.PROVEN, "Top 8%", 44, 70, 55, 72, 150),
        RankEntry("soldier", "Soldier", "🪖", MetallicTier.PROVEN, "Top 5%", 52, 80, 60, 80, 180),
        RankEntry("savage", "Savage", "🥶", MetallicTier.PROVEN, "Top 3.5%", 56, 85, 70, 90, 195),
        RankEntry("based", "Based", "🪨", MetallicTier.PROVEN, "Top 2.5%", 60, 90, 75, 100, 210),

        // Elite — Platinum/Gold
        RankEntry("monk_mode", "Monk Mode", "🧘", MetallicTier.ELITE, "Top 1%", 70, 105, 85, 115, 240),
        RankEntry("final_boss", "Final Boss", "👑", MetallicTier.ELITE, "Top 0.5%", 85, 125, 100, 135, 270),
        RankEntry("sigma", "Sigma", "⚡", MetallicTier.ELITE, "Top 0.1%", 100, 150, 120, 160, 300)
    )

    val DEFAULT_REWARD_PERKS: List<RewardPerk> = listOf(
        RewardPerk(
            id = "perk_rest_pass",
            title = "Guilt-Free Rest Pass",
            note = "Take a full recovery day with zero streak penalty.",
            conditionType = RewardUnlockConditionType.WEEKLY_SP,
            targetSp = 400
        ),
        RewardPerk(
            id = "perk_playlist_route",
            title = "New Training Route / Playlist",
            note = "Curate a dedicated outdoor circuit or high-tempo session mix.",
            conditionType = RewardUnlockConditionType.WEEKLY_SP,
            targetSp = 750
        ),
        RewardPerk(
            id = "perk_gear_slot",
            title = "Gear Upgrade Slot",
            note = "Unlock a personal reward purchase (chalk, wraps, timer, or mat).",
            conditionType = RewardUnlockConditionType.GOLD_TIER,
            targetRankId = "stoic"
        )
    )

    /**
     * 5-lift bottleneck formula: rank is capped by the lowest verified personal best
     * across Push-ups, Squats, Sit-ups, Crunches, and Plank.
     */
    fun evaluateBottleneck(
        verifiedPersonalMax: Map<ExerciseType, Int>,
        overallPersonalMax: Map<ExerciseType, Int> = emptyMap(),
        ladder: List<RankEntry> = DEFAULT_LADDER
    ): BottleneckEvaluation {
        val safeLadder = ladder.ifEmpty { DEFAULT_LADDER }

        val standings = ExerciseType.entries.map { exercise ->
            val verified = (verifiedPersonalMax[exercise] ?: 0).coerceAtLeast(0)
            val unverifiedBest = maxOf(verified, (overallPersonalMax[exercise] ?: 0).coerceAtLeast(0))
            val rankIndex = safeLadder.indexOfLast { it.meets(exercise, verified) }
            val currentForLift = if (rankIndex >= 0) safeLadder[rankIndex] else null
            val nextForLift = safeLadder.getOrNull(rankIndex + 1)
            val gap = if (nextForLift != null) (nextForLift.thresholdFor(exercise) - verified).coerceAtLeast(0) else 0
            val progress = if (nextForLift == null) {
                1f
            } else {
                val base = currentForLift?.thresholdFor(exercise) ?: 0
                val target = nextForLift.thresholdFor(exercise)
                val span = (target - base).coerceAtLeast(1)
                ((verified - base).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            }
            LiftRankStanding(
                exercise = exercise,
                verifiedValue = verified,
                unverifiedBestValue = unverifiedBest,
                rankIndex = rankIndex,
                rank = currentForLift,
                nextRank = nextForLift,
                gapToNext = gap,
                progressToNext = progress
            )
        }

        val bottleneckStanding = standings.minWith(
            compareBy<LiftRankStanding> { it.rankIndex }.thenBy { it.progressToNext }
        )

        val isBelowFirst = bottleneckStanding.rankIndex < 0
        val effectiveIdx = bottleneckStanding.rankIndex.coerceAtLeast(0)
        val currentRank = safeLadder[effectiveIdx]
        val nextRank = safeLadder.getOrNull(if (isBelowFirst) 0 else effectiveIdx + 1)
        val overallProgress = if (nextRank == null) 1f else bottleneckStanding.progressToNext

        val summary = if (isBelowFirst) {
            "Unranked • First Standard: ${safeLadder.first().title}"
        } else {
            "${currentRank.emoji} ${currentRank.title} (${currentRank.percentileLabel})"
        }

        return BottleneckEvaluation(
            currentRank = currentRank,
            currentRankIndex = bottleneckStanding.rankIndex,
            nextRank = nextRank,
            isBelowFirstRank = isBelowFirst,
            bottleneckExercise = bottleneckStanding.exercise,
            liftStandings = standings,
            overallProgressToNext = overallProgress,
            rankSummaryLabel = summary
        )
    }

    /**
     * Consistency multiplier rule:
     * - Clean days ramp 1.0x -> 1.25x (3+ clean days) -> 1.5x (7+ clean days).
     * - Aborting a set FREEZES (never wipes) the multiplier until a recovery session finishes.
     */
    fun nextMultiplierState(
        currentMultiplier: Float,
        currentlyFrozen: Boolean,
        consecutiveCleanDays: Int,
        sessionAborted: Boolean,
        isNewCleanDay: Boolean
    ): Triple<Float, Boolean, Int> {
        if (sessionAborted) {
            return Triple(currentMultiplier.coerceIn(1.0f, 1.5f), true, consecutiveCleanDays)
        }
        if (currentlyFrozen) {
            val nextClean = if (isNewCleanDay) consecutiveCleanDays + 1 else consecutiveCleanDays.coerceAtLeast(1)
            return Triple(currentMultiplier.coerceIn(1.0f, 1.5f), false, nextClean)
        }
        val nextClean = if (isNewCleanDay) consecutiveCleanDays + 1 else consecutiveCleanDays.coerceAtLeast(1)
        val computed = when {
            nextClean >= 7 -> 1.5f
            nextClean >= 3 -> 1.25f
            else -> 1.0f
        }
        return Triple(maxOf(1.0f, computed), false, nextClean)
    }

    fun calculateStandardPoints(
        exercise: ExerciseType,
        units: Int,
        setsCompleted: Int,
        isVerified: Boolean,
        multiplier: Float,
        isAborted: Boolean
    ): Int {
        if (isAborted || units <= 0) return 0
        val base = units * exercise.xpPerUnit + setsCompleted.coerceAtLeast(1) * 15
        val verificationFactor = if (isVerified) 1.0f else 0.7f
        return kotlin.math.round(base * verificationFactor * multiplier.coerceIn(1.0f, 1.5f)).toInt()
    }

    fun isPerkUnlocked(
        perk: RewardPerk,
        evaluation: BottleneckEvaluation,
        weeklySp: Int,
        ladder: List<RankEntry> = DEFAULT_LADDER
    ): Boolean = when (perk.conditionType) {
        RewardUnlockConditionType.WEEKLY_SP -> weeklySp >= perk.targetSp.coerceAtLeast(1)
        RewardUnlockConditionType.GOLD_TIER -> {
            val targetIdx = ladder.indexOfFirst { it.id.equals(perk.targetRankId, ignoreCase = true) }
                .takeIf { it >= 0 }
                ?: ladder.indexOfFirst { it.tier == MetallicTier.PROVEN }.coerceAtLeast(0)
            evaluation.currentRankIndex >= targetIdx
        }
    }

    fun isCosmeticUnlocked(
        tint: AmbientTintOption,
        sessionCount: Int,
        evaluation: BottleneckEvaluation
    ): Boolean = when (tint) {
        AmbientTintOption.TIER_AUTO, AmbientTintOption.OBSIDIAN_NEUTRAL -> true
        AmbientTintOption.BRUSHED_BRONZE -> sessionCount >= 3
        AmbientTintOption.FORGED_SILVER -> evaluation.currentRankIndex >= 5
        AmbientTintOption.SOVEREIGN_GOLD -> evaluation.currentRankIndex >= 10
    }

    fun isCrestUnlocked(
        style: CrestEngravingStyle,
        totalSp: Int,
        evaluation: BottleneckEvaluation
    ): Boolean = when (style) {
        CrestEngravingStyle.MINIMAL -> true
        CrestEngravingStyle.DOUBLE_BEVEL -> totalSp >= 500
        CrestEngravingStyle.MEDALLION -> evaluation.currentRankIndex >= 10
    }

    fun formatPlankSeconds(sec: Int): String {
        val m = (sec / 60).coerceAtLeast(0)
        val s = (sec % 60).coerceAtLeast(0)
        return "%d:%02d".format(m, s)
    }

    fun formatMultiplier(multiplier: Float): String = when {
        multiplier >= 1.49f -> "1.5x"
        multiplier >= 1.24f -> "1.25x"
        else -> "1.0x"
    }

    fun ladderToJson(ladder: List<RankEntry>, pretty: Boolean = true): String {
        val arr = JSONArray()
        ladder.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("emoji", r.emoji)
                    put("tier", r.tier.id)
                    put("percentileLabel", r.percentileLabel)
                    put("pushups", r.pushups)
                    put("squats", r.squats)
                    put("situps", r.situps)
                    put("crunches", r.crunches)
                    put("plankSeconds", r.plankSeconds)
                }
            )
        }
        val root = JSONObject().apply {
            put("version", 2)
            put("ranks", arr)
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    fun parseLadderJson(raw: String): Result<List<RankEntry>> = runCatching {
        val root = JSONObject(raw)
        val arr = root.getJSONArray("ranks")
        require(arr.length() >= 4) { "Rank ladder must contain at least 4 entries." }
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val situpsVal = o.getInt("situps").coerceAtLeast(1)
            val crunchesVal = if (o.has("crunches")) {
                o.getInt("crunches").coerceAtLeast(1)
            } else {
                (situpsVal * 1.25f).roundToInt().coerceAtLeast(situpsVal)
            }
            RankEntry(
                id = o.getString("id").trim().lowercase(),
                title = o.getString("title").trim(),
                emoji = o.optString("emoji", "🏅"),
                tier = MetallicTier.fromId(o.optString("tier", "no_standard")),
                percentileLabel = o.optString("percentileLabel", "Top 50%"),
                pushups = o.getInt("pushups").coerceAtLeast(1),
                squats = o.getInt("squats").coerceAtLeast(1),
                situps = situpsVal,
                crunches = crunchesVal,
                plankSeconds = o.getInt("plankSeconds").coerceAtLeast(5)
            )
        }
    }
}

class RankLadderStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private val tmpFile = File(context.filesDir, "$FILE_NAME.tmp")

    fun load(): List<RankEntry> {
        if (!file.exists()) {
            val defaults = RepStandardRankEngine.DEFAULT_LADDER
            saveAtomic(defaults)
            return defaults
        }
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            RepStandardRankEngine.parseLadderJson(raw).getOrElse { RepStandardRankEngine.DEFAULT_LADDER }
        }.getOrElse { RepStandardRankEngine.DEFAULT_LADDER }
    }

    fun saveAtomic(ladder: List<RankEntry>): Result<Unit> = runCatching {
        val json = RepStandardRankEngine.ladderToJson(ladder, pretty = true)
        FileOutputStream(tmpFile).use { fos ->
            fos.write(json.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (file.exists()) file.delete()
        check(tmpFile.renameTo(file)) { "Atomic rename failed for $FILE_NAME" }
    }

    fun resetToDefault(): List<RankEntry> {
        val defaults = RepStandardRankEngine.DEFAULT_LADDER
        saveAtomic(defaults)
        return defaults
    }

    fun exportJson(ladder: List<RankEntry>): String =
        RepStandardRankEngine.ladderToJson(ladder, pretty = true)

    companion object {
        const val FILE_NAME = "rank_ladder.json"
    }
}
