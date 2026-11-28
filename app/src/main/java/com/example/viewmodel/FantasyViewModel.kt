package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FantasyCatalog
import com.example.data.GameRepository
import com.example.data.LiveCricketMatch
import com.example.data.LiveFootballMatch
import com.example.data.LiveSportsApiService
import com.example.model.AiLineupSuggestion
import com.example.model.AiLineupUiState
import com.example.model.FantasyAthlete
import com.example.model.FantasyContestItem
import com.example.model.FantasyLeaderboardRow
import com.example.model.FantasyMatchInfo
import com.example.model.FantasyPlayMode
import com.example.model.FantasySport
import com.example.model.JoinedFantasyEntry
import com.example.model.LiveFeedEvent
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.random.Random

private const val TAG = "FantasyViewModel"

class FantasyViewModel : ViewModel() {

    private val lineupSchema = Schema.obj(
        properties = mapOf(
            "strategyTag" to Schema.string(description = "Short 2-4 word strategy tag like 'Dew Chase Aggressor' or 'Erangel Frag Heavy'"),
            "pitchAndFormInsight" to Schema.string(description = "2-3 sentence tactical reasoning combining pitch/map report, previous match data, and players' current form"),
            "selectedPlayerIds" to Schema.array(
                items = Schema.string(),
                description = "List of exact athlete IDs from the provided roster matching the required squad size"
            ),
            "captainId" to Schema.string(description = "Exact athlete ID from selectedPlayerIds for Captain (2x points)"),
            "captainReason" to Schema.string(description = "1 concise sentence explaining why this Captain maximizes 2x points"),
            "viceCaptainId" to Schema.string(description = "Exact athlete ID from selectedPlayerIds for Vice-Captain (1.5x points), distinct from captainId"),
            "viceCaptainReason" to Schema.string(description = "1 concise sentence explaining why this Vice-Captain complements the Captain"),
            "projectedPoints" to Schema.double(description = "Estimated total fantasy points for the recommended lineup")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lineupSchema
            }
        )
    }

    private val _selectedSport = MutableStateFlow(FantasySport.CRICKET)
    val selectedSport: StateFlow<FantasySport> = _selectedSport.asStateFlow()

    private val _selectedMode = MutableStateFlow(FantasyPlayMode.FULL_MATCH)
    val selectedMode: StateFlow<FantasyPlayMode> = _selectedMode.asStateFlow()

    private val _matchInfo = MutableStateFlow(
        FantasyCatalog.matchInfoFor(FantasySport.CRICKET, FantasyPlayMode.FULL_MATCH)
    )
    val matchInfo: StateFlow<FantasyMatchInfo> = _matchInfo.asStateFlow()

    private val _roster = MutableStateFlow(FantasyCatalog.rosterFor(FantasySport.CRICKET))
    val roster: StateFlow<List<FantasyAthlete>> = _roster.asStateFlow()

    private val _contests = MutableStateFlow(
        FantasyCatalog.contestsFor(FantasySport.CRICKET, FantasyPlayMode.FULL_MATCH)
    )
    val contests: StateFlow<List<FantasyContestItem>> = _contests.asStateFlow()

    private val _liveFeed = MutableStateFlow(
        FantasyCatalog.initialFeedFor(FantasySport.CRICKET, FantasyPlayMode.FULL_MATCH)
    )
    val liveFeed: StateFlow<List<LiveFeedEvent>> = _liveFeed.asStateFlow()

    private val _isLiveFeedRunning = MutableStateFlow(true)
    val isLiveFeedRunning: StateFlow<Boolean> = _isLiveFeedRunning.asStateFlow()

    private val _joinedEntries = MutableStateFlow<List<JoinedFantasyEntry>>(emptyList())
    val joinedEntries: StateFlow<List<JoinedFantasyEntry>> = _joinedEntries.asStateFlow()

    private val _leaderboard = MutableStateFlow(
        FantasyCatalog.rivalLeaderboardFor(FantasySport.CRICKET, null)
    )
    val leaderboard: StateFlow<List<FantasyLeaderboardRow>> = _leaderboard.asStateFlow()

    private val _aiState = MutableStateFlow<AiLineupUiState>(AiLineupUiState.Idle)
    val aiState: StateFlow<AiLineupUiState> = _aiState.asStateFlow()

    private val _liveCricketMatches = MutableStateFlow<List<LiveCricketMatch>>(emptyList())
    val liveCricketMatches: StateFlow<List<LiveCricketMatch>> = _liveCricketMatches.asStateFlow()

    private val _selectedCricketMatchId = MutableStateFlow<String?>(null)
    val selectedCricketMatchId: StateFlow<String?> = _selectedCricketMatchId.asStateFlow()

    private val _liveFootballMatches = MutableStateFlow<List<LiveFootballMatch>>(emptyList())

    private val _isRefreshingApi = MutableStateFlow(false)
    val isRefreshingApi: StateFlow<Boolean> = _isRefreshingApi.asStateFlow()

    private val _apiStatusLabel = MutableStateFlow("Connecting ESPN Live API...")
    val apiStatusLabel: StateFlow<String> = _apiStatusLabel.asStateFlow()

    private var liveLoopJob: Job? = null
    private var apiPollJob: Job? = null
    private var liveTickStep = 0
    private var liveRunsOrGoalsA = 142
    private var liveWicketsOrB = 3

    init {
        startLiveTicker()
        startLiveSportsApiPoller()
    }

    fun selectSport(sport: FantasySport) {
        if (_selectedSport.value == sport) return
        _selectedSport.value = sport
        val nextMode = if (sport.supportsMidMatchModes) _selectedMode.value else FantasyPlayMode.FULL_MATCH
        _selectedMode.value = nextMode
        _aiState.value = AiLineupUiState.Idle
        reloadSportContext(sport, nextMode)
    }

    fun selectPlayMode(mode: FantasyPlayMode) {
        val sport = _selectedSport.value
        val effectiveMode = if (sport.supportsMidMatchModes) mode else FantasyPlayMode.FULL_MATCH
        if (_selectedMode.value == effectiveMode) return
        _selectedMode.value = effectiveMode
        _aiState.value = AiLineupUiState.Idle
        reloadSportContext(sport, effectiveMode)
    }

    private fun reloadSportContext(sport: FantasySport, mode: FantasyPlayMode) {
        liveRunsOrGoalsA = when (sport) {
            FantasySport.CRICKET -> if (mode == FantasyPlayMode.SECOND_INNINGS) 48 else 142
            FantasySport.FOOTBALL -> if (mode == FantasyPlayMode.LIVE_FIVE_OVER) 2 else 1
            else -> 10
        }
        liveWicketsOrB = when (sport) {
            FantasySport.CRICKET -> if (mode == FantasyPlayMode.SECOND_INNINGS) 1 else 3
            FantasySport.FOOTBALL -> if (mode == FantasyPlayMode.LIVE_FIVE_OVER) 2 else 1
            else -> 9
        }
        _matchInfo.value = FantasyCatalog.matchInfoFor(sport, mode)
        _roster.value = FantasyCatalog.rosterFor(sport)
        _contests.value = FantasyCatalog.contestsFor(sport, mode)
        _liveFeed.value = FantasyCatalog.initialFeedFor(sport, mode)
        applyRealApiOverlayIfAvailable()
        refreshLeaderboard()
    }

    fun selectLiveCricketMatch(matchId: String) {
        _selectedCricketMatchId.value = matchId
        if (_selectedSport.value == FantasySport.CRICKET) {
            applyRealApiOverlayIfAvailable()
        }
    }

    fun refreshRealTimeScores() {
        viewModelScope.launch {
            fetchAndApplyLiveApiOnce()
        }
    }

    private fun startLiveSportsApiPoller() {
        apiPollJob?.cancel()
        apiPollJob = viewModelScope.launch {
            while (true) {
                fetchAndApplyLiveApiOnce()
                delay(15_000L)
            }
        }
    }

    private suspend fun fetchAndApplyLiveApiOnce() {
        _isRefreshingApi.value = true
        val prevSelected = _liveCricketMatches.value.firstOrNull { it.id == _selectedCricketMatchId.value }
        val cricResult = LiveSportsApiService.fetchLiveCricketMatches()
        cricResult.onSuccess { list ->
            _liveCricketMatches.value = list.take(10)
            if (_selectedCricketMatchId.value == null && list.isNotEmpty()) {
                _selectedCricketMatchId.value = list.first().id
            }
            val nowSelected = list.firstOrNull { it.id == _selectedCricketMatchId.value } ?: list.firstOrNull()
            if (prevSelected != null && nowSelected != null &&
                (prevSelected.scoreA != nowSelected.scoreA || prevSelected.scoreB != nowSelected.scoreB)
            ) {
                val rosterTop = _roster.value.firstOrNull()
                if (rosterTop != null && _selectedSport.value == FantasySport.CRICKET) {
                    val apiEvent = LiveFeedEvent(
                        id = "api_${System.currentTimeMillis()}",
                        badge = "API",
                        headline = "LIVE API: ${nowSelected.teamA} ${nowSelected.scoreA} vs ${nowSelected.teamB} ${nowSelected.scoreB}",
                        pointsImpact = "${nowSelected.statusDetail.take(28)} • Synced",
                        athleteId = rosterTop.id,
                        pointsDelta = 4.0,
                        isMajor = true,
                        clockLabel = nowSelected.statusLabel
                    )
                    _liveFeed.value = (listOf(apiEvent) + _liveFeed.value).take(12)
                }
            }
            val timeStr = java.text.SimpleDateFormat("hh:mm:ss a", java.util.Locale.US).format(java.util.Date())
            _apiStatusLabel.value = "ESPN Live API • Synced $timeStr"
        }.onFailure {
            _apiStatusLabel.value = "Live API retry pending (using match feed)"
        }

        LiveSportsApiService.fetchLiveFootballMatches().onSuccess { fbList ->
            _liveFootballMatches.value = fbList.take(8)
        }

        applyRealApiOverlayIfAvailable()
        _isRefreshingApi.value = false
    }

    private fun applyRealApiOverlayIfAvailable() {
        val sport = _selectedSport.value
        val mode = _selectedMode.value
        if (sport == FantasySport.CRICKET) {
            val matches = _liveCricketMatches.value
            val chosen = matches.firstOrNull { it.id == _selectedCricketMatchId.value } ?: matches.firstOrNull()
            if (chosen != null) {
                val current = _matchInfo.value
                _matchInfo.value = current.copy(
                    leagueName = "${chosen.leagueName} • ESPN LIVE",
                    matchTitle = chosen.matchTitle,
                    teamA = chosen.teamA,
                    teamB = chosen.teamB,
                    scoreA = chosen.scoreA,
                    scoreB = chosen.scoreB,
                    phaseClock = "${chosen.statusLabel} • ${mode.displayTitleFor(sport)}",
                    venueAndConditionsTitle = if (chosen.venue.isNotBlank()) chosen.venue else current.venueAndConditionsTitle,
                    liveSituationBanner = chosen.statusDetail.ifBlank { current.liveSituationBanner }
                )
            }
        } else if (sport == FantasySport.FOOTBALL) {
            val fb = _liveFootballMatches.value.firstOrNull()
            if (fb != null) {
                val current = _matchInfo.value
                _matchInfo.value = current.copy(
                    leagueName = "${fb.leagueName} • ESPN LIVE",
                    matchTitle = fb.matchTitle,
                    teamA = fb.teamA,
                    teamB = fb.teamB,
                    scoreA = fb.scoreA,
                    scoreB = fb.scoreB,
                    phaseClock = "${fb.clock} • ${mode.displayTitleFor(sport)}"
                )
            }
        }
    }

    fun toggleLiveTicker() {
        _isLiveFeedRunning.value = !_isLiveFeedRunning.value
        if (_isLiveFeedRunning.value) {
            startLiveTicker()
        } else {
            liveLoopJob?.cancel()
        }
    }

    fun triggerManualLiveStep() {
        processSingleLiveTick()
    }

    private fun startLiveTicker() {
        liveLoopJob?.cancel()
        liveLoopJob = viewModelScope.launch {
            while (_isLiveFeedRunning.value) {
                delay(2800L)
                processSingleLiveTick()
            }
        }
    }

    private fun processSingleLiveTick() {
        liveTickStep++
        val sport = _selectedSport.value
        val currentRoster = _roster.value
        if (currentRoster.isEmpty()) return

        val event = FantasyCatalog.generateNextLiveEvent(sport, currentRoster, liveTickStep)
        _liveFeed.value = (listOf(event) + _liveFeed.value).take(12)

        // Update athlete live points immediately
        val updatedRoster = currentRoster.map { athlete ->
            if (athlete.id == event.athleteId) {
                val newPts = ((athlete.livePoints + event.pointsDelta) * 10.0).roundToInt() / 10.0
                athlete.copy(
                    livePoints = newPts,
                    liveStatLine = "${event.badge} • +${event.pointsDelta.toInt()} pts (${event.clockLabel})"
                )
            } else athlete
        }
        _roster.value = updatedRoster

        // Update match scoreboard live state
        updateLiveMatchScore(sport, event)

        // Recalculate any active joined entries with Captain (2x) and Vice-Captain (1.5x)
        val pointMap = updatedRoster.associate { it.id to it.livePoints }
        _joinedEntries.value = _joinedEntries.value.map { entry ->
            if (entry.sport == sport) {
                val totalPts = calculateSquadScore(
                    playerIds = entry.playerIds,
                    captainId = entry.captainId,
                    viceCaptainId = entry.viceCaptainId,
                    pointMap = pointMap
                )
                val projectedRank = when {
                    totalPts >= 490.0 -> 1
                    totalPts >= 460.0 -> 2
                    totalPts >= 435.0 -> 3
                    totalPts >= 405.0 -> 4
                    else -> ((500.0 - totalPts).coerceAtLeast(5.0) * 1.2).toInt()
                }
                entry.copy(livePoints = totalPts, currentRank = projectedRank)
            } else entry
        }

        refreshLeaderboard()
    }

    private fun updateLiveMatchScore(sport: FantasySport, event: LiveFeedEvent) {
        val current = _matchInfo.value
        val hasRealCricketMatch = sport == FantasySport.CRICKET && _liveCricketMatches.value.isNotEmpty()
        val hasRealFootballMatch = sport == FantasySport.FOOTBALL && _liveFootballMatches.value.isNotEmpty()
        val updated = when (sport) {
            FantasySport.CRICKET -> {
                if (hasRealCricketMatch) {
                    // Keep authoritative real-time ESPN cricket score while advancing live delivery clock
                    current
                } else {
                    val runDelta = when (event.badge) {
                        "6" -> 6
                        "4" -> 4
                        "2" -> 2
                        "1" -> 1
                        else -> 0
                    }
                    val wicketDelta = if (event.badge == "W") 1 else 0
                    liveRunsOrGoalsA += runDelta
                    liveWicketsOrB = (liveWicketsOrB + wicketDelta).coerceAtMost(9)
                    if (current.mode == FantasyPlayMode.SECOND_INNINGS) {
                        current.copy(
                            scoreB = "$liveRunsOrGoalsA/$liveWicketsOrB (${event.clockLabel})",
                            phaseClock = "2nd Inn Chase • ${event.clockLabel}"
                        )
                    } else {
                        current.copy(
                            scoreA = "$liveRunsOrGoalsA/$liveWicketsOrB (${event.clockLabel})",
                            phaseClock = "${current.mode.displayTitleFor(sport)} • ${event.clockLabel}"
                        )
                    }
                }
            }
            FantasySport.FOOTBALL -> {
                if (hasRealFootballMatch) {
                    current
                } else {
                    if (event.badge.contains("GOAL")) {
                        if (Random.nextBoolean()) liveRunsOrGoalsA++ else liveWicketsOrB++
                    }
                    current.copy(
                        scoreA = "$liveRunsOrGoalsA",
                        scoreB = "$liveWicketsOrB",
                        phaseClock = "Live • ${event.clockLabel}"
                    )
                }
            }
            FantasySport.BGMI -> current.copy(
                scoreA = "${event.clockLabel} • ${(18 - (liveTickStep % 10)).coerceAtLeast(4)} Alive",
                phaseClock = "Erangel • ${event.clockLabel}"
            )
            FantasySport.VALORANT -> {
                if (event.badge.contains("ACE") || event.badge.contains("DEFUSE")) {
                    liveRunsOrGoalsA = (liveRunsOrGoalsA + 1).coerceAtMost(13)
                }
                current.copy(
                    scoreA = "$liveRunsOrGoalsA",
                    scoreB = "$liveWicketsOrB",
                    phaseClock = "${event.clockLabel} • Live"
                )
            }
            FantasySport.FREE_FIRE -> current.copy(
                scoreA = "${event.clockLabel} • ${(16 - (liveTickStep % 8)).coerceAtLeast(3)} Alive",
                phaseClock = "Bermuda • ${event.clockLabel}"
            )
        }
        _matchInfo.value = updated
    }

    private fun refreshLeaderboard() {
        val sport = _selectedSport.value
        val activeUserEntry = _joinedEntries.value.firstOrNull { it.sport == sport }
        _leaderboard.value = FantasyCatalog.rivalLeaderboardFor(sport, activeUserEntry?.livePoints)
    }

    private fun calculateSquadScore(
        playerIds: List<String>,
        captainId: String,
        viceCaptainId: String,
        pointMap: Map<String, Double>
    ): Double {
        var total = 0.0
        for (id in playerIds) {
            val base = pointMap[id] ?: 0.0
            val mult = when (id) {
                captainId -> 2.0
                viceCaptainId -> 1.5
                else -> 1.0
            }
            total += base * mult
        }
        return (total * 10.0).roundToInt() / 10.0
    }

    fun generateAiLineup() {
        val sport = _selectedSport.value
        val mode = _selectedMode.value
        val match = _matchInfo.value
        val activeRoster = _roster.value
        val requiredSize = mode.effectiveSquadSize(sport)

        viewModelScope.launch {
            _aiState.value = AiLineupUiState.Loading
            try {
                val rosterText = activeRoster.joinToString("\n") { a ->
                    "- id=${a.id} | name=${a.name} | team=${a.team} | role=${a.roleShort} | credits=${a.credits} | avgPts=${a.avgPoints} | form=${a.recentForm} (${a.formTag}) | livePts=${a.livePoints}"
                }

                val prompt = """
                    You are an elite Fantasy Sports & eSports Lineup Strategist for ${sport.displayName} (${mode.displayTitleFor(sport)}).
                    Match: ${match.matchTitle} (${match.leagueName})
                    Live State: ${match.teamA} ${match.scoreA} vs ${match.teamB} ${match.scoreB} (${match.phaseClock})
                    Pitch / Map Conditions: ${match.pitchOrMapReport}
                    Previous Match & H2H Data: ${match.previousMatchData}
                    
                    Task:
                    1. Select EXACTLY $requiredSize distinct athlete IDs from the roster below, optimizing for pitch/map conditions, recent form, and balanced roles within ${sport.maxCredits} max credits (or proportionally for ${mode.title}).
                    2. Pick the best Captain (2x multiplier) and a different Vice-Captain (1.5x multiplier).
                    3. Explain briefly in Hindi-friendly clear English why this lineup + C/VC suits the pitch/map and recent form.
                    
                    Roster:
                    $rosterText
                """.trimIndent()

                val response = withTimeout(60_000L) {
                    model.generateContent(prompt)
                }

                val jsonString = response.text ?: throw IllegalStateException("AI model returned an empty response.")
                val json = JSONObject(jsonString)

                val validIdSet = activeRoster.map { it.id }.toSet()
                val rawArray = json.optJSONArray("selectedPlayerIds")
                val parsedIds = mutableListOf<String>()
                if (rawArray != null) {
                    for (i in 0 until rawArray.length()) {
                        val candidate = rawArray.optString(i).trim()
                        if (candidate in validIdSet && candidate !in parsedIds) {
                            parsedIds.add(candidate)
                        }
                    }
                }

                if (parsedIds.size < requiredSize) {
                    for (athlete in activeRoster.sortedByDescending { it.avgPoints }) {
                        if (parsedIds.size >= requiredSize) break
                        if (athlete.id !in parsedIds) parsedIds.add(athlete.id)
                    }
                }
                val finalIds = parsedIds.take(requiredSize)
                if (finalIds.size < 2) {
                    throw IllegalStateException("AI response did not contain valid player selections.")
                }

                val rawCap = json.optString("captainId").trim()
                val captainId = if (rawCap in finalIds) rawCap else finalIds.first()

                val rawVc = json.optString("viceCaptainId").trim()
                val viceCaptainId = if (rawVc in finalIds && rawVc != captainId) {
                    rawVc
                } else {
                    finalIds.first { it != captainId }
                }

                val suggestion = AiLineupSuggestion(
                    sport = sport,
                    mode = mode,
                    strategyTag = json.optString("strategyTag", "AI Optimal Lineup").ifBlank { "AI Optimal Lineup" },
                    pitchAndFormInsight = json.optString(
                        "pitchAndFormInsight",
                        "Balanced squad tailored to current conditions and peak player form."
                    ),
                    selectedPlayerIds = finalIds,
                    captainId = captainId,
                    captainReason = json.optString("captainReason", "Highest recent form & ceiling for 2x multiplier."),
                    viceCaptainId = viceCaptainId,
                    viceCaptainReason = json.optString("viceCaptainReason", "Consistent floor points for 1.5x safety."),
                    projectedPoints = json.optDouble("projectedPoints", 465.0)
                )

                _aiState.value = AiLineupUiState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Lineup Predictor timed out", e)
                _aiState.value = AiLineupUiState.Error(
                    "AI Predictor timed out after 60s. Check connection and tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Lineup Predictor failed", e)
                _aiState.value = AiLineupUiState.Error(
                    e.localizedMessage ?: "AI Lineup prediction failed. Please retry."
                )
            }
        }
    }

    fun joinContest(
        repository: GameRepository,
        contest: FantasyContestItem,
        playerIds: List<String>,
        captainId: String,
        viceCaptainId: String
    ): Boolean {
        val paid = repository.joinMultiSportFantasyContest(
            contestTitle = contest.title,
            sportLabel = contest.sport.displayName,
            modeLabel = contest.mode.displayTitleFor(contest.sport),
            entryFee = contest.entryFee
        )
        if (!paid) return false

        val pointMap = _roster.value.associate { it.id to it.livePoints }
        val currentScore = calculateSquadScore(playerIds, captainId, viceCaptainId, pointMap)
        val entryNumber = _joinedEntries.value.count { it.sport == contest.sport } + 1
        val estimatedWin = (contest.entryFee * contest.payoutMultiplier).roundToInt().toDouble()

        val entry = JoinedFantasyEntry(
            id = "ENT_${System.currentTimeMillis()}",
            contestId = contest.id,
            contestTitle = contest.title,
            sport = contest.sport,
            mode = contest.mode,
            teamName = "My ${contest.sport.displayName} T$entryNumber (${contest.mode.displayTitleFor(contest.sport)})",
            playerIds = playerIds,
            captainId = captainId,
            viceCaptainId = viceCaptainId,
            entryFee = contest.entryFee,
            livePoints = currentScore,
            currentRank = if (currentScore >= 460.0) 2 else 4,
            totalSpots = contest.totalSpots,
            estimatedWinnings = estimatedWin,
            isSettled = false
        )
        _joinedEntries.value = listOf(entry) + _joinedEntries.value
        _contests.value = _contests.value.map {
            if (it.id == contest.id) it.copy(filledSpots = (it.filledSpots + 1).coerceAtMost(it.totalSpots))
            else it
        }
        refreshLeaderboard()
        return true
    }

    fun settleLiveEntryPayout(repository: GameRepository, entryId: String): Double? {
        val entry = _joinedEntries.value.find { it.id == entryId } ?: return null
        if (entry.isSettled) return null
        val multiplier = when {
            entry.currentRank == 1 -> 2.8
            entry.currentRank <= 3 -> 2.0
            entry.currentRank <= 6 -> 1.4
            else -> 0.8
        }
        val payout = (entry.entryFee * multiplier * 100.0).roundToInt() / 100.0
        repository.settleFantasyContestPrize(
            contestTitle = entry.contestTitle,
            sportLabel = entry.sport.displayName,
            payoutAmount = payout
        )
        _joinedEntries.value = _joinedEntries.value.map {
            if (it.id == entryId) it.copy(isSettled = true, estimatedWinnings = payout) else it
        }
        return payout
    }

    override fun onCleared() {
        liveLoopJob?.cancel()
        apiPollJob?.cancel()
        super.onCleared()
    }
}
