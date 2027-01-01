package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 100% local on-device persistence backed by SharedPreferences + JSON
 * synced atomically with `filesDir/workouts.json` via [WorkoutsStore].
 * Includes Streak Shield auto-protection on missed days with audit entries (`shield_used`).
 */
class LocalProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val workoutsStore = WorkoutsStore(context)

    fun load(): UserProgress {
        val raw = prefs.getString(KEY_STATE_JSON, null) ?: return UserProgress(
            weeklySpWeekKey = currentWeekKey()
        )
        val parsed = parseJson(raw) ?: return UserProgress(weeklySpWeekKey = currentWeekKey())
        val currentWeek = currentWeekKey()
        var current = if (parsed.weeklySpWeekKey != currentWeek) {
            parsed.copy(weeklySp = 0, weeklySpWeekKey = currentWeek)
        } else {
            parsed
        }

        // Auto-apply Streak Shield if yesterday was missed and shields remain
        val protected = evaluateMissedDayShieldProtection(current)
        if (protected != current) {
            save(protected)
            current = protected
        }
        return current
    }

    fun evaluateMissedDayShieldProtection(current: UserProgress): UserProgress {
        if (current.activeWorkoutDates.isEmpty()) return current
        val sortedDates = current.activeWorkoutDates.distinct().sorted()
        val lastDateStr = sortedDates.last()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lastDate = runCatching { sdf.parse(lastDateStr) }.getOrNull() ?: return current
        val today = startOfDay(Date())
        val gap = daysBetween(startOfDay(lastDate), today)
        if (gap <= 1) return current

        val missedDays = gap - 1
        var shieldsLeft = current.streakShields
        val newAudit = current.shieldAuditLog.toMutableList()
        var changed = false

        val cal = Calendar.getInstance()
        cal.time = startOfDay(lastDate)
        for (i in 1..missedDays) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val missedKey = sdf.format(cal.time)
            val alreadyAudited = newAudit.any { it.eventType == "shield_used" && it.dateKey == missedKey }
            if (!alreadyAudited && shieldsLeft > 0) {
                shieldsLeft -= 1
                newAudit.add(
                    0,
                    ShieldAuditEntry(
                        eventType = "shield_used",
                        dateKey = missedKey,
                        note = "Auto-protected streak on missed day"
                    )
                )
                changed = true
            }
        }

        return if (changed) {
            val (streak, longest) = computeStreak(
                sortedDates = sortedDates,
                shieldedDates = newAudit.filter { it.eventType == "shield_used" }.map { it.dateKey }.toSet(),
                previousLongest = current.longestStreakDays
            )
            current.copy(
                streakShields = shieldsLeft,
                shieldAuditLog = newAudit.take(50),
                currentStreakDays = streak,
                longestStreakDays = longest
            )
        } else {
            current
        }
    }

    fun save(progress: UserProgress) {
        prefs.edit().putString(KEY_STATE_JSON, toJson(progress)).apply()
        workoutsStore.saveAtomic(progress.sessions)
    }

    fun exportJson(progress: UserProgress): String = toJson(progress, pretty = true)

    fun exportWorkoutsJson(progress: UserProgress): String = workoutsStore.exportJson(progress.sessions)

    fun exportWorkoutsCsv(progress: UserProgress): String = workoutsStore.exportCsv(progress.sessions)

    fun importJson(jsonString: String): Result<UserProgress> {
        return try {
            val parsed = parseJson(jsonString)
                ?: return Result.failure(IllegalArgumentException("Invalid RepStandard / RepForge backup JSON."))
            save(parsed)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun recordSession(
        current: UserProgress,
        title: String,
        templateName: String,
        exercise: ExerciseType,
        totalUnits: Int,
        setsCompleted: Int,
        updatePersonalMax: Boolean,
        isVerified: Boolean = true,
        rpe: Int? = null,
        isAborted: Boolean = false,
        auditNotes: String = ""
    ): Pair<UserProgress, WorkoutSessionLog> {
        val safeUnits = totalUnits.coerceAtLeast(0)
        val todayKey = todayDateKey()
        val weekKey = currentWeekKey()
        val baseWeeklySp = if (current.weeklySpWeekKey == weekKey) current.weeklySp else 0

        val isNewCleanDay = !isAborted && safeUnits > 0 && !current.activeWorkoutDates.contains(todayKey)
        val (nextMultiplier, nextFrozen, nextCleanDays) = RepStandardRankEngine.nextMultiplierState(
            currentMultiplier = current.consistencyMultiplier,
            currentlyFrozen = current.multiplierFrozen,
            consecutiveCleanDays = current.consecutiveCleanDays,
            sessionAborted = isAborted,
            isNewCleanDay = isNewCleanDay
        )

        val spEarned = RepStandardRankEngine.calculateStandardPoints(
            exercise = exercise,
            units = safeUnits,
            setsCompleted = setsCompleted,
            isVerified = isVerified,
            multiplier = nextMultiplier,
            isAborted = isAborted
        )
        val xpEarned = if (isAborted) 0 else safeUnits * exercise.xpPerUnit + if (setsCompleted > 0) 25 else 0

        val previousOverallPr = current.personalMax[exercise] ?: 0
        val previousVerifiedPr = current.verifiedPersonalMax[exercise] ?: 0
        val newPersonalMax = current.personalMax.toMutableMap()
        val newVerifiedMax = current.verifiedPersonalMax.toMutableMap()

        var isNewPr = false
        var prDiff = 0

        if (!isAborted && safeUnits > 0) {
            if (safeUnits > previousOverallPr) {
                newPersonalMax[exercise] = safeUnits
                if (!isVerified) {
                    isNewPr = true
                    prDiff = safeUnits - previousOverallPr
                }
            }
            if (isVerified && (safeUnits > previousVerifiedPr || (updatePersonalMax && safeUnits > previousVerifiedPr))) {
                isNewPr = true
                prDiff = safeUnits - previousVerifiedPr
                newVerifiedMax[exercise] = safeUnits
                if (safeUnits > (newPersonalMax[exercise] ?: 0)) {
                    newPersonalMax[exercise] = safeUnits
                }
            }
        }

        val updatedDates = if (!isAborted && safeUnits > 0) {
            (current.activeWorkoutDates + todayKey).distinct().sorted()
        } else {
            current.activeWorkoutDates
        }

        // Earn +1 Streak Shield every 7 completed days (capped at maxStreakShields)
        var nextShields = current.streakShields
        val nextAudit = current.shieldAuditLog.toMutableList()
        if (isNewCleanDay && updatedDates.isNotEmpty() && updatedDates.size % 7 == 0) {
            if (nextShields < current.maxStreakShields) {
                nextShields += 1
                nextAudit.add(
                    0,
                    ShieldAuditEntry(
                        eventType = "shield_earned",
                        dateKey = todayKey,
                        note = "Earned Streak Shield (${updatedDates.size} active days milestone)"
                    )
                )
            }
        }

        val shieldedDates = nextAudit.filter { it.eventType == "shield_used" }.map { it.dateKey }.toSet()
        val earnedRestDays = updatedDates.size / 5
        val (streak, longest) = computeStreak(updatedDates, shieldedDates, current.longestStreakDays)

        val log = WorkoutSessionLog(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            dateKey = todayKey,
            title = title,
            templateName = templateName,
            exercise = exercise,
            totalRepsOrSeconds = safeUnits,
            setsCompleted = setsCompleted.coerceAtLeast(1),
            xpEarned = xpEarned,
            isNewPr = isNewPr,
            auditNotes = auditNotes.trim(),
            isVerified = isVerified,
            rpe = rpe?.coerceIn(1, 10),
            spEarned = spEarned,
            multiplierApplied = nextMultiplier,
            isAborted = isAborted,
            prDiff = prDiff
        )

        val updated = current.copy(
            totalXp = current.totalXp + xpEarned,
            totalReps = current.totalReps + if (exercise.isHoldExercise || isAborted) 0 else safeUnits,
            totalPlankSeconds = current.totalPlankSeconds + if (exercise.isHoldExercise && !isAborted) safeUnits else 0,
            currentStreakDays = streak,
            longestStreakDays = longest,
            earnedRestDays = earnedRestDays,
            activeWorkoutDates = updatedDates,
            personalMax = newPersonalMax,
            verifiedPersonalMax = newVerifiedMax,
            totalSp = current.totalSp + spEarned,
            weeklySp = baseWeeklySp + spEarned,
            weeklySpWeekKey = weekKey,
            consistencyMultiplier = nextMultiplier,
            multiplierFrozen = nextFrozen,
            consecutiveCleanDays = nextCleanDays,
            streakShields = nextShields,
            shieldAuditLog = nextAudit.take(50),
            sessions = listOf(log) + current.sessions.take(299)
        )
        save(updated)
        return updated to log
    }

    fun updateSessionAudit(
        current: UserProgress,
        sessionId: String,
        actualRepsOverride: Int?,
        auditNotes: String
    ): UserProgress {
        val updatedSessions = current.sessions.map { s ->
            if (s.id == sessionId) {
                s.copy(
                    actualRepsOverride = actualRepsOverride?.coerceAtLeast(0),
                    auditNotes = auditNotes.trim()
                )
            } else s
        }
        val updated = current.copy(sessions = updatedSessions)
        save(updated)
        return updated
    }

    private fun computeStreak(
        sortedDates: List<String>,
        shieldedDates: Set<String>,
        previousLongest: Int
    ): Pair<Int, Int> {
        if (sortedDates.isEmpty()) return 0 to previousLongest
        val allProtected = (sortedDates + shieldedDates).distinct().sorted()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dates = allProtected.mapNotNull { runCatching { sdf.parse(it) }.getOrNull() }.sorted()
        if (dates.isEmpty()) return 0 to previousLongest

        val activeSet = sortedDates.toSet()
        val today = startOfDay(Date())
        val lastGap = daysBetween(startOfDay(dates.last()), today)
        if (lastGap > 1) return 0 to maxOf(previousLongest, 1)

        var streak = if (activeSet.contains(sdf.format(dates.last()))) 1 else 0
        var longest = maxOf(previousLongest, streak)

        for (i in dates.lastIndex downTo 1) {
            val gap = daysBetween(startOfDay(dates[i - 1]), startOfDay(dates[i]))
            if (gap == 1) {
                if (activeSet.contains(sdf.format(dates[i - 1]))) {
                    streak += 1
                }
            } else if (gap > 1) {
                break
            }
        }
        longest = maxOf(longest, streak)
        return streak to longest
    }

    private fun startOfDay(date: Date): Date {
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.time
    }

    private fun daysBetween(a: Date, b: Date): Int =
        ((b.time - a.time) / (1000L * 60L * 60L * 24L)).toInt()

    private fun toJson(progress: UserProgress, pretty: Boolean = false): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("app", "RepStandard")
            put("totalXp", progress.totalXp)
            put("totalReps", progress.totalReps)
            put("totalPlankSeconds", progress.totalPlankSeconds)
            put("currentStreakDays", progress.currentStreakDays)
            put("longestStreakDays", progress.longestStreakDays)
            put("earnedRestDays", progress.earnedRestDays)
            put("voiceMuted", progress.voiceMuted)
            put("tempoChimesEnabled", progress.tempoChimesEnabled)
            put("announceRemainingReps", progress.announceRemainingReps)
            put("activeWorkoutDates", JSONArray(progress.activeWorkoutDates))

            put("totalSp", progress.totalSp)
            put("weeklySp", progress.weeklySp)
            put("weeklySpWeekKey", progress.weeklySpWeekKey)
            put("consistencyMultiplier", progress.consistencyMultiplier.toDouble())
            put("multiplierFrozen", progress.multiplierFrozen)
            put("consecutiveCleanDays", progress.consecutiveCleanDays)
            put("activeAmbientTint", progress.activeAmbientTint.id)
            put("activeCrestStyle", progress.activeCrestStyle.id)
            put("compactDensity", progress.compactDensity)
            put("reducedMotion", progress.reducedMotion)
            put("streakShields", progress.streakShields)
            put("maxStreakShields", progress.maxStreakShields)

            val shieldArr = JSONArray()
            progress.shieldAuditLog.forEach { a ->
                shieldArr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("eventType", a.eventType)
                        put("dateKey", a.dateKey)
                        put("note", a.note)
                    }
                )
            }
            put("shieldAuditLog", shieldArr)

            val prObj = JSONObject()
            progress.personalMax.forEach { (ex, max) -> prObj.put(ex.id, max) }
            put("personalMax", prObj)

            val vPrObj = JSONObject()
            progress.verifiedPersonalMax.forEach { (ex, max) -> vPrObj.put(ex.id, max) }
            put("verifiedPersonalMax", vPrObj)

            val calObj = JSONObject()
            progress.calibrations.forEach { (ex, cal) -> calObj.put(ex.id, calibrationToJson(cal)) }
            put("calibrations", calObj)

            val perksArr = JSONArray()
            progress.rewardPerks.forEach { p ->
                perksArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("title", p.title)
                        put("note", p.note)
                        put("conditionType", p.conditionType.id)
                        put("targetSp", p.targetSp)
                        put("targetRankId", p.targetRankId)
                        put("isClaimed", p.isClaimed)
                    }
                )
            }
            put("rewardPerks", perksArr)

            val sessionsArr = JSONArray()
            progress.sessions.forEach { s ->
                sessionsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("timestampMillis", s.timestampMillis)
                        put("dateKey", s.dateKey)
                        put("title", s.title)
                        put("templateName", s.templateName)
                        put("exercise", s.exercise.id)
                        put("totalRepsOrSeconds", s.totalRepsOrSeconds)
                        put("setsCompleted", s.setsCompleted)
                        put("xpEarned", s.xpEarned)
                        put("isNewPr", s.isNewPr)
                        if (s.actualRepsOverride != null) put("actualRepsOverride", s.actualRepsOverride)
                        if (s.auditNotes.isNotBlank()) put("auditNotes", s.auditNotes)
                        put("isVerified", s.isVerified)
                        if (s.rpe != null) put("rpe", s.rpe)
                        put("spEarned", s.spEarned)
                        put("multiplierApplied", s.multiplierApplied.toDouble())
                        put("isAborted", s.isAborted)
                        put("prDiff", s.prDiff)
                    }
                )
            }
            put("sessions", sessionsArr)

            val routinesArr = JSONArray()
            progress.customRoutines.forEach { r ->
                val blocksArr = JSONArray()
                r.blocks.forEach { b ->
                    blocksArr.put(
                        JSONObject().apply {
                            put("id", b.id)
                            put("exercise", b.exercise.id)
                            put("targetValue", b.targetValue)
                            put("sets", b.sets)
                            put("restSeconds", b.restSeconds)
                            if (b.calibrationPreset != null) {
                                put("calibrationPreset", calibrationToJson(b.calibrationPreset))
                            }
                        }
                    )
                }
                routinesArr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("name", r.name)
                        put("description", r.description)
                        put("updatedAtMillis", r.updatedAtMillis)
                        put("blocks", blocksArr)
                    }
                )
            }
            put("customRoutines", routinesArr)
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    private fun calibrationToJson(cal: CalibrationConfig): JSONObject = JSONObject().apply {
        put("downAngle", cal.downAngle.toDouble())
        put("upAngle", cal.upAngle.toDouble())
        put("smoothingAlpha", cal.smoothingAlpha.toDouble())
        put("minConfidence", cal.minConfidence.toDouble())
    }

    private fun parseCalibration(obj: JSONObject?, ex: ExerciseType): CalibrationConfig {
        if (obj == null) return CalibrationConfig.defaultFor(ex)
        return CalibrationConfig(
            downAngle = obj.optDouble("downAngle", ex.defaultDownThreshold.toDouble()).toFloat(),
            upAngle = obj.optDouble("upAngle", ex.defaultUpThreshold.toDouble()).toFloat(),
            smoothingAlpha = obj.optDouble("smoothingAlpha", 0.40).toFloat(),
            minConfidence = obj.optDouble("minConfidence", 0.45).toFloat()
        )
    }

    private fun parseJson(raw: String): UserProgress? {
        return try {
            val root = JSONObject(raw)
            val version = root.optInt("version", -1)
            if (version != 1) return null

            val datesArr = root.optJSONArray("activeWorkoutDates") ?: JSONArray()
            val dates = (0 until datesArr.length()).mapNotNull { datesArr.optString(it).takeIf(String::isNotBlank) }

            val prObj = root.optJSONObject("personalMax")
            val prMap = ExerciseType.entries.associateWith { ex -> prObj?.optInt(ex.id, 0) ?: 0 }

            val vPrObj = root.optJSONObject("verifiedPersonalMax")
            val vPrMap = ExerciseType.entries.associateWith { ex -> vPrObj?.optInt(ex.id, 0) ?: 0 }

            val calObj = root.optJSONObject("calibrations")
            val calMap = ExerciseType.entries.associateWith { ex -> parseCalibration(calObj?.optJSONObject(ex.id), ex) }

            val shieldArr = root.optJSONArray("shieldAuditLog") ?: JSONArray()
            val shieldLog = (0 until shieldArr.length()).mapNotNull { i ->
                val so = shieldArr.optJSONObject(i) ?: return@mapNotNull null
                ShieldAuditEntry(
                    id = so.optString("id", UUID.randomUUID().toString()),
                    eventType = so.optString("eventType", "shield_used"),
                    dateKey = so.optString("dateKey", todayDateKey()),
                    note = so.optString("note", "")
                )
            }

            val perksArr = root.optJSONArray("rewardPerks")
            val perks = if (perksArr != null) {
                (0 until perksArr.length()).mapNotNull { i ->
                    val po = perksArr.optJSONObject(i) ?: return@mapNotNull null
                    RewardPerk(
                        id = po.optString("id", UUID.randomUUID().toString()),
                        title = po.optString("title", "Personal Reward").ifBlank { "Personal Reward" },
                        note = po.optString("note", ""),
                        conditionType = RewardUnlockConditionType.fromId(po.optString("conditionType", "weekly_sp")),
                        targetSp = po.optInt("targetSp", 500).coerceAtLeast(10),
                        targetRankId = po.optString("targetRankId", "stoic"),
                        isClaimed = po.optBoolean("isClaimed", false)
                    )
                }
            } else RepStandardRankEngine.DEFAULT_REWARD_PERKS

            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            val sessions = (0 until sessionsArr.length()).mapNotNull { i ->
                val o = sessionsArr.optJSONObject(i) ?: return@mapNotNull null
                val hasOverride = o.has("actualRepsOverride") && !o.isNull("actualRepsOverride")
                val hasRpe = o.has("rpe") && !o.isNull("rpe")
                val xpVal = o.optInt("xpEarned", 0)
                WorkoutSessionLog(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                    dateKey = o.optString("dateKey", todayDateKey()),
                    title = o.optString("title", "Workout"),
                    templateName = o.optString("templateName", "Session"),
                    exercise = ExerciseType.fromId(o.optString("exercise", "pushups")),
                    totalRepsOrSeconds = o.optInt("totalRepsOrSeconds", 0),
                    setsCompleted = o.optInt("setsCompleted", 1),
                    xpEarned = xpVal,
                    isNewPr = o.optBoolean("isNewPr", false),
                    actualRepsOverride = if (hasOverride) o.optInt("actualRepsOverride") else null,
                    auditNotes = o.optString("auditNotes", ""),
                    isVerified = o.optBoolean("isVerified", true),
                    rpe = if (hasRpe) o.optInt("rpe").coerceIn(1, 10) else null,
                    spEarned = o.optInt("spEarned", xpVal),
                    multiplierApplied = o.optDouble("multiplierApplied", 1.0).toFloat().coerceIn(1.0f, 1.5f),
                    isAborted = o.optBoolean("isAborted", false),
                    prDiff = o.optInt("prDiff", 0)
                )
            }

            val routinesArr = root.optJSONArray("customRoutines") ?: JSONArray()
            val routines = (0 until routinesArr.length()).mapNotNull { i ->
                val ro = routinesArr.optJSONObject(i) ?: return@mapNotNull null
                val blocksArr = ro.optJSONArray("blocks") ?: JSONArray()
                val blocks = (0 until blocksArr.length()).mapNotNull { bi ->
                    val bo = blocksArr.optJSONObject(bi) ?: return@mapNotNull null
                    val ex = ExerciseType.fromId(bo.optString("exercise", "pushups"))
                    val presetObj = bo.optJSONObject("calibrationPreset")
                    CustomWorkoutBlock(
                        id = bo.optString("id", UUID.randomUUID().toString()),
                        exercise = ex,
                        targetValue = bo.optInt("targetValue", 10).coerceAtLeast(1),
                        sets = bo.optInt("sets", 1).coerceAtLeast(1),
                        restSeconds = bo.optInt("restSeconds", 30).coerceAtLeast(0),
                        calibrationPreset = presetObj?.let { parseCalibration(it, ex) }
                    )
                }
                if (blocks.isEmpty()) return@mapNotNull null
                CustomWorkoutRoutine(
                    id = ro.optString("id", UUID.randomUUID().toString()),
                    name = ro.optString("name", "Custom Routine").ifBlank { "Custom Routine" },
                    description = ro.optString("description", ""),
                    blocks = blocks,
                    updatedAtMillis = ro.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }

            UserProgress(
                totalXp = root.optInt("totalXp", 0),
                totalReps = root.optInt("totalReps", 0),
                totalPlankSeconds = root.optInt("totalPlankSeconds", 0),
                currentStreakDays = root.optInt("currentStreakDays", 0),
                longestStreakDays = root.optInt("longestStreakDays", 0),
                earnedRestDays = root.optInt("earnedRestDays", 0),
                activeWorkoutDates = dates,
                personalMax = prMap,
                sessions = sessions,
                voiceMuted = root.optBoolean("voiceMuted", false),
                calibrations = calMap,
                customRoutines = routines,
                tempoChimesEnabled = root.optBoolean("tempoChimesEnabled", true),
                announceRemainingReps = root.optBoolean("announceRemainingReps", true),
                verifiedPersonalMax = vPrMap,
                totalSp = root.optInt("totalSp", root.optInt("totalXp", 0)),
                weeklySp = root.optInt("weeklySp", 0),
                weeklySpWeekKey = root.optString("weeklySpWeekKey", currentWeekKey()),
                consistencyMultiplier = root.optDouble("consistencyMultiplier", 1.0).toFloat().coerceIn(1.0f, 1.5f),
                multiplierFrozen = root.optBoolean("multiplierFrozen", false),
                consecutiveCleanDays = root.optInt("consecutiveCleanDays", 0),
                rewardPerks = perks,
                activeAmbientTint = AmbientTintOption.fromId(root.optString("activeAmbientTint", "tier_auto")),
                activeCrestStyle = CrestEngravingStyle.fromId(root.optString("activeCrestStyle", "minimal")),
                compactDensity = root.optBoolean("compactDensity", false),
                reducedMotion = root.optBoolean("reducedMotion", false),
                streakShields = root.optInt("streakShields", 1).coerceIn(0, root.optInt("maxStreakShields", 3)),
                maxStreakShields = root.optInt("maxStreakShields", 3).coerceAtLeast(1),
                shieldAuditLog = shieldLog
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "repforge_local_prefs"
        private const val KEY_STATE_JSON = "user_progress_v1"

        fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun currentWeekKey(): String {
            val cal = Calendar.getInstance()
            cal.firstDayOfWeek = Calendar.MONDAY
            return "%04d-W%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.WEEK_OF_YEAR))
        }

        fun dateKeyDaysAgo(daysAgo: Int): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
    }
}
