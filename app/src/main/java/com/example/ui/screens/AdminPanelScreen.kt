package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import java.io.ByteArrayOutputStream
import com.example.BuildConfig
import com.example.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import coil.compose.AsyncImage
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.theme.*
import com.example.util.GmailAlertSender
import com.example.util.ImageUtils
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.util.Locale

enum class AdminTab {
    AVIATOR,
    COLOR_PARITY,
    ALL_GAMES,
    LUDO,
    BANNERS_BROADCAST,
    BALANCE_CONTROL,
    USERS,
    APPROVALS,
    BONUS_REWARDS,
    LIVE_CHATS,
    BITCOIN_MINING,
    PLAN_PROGRAM,
    MINING_RIGS,
    ENACH_MANDATE,
    SYSTEM
}

@Composable
fun AdminPanelScreen(
    repository: GameRepository,
    onExitAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    var selectedTab by remember { mutableStateOf(AdminTab.AVIATOR) }
    val adminConfig by repository.adminConfig.collectAsState()
    val aviatorState by repository.aviatorState.collectAsState()
    val transactions by repository.transactions.collectAsState()
    val visibleTransactions = remember(transactions, isMiningOnly) {
        if (isMiningOnly) transactions else transactions.filterNot { repository.isMiningTransaction(it) }
    }
    val users by repository.allUsers.collectAsState()
    val auditLogs by repository.auditLogs.collectAsState()
    val emailAlertLogs by repository.emailAlertLogs.collectAsState()
    val supportMessages by repository.supportMessages.collectAsState()
    val isCloudConnected by repository.isCloudConnected.collectAsState()
    val cloudSyncError by repository.cloudSyncError.collectAsState()

    val visibleTabs = remember(isMiningOnly) {
        if (isMiningOnly) {
            AdminTab.entries.toList()
        } else {
            listOf(
                AdminTab.AVIATOR,
                AdminTab.COLOR_PARITY,
                AdminTab.ALL_GAMES,
                AdminTab.LUDO,
                AdminTab.BANNERS_BROADCAST,
                AdminTab.BALANCE_CONTROL,
                AdminTab.USERS,
                AdminTab.APPROVALS,
                AdminTab.BONUS_REWARDS,
                AdminTab.LIVE_CHATS,
                AdminTab.SYSTEM
            )
        }
    }

    LaunchedEffect(isMiningOnly, selectedTab) {
        if (selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.firstOrNull() ?: AdminTab.AVIATOR
        }
    }

    LaunchedEffect(Unit) {
        if (!isCloudConnected) {
            repository.forceSyncAllUsersFromCloud()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Master Admin Top Bar
        Surface(color = Color(0xFF131927), shadowElevation = 8.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_club51_logo_1795389438837),
                        contentDescription = "51CLUB Admin Logo",
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, GoldPrimary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isMiningOnly) "ANGPT MINING ADMIN" else "51CLUB MASTER ADMIN",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = GoldPrimary,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = if (isMiningOnly) {
                                "Mining Plans, Rigs, e-NACH & Wallet Control"
                            } else {
                                "51CLUB Games, Aviator, WinGo, Users & Wallet Control"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val statusColor = when {
                        cloudSyncError != null -> NeonRed
                        isCloudConnected -> NeonGreen
                        else -> GoldPrimary
                    }
                    val statusText = when {
                        cloudSyncError != null -> "Sync Issue"
                        isCloudConnected -> "Cloud Live"
                        else -> "Syncing..."
                    }
                    // Live Cloud Indicator Badge + Tap to Force Sync
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .clickable {
                                if (cloudSyncError != null) {
                                    repository.restartCloudSync()
                                }
                                repository.forceSyncAllUsersFromCloud { _, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = {
                            if (cloudSyncError != null) {
                                repository.restartCloudSync()
                            }
                            repository.forceSyncAllUsersFromCloud { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Live Users",
                            tint = GoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Button(
                        onClick = onExitAdmin,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Exit", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Real-time Cloud Control Active Banner
        Surface(
            color = if (cloudSyncError != null) Color(0xFF2B1416) else Color(0xFF142018),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (cloudSyncError != null) Icons.Default.CloudOff else Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = if (cloudSyncError != null) NeonRed else NeonGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val syncBannerText = when {
                    cloudSyncError != null && cloudSyncError!!.contains("Missing Firebase config", ignoreCase = true) ->
                        "⚠️ Firebase config missing: Is APK build me google-services.json apply nahi hua (Secret format ya package_name mismatch check karein, ya AI Studio APK use karein)."
                    cloudSyncError != null -> "⚠️ Cloud Sync Error: $cloudSyncError (Refresh 🔄 dabayein)"
                    isMiningOnly -> "लाइव सिंक चालू: दूसरे फ़ोन के Mining Plans, Rigs, Banners व Balance यहाँ से तुरंत कंट्रोल करें!"
                    else -> "लाइव सिंक चालू: दूसरे फ़ोन के 51CLUB गेम्स, Aviator, WinGo, Banners व Balance यहाँ से तुरंत कंट्रोल करें!"
                }
                Text(
                    text = syncBannerText,
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        val eNachMandates by repository.eNachMandates.collectAsState()
        val pendingMandateCount = eNachMandates.count {
            it.status == ENachMandateStatus.PENDING_ADMIN || it.status == ENachMandateStatus.PENDING_ESIGN
        }

        val activeTab = if (selectedTab in visibleTabs) selectedTab else visibleTabs.first()
        val selectedIndex = visibleTabs.indexOf(activeTab).coerceAtLeast(0)

        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = DarkSurface,
            contentColor = GoldPrimary,
            edgePadding = 12.dp
        ) {
            visibleTabs.forEach { tab ->
                val tabLabel = when (tab) {
                    AdminTab.AVIATOR -> "Aviator ✈️"
                    AdminTab.COLOR_PARITY -> "WinGo / Color 🎨"
                    AdminTab.ALL_GAMES -> "All 51CLUB Games 🎮"
                    AdminTab.LUDO -> "Ludo 1v1 🎲"
                    AdminTab.BANNERS_BROADCAST -> "Banners & Notice 🖼️"
                    AdminTab.BALANCE_CONTROL -> "पैसा जोड़ें / काटें 💰"
                    AdminTab.USERS -> "Users (${users.size}) 👥"
                    AdminTab.APPROVALS -> "Approvals (${visibleTransactions.count { it.status == TransactionStatus.PENDING }}) ✅"
                    AdminTab.BONUS_REWARDS -> "Bonus & Referrals 🎁"
                    AdminTab.LIVE_CHATS -> "User Bot Chats (${supportMessages.size}) 💬"
                    AdminTab.BITCOIN_MINING -> "Bitcoin Mining ₿⚡"
                    AdminTab.PLAN_PROGRAM -> "Plan Program 📋"
                    AdminTab.MINING_RIGS -> "Active Rigs & APY 📊"
                    AdminTab.ENACH_MANDATE -> "e-NACH & Aadhaar ($pendingMandateCount) 🏦"
                    AdminTab.SYSTEM -> "Settings ⚙️"
                }
                Tab(
                    selected = activeTab == tab,
                    onClick = { selectedTab = tab },
                    text = { Text(tabLabel) }
                )
            }
        }

        when (activeTab) {
            AdminTab.AVIATOR -> AviatorControlTab(repository, adminConfig, aviatorState)
            AdminTab.COLOR_PARITY -> ColorParityControlTab(repository, adminConfig)
            AdminTab.ALL_GAMES -> NewGamesControlTab(repository, adminConfig)
            AdminTab.LUDO -> LudoDedicatedControlTab(repository, adminConfig)
            AdminTab.BANNERS_BROADCAST -> BannersAndBroadcastTab(repository, adminConfig)
            AdminTab.BALANCE_CONTROL -> DepositLimitsControlTab(repository, adminConfig, users)
            AdminTab.USERS -> UsersControlTab(repository, users, isCloudConnected, cloudSyncError)
            AdminTab.APPROVALS -> ApprovalsTab(repository, visibleTransactions, users)
            AdminTab.BONUS_REWARDS -> BonusControlTab(repository, adminConfig, users)
            AdminTab.LIVE_CHATS -> LiveSupportChatsTab(repository, supportMessages)
            AdminTab.BITCOIN_MINING -> AdminMiningInvestControlTab(repository, adminConfig)
            AdminTab.PLAN_PROGRAM -> AdminPlanProgramTab(repository, adminConfig)
            AdminTab.MINING_RIGS -> AdminActiveMiningRigsTab(repository, adminConfig)
            AdminTab.ENACH_MANDATE -> AdminENachMandateTab(repository, adminConfig)
            AdminTab.SYSTEM -> SystemSettingsTab(repository, adminConfig, auditLogs, emailAlertLogs)
        }
    }
}

@Composable
fun BannersAndBroadcastTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    var broadcastTitle by remember(config.broadcast.title) { mutableStateOf(config.broadcast.title) }
    var broadcastMsg by remember(config.broadcast.message) { mutableStateOf(config.broadcast.message) }
    var broadcastEnabled by remember(config.broadcast.isEnabled) { mutableStateOf(config.broadcast.isEnabled) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📢 LIVE BROADCAST NOTICE (सभी फ़ोन पर घोषणा)",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "51CLUB होम स्क्रीन के स्क्रॉलिंग नोटिस को यहाँ से बदलें",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = broadcastEnabled,
                            onCheckedChange = { broadcastEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                        )
                    }

                    OutlinedTextField(
                        value = broadcastTitle,
                        onValueChange = { broadcastTitle = it },
                        label = { Text("Notice Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = broadcastMsg,
                        onValueChange = { broadcastMsg = it },
                        label = { Text("Scrolling Marquee Message") },
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            repository.updateSystemBroadcast(broadcastTitle, broadcastMsg, broadcastEnabled)
                            Toast.makeText(context, "📢 Broadcast saved & synced to all phones!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_save_broadcast_btn")
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PUBLISH BROADCAST LIVE", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            AdminAllBannersManagerCard(repository = repository, config = config)
        }
    }
}

// =============================================================================
// TAB: DEDICATED LUDO GAME CONTROL (लूडो अलग पेज में कंट्रोल)
// =============================================================================
@Composable
fun LudoDedicatedControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 1: Hero Header & Game Master Switch
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(Color(0xFFFF9100), DarkBorder))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.radialGradient(listOf(Color(0xFFFF9100), Color(0xFFE65100)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Casino, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "LUDO 1v1 MASTER ROOM",
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFF9100),
                                    fontSize = 15.sp,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = "समर्पित लूडो गेम कंट्रोल (Dedicated Control Page)",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Switch(
                            checked = config.isLudoEnabled,
                            onCheckedChange = {
                                repository.toggleNewGame("ludo", it)
                                Toast.makeText(context, if (it) "लूडो गेम चालू" else "लूडो गेम बंद", Toast.LENGTH_SHORT).show()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF9100))
                        )
                    }
                }
            }
        }

        // Section 2: Direct Big YES / NO Winner Control (क्या खिलाड़ी जीतेगा? YES / NO)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1914)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, if (config.ludoPlayerWins) NeonGreen else NeonRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("👑", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "विनर रिजल्ट सीधा फैसला (YES / NO)",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = GoldLight
                                )
                                Text(
                                    text = "क्या खिलाड़ी जीतेगा? (Will Player Win?)",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }

                        // Current Status Badge
                        Surface(
                            color = if (config.ludoPlayerWins) NeonGreen.copy(alpha = 0.2f) else NeonRed.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (config.ludoPlayerWins) NeonGreen else NeonRed)
                        ) {
                            Text(
                                text = if (config.ludoPlayerWins) "✅ YES (खिलाड़ी जीतेगा)" else "❌ NO (बॉट जीतेगा)",
                                color = if (config.ludoPlayerWins) NeonGreen else NeonRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Big YES Button
                        Button(
                            onClick = {
                                repository.setLudoPlayerWins(true)
                                Toast.makeText(context, "✅ लूडो सेट: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.ludoPlayerWins) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            border = if (config.ludoPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = if (config.ludoPlayerWins) DarkBackground else NeonGreen)
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "YES (हाँ)",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = if (config.ludoPlayerWins) DarkBackground else TextPrimary
                                    )
                                    Text(
                                        text = "खिलाड़ी जीतेगा",
                                        fontSize = 10.sp,
                                        color = if (config.ludoPlayerWins) DarkBackground.copy(alpha = 0.8f) else TextSecondary
                                    )
                                }
                            }
                        }

                        // Big NO Button
                        Button(
                            onClick = {
                                repository.setLudoPlayerWins(false)
                                Toast.makeText(context, "❌ लूडो सेट: NO (खिलाड़ी हारेगा - बॉट जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!config.ludoPlayerWins) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            border = if (!config.ludoPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Cancel, contentDescription = null, tint = if (!config.ludoPlayerWins) Color.White else NeonRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = "NO (नहीं)",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = if (!config.ludoPlayerWins) Color.White else TextPrimary
                                    )
                                    Text(
                                        text = "बॉट जीतेगा (House Win)",
                                        fontSize = 10.sp,
                                        color = if (!config.ludoPlayerWins) Color.White.copy(alpha = 0.8f) else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Force Next Dice Roll (पासा नंबर 1-6 मनचाहा सेट करें)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🎲 पासा नंबर सेट करें (Force Next Dice)",
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = GoldLight
                        )
                        if (config.ludoDiceOverride != null) {
                            Surface(
                                color = Color(0xFFFF9100).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Color(0xFFFF9100))
                            ) {
                                Text(
                                    text = "फिक्स नंबर: ${config.ludoDiceOverride}",
                                    color = Color(0xFFFF9100),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "जो बटन दबाएंगे, अगला पासा वही नंबर फेकेगा:",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..6).forEach { num ->
                            val isSel = config.ludoDiceOverride == num
                            Button(
                                onClick = {
                                    repository.setLudoDiceOverride(num)
                                    Toast.makeText(context, "अगला पासा सेट: $num", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSel) Color(0xFFFF9100) else DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                border = if (isSel) BorderStroke(1.5.dp, Color.White) else null
                            ) {
                                Text(
                                    text = "$num",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = if (isSel) DarkBackground else TextPrimary
                                )
                            }
                        }
                    }

                    if (config.ludoDiceOverride != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                repository.setLudoDiceOverride(null)
                                Toast.makeText(context, "पासा रीसेट (सामान्य RNG)", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("पासा ऑटोमेटिक RNG पर रीसेट करें", color = TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Section 4: Ludo Rigging Modes
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "विस्तृत रिगिंग मोड्स (Detailed Bot Behavior):",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    LudoRigMode.values().forEach { mode ->
                        val isSelected = config.ludoRigMode == mode
                        val modeColor = when (mode) {
                            LudoRigMode.BOT_WIN -> NeonRed
                            LudoRigMode.PLAYER_WIN -> NeonGreen
                            LudoRigMode.FORCE_BOT_SIX -> GoldPrimary
                            LudoRigMode.FAIR -> RoyalBlue
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) modeColor.copy(alpha = 0.15f) else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.horizontalGradient(
                                    if (isSelected) listOf(modeColor, modeColor.copy(alpha = 0.5f))
                                    else listOf(DarkBorder, DarkBorder)
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable {
                                    repository.setLudoRigMode(mode)
                                    Toast.makeText(context, "Ludo: ${mode.title}", Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        repository.setLudoRigMode(mode)
                                        Toast.makeText(context, "Ludo: ${mode.title}", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = modeColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = mode.title,
                                        color = if (isSelected) modeColor else TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = mode.description,
                                        color = TextSecondary,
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

// =============================================================================
// TAB: NEW GAMES CONTROLS (Teen Patti, Dragon vs Tiger, Car Racing, Cricket)
// =============================================================================
@Composable
fun NewGamesControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    var maintenanceMsgInput by remember(config.maintenanceMessage) { mutableStateOf(config.maintenanceMessage) }
    var gameSearchQuery by remember { mutableStateOf("") }
    var gameCategoryFilter by remember { mutableStateOf("ALL") } // "ALL", "CORE_20", "NEW_26", "EXT_10", "NEW_11"

    fun showCoreCard(keywords: String): Boolean {
        val catOk = gameCategoryFilter == "ALL" || gameCategoryFilter == "CORE_20" || gameCategoryFilter == "CORE_12"
        if (!catOk) return false
        val q = gameSearchQuery.trim()
        return q.isBlank() || keywords.contains(q, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // MASTER ALL GAMES MAINTENANCE / ON-OFF SWITCH (सभी गेम एक साथ बंद / चालू करें)
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (config.maintenanceMode) Color(0xFF281214) else Color(0xFF102216)
                ),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(
                        if (config.maintenanceMode) listOf(NeonRed, GoldPrimary)
                        else listOf(NeonGreen, GoldPrimary)
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (config.maintenanceMode) "🔧 ALL GAMES MAINTENANCE: ON (सब बंद)" else "🟢 ALL GAMES STATUS: LIVE ON",
                                color = if (config.maintenanceMode) NeonRed else NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "सभी 46 गेम एक क्लिक में चालू (ON) या मेंटेनेंस बंद (OFF) करें",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = !config.maintenanceMode,
                            onCheckedChange = { allOn ->
                                repository.setAllGamesMaintenance(!allOn, maintenanceMsgInput)
                                Toast.makeText(
                                    context,
                                    if (allOn) "✅ All 46 Games LIVE ON!" else "🔧 All 46 Games Maintenance OFF!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen, uncheckedThumbColor = NeonRed)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = maintenanceMsgInput,
                        onValueChange = { maintenanceMsgInput = it },
                        label = { Text("Maintenance Alert Message (यूज़र को दिखने वाला मैसेज)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                repository.setAllGamesMaintenance(false, maintenanceMsgInput)
                                Toast.makeText(context, "✅ ALL GAMES LIVE ON (सभी गेम चालू हो गए)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!config.maintenanceMode) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (!config.maintenanceMode) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                text = "ALL GAMES ON ✅",
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = if (!config.maintenanceMode) DarkBackground else TextPrimary
                            )
                        }

                        Button(
                            onClick = {
                                repository.setAllGamesMaintenance(true, maintenanceMsgInput)
                                Toast.makeText(context, "🔧 MAINTENANCE ON (सभी गेम बंद कर दिए गए)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.maintenanceMode) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (config.maintenanceMode) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                text = "MAINTENANCE OFF 🔧",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (config.maintenanceMode) Color.White else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // SEARCH, FILTER & 1-TAP BULK CONTROL FOR ALL 21 NEW & EXTENDED GAMES (#13-#33)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF141E30)),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), GoldPrimary))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "🎮 ALL 51CLUB GAMES CONTROL CENTER (All 46 Games)",
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = gameSearchQuery,
                        onValueChange = { gameSearchQuery = it },
                        label = { Text("Search any of 46 Games (Aviator, Ludo, K3, 5D, TRX...)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                        trailingIcon = {
                            if (gameSearchQuery.isNotBlank()) {
                                IconButton(onClick = { gameSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                "ALL" to "ALL (46)",
                                "CORE_20" to "⭐ CORE 20 (#1-20)",
                                "NEW_26" to "🎰 EXTENDED 26 (#21-46)",
                                "EXT_10" to "🎲 CASINO 10",
                                "NEW_11" to "🆕 ARCADE & LOTTERY"
                            )
                        ) { (key, label) ->
                            val sel = gameCategoryFilter == key
                            Surface(
                                color = if (sel) GoldPrimary else DarkSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (sel) Color.White else DarkBorder),
                                modifier = Modifier.clickable { gameCategoryFilter = key }
                            ) {
                                Text(
                                    text = label,
                                    color = if (sel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "1-Tap Master Outcome Control (All 46 Games — Aviator, Core & Extended):",
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setAllGamesOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ All 46 Games set to NO (House Win)!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("all_46_no_btn")
                        ) {
                            Text("ALL 46: NO ❌", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                        Button(
                            onClick = {
                                repository.setAllGamesOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ All 46 Games set to YES (Player Win)!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("all_46_yes_btn")
                        ) {
                            Text("ALL 46: YES ✅", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                        Button(
                            onClick = {
                                repository.setAllGamesOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ All 46 Games set to FAIR RNG!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(42.dp).testTag("all_46_fair_btn")
                        ) {
                            Text("ALL 46: FAIR ⚖️", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        // EXTENDED 26 GAMES
        extendedGamesAdminItems(repository, config, gameSearchQuery, gameCategoryFilter)

        // Section: Aviator Master Switch & Outcome Control
        if (showCoreCard("Aviator Crash Plane Spribe JetX Spaceman एविएटर")) item {
            val avMode = config.aviatorOutcomeMode.ifBlank { if (config.aviatorPlayerWins) "PLAYER_WIN" else "AUTO" }
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, GoldPrimary))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✈️ AVIATOR CRASH ENGINE (एविएटर)", fontWeight = FontWeight.Black, color = NeonRed, fontSize = 14.sp)
                        Switch(
                            checked = config.isAviatorEnabled,
                            onCheckedChange = { repository.toggleNewGame("aviator", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen, uncheckedThumbColor = NeonRed)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aviator Outcome Mode (${config.selectedAviatorProvider.brandName}):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Aviator: YES (High 10x-18x Run)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (avMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (avMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (avMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Aviator: NO (1.1x Crash)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (avMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (avMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (avMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("AUTO")
                                Toast.makeText(context, "⚖️ Aviator: FAIR / AUTO Mode", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (avMode == "AUTO") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (avMode == "AUTO") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // Section: Teen Patti Rigging & Switch
        if (showCoreCard("Teen Patti 3-Card Poker तीन पत्ती")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🃏 TEEN PATTI (3-CARD POKER)", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 14.sp)
                        Switch(
                            checked = config.isTeenPattiEnabled,
                            onCheckedChange = { repository.toggleNewGame("teenPatti", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Teen Patti Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                repository.setTeenPattiPlayerWins(true)
                                Toast.makeText(context, "✅ Teen Patti: YES (खिलाड़ी जीतेगा - Trail of Aces)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.teenPattiPlayerWins) NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (config.teenPattiPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES (जीतेगा ✅)", fontWeight = FontWeight.Black, color = if (config.teenPattiPlayerWins) DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setTeenPattiPlayerWins(false)
                                Toast.makeText(context, "❌ Teen Patti: NO (खिलाड़ी हारेगा - Dealer Wins)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (!config.teenPattiPlayerWins) NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (!config.teenPattiPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO (हारेगा ❌)", fontWeight = FontWeight.Black, color = if (!config.teenPattiPlayerWins) Color.White else TextPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Rig Outcome Mode:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))

                    TeenPattiRigMode.values().forEach { mode ->
                        val isSelected = config.teenPattiMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) GoldPrimary.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable {
                                    repository.setTeenPattiMode(mode)
                                    Toast.makeText(context, "Teen Patti: ${mode.title}", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { repository.setTeenPattiMode(mode) },
                                colors = RadioButtonDefaults.colors(selectedColor = GoldPrimary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(mode.title, color = if (isSelected) GoldPrimary else TextPrimary, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }

        // Section: Dragon vs Tiger Rigging & Switch
        if (showCoreCard("Dragon vs Tiger ड्रैगन टाइगर")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🐉 DRAGON VS TIGER (FAST TABLE)", fontWeight = FontWeight.Black, color = NeonRed, fontSize = 14.sp)
                        Switch(
                            checked = config.isDragonTigerEnabled,
                            onCheckedChange = { repository.toggleNewGame("dragonTiger", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonRed)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Dragon vs Tiger Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val dtMode = config.dragonTigerOutcomeMode.ifBlank { if (config.dragonTigerPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setDragonTigerOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Dragon Tiger: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (dtMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (dtMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (dtMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setDragonTigerOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Dragon Tiger: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (dtMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (dtMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (dtMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setDragonTigerOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Dragon Tiger: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (dtMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (dtMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Force Winner Override:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { repository.setDragonTigerOverride(DragonTigerChoice.DRAGON) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.dragonTigerOverride == DragonTigerChoice.DRAGON) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force Dragon", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setDragonTigerOverride(DragonTigerChoice.TIGER) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.dragonTigerOverride == DragonTigerChoice.TIGER) GoldPrimary else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force Tiger", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setDragonTigerOverride(null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.dragonTigerOverride == null) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Fair RNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section: Car Racing Rigging & Switch
        if (showCoreCard("Speed Car Racing Roulette कार रेसिंग")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(RoyalBlue, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏎️ SPEED CAR RACING ROULETTE", fontWeight = FontWeight.Black, color = RoyalBlue, fontSize = 14.sp)
                        Switch(
                            checked = config.isCarRacingEnabled,
                            onCheckedChange = { repository.toggleNewGame("carRacing", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = RoyalBlue)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Car Racing Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val carMode = config.carRacingOutcomeMode.ifBlank { if (config.carRacingPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setCarRacingOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Car Racing: YES (High Race Win)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (carMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (carMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (carMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setCarRacingOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Car Racing: NO (Early Crash)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (carMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (carMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (carMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setCarRacingOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Car Racing: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (carMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (carMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Select Guaranteed Winner Car:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    CarBrand.values().forEach { car ->
                        val isSelected = config.carRacingOverride == car
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(car.colorHex).copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { repository.setCarRacingOverride(car) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = isSelected, onClick = { repository.setCarRacingOverride(car) })
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(car.brandName, color = Color(car.colorHex), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Text("${car.multiplier.toInt()}X", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = { repository.setCarRacingOverride(null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Text("Reset to Fair Unbiased Race", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        // Section: Cricket Betting Rigging & Switch
        if (showCoreCard("Live Cricket Betting क्रिकेट")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏏 LIVE CRICKET BETTING (BALL-BY-BALL)", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 14.sp)
                        Switch(
                            checked = config.isCricketBettingEnabled,
                            onCheckedChange = { repository.toggleNewGame("cricket", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Cricket Ball Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val cricMode = config.cricketOutcomeMode.ifBlank { if (config.cricketPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setCricketOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Cricket: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (cricMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cricMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setCricketOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Cricket: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (cricMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cricMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setCricketOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Cricket: FAIR Delivery", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cricMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (cricMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Force Next Delivery Ball Outcome:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { repository.setCricketBallOverride(CricketBallOutcome.SIX) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.SIX) NeonGreen else DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force 6", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setCricketBallOverride(CricketBallOutcome.FOUR) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.FOUR) GoldPrimary else DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force 4", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setCricketBallOverride(CricketBallOutcome.WICKET) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == CricketBallOutcome.WICKET) NeonRed else DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Wicket", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setCricketBallOverride(null) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.cricketBallOverride == null) RoyalBlue else DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Fair", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Section: Big vs Small (Wingo) Rigging & Switch
        if (showCoreCard("Big vs Small Wingo बड़ा छोटा")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎲 BIG vs SMALL (WINGO बड़ा / छोटा)", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 14.sp)
                        Switch(
                            checked = config.isBigSmallEnabled,
                            onCheckedChange = { repository.toggleNewGame("bigSmall", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Big / Small Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val bsMode = config.bigSmallOutcomeMode.ifBlank { if (config.bigSmallPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setBigSmallOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Big Small: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (bsMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (bsMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (bsMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setBigSmallOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Big Small: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (bsMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (bsMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (bsMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setBigSmallOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Big Small: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (bsMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (bsMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Force Outcome (बड़ा / छोटा रिग करें):", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { repository.setBigSmallOverride(BigSmallChoice.BIG, null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.bigSmallOverride == BigSmallChoice.BIG) GoldPrimary else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force BIG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setBigSmallOverride(BigSmallChoice.SMALL, null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.bigSmallOverride == BigSmallChoice.SMALL) Color(0xFF00B0FF) else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Force SMALL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { repository.setBigSmallOverride(null, null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.bigSmallOverride == null && config.bigSmallNumberOverride == null) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Fair RNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Force Exact Number (0 - 9):", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (0..9).forEach { num ->
                            val isSel = config.bigSmallNumberOverride == num
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(if (isSel) GoldPrimary else DarkSurfaceVariant, CircleShape)
                                    .clickable { repository.setBigSmallOverride(null, num) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = num.toString(),
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: 51CLUB Lucky Spin Wheel Rigging & Switch
        if (showCoreCard("51CLUB Lucky Spin लकी स्पिन व्हील")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎡 51CLUB LUCKY SPIN (लकी स्पिन व्हील)", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 14.sp)
                        Switch(
                            checked = config.isSpinEnabled,
                            onCheckedChange = { repository.toggleNewGame("spin", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Spin Wheel Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val spinMode = config.spinOutcomeMode.ifBlank { if (config.spinPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setSpinOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Lucky Spin: YES (10x JACKPOT)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (spinMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (spinMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (spinMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setSpinOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Lucky Spin: NO (0x Try Again)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (spinMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (spinMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (spinMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setSpinOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Lucky Spin: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (spinMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (spinMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // Section: Ludo 1v1 Master Switch & 3-Way Outcome Control
        if (showCoreCard("Ludo 1v1 लूडो")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFF9100), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎲 LUDO 1v1 CHAMPION (लूडो कंट्रोल)", fontWeight = FontWeight.Black, color = Color(0xFFFF9100), fontSize = 14.sp)
                        Switch(
                            checked = config.isLudoEnabled,
                            onCheckedChange = { repository.toggleNewGame("ludo", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF9100))
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("लूडो 1v1 विजेता (अधिक डिटेल्स ऊपर 'Ludo Control' टैब में भी हैं):", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setLudoRigMode(LudoRigMode.PLAYER_WIN)
                                Toast.makeText(context, "✅ Ludo: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.ludoRigMode == LudoRigMode.PLAYER_WIN) NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (config.ludoRigMode == LudoRigMode.PLAYER_WIN) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (config.ludoRigMode == LudoRigMode.PLAYER_WIN) DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setLudoRigMode(LudoRigMode.BOT_WIN)
                                Toast.makeText(context, "❌ Ludo: NO (Bot जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.ludoRigMode == LudoRigMode.BOT_WIN || config.ludoRigMode == LudoRigMode.FORCE_BOT_SIX) NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (config.ludoRigMode == LudoRigMode.BOT_WIN || config.ludoRigMode == LudoRigMode.FORCE_BOT_SIX) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (config.ludoRigMode == LudoRigMode.BOT_WIN || config.ludoRigMode == LudoRigMode.FORCE_BOT_SIX) Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setLudoRigMode(LudoRigMode.FAIR)
                                Toast.makeText(context, "⚖️ Ludo: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (config.ludoRigMode == LudoRigMode.FAIR) RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (config.ludoRigMode == LudoRigMode.FAIR) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // ==========================================
        // 9 NEW GAMES CONTROLS SECTION (खिलाड़ी जीतेगा YES या हारेगा NO)
        // ==========================================

        // 1. LUCKY FRUITS SLOT CONTROL
        if (showCoreCard("1 WinZO Fruit Chop Fruits Slot फल काटो फ्रूट्स")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFF3D00), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🍉 1. WINZO FRUIT CHOP (फल काटो) - 2X डबल पेआउट", fontWeight = FontWeight.Black, color = Color(0xFFFF3D00), fontSize = 14.sp)
                        Switch(
                            checked = config.isFruitsEnabled,
                            onCheckedChange = { repository.toggleNewGame("fruits", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF3D00))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Player Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val fMode = config.fruitsOutcomeMode
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setFruitsPlayerWins(true)
                                Toast.makeText(context, "✅ WinZO Fruit Chop: YES (खिलाड़ी जीतेगा - 2X)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fMode == "JACKPOT_777" || fMode == "WATERMELON") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fMode == "JACKPOT_777" || fMode == "WATERMELON") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅ 2X", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (fMode == "JACKPOT_777" || fMode == "WATERMELON") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setFruitsPlayerWins(false)
                                Toast.makeText(context, "❌ WinZO Fruit Chop: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fMode == "FORCE_LOSS") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fMode == "FORCE_LOSS") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (fMode == "FORCE_LOSS") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setFruitsOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ WinZO Fruit Chop: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("💡 नियम: जीतने पर खिलाड़ी को दांव का ठीक 2 गुना (जैसे ₹20 का ₹40) मिलेगा। हाई मल्टीप्लायर हटा दिए गए हैं।", color = TextSecondary, fontSize = 11.sp)
                }
            }
        }

        // 2. GOLDEN EAGLE SOAR CONTROL
        if (showCoreCard("2 Golden Eagle Soar ईगल")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFFD700), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🦅 2. GOLDEN EAGLE SOAR", fontWeight = FontWeight.Black, color = Color(0xFFFFD700), fontSize = 14.sp)
                        Switch(
                            checked = config.isEagleEnabled,
                            onCheckedChange = { repository.toggleNewGame("eagle", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Eagle Soar Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val eagleMode = config.eagleRigMode
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setEaglePlayerWins(true)
                                Toast.makeText(context, "✅ Eagle: YES (15x उड़ाई)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (eagleMode == "HIGH_FLY") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (eagleMode == "HIGH_FLY") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (eagleMode == "HIGH_FLY") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setEaglePlayerWins(false)
                                Toast.makeText(context, "❌ Eagle: NO (1.1x क्रैश)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (eagleMode == "EARLY_CRASH") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (eagleMode == "EARLY_CRASH") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (eagleMode == "EARLY_CRASH") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setEagleCrashTarget(0.0, "FAIR")
                                Toast.makeText(context, "⚖️ Eagle: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (eagleMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (eagleMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 3. CHICKEN ROAD (CHICKEN ROLL) CONTROL
        if (showCoreCard("3 Chicken Road Roll मुर्गा")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFF9100), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🐔 3. CHICKEN ROAD (मुर्गा सड़क पार)", fontWeight = FontWeight.Black, color = Color(0xFFFF9100), fontSize = 14.sp)
                        Switch(
                            checked = config.isChickenRoadEnabled,
                            onCheckedChange = { repository.toggleNewGame("chickenRoad", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF9100))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Chicken Cross Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val chickenMode = config.chickenRoadOutcomeMode.ifBlank { if (config.chickenRoadPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setChickenRoadOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Chicken: YES (5 लेन सुरक्षित)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (chickenMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (chickenMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (chickenMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setChickenRoadOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Chicken: NO (लेन 1 कार टक्कर)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (chickenMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (chickenMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (chickenMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setChickenRoadOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Chicken: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (chickenMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (chickenMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 4. MINES PRO CONTROL
        if (showCoreCard("4 Mines Pro Grid माइंड्स")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("💎 4. MINES PRO (5X5 GRID)", fontWeight = FontWeight.Black, color = Color(0xFF00E5FF), fontSize = 14.sp)
                        Switch(
                            checked = config.isMinesEnabled,
                            onCheckedChange = { repository.toggleNewGame("mines", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00E5FF))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Mines Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val minesMode = config.minesRigMode
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setMinesPlayerWins(true)
                                Toast.makeText(context, "✅ Mines: YES (सभी डायमंड्स सुरक्षित)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (minesMode == "ALWAYS_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (minesMode == "ALWAYS_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (minesMode == "ALWAYS_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMinesPlayerWins(false)
                                Toast.makeText(context, "❌ Mines: NO (तुरंत बम ब्लास्ट)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (minesMode == "EARLY_BOMB") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (minesMode == "EARLY_BOMB") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (minesMode == "EARLY_BOMB") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMinesRigMode("FAIR")
                                Toast.makeText(context, "⚖️ Mines: FAIR Board", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (minesMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (minesMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 5. BALLOON GAME CONTROL
        if (showCoreCard("5 Smartsoft Balloon गुब्बारा")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFFEB3B), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎈 5. SMARTSOFT BALLOON (गुब्बारा गेम)", fontWeight = FontWeight.Black, color = Color(0xFFFFEB3B), fontSize = 14.sp)
                        Switch(
                            checked = config.isBalloonEnabled,
                            onCheckedChange = { repository.toggleNewGame("balloon", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFEB3B))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Balloon Pop Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val balMode = config.balloonOutcomeMode.ifBlank { if (config.balloonPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setBalloonOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Balloon: YES (12x फूलेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (balMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (balMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (balMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setBalloonOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Balloon: NO (1.1x पर फूटेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (balMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (balMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (balMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setBalloonOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Balloon: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (balMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (balMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 6. FORTUNE CATCH CLAW CONTROL
        if (showCoreCard("6 Fortune Catch Claw फॉर्च्यून")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFFD700), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🦾 6. FORTUNE CATCH CLAW", fontWeight = FontWeight.Black, color = Color(0xFFFFD700), fontSize = 14.sp)
                        Switch(
                            checked = config.isFortuneCatchEnabled,
                            onCheckedChange = { repository.toggleNewGame("fortuneCatch", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFFD700))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Claw Grab Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val fcMode = config.fortuneCatchOutcomeMode.ifBlank { if (config.fortuneCatchPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setFortuneCatchOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Fortune: YES (10x खजाना)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fcMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fcMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (fcMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setFortuneCatchOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Fortune: NO (खाली पंजा 0x)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fcMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fcMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (fcMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setFortuneCatchOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Fortune: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (fcMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (fcMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 7. ROLLX SPIN & WIN CONTROL (1.5 - 1.8 - 2.0 - 2.5 - 0.5 - 8 - 0)
        if (showCoreCard("7 Rollx Rolex Spin Win रोलेक्स")) item {
            RolexSpinAdminCard(
                isEnabled = config.isRollxSpinEnabled,
                playerWins = config.rollxSpinPlayerWins,
                selectedSector = config.rollxSpinWinningSector,
                onToggleEnabled = { repository.toggleNewGame("rollxSpin", it) },
                onSetWin = { wins ->
                    repository.setRollxSpinPlayerWins(wins)
                    Toast.makeText(
                        context,
                        if (wins) "✅ Rolex: YES (खिलाड़ी जीतेगा)" else "❌ Rolex: NO (खिलाड़ी हारेगा - 0X)",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onSelectSector = { sectorId, label ->
                    repository.setRollxWinningSector(sectorId)
                    Toast.makeText(context, "👑 Rolex Set: $label", Toast.LENGTH_SHORT).show()
                },
                outcomeMode = config.rollxSpinOutcomeMode,
                onSelectMode = { mode ->
                    repository.setRollxSpinOutcomeMode(mode)
                    Toast.makeText(context, "👑 Rolex: $mode", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // 8. MULTI HOT 5 SLOT CONTROL
        if (showCoreCard("8 Multi Hot 5 Slot मल्टी हॉट")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFFF3D00), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🔥 8. MULTI HOT 5 SLOT", fontWeight = FontWeight.Black, color = Color(0xFFFF3D00), fontSize = 14.sp)
                        Switch(
                            checked = config.isMultiHot5Enabled,
                            onCheckedChange = { repository.toggleNewGame("multiHot5", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF3D00))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (5-Reel Slot Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val hot5Mode = config.multiHot5Mode
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setMultiHot5PlayerWins(true)
                                Toast.makeText(context, "✅ Multi Hot 5: YES (150x)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (hot5Mode == "WIN_ALL_5") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (hot5Mode == "WIN_ALL_5") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (hot5Mode == "WIN_ALL_5") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMultiHot5PlayerWins(false)
                                Toast.makeText(context, "❌ Multi Hot 5: NO (Force Loss)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (hot5Mode == "FORCE_LOSS") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (hot5Mode == "FORCE_LOSS") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (hot5Mode == "FORCE_LOSS") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMultiHot5Mode("FAIR")
                                Toast.makeText(context, "⚖️ Multi Hot 5: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (hot5Mode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (hot5Mode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 9. MINE ISLAND CONTROL
        if (showCoreCard("9 Mine Island Adventure माइन आइलैंड")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFF00E676), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏝️ 9. MINE ISLAND ADVENTURE", fontWeight = FontWeight.Black, color = Color(0xFF00E676), fontSize = 14.sp)
                        Switch(
                            checked = config.isMineIslandEnabled,
                            onCheckedChange = { repository.toggleNewGame("mineIsland", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00E676))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Island Hop Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val islandMode = config.mineIslandOutcomeMode.ifBlank { if (config.mineIslandPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setMineIslandOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Island: YES (100x समिट)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (islandMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (islandMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (islandMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMineIslandOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Island: NO (TNT ब्लास्ट)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (islandMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (islandMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (islandMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setMineIslandOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Island: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (islandMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (islandMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Safe Stones Limit (1 to 10):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items((1..10).toList()) { step ->
                            val sel = config.mineIslandSafeIslands == step
                            Surface(
                                color = if (sel) Color(0xFF00E676) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    repository.setMineIslandSafeIslands(step)
                                    Toast.makeText(context, "🏝️ Safe Stones: $step", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(
                                    text = "$step",
                                    color = if (sel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10. LIVE CASINO SUITE CONTROL
        if (showCoreCard("10 Live Casino Suite लाइव कसीनो")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(Color(0xFFE91E63), DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎰 10. LIVE CASINO SUITE (लाइव कसीनो)", fontWeight = FontWeight.Black, color = Color(0xFFE91E63), fontSize = 14.sp)
                        Switch(
                            checked = config.isLiveCasinoEnabled,
                            onCheckedChange = { repository.toggleNewGame("liveCasino", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFE91E63))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Live Casino Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val lcMode = config.liveCasinoOutcomeMode.ifBlank { if (config.liveCasinoPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Live Casino: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (lcMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (lcMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (lcMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Live Casino: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (lcMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (lcMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (lcMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Live Casino: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (lcMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                            border = if (lcMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 11. COLOR PREDICTION (PARITY) SWITCH & CONTROL
        if (showCoreCard("11 Color Prediction Parity")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🎨 11. COLOR PREDICTION (PARITY)", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 14.sp)
                        Switch(
                            checked = config.isColorParityEnabled,
                            onCheckedChange = { repository.toggleNewGame("colorParity", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val cpMode = config.colorParityOutcomeMode.ifBlank { if (config.colorParityPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setColorParityOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Color Parity: YES (खिलाड़ी जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cpMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (cpMode == "PLAYER_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES ✅", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cpMode == "PLAYER_WIN") DarkBackground else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setColorParityOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Color Parity: NO (खिलाड़ी हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cpMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (cpMode == "HOUSE_WIN") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO ❌", fontWeight = FontWeight.Black, fontSize = 11.sp, color = if (cpMode == "HOUSE_WIN") Color.White else TextPrimary)
                        }
                        Button(
                            onClick = {
                                repository.setColorParityOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Color Parity: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (cpMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.weight(1f).height(44.dp),
                            border = if (cpMode == "FAIR") BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("FAIR ⚖️", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Color.White)
                        }
                    }
                }
            }
        }

        // 12. FANTASY CRICKET PRO SWITCH
        if (showCoreCard("12 Fantasy Cricket Pro")) item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(RoyalBlue, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏆 12. FANTASY CRICKET PRO ON/OFF", fontWeight = FontWeight.Black, color = RoyalBlue, fontSize = 14.sp)
                    Switch(
                        checked = config.isFantasyEnabled,
                        onCheckedChange = { repository.toggleNewGame("fantasy", it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = RoyalBlue)
                    )
                }
            }
        }

    }
}

// =============================================================================
// TAB: DEPOSIT LIMITS & BALANCE MANAGEMENT (कम / ज्यादा)
// =============================================================================
@Composable
fun DepositLimitsControlTab(
    repository: GameRepository,
    config: AdminConfig,
    users: List<User>
) {
    val context = LocalContext.current
    var minDepositText by remember(config.minDepositAmount) { mutableStateOf(config.minDepositAmount.toInt().toString()) }
    var maxDepositText by remember(config.maxDepositAmount) { mutableStateOf(config.maxDepositAmount.toInt().toString()) }
    var minWithdrawText by remember(config.minWithdrawalAmount) { mutableStateOf(config.minWithdrawalAmount.toInt().toString()) }

    var showAdjustDialog by remember { mutableStateOf(false) }
    var adjustTargetUser by remember { mutableStateOf<User?>(null) }
    var adjustIsAdd by remember { mutableStateOf(true) }
    var adjustAmountText by remember { mutableStateOf("500") }
    var adjustWalletType by remember { mutableStateOf("DEPOSIT") }
    var adjustRemarkText by remember { mutableStateOf("") }
    var balanceSearchQuery by remember { mutableStateOf("") }
    var isRefreshingBalanceUsers by remember { mutableStateOf(false) }

    val sortedBalanceUsers = remember(users, balanceSearchQuery) {
        val dummyMobiles = setOf("9876543210", "9823001122", "9711883344")
        val filtered = if (balanceSearchQuery.isBlank()) users else users.filter {
            it.name.contains(balanceSearchQuery, ignoreCase = true) ||
                it.mobileNumber.contains(balanceSearchQuery) ||
                it.id.contains(balanceSearchQuery, ignoreCase = true)
        }
        filtered.sortedWith(
            compareByDescending<User> { it.wallet.totalBalance > 0.0 }
                .thenByDescending { it.wallet.totalBalance }
                .thenBy { it.mobileNumber in dummyMobiles }
                .thenBy { it.name.lowercase() }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Global Deposit & Withdrawal Limits Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DEPOSIT & WITHDRAWAL LIMITS (कम / ज्यादा लिमिट)",
                            fontWeight = FontWeight.Black,
                            color = GoldLight,
                            fontSize = 14.sp
                        )
                        Surface(
                            color = NeonGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Min Dep: ₹${config.minDepositAmount.toInt()} | Min With: ₹${config.minWithdrawalAmount.toInt()}",
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = minDepositText,
                            onValueChange = { minDepositText = it },
                            label = { Text("Min Deposit (कम से कम)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = maxDepositText,
                            onValueChange = { maxDepositText = it },
                            label = { Text("Max Deposit (ज्यादा से ज्यादा)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Quick Chips for Min Deposit
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(50, 100, 200, 500).forEach { amt ->
                            Surface(
                                color = if (minDepositText == amt.toString()) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clickable { minDepositText = amt.toString() }
                                    .padding(1.dp)
                            ) {
                                Text(
                                    text = "Min ₹$amt",
                                    color = if (minDepositText == amt.toString()) DarkBackground else TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = minWithdrawText,
                        onValueChange = { minWithdrawText = it },
                        label = { Text("Min Withdrawal Limit (कम से कम निकासी)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Quick Chips for Min Withdrawal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(100, 200, 300, 500, 1000).forEach { amt ->
                            Surface(
                                color = if (minWithdrawText == amt.toString()) NeonGreen else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clickable { minWithdrawText = amt.toString() }
                                    .padding(1.dp)
                            ) {
                                Text(
                                    text = "Min With ₹$amt",
                                    color = if (minWithdrawText == amt.toString()) DarkBackground else TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val minDep = minDepositText.toDoubleOrNull() ?: 100.0
                            val maxDep = maxDepositText.toDoubleOrNull() ?: 50000.0
                            val minWith = minWithdrawText.toDoubleOrNull() ?: 100.0
                            repository.updateDepositAndWithdrawalLimits(minDep, maxDep, minWith)
                            minDepositText = minDep.toInt().toString()
                            maxDepositText = maxDep.toInt().toString()
                            minWithdrawText = minWith.toInt().toString()
                            Toast.makeText(context, "✅ लिमिट्स तुरंत अपडेट: Min Dep ₹${minDep.toInt()} | Min With ₹${minWith.toInt()}", Toast.LENGTH_LONG).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE DEPOSIT & WITHDRAWAL LIMITS", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Section: 3 Merchant UPI IDs + Auto-Rotate Payment Gateway
        item {
            AdminThreeUpiGatewayCard(repository = repository, config = config)
        }

        // Section: Instant User Balance Add / Deduct (कम / ज्यादा करना)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2433)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "💰 USER WALLET BALANCE (${sortedBalanceUsers.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    fontSize = 14.sp
                                )
                            )
                            Text(
                                text = "किसी भी यूजर के वॉलेट में मनचाहा पैसा जोड़ें (+) या काटें (-)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        OutlinedButton(
                            enabled = !isRefreshingBalanceUsers,
                            onClick = {
                                isRefreshingBalanceUsers = true
                                repository.forceSyncAllUsersFromCloud { _, msg ->
                                    isRefreshingBalanceUsers = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = NeonGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRefreshingBalanceUsers) "SYNCING..." else "REFRESH LIVE",
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = balanceSearchQuery,
                        onValueChange = { balanceSearchQuery = it },
                        placeholder = { Text("मोबाइल नंबर / नाम / ID से खोजें...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                        trailingIcon = {
                            if (balanceSearchQuery.isNotBlank()) {
                                IconButton(onClick = { balanceSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        items(sortedBalanceUsers, key = { it.mobileNumber }) { user ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.3f)))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(user.name, fontWeight = FontWeight.Black, color = TextPrimary, fontSize = 14.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(color = DarkCardSurface, shape = RoundedCornerShape(4.dp)) {
                                    Text(user.id, color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            Text("+91 ${user.mobileNumber}", color = TextSecondary, fontSize = 11.sp)
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total: ₹${String.format("%.2f", user.wallet.totalBalance)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text("Dep: ₹${user.wallet.depositBalance.toInt()} | Profit: ₹${user.wallet.winningsBalance.toInt()}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // PRIMARY ADD, DEDUCT & DEDUCT WINNINGS BUTTONS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // ADD BALANCE BUTTON
                        Button(
                            onClick = {
                                adjustTargetUser = user
                                adjustIsAdd = true
                                adjustAmountText = "500"
                                adjustWalletType = "DEPOSIT"
                                showAdjustDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("ADD (+)", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }

                        // DEDUCT BALANCE BUTTON
                        Button(
                            onClick = {
                                adjustTargetUser = user
                                adjustIsAdd = false
                                adjustAmountText = "500"
                                adjustWalletType = "DEPOSIT"
                                showAdjustDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(42.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("DEDUCT (-)", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }

                        // DEDUCT PROFIT / WITHDRAWABLE BUTTON
                        Button(
                            onClick = {
                                adjustTargetUser = user
                                adjustIsAdd = false
                                adjustAmountText = "100"
                                adjustWalletType = "WINNINGS"
                                showAdjustDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1.1f).height(42.dp)
                        ) {
                            Text("PROFIT CUT", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, softWrap = false)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick 1-Tap Chips (FlowRow prevents horizontal squishing/clipping)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(100.0, 500.0).forEach { amt ->
                            Surface(
                                color = NeonGreen.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, true, "DEPOSIT", "Admin Quick +₹${amt.toInt()}")
                                    Toast.makeText(context, "+₹${amt.toInt()} added to ${user.name}", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("+₹${amt.toInt()} Dep", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }

                        listOf(100.0, 500.0).forEach { amt ->
                            Surface(
                                color = NeonRed.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, false, "DEPOSIT", "Admin Quick -₹${amt.toInt()}")
                                    Toast.makeText(context, "-₹${amt.toInt()} deducted from ${user.name}", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("-₹${amt.toInt()} Dep", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }

                        listOf(50.0, 100.0, 500.0).forEach { amt ->
                            Surface(
                                color = Color(0xFFFF9100).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Color(0xFFFF9100).copy(alpha = 0.4f)),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, false, "WINNINGS", "Admin Quick -₹${amt.toInt()} Withdrawable Profit")
                                    Toast.makeText(context, "-₹${amt.toInt()} प्रॉफिट बैलेंस कट गया (${user.name})", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("-₹${amt.toInt()} Profit ✂️", color = Color(0xFFFF9100), fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog: Add / Deduct Balance
    if (showAdjustDialog && adjustTargetUser != null) {
        val target = adjustTargetUser!!
        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (adjustIsAdd) Icons.Default.AddCircle else Icons.Default.RemoveCircle,
                        contentDescription = null,
                        tint = if (adjustIsAdd) NeonGreen else NeonRed
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (adjustIsAdd) "ADD BALANCE (बैलेंस जोड़ें)" else "DEDUCT BALANCE (बैलेंस काटें)",
                        color = if (adjustIsAdd) NeonGreen else NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // User summary card
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${target.name} (${target.id})", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Text("+91 ${target.mobileNumber}", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Total: ₹${String.format("%.2f", target.wallet.totalBalance)} | Dep: ₹${target.wallet.depositBalance.toInt()} | Win: ₹${target.wallet.winningsBalance.toInt()}",
                                color = TextGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Switch Add vs Deduct
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { adjustIsAdd = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adjustIsAdd) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ ADD MONEY", color = if (adjustIsAdd) DarkBackground else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Button(
                            onClick = { adjustIsAdd = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!adjustIsAdd) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("- DEDUCT MONEY", color = if (!adjustIsAdd) Color.White else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Wallet Type selector
                    Text("Target Wallet:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("DEPOSIT" to "Deposit", "WINNINGS" to "Withdrawable", "BONUS" to "Bonus").forEach { (typeKey, typeLabel) ->
                            val isSel = adjustWalletType == typeKey
                            Surface(
                                color = if (isSel) GoldPrimary else DarkSurfaceVariant,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clickable { adjustWalletType = typeKey }
                                    .weight(1f)
                            ) {
                                Text(
                                    text = typeLabel,
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Custom Amount Field
                    OutlinedTextField(
                        value = adjustAmountText,
                        onValueChange = { adjustAmountText = it },
                        label = { Text("Amount (₹)") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = if (adjustIsAdd) NeonGreen else NeonRed),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("100", "500", "1000", "2000", "5000").forEach { preset ->
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clickable { adjustAmountText = preset }
                                    .weight(1f)
                            ) {
                                Text(
                                    text = "₹$preset",
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = adjustRemarkText,
                        onValueChange = { adjustRemarkText = it },
                        label = { Text("Remark / Reason (Optional)") },
                        placeholder = { Text("e.g. Manual recharge, Penalty, Bonus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = adjustAmountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            val res = repository.adminAdjustBalance(
                                userIdOrMobile = target.mobileNumber,
                                amount = amt,
                                isAdd = adjustIsAdd,
                                walletType = adjustWalletType,
                                remark = adjustRemarkText
                            )
                            if (res.isSuccess) {
                                Toast.makeText(context, "${if (adjustIsAdd) "+₹" else "-₹"}${amt.toInt()} updated for ${target.name}!", Toast.LENGTH_SHORT).show()
                                showAdjustDialog = false
                            } else {
                                Toast.makeText(context, "Error: ${res.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (adjustIsAdd) NeonGreen else NeonRed)
                ) {
                    Text(
                        text = if (adjustIsAdd) "CONFIRM ADD (+₹${adjustAmountText})" else "CONFIRM DEDUCT (-₹${adjustAmountText})",
                        color = if (adjustIsAdd) DarkBackground else Color.White,
                        fontWeight = FontWeight.Black
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustDialog = false }) {
                    Text("CANCEL", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }
}

// =============================================================================
// TAB: LIVE AI BOT & USER CHATS (View photos, PDFs & send Admin Reply)
// =============================================================================
@Composable
fun LiveSupportChatsTab(
    repository: GameRepository,
    messages: List<SupportChatMessage>
) {
    val context = LocalContext.current
    var selectedUserMobile by remember { mutableStateOf<String?>(null) }
    var adminReplyText by remember { mutableStateOf("") }
    var zoomChatImageUri by remember { mutableStateOf<String?>(null) }

    val userList = remember(messages) {
        messages.map { it.userMobile }.distinct().filter { it.isNotBlank() }
    }

    if (userList.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("💬", fontSize = 36.sp)
                    Text(
                        text = "LIVE BOT & CUSTOMER CHATS",
                        style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "जैसे ही कोई यूजर AI बॉट या कस्टमर सपोर्ट में मैसेज करेगा, उसका मैसेज और स्क्रीनशॉट यहाँ तुरंत रियल-टाइम दिखेगा। आप यहाँ से डायरेक्ट रिप्लाई भी कर सकते हैं!",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Left column: Users list who chatted
        Column(
            modifier = Modifier
                .width(130.dp)
                .fillMaxHeight()
                .background(DarkSurfaceVariant)
                .padding(8.dp)
        ) {
            Text("PLAYERS (${userList.size})", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(userList) { mobile ->
                    val isSelected = selectedUserMobile == mobile
                    Surface(
                        color = if (isSelected) GoldPrimary else DarkSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedUserMobile = mobile }
                    ) {
                        Text(
                            text = "+91 $mobile",
                            color = if (isSelected) DarkBackground else TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }
            }
        }

        // Right column: Chat conversation and Admin reply box
        val currentMobile = selectedUserMobile ?: userList.firstOrNull() ?: ""
        val chatForUser = messages.filter { it.userMobile == currentMobile }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(10.dp)
        ) {
            Text(
                text = if (currentMobile.isNotBlank()) "Chat with: +91 $currentMobile" else "Select a player from left",
                fontWeight = FontWeight.Bold,
                color = TextGold,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Conversation feed
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(chatForUser) { msg ->
                    val isPlayer = msg.sender == "user"
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isPlayer) DarkSurface else Color(0xFF1B2E1E)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isPlayer) "👤 Player (${msg.userName})" else "🤖 ${msg.userName}",
                                    color = if (isPlayer) GoldPrimary else NeonGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(msg.timestamp)),
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }

                            // Show attached photo
                            if (msg.attachmentType == ChatAttachmentType.PHOTO && msg.attachmentUri.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                val bmp = remember(msg.attachmentUri) {
                                    if (msg.attachmentUri.startsWith("data:image") || msg.attachmentUri.length > 200) {
                                        ImageUtils.base64ToBitmap(msg.attachmentUri)
                                    } else null
                                }
                                Surface(
                                    color = Color.Black,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { zoomChatImageUri = msg.attachmentUri }
                                ) {
                                    Column(modifier = Modifier.padding(6.dp)) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "User Attachment",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(160.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        } else {
                                            AsyncImage(
                                                model = msg.attachmentUri,
                                                contentDescription = "User Attachment",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(160.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "🔍 बड़ा देखने के लिए टैप करें (Tap to Zoom)",
                                            color = GoldLight,
                                            fontSize = 10.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            // Show attached PDF
                            if (msg.attachmentType == ChatAttachmentType.PDF) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = NeonRed, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(msg.attachmentFileName.ifBlank { "Document.pdf" }, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (msg.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(msg.text, color = TextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Admin Reply Field
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = adminReplyText,
                    onValueChange = { adminReplyText = it },
                    placeholder = { Text("Reply directly to player...", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = {
                        if (currentMobile.isNotBlank() && adminReplyText.isNotBlank()) {
                            repository.sendAdminReply(currentMobile, adminReplyText)
                            Toast.makeText(context, "Reply sent to +91 $currentMobile", Toast.LENGTH_SHORT).show()
                            adminReplyText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Reply", color = DarkBackground, fontWeight = FontWeight.Black)
                }
            }
        }
    }

    // Full-Screen Zoom Dialog for Chat Photos
    if (zoomChatImageUri != null) {
        val zoomBmp = remember(zoomChatImageUri) {
            val u = zoomChatImageUri ?: ""
            if (u.startsWith("data:image") || u.length > 200) {
                ImageUtils.base64ToBitmap(u)
            } else null
        }
        AlertDialog(
            onDismissRequest = { zoomChatImageUri = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📸", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CHAT PHOTO PREVIEW", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .background(Color.Black, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (zoomBmp != null) {
                        Image(
                            bitmap = zoomBmp.asImageBitmap(),
                            contentDescription = "Zoomed Chat Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = zoomChatImageUri,
                            contentDescription = "Zoomed Chat Photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { zoomChatImageUri = null },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("CLOSE", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = DarkSurface
        )
    }
}

// =============================================================================
// TAB 1: AVIATOR CONTROL
// =============================================================================
// =============================================================================
// TAB 1: AVIATOR CONTROL & MULTI-COMPANY SUITE
// =============================================================================
@Composable
fun AviatorControlTab(
    repository: GameRepository,
    config: AdminConfig,
    state: AviatorState
) {
    val context = LocalContext.current
    val liveBets by repository.liveAviatorBets.collectAsState()
    val crashHistory by repository.crashHistory.collectAsState()
    val providerHistories by repository.providerCrashHistories.collectAsState()
    val providerPublicStates by repository.providerPublicStates.collectAsState()
    val cycleStep by repository.aviator3Crash1HighStep.collectAsState()
    var fixedCrashInput by remember(config.fixedNextCrashValue) {
        mutableStateOf(config.fixedNextCrashValue.toString())
    }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val activeRuleLabel = when {
        config.autoKillPlayer -> "🎯 PLAYER HARANA MODE ON (पैसा लगाते ही 1.01x पर क्रैश + कैशआउट ब्लॉक)"
        config.aviatorOutcomeMode == "PLAYER_WIN" -> "✅ YES MODE (खिलाड़ी जीतेगा - 12x–25x हाई फ्लाई)"
        config.aviatorOutcomeMode == "HOUSE_WIN" -> "❌ NO MODE (खिलाड़ी हारेगा - 1.10x क्रैश)"
        config.providerCrashOverrides[config.selectedAviatorProvider.id] != null ->
            "🏢 ${config.selectedAviatorProvider.brandName}: ${config.providerCrashOverrides[config.selectedAviatorProvider.id]}x Override"
        config.isAviatorAutoCrashAboveEnabled ->
            "💥 BET LIMIT CRASH: ₹${config.aviatorAutoCrashAboveAmount.toInt()}+ पर ${String.format("%.2f", config.aviatorAutoCrashTargetValue)}x"
        config.crashMode == CrashControlMode.RIGGED_FIXED ->
            "🎯 FIXED MULTIPLIER: ${config.fixedNextCrashValue}x"
        config.crashMode == CrashControlMode.HOUSE_PROFIT -> "🛡️ HOUSE ADVANTAGE PROTECT (1.02x–1.20x)"
        config.crashMode == CrashControlMode.BONUS_BOOST -> "🎁 BONUS BOOST (12x–38x)"
        config.isThreeCrashOneHighPatternEnabled || config.crashMode == CrashControlMode.THREE_CRASH_ONE_HIGH ->
            "🔄 ${config.aviatorCrashPatternCount.coerceIn(1, 10)} CRASH : 1 HIGH PATTERN (Step $cycleStep/${config.aviatorCrashPatternCount.coerceIn(1, 10) + 1})"
        else -> "⚖️ FAIR RTP RNG"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active Aviator Status Banner
        item {
            Surface(
                color = if (config.autoKillPlayer) Color(0xFF2B0B0E) else Color(0xFF101929),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, if (config.autoKillPlayer) NeonRed else GoldPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (config.autoKillPlayer) Icons.Default.GppBad else Icons.Default.FlightTakeoff,
                        contentDescription = null,
                        tint = if (config.autoKillPlayer) NeonRed else GoldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ACTIVE AVIATOR RULE (वर्तमान नियम)",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeRuleLabel,
                            color = if (config.autoKillPlayer) Color(0xFFFF8A80) else GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Section 0: 🎯 PLAYER HARANA MODE (खिलाड़ी को हराने वाला अलग ऑप्शन)
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (config.autoKillPlayer) Color(0xFF280D12) else DarkSurface
                ),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (config.autoKillPlayer) 2.dp else 1.2.dp,
                    brush = Brush.horizontalGradient(listOf(NeonRed, GoldPrimary))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎯 PLAYER HARANA MODE (खिलाड़ी को हराना)",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = if (config.autoKillPlayer) Color(0xFFFF6E6E) else GoldLight
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "इसका मकसद गेम खेलने वाले को हर हाल में हराना है — जब प्लेयर पैसा लगाएगा, प्लेन 1.01x पर क्रैश होगा और कैशआउट काम नहीं करेगा!",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = config.autoKillPlayer,
                            onCheckedChange = { enabled ->
                                repository.setAviatorAutoKill(enabled)
                                feedbackMessage = if (enabled)
                                    "🎯 Player Harana Mode ON (खिलाड़ी 100% हारेगा)"
                                else
                                    "Player Harana Mode OFF"
                                Toast.makeText(
                                    context,
                                    if (enabled) "🎯 खिलाड़ी को हराने वाला ऑप्शन ON!" else "Harana Mode OFF",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NeonRed,
                                checkedTrackColor = NeonRed.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("aviator_harana_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.setAviatorAutoKill(true)
                                feedbackMessage = "🎯 Player Harana Mode ON (1.01x Crash + Cashout Block)"
                                Toast.makeText(context, "🎯 Harana Mode ON: खिलाड़ी हर दांव हारेगा!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.autoKillPlayer) NeonRed else DarkSurfaceVariant
                            ),
                            border = if (config.autoKillPlayer) BorderStroke(2.dp, Color.White) else null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("aviator_harana_on_btn")
                        ) {
                            Text(
                                text = "ON (खिलाड़ी हारेगा 🎯)",
                                color = if (config.autoKillPlayer) Color.White else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                repository.setAviatorAutoKill(false)
                                feedbackMessage = "Player Harana Mode OFF (Custom/Other rules active)"
                                Toast.makeText(context, "Harana Mode OFF किया गया", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!config.autoKillPlayer) NeonGreen else DarkSurfaceVariant
                            ),
                            border = if (!config.autoKillPlayer) BorderStroke(2.dp, Color.White) else null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("aviator_harana_off_btn")
                        ) {
                            Text(
                                text = "OFF (नॉर्मल/कस्टम)",
                                color = if (!config.autoKillPlayer) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Section 0B: Direct Aviator Control (YES / NO / CUSTOM RULES)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "✈️ AVIATOR DIRECT CONTROL (YES / NO / CUSTOM)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = GoldLight)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "सीधा मोड चुनें या नीचे के अलग-अलग नियमों (कंपनी / बेट लिमिट / पैटर्न) के लिए CUSTOM चुनें:",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val isYes = !config.autoKillPlayer && config.aviatorOutcomeMode == "PLAYER_WIN"
                    val isNo = !config.autoKillPlayer && config.aviatorOutcomeMode == "HOUSE_WIN"
                    val isCustom = !config.autoKillPlayer && config.aviatorOutcomeMode == "AUTO"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("PLAYER_WIN")
                                feedbackMessage = "✅ Aviator YES Mode: Player will win high (12x–25x)"
                                Toast.makeText(context, "✅ एविएटर: YES (खिलाड़ी जीतेगा - हाई फ्लाई)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isYes) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("aviator_mode_yes_btn"),
                            border = if (isYes) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                "YES (जीतेगा ✅)",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (isYes) DarkBackground else TextPrimary
                            )
                        }

                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("HOUSE_WIN")
                                feedbackMessage = "❌ Aviator NO Mode: Crashes at 1.10x"
                                Toast.makeText(context, "❌ एविएटर: NO (खिलाड़ी हारेगा - 1.10x क्रैश)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isNo) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("aviator_mode_no_btn"),
                            border = if (isNo) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                "NO (हारेगा ❌)",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (isNo) Color.White else TextPrimary
                            )
                        }

                        Button(
                            onClick = {
                                repository.setAviatorOutcomeMode("AUTO")
                                feedbackMessage = "⚙️ Custom Rules Mode enabled (Separate controls active)"
                                Toast.makeText(context, "⚙️ Custom Rules चालू (सभी अलग नियम सक्रिय)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isCustom) GoldPrimary else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("aviator_mode_custom_btn"),
                            border = if (isCustom) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text(
                                "CUSTOM ⚙️",
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                color = if (isCustom) DarkBackground else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Section 1: Live Engine Monitor & Force Crash (Isolated 65ms Live Multiplier & Telemetry)
        item {
            LiveAviatorMonitorCard(
                repository = repository,
                config = config,
                state = state,
                liveBets = liveBets,
                crashHistory = crashHistory,
                onCrashTriggered = {
                    feedbackMessage = "🚨 तुरंत क्रैश कर दिया गया (CRASH TRIGGERED)!"
                }
            )
        }

        // Section 2: Real Player Live Bets (जो पैसा लगाए एडमिन पैनल में शो करने लगे)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B26)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, GoldPrimary.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val realPlayerBets = liveBets.filter {
                        it.isRealPlayer &&
                        !it.betId.startsWith("TEST_") &&
                        !it.userName.contains("Rahul Verma") &&
                        !it.userName.contains("टेस्ट")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (realPlayerBets.isNotEmpty()) NeonRed else NeonGreen)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "🔴 लाइव रियल खिलाड़ी दांव (LIVE PLAYER BETS)",
                                    fontWeight = FontWeight.Black,
                                    color = GoldLight,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = if (realPlayerBets.isNotEmpty()) "खिलाड़ी के लाइव दांव: ${realPlayerBets.size}" else "कोई सक्रिय दांव नहीं",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Surface(
                            color = if (realPlayerBets.isNotEmpty()) NeonRed.copy(alpha = 0.2f) else DarkCardSurface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (realPlayerBets.isNotEmpty()) NeonRed else DarkBorder)
                        ) {
                            Text(
                                text = if (realPlayerBets.isNotEmpty()) "🔥 ${realPlayerBets.size} LIVE BETS" else "0 ACTIVE",
                                color = if (realPlayerBets.isNotEmpty()) NeonRed else TextMuted,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (realPlayerBets.isEmpty()) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "अभी किसी खिलाड़ी ने दांव नहीं लगाया है। जैसे ही कोई खिलाड़ी गेम में दांव लगाएगा, उसका नाम, मोबाइल और दांव यहाँ तुरंत दिखेगा।",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            realPlayerBets.take(15).forEach { bet ->
                                val isActive = bet.status == "ACTIVE"
                                val isWon = bet.status == "CASHED_OUT"
                                val isReal = bet.isRealPlayer

                                Surface(
                                    color = if (isReal) Color(0xFF241515) else DarkCardSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.5.dp,
                                        if (isReal && isActive) NeonRed
                                        else if (isReal) GoldPrimary
                                        else if (isActive) Color(0xFF2E384D)
                                        else if (isWon) NeonGreen.copy(alpha = 0.5f)
                                        else DarkBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (isReal) {
                                                    Surface(
                                                        color = NeonRed,
                                                        shape = RoundedCornerShape(4.dp),
                                                        modifier = Modifier.padding(end = 6.dp)
                                                    ) {
                                                        Text(
                                                            text = "⭐ REAL",
                                                            color = Color.White,
                                                            fontSize = 8.sp,
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = bet.userName,
                                                    fontWeight = FontWeight.Black,
                                                    color = if (isReal) GoldLight else TextPrimary,
                                                    fontSize = 12.sp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "+91 ${bet.userMobile}",
                                                    color = TextSecondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Surface(
                                                    color = Color(0xFF2B1D3A),
                                                    shape = RoundedCornerShape(4.dp),
                                                    border = BorderStroke(0.8.dp, GoldPrimary.copy(alpha = 0.5f))
                                                ) {
                                                    Text(
                                                        text = bet.gameName,
                                                        color = GoldLight,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "दांव: ₹${bet.amount.toInt()} • ${bet.betDetails}",
                                                    color = if (isReal) TextGold else TextSecondary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Surface(
                                                color = if (isActive) GoldPrimary.copy(alpha = 0.2f)
                                                else if (isWon) NeonGreen.copy(alpha = 0.2f)
                                                else NeonRed.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = when {
                                                        isActive -> "⏳ FLYING (चालू)"
                                                        isWon -> "💰 CASHED OUT (${String.format("%.2f", bet.cashedOutMultiplier ?: 1.0)}x) +₹${bet.winAmount.toInt()}"
                                                        else -> "💥 CRASHED (-₹${bet.amount.toInt()})"
                                                    },
                                                    color = if (isActive) GoldLight else if (isWon) NeonGreen else NeonRed,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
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

        // Section 3: Separate Bet-Limit Crash Rule (₹X से ज्यादा लगाने पर क्रैश)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonRed, GoldPrimary))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("💥", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "बेट लिमिट क्रैश (पैसे लगाने पर तुरंत क्रैश)",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = NeonRed
                                )
                            }
                            Text(
                                text = "निश्चित राशि से ज्यादा दांव लगते ही विमान तय X पर क्रैश होगा",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = config.isAviatorAutoCrashAboveEnabled,
                            onCheckedChange = {
                                repository.setAviatorAutoCrashAbove(it, config.aviatorAutoCrashAboveAmount, config.aviatorAutoCrashTargetValue)
                                Toast.makeText(
                                    context,
                                    if (it) "ऑटो क्रैश चालू: ₹${config.aviatorAutoCrashAboveAmount.toInt()}+ पर ${config.aviatorAutoCrashTargetValue}x" else "ऑटो क्रैश बंद",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonRed, checkedTrackColor = NeonRed.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("aviator_bet_limit_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "क्रैश ट्रिगर राशि (कितने ₹ से ज्यादा लगाने पर क्रैश हो):",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.0, 20.0, 50.0, 100.0, 200.0).forEach { limitAmt ->
                            val isSelected = config.aviatorAutoCrashAboveAmount == limitAmt
                            Button(
                                onClick = {
                                    repository.setAviatorAutoCrashAbove(true, limitAmt, config.aviatorAutoCrashTargetValue)
                                    Toast.makeText(context, "लिमिट सेट: ₹${limitAmt.toInt()}+ पर क्रैश", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) NeonRed else DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                border = if (isSelected) BorderStroke(1.5.dp, Color.White) else null
                            ) {
                                Text(
                                    text = if (limitAmt <= 1.0) "₹1+" else "₹${limitAmt.toInt()}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    color = if (isSelected) Color.White else TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "टारगेट क्रैश मल्टीप्लायर (कितने X पर क्रैश होगा):",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1.01, 1.05, 1.10).forEach { targetVal ->
                            val isTargetSelected = kotlin.math.abs(config.aviatorAutoCrashTargetValue - targetVal) < 0.005
                            Button(
                                onClick = {
                                    repository.setAviatorAutoCrashAbove(true, config.aviatorAutoCrashAboveAmount, targetVal)
                                    Toast.makeText(context, "Target Crash: ${String.format("%.2f", targetVal)}x", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isTargetSelected) GoldPrimary else DarkSurfaceVariant
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                border = if (isTargetSelected) BorderStroke(1.5.dp, Color.White) else null
                            ) {
                                Text(
                                    text = "${String.format("%.2f", targetVal)}x",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = if (isTargetSelected) DarkBackground else TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = if (config.isAviatorAutoCrashAboveEnabled) NeonRed.copy(alpha = 0.15f) else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (config.isAviatorAutoCrashAboveEnabled) NeonRed else DarkBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (config.isAviatorAutoCrashAboveEnabled) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                contentDescription = null,
                                tint = if (config.isAviatorAutoCrashAboveEnabled) NeonRed else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (config.isAviatorAutoCrashAboveEnabled)
                                    "सक्रिय नियम: ₹${config.aviatorAutoCrashAboveAmount.toInt()} से ज्यादा दांव पर विमान ${String.format("%.2f", config.aviatorAutoCrashTargetValue)}x पर क्रैश होगा!"
                                else
                                    "बेट लिमिट क्रैश अभी बंद है। चालू करने के लिए ऊपर का स्विच ऑन करें।",
                                color = if (config.isAviatorAutoCrashAboveEnabled) GoldLight else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Section 4: Separate 3 Crash : 1 High Pattern + Attract Mode
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1A15)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, NeonGreen.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text("🔄", fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                val pCount = config.aviatorCrashPatternCount.coerceIn(1, 10)
                                Text(
                                    text = "$pCount CRASH : 1 HIGH पैटर्न (1–10 Chance तक)",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = NeonGreen
                                )
                                Text(
                                    text = "$pCount बार लो क्रैश (1.01x–1.15x), फिर 1 बार बड़ा जैकपॉट (4.5x–18.5x)",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = config.isThreeCrashOneHighPatternEnabled,
                            onCheckedChange = {
                                repository.setThreeCrashOneHighPattern(it)
                                feedbackMessage = if (it) "${config.aviatorCrashPatternCount} Crash : 1 High Pattern ON" else "Crash Pattern OFF"
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen, checkedTrackColor = NeonGreen.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("aviator_3crash_1high_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "कितने चांस तक क्रैश हो (1 Chance से 10 Chance तक चुनें):",
                        color = GoldLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..10).toList()) { chanceCount ->
                            val isSelected = config.aviatorCrashPatternCount.coerceIn(1, 10) == chanceCount
                            Surface(
                                color = if (isSelected) NeonGreen else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isSelected) Color.White else DarkBorder),
                                modifier = Modifier
                                    .clickable {
                                        repository.setAviatorCrashPatternCount(chanceCount)
                                        feedbackMessage = "पैटर्न सेट: $chanceCount Chance क्रैश फिर 1 High 🚀"
                                        Toast.makeText(context, "$chanceCount Chance तक क्रैश पैटर्न सेट!", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Text(
                                    text = "$chanceCount",
                                    color = if (isSelected) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val patTotal = config.aviatorCrashPatternCount.coerceIn(1, 10) + 1
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "पैटर्न स्टेप: $cycleStep / $patTotal ${if (cycleStep >= patTotal) "(NEXT HIGH 🚀)" else "(CRASH PHASE)"}",
                                color = if (cycleStep >= patTotal) NeonGreen else GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        Button(
                            onClick = {
                                repository.triggerNextAviatorHighFlight()
                                feedbackMessage = "🚀 अगला राउंड हाई फ्लाई (4.5x–18.5x) पर सेट!"
                                Toast.makeText(context, "🚀 Next Round High Flight Triggered!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("aviator_trigger_high_btn")
                        ) {
                            Text("NEXT HIGH 🚀", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "✅ बिना दांव लगाए खिलाड़ी को ललचाने के लिए विमान 25x–32x तक ऊपर उड़ता है।",
                        color = GoldLight,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Section 5: Multi-Company Aviator Suite (5 Separate Provider Controls)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MULTI-COMPANY AVIATOR (अलग-अलग कंपनी कंट्रोल)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = GoldLight)
                            )
                            Text(
                                text = "6 Connected Engines • हर कंपनी का अलग क्रैश पॉइंट सेट करें",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                            )
                        }
                        Switch(
                            checked = config.isAviatorEnabled,
                            onCheckedChange = { repository.toggleNewGame("aviator", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldPrimary)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Select Active Provider & Set Separate Crash Multiplier:", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    AviatorProvider.values().forEach { provider ->
                        val isSelected = config.selectedAviatorProvider == provider
                        val pColor = Color(provider.themeColorHex)
                        val providerOverride = config.providerCrashOverrides[provider.id]

                        var providerMultInput by remember(provider.id, providerOverride) {
                            mutableStateOf(providerOverride?.toString() ?: "")
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) pColor.copy(alpha = 0.15f) else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.horizontalGradient(
                                    if (isSelected) listOf(pColor, GoldPrimary)
                                    else listOf(DarkBorder, DarkBorder)
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = {
                                                repository.setAviatorProvider(provider)
                                                feedbackMessage = "Active Aviator Engine: ${provider.brandName}"
                                                Toast.makeText(context, "Active: ${provider.brandName}", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = RadioButtonDefaults.colors(selectedColor = pColor)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        val logoType = when (provider) {
                                            AviatorProvider.SPRIBE -> GameLogoType.SPRIBE_AVIATOR
                                            AviatorProvider.TURBO_JETX -> GameLogoType.TURBO_JETX
                                            AviatorProvider.PRAGMATIC_SPACEMAN -> GameLogoType.PRAGMATIC_SPACEMAN
                                            AviatorProvider.SMARTSOFT_BALLOON -> GameLogoType.SMARTSOFT_BALLOON
                                            AviatorProvider.BET_CRASH -> GameLogoType.SPRIBE_AVIATOR
                                            AviatorProvider.EAGLE_CRASH -> GameLogoType.EAGLE_AVIATOR
                                        }
                                        GameLogoBadge(type = logoType, size = 26.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = provider.brandName,
                                                fontWeight = FontWeight.Black,
                                                color = if (isSelected) pColor else TextPrimary,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = provider.company,
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }

                                    Surface(
                                        color = if (providerOverride != null) NeonRed.copy(alpha = 0.2f) else NeonGreen.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (providerOverride != null) "RIGGED: ${providerOverride}x" else "AUTO / FAIR",
                                            color = if (providerOverride != null) NeonRed else NeonGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                val pPublic = providerPublicStates[provider]
                                val pHist = providerHistories[provider].orEmpty().take(4)
                                val liveTag = when (pPublic?.state) {
                                    AviatorState.FLYING -> "FLY ${String.format(Locale.US, "%.2f", pPublic.multiplier)}x"
                                    AviatorState.CRASHED -> "CRASHED ${String.format(Locale.US, "%.2f", pPublic.multiplier)}x"
                                    else -> "BETTING ${pPublic?.countdown ?: 6}s"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = pColor.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = liveTag,
                                            color = pColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    pHist.forEach { item ->
                                        val pillColor = if (item.multiplier >= 2.0) NeonGreen else NeonRed
                                        Surface(
                                            color = pillColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "${String.format(Locale.US, "%.2f", item.multiplier)}x",
                                                color = pillColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Individual Company Crash Point Override Form
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = providerMultInput,
                                        onValueChange = { providerMultInput = it },
                                        placeholder = { Text("1.05, 5.0", fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pColor),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    )

                                    Button(
                                        onClick = {
                                            val mult = providerMultInput.toDoubleOrNull()
                                            if (mult != null && mult >= 1.01) {
                                                repository.setProviderCrashOverride(provider.id, mult)
                                                feedbackMessage = "${provider.brandName} crash set to ${mult}x"
                                                Toast.makeText(context, "${provider.brandName}: ${mult}x set", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = pColor),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Set Rig", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            repository.setProviderCrashOverride(provider.id, 1.05)
                                            providerMultInput = "1.05"
                                            feedbackMessage = "${provider.brandName} set to 1.05x Instant Loss"
                                            Toast.makeText(context, "${provider.brandName}: 1.05x Loss", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("1.05x", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            repository.forceCrashNow(provider)
                                            feedbackMessage = "💥 ${provider.brandName} Crashed Instantly!"
                                            Toast.makeText(context, "💥 ${provider.brandName} Crashed!", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("provider_crash_now_${provider.id}")
                                    ) {
                                        Text("💥", fontSize = 14.sp)
                                    }

                                    if (providerOverride != null) {
                                        OutlinedButton(
                                            onClick = {
                                                repository.setProviderCrashOverride(provider.id, null)
                                                providerMultInput = ""
                                                feedbackMessage = "${provider.brandName} restored to Auto"
                                                Toast.makeText(context, "${provider.brandName} Reset", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Reset", color = TextSecondary, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 6: Global Crash Control Mode & Fixed Multiplier
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("GLOBAL CRASH POINT BEHAVIOR (ग्लोबल क्रैश कंट्रोल)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                    Spacer(modifier = Modifier.height(12.dp))

                    CrashControlMode.values().filter { it != CrashControlMode.THREE_CRASH_ONE_HIGH }.forEach { mode ->
                        val isSelected = config.crashMode == mode && !config.autoKillPlayer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) GoldPrimary.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable {
                                    val fixedVal = fixedCrashInput.toDoubleOrNull() ?: 2.10
                                    repository.setCrashMode(mode, fixedVal)
                                    feedbackMessage = "Mode updated to: ${mode.title}"
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    val fixedVal = fixedCrashInput.toDoubleOrNull() ?: 2.10
                                    repository.setCrashMode(mode, fixedVal)
                                    feedbackMessage = "Mode updated to: ${mode.title}"
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = GoldPrimary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(mode.title, color = if (isSelected) GoldPrimary else TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(mode.description, color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Quick Fixed Multiplier Chips (जल्दी चुनें):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.01, 1.10, 1.50, 2.00, 5.00, 15.00).forEach { chipVal ->
                            val isChipSelected = config.crashMode == CrashControlMode.RIGGED_FIXED &&
                                kotlin.math.abs(config.fixedNextCrashValue - chipVal) < 0.01 &&
                                !config.autoKillPlayer
                            Surface(
                                color = if (isChipSelected) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isChipSelected) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable {
                                        fixedCrashInput = chipVal.toString()
                                        repository.setCrashMode(CrashControlMode.RIGGED_FIXED, chipVal)
                                        feedbackMessage = "Global forced crash set to ${chipVal}x"
                                        Toast.makeText(context, "Crash set to ${chipVal}x", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${chipVal}x",
                                        color = if (isChipSelected) DarkBackground else TextPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = fixedCrashInput,
                        onValueChange = { fixedCrashInput = it },
                        label = { Text("Global Target Crash Multiplier (e.g. 1.25, 2.50, 10.00)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val fixedVal = (fixedCrashInput.toDoubleOrNull() ?: 2.10).coerceAtLeast(1.01)
                            repository.setCrashMode(CrashControlMode.RIGGED_FIXED, fixedVal)
                            feedbackMessage = "Global forced crash set to ${fixedVal}x"
                            Toast.makeText(context, "Crash set to ${fixedVal}x", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("aviator_apply_global_multiplier_btn")
                    ) {
                        Text("APPLY GLOBAL MULTIPLIER", color = DarkBackground, fontWeight = FontWeight.Bold)
                    }

                    if (feedbackMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(feedbackMessage ?: "", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAviatorMonitorCard(
    repository: GameRepository,
    config: AdminConfig,
    state: AviatorState,
    liveBets: List<AviatorLiveBetRecord>,
    crashHistory: List<AviatorHistoryItem>,
    onCrashTriggered: () -> Unit
) {
    val context = LocalContext.current
    val currentMultiplier by repository.aviatorMultiplier.collectAsState()
    val countdown by repository.aviatorCountdown.collectAsState()
    val targetCrash by repository.aviatorTargetCrashDisplay.collectAsState()
    val lastSyncMs by repository.lastAviatorSyncEpochMs.collectAsState()
    val onlinePlayers by repository.aviatorOnlinePlayers.collectAsState()
    val activeFlightUserId by repository.activeFlightUserId.collectAsState()
    val activeFlightUserName by repository.activeFlightUserName.collectAsState()

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }

    val syncAgeSec = if (lastSyncMs > 0L) ((nowMs - lastSyncMs).coerceAtLeast(0L) / 1000L) else -1L
    val isLiveSynced = lastSyncMs > 0L && syncAgeSec <= 5L
    val activeRealBets = remember(liveBets) {
        liveBets.filter { it.isRealPlayer && it.status == "ACTIVE" }
    }
    val activeStakeTotal = remember(activeRealBets) {
        activeRealBets.sumOf { it.amount }
    }

    val multColor = when {
        state == AviatorState.CRASHED -> NeonRed
        state == AviatorState.WAITING_BETS -> GoldPrimary
        currentMultiplier >= 10.0 -> Color(0xFFD500F9)
        currentMultiplier >= 2.0 -> NeonGreen
        else -> TextGold
    }

    val flightProgress = remember(currentMultiplier, targetCrash, state) {
        when (state) {
            AviatorState.WAITING_BETS -> 0f
            AviatorState.CRASHED -> 1f
            AviatorState.FLYING -> {
                val denom = (targetCrash - 1.0).coerceAtLeast(0.1)
                ((currentMultiplier - 1.0) / denom).toFloat().coerceIn(0.02f, 0.99f)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(
                listOf(if (state == AviatorState.FLYING) NeonGreen else NeonRed, DarkBorder)
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header & Real-Time Cloud Sync Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "LIVE AVIATOR ENGINE MONITOR",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, letterSpacing = 1.sp)
                    )
                    if (activeFlightUserId.isNotBlank()) {
                        Text(
                            text = "🎮 Synced Game ID: $activeFlightUserId" +
                                if (activeFlightUserName.isNotBlank()) " ($activeFlightUserName)" else "",
                            color = GoldLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = if (isLiveSynced) NeonGreen.copy(alpha = 0.16f) else Color(0xFF33260A),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (isLiveSynced) NeonGreen else GoldPrimary)
                ) {
                    Text(
                        text = when {
                            lastSyncMs == 0L -> "⏳ WAITING SYNC"
                            isLiveSynced -> "🟢 LIVE REAL DATA"
                            else -> "🟡 PLAYER PAUSED (${syncAgeSec}s)"
                        },
                        color = if (isLiveSynced) NeonGreen else GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (lastSyncMs > 0L && !isLiveSynced) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = Color(0xFF2B2007),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠️ Player फ़ोन पर Game App बैकग्राउंड या बंद है (आखिरी लाइव अपडेट ${syncAgeSec}s पहले)। लाइव उड़ान देखने के लिए Player Game App खुला रखें।",
                        color = GoldLight,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when (state) {
                                        AviatorState.FLYING -> NeonGreen
                                        AviatorState.CRASHED -> NeonRed
                                        else -> GoldPrimary
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (state) {
                                AviatorState.FLYING -> "🚀 उड़ रहा है (FLYING)"
                                AviatorState.CRASHED -> "💥 क्रैश हो गया (CRASHED)"
                                AviatorState.WAITING_BETS -> "⏳ बेटिंग चालू (${countdown}s)"
                            },
                            color = when (state) {
                                AviatorState.FLYING -> NeonGreen
                                AviatorState.CRASHED -> NeonRed
                                else -> GoldPrimary
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state == AviatorState.WAITING_BETS)
                            "अगली उड़ान: ${countdown}s में"
                        else
                            "${String.format("%.2f", currentMultiplier)}x",
                        color = multColor,
                        fontWeight = FontWeight.Black,
                        fontSize = if (state == AviatorState.WAITING_BETS) 20.sp else 30.sp
                    )
                    Text(
                        text = if (state == AviatorState.FLYING)
                            "🎯 क्रैश टारगेट सीमा: ${String.format("%.2f", targetCrash)}x"
                        else if (state == AviatorState.CRASHED)
                            "💥 ${String.format("%.2f", currentMultiplier)}x पर क्रैश हुआ"
                        else
                            "इंजन: ${config.selectedAviatorProvider.brandName}",
                        color = if (state == AviatorState.FLYING) RoyalBlue else Color(config.selectedAviatorProvider.themeColorHex),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = {
                        repository.forceCrashAviatorNow()
                        onCrashTriggered()
                        Toast.makeText(context, "विमान क्रैश कर दिया गया!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("aviator_crash_now_btn")
                ) {
                    Icon(Icons.Default.Dangerous, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CRASH NOW", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { flightProgress },
                color = multColor,
                trackColor = DarkCardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "👥 ऑनलाइन: $onlinePlayers",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "💰 रियल दांव: ${activeRealBets.size} (₹${activeStakeTotal.toInt()})",
                    color = if (activeRealBets.isNotEmpty()) NeonGreen else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DarkBorder.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            // Last Crash Results (पिछले परिणाम) Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📊 LAST RESULTS (पिछले परिणाम):",
                    color = GoldLight,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                if (crashHistory.isNotEmpty()) {
                    val latest = crashHistory.first()
                    Text(
                        text = "पिछला: ${String.format("%.2f", latest.multiplier)}x",
                        color = if (latest.multiplier >= 2.0) NeonGreen else NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            if (crashHistory.isEmpty()) {
                Text("कोई पिछला परिणाम रिकॉर्ड नहीं है", color = TextSecondary, fontSize = 11.sp)
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(crashHistory.take(12)) { item ->
                        Surface(
                            color = if (item.multiplier >= 10.0) Color(0xFF4A148C)
                            else if (item.multiplier >= 2.0) Color(0xFF1B5E20)
                            else Color(0xFF263238),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (item.multiplier >= 2.0) NeonGreen.copy(alpha = 0.5f) else DarkBorder)
                        ) {
                            Text(
                                text = "${String.format("%.2f", item.multiplier)}x",
                                color = if (item.multiplier >= 10.0) Color.White
                                else if (item.multiplier >= 2.0) NeonGreen
                                else Color(0xFFB0BEC5),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB: BONUS & REWARDS MANAGEMENT (एडमिन बोनस कंट्रोल)
// =============================================================================
@Composable
fun BonusControlTab(
    repository: GameRepository,
    config: AdminConfig,
    users: List<User>
) {
    val context = LocalContext.current
    var massBonusAmountText by remember { mutableStateOf("100") }
    var massBonusReasonText by remember { mutableStateOf("Diwali Special Free Bonus 🎉") }

    var singleTargetUserMobile by remember { mutableStateOf("") }
    var singleBonusAmountText by remember { mutableStateOf("100") }
    var singleBonusReasonText by remember { mutableStateOf("VIP Player Special Loyalty Bonus") }

    var refBonusText by remember { mutableStateOf(config.defaultReferralBonus.toInt().toString()) }
    var welcomeBonusText by remember { mutableStateOf(config.welcomeBonusAmount.toInt().toString()) }
    var dailyBonusText by remember { mutableStateOf(config.dailyCheckInAmount.toInt().toString()) }
    var dailyBonusEnabled by remember { mutableStateOf(config.isDailyBonusEnabled) }

    val transactions by repository.transactions.collectAsState()
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 0: Live Platform Analytics Dashboard
        item {
            AdminAnalyticsDashboardCard(
                users = users,
                transactions = transactions,
                config = config
            )
        }

        // Section 0B: Gift / Promo Code Engine (Live Firestore Synced)
        item {
            AdminPromoCodeManagerCard(
                repository = repository,
                config = config
            )
        }

        // Section 1: Mass Bonus Drop (सभी रजिस्टर्ड प्लेयर्स को एक साथ बोनस दें)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(GoldLight, GoldDark))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("MASS BONUS DROP", fontWeight = FontWeight.Black, color = GoldLight, fontSize = 14.sp)
                                Text("Credit all registered users instantly", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Surface(
                            color = NeonGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${users.size} USERS",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = massBonusAmountText,
                        onValueChange = { massBonusAmountText = it },
                        label = { Text("Bonus Amount Per User (₹)") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = massBonusReasonText,
                        onValueChange = { massBonusReasonText = it },
                        label = { Text("Remarks / Campaign Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val amt = massBonusAmountText.toDoubleOrNull()
                            if (amt != null && amt > 0) {
                                val creditedCount = repository.distributeMassBonus(amt, massBonusReasonText.ifBlank { "Promotional Bonus Drop" })
                                statusMessage = "✅ Successfully dropped ₹${amt.toInt()} bonus to $creditedCount registered users!"
                                Toast.makeText(context, "Bonus sent to $creditedCount users!", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Please enter valid bonus amount", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DROP BONUS TO ALL (${users.size}) USERS",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Section 2: Individual User Bonus Crediting (सिंगल यूजर को बोनस भेजें)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("INDIVIDUAL USER BONUS CREDIT", fontWeight = FontWeight.Black, color = NeonGreen, fontSize = 14.sp)
                    Text("Credit bonus directly into a specific user's bonus wallet", color = TextSecondary, fontSize = 11.sp)

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = singleTargetUserMobile,
                        onValueChange = { singleTargetUserMobile = it },
                        label = { Text("User Mobile Number or User ID") },
                        placeholder = { Text("e.g. 9876543210 or USR-1001") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = NeonGreen) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = singleBonusAmountText,
                            onValueChange = { singleBonusAmountText = it },
                            label = { Text("Amount (₹)") },
                            leadingIcon = { Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = NeonGreen) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = singleBonusReasonText,
                            onValueChange = { singleBonusReasonText = it },
                            label = { Text("Reason") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val amt = singleBonusAmountText.toDoubleOrNull()
                            if (singleTargetUserMobile.isNotBlank() && amt != null && amt > 0) {
                                val result = repository.creditUserBonus(singleTargetUserMobile.trim(), amt, singleBonusReasonText)
                                result.onSuccess { u ->
                                    statusMessage = "✅ Credited ₹${amt.toInt()} bonus to ${u.name} (${u.mobileNumber}). Total Bonus: ₹${u.wallet.bonusBalance.toInt()}"
                                    Toast.makeText(context, "Bonus credited to ${u.name}!", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    statusMessage = "❌ Error: ${err.message}"
                                    Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "Enter valid mobile and amount", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.AddCard, contentDescription = null, tint = DarkBackground)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CREDIT BONUS TO USER",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Section 3: Automated Bonus System Configuration (रेफरल, वेलकम, डेली बोनस सेटिंग)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(RoyalBlue, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("AUTOMATED BONUS RULES CONFIGURATION", fontWeight = FontWeight.Black, color = RoyalBlue, fontSize = 14.sp)
                    Text("Configure rewards automatically awarded on Signup, Referrals & Daily Check-in", color = TextSecondary, fontSize = 11.sp)

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = refBonusText,
                            onValueChange = { refBonusText = it },
                            label = { Text("1 Refer Reward (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RoyalBlue),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = welcomeBonusText,
                            onValueChange = { welcomeBonusText = it },
                            label = { Text("Welcome Signup (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RoyalBlue),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = dailyBonusText,
                            onValueChange = { dailyBonusText = it },
                            label = { Text("Daily Check-in Bonus (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RoyalBlue),
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Daily Bonus Active", color = TextSecondary, fontSize = 11.sp)
                            Switch(
                                checked = dailyBonusEnabled,
                                onCheckedChange = { dailyBonusEnabled = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = RoyalBlue)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val rBonus = refBonusText.toDoubleOrNull() ?: 100.0
                            val wBonus = welcomeBonusText.toDoubleOrNull() ?: 100.0
                            val dBonus = dailyBonusText.toDoubleOrNull() ?: 10.0
                            repository.updateBonusSettings(rBonus, wBonus, dBonus, dailyBonusEnabled)
                            statusMessage = "✅ Bonus configuration saved! Refer: ₹${rBonus.toInt()} | Welcome: ₹${wBonus.toInt()} | Daily: ₹${dBonus.toInt()}"
                            Toast.makeText(context, "Bonus settings updated successfully!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SAVE BONUS CONFIGURATION",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                    }

                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage ?: "",
                                color = GoldLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section 4: User Refer Count Option (रेफरल संख्या देखें और कम / ज्यादा करें)
        item {
            var referSearchQuery by remember { mutableStateOf("") }
            var isRefreshingRefs by remember { mutableStateOf(false) }
            val totalPlatformRefs = users.sumOf { it.totalReferrals }
            val sortedRefUsers = remember(users, referSearchQuery) {
                val filtered = if (referSearchQuery.isBlank()) users else users.filter {
                    it.name.contains(referSearchQuery, ignoreCase = true) ||
                        it.mobileNumber.contains(referSearchQuery) ||
                        it.referralCode.contains(referSearchQuery, ignoreCase = true) ||
                        it.referredBy.contains(referSearchQuery, ignoreCase = true)
                }
                filtered.sortedWith(
                    compareByDescending<User> { it.totalReferrals }
                        .thenByDescending { it.referredBy.isNotBlank() }
                        .thenByDescending { it.wallet.totalBalance }
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "👥 USER REFER COUNT ($totalPlatformRefs TOTAL)",
                            fontWeight = FontWeight.Black,
                            color = GoldLight,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = NeonGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "1 Refer = ₹${config.defaultReferralBonus.toInt()}",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "किसी भी यूजर की लाइव रेफरल संख्या देखें, बढ़ाएं या घटाएं। Account/Settings से डाले गए Refer Code तुरंत यहाँ दिखेंगे।",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = referSearchQuery,
                            onValueChange = { referSearchQuery = it },
                            placeholder = { Text("Search name, mobile, code...", fontSize = 11.sp) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = DarkBorder
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = !isRefreshingRefs,
                            onClick = {
                                isRefreshingRefs = true
                                repository.forceSyncAllUsersFromCloud { _, msg ->
                                    isRefreshingRefs = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Referrals", tint = NeonGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isRefreshingRefs) "..." else "LIVE", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    sortedRefUsers.forEach { player ->
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.3f)))),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${player.name} (${player.id})",
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "+91 ${player.mobileNumber} • Code: ${player.referralCode}",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                        if (player.referredBy.isNotBlank()) {
                                            Text(
                                                text = "Invited By: ${player.referredBy}",
                                                color = NeonGreen,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Surface(
                                            color = GoldPrimary.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "${player.totalReferrals} REF",
                                                color = GoldLight,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Earned: ₹${player.referralEarnings.toInt()}",
                                            color = NeonGreen,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Quick Increment / Decrement Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            val newCount = (player.totalReferrals - 1).coerceAtLeast(0)
                                            repository.adminUpdateUserReferrals(player.id, newCount)
                                            Toast.makeText(context, "${player.name} Refer Count: $newCount (-1)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).height(36.dp)
                                    ) {
                                        Text("-1 Refer", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val newCount = player.totalReferrals + 1
                                            repository.adminUpdateUserReferrals(player.id, newCount)
                                            Toast.makeText(context, "${player.name} Refer Count: $newCount (+1)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).height(36.dp)
                                    ) {
                                        Text("+1 Refer", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val newCount = player.totalReferrals + 5
                                            repository.adminUpdateUserReferrals(player.id, newCount)
                                            Toast.makeText(context, "${player.name} Refer Count: $newCount (+5)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).height(36.dp)
                                    ) {
                                        Text("+5 Refer", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val newCount = 0
                                            repository.adminUpdateUserReferrals(player.id, newCount, 0.0)
                                            Toast.makeText(context, "${player.name} Refer Count Reset to 0", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.height(36.dp)
                                    ) {
                                        Text("Reset 0", color = TextSecondary, fontSize = 10.sp)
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

// =============================================================================
// TAB 2: COLOR PARITY CONTROL
// =============================================================================
@Composable
fun ColorParityControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    var selectedOverrideColor by remember(config.colorPredictionOverride) { mutableStateOf(config.colorPredictionOverride) }
    var selectedOverrideNumber by remember(config.colorPredictionNumberOverride) { mutableStateOf(config.colorPredictionNumberOverride) }
    var message by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "🎨 COLOR PREDICTION (खिलाड़ी जीतेगा YES या हारेगा NO)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = GoldLight)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "सीधा कंट्रोल: क्या खिलाड़ी को जिताना है?",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.setColorParityPlayerWins(true)
                                selectedOverrideColor = ParityColor.GREEN
                                message = "✅ कलर प्रेडिक्शन सेट: YES (खिलाड़ी जीतेगा)"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (config.colorParityPlayerWins) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            border = if (config.colorParityPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("YES (जीतेगा ✅)", fontWeight = FontWeight.Black, color = if (config.colorParityPlayerWins) DarkBackground else TextPrimary)
                        }

                        Button(
                            onClick = {
                                repository.setColorParityPlayerWins(false)
                                selectedOverrideColor = ParityColor.RED
                                message = "❌ कलर प्रेडिक्शन सेट: NO (खिलाड़ी हारेगा)"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!config.colorParityPlayerWins) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            border = if (!config.colorParityPlayerWins) BorderStroke(2.dp, Color.White) else null
                        ) {
                            Text("NO (हारेगा ❌)", fontWeight = FontWeight.Black, color = if (!config.colorParityPlayerWins) Color.White else TextPrimary)
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(NeonGreen, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("RIG NEXT 30-SEC ROUND COLOR", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedOverrideColor = ParityColor.GREEN
                                repository.setColorPredictionOverride(ParityColor.GREEN, selectedOverrideNumber)
                                message = "Forced outcome: GREEN"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedOverrideColor == ParityColor.GREEN) NeonGreen else DarkSurfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("GREEN", color = DarkBackground, fontWeight = FontWeight.Black)
                        }

                        Button(
                            onClick = {
                                selectedOverrideColor = ParityColor.RED
                                repository.setColorPredictionOverride(ParityColor.RED, selectedOverrideNumber)
                                message = "Forced outcome: RED"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedOverrideColor == ParityColor.RED) NeonRed else DarkSurfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("RED", color = Color.White, fontWeight = FontWeight.Black)
                        }

                        Button(
                            onClick = {
                                selectedOverrideColor = ParityColor.VIOLET
                                repository.setColorPredictionOverride(ParityColor.VIOLET, selectedOverrideNumber)
                                message = "Forced outcome: VIOLET"
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selectedOverrideColor == ParityColor.VIOLET) RoyalViolet else DarkSurfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("VIOLET", color = Color.White, fontWeight = FontWeight.Black)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            selectedOverrideColor = null
                            selectedOverrideNumber = null
                            repository.setColorPredictionOverride(null, null)
                            message = "Outcome reset to Fair Random."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("RESET TO FAIR RANDOM", color = TextSecondary)
                    }

                    if (message != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(message ?: "", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 3: APPROVALS (UTR / WITHDRAWALS)
// =============================================================================
@Composable
fun ApprovalsTab(
    repository: GameRepository,
    transactions: List<TransactionRecord>,
    users: List<User> = emptyList()
) {
    // Separated Filters:
    // 0: Pending Deposits | 1: Pending Withdrawals | 2: Approved Deposits | 3: Approved Withdrawals | 4: Rejected | 5: All
    var statusFilter by remember { mutableIntStateOf(0) }
    var previewReceiptBase64 by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val displayedTransactions = remember(transactions, statusFilter) {
        when (statusFilter) {
            0 -> transactions.filter { it.status == TransactionStatus.PENDING && it.type == TransactionType.DEPOSIT }
            1 -> transactions.filter { it.status == TransactionStatus.PENDING && it.type == TransactionType.WITHDRAWAL }
            2 -> transactions.filter { it.status == TransactionStatus.APPROVED && it.type == TransactionType.DEPOSIT }
            3 -> transactions.filter { it.status == TransactionStatus.APPROVED && it.type == TransactionType.WITHDRAWAL }
            4 -> transactions.filter { it.status == TransactionStatus.REJECTED && (it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL) }
            else -> transactions.filter { it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL }
        }
    }

    val pendingDepCount = transactions.count { it.status == TransactionStatus.PENDING && it.type == TransactionType.DEPOSIT }
    val pendingWithCount = transactions.count { it.status == TransactionStatus.PENDING && it.type == TransactionType.WITHDRAWAL }
    val approvedDepCount = transactions.count { it.status == TransactionStatus.APPROVED && it.type == TransactionType.DEPOSIT }
    val approvedWithCount = transactions.count { it.status == TransactionStatus.APPROVED && it.type == TransactionType.WITHDRAWAL }
    val rejectedCount = transactions.count { it.status == TransactionStatus.REJECTED && (it.type == TransactionType.DEPOSIT || it.type == TransactionType.WITHDRAWAL) }

    val totalApprovedDepAmt = transactions.filter { it.status == TransactionStatus.APPROVED && it.type == TransactionType.DEPOSIT }.sumOf { it.amount }
    val totalApprovedWithAmt = transactions.filter { it.status == TransactionStatus.APPROVED && it.type == TransactionType.WITHDRAWAL }.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Totals Header: Approved Deposits vs Approved Withdrawals ALAG ALAG
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color(0xFF0E2517),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).clickable { statusFilter = 2 }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("APPROVED DEPOSITS ✅", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("₹${String.format("%.2f", totalApprovedDepAmt)}", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text("$approvedDepCount Txns", color = TextSecondary, fontSize = 10.sp)
                    }
                }
                Surface(
                    color = Color(0xFF251C0E),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f).clickable { statusFilter = 3 }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("APPROVED WITHDRAWS 🏦", color = GoldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("₹${String.format("%.2f", totalApprovedWithAmt)}", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        Text("$approvedWithCount Txns", color = TextSecondary, fontSize = 10.sp)
                    }
                }
            }
        }

        // Row 1: Pending Deposit | Pending Withdraw | Rejected
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "⏳ P. Deposit ($pendingDepCount)",
                        1 to "⏳ P. Withdraw ($pendingWithCount)",
                        4 to "❌ Rejected ($rejectedCount)"
                    ).forEach { (idx, label) ->
                        val isSelected = statusFilter == idx
                        Surface(
                            color = if (isSelected) GoldPrimary else DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelected) GoldPrimary else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { statusFilter = idx }
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                            )
                        }
                    }
                }

                // Row 2: Approved Deposit | Approved Withdraw | All History
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        2 to "✅ App. Deposit ($approvedDepCount)",
                        3 to "🏦 App. Withdraw ($approvedWithCount)",
                        5 to "📋 All D/W"
                    ).forEach { (idx, label) ->
                        val isSelected = statusFilter == idx
                        Surface(
                            color = if (isSelected) NeonGreen else DarkSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (isSelected) NeonGreen else DarkBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { statusFilter = idx }
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        if (displayedTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (statusFilter) {
                            0 -> "No pending deposit requests."
                            1 -> "No pending withdrawal requests."
                            2 -> "No approved deposit history found."
                            3 -> "No approved withdrawal history found."
                            4 -> "No rejected deposit or withdrawal requests."
                            else -> "No deposit or withdrawal transactions recorded."
                        },
                        color = TextSecondary
                    )
                }
            }
        }

        items(displayedTransactions) { txn ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(if (txn.status == TransactionStatus.APPROVED) NeonGreen else GoldPrimary, DarkBorder))),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(txn.userName, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 15.sp)
                            Text("+91 ${txn.userMobile}", color = TextSecondary, fontSize = 12.sp)
                        }
                        Text("₹${String.format("%.2f", txn.amount)}", fontWeight = FontWeight.Black, color = if (txn.type == TransactionType.DEPOSIT) NeonGreen else GoldPrimary, fontSize = 18.sp)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Type: ${txn.type.title} • ${txn.paymentMethod}", color = TextSecondary, fontSize = 12.sp)
                    if (txn.utrNumber.isNotBlank()) {
                        Text("UTR: ${txn.utrNumber}", color = TextGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    if (txn.remarks.isNotBlank()) {
                        Text("Remark: ${txn.remarks}", color = TextPrimary, fontSize = 12.sp)
                    }
                    if (txn.agentRemark.isNotBlank()) {
                        Text("Agent Remark: ${txn.agentRemark}", color = GoldLight, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }

                    // 📸 DEPOSIT PAYMENT SCREENSHOT (Available in both Pending & Approved views!)
                    if (txn.receiptImageBase64.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color(0xFF070B14),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewReceiptBase64 = txn.receiptImageBase64 }
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("📸", fontSize = 14.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "DEPOSIT PAYMENT SCREENSHOT",
                                            color = GoldLight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text("बड़ा देखें 🔍", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val bmp = remember(txn.receiptImageBase64) {
                                    ImageUtils.base64ToBitmap(txn.receiptImageBase64)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Payment Receipt Screenshot",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(180.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("फोटो पर क्लिक करके रसीद बड़ी देखें (Tap to Zoom)", color = TextSecondary, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    // For Withdrawals: Prominently show Bank Account Number, IFSC, Holder Name & UPI ID
                    if (txn.type == TransactionType.WITHDRAWAL) {
                        val matchedUser = users.find { it.mobileNumber == txn.userMobile }
                        val effectiveAcc = txn.bankAccountNumber.ifBlank { matchedUser?.savedBank?.accountNumber.orEmpty() }
                        val effectiveIfsc = txn.bankIfsc.ifBlank { matchedUser?.savedBank?.ifscCode.orEmpty() }
                        val effectiveHolder = txn.bankHolderName.ifBlank { matchedUser?.savedBank?.holderName.orEmpty() }
                        val effectiveUpi = txn.upiId.ifBlank { matchedUser?.savedBank?.upiId.orEmpty() }

                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "WITHDRAWAL PAYOUT DETAILS (पैसे भेजने के खाते)",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))

                                if (effectiveAcc.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Bank A/C Number:", color = TextSecondary, fontSize = 11.sp)
                                            Text(effectiveAcc, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(effectiveAcc))
                                                Toast.makeText(context, "Account Number Copied: $effectiveAcc", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Account Number", tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                if (effectiveIfsc.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("IFSC Code:", color = TextSecondary, fontSize = 11.sp)
                                            Text(effectiveIfsc, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(effectiveIfsc))
                                                Toast.makeText(context, "IFSC Copied: $effectiveIfsc", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy IFSC", tint = GoldPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                if (effectiveHolder.isNotBlank()) {
                                    Text("Account Holder: $effectiveHolder", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.height(4.dp))
                                }

                                if (effectiveUpi.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("UPI ID:", color = TextSecondary, fontSize = 11.sp)
                                            Text(effectiveUpi, color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(effectiveUpi))
                                                Toast.makeText(context, "UPI ID Copied: $effectiveUpi", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy UPI ID", tint = NeonGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                if (effectiveAcc.isBlank() && effectiveUpi.isBlank()) {
                                    Text(
                                        text = "⚠️ No Bank Account or UPI provided in this withdrawal request",
                                        color = NeonRed,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (txn.status == TransactionStatus.PENDING) {
                        var agentRemarkDraft by remember(txn.id) { mutableStateOf("") }
                        OutlinedTextField(
                            value = agentRemarkDraft,
                            onValueChange = { agentRemarkDraft = it },
                            label = { Text("Agent Remark (Optional)") },
                            placeholder = { Text("Success / Please contact Support Number", fontSize = 11.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                unfocusedBorderColor = DarkBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "Success",
                                    "Please contact Support Number",
                                    "Invalid UTR or payment not received"
                                )
                            ) { preset ->
                                Surface(
                                    color = DarkCardSurface,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, DarkBorder),
                                    modifier = Modifier.clickable { agentRemarkDraft = preset }
                                ) {
                                    Text(
                                        text = preset,
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    repository.approveTransaction(
                                        txn.id,
                                        agentRemark = agentRemarkDraft.trim().ifBlank { "Success" }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Approve", color = DarkBackground, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    repository.rejectTransaction(
                                        txn.id,
                                        reason = agentRemarkDraft.trim().ifBlank { "Invalid UTR or payment not received" }
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reject", color = NeonRed)
                            }
                        }
                    } else if (txn.status == TransactionStatus.APPROVED) {
                        Surface(
                            color = NeonGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("APPROVED & CREDITED", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                                Text(
                                    text = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(java.util.Date(txn.timestamp)),
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    } else {
                        Text("❌ REJECTED: ${txn.agentRemark.ifBlank { txn.remarks }}", color = NeonRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val (recipients, subject, body) = repository.buildGmailPayloadForTransaction(txn)
                            val opened = GmailAlertSender.openGmailAppCompose(context, recipients, subject, body)
                            if (!opened) {
                                Toast.makeText(context, "Gmail app open nahi ho paya", Toast.LENGTH_SHORT).show()
                            }
                        },
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("📩 Send Receipt on Gmail", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }

    // Full-Screen High-Res Zoom Dialog for Deposit Screenshot
    if (previewReceiptBase64 != null) {
        val zoomBmp = remember(previewReceiptBase64) {
            ImageUtils.base64ToBitmap(previewReceiptBase64 ?: "")
        }
        AlertDialog(
            onDismissRequest = { previewReceiptBase64 = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📸", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("DEPOSIT PAYMENT RECEIPT PROOF", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp)
                        .background(Color.Black, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (zoomBmp != null) {
                        Image(
                            bitmap = zoomBmp.asImageBitmap(),
                            contentDescription = "Zoomed Payment Receipt",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("Unable to load receipt image preview", color = TextSecondary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { previewReceiptBase64 = null },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                ) {
                    Text("CLOSE", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = DarkSurface
        )
    }
}

// =============================================================================
// TAB 4: USERS MANAGEMENT
// =============================================================================
@Composable
fun UsersControlTab(
    repository: GameRepository,
    users: List<User>,
    isCloudConnected: Boolean = false,
    cloudSyncError: String? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var isRefreshingUsers by remember { mutableStateOf(false) }
    var adjustTargetUser by remember { mutableStateOf<User?>(null) }
    var adjustIsAdd by remember { mutableStateOf(true) }
    var adjustAmountText by remember { mutableStateOf("500") }
    var adjustWalletType by remember { mutableStateOf("DEPOSIT") }
    var showAdjustDialog by remember { mutableStateOf(false) }

    val dummyMobiles = remember { setOf("9876543210", "9823001122", "9711883344") }
    val filteredUsers = remember(users, searchQuery) {
        val matching = if (searchQuery.isBlank()) users
        else users.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.kycFullName.contains(searchQuery, ignoreCase = true) ||
                it.mobileNumber.contains(searchQuery) ||
                it.id.contains(searchQuery, ignoreCase = true)
        }
        matching.sortedWith(
            compareByDescending<User> { it.wallet.totalBalance > 0.0 }
                .thenByDescending { it.wallet.totalBalance }
                .thenBy { it.mobileNumber in dummyMobiles }
                .thenBy { it.name.lowercase() }
        )
    }
    val realUserCount = remember(users) { users.count { it.mobileNumber !in dummyMobiles } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header Card with Search & Cloud User Status
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2433)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "👥 ALL USERS (${filteredUsers.size})",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    color = GoldPrimary,
                                    fontSize = 15.sp
                                )
                            )
                            Text(
                                text = when {
                                    cloudSyncError != null && cloudSyncError!!.contains("Missing Firebase config", ignoreCase = true) ->
                                        "⚠️ Cloud sync band hai (Is APK build me google-services.json apply nahi hua). Secret format / package_name update karke naya release banayein ya AI Studio APK use karein."
                                    cloudSyncError != null -> "⚠️ $cloudSyncError"
                                    !isCloudConnected -> "⏳ Firestore se live players load ho rahe hain..."
                                    realUserCount == 0 -> "✅ Cloud Live • Naye player signup/login hote hi sabhi naam yahan dikhenge"
                                    else -> "✅ Cloud Live • $realUserCount Registered Players synced"
                                },
                                color = if (cloudSyncError != null) NeonRed else TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            enabled = !isRefreshingUsers,
                            onClick = {
                                isRefreshingUsers = true
                                repository.forceSyncAllUsersFromCloud { _, msg ->
                                    isRefreshingUsers = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = NeonGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isRefreshingUsers) "SYNCING..." else "REFRESH LIVE",
                                color = NeonGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("यूजर का नाम / मोबाइल / ID से खोजें...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        items(filteredUsers, key = { it.mobileNumber }) { user ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.35f)))
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user.name.ifBlank { "Player ${user.mobileNumber.takeLast(4)}" },
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(color = DarkCardSurface, shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        text = user.id,
                                        color = GoldLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("+91 ${user.mobileNumber}", color = TextSecondary, fontSize = 12.sp)
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Surface(
                                    color = GoldPrimary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "Refer Count: ${user.totalReferrals} (${user.referralCode})",
                                        color = GoldLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (user.referredBy.isNotBlank()) {
                                    Surface(
                                        color = NeonGreen.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "By: ${user.referredBy}",
                                            color = NeonGreen,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                val userKycColor = Color(user.kycStatus.colorHex)
                                Surface(
                                    color = userKycColor.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "KYC: ${user.kycStatus.label}",
                                        color = userKycColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total: ₹${String.format("%.2f", user.wallet.totalBalance)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, softWrap = false)
                            Text("Dep: ₹${user.wallet.depositBalance.toInt()} | Profit: ₹${user.wallet.winningsBalance.toInt()}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            if (user.isFrozen) {
                                Surface(color = NeonRed.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                    Text("SUSPENDED", color = NeonRed, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                        }
                    }

                    // Saved Withdrawal Details display for this user
                    val savedBank = user.savedBank
                    if (savedBank.isConfigured || savedBank.accountNumber.isNotBlank() || savedBank.upiId.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SAVED WITHDRAWAL ACCOUNT", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                if (savedBank.accountNumber.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("A/C: ${savedBank.accountNumber} (${savedBank.bankName.ifBlank { "Bank" }})", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(savedBank.accountNumber))
                                                Toast.makeText(context, "A/C Copied: ${savedBank.accountNumber}", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy A/C", tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                if (savedBank.ifscCode.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("IFSC: ${savedBank.ifscCode} | Name: ${savedBank.holderName}", color = TextSecondary, fontSize = 11.sp)
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(savedBank.ifscCode))
                                                Toast.makeText(context, "IFSC Copied: ${savedBank.ifscCode}", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy IFSC", tint = GoldPrimary, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                if (savedBank.upiId.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("UPI: ${savedBank.upiId}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(savedBank.upiId))
                                                Toast.makeText(context, "UPI Copied: ${savedBank.upiId}", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy UPI", tint = NeonGreen, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (user.kycPanNumber.isNotBlank() || user.kycStatus != KycStatus.NOT_SUBMITTED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = DarkBackground,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(user.kycStatus.colorHex).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "🪪 KYC DETAILS • ${user.kycStatus.label.uppercase()}",
                                    color = Color(user.kycStatus.colorHex),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                if (user.kycFullName.isNotBlank()) {
                                    Text("Name: ${user.kycFullName}", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                if (user.kycPanNumber.isNotBlank() || user.kycAadhaarNumber.isNotBlank()) {
                                    Text(
                                        text = "PAN: ${user.kycPanNumber} | Aadhaar: ${user.kycAadhaarNumber}",
                                        color = GoldLight,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            repository.adminUpdateUserKyc(user.mobileNumber, KycStatus.VERIFIED)
                                            Toast.makeText(context, "✅ KYC Verified for ${user.name}", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Text("Approve KYC ✅", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            repository.adminUpdateUserKyc(user.mobileNumber, KycStatus.REJECTED)
                                            Toast.makeText(context, "❌ KYC Rejected for ${user.name}", Toast.LENGTH_SHORT).show()
                                        },
                                        border = BorderStroke(1.dp, NeonRed),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Text("Reject KYC ❌", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // PRIMARY ACTION BUTTONS (2x2 clean grid prevents label wrapping/clipping)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // ADD BALANCE BUTTON
                            Button(
                                onClick = {
                                    adjustTargetUser = user
                                    adjustIsAdd = true
                                    adjustAmountText = "500"
                                    adjustWalletType = "DEPOSIT"
                                    showAdjustDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("पैसा जोड़ें (+)", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }

                            // DEDUCT BALANCE BUTTON
                            Button(
                                onClick = {
                                    adjustTargetUser = user
                                    adjustIsAdd = false
                                    adjustAmountText = "500"
                                    adjustWalletType = "DEPOSIT"
                                    showAdjustDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonRed),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("पैसा काटें (-)", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // DEDUCT PROFIT / WITHDRAWABLE BUTTON
                            Button(
                                onClick = {
                                    adjustTargetUser = user
                                    adjustIsAdd = false
                                    adjustAmountText = "100"
                                    adjustWalletType = "WINNINGS"
                                    showAdjustDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9100)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                            ) {
                                Text("Profit काटें", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }

                            // FREEZE / UNFREEZE BUTTON
                            if (user.isFrozen) {
                                OutlinedButton(
                                    onClick = { repository.unfreezeUserAccount(user.mobileNumber) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                ) {
                                    Text("Unfreeze", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { repository.freezeUserAccount(user.mobileNumber, "Violation of platform rules") },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                ) {
                                    Text("Freeze", color = NeonRed, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick 1-Tap Chips (FlowRow prevents right-edge clipping)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(100.0, 500.0, 1000.0).forEach { amt ->
                            Surface(
                                color = NeonGreen.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, true, "DEPOSIT", "Admin Quick +₹${amt.toInt()}")
                                    Toast.makeText(context, "+₹${amt.toInt()} added to ${user.name}", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("+₹${amt.toInt()} Dep", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }

                        listOf(100.0, 500.0).forEach { amt ->
                            Surface(
                                color = NeonRed.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, false, "DEPOSIT", "Admin Quick -₹${amt.toInt()}")
                                    Toast.makeText(context, "-₹${amt.toInt()} deducted from ${user.name}", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("-₹${amt.toInt()} Dep", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }

                        listOf(50.0, 100.0, 500.0).forEach { amt ->
                            Surface(
                                color = Color(0xFFFF9100).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, Color(0xFFFF9100).copy(alpha = 0.4f)),
                                modifier = Modifier.clickable {
                                    repository.adminAdjustBalance(user.mobileNumber, amt, false, "WINNINGS", "Admin Quick -₹${amt.toInt()} Withdrawable Profit")
                                    Toast.makeText(context, "-₹${amt.toInt()} प्रॉफिट बैलेंस कट गया (${user.name})", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text("-₹${amt.toInt()} Profit ✂️", color = Color(0xFFFF9100), fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog: Add / Deduct Balance
    if (showAdjustDialog && adjustTargetUser != null) {
        val target = adjustTargetUser!!
        AlertDialog(
            onDismissRequest = { showAdjustDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (adjustIsAdd) Icons.Default.AddCircle else Icons.Default.RemoveCircle,
                        contentDescription = null,
                        tint = if (adjustIsAdd) NeonGreen else NeonRed
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (adjustIsAdd) "ADD BALANCE (पैसा जोड़ें)" else "DEDUCT BALANCE (पैसा काटें)",
                        color = if (adjustIsAdd) NeonGreen else NeonRed,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // User summary card
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${target.name} (${target.id})", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Text("+91 ${target.mobileNumber}", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Total: ₹${String.format("%.2f", target.wallet.totalBalance)} | Dep: ₹${target.wallet.depositBalance.toInt()} | Profit: ₹${target.wallet.winningsBalance.toInt()}",
                                color = TextGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Switch Add vs Deduct
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { adjustIsAdd = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adjustIsAdd) NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ ADD (जोड़ें)", color = if (adjustIsAdd) DarkBackground else TextSecondary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { adjustIsAdd = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (!adjustIsAdd) NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("- DEDUCT (काटें)", color = if (!adjustIsAdd) Color.White else TextSecondary, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Choose Wallet: Deposit vs Withdrawable Profit
                    Text("Select Wallet Type (वॉलेट का प्रकार):", color = TextSecondary, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("DEPOSIT" to "Deposit (डिपॉजिट)", "WINNINGS" to "Withdrawable (प्रॉफिट)").forEach { (type, label) ->
                            FilterChip(
                                selected = adjustWalletType == type,
                                onClick = { adjustWalletType = type },
                                label = { Text(label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = DarkBackground
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Amount input field
                    OutlinedTextField(
                        value = adjustAmountText,
                        onValueChange = { adjustAmountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Amount (राशि ₹)") },
                        leadingIcon = { Text("₹", color = GoldPrimary, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = if (adjustIsAdd) NeonGreen else NeonRed
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick chip selectors
                    Text("Quick Amounts (तुरंत राशि चुनें):", color = TextSecondary, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("100", "200", "500", "1000", "2000", "5000").forEach { quickAmt ->
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (adjustAmountText == quickAmt) GoldPrimary else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { adjustAmountText = quickAmt }
                            ) {
                                Text(
                                    text = "₹$quickAmt",
                                    color = if (adjustAmountText == quickAmt) GoldPrimary else TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = adjustAmountText.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            val res = repository.adminAdjustBalance(
                                userIdOrMobile = target.mobileNumber,
                                amount = amt,
                                isAdd = adjustIsAdd,
                                walletType = adjustWalletType,
                                remark = "Admin manual: ${if (adjustIsAdd) "+" else "-"}₹$amt ($adjustWalletType)"
                            )
                            if (res.isSuccess) {
                                Toast.makeText(
                                    context,
                                    "सफलतापूर्वक ${if (adjustIsAdd) "जुड़ गए" else "कट गए"}: ₹$amt to ${target.name} ($adjustWalletType)",
                                    Toast.LENGTH_LONG
                                ).show()
                                showAdjustDialog = false
                            } else {
                                Toast.makeText(context, "Error: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            Toast.makeText(context, "कृपया सही राशि दर्ज करें!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (adjustIsAdd) NeonGreen else NeonRed
                    )
                ) {
                    Text(
                        text = if (adjustIsAdd) "CONFIRM ADD (+₹$adjustAmountText)" else "CONFIRM DEDUCT (-₹$adjustAmountText)",
                        color = if (adjustIsAdd) DarkBackground else Color.White,
                        fontWeight = FontWeight.Black
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustDialog = false }) {
                    Text("CANCEL", color = TextSecondary)
                }
            },
            containerColor = DarkSurface
        )
    }
}

// =============================================================================
// TAB 5: SYSTEM SETTINGS & AUDIT
// =============================================================================
@Composable
fun SystemSettingsTab(
    repository: GameRepository,
    config: AdminConfig,
    auditLogs: List<SecurityAuditEntry>,
    emailAlertLogs: List<EmailAlertLog> = emptyList()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()

    var newPinInput by remember { mutableStateOf("") }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    // Gmail Alert Config State
    var gmailEnabled by remember(config.isGmailAlertEnabled) { mutableStateOf(config.isGmailAlertEnabled) }
    var adminGmailInput by remember(config.adminAlertGmail) { mutableStateOf(config.adminAlertGmail) }
    var sendToAdmin by remember(config.sendGmailToAdmin) { mutableStateOf(config.sendGmailToAdmin) }
    var sendToPlayer by remember(config.sendGmailToPlayer) { mutableStateOf(config.sendGmailToPlayer) }
    var webhookUrlInput by remember(config.gmailWebhookUrl) { mutableStateOf(config.gmailWebhookUrl) }
    var gmailStatusMessage by remember { mutableStateOf<String?>(null) }
    var isTestingGmail by remember { mutableStateOf(false) }
    var showAdmin18PlusDialog by remember { mutableStateOf(false) }
    var showAdminAboutDialog by remember { mutableStateOf(false) }
    var showAdminVersionDialog by remember { mutableStateOf(false) }
    val darkThemeKey by repository.darkThemeKey.collectAsState()
    val currentThemeStyle = DarkThemeStyle.fromKey(darkThemeKey)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Theme Dark, 18+ Notice, About & Version Admin Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "⚙️ THEME DARK • ABOUT • 18+ NOTICE • VERSION",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Active Theme: ${currentThemeStyle.label} | v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DarkThemeStyle.entries.forEach { style ->
                            val selected = style == currentThemeStyle
                            Surface(
                                color = if (selected) GoldPrimary.copy(alpha = 0.2f) else DarkSurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) GoldPrimary else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { repository.setDarkThemeStyle(style.key) }
                            ) {
                                Text(
                                    text = style.label.substringBefore(" "),
                                    color = if (selected) GoldLight else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAdmin18PlusDialog = true },
                            border = BorderStroke(1.dp, WarningOrange.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("18+ Notice", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { showAdminAboutDialog = true },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("About", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { showAdminVersionDialog = true },
                            border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("v${BuildConfig.VERSION_NAME}", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        // 📩 Gmail Deposit & Withdrawal Alerts Config Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "📩 GMAIL DEPOSIT & WITHDRAW ALERTS",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = GoldLight)
                                )
                                Text(
                                    text = "Deposit aur Withdrawal par turant Gmail alert bhejein",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = gmailEnabled,
                            onCheckedChange = { gmailEnabled = it },
                            modifier = Modifier.testTag("admin_gmail_master_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = adminGmailInput,
                        onValueChange = { adminGmailInput = it.trim() },
                        label = { Text("Admin Alert Receiving Gmail ID") },
                        placeholder = { Text("techboy8416@gmail.com") },
                        leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GoldPrimary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_alert_gmail_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Admin Gmail par message bhejein", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = sendToAdmin, onCheckedChange = { sendToAdmin = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("User ke Signup Gmail par bhi receipt bhejein", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = sendToPlayer, onCheckedChange = { sendToPlayer = it })
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "AUTO-SEND SETUP (Google Apps Script Webhook)",
                        color = NeonGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Automatic Gmail alerts ke liye Google Apps Script Web App URL yahan save karein.",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = webhookUrlInput,
                        onValueChange = { webhookUrlInput = it.trim() },
                        label = { Text("Gmail Alert Webhook URL (Optional)") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(GmailAlertSender.GOOGLE_APPS_SCRIPT_TEMPLATE))
                            Toast.makeText(context, "✅ Apps Script Code Copied! script.google.com par Web App deploy karein.", Toast.LENGTH_LONG).show()
                        },
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(40.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = GoldLight, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("📋 COPY GOOGLE APPS SCRIPT CODE", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.updateGmailAlertSettings(
                                    isEnabled = gmailEnabled,
                                    adminGmail = adminGmailInput,
                                    sendToPlayer = sendToPlayer,
                                    sendToAdmin = sendToAdmin,
                                    webhookUrl = webhookUrlInput,
                                    isGmailOtpEnabled = config.isGmailOtpEnabled,
                                    requireGmailOtpOnLogin = config.requireGmailOtpOnLogin
                                ) { _, msg ->
                                    gmailStatusMessage = msg
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("SAVE GMAIL SETTINGS", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        OutlinedButton(
                            enabled = !isTestingGmail,
                            onClick = {
                                isTestingGmail = true
                                gmailStatusMessage = "⏳ Testing Gmail alert..."
                                repository.sendTestGmailAlert { ok, msg ->
                                    isTestingGmail = false
                                    gmailStatusMessage = msg
                                    if (!ok && !repository.isSilentAutoGmailConfigured()) {
                                        val brandLabel = if (isMiningOnly) "ANGPT MINING" else "51CLUB"
                                        GmailAlertSender.openGmailAppCompose(
                                            context = context,
                                            recipients = listOf(adminGmailInput),
                                            subject = "✅ Test Gmail Alert - $brandLabel",
                                            body = "Test Gmail Alert from $brandLabel Admin Panel."
                                        )
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.75f).height(48.dp)
                        ) {
                            Text(
                                text = if (isTestingGmail) "SENDING..." else "TEST GMAIL",
                                color = NeonGreen,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (gmailStatusMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = gmailStatusMessage ?: "",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 🔐 OTP Authentication Settings (SMS Firebase / WhatsApp / Gmail)
        item {
            var otpProxyInput by remember(config.otpBackendProxyUrl) { mutableStateOf(config.otpBackendProxyUrl) }
            var waOtpSwitch by remember(config.isWhatsAppOtpEnabled) { mutableStateOf(config.isWhatsAppOtpEnabled) }
            var gmailOtpSwitch by remember(config.isGmailOtpEnabled) { mutableStateOf(config.isGmailOtpEnabled) }
            var testOtpMobile by remember { mutableStateOf("") }
            var otpConfigStatus by remember { mutableStateOf<String?>(null) }
            var isSendingTestOtp by remember { mutableStateOf(false) }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_otp_settings_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Sms, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🔐 OTP AUTHENTICATION SETTINGS (SMS / WA / GMAIL)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = NeonGreen)
                            )
                            Text(
                                text = "Firebase SMS OTP built-in hai; WhatsApp & Gmail OTP ke liye Backend URL set karein",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("WhatsApp OTP Enable karein", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = waOtpSwitch, onCheckedChange = { waOtpSwitch = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gmail OTP Enable karein", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = gmailOtpSwitch, onCheckedChange = { gmailOtpSwitch = it })
                    }

                    OutlinedTextField(
                        value = otpProxyInput,
                        onValueChange = { otpProxyInput = it.trim() },
                        label = { Text("Secure OTP Backend URL (Apps Script / Server)") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_otp_proxy_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.updateOtpBackendProxyUrl(otpProxyInput) { _, msg ->
                                    repository.updateWhatsAppOtpSettings(
                                        isEnabled = waOtpSwitch,
                                        requireOnLogin = config.requireWhatsAppOtpOnLogin,
                                        requireOnSignup = config.requireWhatsAppOtpOnSignup,
                                        adminWhatsAppNumber = config.adminWhatsAppNumber
                                    )
                                    repository.updateGmailAlertSettings(
                                        isEnabled = config.isGmailAlertEnabled,
                                        adminGmail = config.adminAlertGmail,
                                        sendToPlayer = config.sendGmailToPlayer,
                                        sendToAdmin = config.sendGmailToAdmin,
                                        webhookUrl = config.gmailWebhookUrl,
                                        isGmailOtpEnabled = gmailOtpSwitch,
                                        requireGmailOtpOnLogin = config.requireGmailOtpOnLogin
                                    )
                                    otpConfigStatus = msg
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("SAVE OTP SETTINGS", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(GmailAlertSender.GOOGLE_APPS_SCRIPT_TEMPLATE))
                                Toast.makeText(context, "✅ OTP & Gmail Apps Script Code Copied!", Toast.LENGTH_LONG).show()
                            },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = GoldLight, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("SCRIPT", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = testOtpMobile,
                            onValueChange = { if (it.length <= 10) testOtpMobile = it.filter { c -> c.isDigit() } },
                            label = { Text("Test Mobile (10-digit)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = !isSendingTestOtp && testOtpMobile.length == 10,
                            onClick = {
                                isSendingTestOtp = true
                                otpConfigStatus = "⏳ Sending Test WhatsApp OTP..."
                                repository.sendTestWhatsAppOtp(testOtpMobile) { _, msg, _ ->
                                    isSendingTestOtp = false
                                    otpConfigStatus = msg
                                }
                            },
                            border = BorderStroke(1.dp, GoldPrimary),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("TEST OTP", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    if (otpConfigStatus != null) {
                        Text(
                            text = otpConfigStatus ?: "",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3 Merchant UPI IDs + Auto-Rotate Payment Gateway
        item {
            AdminThreeUpiGatewayCard(repository = repository, config = config)
        }

        // Change Admin Master PIN
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("CHANGE ADMIN MASTER PIN", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 4) newPinInput = it },
                        label = { Text("New 4-Digit Master PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val res = repository.resetAdminPin(newPinInput)
                            if (res) {
                                saveMessage = "Master PIN updated to $newPinInput"
                                newPinInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)
                    ) {
                        Text("UPDATE PIN", color = DarkBackground, fontWeight = FontWeight.Bold)
                    }

                    if (saveMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(saveMessage ?: "", color = NeonGreen, fontSize = 12.sp)
                    }
                }
            }
        }

        // Recent Gmail Alert Logs
        item {
            Text(
                text = "📩 GMAIL ALERT LOGS (${emailAlertLogs.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = GoldLight)
            )
        }

        if (emailAlertLogs.isEmpty()) {
            item {
                Text(
                    text = "Abhi tak koi Gmail alert log nahi hai. Deposit ya Withdraw hone par yahan record dikhega.",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        } else {
            items(emailAlertLogs.take(15)) { mailLog ->
                val statusColor = when (mailLog.deliveryStatus) {
                    "SENT_AUTO" -> NeonGreen
                    "FAILED" -> NeonRed
                    else -> GoldLight
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${mailLog.type} • ₹${mailLog.amount.toInt()}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Surface(color = statusColor.copy(alpha = 0.18f), shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = mailLog.deliveryStatus,
                                    color = statusColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text("To: ${mailLog.recipients}", color = GoldLight, fontSize = 10.sp)
                        if (mailLog.detailMessage.isNotBlank()) {
                            Text(mailLog.detailMessage, color = TextSecondary, fontSize = 10.sp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val rcpts = mailLog.recipients.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                GmailAlertSender.openGmailAppCompose(context, rcpts, mailLog.subject, mailLog.body)
                            },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Open in Gmail App", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Security Audit Logs
        item {
            Text("SECURITY AUDIT LOGS", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
        }

        items(auditLogs.take(10)) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(log.action, color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(log.targetUser, color = TextSecondary, fontSize = 11.sp)
                    }
                    Text(log.remarks, color = TextPrimary, fontSize = 11.sp)
                }
            }
        }
    }

    if (showAdmin18PlusDialog) {
        Responsible18PlusDialog(onDismiss = { showAdmin18PlusDialog = false }, isMiningApp = isMiningOnly)
    }
    if (showAdminAboutDialog) {
        AboutAppDialog(onDismiss = { showAdminAboutDialog = false }, isAdminApp = true, isMiningApp = isMiningOnly)
    }
    if (showAdminVersionDialog) {
        VersionInfoDialog(onDismiss = { showAdminVersionDialog = false }, isAdminApp = true, isMiningApp = isMiningOnly)
    }
}

// =============================================================================
// TAB 1: BITCOIN MINING, APY, LIVE VIDEO STREAM & PAYOUT GST CONTROL
// =============================================================================
@Composable
fun AdminMiningInvestControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    val cryptoPositions by repository.cryptoPositions.collectAsState()
    var miningEnabled by remember(config.isCryptoMiningEnabled) { mutableStateOf(config.isCryptoMiningEnabled) }
    var monthlyReturnInput by remember(config.cryptoMonthlyReturnPct) { mutableStateOf(config.cryptoMonthlyReturnPct.toString()) }
    var apyInput by remember(config.btcMiningApyPct) { mutableStateOf(config.btcMiningApyPct.toString()) }
    var hashrateMultInput by remember(config.btcHashrateMultiplier) { mutableStateOf(config.btcHashrateMultiplier.toString()) }
    var liveVideoEnabled by remember(config.isLiveMiningVideoEnabled) { mutableStateOf(config.isLiveMiningVideoEnabled) }
    var liveStreamUrlInput by remember(config.btcLiveStreamUrl) { mutableStateOf(config.btcLiveStreamUrl) }
    var poolLabelInput by remember(config.btcPoolDifficultyLabel) { mutableStateOf(config.btcPoolDifficultyLabel) }
    var withdrawalGstInput by remember(config.withdrawalGstPercent) { mutableStateOf(config.withdrawalGstPercent.toString()) }
    var enabledCoins by remember(config.enabledCryptoCoins) { mutableStateOf(config.enabledCryptoCoins.toSet()) }
    var merchantUpiInput by remember(config.merchantUpiId) { mutableStateOf(config.merchantUpiId) }

    val activePositions = cryptoPositions.filter { it.isActive }
    val activeInvestedTotal = activePositions.sumOf { it.principalInr }
    val totalHashrateGh = activePositions.sumOf { CryptoRoiCalculator.computeEffectiveHashrateGh(it) } *
        (hashrateMultInput.toDoubleOrNull() ?: config.btcHashrateMultiplier)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: Master Bitcoin Mining Pool & APY / Hashrate Control
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BITCOIN MINING & APY CONTROL ₿⚡", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text(
                                text = "Active Pool: ₹${String.format("%.2f", activeInvestedTotal)} (${activePositions.size} rigs • ${String.format("%.1f", totalHashrateGh)} GH/s)",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = miningEnabled,
                            onCheckedChange = { miningEnabled = it },
                            modifier = Modifier.testTag("admin_crypto_master_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = monthlyReturnInput,
                            onValueChange = { raw ->
                                if (raw.all { it.isDigit() || it == '.' }) {
                                    monthlyReturnInput = raw
                                    raw.toDoubleOrNull()?.let { apyInput = String.format(java.util.Locale.US, "%.0f", it * 12.0) }
                                }
                            },
                            label = { Text("Monthly ROI (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_crypto_return_input")
                        )
                        OutlinedTextField(
                            value = apyInput,
                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) apyInput = raw },
                            label = { Text("Live APY Display (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_btc_apy_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(8.0, 10.0, 12.0, 16.0, 20.0).forEach { pct ->
                            val isSel = monthlyReturnInput.toDoubleOrNull() == pct
                            Surface(
                                color = if (isSel) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        monthlyReturnInput = pct.toString()
                                        apyInput = (pct * 12.0).toInt().toString()
                                    }
                            ) {
                                Text(
                                    text = "${pct.toInt()}%/Mo",
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Text("HASHRATE POWER MULTIPLIER (TH/s BOOST)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("0.5", "1.0", "2.0", "3.0", "5.0").forEach { mult ->
                            val isSel = hashrateMultInput.toDoubleOrNull() == mult.toDouble()
                            Surface(
                                color = if (isSel) NeonGreen else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { hashrateMultInput = mult }
                            ) {
                                Text(
                                    text = "${mult}x",
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = poolLabelInput,
                        onValueChange = { poolLabelInput = it },
                        label = { Text("Mining Pool Banner Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Card 2: APY Live Bitcoin Mining Video Stream Control
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("APY LIVE BITCOIN MINING VIDEO 📺", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("Show / Hide Live Mining Rig Video & Stream URL in User App", color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = liveVideoEnabled,
                            onCheckedChange = { liveVideoEnabled = it },
                            modifier = Modifier.testTag("admin_live_mining_video_switch")
                        )
                    }

                    OutlinedTextField(
                        value = liveStreamUrlInput,
                        onValueChange = { liveStreamUrlInput = it.trim() },
                        label = { Text("Live Bitcoin Mining Video Stream URL") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_live_mining_video_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Farm Live" to "https://m.youtube.com/results?search_query=bitcoin+mining+farm+live+4k",
                            "Mempool" to "https://mempool.space/",
                            "BTC Chart" to "https://www.tradingview.com/chart/?symbol=BINANCE:BTCUSDT"
                        ).forEach { (label, url) ->
                            OutlinedButton(
                                onClick = { liveStreamUrlInput = url },
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Text(label, color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Coins ON/OFF, Payout GST % & Merchant UPI ID
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DarkBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = withdrawalGstInput,
                        onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) withdrawalGstInput = raw },
                        label = { Text("Account Payout GST Charge (%, Default 3% — Payout Only)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_withdrawal_gst_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.0, 2.0, 3.0, 5.0, 10.0).forEach { pct ->
                            val isSel = withdrawalGstInput.toDoubleOrNull() == pct
                            Surface(
                                color = if (isSel) WarningOrange else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { withdrawalGstInput = pct.toString() }
                            ) {
                                Text(
                                    text = "${pct.toInt()}%",
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = DarkBorder)
                    Text("SUPPORTED MINING COINS (ON / OFF)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    CryptoCoin.entries.forEach { coin ->
                        val isOn = coin.id in enabledCoins
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${coin.displayName} (${coin.symbol})", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Switch(
                                checked = isOn,
                                onCheckedChange = { checked ->
                                    enabledCoins = if (checked) enabledCoins + coin.id else enabledCoins - coin.id
                                },
                                modifier = Modifier.testTag("admin_coin_switch_${coin.id.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = DarkBorder)
                    OutlinedTextField(
                        value = merchantUpiInput,
                        onValueChange = { merchantUpiInput = it.trim() },
                        label = { Text("Payment Gateway Merchant UPI ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_crypto_upi_input")
                    )

                    Button(
                        onClick = {
                            val retPct = monthlyReturnInput.toDoubleOrNull() ?: 16.0
                            val apyVal = apyInput.toDoubleOrNull() ?: (retPct * 12.0)
                            val multVal = hashrateMultInput.toDoubleOrNull() ?: 1.0
                            val gstPct = withdrawalGstInput.toDoubleOrNull() ?: 3.0
                            repository.updateBitcoinMiningControl(
                                enabled = miningEnabled,
                                monthlyReturnPct = retPct,
                                apyPct = apyVal,
                                hashrateMultiplier = multVal,
                                withdrawalGstPct = gstPct,
                                enabledCoins = enabledCoins.toList(),
                                liveVideoEnabled = liveVideoEnabled,
                                liveStreamUrl = liveStreamUrlInput,
                                poolLabel = poolLabelInput
                            )
                            if (merchantUpiInput.isNotBlank() && merchantUpiInput != config.merchantUpiId) {
                                repository.updateMerchantUpiId(merchantUpiInput)
                            }
                            Toast.makeText(
                                context,
                                "✅ Saved: ${String.format("%.1f", retPct)}%/Mo (${String.format("%.0f", apyVal)}% APY), ${multVal}x Hashrate, LiveVideo=$liveVideoEnabled",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("admin_save_crypto_settings_btn")
                    ) {
                        Text("SAVE BITCOIN MINING & VIDEO SETTINGS", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 2: ACTIVE BITCOIN MINING RIGS MANAGER (CREDIT YIELD / BOOST / SETTLE)
// =============================================================================
@Composable
fun AdminActiveMiningRigsTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    val cryptoPositions by repository.cryptoPositions.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ACTIVE") }

    val activeRigs = remember(cryptoPositions) { cryptoPositions.filter { it.isActive } }
    val totalPrincipal = remember(activeRigs) { activeRigs.sumOf { it.principalInr } }
    val totalAccrued = remember(activeRigs) {
        activeRigs.sumOf { CryptoRoiCalculator.calculateAccruedYield(it) }
    }
    val totalHashrate = remember(activeRigs, config.btcHashrateMultiplier) {
        activeRigs.sumOf { CryptoRoiCalculator.computeEffectiveHashrateGh(it) } * config.btcHashrateMultiplier
    }

    val displayedPositions = remember(cryptoPositions, searchQuery, filterMode) {
        cryptoPositions
            .filter { pos ->
                when (filterMode) {
                    "ACTIVE" -> pos.isActive
                    "SETTLED" -> !pos.isActive
                    else -> true
                }
            }
            .filter { pos ->
                searchQuery.isBlank() ||
                    pos.userMobile.contains(searchQuery, ignoreCase = true) ||
                    pos.planName.contains(searchQuery, ignoreCase = true) ||
                    pos.coinId.contains(searchQuery, ignoreCase = true)
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LIVE BITCOIN MINING FARM OVERVIEW 📊", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(color = DarkCardSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("ACTIVE RIGS", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                Text("${activeRigs.size}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                Text("${String.format("%.1f", totalHashrate)} GH/s", color = GoldLight, fontSize = 10.sp)
                            }
                        }
                        Surface(color = DarkCardSurface, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("POOL TVL", color = TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                Text("₹${totalPrincipal.toInt()}", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                Text("Yield: ₹${String.format("%.2f", totalAccrued)}", color = EmeraldAccent, fontSize = 10.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search by Mobile / Plan / Coin (e.g. BTC)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ACTIVE" to "Active (${activeRigs.size})", "SETTLED" to "Settled", "ALL" to "All (${cryptoPositions.size})").forEach { (key, label) ->
                            val isSel = filterMode == key
                            Surface(
                                color = if (isSel) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { filterMode = key }
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSel) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (displayedPositions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Abhi koi matching Bitcoin mining rig position nahi hai. Jab users Mining Plan buy karenge, toh sabhi rigs yahan live control ke liye dikhenge.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(displayedPositions, key = { it.id }) { pos ->
                val accrued = if (pos.isActive) CryptoRoiCalculator.calculateAccruedYield(pos) else 0.0
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (pos.isActive) NeonGreen.copy(alpha = 0.55f) else DarkBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pos.planName.ifBlank { pos.coinId }} (${pos.coinId})",
                                    color = GoldCream,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = "User: +91 ${pos.userMobile} • ${pos.durationDays.takeIf { it > 0 } ?: (pos.durationMonths * 30)}D @ ${String.format("%.1f", pos.monthlyReturnPct)}%/Mo",
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                            Surface(
                                color = if (pos.isActive) NeonGreen.copy(alpha = 0.16f) else DarkCardSurface,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (pos.isActive) "MINING" else "PAUSED/SETTLED",
                                    color = if (pos.isActive) NeonGreen else TextMuted,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.5.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Principal: ₹${pos.principalInr.toInt()}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Live Yield: ₹${String.format("%.2f", accrued)}", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Claimed: ₹${String.format("%.2f", pos.totalClaimedInr)}", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    val res = repository.adminManageCryptoPosition(pos.id, bonusYieldInr = 100.0)
                                    Toast.makeText(context, res.getOrNull() ?: res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("+₹100 Yield", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            Button(
                                onClick = {
                                    val res = repository.adminManageCryptoPosition(
                                        pos.id,
                                        newMonthlyRatePct = (pos.monthlyReturnPct + 2.0).coerceAtMost(50.0)
                                    )
                                    Toast.makeText(context, res.getOrNull() ?: res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Text("Boost +2%", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val res = repository.adminManageCryptoPosition(pos.id, setActive = !pos.isActive)
                                    Toast.makeText(context, res.getOrNull() ?: res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, WarningOrange),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(0.9f).height(40.dp)
                            ) {
                                Text(if (pos.isActive) "Pause" else "Resume", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                            if (pos.isActive) {
                                OutlinedButton(
                                    onClick = {
                                        val res = repository.adminManageCryptoPosition(pos.id, forceSettle = true)
                                        Toast.makeText(context, res.getOrNull() ?: res.exceptionOrNull()?.message, Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, EmeraldAccent),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    modifier = Modifier.weight(0.9f).height(40.dp)
                                ) {
                                    Text("Settle", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB: UPDATE PLAN PROGRAM MANAGER (ADD / EDIT / TOGGLE / DELETE / SYNC TO APP)
// =============================================================================
@Composable
fun AdminPlanProgramTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTierFilter by remember { mutableStateOf<InvestPlanTier?>(null) }
    var editingPlan by remember { mutableStateOf<DashboardInvestPlan?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val resolvedPlans = remember(config.cryptoMonthlyReturnPct, config.customMiningPlans) {
        DashboardPlanCatalog.resolvePlans(
            monthlyReturnPct = config.cryptoMonthlyReturnPct,
            customPlans = config.customMiningPlans
        )
    }
    val filteredPlans = remember(resolvedPlans, searchQuery, selectedTierFilter) {
        val q = searchQuery.trim().lowercase()
        resolvedPlans.filter { plan ->
            val tierOk = selectedTierFilter == null || plan.tier == selectedTierFilter
            val queryOk = q.isEmpty() ||
                plan.title.lowercase().contains(q) ||
                plan.sectionLabel.lowercase().contains(q) ||
                plan.priceInr.toInt().toString().contains(q) ||
                plan.durationDays.toString().contains(q) ||
                plan.defaultCoin.symbol.lowercase().contains(q)
            tierOk && queryOk
        }
    }
    val enabledCount = remember(resolvedPlans) { resolvedPlans.count { it.isEnabled } }
    val disabledCount = resolvedPlans.size - enabledCount

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("admin_plan_program_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Summary + Add New Plan & Reset Actions
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("UPDATE PLAN PROGRAM MANAGER 📋", color = GoldCream, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text(
                                text = "${resolvedPlans.size} Plans Total • $enabledCount Active • $disabledCount Hidden",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                        Surface(
                            color = if (config.customMiningPlans.isNotEmpty()) GoldPrimary.copy(alpha = 0.16f) else DarkCardSurface,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (config.customMiningPlans.isNotEmpty()) "CUSTOM SYNCED" else "DEFAULT CATALOG",
                                color = if (config.customMiningPlans.isNotEmpty()) GoldPrimary else TextSecondary,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Yahan se aap kisi bhi Mining Plan ka Price (₹), Days Validity, Monthly/Daily Profit %, Coin, ya Name live update kar sakte hain ya naya plan add kar sakte hain.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_add_new_plan_btn")
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("+ ADD NEW PLAN", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                repository.adminResetDefaultMiningPlans()
                                Toast.makeText(context, "Plans reset to default catalog", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, WarningOrange),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_reset_plans_btn")
                        ) {
                            Text("Reset", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }

        // Search & Tier Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Plan by Name, ₹ Price, Days or Coin...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_plan_search_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedTierFilter == null,
                            onClick = { selectedTierFilter = null },
                            label = { Text("All (${resolvedPlans.size})", fontSize = 11.sp) }
                        )
                    }
                    items(InvestPlanTier.entries) { tier ->
                        val tierCount = resolvedPlans.count { it.tier == tier }
                        FilterChip(
                            selected = selectedTierFilter == tier,
                            onClick = { selectedTierFilter = if (selectedTierFilter == tier) null else tier },
                            label = { Text("${tier.label} ($tierCount)", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Plan Cards
        items(filteredPlans, key = { it.id }) { plan ->
            val hourlyProfit = CryptoRoiCalculator.calculateHourlyAccrual(plan.priceInr, plan.monthlyReturnPct)
            Card(
                colors = CardDefaults.cardColors(containerColor = if (plan.isEnabled) DarkSurface else Color(0xFF1A1618)),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (plan.isEnabled) EmeraldAccent.copy(alpha = 0.55f) else DarkBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_plan_card_${plan.id}")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = GoldPrimary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        text = plan.tier.label.uppercase(),
                                        color = GoldPrimary,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = Color(plan.defaultCoin.accentColorHex).copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Text(
                                        text = plan.defaultCoin.symbol,
                                        color = Color(plan.defaultCoin.accentColorHex),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 9.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (plan.hasFixedRate) {
                                    Surface(
                                        color = NeonRed.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = "FIXED ROI",
                                            color = NeonRed,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 8.5.sp,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(plan.title, color = GoldCream, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("${plan.sectionLabel} • ${plan.rigPowerLabel}", color = TextSecondary, fontSize = 10.5.sp)
                        }

                        Switch(
                            checked = plan.isEnabled,
                            onCheckedChange = { checked ->
                                repository.adminToggleMiningPlanEnabled(plan.id, checked)
                                Toast.makeText(
                                    context,
                                    if (checked) "${plan.title} enabled" else "${plan.title} hidden from users",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("admin_plan_toggle_${plan.id}")
                        )
                    }

                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Price", color = TextSecondary, fontSize = 9.5.sp)
                                Text("₹${plan.priceInr.toInt()}", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            }
                            Column {
                                Text("Validity", color = TextSecondary, fontSize = 9.5.sp)
                                Text("${plan.durationDays} Days", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            }
                            Column {
                                Text("Monthly ROI", color = TextSecondary, fontSize = 9.5.sp)
                                Text("${String.format(java.util.Locale.US, "%.1f", plan.monthlyReturnPct)}%/Mo", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Daily / Hourly", color = TextSecondary, fontSize = 9.5.sp)
                                Text(
                                    text = "₹${String.format(java.util.Locale.US, "%.1f", plan.dailyIncomeInr)}/d • ₹${String.format(java.util.Locale.US, "%.1f", hourlyProfit)}/hr",
                                    color = EmeraldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { editingPlan = plan },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("admin_edit_plan_${plan.id}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Update Plan", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val res = repository.adminDeleteMiningPlan(plan.id)
                                res.onSuccess {
                                    Toast.makeText(context, "Deleted ${plan.title}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Delete failed", Toast.LENGTH_SHORT).show()
                                }
                            },
                            border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("admin_delete_plan_${plan.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Plan", tint = NeonRed, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlanProgramEditorDialog(
            initialPlan = null,
            defaultMonthlyPct = config.cryptoMonthlyReturnPct,
            onDismiss = { showCreateDialog = false },
            onSave = { newPlan ->
                val res = repository.adminSaveMiningPlan(newPlan)
                res.onSuccess { saved ->
                    showCreateDialog = false
                    Toast.makeText(context, "✅ Added Plan: ${saved.title} (₹${saved.priceInr.toInt()})", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Unable to save plan", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    editingPlan?.let { target ->
        PlanProgramEditorDialog(
            initialPlan = target,
            defaultMonthlyPct = config.cryptoMonthlyReturnPct,
            onDismiss = { editingPlan = null },
            onSave = { updated ->
                val res = repository.adminSaveMiningPlan(updated)
                res.onSuccess { saved ->
                    editingPlan = null
                    Toast.makeText(context, "✅ Updated Plan: ${saved.title} • ₹${saved.priceInr.toInt()} • ${saved.durationDays}D @ ${saved.monthlyReturnPct}%", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Unable to update plan", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
private fun PlanProgramEditorDialog(
    initialPlan: DashboardInvestPlan?,
    defaultMonthlyPct: Double,
    onDismiss: () -> Unit,
    onSave: (DashboardInvestPlan) -> Unit
) {
    val isEdit = initialPlan != null
    var title by remember(initialPlan) { mutableStateOf(initialPlan?.title ?: "") }
    var sectionLabel by remember(initialPlan) { mutableStateOf(initialPlan?.sectionLabel ?: "") }
    var ribbonBadge by remember(initialPlan) { mutableStateOf(initialPlan?.ribbonBadge ?: "★ Custom Plan") }
    var tier by remember(initialPlan) { mutableStateOf(initialPlan?.tier ?: InvestPlanTier.NORMAL) }
    var defaultCoin by remember(initialPlan) { mutableStateOf(initialPlan?.defaultCoin ?: CryptoCoin.BTC) }
    var priceText by remember(initialPlan) { mutableStateOf(initialPlan?.priceInr?.toInt()?.toString() ?: "5000") }
    var daysText by remember(initialPlan) { mutableStateOf(initialPlan?.durationDays?.toString() ?: "60") }
    var rateText by remember(initialPlan) { mutableStateOf((initialPlan?.monthlyReturnPct ?: defaultMonthlyPct).toString()) }
    var rigPower by remember(initialPlan) { mutableStateOf(initialPlan?.rigPowerLabel ?: "180 GH/s ASIC") }
    var isCompounded by remember(initialPlan) { mutableStateOf(initialPlan?.isCompounded ?: false) }
    var hasFixedRate by remember(initialPlan) { mutableStateOf(initialPlan?.hasFixedRate ?: true) }
    var isEnabled by remember(initialPlan) { mutableStateOf(initialPlan?.isEnabled ?: true) }

    val parsedPrice = (priceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val parsedDays = (daysText.toIntOrNull() ?: 30).coerceIn(1, 1095)
    val parsedRate = (rateText.toDoubleOrNull() ?: defaultMonthlyPct).coerceIn(0.5, 200.0)
    val previewPlan = DashboardInvestPlan(
        id = initialPlan?.id ?: "plan_${System.currentTimeMillis()}",
        title = title.ifBlank { "Preview" },
        sectionLabel = sectionLabel,
        ribbonBadge = ribbonBadge,
        tier = tier,
        defaultCoin = defaultCoin,
        priceInr = parsedPrice,
        durationDays = parsedDays,
        monthlyReturnPct = parsedRate,
        isCompounded = isCompounded,
        rigPowerLabel = rigPower,
        hasFixedRate = hasFixedRate,
        isEnabled = isEnabled
    )
    val previewHourly = CryptoRoiCalculator.calculateHourlyAccrual(parsedPrice, parsedRate)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = GoldCream,
        title = {
            Text(
                text = if (isEdit) "UPDATE PLAN PROGRAM ✏️" else "ADD NEW MINING PLAN ➕",
                fontWeight = FontWeight.Black,
                fontSize = 15.sp
            )
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 460.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Plan Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("plan_editor_title_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) priceText = raw },
                            label = { Text("Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("plan_editor_price_input")
                        )
                        OutlinedTextField(
                            value = daysText,
                            onValueChange = { raw -> if (raw.all { it.isDigit() }) daysText = raw },
                            label = { Text("Validity (Days)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("plan_editor_days_input")
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { raw -> if (raw.all { it.isDigit() || it == '.' }) rateText = raw },
                            label = { Text("Monthly ROI (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("plan_editor_rate_input")
                        )
                        OutlinedTextField(
                            value = rigPower,
                            onValueChange = { rigPower = it },
                            label = { Text("Rig Power") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sectionLabel,
                            onValueChange = { sectionLabel = it },
                            label = { Text("Section Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ribbonBadge,
                            onValueChange = { ribbonBadge = it },
                            label = { Text("Ribbon Badge") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Text("Plan Tier Category", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(InvestPlanTier.entries) { t ->
                            FilterChip(
                                selected = tier == t,
                                onClick = { tier = t },
                                label = { Text(t.label, fontSize = 10.5.sp) }
                            )
                        }
                    }
                }
                item {
                    Text("Default Coin", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CryptoCoin.entries) { c ->
                            FilterChip(
                                selected = defaultCoin == c,
                                onClick = { defaultCoin = c },
                                label = { Text(c.symbol, fontSize = 10.5.sp) }
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lock Custom ROI% (Fixed)", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = hasFixedRate, onCheckedChange = { hasFixedRate = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Compounded Monthly", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = isCompounded, onCheckedChange = { isCompounded = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active / Visible in User App", color = TextPrimary, fontSize = 12.sp)
                        Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
                    }
                }
                item {
                    Surface(
                        color = EmeraldVelvetSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("LIVE PAYOUT PREVIEW", color = EmeraldAccent, fontWeight = FontWeight.Black, fontSize = 10.sp)
                            Text(
                                text = "Hourly: +₹${String.format(java.util.Locale.US, "%.2f", previewHourly)}/hr • Daily: +₹${String.format(java.util.Locale.US, "%.2f", previewPlan.dailyIncomeInr)}/day",
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Maturity (${parsedDays}D): ₹${String.format(java.util.Locale.US, "%,.0f", previewPlan.totalMaturityInr)}",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewPlan) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                modifier = Modifier.testTag("plan_editor_save_btn")
            ) {
                Text(if (isEdit) "Save Changes" else "Add Plan", color = DarkBackground, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

// =============================================================================
// TAB: NPCI e-NACH & AADHAAR e-MANDATE CONTROL
// =============================================================================
@Composable
fun AdminENachMandateTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    val mandates by repository.eNachMandates.collectAsState()

    var eNachEnabled by remember(config.isENachMandateEnabled) { mutableStateOf(config.isENachMandateEnabled) }
    var manualENachApproval by remember(config.requireManualENachApproval) { mutableStateOf(config.requireManualENachApproval) }
    var filterStatus by remember { mutableStateOf("ALL") }

    val activeMandatesCount = mandates.count { it.status == ENachMandateStatus.ACTIVE }
    val pendingMandatesCount = mandates.count {
        it.status == ENachMandateStatus.PENDING_ADMIN || it.status == ENachMandateStatus.PENDING_ESIGN
    }
    val totalAutoDebitedInr = mandates.sumOf { it.totalDebitedInr }

    val filteredMandates = remember(mandates, filterStatus) {
        when (filterStatus) {
            "PENDING" -> mandates.filter {
                it.status == ENachMandateStatus.PENDING_ADMIN || it.status == ENachMandateStatus.PENDING_ESIGN
            }
            "ACTIVE" -> mandates.filter { it.status == ENachMandateStatus.ACTIVE }
            "OTHER" -> mandates.filter {
                it.status == ENachMandateStatus.PAUSED ||
                    it.status == ENachMandateStatus.REJECTED ||
                    it.status == ENachMandateStatus.CANCELLED
            }
            else -> mandates
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Card 1: NPCI e-NACH & Aadhaar e-Mandate Master Controls
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NPCI e-NACH & AADHAAR e-MANDATE CONTROL 🏦",
                                color = GoldCream,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "ANGPT MINING only (51CLUB unaffected)",
                                color = EmeraldAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            )
                        }
                        val badgeColor = if (eNachEnabled) NeonGreen else WarningOrange
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = if (eNachEnabled) "NPCI ACTIVE" else "PAUSED",
                                color = badgeColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable NPCI e-NACH & Aadhaar e-Mandate", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Allow ANGPT MINING users to link bank & Aadhaar e-Mandate for SIP top-ups", color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = eNachEnabled,
                            onCheckedChange = { eNachEnabled = it },
                            modifier = Modifier.testTag("admin_enach_enabled_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Manual Admin Approval for e-NACH", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Hold e-Sign OTP verified mandates in PENDING_ADMIN until approved", color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = manualENachApproval,
                            onCheckedChange = { manualENachApproval = it },
                            modifier = Modifier.testTag("admin_enach_manual_approval_switch")
                        )
                    }

                    Button(
                        onClick = {
                            repository.updateENachAdminConfig(
                                isENachMandateEnabled = eNachEnabled,
                                requireManualENachApproval = manualENachApproval
                            )
                            Toast.makeText(
                                context,
                                "Saved e-NACH=${if (eNachEnabled) "ON" else "OFF"}, ManualApprove=${if (manualENachApproval) "ON" else "OFF"}",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_save_enach_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Save e-NACH Settings",
                            tint = DarkBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SAVE e-NACH SETTINGS", color = DarkBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // Card 2: e-NACH Mandates Overview & Filter
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "REGISTERED e-NACH MANDATES (${mandates.size})",
                        color = GoldCream,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Active", color = TextSecondary, fontSize = 10.sp)
                                Text("$activeMandatesCount", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }
                        }
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Pending", color = TextSecondary, fontSize = 10.sp)
                                Text("$pendingMandatesCount", color = WarningOrange, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            }
                        }
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Auto-Debited", color = TextSecondary, fontSize = 10.sp)
                                Text(
                                    text = "₹${String.format(Locale.US, "%,.0f", totalAutoDebitedInr)}",
                                    color = GoldPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ALL", "PENDING", "ACTIVE", "OTHER").forEach { mode ->
                            val selected = filterStatus == mode
                            FilterChip(
                                selected = selected,
                                onClick = { filterStatus = mode },
                                label = { Text(mode, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_enach_filter_${mode.lowercase(Locale.US)}")
                            )
                        }
                    }
                }
            }
        }

        if (filteredMandates.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No e-NACH mandates found in $filterStatus filter.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }
        } else {
            items(filteredMandates, key = { it.id }) { mandate ->
                val statusColor = Color(mandate.status.colorHex)
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_enach_mandate_card_${mandate.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${mandate.bankName} • ${mandate.maskedAccountNumber}",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "UMRN: ${mandate.umrn} • IFSC: ${mandate.ifscCode}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = mandate.status.label,
                                    color = statusColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Holder: ${mandate.accountHolderName} • Mobile: ${mandate.userMobile}",
                            color = GoldLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Max Limit: ₹${String.format(Locale.US, "%,.0f", mandate.maxAmountInr)} (${mandate.frequency.label}) • Mode: ${mandate.authMode.label}",
                            color = TextPrimary,
                            fontSize = 12.sp
                        )
                        if (mandate.aadhaarMasked.isNotBlank()) {
                            Text(
                                text = "Aadhaar e-Sign: ${mandate.aadhaarMasked}${if (mandate.eSignTxnRef.isNotBlank()) " • Ref: ${mandate.eSignTxnRef}" else ""}",
                                color = NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Debits: ${mandate.totalDebitsCount}x (₹${String.format(Locale.US, "%,.2f", mandate.totalDebitedInr)}) • ${mandate.remarks}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (mandate.status != ENachMandateStatus.ACTIVE && mandate.status != ENachMandateStatus.CANCELLED) {
                                Button(
                                    onClick = {
                                        val res = repository.adminUpdateENachMandateStatus(
                                            mandateId = mandate.id,
                                            newStatus = ENachMandateStatus.ACTIVE,
                                            remarks = "Approved & Activated by Admin"
                                        )
                                        Toast.makeText(
                                            context,
                                            if (res.isSuccess) "Mandate ${mandate.umrn} Activated" else (res.exceptionOrNull()?.message ?: "Error"),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_enach_approve_${mandate.id}")
                                ) {
                                    Text("Approve", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                            }
                            if (mandate.status == ENachMandateStatus.ACTIVE) {
                                OutlinedButton(
                                    onClick = {
                                        repository.adminUpdateENachMandateStatus(
                                            mandateId = mandate.id,
                                            newStatus = ENachMandateStatus.PAUSED,
                                            remarks = "Paused by Admin"
                                        )
                                        Toast.makeText(context, "Mandate ${mandate.umrn} Paused", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, WarningOrange),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_enach_pause_${mandate.id}")
                                ) {
                                    Text("Pause", color = WarningOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            if (mandate.status != ENachMandateStatus.REJECTED && mandate.status != ENachMandateStatus.CANCELLED) {
                                val nextBadStatus = if (mandate.status == ENachMandateStatus.ACTIVE) {
                                    ENachMandateStatus.CANCELLED
                                } else {
                                    ENachMandateStatus.REJECTED
                                }
                                OutlinedButton(
                                    onClick = {
                                        repository.adminUpdateENachMandateStatus(
                                            mandateId = mandate.id,
                                            newStatus = nextBadStatus,
                                            remarks = if (nextBadStatus == ENachMandateStatus.CANCELLED) "Revoked by Admin" else "Rejected by Admin"
                                        )
                                        Toast.makeText(context, "Updated ${mandate.umrn} -> ${nextBadStatus.label}", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, NeonRed),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_enach_reject_${mandate.id}")
                                ) {
                                    Text(
                                        text = if (nextBadStatus == ENachMandateStatus.CANCELLED) "Revoke" else "Reject",
                                        color = NeonRed,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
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



