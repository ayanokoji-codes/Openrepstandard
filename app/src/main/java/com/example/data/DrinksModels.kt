package com.example.data

import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Pure text-only stimulant / energy drink entry.
 * Strict privacy rule: contains NO image paths, URIs, or binary blobs.
 */
data class DrinkEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val dateKey: String = LocalProgressStore.todayDateKey(),
    val brand: String,
    val variant: String,
    val volumeMl: Int,
    val caffeineMg: Int,
    val sugarGrams: Float,
    val caloriesKcal: Int,
    val source: String = "SCAN", // "SCAN" or "MANUAL"
    val detectedLabel: String = ""
) {
    val sugarCubes: Float get() = sugarGrams / SUGAR_GRAMS_PER_CUBE
}

const val SUGAR_GRAMS_PER_CUBE = 4.0f
const val DAILY_CAFFEINE_SOFT_WARN_MG = 300
const val DAILY_CAFFEINE_CAP_MG = 400
const val DAILY_SUGAR_SOFT_WARN_G = 50f

data class DrinkArrangementGroup(
    val brand: String,
    val variant: String,
    val volumeMl: Int,
    val count: Int,
    val totalCaffeineMg: Int,
    val totalSugarGrams: Float,
    val totalCaloriesKcal: Int,
    val lastTimestampMillis: Long,
    val entries: List<DrinkEntry>
) {
    val groupKey: String get() = "${brand.lowercase()}|${variant.lowercase()}|$volumeMl"
    val sugarCubes: Float get() = totalSugarGrams / SUGAR_GRAMS_PER_CUBE
}

data class DrinkPreset(
    val brand: String,
    val variant: String,
    val volumeMl: Int,
    val caffeineMg: Int,
    val sugarGrams: Float,
    val caloriesKcal: Int
)

enum class WarningSeverity { INFO, AMBER, CRITICAL }

data class DrinkSafetyWarning(
    val title: String,
    val detail: String,
    val severity: WarningSeverity
)

object DrinkCatalog {
    val COMMON_SIZES_ML = listOf(250, 350, 500)

    val PRESETS: List<DrinkPreset> = listOf(
        // Predator
        DrinkPreset("Predator", "Original", 250, caffeineMg = 75, sugarGrams = 28f, caloriesKcal = 112),
        DrinkPreset("Predator", "Original", 350, caffeineMg = 105, sugarGrams = 39f, caloriesKcal = 157),
        DrinkPreset("Predator", "Gold Strike", 250, caffeineMg = 75, sugarGrams = 27f, caloriesKcal = 110),
        // Monster
        DrinkPreset("Monster", "Original", 350, caffeineMg = 112, sugarGrams = 38f, caloriesKcal = 158),
        DrinkPreset("Monster", "Original", 500, caffeineMg = 160, sugarGrams = 54f, caloriesKcal = 225),
        DrinkPreset("Monster", "Zero Ultra", 350, caffeineMg = 105, sugarGrams = 0f, caloriesKcal = 10),
        DrinkPreset("Monster", "Zero Ultra", 500, caffeineMg = 150, sugarGrams = 0f, caloriesKcal = 15),
        DrinkPreset("Monster", "Zero Sugar", 500, caffeineMg = 160, sugarGrams = 0f, caloriesKcal = 10),
        DrinkPreset("Monster", "Ultra Paradise", 500, caffeineMg = 150, sugarGrams = 0f, caloriesKcal = 15),
        DrinkPreset("Monster", "Ultra Fiesta", 500, caffeineMg = 150, sugarGrams = 0f, caloriesKcal = 15),
        DrinkPreset("Monster", "Mango Loco", 500, caffeineMg = 160, sugarGrams = 58f, caloriesKcal = 240),
        DrinkPreset("Monster", "Pipeline Punch", 500, caffeineMg = 160, sugarGrams = 52f, caloriesKcal = 215),
        // Red Bull
        DrinkPreset("Red Bull", "Original", 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110),
        DrinkPreset("Red Bull", "Original", 350, caffeineMg = 112, sugarGrams = 38f, caloriesKcal = 154),
        DrinkPreset("Red Bull", "Sugar Free", 250, caffeineMg = 80, sugarGrams = 0f, caloriesKcal = 10),
        DrinkPreset("Red Bull", "Sugar Free", 350, caffeineMg = 112, sugarGrams = 0f, caloriesKcal = 14),
        DrinkPreset("Red Bull", "Zero", 250, caffeineMg = 80, sugarGrams = 0f, caloriesKcal = 5),
        DrinkPreset("Red Bull", "Tropical", 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110),
        DrinkPreset("Red Bull", "Watermelon", 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110)
    )

    fun presetFor(brand: String, variant: String, volumeMl: Int): DrinkPreset {
        val exact = PRESETS.firstOrNull {
            it.brand.equals(brand, ignoreCase = true) &&
                it.variant.equals(variant, ignoreCase = true) &&
                it.volumeMl == volumeMl
        }
        if (exact != null) return exact

        val byBrandAndVariant = PRESETS.firstOrNull {
            it.brand.equals(brand, ignoreCase = true) &&
                it.variant.equals(variant, ignoreCase = true)
        }
        val base = byBrandAndVariant
            ?: PRESETS.firstOrNull { it.brand.equals(brand, ignoreCase = true) }
            ?: DrinkPreset(brand, variant, volumeMl, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110)

        val scale = volumeMl.toFloat() / base.volumeMl.toFloat()
        return DrinkPreset(
            brand = base.brand,
            variant = variant.ifBlank { base.variant },
            volumeMl = volumeMl,
            caffeineMg = (base.caffeineMg * scale).roundToInt(),
            sugarGrams = ((base.sugarGrams * scale) * 10f).roundToInt() / 10f,
            caloriesKcal = (base.caloriesKcal * scale).roundToInt()
        )
    }
}

data class DrinkScanDraft(
    val brand: String,
    val variant: String,
    val volumeMl: Int,
    val caffeineMg: Int,
    val sugarGrams: Float,
    val caloriesKcal: Int,
    val detectedLabel: String,
    val source: String = "SCAN"
)

/**
 * Pure Kotlin OCR text parser for energy drink cans.
 * Matches Predator, Monster (variants), Red Bull (variants), can size (250/350/500 ml),
 * and optional nutrition facts numbers.
 */
object DrinkTextParser {
    private val VOLUME_REGEX = Regex("""\b(250|350|500|355|473)\s*m?l\b""", RegexOption.IGNORE_CASE)
    private val CAFFEINE_REGEX = Regex("""(?:caffeine|caf\.?)[^\d]{0,12}(\d{2,3})\s*mg""", RegexOption.IGNORE_CASE)
    private val SUGAR_REGEX = Regex("""(?:total\s+)?sugars?[^\d]{0,12}(\d{1,2}(?:\.\d)?)\s*g""", RegexOption.IGNORE_CASE)
    private val KCAL_REGEX = Regex("""(?:energy|calories|kcal)[^\d]{0,12}(\d{1,3})\s*(?:kcal|cal)?""", RegexOption.IGNORE_CASE)

    fun parse(rawOcrText: String): DrinkScanDraft? {
        if (rawOcrText.isBlank()) return null
        val normalized = rawOcrText.lowercase().replace('\n', ' ').replace(Regex("""\s+"""), " ")

        val brand = when {
            normalized.contains("predator") -> "Predator"
            normalized.contains("monster") -> "Monster"
            normalized.contains("red bull") || normalized.contains("redbull") -> "Red Bull"
            else -> return null
        }

        val variant = when (brand) {
            "Predator" -> when {
                normalized.contains("gold strike") || normalized.contains("gold") -> "Gold Strike"
                else -> "Original"
            }
            "Monster" -> when {
                normalized.contains("zero ultra") || (normalized.contains("ultra") && normalized.contains("zero")) -> "Zero Ultra"
                normalized.contains("ultra paradise") || normalized.contains("paradise") -> "Ultra Paradise"
                normalized.contains("ultra fiesta") || normalized.contains("fiesta") -> "Ultra Fiesta"
                normalized.contains("mango loco") || normalized.contains("mango") -> "Mango Loco"
                normalized.contains("pipeline") -> "Pipeline Punch"
                normalized.contains("zero sugar") || normalized.contains("zero") -> "Zero Sugar"
                normalized.contains("ultra") -> "Zero Ultra"
                else -> "Original"
            }
            "Red Bull" -> when {
                normalized.contains("sugar free") || normalized.contains("sugarfree") || normalized.contains("sugar-free") -> "Sugar Free"
                normalized.contains("zero") -> "Zero"
                normalized.contains("tropical") || normalized.contains("yellow") -> "Tropical"
                normalized.contains("watermelon") || normalized.contains("red edition") -> "Watermelon"
                else -> "Original"
            }
            else -> "Original"
        }

        val rawVolume = VOLUME_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val volumeMl = when (rawVolume) {
            250 -> 250
            350, 355 -> 350
            500, 473 -> 500
            else -> when (brand) {
                "Monster" -> 500
                "Predator", "Red Bull" -> 250
                else -> 250
            }
        }

        val preset = DrinkCatalog.presetFor(brand, variant, volumeMl)
        val parsedCaf = CAFFEINE_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val parsedSugar = SUGAR_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        val parsedKcal = KCAL_REGEX.find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()

        return DrinkScanDraft(
            brand = brand,
            variant = variant,
            volumeMl = volumeMl,
            caffeineMg = parsedCaf?.takeIf { it in 20..400 } ?: preset.caffeineMg,
            sugarGrams = parsedSugar?.takeIf { it in 0f..90f } ?: preset.sugarGrams,
            caloriesKcal = parsedKcal?.takeIf { it in 0..450 } ?: preset.caloriesKcal,
            detectedLabel = "$brand • $variant • ${volumeMl} ml",
            source = "SCAN"
        )
    }
}

object DrinkArrangementGrouper {
    fun group(entries: List<DrinkEntry>): List<DrinkArrangementGroup> {
        return entries
            .groupBy { "${it.brand.lowercase()}|${it.variant.lowercase()}|${it.volumeMl}" }
            .values
            .map { list ->
                val sample = list.first()
                DrinkArrangementGroup(
                    brand = sample.brand,
                    variant = sample.variant,
                    volumeMl = sample.volumeMl,
                    count = list.size,
                    totalCaffeineMg = list.sumOf { it.caffeineMg },
                    totalSugarGrams = list.sumOf { it.sugarGrams.toDouble() }.toFloat(),
                    totalCaloriesKcal = list.sumOf { it.caloriesKcal },
                    lastTimestampMillis = list.maxOf { it.timestampMillis },
                    entries = list.sortedByDescending { it.timestampMillis }
                )
            }
            .sortedByDescending { it.lastTimestampMillis }
    }
}

object DrinkSafetyEvaluator {
    /**
     * Generates soft FSSAI / daily-cap, stacking, sugar, and late-day recovery warnings.
     */
    fun evaluateDailyWarnings(
        todayEntries: List<DrinkEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DrinkSafetyWarning> {
        if (todayEntries.isEmpty()) return emptyList()
        val warnings = mutableListOf<DrinkSafetyWarning>()

        val totalCaffeine = todayEntries.sumOf { it.caffeineMg }
        val totalSugar = todayEntries.sumOf { it.sugarGrams.toDouble() }.toFloat()

        when {
            totalCaffeine >= DAILY_CAFFEINE_CAP_MG -> warnings += DrinkSafetyWarning(
                title = "Daily caffeine cap reached (${totalCaffeine} mg)",
                detail = "Above 400 mg/day adult guidance (FSSAI/EFSA). Pause stimulants to protect heart rate & sleep.",
                severity = WarningSeverity.CRITICAL
            )
            totalCaffeine >= DAILY_CAFFEINE_SOFT_WARN_MG -> warnings += DrinkSafetyWarning(
                title = "Approaching caffeine limit (${totalCaffeine} / 400 mg)",
                detail = "Soft warning: keep remaining intake low to avoid jitter or recovery drag.",
                severity = WarningSeverity.AMBER
            )
        }

        if (totalSugar >= DAILY_SUGAR_SOFT_WARN_G) {
            val cubes = ((totalSugar / SUGAR_GRAMS_PER_CUBE) * 10f).roundToInt() / 10f
            warnings += DrinkSafetyWarning(
                title = "High added sugar (${totalSugar.roundToInt()} g ≈ $cubes cubes)",
                detail = "Consider Ultra/Sugar Free variants or hydrating with electrolytes instead.",
                severity = WarningSeverity.AMBER
            )
        }

        // Stacking detection: >= 2 cans within any 4-hour window OR >= 3 cans today
        val sortedTimes = todayEntries.map { it.timestampMillis }.sorted()
        val hasCloseStack = sortedTimes.zipWithNext().any { (a, b) -> (b - a) <= 4L * 60L * 60L * 1000L }
        if (todayEntries.size >= 3) {
            warnings += DrinkSafetyWarning(
                title = "Multiple cans stacked (${todayEntries.size} today)",
                detail = "Stacking energy drinks spikes cortisol and reduces post-workout recovery quality.",
                severity = WarningSeverity.CRITICAL
            )
        } else if (hasCloseStack) {
            warnings += DrinkSafetyWarning(
                title = "Back-to-back cans within 4 hours",
                detail = "Caffeine half-life is ~5–6 hrs. Space stimulants apart and drink water.",
                severity = WarningSeverity.AMBER
            )
        }

        // Late-day caffeine check (>= 16:00 local time)
        val hasLateCan = todayEntries.any { entry ->
            val cal = Calendar.getInstance().apply { timeInMillis = entry.timestampMillis }
            cal.get(Calendar.HOUR_OF_DAY) >= 16
        }
        val currentHour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        if (hasLateCan) {
            warnings += DrinkSafetyWarning(
                title = "Late-day caffeine logged (after 4 PM)",
                detail = "Evening stimulants can delay deep sleep and blunt muscle repair overnight.",
                severity = WarningSeverity.AMBER
            )
        } else if (currentHour >= 17 && totalCaffeine > 0) {
            warnings += DrinkSafetyWarning(
                title = "Training recovery note",
                detail = "Avoid additional cans after 5 PM to keep sleep architecture intact.",
                severity = WarningSeverity.INFO
            )
        }

        return warnings
    }
}
