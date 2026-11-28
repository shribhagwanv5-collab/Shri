package com.example.model

enum class LudoColor(val title: String, val hex: Long, val darkHex: Long) {
    RED("Red", 0xFFFF3D00, 0xFFB71C1C),
    GREEN("Green", 0xFF00E676, 0xFF1B5E20),
    YELLOW("Yellow", 0xFFFFD600, 0xFFF57F17),
    BLUE("Blue", 0xFF2979FF, 0xFF0D47A1)
}

data class LudoTable(
    val id: String,
    val name: String,
    val entryFee: Double,
    val prizePool: Double,
    val badge: String,
    val activePlayers: Int
)

data class LudoToken(
    val id: Int,
    val color: LudoColor,
    val step: Int = -1, // -1: Base, 0..50: Track, 51..55: Home Corridor, 56: Home
    val isHome: Boolean = false
) {
    val isInBase: Boolean get() = step == -1
    val isFinished: Boolean get() = isHome || step >= 56
}

data class LudoOpponentProfile(
    val id: String,
    val name: String,
    val city: String,
    val level: Int,
    val winRate: Int,
    val totalWon: Double,
    val avatarColorHex: Long
)

data class LudoChatMessage(
    val senderName: String,
    val text: String,
    val isOpponent: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
