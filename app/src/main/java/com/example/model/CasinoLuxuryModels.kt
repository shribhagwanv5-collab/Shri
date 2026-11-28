package com.example.model

enum class CameraAngleOption(val label: String, val badge: String) {
    WIDE_4K("4K Wide Studio", "4K 60FPS"),
    MACRO_TABLE("Wheel / Card Macro", "MACRO ZOOM"),
    DEALER_POV("Dealer HUD View", "PRIVATE POV")
}

data class SalonPriveRoom(
    val roomCode: String = "",
    val hostName: String = "",
    val hostMobile: String = "",
    val tableId: String = "tbl_roulette_1",
    val tableName: String = "Salon Privé Roulette",
    val isSoloPrivate: Boolean = false,
    val minBet: Double = 100.0,
    val seatedPlayers: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

enum class CasinoAvatarStyle(
    val id: String,
    val emoji: String,
    val title: String,
    val auraHex: Long
) {
    ROYAL_KING("king", "👑", "Royal Sovereign", 0xFFFFD700),
    HIGH_ROLLER("roller", "🕶️", "High Roller VIP", 0xFF10B981),
    EMERALD_QUEEN("queen", "💎", "Emerald Queen", 0xFF00E676),
    MONTE_CARLO("ace", "🎩", "Monte Carlo Ace", 0xFFFFB800)
}

data class VirtualTableNode(
    val tableId: String,
    val title: String,
    val subtitle: String,
    val floorX: Float, // -1.0f..1.0f
    val floorZ: Float, // 0.15f..0.92f depth
    val accentHex: Long
)
