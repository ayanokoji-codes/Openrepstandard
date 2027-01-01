package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Atomic local JSON/CSV store for workout logs (`filesDir/workouts.json`).
 * Uses temp-file + fsync + atomic rename so logs never corrupt mid-write.
 */
class WorkoutsStore(context: Context) {
    private val jsonFile = File(context.filesDir, FILE_JSON)
    private val tmpFile = File(context.filesDir, "$FILE_JSON.tmp")

    fun saveAtomic(sessions: List<WorkoutSessionLog>): Result<Unit> = runCatching {
        val content = toJson(sessions, pretty = true)
        FileOutputStream(tmpFile).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (jsonFile.exists()) jsonFile.delete()
        check(tmpFile.renameTo(jsonFile)) { "Atomic rename failed for $FILE_JSON" }
    }

    fun exportJson(sessions: List<WorkoutSessionLog>): String = toJson(sessions, pretty = true)

    fun exportCsv(sessions: List<WorkoutSessionLog>): String {
        val sb = StringBuilder()
        sb.appendLine("id,date,timestamp_ms,title,template,exercise,units,sets,rpe,verified,aborted,sp_earned,multiplier,is_new_pr,pr_diff,notes")
        sessions.forEach { s ->
            sb.append(csv(s.id)).append(',')
                .append(csv(s.dateKey)).append(',')
                .append(s.timestampMillis).append(',')
                .append(csv(s.title)).append(',')
                .append(csv(s.templateName)).append(',')
                .append(csv(s.exercise.id)).append(',')
                .append(s.effectiveUnits).append(',')
                .append(s.setsCompleted).append(',')
                .append(s.rpe ?: "").append(',')
                .append(s.isVerified).append(',')
                .append(s.isAborted).append(',')
                .append(s.spEarned).append(',')
                .append(RepStandardRankEngine.formatMultiplier(s.multiplierApplied)).append(',')
                .append(s.isNewPr).append(',')
                .append(s.prDiff).append(',')
                .append(csv(s.auditNotes))
                .append('\n')
        }
        return sb.toString()
    }

    private fun toJson(sessions: List<WorkoutSessionLog>, pretty: Boolean): String {
        val arr = JSONArray()
        sessions.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("dateKey", s.dateKey)
                    put("timestampMillis", s.timestampMillis)
                    put("title", s.title)
                    put("templateName", s.templateName)
                    put("exercise", s.exercise.id)
                    put("units", s.effectiveUnits)
                    put("rawUnits", s.totalRepsOrSeconds)
                    put("setsCompleted", s.setsCompleted)
                    if (s.rpe != null) put("rpe", s.rpe)
                    put("verified", s.isVerified)
                    put("aborted", s.isAborted)
                    put("spEarned", s.spEarned)
                    put("multiplierApplied", s.multiplierApplied.toDouble())
                    put("isNewPr", s.isNewPr)
                    put("prDiff", s.prDiff)
                    if (s.auditNotes.isNotBlank()) put("auditNotes", s.auditNotes)
                }
            )
        }
        val root = JSONObject().apply {
            put("version", 1)
            put("app", "RepStandard")
            put("count", sessions.size)
            put("workouts", arr)
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    private fun csv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    companion object {
        const val FILE_JSON = "workouts.json"
        const val FILE_CSV = "workouts.csv"
    }
}
