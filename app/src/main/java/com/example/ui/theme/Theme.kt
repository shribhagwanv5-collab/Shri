package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

enum class DarkThemeStyle(
    val key: String,
    val label: String,
    val subtitle: String,
    val backgroundColor: Color,
    val surfaceColor: Color,
    val surfaceVariantColor: Color
) {
    OBSIDIAN_DARK(
        key = "LUXURY_DARK",
        label = "Luxury Obsidian Dark",
        subtitle = "Classic 24K Gold & Deep Obsidian",
        backgroundColor = DarkBackground,
        surfaceColor = DarkSurface,
        surfaceVariantColor = DarkSurfaceVariant
    ),
    EMERALD_GOLD(
        key = "EMERALD_GOLD",
        label = "Emerald Noir & 24K Gold",
        subtitle = "Monte Carlo Black, Emerald Velvet & Gold Minimalist",
        backgroundColor = EmeraldObsidianBg,
        surfaceColor = EmeraldVelvetSurface,
        surfaceVariantColor = EmeraldSurfaceVariant
    ),
    AMOLED_BLACK(
        key = "AMOLED_DARK",
        label = "AMOLED Pitch Black",
        subtitle = "True #000000 OLED Power Saver Dark",
        backgroundColor = Color(0xFF000000),
        surfaceColor = Color(0xFF0A0D14),
        surfaceVariantColor = Color(0xFF141824)
    ),
    MIDNIGHT_ROYAL(
        key = "MIDNIGHT_DARK",
        label = "Midnight Royal Dark",
        subtitle = "Deep Sapphire-Slate Casino Dark",
        backgroundColor = Color(0xFF080C18),
        surfaceColor = Color(0xFF10182B),
        surfaceVariantColor = Color(0xFF1A2540)
    );

    companion object {
        fun fromKey(key: String?): DarkThemeStyle {
            return entries.firstOrNull { it.key == key } ?: OBSIDIAN_DARK
        }
    }
}

val LocalAppThemeStyle = compositionLocalOf { DarkThemeStyle.OBSIDIAN_DARK }

private fun buildDarkColorScheme(style: DarkThemeStyle) = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = style.backgroundColor,
    primaryContainer = GoldDark,
    onPrimaryContainer = TextGold,
    secondary = if (style == DarkThemeStyle.EMERALD_GOLD) EmeraldAccent else GoldLight,
    onSecondary = style.backgroundColor,
    background = style.backgroundColor,
    onBackground = TextPrimary,
    surface = style.surfaceColor,
    onSurface = TextPrimary,
    surfaceVariant = style.surfaceVariantColor,
    onSurfaceVariant = TextSecondary,
    outline = if (style == DarkThemeStyle.EMERALD_GOLD) ChampagneGold.copy(alpha = 0.55f) else ChampagneGold.copy(alpha = 0.28f),
    error = NeonRed,
    onError = TextPrimary
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    themeStyle: DarkThemeStyle = DarkThemeStyle.OBSIDIAN_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = buildDarkColorScheme(themeStyle)
    CompositionLocalProvider(LocalAppThemeStyle provides themeStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
