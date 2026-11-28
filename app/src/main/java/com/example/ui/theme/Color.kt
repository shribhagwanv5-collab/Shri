package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val DarkBackground = Color(0xFF06080E)
val DarkSurface = Color(0xFF0D121D)
val DarkCardSurface = Color(0xFF141B2B)
val DarkSurfaceVariant = Color(0xFF1B2438)
val DarkBorder = Color(0xFF28334C)

val EmeraldObsidianBg = Color(0xFF040807)
val EmeraldVelvetSurface = Color(0xFF091612)
val EmeraldCardSurface = Color(0xFF0E241C)
val EmeraldSurfaceVariant = Color(0xFF143327)
val EmeraldAccent = Color(0xFF10B981)
val ChampagneGold = Color(0xFFD4AF37)
val GoldCream = Color(0xFFFFF4D2)
val GoldBronze = Color(0xFF8C6414)

val GoldPrimary = Color(0xFFF2BE38)
val GoldLight = Color(0xFFFFE082)
val GoldDark = Color(0xFFB8860B)
val GoldAccent = Color(0xFFE5B84B)

val TextGold = Color(0xFFFFECC0)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

val NeonGreen = Color(0xFF00E676)
val NeonGreenDark = Color(0xFF00A34A)
val NeonRed = Color(0xFFFF3366)
val NeonRedDark = Color(0xFFD61848)
val RoyalViolet = Color(0xFF9C27B0)
val RoyalBlue = Color(0xFF2979FF)
val WarningOrange = Color(0xFFFF9100)

/**
 * Pre-allocated reusable Brushes so LazyColumn / LazyRow items avoid per-recomposition allocations.
 */
object LuxuryBrushes {
    val goldBezelHorizontal = Brush.horizontalGradient(
        listOf(
            GoldCream,
            GoldPrimary,
            GoldBronze,
            GoldLight,
            GoldCream
        )
    )

    val goldButtonGradient = Brush.horizontalGradient(
        listOf(
            Color(0xFFFFE596),
            GoldPrimary,
            ChampagneGold
        )
    )

    val goldCardBorderSubtle = Brush.horizontalGradient(
        listOf(
            ChampagneGold.copy(alpha = 0.55f),
            DarkBorder,
            ChampagneGold.copy(alpha = 0.25f)
        )
    )

    val goldCardBorderFavorite = Brush.horizontalGradient(
        listOf(
            GoldCream,
            GoldPrimary,
            ChampagneGold.copy(alpha = 0.7f)
        )
    )

    val velvetWalletGradient = Brush.verticalGradient(
        listOf(
            Color(0xFF151C2E),
            Color(0xFF0B101B)
        )
    )

    val obsidianSpotlightGradient = Brush.verticalGradient(
        listOf(
            Color(0xFF131A2C),
            Color(0xFF080C15)
        )
    )

    val liveScoreCardGradient = Brush.verticalGradient(
        listOf(
            Color(0xFF0F1A29),
            DarkSurface
        )
    )

    val bottomBarTopHairline = Brush.horizontalGradient(
        listOf(
            Color.Transparent,
            ChampagneGold.copy(alpha = 0.65f),
            GoldCream.copy(alpha = 0.85f),
            ChampagneGold.copy(alpha = 0.65f),
            Color.Transparent
        )
    )

    val goldBezelSweep = Brush.sweepGradient(
        listOf(
            GoldCream,
            ChampagneGold,
            GoldBronze,
            GoldLight,
            GoldPrimary,
            GoldBronze,
            GoldCream
        )
    )

    val obsidianPopupCard = Brush.verticalGradient(
        listOf(
            Color(0xFF141C2E),
            Color(0xFF0A0F1A),
            Color(0xFF060911)
        )
    )

    val emeraldFeltGradient = Brush.radialGradient(
        listOf(
            Color(0xFF125A38),
            Color(0xFF073420),
            Color(0xFF03180E)
        )
    )

    val rubyVelvetGradient = Brush.verticalGradient(
        listOf(
            Color(0xFF280812),
            Color(0xFF17050B),
            Color(0xFF0D0307)
        )
    )
}
