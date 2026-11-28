package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiveCricketMatch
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
import com.example.ui.theme.*

@Composable
fun SportSelectorBar(
    selectedSport: FantasySport,
    onSelectSport: (FantasySport) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FantasySport.entries.forEach { sport ->
            val isSelected = sport == selectedSport
            val isEsports = sport == FantasySport.BGMI || sport == FantasySport.VALORANT || sport == FantasySport.FREE_FIRE
            val accent = if (isEsports) RoyalViolet else RoyalBlue
            Surface(
                color = if (isSelected) accent.copy(alpha = 0.22f) else DarkSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) accent else DarkBorder
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onSelectSport(sport) }
                    .testTag("sport_chip_${sport.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(sport.emoji, fontSize = 15.sp)
                    Column {
                        Text(
                            text = sport.displayName,
                            color = if (isSelected) TextPrimary else TextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        if (isEsports) {
                            Text(
                                text = "eSports",
                                color = if (isSelected) GoldLight else TextMuted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayModeSelectorBar(
    sport: FantasySport,
    selectedMode: FantasyPlayMode,
    onSelectMode: (FantasyPlayMode) -> Unit
) {
    if (!sport.supportsMidMatchModes) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FantasyPlayMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            Surface(
                color = if (isSelected) GoldPrimary.copy(alpha = 0.2f) else DarkCardSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isSelected) GoldPrimary else DarkBorder),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onSelectMode(mode) }
                    .testTag("play_mode_${mode.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = mode.displayTitleFor(sport),
                        color = if (isSelected) GoldLight else TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${mode.effectiveSquadSize(sport)} Players",
                        color = if (isSelected) NeonGreen else TextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun LiveScoreAndFeedCard(
    matchInfo: FantasyMatchInfo,
    liveFeed: List<LiveFeedEvent>,
    isLiveRunning: Boolean,
    onToggleLive: () -> Unit,
    onManualNextEvent: () -> Unit,
    liveCricketMatches: List<LiveCricketMatch> = emptyList(),
    selectedCricketMatchId: String? = null,
    apiStatusLabel: String = "",
    isRefreshingApi: Boolean = false,
    onSelectLiveCricketMatch: (String) -> Unit = {},
    onRefreshApi: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1A2E)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = matchInfo.leagueName,
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = matchInfo.matchTitle,
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onRefreshApi,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fantasy_refresh_scores_btn")
                    ) {
                        if (isRefreshingApi) {
                            CircularProgressIndicator(
                                color = GoldPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Live Scores",
                                tint = GoldLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (isLiveRunning) NeonRed.copy(alpha = 0.2f) else DarkCardSurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (isLiveRunning) NeonRed else DarkBorder),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onToggleLive() }
                            .testTag("live_feed_toggle_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiveRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isLiveRunning) "Pause Live Feed" else "Resume Live Feed",
                                tint = if (isLiveRunning) NeonRed else NeonGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isLiveRunning) "LIVE 🔴" else "PAUSED",
                                color = if (isLiveRunning) NeonRed else NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            if (matchInfo.sport == FantasySport.CRICKET && liveCricketMatches.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    liveCricketMatches.forEach { m ->
                        val selected = m.id == selectedCricketMatchId || (selectedCricketMatchId == null && m == liveCricketMatches.first())
                        Surface(
                            color = if (selected) GoldPrimary.copy(alpha = 0.22f) else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clickable { onSelectLiveCricketMatch(m.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (m.isLive) NeonRed else NeonGreen)
                                )
                                Text(
                                    text = "${m.shortName} • ${m.statusLabel}",
                                    color = if (selected) GoldLight else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (apiStatusLabel.isNotBlank() && (matchInfo.sport == FantasySport.CRICKET || matchInfo.sport == FantasySport.FOOTBALL)) {
                Text(
                    text = apiStatusLabel,
                    color = EmeraldAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Scoreboard Row
            Surface(
                color = DarkSurface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(matchInfo.teamA, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(matchInfo.scoreA, color = NeonGreen, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                    Surface(
                        color = RoyalBlue.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = matchInfo.phaseClock,
                            color = TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(matchInfo.teamB, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(matchInfo.scoreB, color = GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Recent Balls / Events Strip + Next Event Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    liveFeed.take(6).forEach { ev ->
                        val chipColor = when {
                            ev.badge.contains("W") || ev.badge.contains("CLUTCH") || ev.badge.contains("ACE") -> NeonRed
                            ev.isMajor -> NeonGreen
                            else -> RoyalBlue
                        }
                        Surface(
                            color = chipColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = ev.badge,
                                color = if (ev.isMajor) GoldLight else TextPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onManualNextEvent,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("next_live_event_btn")
                ) {
                    Text("+Next Ball/Ev", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            liveFeed.firstOrNull()?.let { latest ->
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = latest.headline,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${latest.clockLabel} • ${latest.pointsImpact}",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PitchAndH2HReportCard(matchInfo: FantasyMatchInfo) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Analytics, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = matchInfo.venueAndConditionsTitle,
                    color = GoldLight,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(text = matchInfo.pitchOrMapReport, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
            HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f))
            Text(text = "H2H & Form Data: ${matchInfo.previousMatchData}", color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
fun AiPredictorCard(
    aiState: AiLineupUiState,
    roster: List<FantasyAthlete>,
    sport: FantasySport,
    mode: FantasyPlayMode,
    onGenerate: () -> Unit,
    onApplySuggestion: (AiLineupSuggestion) -> Unit
) {
    val athleteMap = roster.associateBy { it.id }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A142D)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(RoyalViolet, GoldPrimary))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(RoyalViolet, GoldPrimary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Predictor", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text("AI TEAM PREDICTOR", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text(
                            text = "${sport.displayName} • ${mode.displayTitleFor(sport)} (${mode.effectiveSquadSize(sport)} Players)",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            when (aiState) {
                is AiLineupUiState.Idle -> {
                    Text(
                        text = "Analyze pitch/map report, previous match H2H data & player form to suggest optimal Squad + Captain (2x) + Vice-Captain (1.5x).",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = onGenerate,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_predictor_generate_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GENERATE AI BEST TEAM ✨", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }

                is AiLineupUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = GoldPrimary, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                        Column {
                            Text("AI analyzing pitch/map, H2H & player form...", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Selecting optimal Captain (2x) & Vice-Captain (1.5x)", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                is AiLineupUiState.Error -> {
                    Surface(
                        color = NeonRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("AI Predictor Error: ${aiState.message}", color = NeonRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Button(
                                onClick = onGenerate,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("ai_predictor_retry_btn")
                            ) {
                                Text("Retry AI Predictor", color = DarkBackground, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is AiLineupUiState.Success -> {
                    val suggestion = aiState.suggestion
                    val capName = athleteMap[suggestion.captainId]?.name ?: suggestion.captainId
                    val vcName = athleteMap[suggestion.viceCaptainId]?.name ?: suggestion.viceCaptainId

                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = NeonGreen.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = suggestion.strategyTag,
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Est: ${suggestion.projectedPoints.toInt()} pts",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                            Text(text = suggestion.pitchAndFormInsight, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                            HorizontalDivider(color = DarkBorder)
                            Text("👑 Captain (2x): $capName — ${suggestion.captainReason}", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("⭐ Vice-Captain (1.5x): $vcName — ${suggestion.viceCaptainReason}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Squad (${suggestion.selectedPlayerIds.size}): " +
                                    suggestion.selectedPlayerIds.mapNotNull { athleteMap[it]?.name }.joinToString(", "),
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onGenerate,
                            modifier = Modifier
                                .weight(0.4f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Refresh", color = TextPrimary, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { onApplySuggestion(suggestion) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            modifier = Modifier
                                .weight(0.6f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_predictor_apply_btn")
                        ) {
                            Text("USE AI TEAM ✨", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MultiSportContestCard(
    contest: FantasyContestItem,
    onJoin: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, DarkBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(contest.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        text = "${contest.sport.emoji} ${contest.sport.displayName} • ${contest.mode.displayTitleFor(contest.sport)}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(color = NeonGreenDark.copy(alpha = 0.22f), shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = contest.badge,
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("PRIZE POOL", color = TextMuted, fontSize = 10.sp)
                    Text("₹${contest.prizePool.toInt()}", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 17.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("1ST PRIZE", color = TextMuted, fontSize = 10.sp)
                    Text("₹${contest.firstPrize.toInt()}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Button(
                    onClick = onJoin,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("join_contest_btn_${contest.id}")
                ) {
                    Text("₹${contest.entryFee.toInt()}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (contest.filledSpots.toFloat() / contest.totalSpots.toFloat()).coerceIn(0f, 1f) },
                color = GoldPrimary,
                trackColor = DarkBorder,
                modifier = Modifier.fillMaxWidth().height(4.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${contest.filledSpots} joined", color = TextMuted, fontSize = 10.sp)
                Text("${contest.totalSpots - contest.filledSpots} spots left • ${contest.winnersPercent}% Winners", color = TextSecondary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun FantasyLeaderboardSection(
    leaderboard: List<FantasyLeaderboardRow>,
    joinedEntries: List<JoinedFantasyEntry>,
    onClaimLivePayout: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (joinedEntries.isNotEmpty()) {
            Text("MY LIVE CONTEST ENTRIES", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            joinedEntries.forEach { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkCardSurface),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.teamName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(entry.contestTitle, color = TextSecondary, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${entry.livePoints} Pts", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 15.sp)
                                Text("Live Rank #${entry.currentRank}", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                        if (!entry.isSettled) {
                            Button(
                                onClick = { onClaimLivePayout(entry.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settle_fantasy_entry_${entry.id}")
                            ) {
                                Text("SETTLE & CLAIM WINNINGS 💰", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                        } else {
                            Text(
                                text = "✅ Settled & Credited: ₹${entry.estimatedWinnings.toInt()}",
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Text("REAL-TIME CONTEST LEADERBOARD", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        leaderboard.forEach { row ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (row.isCurrentUser) NeonGreenDark.copy(alpha = 0.22f) else DarkSurface
                ),
                shape = RoundedCornerShape(10.dp),
                border = if (row.isCurrentUser) BorderStroke(1.dp, NeonGreen) else BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "#${row.rank}",
                            color = if (row.rank <= 3) GoldLight else TextSecondary,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                        Column {
                            Text(
                                text = row.managerName,
                                color = if (row.isCurrentUser) NeonGreen else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text("C: ${row.captainName}", color = TextMuted, fontSize = 10.sp)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${row.points} pts", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Text(row.prizeText, color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
