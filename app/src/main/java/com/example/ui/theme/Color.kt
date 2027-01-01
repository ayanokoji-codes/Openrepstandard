package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// RepStandard Warm Editorial Reference Palette
val WarmCanvas = Color(0xFFF6F5F2)          // Main light canvas
val WarmCanvasAlt = Color(0xFFEFEDE8)       // Subtle inset pill/chip background
val SurfaceWhite = Color(0xFFFFFFFF)        // Crisp white surface cards
val CardBorder = Color(0xFFE5E2DA)          // Subtle hairline border on white cards
val CardBorderStrong = Color(0xFFD2CEC4)

val CharcoalHero = Color(0xFF111214)        // Deep charcoal/black hero & CTA cards
val CharcoalElevated = Color(0xFF1B1D21)    // Slightly lifted dark card surface
val CharcoalBorder = Color(0x1FFFFFFF)      // Hairline white border on dark cards

val InkPrimary = Color(0xFF111214)          // Primary text on light surfaces
val InkSecondary = Color(0xFF5D6066)        // Secondary text on light surfaces
val InkMuted = Color(0xFF8A8D93)            // Muted labels on light surfaces
val InkOnDark = Color(0xFFFFFFFF)           // Primary text on charcoal hero
val InkOnDarkSecondary = Color(0xFFA7ABB3)  // Secondary text on charcoal hero

// Primary Amber/Gold Accent (streaks, active day pills, challenge badges)
val AmberAccent = Color(0xFFE59A1A)
val AmberDeep = Color(0xFFD97706)
val AmberSoft = Color(0xFFFEF3C7)
val AmberBorder = Color(0xFFF2C97D)

// Metallic Tier Accents (reserved for rank crests, PRs, and tier milestones)
val TierBronze = Color(0xFFCD7F32)
val TierBronzeSoft = Color(0xFFF7ECE1)
val TierSilver = Color(0xFF8D97A5)
val TierSilverOnDark = Color(0xFFC0C7D1)
val TierSilverSoft = Color(0xFFECEFF3)
val TierGold = Color(0xFFD99B1C)
val TierGoldSoft = Color(0xFFFDF3DC)
val TierPlatinum = Color(0xFF4F5968)
val TierPlatinumSoft = Color(0xFFE8ECF2)

// Restrained functional status tones
val StatusSuccess = Color(0xFF1F7A4C)
val StatusSuccessSoft = Color(0xFFE7F5ED)
val StatusWarning = Color(0xFFD97706)
val StatusWarningSoft = Color(0xFFFEF3C7)
val StatusError = Color(0xFFC23B3B)
val StatusErrorSoft = Color(0xFFFDECEC)

// Compatibility aliases mapped cleanly to the new Warm Editorial palette
// so every secondary sheet/component renders cohesively with zero neon leaks.
val TrueBlack = CharcoalHero
val DeepCharcoal = CharcoalElevated
val GlassSurface = SurfaceWhite
val GlassSurfaceReduced = SurfaceWhite
val GlassSurfaceSolid = SurfaceWhite
val GlassSurfaceElevated = WarmCanvasAlt
val GlassBorder = CardBorder
val GlassBorderStrong = CardBorderStrong
val GlassSpecularTop = Color.Transparent

val TextPrimary = InkPrimary
val TextSecondary = InkSecondary
val TextMuted = InkMuted

val OledBlack = CharcoalHero
val OledSurface = CharcoalElevated
val Slate950 = CharcoalHero
val Slate900 = CharcoalElevated
val Slate850 = Color(0xFF23262C)
val Slate800 = Color(0xFF2C3038)
val Slate700 = Color(0xFF454A54)
val Slate500 = InkMuted
val Slate400 = InkOnDarkSecondary
val Slate200 = Color(0xFFE5E2DA)
val Slate50 = Color(0xFFFFFFFF)

val Emerald500 = AmberAccent
val Emerald400 = AmberAccent
val Emerald950 = Color(0xFF2A2112)
val EmeraldGlow = Color(0x26E59A1A)

val Amber500 = AmberAccent
val Amber400 = AmberAccent
val Amber950 = Color(0xFF2A2112)
val AmberGlow = Color(0x26E59A1A)

val Rose500 = StatusError
val Rose400 = Color(0xFFE26D6D)
val Rose950 = Color(0xFF2F1717)

val Cyan400 = TierSilverOnDark
