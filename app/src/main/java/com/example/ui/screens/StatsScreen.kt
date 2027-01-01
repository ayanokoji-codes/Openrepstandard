package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExerciseType
import com.example.data.LocalProgressStore
import com.example.data.UserProgress
import com.example.ui.theme.Amber400
import com.example.ui.theme.Amber500
import com.example.ui.theme.Amber950
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald950
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import kotlin.math.roundToInt

private enum class StatsRange(val label: String, val days: Int?) {
    D7("7d", 7),
    D30("30d", 30),
    ALL("All", null)
}

@Composable
fun StatsScreen(
    progress: UserProgress,
    modifier: Modifier = Modifier
) {
    var exerciseFilter by remember { mutableStateOf<ExerciseType?>(null) }
    var range by remember { mutableStateOf(StatsRange.D7) }

    val filteredSessions = remember(progress.sessions, exerciseFilter, range) {
        val cutoffKey = range.days?.let { LocalProgressStore.dateKeyDaysAgo(it - 1) }
        progress.sessions.filter { s ->
            val exMatch = exerciseFilter == null || s.exercise == exerciseFilter
            val dateMatch = cutoffKey == null || s.dateKey >= cutoffKey
            exMatch && dateMatch
        }
    }

    // Daily Volume Buckets grouped by dateKey
    val volumeSeries = remember(filteredSessions, range) {
        val byDate = filteredSessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.effectiveUnits } }

        when (range) {
            StatsRange.D7 -> (6 downTo 0).map { d ->
                val key = LocalProgressStore.dateKeyDaysAgo(d)
                key to (byDate[key] ?: 0)
            }
            StatsRange.D30 -> (29 downTo 0).map { d ->
                val key = LocalProgressStore.dateKeyDaysAgo(d)
                key to (byDate[key] ?: 0)
            }
            StatsRange.ALL -> {
                if (byDate.isEmpty()) {
                    (6 downTo 0).map { d -> LocalProgressStore.dateKeyDaysAgo(d) to 0 }
                } else {
                    byDate.toSortedMap().entries.toList().takeLast(30).map { it.key to it.value }
                }
            }
        }
    }

    // XP Trend series (last 7 or 14 days matching range)
    val xpSeries = remember(filteredSessions, range) {
        val byDate = filteredSessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.xpEarned } }
        val window = if (range == StatsRange.D7) 7 else 14
        (window - 1 downTo 0).map { d ->
            val key = LocalProgressStore.dateKeyDaysAgo(d)
            key to (byDate[key] ?: 0)
        }
    }

    // 12-week (84-day) Consistency Heatmap buckets
    val heatmapCounts = remember(progress.sessions) {
        progress.sessions.groupBy { it.dateKey }.mapValues { it.value.size }
    }

    val totalVolumeInRange = volumeSeries.sumOf { it.second }
    val totalXpInRange = xpSeries.sumOf { it.second }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "ANALYTICS & STATS",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Daily volume, consistency heatmap, PRs & XP trends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Exercise Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsFilterPill("All", exerciseFilter == null, "stats_filter_all") { exerciseFilter = null }
                ExerciseType.entries.forEach { ex ->
                    StatsFilterPill(
                        label = ex.displayName,
                        selected = exerciseFilter == ex,
                        testTag = "stats_filter_${ex.id}",
                        onClick = { exerciseFilter = ex }
                    )
                }
            }
        }

        // Daily Volume Bar Chart Card
        item {
            Surface(
                color = Slate950,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate800, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.BarChart, contentDescription = null, tint = Emerald400, modifier = Modifier.size(18.dp))
                            Column {
                                Text("DAILY VOLUME", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "$totalVolumeInRange ${if (exerciseFilter?.isHoldExercise == true) "sec" else "units"} in ${range.label}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald400
                                )
                            }
                        }

                        // Range Toggle (7d / 30d / All)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Slate900)
                                .border(1.dp, Slate800, RoundedCornerShape(10.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            StatsRange.entries.forEach { r ->
                                val selected = range == r
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (selected) Emerald500 else Color.Transparent)
                                        .clickable { range = r }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("stats_range_${r.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = r.label,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (selected) OledBlack else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    VolumeBarChart(
                        data = volumeSeries,
                        emptyLabel = "Log a workout to populate your volume chart",
                        barColor = Emerald500,
                        peakColor = Amber400,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = volumeSeries.firstOrNull()?.first?.takeLast(5).orEmpty(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Peak: ${volumeSeries.maxOfOrNull { it.second } ?: 0}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = Amber400
                        )
                        Text(
                            text = volumeSeries.lastOrNull()?.first?.takeLast(5).orEmpty(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Consistency Heatmap (12 weeks x 7 days)
        item {
            Surface(
                color = Slate950,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate800, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("CONSISTENCY HEATMAP", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "LAST 12 WEEKS",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Streak KPI Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StreakChip(
                            label = "STREAK",
                            value = "${progress.currentStreakDays}d",
                            icon = Icons.Default.LocalFireDepartment,
                            tint = Amber400,
                            bg = Amber950,
                            modifier = Modifier.weight(1f)
                        )
                        StreakChip(
                            label = "BEST",
                            value = "${progress.longestStreakDays}d",
                            icon = Icons.Default.TrendingUp,
                            tint = Emerald400,
                            bg = Emerald950,
                            modifier = Modifier.weight(1f)
                        )
                        StreakChip(
                            label = "REST BANK",
                            value = "${progress.earnedRestDays}d",
                            icon = Icons.Default.Shield,
                            tint = Amber400,
                            bg = Amber950,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 12 columns (weeks) x 7 rows (days)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (week in 11 downTo 0) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (dayInWeek in 6 downTo 0) {
                                    val daysAgo = week * 7 + dayInWeek
                                    val key = LocalProgressStore.dateKeyDaysAgo(daysAgo)
                                    val count = heatmapCounts[key] ?: 0
                                    val cellColor = when {
                                        count == 0 -> Slate900
                                        count == 1 -> Emerald950
                                        count == 2 -> Emerald500.copy(alpha = 0.72f)
                                        else -> Emerald400
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(cellColor)
                                            .border(
                                                0.5.dp,
                                                if (daysAgo == 0) Amber400 else Slate800.copy(alpha = 0.5f),
                                                RoundedCornerShape(3.dp)
                                            )
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        listOf(Slate900, Emerald950, Emerald500.copy(alpha = 0.72f), Emerald400).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // XP Trend Card
        item {
            Surface(
                color = Slate950,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Slate800, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("XP TREND", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "+$totalXpInRange XP",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Amber400
                        )
                    }
                    VolumeBarChart(
                        data = xpSeries,
                        emptyLabel = "Earn XP by completing sets",
                        barColor = Amber500,
                        peakColor = Emerald400,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    )
                }
            }
        }

        // Per-Exercise PR & Session Breakdown
        item {
            Text(
                text = "PR & SESSION BREAKDOWN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseType.entries.forEach { ex ->
                    val exSessions = progress.sessions.filter { it.exercise == ex }
                    val pr = progress.personalMax[ex] ?: ex.defaultMax
                    val avg = if (exSessions.isEmpty()) 0 else {
                        (exSessions.sumOf { it.effectiveUnits }.toFloat() / exSessions.size.toFloat()).roundToInt()
                    }
                    val suffix = if (ex.isHoldExercise) "s" else ""

                    Surface(
                        color = Slate900,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Slate800, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(ex.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${exSessions.size} session${if (exSessions.size == 1) "" else "s"} logged",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                BreakdownMini("AVG", "$avg$suffix", MaterialTheme.colorScheme.onSurface)
                                BreakdownMini("PR", "$pr$suffix", Emerald400)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeBarChart(
    data: List<Pair<String, Int>>,
    emptyLabel: String,
    barColor: Color,
    peakColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = data.maxOfOrNull { it.second } ?: 0
    if (maxVal <= 0) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Slate900)
                .border(1.dp, Slate800, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val count = data.size.coerceAtLeast(1)
        val gap = (if (count > 14) 3.dp else 6.dp).toPx()
        val barWidth = ((w - gap * (count - 1)) / count).coerceAtLeast(3.dp.toPx())

        // Baseline & mid guide
        drawLine(
            color = Slate800,
            start = Offset(0f, h),
            end = Offset(w, h),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Slate800.copy(alpha = 0.5f),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 0.8.dp.toPx()
        )

        data.forEachIndexed { idx, (_, value) ->
            val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val barH = if (value > 0) (ratio * (h - 8.dp.toPx())).coerceAtLeast(6.dp.toPx()) else 2.dp.toPx()
            val x = idx * (barWidth + gap)
            val y = h - barH
            val color = when {
                value == 0 -> Slate800.copy(alpha = 0.6f)
                value == maxVal -> peakColor
                else -> barColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@Composable
private fun StreakChip(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg.copy(alpha = 0.7f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint.copy(alpha = 0.8f))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = tint
            )
        }
    }
}

@Composable
private fun BreakdownMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = color
        )
    }
}

@Composable
private fun StatsFilterPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Emerald500 else Slate900)
            .border(1.dp, if (selected) Emerald500 else Slate800, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) OledBlack else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
