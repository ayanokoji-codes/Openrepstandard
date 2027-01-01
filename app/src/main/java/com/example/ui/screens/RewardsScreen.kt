package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AmbientTintOption
import com.example.data.CrestEngravingStyle
import com.example.data.RankEntry
import com.example.data.RepStandardRankEngine
import com.example.data.RewardPerk
import com.example.data.RewardUnlockConditionType
import com.example.data.UserProgress
import com.example.ui.components.CharcoalHeroCard
import com.example.ui.components.CrestMark
import com.example.ui.components.GlassCard
import com.example.ui.components.TierBadge
import com.example.ui.components.tierAccentColor
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkOnDarkSecondary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarmCanvas
import com.example.ui.theme.WarmCanvasAlt
import com.example.ui.theme.tnum

private enum class ProfileSubTab(val label: String) {
    LADDER("Ladder"),
    VAULT("Vault"),
    LOOK("Settings")
}

/**
 * Profile tab hosting Fitness Passport summary, Streak Shields status, Backup,
 * editable 18-rank 5-lift ladder (including Crunches), Rewards Vault, and display settings.
 */
@Composable
fun RewardsScreen(
    progress: UserProgress,
    rankLadder: List<RankEntry>,
    onSavePerk: (RewardPerk) -> Unit,
    onToggleClaimPerk: (String) -> Unit,
    onDeletePerk: (String) -> Unit,
    onSelectAmbientTint: (AmbientTintOption) -> Unit,
    onSelectCrestStyle: (CrestEngravingStyle) -> Unit,
    onToggleCompactDensity: () -> Unit,
    onToggleReducedMotion: () -> Unit,
    onUpdateRankLadderJson: (String) -> Result<Unit>,
    onResetRankLadder: () -> Unit,
    onExportRankLadderJson: () -> String,
    onOpenPassport: () -> Unit,
    onOpenBackupSheet: () -> Unit = {}
) {
    val evaluation = remember(progress.verifiedPersonalMax, progress.personalMax, rankLadder) {
        progress.bottleneckEvaluation(rankLadder)
    }
    var subTab by remember { mutableStateOf(ProfileSubTab.LADDER) }
    var showAddPerkDialog by remember { mutableStateOf(false) }
    var showJsonEditorDialog by remember { mutableStateOf(false) }
    var jsonDraft by remember { mutableStateOf("") }
    var jsonError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCanvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Profile", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenBackupSheet,
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_backup")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = "Backup", tint = InkPrimary)
                    }
                    OutlinedButton(
                        onClick = onOpenPassport,
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rewards_open_passport")
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = "Fitness Passport", tint = InkPrimary)
                    }
                }
            }
        }

        // Charcoal Passport Summary Card
        item {
            CharcoalHeroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPassport),
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TierBadge(tier = evaluation.tier, onDark = true)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (evaluation.isBelowFirstRank) "Unranked" else evaluation.currentRank.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = InkOnDark
                        )
                        Text(
                            text = "${progress.totalSp} SP • ${RepStandardRankEngine.formatMultiplier(progress.consistencyMultiplier)} • ${progress.currentStreakDays}d streak",
                            style = MaterialTheme.typography.bodySmall.tnum(),
                            color = InkOnDarkSecondary
                        )
                    }
                    CrestMark(
                        emoji = evaluation.currentRank.emoji,
                        tier = evaluation.tier,
                        style = progress.activeCrestStyle,
                        onDark = true,
                        size = 56.dp
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberAccent.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = AmberAccent)
                        Text(
                            text = "Streak Shields: ${progress.streakShields}/${progress.maxStreakShields}",
                            style = MaterialTheme.typography.labelMedium.tnum(),
                            color = AmberAccent
                        )
                    }
                    Text(
                        text = "Next in ${progress.daysUntilNextShield}d",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = InkOnDarkSecondary
                    )
                }
            }
        }

        // Sub-tab selector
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
                ProfileSubTab.entries.forEach { tab ->
                    val selected = subTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) CharcoalHero else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { subTab = tab }
                            .testTag("rewards_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) InkOnDark else InkSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        when (subTab) {
            ProfileSubTab.LADDER -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "18-RANK 5-GATE LADDER",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        TextButton(
                            onClick = {
                                jsonDraft = onExportRankLadderJson()
                                jsonError = null
                                showJsonEditorDialog = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("rewards_edit_json_button")
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null, tint = InkPrimary, modifier = Modifier.padding(end = 6.dp))
                            Text("Edit JSON", color = InkPrimary)
                        }
                    }
                }

                itemsIndexed(rankLadder, key = { _, r -> r.id }) { idx, rank ->
                    val accent = tierAccentColor(rank.tier)
                    val isCurrent = !evaluation.isBelowFirstRank && evaluation.currentRankIndex == idx
                    val isUnlocked = evaluation.currentRankIndex >= idx
                    GlassCard(
                        borderColor = when {
                            isCurrent -> AmberAccent
                            isUnlocked -> accent.copy(alpha = 0.45f)
                            else -> CardBorder
                        },
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(rank.emoji, style = MaterialTheme.typography.headlineMedium)
                                Column {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rank.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isUnlocked || isCurrent) InkPrimary else InkSecondary
                                        )
                                        if (isCurrent) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(AmberSoft)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("CURRENT", style = MaterialTheme.typography.labelSmall, color = AmberDeep)
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${rank.tier.label} • ${rank.percentileLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                }
                            }
                            if (isUnlocked) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Unlocked", tint = AmberDeep)
                            } else {
                                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = InkMuted)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "PUSH ${rank.pushups}  •  SQUAT ${rank.squats}  •  SITUP ${rank.situps}  •  CRUNCH ${rank.crunches}  •  PLANK ${RepStandardRankEngine.formatPlankSeconds(rank.plankSeconds)}",
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = InkSecondary
                        )
                    }
                }
            }

            ProfileSubTab.VAULT -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("USER-DEFINED VAULT", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            Text("Real-world perks you set", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                        }
                        Button(
                            onClick = { showAddPerkDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("vault_add_perk_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                            Text("Add", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                itemsIndexed(progress.rewardPerks, key = { _, p -> p.id }) { _, perk ->
                    val unlocked = RepStandardRankEngine.isPerkUnlocked(perk, evaluation, progress.weeklySp, rankLadder)
                    val accent = if (unlocked) AmberDeep else InkSecondary
                    GlassCard(
                        borderColor = if (unlocked) AmberAccent else CardBorder,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(perk.title, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                if (perk.note.isNotBlank()) {
                                    Text(perk.note, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                }
                                val ruleLabel = when (perk.conditionType) {
                                    RewardUnlockConditionType.WEEKLY_SP -> "Requires ${perk.targetSp} weekly SP (${progress.weeklySp}/${perk.targetSp})"
                                    RewardUnlockConditionType.GOLD_TIER -> "Requires Gold Tier (Stoic+)"
                                }
                                Text(
                                    text = ruleLabel,
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = accent
                                )
                            }
                            IconButton(
                                onClick = { onDeletePerk(perk.id) },
                                modifier = Modifier.testTag("vault_delete_${perk.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete perk", tint = InkMuted)
                            }
                        }
                        if (unlocked) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { onToggleClaimPerk(perk.id) },
                                border = BorderStroke(1.dp, AmberAccent),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (perk.isClaimed) "Claimed • Tap to Reset" else "Mark Claimed",
                                    color = AmberDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            ProfileSubTab.LOOK -> {
                item {
                    GlassCard(contentPadding = PaddingValues(16.dp)) {
                        Text("DISPLAY", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduced Motion", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Minimize decorative effects", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Switch(
                                checked = progress.reducedMotion,
                                onCheckedChange = { onToggleReducedMotion() },
                                colors = SwitchDefaults.colors(checkedThumbColor = SurfaceWhite, checkedTrackColor = CharcoalHero),
                                modifier = Modifier.testTag("cosmetics_reduced_motion")
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Compact Density", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("Tighter spacing for lists", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            Switch(
                                checked = progress.compactDensity,
                                onCheckedChange = { onToggleCompactDensity() },
                                colors = SwitchDefaults.colors(checkedThumbColor = SurfaceWhite, checkedTrackColor = CharcoalHero),
                                modifier = Modifier.testTag("cosmetics_compact_density")
                            )
                        }
                    }
                }

                item {
                    Text("CREST STYLE", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }

                itemsIndexed(CrestEngravingStyle.entries) { _, style ->
                    val unlocked = RepStandardRankEngine.isCrestUnlocked(style, progress.totalSp, evaluation)
                    val selected = progress.activeCrestStyle == style
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = unlocked) { onSelectCrestStyle(style) },
                        borderColor = if (selected) AmberAccent else CardBorder,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(style.label, style = MaterialTheme.typography.titleMedium, color = if (unlocked) InkPrimary else InkMuted)
                                Text(style.unlockRule, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            }
                            if (selected) {
                                Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = AmberDeep)
                            } else if (!unlocked) {
                                Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = InkMuted)
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onOpenBackupSheet,
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, tint = InkPrimary, modifier = Modifier.padding(end = 6.dp))
                        Text("Backup & Restore JSON", color = InkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showAddPerkDialog) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var condType by remember { mutableStateOf(RewardUnlockConditionType.WEEKLY_SP) }
        var targetSp by remember { mutableIntStateOf(500) }
        AlertDialog(
            onDismissRequest = { showAddPerkDialog = false },
            containerColor = SurfaceWhite,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            title = { Text("Add Personal Reward") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(48) },
                        label = { Text("Reward title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CharcoalHero, unfocusedBorderColor = CardBorder)
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(120) },
                        label = { Text("Note (optional)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CharcoalHero, unfocusedBorderColor = CardBorder)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RewardUnlockConditionType.entries.forEach { ct ->
                            FilterChip(
                                selected = condType == ct,
                                onClick = { condType = ct },
                                label = { Text(if (ct == RewardUnlockConditionType.WEEKLY_SP) "Weekly SP" else "Gold Tier") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (condType == RewardUnlockConditionType.WEEKLY_SP) {
                        OutlinedTextField(
                            value = targetSp.toString(),
                            onValueChange = { targetSp = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(50, 50000) ?: 500 },
                            label = { Text("Target weekly SP") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CharcoalHero, unfocusedBorderColor = CardBorder)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSavePerk(
                                RewardPerk(
                                    title = title.trim(),
                                    note = note.trim(),
                                    conditionType = condType,
                                    targetSp = targetSp
                                )
                            )
                            showAddPerkDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPerkDialog = false }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    if (showJsonEditorDialog) {
        AlertDialog(
            onDismissRequest = { showJsonEditorDialog = false },
            containerColor = SurfaceWhite,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            title = { Text("Edit rank_ladder.json") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = jsonDraft,
                        onValueChange = { jsonDraft = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        textStyle = MaterialTheme.typography.labelSmall.tnum(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = CharcoalHero, unfocusedBorderColor = CardBorder)
                    )
                    if (jsonError != null) {
                        Text(jsonError!!, style = MaterialTheme.typography.labelSmall, color = StatusError)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = onUpdateRankLadderJson(jsonDraft)
                        res.onSuccess { showJsonEditorDialog = false }
                            .onFailure { jsonError = it.localizedMessage ?: "Invalid JSON" }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CharcoalHero, contentColor = InkOnDark)
                ) {
                    Text("Save JSON")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onResetRankLadder()
                        showJsonEditorDialog = false
                    }) {
                        Text("Reset", color = AmberDeep)
                    }
                    TextButton(onClick = { showJsonEditorDialog = false }) {
                        Text("Cancel", color = InkSecondary)
                    }
                }
            }
        )
    }
}
