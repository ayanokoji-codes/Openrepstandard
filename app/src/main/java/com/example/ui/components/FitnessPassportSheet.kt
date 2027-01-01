package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BottleneckEvaluation
import com.example.data.RepStandardRankEngine
import com.example.data.UserProgress
import com.example.engine.FitnessPassportGenerator
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalElevated
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkOnDarkSecondary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.tnum

/**
 * Local-only Fitness Passport preview + PNG/JSON export using Storage Access Framework.
 * Shows all 5 bottleneck lifts (including Crunches), verified vs unverified PRs, streak & shields.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitnessPassportSheet(
    progress: UserProgress,
    evaluation: BottleneckEvaluation,
    onStatusMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = tierAccentOnDark(evaluation.tier)

    val pngExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                FitnessPassportGenerator.writePngToStream(progress, evaluation, out).getOrThrow()
            } ?: error("Unable to open output stream")
        }.onSuccess {
            onStatusMessage("Exported repstandard_passport.png")
        }.onFailure { err ->
            onStatusMessage("PNG export failed: ${err.localizedMessage ?: "Error"}")
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = FitnessPassportGenerator.buildSummaryJson(progress, evaluation)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open output stream")
        }.onSuccess {
            onStatusMessage("Exported repstandard_passport.json")
        }.onFailure { err ->
            onStatusMessage("JSON export failed: ${err.localizedMessage ?: "Error"}")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WarmCanvas,
        contentColor = InkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Fitness Passport", style = MaterialTheme.typography.headlineMedium, color = InkPrimary)
                    Text(
                        "Shareable card • zero camera frames saved",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("passport_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = InkSecondary)
                }
            }

            CharcoalHeroCard(
                cornerRadius = 24.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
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
                            color = InkOnDark
                        )
                        Text(
                            text = evaluation.currentRank.percentileLabel,
                            style = MaterialTheme.typography.labelMedium.tnum(),
                            color = accent
                        )
                    }
                    CrestMark(
                        emoji = evaluation.currentRank.emoji,
                        tier = evaluation.tier,
                        style = progress.activeCrestStyle,
                        onDark = true,
                        size = 72.dp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "BOTTLENECK: ${evaluation.bottleneckExercise.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberAccent
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 5-lift summary rows (handles odd count cleanly without cramped cells)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    evaluation.liftStandings.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { st ->
                                val isBn = st.exercise == evaluation.bottleneckExercise
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CharcoalElevated)
                                        .border(
                                            1.dp,
                                            if (isBn) AmberAccent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.10f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = st.exercise.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isBn) AmberAccent else InkOnDarkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (st.exercise.isHoldExercise) {
                                            RepStandardRankEngine.formatPlankSeconds(st.verifiedValue)
                                        } else {
                                            "${st.verifiedValue}"
                                        },
                                        style = MaterialTheme.typography.headlineMedium.tnum(),
                                        color = InkOnDark
                                    )
                                    val unvText = if (st.unverifiedBestValue > st.verifiedValue) {
                                        val u = if (st.exercise.isHoldExercise) {
                                            RepStandardRankEngine.formatPlankSeconds(st.unverifiedBestValue)
                                        } else {
                                            "${st.unverifiedBestValue}"
                                        }
                                        "Unv: $u"
                                    } else {
                                        st.rank?.title ?: "Unverified"
                                    }
                                    Text(
                                        text = unvText,
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = InkOnDarkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("TOTAL SP", style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
                        Text("${progress.totalSp}", style = MaterialTheme.typography.titleMedium.tnum(), color = InkOnDark)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("STREAK", style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
                        Text("🔥 ${progress.currentStreakDays}d", style = MaterialTheme.typography.titleMedium.tnum(), color = AmberAccent)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SHIELDS", style = MaterialTheme.typography.labelSmall, color = InkOnDarkSecondary)
                        Text(
                            "🛡️ ${progress.streakShields}/${progress.maxStreakShields}",
                            style = MaterialTheme.typography.titleMedium.tnum(),
                            color = InkOnDark
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { pngExportLauncher.launch("repstandard_passport.png") },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("passport_export_png")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Export PNG", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { jsonExportLauncher.launch("repstandard_passport.json") },
                    border = BorderStroke(1.dp, CardBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("passport_export_json")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = InkPrimary, modifier = Modifier.padding(end = 6.dp))
                    Text("JSON", color = InkPrimary, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
