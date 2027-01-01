package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DrinkCatalog
import com.example.data.DrinkEntry
import com.example.data.DrinkSafetyEvaluator
import com.example.data.DrinkScanDraft
import com.example.data.SUGAR_GRAMS_PER_CUBE
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber950
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledSurface
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrinkConfirmSheet(
    initialDraft: DrinkScanDraft,
    todayEntries: List<DrinkEntry>,
    onSave: (DrinkEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var brand by remember(initialDraft) { mutableStateOf(initialDraft.brand) }
    var variant by remember(initialDraft) { mutableStateOf(initialDraft.variant) }
    var volumeMl by remember(initialDraft) { mutableStateOf(initialDraft.volumeMl.toString()) }
    var caffeineMg by remember(initialDraft) { mutableStateOf(initialDraft.caffeineMg.toString()) }
    var sugarGrams by remember(initialDraft) {
        mutableStateOf(
            if (initialDraft.sugarGrams % 1f == 0f) initialDraft.sugarGrams.toInt().toString()
            else String.format(Locale.US, "%.1f", initialDraft.sugarGrams)
        )
    }
    var caloriesKcal by remember(initialDraft) { mutableStateOf(initialDraft.caloriesKcal.toString()) }

    val parsedVolume = volumeMl.toIntOrNull()?.coerceAtLeast(50) ?: initialDraft.volumeMl
    val parsedCaffeine = caffeineMg.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val parsedSugar = sugarGrams.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
    val parsedKcal = caloriesKcal.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val previewCubes = parsedSugar / SUGAR_GRAMS_PER_CUBE

    val previewEntry = DrinkEntry(
        brand = brand.trim().ifBlank { "Energy Drink" },
        variant = variant.trim().ifBlank { "Original" },
        volumeMl = parsedVolume,
        caffeineMg = parsedCaffeine,
        sugarGrams = parsedSugar,
        caloriesKcal = parsedKcal,
        source = initialDraft.source,
        detectedLabel = initialDraft.detectedLabel
    )
    val projectedWarnings = remember(todayEntries, parsedCaffeine, parsedSugar) {
        DrinkSafetyEvaluator.evaluateDailyWarnings(todayEntries + previewEntry)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.LocalCafe, contentDescription = null, tint = Emerald400)
                Column {
                    Text(
                        text = if (initialDraft.source == "SCAN") "CONFIRM SCANNED CAN" else "LOG DRINK",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Edit nutrition values if needed • stored as text only",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Quick Brand Preset Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Predator" to "Original",
                    "Monster" to "Zero Ultra",
                    "Monster" to "Original",
                    "Red Bull" to "Original",
                    "Red Bull" to "Sugar Free"
                ).forEach { (b, v) ->
                    val active = brand.equals(b, ignoreCase = true) && variant.equals(v, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) Emerald500 else Slate900)
                            .border(1.dp, if (active) Emerald500 else Slate800, RoundedCornerShape(10.dp))
                            .clickable {
                                val size = if (b == "Monster") 500 else 250
                                val p = DrinkCatalog.presetFor(b, v, size)
                                brand = p.brand
                                variant = p.variant
                                volumeMl = p.volumeMl.toString()
                                caffeineMg = p.caffeineMg.toString()
                                sugarGrams = if (p.sugarGrams % 1f == 0f) p.sugarGrams.toInt().toString() else p.sugarGrams.toString()
                                caloriesKcal = p.caloriesKcal.toString()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (v == "Original") b else "$b $v",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) OledBlack else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_brand_input")
                )
                OutlinedTextField(
                    value = variant,
                    onValueChange = { variant = it },
                    label = { Text("Variant") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_variant_input")
                )
            }

            // Can Size Quick Chips (250 ml / 350 ml / 500 ml)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrinkCatalog.COMMON_SIZES_ML.forEach { size ->
                    val selected = parsedVolume == size
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Amber400 else Slate900)
                            .border(1.dp, if (selected) Amber400 else Slate800, RoundedCornerShape(10.dp))
                            .clickable {
                                val p = DrinkCatalog.presetFor(brand, variant, size)
                                volumeMl = size.toString()
                                caffeineMg = p.caffeineMg.toString()
                                sugarGrams = if (p.sugarGrams % 1f == 0f) p.sugarGrams.toInt().toString() else p.sugarGrams.toString()
                                caloriesKcal = p.caloriesKcal.toString()
                            }
                            .testTag("drink_size_${size}ml"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$size ml",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (selected) OledBlack else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Editable Nutrition Row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = caffeineMg,
                    onValueChange = { caffeineMg = it.filter(Char::isDigit) },
                    label = { Text("Caffeine (mg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_caffeine_input")
                )
                OutlinedTextField(
                    value = sugarGrams,
                    onValueChange = { raw -> sugarGrams = raw.filter { it.isDigit() || it == '.' } },
                    label = { Text("Sugar (g)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_sugar_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = caloriesKcal,
                    onValueChange = { caloriesKcal = it.filter(Char::isDigit) },
                    label = { Text("Calories (kcal)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_calories_input")
                )
                OutlinedTextField(
                    value = volumeMl,
                    onValueChange = { volumeMl = it.filter(Char::isDigit) },
                    label = { Text("Volume (ml)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drink_volume_input")
                )
            }

            // Sugar-cube equivalent summary
            Text(
                text = "Sugar equivalent: ${String.format(Locale.US, "%.1f", previewCubes)} cubes (4g/cube) • Total today after save: ${todayEntries.sumOf { it.caffeineMg } + parsedCaffeine} mg",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 11.sp,
                color = Emerald400
            )

            // Preview soft warning if triggered
            projectedWarnings.firstOrNull()?.let { w ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Amber950.copy(alpha = 0.85f))
                        .border(1.dp, Amber400.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Amber400, modifier = Modifier.size(18.dp))
                    Text(w.title, style = MaterialTheme.typography.bodyMedium, color = Amber400)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate700)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onSave(previewEntry) },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("save_drink_entry_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Emerald500,
                        contentColor = OledBlack
                    )
                ) {
                    Text("Save to Log")
                }
            }
        }
    }
}
