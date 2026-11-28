package com.example.model

// =============================================================================
// 1. LUCKY FRUITS SLOT (लकी फ्रूट्स)
// =============================================================================
data class FruitsSlotSymbol(
    val id: Int,
    val name: String,
    val emoji: String,
    val multiplier: Double,
    val colorHex: Long
)

data class FruitsSlotResult(
    val reels: List<FruitsSlotSymbol>,
    val isWin: Boolean,
    val winAmount: Double,
    val lineDesc: String
)

// =============================================================================
// 2. GOLDEN EAGLE MULTIPLIER (ईगल गेम)
// =============================================================================
enum class EagleGameState {
    WAITING,
    FLYING,
    DIVED,
    CASHED_OUT
}

data class GoldenEagleResult(
    val crashMultiplier: Double,
    val cashedOutAt: Double?,
    val winAmount: Double,
    val didWin: Boolean
)

// =============================================================================
// 3. CHICKEN ROLL / CHICKEN ROAD (चिकन रोल)
// =============================================================================
data class ChickenLane(
    val laneIndex: Int,
    val multiplier: Double,
    val label: String,
    val isSafe: Boolean = true
)

data class ChickenLaneStep(
    val stepIndex: Int,
    val multiplier: Double,
    val isSafe: Boolean,
    val colorHex: Long
)

// =============================================================================
// 4. MINES PRO (माइंड्स गेम 5x5)
// =============================================================================
data class MinesTile(
    val index: Int,
    val isMine: Boolean,
    val isRevealed: Boolean = false
)

enum class MinesGameState {
    READY,
    PLAYING,
    CASHED_OUT,
    EXPLODED
}

// =============================================================================
// 5. SMARTSOFT BALLOON (बैलून गेम)
// =============================================================================
enum class BalloonState {
    READY,
    INFLATING,
    POPPED,
    CASHED_OUT
}

// =============================================================================
// 6. FORTUNE CATCH (फॉर्च्यून कैच)
// =============================================================================
data class FortunePrizeItem(
    val id: Int,
    val name: String,
    val emoji: String,
    val multiplier: Double,
    val colorHex: Long
)

// =============================================================================
// 7. ROLLX SPIN & WIN (रोलेक्स / रोलएक्स स्पिन)
// =============================================================================
data class RollxSector(
    val id: Int,
    val modelName: String,
    val multiplier: Double,
    val colorHex: Long,
    val rewardTag: String
)

// =============================================================================
// 8. MULTI HOT 5 (मल्टी हॉट 5 स्लॉट)
// =============================================================================
data class HotSymbol(
    val id: Int,
    val name: String,
    val emoji: String,
    val multiplier: Double,
    val colorHex: Long
)

// =============================================================================
// 9. MINE ISLAND (माइन आइलैंड)
// =============================================================================
data class IslandStep(
    val index: Int,
    val name: String,
    val multiplier: Double,
    val emoji: String
)

data class IslandHop(
    val islandIndex: Int,
    val name: String,
    val multiplier: Double,
    val isSafe: Boolean,
    val colorHex: Long
)
