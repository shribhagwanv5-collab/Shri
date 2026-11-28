package com.example.model

enum class FantasySport(
    val displayName: String,
    val emoji: String,
    val defaultSquadSize: Int,
    val maxCredits: Double,
    val supportsMidMatchModes: Boolean,
    val categoryLabel: String
) {
    CRICKET("Cricket", "🏏", 11, 100.0, true, "Traditional Sports"),
    FOOTBALL("Football", "⚽", 11, 100.0, true, "Traditional Sports"),
    BGMI("BGMI", "🎮", 4, 40.0, false, "eSports Pro League"),
    VALORANT("Valorant", "🎯", 5, 50.0, false, "eSports Pro League"),
    FREE_FIRE("Free Fire", "🔥", 4, 40.0, false, "eSports Pro League")
}

enum class FantasyPlayMode(
    val title: String,
    val squadSizeOverride: Int?,
    val description: String
) {
    FULL_MATCH(
        title = "Full Match",
        squadSizeOverride = null,
        description = "Pre-match complete roster across all overs or full match duration"
    ),
    SECOND_INNINGS(
        title = "2nd Innings",
        squadSizeOverride = 7,
        description = "Mid-match chase mode • Updated pitch/dew & target conditions (7 Players)"
    ),
    LIVE_FIVE_OVER(
        title = "5-Over Live",
        squadSizeOverride = 4,
        description = "Rapid live blitz for the next 5 overs / final phase • Fast 4-Player squad"
    );

    fun effectiveSquadSize(sport: FantasySport): Int = squadSizeOverride ?: sport.defaultSquadSize

    fun displayTitleFor(sport: FantasySport): String = when (sport) {
        FantasySport.FOOTBALL -> when (this) {
            FULL_MATCH -> "Full 90m"
            SECOND_INNINGS -> "2nd Half 🔄"
            LIVE_FIVE_OVER -> "Final 15m ⚡"
        }
        FantasySport.CRICKET -> when (this) {
            FULL_MATCH -> "Full Match"
            SECOND_INNINGS -> "2nd Inn 🔄"
            LIVE_FIVE_OVER -> "5-Over Live ⚡"
        }
        else -> "Tournament Roster"
    }
}

data class FantasyAthlete(
    val id: String,
    val name: String,
    val team: String,
    val role: String,
    val roleShort: String,
    val credits: Double,
    val avgPoints: Double,
    val recentForm: String,
    val formTag: String,
    val selectedByPercent: Int,
    val livePoints: Double = 0.0,
    val liveStatLine: String = "Warming up"
)

data class FantasyMatchInfo(
    val sport: FantasySport,
    val mode: FantasyPlayMode,
    val leagueName: String,
    val matchTitle: String,
    val teamA: String,
    val teamB: String,
    val scoreA: String,
    val scoreB: String,
    val phaseClock: String,
    val venueAndConditionsTitle: String,
    val pitchOrMapReport: String,
    val previousMatchData: String,
    val liveSituationBanner: String
)

data class LiveFeedEvent(
    val id: String,
    val badge: String,
    val headline: String,
    val pointsImpact: String,
    val athleteId: String,
    val pointsDelta: Double,
    val isMajor: Boolean,
    val clockLabel: String
)

data class FantasyContestItem(
    val id: String,
    val sport: FantasySport,
    val mode: FantasyPlayMode,
    val title: String,
    val badge: String,
    val entryFee: Double,
    val prizePool: Double,
    val firstPrize: Double,
    val totalSpots: Int,
    val filledSpots: Int,
    val winnersPercent: Int,
    val payoutMultiplier: Double
)

data class JoinedFantasyEntry(
    val id: String,
    val contestId: String,
    val contestTitle: String,
    val sport: FantasySport,
    val mode: FantasyPlayMode,
    val teamName: String,
    val playerIds: List<String>,
    val captainId: String,
    val viceCaptainId: String,
    val entryFee: Double,
    val livePoints: Double,
    val currentRank: Int,
    val totalSpots: Int,
    val estimatedWinnings: Double,
    val isSettled: Boolean = false
)

data class FantasyLeaderboardRow(
    val rank: Int,
    val managerName: String,
    val teamBadge: String,
    val captainName: String,
    val points: Double,
    val prizeText: String,
    val isCurrentUser: Boolean
)

data class AiLineupSuggestion(
    val sport: FantasySport,
    val mode: FantasyPlayMode,
    val strategyTag: String,
    val pitchAndFormInsight: String,
    val selectedPlayerIds: List<String>,
    val captainId: String,
    val captainReason: String,
    val viceCaptainId: String,
    val viceCaptainReason: String,
    val projectedPoints: Double
)

sealed interface AiLineupUiState {
    data object Idle : AiLineupUiState
    data object Loading : AiLineupUiState
    data class Success(val suggestion: AiLineupSuggestion) : AiLineupUiState
    data class Error(val message: String) : AiLineupUiState
}
