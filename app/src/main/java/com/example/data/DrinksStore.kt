package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Atomic text-only local store backed by `filesDir/drinks_log.json`.
 * Uses temp-file write -> fsync -> atomic rename so entries are never corrupted.
 * Strict privacy guarantee: ZERO images are ever written, cached, or referenced.
 */
class DrinksStore(context: Context) {
    private val appFilesDir: File = context.filesDir
    private val jsonFile = File(appFilesDir, FILE_NAME_JSON)
    private val tmpFile = File(appFilesDir, "$FILE_NAME_JSON.tmp")

    @Synchronized
    fun load(): List<DrinkEntry> {
        if (!jsonFile.exists()) return emptyList()
        return try {
            parseJson(jsonFile.readText(Charsets.UTF_8))
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun saveAtomic(entries: List<DrinkEntry>): Result<Unit> {
        return try {
            val payload = toJson(entries, pretty = false)
            atomicWriteText(jsonFile, tmpFile, payload)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportJson(entries: List<DrinkEntry>): String = toJson(entries, pretty = true)

    fun exportCsv(entries: List<DrinkEntry>): String {
        val sb = StringBuilder()
        sb.appendLine("id,timestampMillis,dateKey,time24,brand,variant,volumeMl,caffeineMg,sugarGrams,caloriesKcal,source")
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        entries.sortedByDescending { it.timestampMillis }.forEach { e ->
            val time24 = timeFmt.format(Date(e.timestampMillis))
            sb.appendLine(
                listOf(
                    csvEscape(e.id),
                    e.timestampMillis.toString(),
                    csvEscape(e.dateKey),
                    csvEscape(time24),
                    csvEscape(e.brand),
                    csvEscape(e.variant),
                    e.volumeMl.toString(),
                    e.caffeineMg.toString(),
                    String.format(Locale.US, "%.1f", e.sugarGrams),
                    e.caloriesKcal.toString(),
                    csvEscape(e.source)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun atomicWriteText(target: File, temp: File, content: String) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        FileOutputStream(temp).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (!temp.renameTo(target)) {
            // Safe fallback if rename fails across mount edge cases
            target.writeBytes(temp.readBytes())
            temp.delete()
        }
    }

    private fun toJson(entries: List<DrinkEntry>, pretty: Boolean): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("timestampMillis", e.timestampMillis)
                    put("dateKey", e.dateKey)
                    put("brand", e.brand)
                    put("variant", e.variant)
                    put("volumeMl", e.volumeMl)
                    put("caffeineMg", e.caffeineMg)
                    put("sugarGrams", e.sugarGrams.toDouble())
                    put("caloriesKcal", e.caloriesKcal)
                    put("source", e.source)
                    if (e.detectedLabel.isNotBlank()) {
                        put("detectedLabel", e.detectedLabel)
                    }
                }
            )
        }
        val root = JSONObject().apply {
            put("version", 1)
            put("schema", "repforge_drinks_log")
            put("entries", arr)
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    private fun parseJson(raw: String): List<DrinkEntry> {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("entries") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            DrinkEntry(
                id = o.optString("id", UUID.randomUUID().toString()),
                timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                dateKey = o.optString("dateKey", LocalProgressStore.todayDateKey()),
                brand = o.optString("brand", "Energy Drink"),
                variant = o.optString("variant", "Original"),
                volumeMl = o.optInt("volumeMl", 250).coerceAtLeast(50),
                caffeineMg = o.optInt("caffeineMg", 80).coerceAtLeast(0),
                sugarGrams = o.optDouble("sugarGrams", 0.0).toFloat().coerceAtLeast(0f),
                caloriesKcal = o.optInt("caloriesKcal", 0).coerceAtLeast(0),
                source = o.optString("source", "MANUAL"),
                detectedLabel = o.optString("detectedLabel", "")
            )
        }.sortedByDescending { it.timestampMillis }
    }

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        return if (cleaned.contains(',') || cleaned.contains('"') || cleaned.contains('\n')) {
            "\"$cleaned\""
        } else {
            cleaned
        }
    }

    companion object {
        const val FILE_NAME_JSON = "drinks_log.json"
        const val FILE_NAME_CSV = "drinks_log.csv"
    }
}
