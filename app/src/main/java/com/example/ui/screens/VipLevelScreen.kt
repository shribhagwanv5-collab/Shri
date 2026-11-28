package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.User
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private data class VipCardVisualStyle(
    val gradient: List<Color>,
    val accent: Color,
    val badgeBg: Color
)

@Composable
fun VipLevelScreen(
    user: User?,
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val transactions by repository.transactions.collectAsState()
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()

    val vipLevels = repository.vipTierSpecs
    val currentExp = remember(user) { repository.calculateUserVipExp(user) }
    val currentVipLevel = remember(user) { repository.calculateUserVipLevel(user) }
    val daysUntilPayout = remember { repository.getDaysUntilNextVipPayout() }

    val pagerState = rememberPagerState(
        initialPage = (currentVipLevel - 1).coerceIn(0, vipLevels.lastIndex),
        pageCount = { vipLevels.size }
    )
    var claimRevision by remember { mutableIntStateOf(0) }
    var selectedBottomTab by remember { mutableIntStateOf(0) } // 0 = History, 1 = Rules
    var showRebateDetailsDialog by remember { mutableStateOf(false) }

    val selectedData = vipLevels[pagerState.currentPage]
    val isUnlocked = currentVipLevel >= selectedData.level
    val mobile = user?.mobileNumber.orEmpty()
    val monthlyClaimed = remember(mobile, selectedData.level, claimRevision) {
        repository.isVipMonthlyBonusClaimed(mobile, selectedData.level)
    }
    val levelUpClaimed = remember(mobile, selectedData.level, claimRevision) {
        repository.isVipLevelUpClaimed(mobile, selectedData.level)
    }

    val visualStyles = remember {
        listOf(
            VipCardVisualStyle(listOf(Color(0xFF4E5D73), Color(0xFF283244)), Color(0xFFE0E7F5), Color(0xFFB0BEC5)), // VIP1 Silver-Slate
            VipCardVisualStyle(listOf(Color(0xFF9C6F2E), Color(0xFF593D13)), Color(0xFFFFD57E), Color(0xFFFFB74D)), // VIP2 Bronze-Amber
            VipCardVisualStyle(listOf(Color(0xFFB73B3E), Color(0xFF6B1E23)), Color(0xFFFFB2B5), Color(0xFFFF757A)), // VIP3 Coral-Crimson
            VipCardVisualStyle(listOf(Color(0xFF19769F), Color(0xFF0E4563)), Color(0xFF81E6FF), Color(0xFF29B6F6)), // VIP4 Azure-Cyan
            VipCardVisualStyle(listOf(Color(0xFF8D379E), Color(0xFF4F1B5B)), Color(0xFFF3B2FF), Color(0xFFE040FB)), // VIP5 Orchid-Violet
            VipCardVisualStyle(listOf(Color(0xFF1E7E5C), Color(0xFF0F4733)), Color(0xFF80F2C6), Color(0xFF00E676)), // VIP6 Emerald
            VipCardVisualStyle(listOf(Color(0xFF287D2F), Color(0xFF144818)), Color(0xFFA6F77B), Color(0xFF76FF03)), // VIP7 Jade-Green
            VipCardVisualStyle(listOf(Color(0xFF1E56A0), Color(0xFF0F2D5C)), Color(0xFF82B1FF), Color(0xFF448AFF)), // VIP8 Royal-Cobalt
            VipCardVisualStyle(listOf(Color(0xFF5D35A8), Color(0xFF311964)), Color(0xFFD1B3FF), Color(0xFF9575CD)), // VIP9 Imperial-Purple
            VipCardVisualStyle(listOf(Color(0xFFC27218), Color(0xFF733C06)), Color(0xFFFFE082), Color(0xFFFFD700))  // VIP10 Supreme-Gold
        )
    }

    val vipTransactions = remember(transactions, mobile) {
        transactions.filter {
            (mobile.isBlank() || it.userMobile == mobile) &&
                (it.id.startsWith("VIP") || it.paymentMethod.contains("VIP", ignoreCase = true))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("vip_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = "VIP",
                    fontWeight = FontWeight.Black,
                    color = GoldPrimary,
                    fontSize = 18.sp
                )
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "VIP $currentVipLevel / 10",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header Profile + My Experience & Payout Time Cards
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1F2C)),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(listOf(Color(0xFFFF5E57).copy(alpha = 0.7f), GoldPrimary))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(GoldLight, GoldDark)))
                                    .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = DarkBackground,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = Color(0xFF28354E),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, visualStyles[(currentVipLevel - 1).coerceIn(0, 9)].accent)
                                ) {
                                    Text(
                                        text = "★ VIP$currentVipLevel",
                                        color = visualStyles[(currentVipLevel - 1).coerceIn(0, 9)].accent,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = user?.name ?: "Member",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "UID: ${user?.id ?: "SG-7821"}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$currentExp EXP",
                                        color = Color(0xFFFF6B6B),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "My experience",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$daysUntilPayout Days",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "Payout time",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Settlement Notice Banner
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "VIP level rewards are settled at 2:00 am on the 1st of every month",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            // 3. Quick VIP 1 - 10 Selector Chips + Swipeable HorizontalPager Card
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(vipLevels) { tier ->
                        val active = pagerState.currentPage == (tier.level - 1)
                        val style = visualStyles[(tier.level - 1).coerceIn(0, 9)]
                        Surface(
                            color = if (active) style.gradient.first() else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) style.accent else DarkBorder),
                            modifier = Modifier
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(tier.level - 1) }
                                }
                                .testTag("vip_chip_${tier.level}")
                        ) {
                            Text(
                                text = "VIP${tier.level}",
                                color = if (active) Color.White else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { pageIndex ->
                    val tier = vipLevels[pageIndex]
                    val style = visualStyles[pageIndex]
                    val achieved = currentVipLevel >= tier.level
                    val remainingExp = (tier.expRequired - currentExp).coerceAtLeast(0L)
                    val progress = if (tier.expRequired <= 0L) {
                        (currentExp.toFloat() / tier.maintenanceExp.toFloat()).coerceIn(0f, 1f)
                    } else {
                        (currentExp.toFloat() / tier.expRequired.toFloat()).coerceIn(0f, 1f)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(style.gradient))
                            .border(1.2.dp, style.accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                            .testTag("vip_pager_card_${tier.level}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.WorkspacePremium,
                                            contentDescription = null,
                                            tint = GoldLight,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "VIP${tier.level}",
                                            color = GoldLight,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 22.sp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.25f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (achieved) Icons.Default.CheckCircle else Icons.Default.Lock,
                                                    contentDescription = null,
                                                    tint = if (achieved) NeonGreen else Color(0xFFFF8A80),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (achieved) "Achieved" else "Not open yet",
                                                    color = if (achieved) NeonGreen else Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (achieved && tier.level == 1) {
                                        Text(
                                            text = "Dear VIP1 customer • ${tier.title}",
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    } else if (achieved) {
                                        Text(
                                            text = "${tier.title} • Level Unlocked",
                                            color = NeonGreen,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            text = "Upgrading VIP${tier.level} requires\n${remainingExp}EXP",
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }

                                // Luxury Star Crest Emblem
                                VipCrestBadgeCanvas(
                                    accentColor = style.badgeBg,
                                    modifier = Modifier.size(64.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = if (achieved && tier.level == 1) "Level maintenance" else "Bet ₹1=1EXP",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "VIP${tier.level}",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Progress Track
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.35f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(progress.coerceAtLeast(0.03f))
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Brush.horizontalGradient(listOf(GoldLight, GoldPrimary)))
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    val denom = if (tier.expRequired <= 0L) tier.maintenanceExp else tier.expRequired
                                    Text(
                                        text = "$currentExp/$denom",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = if (tier.expRequired <= 0L) {
                                        "${(progress * 100).toInt()}% Completed"
                                    } else {
                                        "${tier.expRequired} EXP can be leveled up"
                                    },
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            // 4. VIP<N> Benefits Level Card (Synced with Selected VIP Card)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Diamond,
                                contentDescription = null,
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VIP${selectedData.level} Benefits level",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }

                        HorizontalDivider(color = DarkBorder)

                        VipBenefitMetricRow(
                            icon = Icons.Default.CardGiftcard,
                            iconBg = Color(0xFFFFA726),
                            title = "Level up rewards",
                            subtitle = "Each account can only receive 1 time",
                            valueText = formatAmount(selectedData.levelUpReward),
                            secondaryBadge = "0"
                        )

                        VipBenefitMetricRow(
                            icon = Icons.Default.Stars,
                            iconBg = Color(0xFFFFB300),
                            title = "Monthly reward",
                            subtitle = "Each account can only receive 1 time per month",
                            valueText = formatAmount(selectedData.monthlyReward),
                            secondaryBadge = "0"
                        )

                        VipBenefitMetricRow(
                            icon = Icons.Default.Lock,
                            iconBg = Color(0xFFEF5350),
                            title = "Safe",
                            subtitle = "Increase the extra income of the safe",
                            valueText = selectedData.safePercent,
                            secondaryBadge = null
                        )

                        VipBenefitMetricRow(
                            icon = Icons.Default.MonetizationOn,
                            iconBg = GoldPrimary,
                            title = "Rebate rate",
                            subtitle = "Increase income of rebate",
                            valueText = selectedData.rebatePercent,
                            secondaryBadge = null
                        )

                        // Interactive Claim Row for Selected VIP Level
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    repository.claimVipLevelUpBonus(selectedData.level)
                                        .onSuccess { amt ->
                                            claimRevision++
                                            Toast.makeText(
                                                context,
                                                "💎 VIP${selectedData.level} Level-Up Reward ₹${amt.toInt()} credited!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Locked", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                enabled = isUnlocked && !levelUpClaimed,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    disabledContainerColor = DarkCardSurface
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("claim_vip_lvlup_btn_${selectedData.level}")
                            ) {
                                Text(
                                    text = when {
                                        levelUpClaimed -> "Level Up Claimed"
                                        !isUnlocked -> "Unlock VIP${selectedData.level}"
                                        else -> "Claim ₹${formatAmount(selectedData.levelUpReward)}"
                                    },
                                    color = if (isUnlocked && !levelUpClaimed) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            }

                            Button(
                                onClick = {
                                    repository.claimVipMonthlyBonus(selectedData.level)
                                        .onSuccess { amt ->
                                            claimRevision++
                                            Toast.makeText(
                                                context,
                                                "🎉 VIP${selectedData.level} Monthly Reward ₹${amt.toInt()} credited!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Locked", Toast.LENGTH_SHORT).show()
                                        }
                                },
                                enabled = isUnlocked && !monthlyClaimed,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonGreen,
                                    disabledContainerColor = DarkCardSurface
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("claim_vip_monthly_btn_${selectedData.level}")
                            ) {
                                Text(
                                    text = when {
                                        monthlyClaimed -> "Monthly Claimed"
                                        !isUnlocked -> "Monthly Locked"
                                        else -> "Claim Monthly"
                                    },
                                    color = if (isUnlocked && !monthlyClaimed) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // 5. My Benefits Grid (Matches Screenshot 18-53-09)
            item {
                val mySpec = vipLevels[(currentVipLevel - 1).coerceIn(0, vipLevels.lastIndex)]
                val myLvlUpClaimed = remember(mobile, mySpec.level, claimRevision) {
                    repository.isVipLevelUpClaimed(mobile, mySpec.level)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "My benefits",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Card 1: Level up rewards
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = DarkCardSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, DarkBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(74.dp)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFFFF6E6E), Color(0xFFFF9671))
                                                    )
                                                )
                                                .padding(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CardGiftcard,
                                                contentDescription = null,
                                                tint = GoldLight,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .align(Alignment.Center)
                                            )
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.align(Alignment.BottomStart)
                                            ) {
                                                Text(
                                                    text = formatAmount(mySpec.levelUpReward),
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Level up rewards", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text("Each account can only receive 1 time", color = TextSecondary, fontSize = 10.sp, lineHeight = 13.sp)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        repository.claimVipLevelUpBonus(mySpec.level)
                                            .onSuccess { amt ->
                                                claimRevision++
                                                Toast.makeText(context, "🎉 Received ₹${amt.toInt()}!", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Already received", Toast.LENGTH_SHORT).show()
                                            }
                                    },
                                    enabled = !myLvlUpClaimed,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldPrimary,
                                        disabledContainerColor = Color(0xFF363E4F)
                                    ),
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                ) {
                                    Text(
                                        text = if (myLvlUpClaimed) "Received" else "Receive ₹${mySpec.levelUpReward.toInt()}",
                                        color = if (myLvlUpClaimed) TextSecondary else DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            // Card 2: Safe
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(74.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFFFF6E6E), Color(0xFFFFB74D))
                                                )
                                            )
                                            .padding(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .align(Alignment.Center)
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        ) {
                                            Text(
                                                text = mySpec.safePercent,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("Safe", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text("Increase the extra income of the safe", color = TextSecondary, fontSize = 10.sp, lineHeight = 13.sp)
                                    }
                                }
                            }
                        }

                        // Card 3: Rebate rate
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier.fillMaxWidth(0.49f)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(70.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFFF6B6B), Color(0xFFFFA726))
                                            )
                                        )
                                        .padding(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MonetizationOn,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .align(Alignment.Center)
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.align(Alignment.BottomStart)
                                    ) {
                                        Text(
                                            text = mySpec.rebatePercent,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Rebate rate", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text("Increase income of rebate", color = TextSecondary, fontSize = 10.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { showRebateDetailsDialog = true },
                                        border = BorderStroke(1.dp, Color(0xFFFF6B6B)),
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .testTag("vip_rebate_details_btn")
                                    ) {
                                        Text(
                                            text = "Check the details",
                                            color = Color(0xFFFF6B6B),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. History & Rules Segmented Tabs
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedBottomTab = 0 }
                                    .padding(vertical = 8.dp)
                                    .testTag("vip_tab_history"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "History",
                                    color = if (selectedBottomTab == 0) Color(0xFFFF5E57) else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(3.dp)
                                        .background(if (selectedBottomTab == 0) Color(0xFFFF5E57) else Color.Transparent)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedBottomTab = 1 }
                                    .padding(vertical = 8.dp)
                                    .testTag("vip_tab_rules"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Rules",
                                    color = if (selectedBottomTab == 1) Color(0xFFFF5E57) else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(3.dp)
                                        .background(if (selectedBottomTab == 1) Color(0xFFFF5E57) else Color.Transparent)
                                )
                            }
                        }

                        HorizontalDivider(color = DarkBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        if (selectedBottomTab == 0) {
                            // History Feed
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                vipTransactions.forEach { txn ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(txn.paymentMethod, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(txn.remarks, color = TextSecondary, fontSize = 11.sp)
                                            val formattedTime = remember(txn.timestamp) {
                                                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                                                    .format(java.util.Date(txn.timestamp))
                                            }
                                            Text(formattedTime, color = TextMuted, fontSize = 10.sp)
                                        }
                                        Text(
                                            text = "+₹${txn.amount.toInt()}",
                                            color = NeonGreen,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                    HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Experience Bonus", color = Color(0xFF42A5F5), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(
                                            text = if (isMiningOnly) "Mining EXP (Invest ₹1 = 1 EXP)" else "Betting EXP (Bet ₹1 = 1 EXP)",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = "$currentExp EXP",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.sp
                                    )
                                }

                                HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Level maintenance", color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("Completion of level maintenance conditions [Active VIP$currentVipLevel]", color = TextSecondary, fontSize = 11.sp)
                                    }
                                    Text(
                                        text = "0 EXP",
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        } else {
                            // Rules & VIP 1-10 Table
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isMiningOnly)
                                        "• Invest ₹1 across any Normal, VIP, 60-Day, 90-Day or Daily Mining Plan to earn 1 EXP towards your VIP level."
                                    else
                                        "• Bet ₹1 across any of the 41 games to earn 1 EXP towards your VIP level.",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "• VIP level rewards are settled at 2:00 am on the 1st of every month.",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "• Level-up rewards can be claimed once per tier as soon as your EXP reaches the requirement.",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "VIP 1 – 10 REWARD SCHEDULE",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                vipLevels.forEach { spec ->
                                    Surface(
                                        color = DarkCardSurface,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "VIP${spec.level} (${spec.expRequired} EXP)",
                                                color = GoldLight,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                            Text(
                                                text = "Up: ₹${formatAmount(spec.levelUpReward)} • Mo: ₹${formatAmount(spec.monthlyReward)}",
                                                color = NeonGreen,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRebateDetailsDialog) {
        AlertDialog(
            onDismissRequest = { showRebateDetailsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text("VIP 1–10 Rebate & Safe Rates", color = GoldPrimary, fontWeight = FontWeight.Black)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    vipLevels.forEach { spec ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("VIP ${spec.level}", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Safe: ${spec.safePercent} | Rebate: ${spec.rebatePercent}", color = TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showRebateDetailsDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("Close", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        )
    }
}

@Composable
private fun VipBenefitMetricRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    valueText: String,
    secondaryBadge: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg.copy(alpha = 0.2f))
                    .border(1.dp, iconBg.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconBg, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(
                color = DarkCardSurface,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f))
            ) {
                Text(
                    text = valueText,
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            if (secondaryBadge != null) {
                Surface(
                    color = DarkCardSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.45f))
                ) {
                    Text(
                        text = secondaryBadge,
                        color = Color(0xFFFF8A80),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VipCrestBadgeCanvas(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.44f
        drawCircle(
            color = accentColor.copy(alpha = 0.22f),
            radius = outerR,
            center = c
        )
        drawCircle(
            color = accentColor,
            radius = outerR,
            center = c,
            style = Stroke(width = 4f)
        )
        val starPath = Path()
        val innerR = outerR * 0.42f
        val starR = outerR * 0.78f
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) starR else innerR
            val angle = Math.toRadians((i * 36 - 90).toDouble())
            val pt = Offset(
                c.x + (r * cos(angle)).toFloat(),
                c.y + (r * sin(angle)).toFloat()
            )
            if (i == 0) starPath.moveTo(pt.x, pt.y) else starPath.lineTo(pt.x, pt.y)
        }
        starPath.close()
        drawPath(starPath, color = accentColor)
    }
}

private fun formatAmount(amount: Double): String {
    return NumberFormat.getNumberInstance(Locale.US).format(amount.toLong())
}
