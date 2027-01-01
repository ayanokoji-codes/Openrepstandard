package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AmbientTintOption
import com.example.data.CrestEngravingStyle
import com.example.data.MetallicTier
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CharcoalBorder
import com.example.ui.theme.CharcoalHero
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessSoft
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TierBronze
import com.example.ui.theme.TierBronzeSoft
import com.example.ui.theme.TierGold
import com.example.ui.theme.TierGoldSoft
import com.example.ui.theme.TierPlatinum
import com.example.ui.theme.TierPlatinumSoft
import com.example.ui.theme.TierSilver
import com.example.ui.theme.TierSilverOnDark
import com.example.ui.theme.TierSilverSoft
import com.example.ui.theme.WarmCanvasAlt

fun tierAccentColor(tier: MetallicTier): Color = when (tier) {
    MetallicTier.NO_STANDARD -> TierBronze
    MetallicTier.BUILDING -> TierSilver
    MetallicTier.PROVEN -> TierGold
    MetallicTier.ELITE -> TierPlatinum
}

fun tierAccentOnDark(tier: MetallicTier): Color = when (tier) {
    MetallicTier.NO_STANDARD -> TierBronze
    MetallicTier.BUILDING -> TierSilverOnDark
    MetallicTier.PROVEN -> AmberAccent
    MetallicTier.ELITE -> TierSilverOnDark
}

fun tierSoftColor(tier: MetallicTier): Color = when (tier) {
    MetallicTier.NO_STANDARD -> TierBronzeSoft
    MetallicTier.BUILDING -> TierSilverSoft
    MetallicTier.PROVEN -> TierGoldSoft
    MetallicTier.ELITE -> TierPlatinumSoft
}

fun effectiveAmbientColor(tier: MetallicTier, tintOption: AmbientTintOption): Color = when (tintOption) {
    AmbientTintOption.TIER_AUTO -> tierAccentColor(tier)
    AmbientTintOption.OBSIDIAN_NEUTRAL -> TierSilver
    AmbientTintOption.BRUSHED_BRONZE -> TierBronze
    AmbientTintOption.FORGED_SILVER -> TierSilver
    AmbientTintOption.SOVEREIGN_GOLD -> TierGold
}

/**
 * Clean Warm Editorial white surface card with subtle hairline border (#E5E2DA).
 * Preserves the `GlassCard` symbol name for compatibility across existing sheets.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = CardBorder,
    reducedMotion: Boolean = false,
    showSpecularHighlight: Boolean = false,
    backgroundColor: Color = SurfaceWhite,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * High-contrast deep charcoal hero/CTA card (#111214) with crisp white typography.
 */
@Composable
fun CharcoalHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color = CharcoalBorder,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = CharcoalHero,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Single-line safe HUD pill for Rank, Streak, and Streak Shield counters.
 */
@Composable
fun GlassHudPill(
    text: String,
    accent: Color = InkPrimary,
    backgroundColor: Color = WarmCanvasAlt,
    borderColor: Color = CardBorder,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TierBadge(
    tier: MetallicTier,
    onDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = if (onDark) tierAccentOnDark(tier) else tierAccentColor(tier)
    val bg = if (onDark) accent.copy(alpha = 0.16f) else tierSoftColor(tier)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = if (onDark) 0.45f else 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = "${tier.label} • ${tier.accentLabel}".uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CrestMark(
    emoji: String,
    tier: MetallicTier,
    style: CrestEngravingStyle,
    onDark: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val accent = if (onDark) tierAccentOnDark(tier) else tierAccentColor(tier)
    val fill = if (onDark) Color(0xFF1D1F24) else SurfaceWhite
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeThin = 1.5.dp.toPx()
            val radius = this.size.minDimension / 2f - strokeThin
            drawCircle(
                color = fill,
                radius = radius
            )
            when (style) {
                CrestEngravingStyle.MINIMAL -> {
                    drawCircle(
                        color = accent.copy(alpha = 0.72f),
                        radius = radius,
                        style = Stroke(width = strokeThin)
                    )
                }
                CrestEngravingStyle.DOUBLE_BEVEL -> {
                    drawCircle(
                        color = accent.copy(alpha = 0.85f),
                        radius = radius,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = if (onDark) Color.White.copy(alpha = 0.22f) else InkPrimary.copy(alpha = 0.12f),
                        radius = radius - 5.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                CrestEngravingStyle.MEDALLION -> {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(accent, AmberAccent, accent, accent.copy(alpha = 0.4f), accent)
                        ),
                        radius = radius,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = accent.copy(alpha = 0.35f),
                        radius = radius - 6.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
        Text(
            text = emoji,
            style = MaterialTheme.typography.headlineMedium,
            color = if (onDark) InkOnDark else InkPrimary
        )
    }
}

@Composable
fun VerificationChip(
    isVerified: Boolean,
    isAborted: Boolean = false,
    onDark: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (label, fg, bg) = when {
        isAborted -> Triple("ABORTED", StatusError, if (onDark) StatusError.copy(alpha = 0.20f) else StatusErrorSoft)
        isVerified -> Triple("VERIFIED", if (onDark) Color(0xFF6EE7A8) else StatusSuccess, if (onDark) StatusSuccess.copy(alpha = 0.22f) else StatusSuccessSoft)
        else -> Triple("UNVERIFIED", if (onDark) Color(0xFFB8BCC4) else InkSecondary, if (onDark) Color.White.copy(alpha = 0.08f) else WarmCanvasAlt)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AmberBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AmberSoft)
            .border(1.dp, AmberAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = AmberDeep,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
