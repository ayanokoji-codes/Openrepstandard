package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DAILY_CAFFEINE_CAP_MG
import com.example.data.DrinkArrangementGroup
import com.example.data.DrinkArrangementGrouper
import com.example.data.DrinkCatalog
import com.example.data.DrinkEntry
import com.example.data.DrinkSafetyEvaluator
import com.example.data.DrinkScanDraft
import com.example.data.LocalProgressStore
import com.example.data.SUGAR_GRAMS_PER_CUBE
import com.example.data.WarningSeverity
import com.example.ui.components.CharcoalHeroCard
import com.example.ui.components.DrinkConfirmSheet
import com.example.ui.components.DrinkScannerSheet
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkOnDarkSecondary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class DrinkWindow(val label: String) {
    TODAY("Today"),
    WEEK("7 Days")
}

@Composable
fun DrinksScreen(
    entries: List<DrinkEntry>,
    onAddDrink: (DrinkEntry) -> Unit,
    onRemoveDrink: (String) -> Unit,
    onExportCsv: () -> String,
    onExportJson: () -> String,
    onStatusMessage: (String) -> Unit,
    reducedMotion: Boolean = false,
    embeddedInProgram: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var window by remember { mutableStateOf(DrinkWindow.TODAY) }
    var showScanner by remember { mutableStateOf(false) }
    var confirmDraft by remember { mutableStateOf<DrinkScanDraft?>(null) }

    val todayKey = remember { LocalProgressStore.todayDateKey() }
    val weekCutoff = remember { LocalProgressStore.dateKeyDaysAgo(6) }

    val todayEntries = remember(entries, todayKey) {
        entries.filter { it.dateKey == todayKey }
    }
    val visibleEntries = remember(entries, window, todayKey, weekCutoff) {
        if (window == DrinkWindow.TODAY) todayEntries
        else entries.filter { it.dateKey >= weekCutoff }
    }

    val groupedArrangements = remember(visibleEntries) {
        DrinkArrangementGrouper.group(visibleEntries)
    }

    val totalCaffeineToday = todayEntries.sumOf { it.caffeineMg }
    val totalSugarToday = todayEntries.sumOf { it.sugarGrams.toDouble() }.toFloat()
    val totalKcalToday = todayEntries.sumOf { it.caloriesKcal }
    val cubesToday = totalSugarToday / SUGAR_GRAMS_PER_CUBE
    val capFraction = (totalCaffeineToday.toFloat() / DAILY_CAFFEINE_CAP_MG.toFloat()).coerceIn(0f, 1f)
    val warnings = remember(todayEntries) { DrinkSafetyEvaluator.evaluateDailyWarnings(todayEntries) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val csv = onExportCsv()
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
            onStatusMessage("Exported drinks_log.csv")
        } catch (e: Exception) {
            onStatusMessage("CSV export failed: ${e.localizedMessage ?: "Error"}")
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val json = onExportJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            onStatusMessage("Exported drinks_log.json")
        } catch (e: Exception) {
            onStatusMessage("JSON export failed: ${e.localizedMessage ?: "Error"}")
        }
    }

    val listModifier = if (embeddedInProgram) {
        modifier
            .fillMaxSize()
            .background(WarmCanvas)
    } else {
        modifier
            .fillMaxSize()
            .background(WarmCanvas)
            .statusBarsPadding()
    }

    LazyColumn(
        modifier = listModifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Privacy badge + CSV/JSON exports
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (embeddedInProgram) "Text-only • zero images saved" else "Drinks • text-only log",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { csvLauncher.launch("drinks_log.csv") },
                        modifier = Modifier.testTag("export_drinks_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Export drinks CSV", tint = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = { jsonLauncher.launch("drinks_log.json") },
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("export_drinks_json_button")
                    ) {
                        Text("JSON", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                    }
                }
            }
        }

        // Daily Totals Charcoal Hero Card
        item {
            val meterColor = when {
                totalCaffeineToday >= DAILY_CAFFEINE_CAP_MG -> Color(0xFFF87171)
                totalCaffeineToday >= 300 -> AmberAccent
                else -> InkOnDark
            }
            CharcoalHeroCard(contentPadding = PaddingValues(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("TODAY'S CAFFEINE", style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
                        Text(
                            text = "$totalCaffeineToday mg",
                            style = MaterialTheme.typography.displayMedium.tnum(),
                            color = meterColor
                        )
                    }
                    Text(
                        text = "/ $DAILY_CAFFEINE_CAP_MG mg",
                        style = MaterialTheme.typography.labelMedium.tnum(),
                        color = InkOnDarkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                LinearProgressIndicator(
                    progress = { capFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (totalCaffeineToday >= DAILY_CAFFEINE_CAP_MG) Color(0xFFF87171) else AmberAccent,
                    trackColor = Color.White.copy(alpha = 0.14f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DrinkKpi("SUGAR", "${totalSugarToday.roundToInt()} g", InkOnDark, Modifier.weight(1f))
                    DrinkKpi("CUBES", String.format(Locale.US, "%.1f", cubesToday), AmberAccent, Modifier.weight(1f))
                    DrinkKpi("ENERGY", "$totalKcalToday kcal", InkOnDark, Modifier.weight(1f))
                    DrinkKpi("CANS", "${todayEntries.size}", InkOnDarkSecondary, Modifier.weight(1f))
                }
            }
        }

        // Soft FSSAI / Daily-Cap / Late-Day Warnings
        if (warnings.isNotEmpty()) {
            items(warnings) { w ->
                val (bg, borderCol, accent) = when (w.severity) {
                    WarningSeverity.CRITICAL -> Triple(StatusErrorSoft, StatusError.copy(alpha = 0.5f), StatusError)
                    WarningSeverity.AMBER -> Triple(AmberSoft, AmberAccent.copy(alpha = 0.5f), AmberDeep)
                    WarningSeverity.INFO -> Triple(SurfaceWhite, CardBorder, InkPrimary)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .border(1.dp, borderCol, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Column {
                        Text(w.title, style = MaterialTheme.typography.titleMedium, color = accent)
                        Text(w.detail, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                }
            }
        }

        // Primary Actions: Scan Can (OCR) | Quick Add (Manual)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showScanner = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 50.dp)
                        .testTag("scan_drink_can_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalHero,
                        contentColor = InkOnDark
                    )
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Can", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        val preset = DrinkCatalog.presetFor("Monster", "Zero Ultra", 500)
                        confirmDraft = DrinkScanDraft(
                            brand = preset.brand,
                            variant = preset.variant,
                            volumeMl = preset.volumeMl,
                            caffeineMg = preset.caffeineMg,
                            sugarGrams = preset.sugarGrams,
                            caloriesKcal = preset.caloriesKcal,
                            detectedLabel = "",
                            source = "MANUAL"
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("manual_add_drink_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Quick Add", color = InkPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Today vs 7 Days Toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WarmCanvasAlt)
                    .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DrinkWindow.entries.forEach { w ->
                    val selected = window == w
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) SurfaceWhite else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) CardBorder else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { window = w }
                            .testTag("drinks_window_${w.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = w.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) InkPrimary else InkSecondary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "GROUPED BY ARRANGEMENT (${groupedArrangements.size})",
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = InkSecondary
            )
        }

        if (groupedArrangements.isEmpty()) {
            item {
                GlassCard(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.LocalCafe, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(32.dp))
                        Text("No drinks logged in ${window.label.lowercase()}", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                        Text(
                            text = "Scan a Predator, Monster, or Red Bull can in memory or tap Quick Add.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(groupedArrangements, key = { it.groupKey }) { group ->
                DrinkArrangementCard(
                    group = group,
                    onAddOneMore = {
                        val s = group.entries.first()
                        onAddDrink(
                            DrinkEntry(
                                brand = s.brand,
                                variant = s.variant,
                                volumeMl = s.volumeMl,
                                caffeineMg = s.caffeineMg,
                                sugarGrams = s.sugarGrams,
                                caloriesKcal = s.caloriesKcal,
                                source = "MANUAL"
                            )
                        )
                    },
                    onRemoveLatest = {
                        group.entries.firstOrNull()?.id?.let(onRemoveDrink)
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showScanner) {
        DrinkScannerSheet(
            onDraftConfirmed = { draft ->
                showScanner = false
                confirmDraft = draft
            },
            onManualEntry = {
                showScanner = false
                val preset = DrinkCatalog.presetFor("Red Bull", "Original", 250)
                confirmDraft = DrinkScanDraft(
                    brand = preset.brand,
                    variant = preset.variant,
                    volumeMl = preset.volumeMl,
                    caffeineMg = preset.caffeineMg,
                    sugarGrams = preset.sugarGrams,
                    caloriesKcal = preset.caloriesKcal,
                    detectedLabel = "",
                    source = "MANUAL"
                )
            },
            onDismiss = { showScanner = false }
        )
    }

    confirmDraft?.let { draft ->
        DrinkConfirmSheet(
            initialDraft = draft,
            todayEntries = todayEntries,
            onSave = { entry ->
                onAddDrink(entry)
                confirmDraft = null
            },
            onDismiss = { confirmDraft = null }
        )
    }
}

@Composable
private fun DrinkArrangementCard(
    group: DrinkArrangementGroup,
    onAddOneMore: () -> Unit,
    onRemoveLatest: () -> Unit
) {
    GlassCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "×${group.count}",
                        style = MaterialTheme.typography.titleMedium.tnum(),
                        fontWeight = FontWeight.Bold,
                        color = AmberDeep
                    )
                }
                Column {
                    Text(
                        text = "${group.brand} ${group.variant}",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "${group.volumeMl} ml • last ${formatDrinkTime(group.lastTimestampMillis)}",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = InkSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemoveLatest) {
                    Icon(Icons.Default.Remove, contentDescription = "Remove one can", tint = InkSecondary)
                }
                IconButton(onClick = onAddOneMore) {
                    Icon(Icons.Default.Add, contentDescription = "Add one more can", tint = InkPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(WarmCanvasAlt)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GroupMetric("CAFFEINE", "${group.totalCaffeineMg} mg", InkPrimary)
            GroupMetric("SUGAR", "${group.totalSugarGrams.roundToInt()} g (${String.format(Locale.US, "%.1f", group.sugarCubes)}c)", AmberDeep)
            GroupMetric("ENERGY", "${group.totalCaloriesKcal} kcal", InkSecondary)
        }
    }
}

@Composable
private fun DrinkKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tnum(),
            color = color
        )
    }
}

@Composable
private fun GroupMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.tnum(),
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

private fun formatDrinkTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))
