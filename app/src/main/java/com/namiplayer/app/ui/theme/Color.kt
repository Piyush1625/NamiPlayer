package com.namiplayer.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Pure Neutral Obsidian & OLED Black Palette — ZERO muddy blue tint!
val PureBlack = Color(0xFF000000)
val ObsidianBg = Color(0xFF0A0A0B)
val ObsidianSurface = Color(0xFF111113)
val ObsidianCard = Color(0xFF161619)
val ObsidianPill = Color(0xFF1D1D21)
val ObsidianBorder = Color(0xFF242428)

// Neutral OLED Surface Variants
val OledSurface = Color(0xFF0F0F11)
val OledCard = Color(0xFF151518)
val OledElevated = Color(0xFF1D1D21)
val OledBorder = Color(0xFF222226)

// Crisp Neutral Typography Colors
val TextPrimary = Color(0xFFF4F4F6)
val TextSecondary = Color(0xFF8E8E98)
val TextMuted = Color(0xFF5E5E68)

// Signature Accents (Used strictly & cleanly — never tinting backgrounds)
val NamiAccentDefault = Color(0xFF3B82F6)
val NamiAccentSoft = Color(0xFF60A5FA)

// Semantic Accents for Quick Pills & Badges
val NamiCyan = Color(0xFF3B82F6)       // Clean Azure default accent
val NamiAqua = Color(0xFF60A5FA)       // Soft Azure highlight
val NamiDeepBlue = Color(0xFF2563EB)
val NamiCoral = Color(0xFFEF4444)      // New badge & delete alert
val NamiAmber = Color(0xFFF59E0B)      // Brightness / A-B markers
val NamiGreen = Color(0xFF10B981)      // Live status / Recently Added icon
val NamiTealPill = Color(0xFF2DD4BF)   // Recently Added icon accent
val NamiRedPill = Color(0xFFFB7185)    // Playlists icon accent

val NamiWaveGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF2563EB), Color(0xFF3B82F6), Color(0xFF60A5FA))
)

// Clean Neutral Player HUD Surfaces
val GlassHudBg = Color(0xCC0D0D0F)
val GlassPillBg = Color(0xD9141417)
val GlassStroke = Color(0x22FFFFFF)
