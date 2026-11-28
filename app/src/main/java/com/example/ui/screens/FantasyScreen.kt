package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.AppScreen
import com.example.data.GameRepository
import com.example.model.AiLineupUiState
import com.example.model.FantasyAthlete
import com.example.model.FantasyContestItem
import com.example.ui.components.InGameBetHistorySection
import com.example.ui.theme.*
import com.example.viewmodel.FantasyViewModel
import kotlin.math.roundToInt

@Composable
fun FantasyScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onNavigateToWallet: () -> Unit,
    modifier: Modifier = Modifier,
    fantasyViewModel: FantasyViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentUser by repository.currentUser.collectAsState()

    val selectedSport by fantasyViewModel.selectedSport.collectAsStateWithLifecycle()
    val selectedMode by fantasyViewModel.selectedMode.collectAsStateWithLifecycle()
    val matchInfo by fantasyViewModel.matchInfo.collectAsStateWithLifecycle()
    val roster by fantasyViewModel.roster.collectAsStateWithLifecycle()
    val contests by fantasyViewModel.contests.collectAsStateWithLifecycle()
    val liveFeed by fantasyViewModel.liveFeed.collectAsStateWithLifecycle()
    val isLiveRunning by fantasyViewModel.isLiveFeedRunning.collectAsStateWithLifecycle()
    val joinedEntries by fantasyViewModel.joinedEntries.collectAsStateWithLifecycle()
    val leaderboard by fantasyViewModel.leaderboard.collectAsStateWithLifecycle()
    val aiState by fantasyViewModel.aiState.collectAsStateWithLifecycle()
    val liveCricketMatches by fantasyViewModel.liveCricketMatches.collectAsStateWithLifecycle()
    val selectedCricketMatchId by fantasyViewModel.selectedCricketMatchId.collectAsStateWithLifecycle()
    val isRefreshingApi by fantasyViewModel.isRefreshingApi.collectAsStateWithLifecycle()
    val apiStatusLabel by fantasyViewModel.apiStatusLabel.collectAsStateWithLifecycle()

    var activeSectionTab by remember { mutableIntStateOf(0) } // 0=Contests, 1=Live Leaderboard, 2=History
    var selectedContestForTeam by remember { mutableStateOf<FantasyContestItem?>(null) }
    var selectedPlayerIds by remember { mutableStateOf(setOf<String>()) }
    var captainId by remember { mutableStateOf<String?>(null) }
    var viceCaptainId by remember { mutableStateOf<String?>(null) }
    var joinMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = selectedContestForTeam != null) {
        selectedContestForTeam = null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Header Bar
        Surface(color = DarkSurface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (selectedContestForTeam != null) {
                                selectedContestForTeam = null
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("fantasy_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "FANTASY PRO & ESPORTS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = GoldLight,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = "AI Predictor • Live Points • 2nd Inn & eSports",
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onNavigateToWallet() }
                        .testTag("fantasy_wallet_btn")
                ) {
                    Text(
                        text = "₹${String.format("%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                        color = TextGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (selectedContestForTeam == null) {
            // Sport Switcher + Mode Switcher
            SportSelectorBar(
                selectedSport = selectedSport,
                onSelectSport = { fantasyViewModel.selectSport(it) }
            )
            PlayModeSelectorBar(
                sport = selectedSport,
                selectedMode = selectedMode,
                onSelectMode = { fantasyViewModel.selectPlayMode(it) }
            )

            // Main Hub Scrollable Content
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LiveScoreAndFeedCard(
                        matchInfo = matchInfo,
                        liveFeed = liveFeed,
                        isLiveRunning = isLiveRunning,
                        onToggleLive = { fantasyViewModel.toggleLiveTicker() },
                        onManualNextEvent = { fantasyViewModel.triggerManualLiveStep() },
                        liveCricketMatches = liveCricketMatches,
                        selectedCricketMatchId = selectedCricketMatchId,
                        apiStatusLabel = apiStatusLabel,
                        isRefreshingApi = isRefreshingApi,
                        onSelectLiveCricketMatch = { fantasyViewModel.selectLiveCricketMatch(it) },
                        onRefreshApi = { fantasyViewModel.refreshRealTimeScores() }
                    )
                }

                item {
                    AiPredictorCard(
                        aiState = aiState,
                        roster = roster,
                        sport = selectedSport,
                        mode = selectedMode,
                        onGenerate = { fantasyViewModel.generateAiLineup() },
                        onApplySuggestion = { suggestion ->
                            val defaultContest = contests.firstOrNull()
                            if (defaultContest != null) {
                                selectedPlayerIds = suggestion.selectedPlayerIds.toSet()
                                captainId = suggestion.captainId
                                viceCaptainId = suggestion.viceCaptainId
                                selectedContestForTeam = defaultContest
                                joinMessage = "✨ AI Recommended Squad Applied! Review C/VC or Join Contest."
                            }
                        }
                    )
                }

                item {
                    PitchAndH2HReportCard(matchInfo = matchInfo)
                }

                // Section Tabs: Contests / Live Leaderboard / Bet History
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tabs = listOf(
                            "Contests (${contests.size})",
                            "Live Rank 🔴",
                            "History"
                        )
                        tabs.forEachIndexed { idx, label ->
                            val selected = activeSectionTab == idx
                            Surface(
                                color = if (selected) RoyalBlue else DarkSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) RoyalBlue else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { activeSectionTab = idx }
                                    .testTag("fantasy_section_tab_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)) {
                                    Text(
                                        text = label,
                                        color = if (selected) TextPrimary else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                when (activeSectionTab) {
                    0 -> {
                        items(contests, key = { it.id }) { contest ->
                            MultiSportContestCard(
                                contest = contest,
                                onJoin = {
                                    val requiredSize = selectedMode.effectiveSquadSize(selectedSport)
                                    val aiSuccess = (aiState as? AiLineupUiState.Success)?.suggestion
                                    if (aiSuccess != null && aiSuccess.sport == selectedSport && aiSuccess.mode == selectedMode) {
                                        selectedPlayerIds = aiSuccess.selectedPlayerIds.take(requiredSize).toSet()
                                        captainId = aiSuccess.captainId
                                        viceCaptainId = aiSuccess.viceCaptainId
                                    } else {
                                        val topDefaults = roster.sortedByDescending { it.avgPoints }.take(requiredSize)
                                        selectedPlayerIds = topDefaults.map { it.id }.toSet()
                                        captainId = topDefaults.firstOrNull()?.id
                                        viceCaptainId = topDefaults.getOrNull(1)?.id
                                    }
                                    joinMessage = null
                                    selectedContestForTeam = contest
                                }
                            )
                        }
                    }

                    1 -> {
                        item {
                            FantasyLeaderboardSection(
                                leaderboard = leaderboard,
                                joinedEntries = joinedEntries.filter { it.sport == selectedSport },
                                onClaimLivePayout = { entryId ->
                                    val payout = fantasyViewModel.settleLiveEntryPayout(repository, entryId)
                                    if (payout != null) {
                                        Toast.makeText(
                                            context,
                                            "🏆 Credited ₹${payout.toInt()} Fantasy Winnings!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }

                    else -> {
                        item {
                            InGameBetHistorySection(
                                screen = AppScreen.FANTASY,
                                repository = repository
                            )
                        }
                    }
                }
            }
        } else {
            // Team Creation & C/VC Selection View
            val contest = selectedContestForTeam ?: return
            val requiredSize = contest.mode.effectiveSquadSize(contest.sport)
            val totalCreditsUsed = ((roster.filter { it.id in selectedPlayerIds }.sumOf { it.credits }) * 10.0).roundToInt() / 10.0

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Build ${contest.sport.displayName} Squad",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = TextPrimary)
                            )
                            Text(
                                text = "${contest.title} • ${contest.mode.displayTitleFor(contest.sport)}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        TextButton(onClick = { selectedContestForTeam = null }) {
                            Text("Cancel", color = NeonRed, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Squad Metrics + AI Fill Action
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Selected: ${selectedPlayerIds.size} / $requiredSize Players",
                                    color = if (selectedPlayerIds.size == requiredSize) NeonGreen else GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Credits: $totalCreditsUsed Cr • Fee: ₹${contest.entryFee.toInt()}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    val aiSuccess = (aiState as? AiLineupUiState.Success)?.suggestion
                                    if (aiSuccess != null && aiSuccess.sport == contest.sport && aiSuccess.mode == contest.mode) {
                                        selectedPlayerIds = aiSuccess.selectedPlayerIds.take(requiredSize).toSet()
                                        captainId = aiSuccess.captainId
                                        viceCaptainId = aiSuccess.viceCaptainId
                                        joinMessage = "✨ Applied Gemini AI Lineup (${aiSuccess.strategyTag})"
                                    } else {
                                        fantasyViewModel.generateAiLineup()
                                        joinMessage = "Generating Gemini AI Lineup... check card on lobby or wait a moment."
                                    }
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("team_builder_ai_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AI Pick", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(roster, key = { it.id }) { athlete ->
                            AthleteSelectionRow(
                                athlete = athlete,
                                isSelected = athlete.id in selectedPlayerIds,
                                isCaptain = athlete.id == captainId,
                                isViceCaptain = athlete.id == viceCaptainId,
                                onToggleSelect = {
                                    if (athlete.id in selectedPlayerIds) {
                                        selectedPlayerIds = selectedPlayerIds - athlete.id
                                        if (captainId == athlete.id) captainId = null
                                        if (viceCaptainId == athlete.id) viceCaptainId = null
                                    } else if (selectedPlayerIds.size < requiredSize) {
                                        selectedPlayerIds = selectedPlayerIds + athlete.id
                                        if (captainId == null) captainId = athlete.id
                                        else if (viceCaptainId == null && captainId != athlete.id) viceCaptainId = athlete.id
                                    }
                                },
                                onSetCaptain = {
                                    if (athlete.id !in selectedPlayerIds && selectedPlayerIds.size < requiredSize) {
                                        selectedPlayerIds = selectedPlayerIds + athlete.id
                                    }
                                    if (athlete.id in selectedPlayerIds) {
                                        if (viceCaptainId == athlete.id) viceCaptainId = captainId
                                        captainId = athlete.id
                                    }
                                },
                                onSetViceCaptain = {
                                    if (athlete.id !in selectedPlayerIds && selectedPlayerIds.size < requiredSize) {
                                        selectedPlayerIds = selectedPlayerIds + athlete.id
                                    }
                                    if (athlete.id in selectedPlayerIds) {
                                        if (captainId == athlete.id) captainId = viceCaptainId
                                        viceCaptainId = athlete.id
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column {
                    if (joinMessage != null) {
                        Text(
                            text = joinMessage.orEmpty(),
                            color = TextGold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    val canJoin = selectedPlayerIds.size == requiredSize &&
                        captainId != null &&
                        viceCaptainId != null &&
                        captainId != viceCaptainId

                    Button(
                        onClick = {
                            val cap = captainId ?: selectedPlayerIds.firstOrNull().orEmpty()
                            val vc = viceCaptainId ?: selectedPlayerIds.firstOrNull { it != cap }.orEmpty()
                            val success = fantasyViewModel.joinContest(
                                repository = repository,
                                contest = contest,
                                playerIds = selectedPlayerIds.toList(),
                                captainId = cap,
                                viceCaptainId = vc
                            )
                            if (success) {
                                Toast.makeText(
                                    context,
                                    "✅ Joined ${contest.title}! Live Leaderboard active.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                selectedContestForTeam = null
                                activeSectionTab = 1
                            } else {
                                joinMessage = "Insufficient balance! Please deposit to join contest."
                            }
                        },
                        enabled = canJoin,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_fantasy_team_btn")
                    ) {
                        Text(
                            text = "JOIN CONTEST (PAY ₹${contest.entryFee.toInt()})",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AthleteSelectionRow(
    athlete: FantasyAthlete,
    isSelected: Boolean,
    isCaptain: Boolean,
    isViceCaptain: Boolean,
    onToggleSelect: () -> Unit,
    onSetCaptain: () -> Unit,
    onSetViceCaptain: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isSelected) DarkCardSurface else DarkSurface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isSelected) GoldPrimary.copy(alpha = 0.7f) else DarkBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleSelect() }
            .testTag("athlete_card_${athlete.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.SportsEsports,
                    contentDescription = if (isSelected) "Selected" else "Select Athlete",
                    tint = if (isSelected) NeonGreen else TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(athlete.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Surface(color = DarkBackground, shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = athlete.formTag,
                                color = GoldLight,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${athlete.team} • ${athlete.roleShort} • ${athlete.credits} Cr • Live: ${athlete.livePoints.toInt()} pts",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Form: ${athlete.recentForm}",
                        color = NeonGreen.copy(alpha = 0.9f),
                        fontSize = 10.sp
                    )
                }
            }

            if (isSelected) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (isCaptain) GoldPrimary else DarkBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isCaptain) GoldPrimary else DarkBorder),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { onSetCaptain() }
                            .testTag("cap_btn_${athlete.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = "C 2x",
                                color = if (isCaptain) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Surface(
                        color = if (isViceCaptain) RoyalBlue else DarkBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isViceCaptain) RoyalBlue else DarkBorder),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { onSetViceCaptain() }
                            .testTag("vc_btn_${athlete.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(
                                text = "VC",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "${athlete.avgPoints.toInt()} Avg",
                    color = GoldLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
