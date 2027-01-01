package com.example

import com.example.data.DrinkArrangementGrouper
import com.example.data.DrinkEntry
import com.example.data.DrinkSafetyEvaluator
import com.example.data.DrinkTextParser
import com.example.data.WarningSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DrinkEngineTest {

    @Test
    fun textParser_identifiesMonsterUltra500ml() {
        val draft = DrinkTextParser.parse("MONSTER ENERGY ZERO ULTRA 500 mL ZERO SUGAR")
        assertNotNull(draft)
        assertEquals("Monster", draft!!.brand)
        assertEquals("Zero Ultra", draft.variant)
        assertEquals(500, draft.volumeMl)
        assertEquals(0f, draft.sugarGrams, 0.01f)
    }

    @Test
    fun textParser_identifiesRedBullSugarFreeAndPredator() {
        val rb = DrinkTextParser.parse("Red Bull Sugar Free 250ml Energy Drink Caffeine 80 mg")
        assertNotNull(rb)
        assertEquals("Red Bull", rb!!.brand)
        assertEquals("Sugar Free", rb.variant)
        assertEquals(250, rb.volumeMl)
        assertEquals(80, rb.caffeineMg)

        val predator = DrinkTextParser.parse("PREDATOR ENERGY GOLD STRIKE 350 ML")
        assertNotNull(predator)
        assertEquals("Predator", predator!!.brand)
        assertEquals("Gold Strike", predator.variant)
        assertEquals(350, predator.volumeMl)

        val unknown = DrinkTextParser.parse("SPARKLING WATER 500ml")
        assertNull(unknown)
    }

    @Test
    fun arrangementGrouper_stacksMatchingBrandVariantAndSize() {
        val entries = listOf(
            DrinkEntry(brand = "Red Bull", variant = "Original", volumeMl = 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110, timestampMillis = 1000L),
            DrinkEntry(brand = "Red Bull", variant = "Original", volumeMl = 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110, timestampMillis = 2000L),
            DrinkEntry(brand = "Monster", variant = "Zero Ultra", volumeMl = 500, caffeineMg = 150, sugarGrams = 0f, caloriesKcal = 15, timestampMillis = 3000L)
        )
        val groups = DrinkArrangementGrouper.group(entries)
        assertEquals(2, groups.size)
        val rbGroup = groups.first { it.brand == "Red Bull" }
        assertEquals(2, rbGroup.count)
        assertEquals(160, rbGroup.totalCaffeineMg)
        assertEquals(54f, rbGroup.totalSugarGrams, 0.01f)
        assertEquals(220, rbGroup.totalCaloriesKcal)
    }

    @Test
    fun safetyEvaluator_flagsStackingCapSugarAndLateDay() {
        val lateCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
        }
        val t1 = lateCal.timeInMillis
        val entries = listOf(
            DrinkEntry(brand = "Monster", variant = "Original", volumeMl = 500, caffeineMg = 160, sugarGrams = 54f, caloriesKcal = 225, timestampMillis = t1),
            DrinkEntry(brand = "Monster", variant = "Original", volumeMl = 500, caffeineMg = 160, sugarGrams = 54f, caloriesKcal = 225, timestampMillis = t1 + 60_000L),
            DrinkEntry(brand = "Red Bull", variant = "Original", volumeMl = 250, caffeineMg = 80, sugarGrams = 27f, caloriesKcal = 110, timestampMillis = t1 + 120_000L)
        )
        val warnings = DrinkSafetyEvaluator.evaluateDailyWarnings(entries, nowMillis = t1 + 180_000L)
        assertTrue(warnings.any { it.severity == WarningSeverity.CRITICAL && it.title.contains("400") })
        assertTrue(warnings.any { it.title.contains("sugar", ignoreCase = true) })
        assertTrue(warnings.any { it.title.contains("stacked", ignoreCase = true) })
        assertTrue(warnings.any { it.title.contains("Late-day", ignoreCase = true) })
    }
}
