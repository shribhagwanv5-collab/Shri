package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiveCricketMatch
import com.example.data.LiveSportsApiService
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveCricketScoreHomeSection(
    onOpenFantasy: () -> Unit,
    onOpenCricketBetting: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var matches by remember { mutableStateOf<List<LiveCricketMatch>>(emptyList()) }
    var selectedVideoMatch by remember { mutableStateOf<LiveCricketMatch?>(null) }
    var showLiveVideoPlayer by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastUpdatedLabel by remember { mutableStateOf("") }

    suspend fun loadMatches() {
        isLoading = true
        val res = LiveSportsApiService.fetchLiveCricketMatches()
        res.onSuccess { list ->
            val todayOrLive = list.filter { it.isLive || (it.isToday && it.state != "post") }
                .ifEmpty { list.filter { it.isToday } }
            matches = todayOrLive.take(12)
            selectedVideoMatch = matches.firstOrNull { it.id == selectedVideoMatch?.id }
                ?: matches.firstOrNull { it.isLive }
                ?: matches.firstOrNull()
            errorMessage = null
            lastUpdatedLabel = SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date())
        }.onFailure { err ->
            if (matches.isEmpty()) {
                errorMessage = err.localizedMessage ?: "Unable to fetch live cricket scores."
            }
        }
        isLoading = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            loadMatches()
            delay(20_000L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_live_cricket_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (matches.any { it.isLive }) NeonRed else GoldPrimary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "🏏 LIVE CRICKET PAVILION",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlayfairDisplayFontFamily,
                            fontWeight = FontWeight.Black,
                            color = GoldCream,
                            letterSpacing = 0.5.sp,
                            fontSize = 14.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (lastUpdatedLabel.isNotBlank()) {
                            "ESPN Live API • Updated $lastUpdatedLabel"
                        } else {
                            "Real-Time International & League Feed"
                        },
                        color = TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                color = if (showLiveVideoPlayer) NeonRed else DarkSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (showLiveVideoPlayer) NeonRed else GoldPrimary),
                modifier = Modifier
                    .clickable { showLiveVideoPlayer = !showLiveVideoPlayer }
                    .testTag("home_cricket_video_toggle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = "Toggle Live Cricket Video",
                        tint = if (showLiveVideoPlayer) Color.White else GoldLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showLiveVideoPlayer) "Hide TV" else "Live TV",
                        color = if (showLiveVideoPlayer) Color.White else GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp
                    )
                }
            }

            IconButton(
                onClick = {
                    if (!isLoading) {
                        scope.launch { loadMatches() }
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_cricket_refresh_btn")
            ) {
                if (isLoading && matches.isNotEmpty()) {
                    CircularProgressIndicator(
                        color = GoldPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Live Cricket Scores",
                        tint = GoldLight
                    )
                }
            }
        }

        if (showLiveVideoPlayer) {
            Spacer(modifier = Modifier.height(6.dp))
            CricketLiveVideoCard(
                match = selectedVideoMatch ?: matches.firstOrNull(),
                isDeliveryActive = selectedVideoMatch?.isLive == true
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading && matches.isEmpty() -> {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, LuxuryBrushes.goldCardBorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = GoldPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Connecting to Live Cricket Feed...",
                            color = GoldCream,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            matches.isEmpty() -> {
                Surface(
                    color = DarkSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (errorMessage != null) "Live Score Feed Offline" else "No Live Match Right Now (Today)",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = errorMessage ?: "Only Today's live cricket matches are shown here.",
                                color = TextSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { scope.launch { loadMatches() } },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Refresh", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }

            else -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 6.dp)
                ) {
                    items(matches, key = { it.id }) { match ->
                        LiveCricketScoreMatchCard(
                            match = match,
                            onWatchVideo = {
                                selectedVideoMatch = match
                                showLiveVideoPlayer = true
                            },
                            onOpenFantasy = onOpenFantasy,
                            onOpenCricketBetting = onOpenCricketBetting
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCricketScoreMatchCard(
    match: LiveCricketMatch,
    onWatchVideo: () -> Unit,
    onOpenFantasy: () -> Unit,
    onOpenCricketBetting: () -> Unit
) {
    val badgeBg = when {
        match.isLive -> NeonRed.copy(alpha = 0.2f)
        match.state == "pre" -> RoyalBlue.copy(alpha = 0.2f)
        else -> EmeraldAccent.copy(alpha = 0.16f)
    }
    val badgeTextColor = when {
        match.isLive -> NeonRed
        match.state == "pre" -> RoyalBlue
        else -> NeonGreen
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (match.isLive) LuxuryBrushes.goldBezelHorizontal else LuxuryBrushes.goldCardBorderSubtle
        ),
        modifier = Modifier
            .width(296.dp)
            .clickable { onWatchVideo() }
            .testTag("live_cricket_card_${match.id}")
    ) {
        Column(
            modifier = Modifier
                .background(LuxuryBrushes.liveScoreCardGradient)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.leagueName,
                    color = GoldLight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.75.dp, badgeTextColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (match.isLive) "● ${match.statusLabel}" else match.statusLabel,
                        color = badgeTextColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Team Scores
            Surface(
                color = DarkCardSurface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = match.teamA,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.38f)
                        )
                        Text(
                            text = match.scoreA,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.62f)
                        )
                    }
                    HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = match.teamB,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.38f)
                        )
                        Text(
                            text = match.scoreB,
                            color = GoldLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.62f)
                        )
                    }
                }
            }

            val summaryLine = buildString {
                if (match.statusDetail.isNotBlank()) append(match.statusDetail)
                if (match.venue.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(match.venue)
                }
            }.ifBlank { match.matchTitle }

            Text(
                text = summaryLine,
                color = TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = NeonRed.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onWatchVideo() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = NeonRed, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Live TV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                }

                Surface(
                    color = RoyalBlue.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onOpenFantasy() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = GoldLight, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Fantasy", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                }

                Surface(
                    color = EmeraldAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onOpenCricketBetting() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.SportsCricket, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Bet", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
