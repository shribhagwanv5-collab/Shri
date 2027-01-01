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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.GameRepository
import com.example.model.*
import com.example.ui.components.AdminDndControlCard
import com.example.ui.components.AdminIncomingCallOverlay
import com.example.ui.components.DirectSupportCallDialog
import com.example.ui.components.GameLogoBadge
import com.example.ui.components.GameLogoType
import com.example.ui.components.PaymentRingtoneAlertCard
import com.example.ui.theme.*
import com.example.util.ChatAttachmentHelper
import com.example.util.ChatAttachmentPayload
import com.example.util.ChatDocumentAttachmentCard
import com.example.util.EmailApiServiceOption
import com.example.util.GmailAlertSender
import com.example.util.GmailOtpProviderOption
import com.example.util.ImageUtils
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AdminTab {
    AVIATOR,
    COLOR_PARITY,
    CRICKET,
    ALL_GAMES,
    LUDO,
    BANNERS_BROADCAST,
    BALANCE_CONTROL,
    USERS,
    GAME_HISTORY,
    APPROVALS,
    STATEMENT,
    REFUNDS,
    BONUS_REWARDS,
    LIVE_CHATS,
    BITCOIN_MINING,
    PLAN_PROGRAM,
    MINING_RIGS,
    ENACH_MANDATE,
    OPERATIONS_HUB,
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
    var selectedTab by rememberSaveable { mutableStateOf(AdminTab.AVIATOR) }
    var gameHistoryTargetPlayer by remember { mutableStateOf("") }
    val adminConfig by repository.adminConfig.collectAsState()
    val isCloudConnected by repository.isCloudConnected.collectAsState()
    val cloudSyncError by repository.cloudSyncError.collectAsState()

    val visibleTabs = remember(isMiningOnly) {
        if (isMiningOnly) {
            AdminTab.entries.toList()
        } else {
            listOf(
                AdminTab.AVIATOR,
                AdminTab.COLOR_PARITY,
                AdminTab.CRICKET,
                AdminTab.ALL_GAMES,
                AdminTab.LUDO,
                AdminTab.BANNERS_BROADCAST,
                AdminTab.BALANCE_CONTROL,
                AdminTab.USERS,
                AdminTab.GAME_HISTORY,
                AdminTab.APPROVALS,
                AdminTab.STATEMENT,
                AdminTab.REFUNDS,
                AdminTab.BONUS_REWARDS,
                AdminTab.LIVE_CHATS,
                AdminTab.OPERATIONS_HUB,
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
                    val adminSealRequest = remember {
                        ImageRequest.Builder(context)
                            .data(R.drawable.img_club51_luxury_seal_1796646848497)
                            .size(120, 120)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = adminSealRequest,
                        contentDescription = "51CLUB Admin Logo",
                        contentScale = ContentScale.Crop,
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

        if (!isMiningOnly) {
            val masterMode = adminConfig.nonAviatorMasterMode.ifBlank { "NO" }
            val (badgeText, badgeColor) = when (masterMode) {
                "YES" -> "1. YES ✅ (Player Jiitega)" to NeonGreen
                "RANDOM_STEALTH" -> "3. RANDOM 🎲 (Stealth Loss)" to GoldPrimary
                else -> "2. NO ❌ (Player Harega)" to NeonRed
            }
            Surface(
                color = Color(0xFF161D2F),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { selectedTab = AdminTab.ALL_GAMES }
                    .testTag("admin_non_aviator_quick_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "🎯 All Games (Aviator छोड़ के):",
                        color = GoldLight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "$badgeText • Tap ▾",
                            color = badgeColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        val usersCount by remember(repository) {
            repository.allUsers.map { it.size }.distinctUntilChanged()
        }.collectAsState(initial = repository.allUsers.value.size)
        val pendingMandateCount by remember(repository) {
            repository.eNachMandates.map { list ->
                list.count {
                    it.status == ENachMandateStatus.PENDING_ADMIN || it.status == ENachMandateStatus.PENDING_ESIGN
                }
            }.distinctUntilChanged()
        }.collectAsState(initial = 0)
        val pendingApprovalsCount by remember(repository, isMiningOnly) {
            repository.transactions.map { txns ->
                txns.count {
                    (isMiningOnly || !repository.isMiningTransaction(it)) &&
                        it.type != TransactionType.MOBILE_RECHARGE &&
                        it.status == TransactionStatus.PENDING
                }
            }.distinctUntilChanged()
        }.collectAsState(initial = 0)
        val refundsTabCount by remember(repository, isMiningOnly) {
            repository.transactions.map { txns ->
                txns.count {
                    (isMiningOnly || !repository.isMiningTransaction(it)) && repository.isRefundEntry(it)
                }
            }.distinctUntilChanged()
        }.collectAsState(initial = 0)
        val supportMessagesCount by remember(repository) {
            repository.supportMessages.map { it.size }.distinctUntilChanged()
        }.collectAsState(initial = repository.supportMessages.value.size)

        val activeTab = if (selectedTab in visibleTabs) selectedTab else visibleTabs.first()
        val selectedIndex = visibleTabs.indexOf(activeTab).coerceAtLeast(0)

        // Live Incoming Support Call banner visible on ANY Admin tab when DND is OFF
        AdminIncomingCallOverlay(repository = repository)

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
                    AdminTab.CRICKET -> "Cricket 🏏"
                    AdminTab.ALL_GAMES -> "All 51CLUB Games 🎮"
                    AdminTab.LUDO -> "Ludo 1v1 🎲"
                    AdminTab.BANNERS_BROADCAST -> "Banners & Notice 🖼️"
                    AdminTab.BALANCE_CONTROL -> "पैसा जोड़ें / काटें 💰"
                    AdminTab.USERS -> "Users ($usersCount) 👥"
                    AdminTab.GAME_HISTORY -> "Game History 🎮"
                    AdminTab.APPROVALS -> "Approvals ($pendingApprovalsCount) ✅"
                    AdminTab.STATEMENT -> "Statement 📊"
                    AdminTab.REFUNDS -> "Refunds ($refundsTabCount) 💸"
                    AdminTab.BONUS_REWARDS -> "Bonus & Referrals 🎁"
                    AdminTab.LIVE_CHATS -> "Live Support ($supportMessagesCount) 💬"
                    AdminTab.BITCOIN_MINING -> "Bitcoin Mining ₿⚡"
                    AdminTab.PLAN_PROGRAM -> "Plan Program 📋"
                    AdminTab.MINING_RIGS -> "Active Rigs & APY 📊"
                    AdminTab.ENACH_MANDATE -> "e-NACH & Aadhaar ($pendingMandateCount) 🏦"
                    AdminTab.OPERATIONS_HUB -> "Ops & Reports 🛡️"
                    AdminTab.SYSTEM -> "Settings ⚙️"
                }
                Tab(
                    selected = activeTab == tab,
                    onClick = {
                        if (tab != AdminTab.GAME_HISTORY) {
                            gameHistoryTargetPlayer = ""
                        }
                        selectedTab = tab
                    },
                    text = { Text(tabLabel) }
                )
            }
        }

        when (activeTab) {
            AdminTab.AVIATOR -> AviatorControlTabHost(repository, adminConfig, isMiningOnly)
            AdminTab.COLOR_PARITY -> ColorParityControlTab(repository, adminConfig)
            AdminTab.CRICKET -> AdminCricketControlTab(repository, adminConfig)
            AdminTab.ALL_GAMES -> NewGamesControlTab(repository, adminConfig)
            AdminTab.LUDO -> LudoDedicatedControlTab(repository, adminConfig)
            AdminTab.BANNERS_BROADCAST -> BannersAndBroadcastTab(repository, adminConfig)
            AdminTab.BALANCE_CONTROL -> DepositLimitsControlTabHost(repository, adminConfig)
            AdminTab.USERS -> UsersControlTabHost(
                repository = repository,
                isCloudConnected = isCloudConnected,
                cloudSyncError = cloudSyncError,
                onViewPlayerGameHistory = { mobile ->
                    gameHistoryTargetPlayer = mobile
                    selectedTab = AdminTab.GAME_HISTORY
                }
            )
            AdminTab.GAME_HISTORY -> AdminAllGameHistoryTab(
                repository = repository,
                initialSearchQuery = gameHistoryTargetPlayer
            )
            AdminTab.APPROVALS -> ApprovalsTabHost(repository, isMiningOnly)
            AdminTab.STATEMENT -> AdminStatementTabHost(repository, isMiningOnly, adminConfig)
            AdminTab.REFUNDS -> AdminRefundManagementTabHost(repository, isMiningOnly)
            AdminTab.BONUS_REWARDS -> BonusControlTabHost(repository, adminConfig)
            AdminTab.LIVE_CHATS -> LiveSupportChatsTabHost(repository)
            AdminTab.BITCOIN_MINING -> AdminMiningInvestControlTab(repository, adminConfig)
            AdminTab.PLAN_PROGRAM -> AdminPlanProgramTab(repository, adminConfig)
            AdminTab.MINING_RIGS -> AdminActiveMiningRigsTab(repository, adminConfig)
            AdminTab.ENACH_MANDATE -> AdminENachMandateTab(repository, adminConfig)
            AdminTab.OPERATIONS_HUB -> AdminOperationsHubTabHost(repository, adminConfig, isMiningOnly) { target ->
                selectedTab = target
            }
            AdminTab.SYSTEM -> SystemSettingsTabHost(repository, adminConfig)
        }
    }
}

@Composable
private fun rememberVisibleAdminTransactions(
    repository: GameRepository,
    isMiningOnly: Boolean
): List<TransactionRecord> {
    val transactions by repository.transactions.collectAsState()
    return remember(transactions, isMiningOnly) {
        if (isMiningOnly) transactions else transactions.filterNot { repository.isMiningTransaction(it) }
    }
}

@Composable
private fun AviatorControlTabHost(
    repository: GameRepository,
    config: AdminConfig,
    isMiningOnly: Boolean
) {
    val users by repository.allUsers.collectAsState()
    val visibleTransactions = rememberVisibleAdminTransactions(repository, isMiningOnly)
    val aviatorState by repository.aviatorState.collectAsState()
    AviatorControlTab(repository, config, aviatorState, users, visibleTransactions)
}

@Composable
private fun DepositLimitsControlTabHost(
    repository: GameRepository,
    config: AdminConfig
) {
    val users by repository.allUsers.collectAsState()
    DepositLimitsControlTab(repository, config, users)
}

@Composable
private fun UsersControlTabHost(
    repository: GameRepository,
    isCloudConnected: Boolean,
    cloudSyncError: String?,
    onViewPlayerGameHistory: (String) -> Unit = {}
) {
    val users by repository.allUsers.collectAsState()
    UsersControlTab(repository, users, isCloudConnected, cloudSyncError, onViewPlayerGameHistory)
}

@Composable
private fun ApprovalsTabHost(
    repository: GameRepository,
    isMiningOnly: Boolean
) {
    val users by repository.allUsers.collectAsState()
    val visibleTransactions = rememberVisibleAdminTransactions(repository, isMiningOnly)
    ApprovalsTab(repository, visibleTransactions, users)
}

@Composable
private fun AdminStatementTabHost(
    repository: GameRepository,
    isMiningOnly: Boolean,
    config: AdminConfig
) {
    val users by repository.allUsers.collectAsState()
    val visibleTransactions = rememberVisibleAdminTransactions(repository, isMiningOnly)
    AdminStatementTab(repository, visibleTransactions, users, config)
}

@Composable
private fun AdminRefundManagementTabHost(
    repository: GameRepository,
    isMiningOnly: Boolean
) {
    val users by repository.allUsers.collectAsState()
    val visibleTransactions = rememberVisibleAdminTransactions(repository, isMiningOnly)
    AdminRefundManagementTab(repository, visibleTransactions, users)
}

@Composable
private fun BonusControlTabHost(
    repository: GameRepository,
    config: AdminConfig
) {
    val users by repository.allUsers.collectAsState()
    BonusControlTab(repository, config, users)
}

@Composable
private fun LiveSupportChatsTabHost(repository: GameRepository) {
    val supportMessages by repository.supportMessages.collectAsState()
    LiveSupportChatsTab(repository, supportMessages)
}

@Composable
private fun AdminOperationsHubTabHost(
    repository: GameRepository,
    config: AdminConfig,
    isMiningOnly: Boolean,
    onOpenTab: (AdminTab) -> Unit
) {
    val users by repository.allUsers.collectAsState()
    val visibleTransactions = rememberVisibleAdminTransactions(repository, isMiningOnly)
    AdminOperationsHubTab(
        repository = repository,
        config = config,
        users = users,
        transactions = visibleTransactions,
        onOpenTab = onOpenTab
    )
}

@Composable
private fun SystemSettingsTabHost(
    repository: GameRepository,
    config: AdminConfig
) {
    val auditLogs by repository.auditLogs.collectAsState()
    val emailAlertLogs by repository.emailAlertLogs.collectAsState()
    SystemSettingsTab(repository, config, auditLogs, emailAlertLogs)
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
        // 🎯 #1 UNIFIED MASTER CONTROL FOR ALL NON-AVIATOR GAMES (Aviator को छोड़कर सभी गेम एक जगह से)
        item {
            val activeMaster = config.nonAviatorMasterMode.ifBlank { "NO" }
            val (statusLabel, statusColor, statusDesc) = when (activeMaster) {
                "YES" -> Triple(
                    "1. YES ✅ ACTIVE — Player Jiitega",
                    NeonGreen,
                    "Aviator को छोड़कर बाकी सभी 100+ गेम्स में Player जीतेगा। Aviator की सेटिंग अलग और सुरक्षित है।"
                )
                "RANDOM_STEALTH" -> Triple(
                    "3. RANDOM STEALTH 🎲 ACTIVE — पता भी न चले और Player हारे",
                    GoldPrimary,
                    "हर राउंड में अलग-अलग वैरिएशन (1.1x–1.8x क्रैश, नियर-मिस कार्ड्स, 0.5x/0x स्पिन व छोटे ₹80 से कम दांव पर कभी-कभी छोटा 1x झांसा) ताकि कस्टमर को शक न हो और ओवरऑल Player हारे।"
                )
                else -> Triple(
                    "2. NO ❌ ACTIVE — Player Harega",
                    NeonRed,
                    "Aviator को छोड़कर बाकी सभी 100+ गेम्स में House जीतेगा (Player हारेगा)। Aviator की सेटिंग सुरक्षित है।"
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF14182B)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.6.dp,
                    Brush.horizontalGradient(listOf(GoldPrimary, statusColor))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_non_aviator_master_card")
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
                            Text(
                                text = "🎯 ALL GAMES MASTER CONTROL (Aviator को छोड़कर)",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "50 New Games, Car Racing, Color, Ludo, Cricket, Casino, Slots — सब 1 जगह से कंट्रोल (Aviator को छोड़कर)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Surface(
                            color = Color(0xFF1E293B),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DarkBorder)
                        ) {
                            Text(
                                text = "✈️ Aviator Safe",
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = statusDesc,
                                color = TextPrimary.copy(alpha = 0.88f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.setAllNonAviatorGamesControl("YES")
                                Toast.makeText(
                                    context,
                                    "1. YES ✅ Set: All Non-Aviator Games -> Player Wins!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeMaster == "YES") NeonGreen else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = if (activeMaster == "YES") BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("admin_non_aviator_yes_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "1. YES ✅",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = if (activeMaster == "YES") DarkBackground else TextPrimary
                                )
                                Text(
                                    text = "Player Jiitega",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeMaster == "YES") DarkBackground else TextSecondary
                                )
                            }
                        }

                        Button(
                            onClick = {
                                repository.setAllNonAviatorGamesControl("NO")
                                Toast.makeText(
                                    context,
                                    "2. NO ❌ Set: All Non-Aviator Games -> Player Loses!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeMaster == "NO") NeonRed else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = if (activeMaster == "NO") BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("admin_non_aviator_no_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "2. NO ❌",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = if (activeMaster == "NO") Color.White else TextPrimary
                                )
                                Text(
                                    text = "Player Harega",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeMaster == "NO") Color.White.copy(alpha = 0.9f) else TextSecondary
                                )
                            }
                        }

                        Button(
                            onClick = {
                                repository.setAllNonAviatorGamesControl("RANDOM_STEALTH")
                                Toast.makeText(
                                    context,
                                    "3. RANDOM 🎲 Set: Stealth Lose (पता न चले • Player हारे)!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeMaster == "RANDOM_STEALTH") GoldPrimary else DarkSurfaceVariant
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = if (activeMaster == "RANDOM_STEALTH") BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, DarkBorder),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("admin_non_aviator_random_btn")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "3. RANDOM 🎲",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    color = if (activeMaster == "RANDOM_STEALTH") DarkBackground else TextPrimary
                                )
                                Text(
                                    text = "चुपके से हारे",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeMaster == "RANDOM_STEALTH") DarkBackground else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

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
                                "ALL" to "ALL (57)",
                                "WINFIX" to "⚡ WINFIX.ONE (8)",
                                "CORE_20" to "⭐ CORE 20 (#1-20)",
                                "NEW_26" to "🎰 EXTENDED (#21-57)",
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

                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 ऊपर दिए गए 'ALL GAMES MASTER CONTROL (Aviator को छोड़कर)' से 1 YES / 2 NO / 3 RANDOM एक क्लिक में सभी गेम्स पर लागू होता है। Aviator नीचे से या Aviator टैब से अलग कंट्रोल करें।",
                            color = GoldLight,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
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

        // Section: Car Racing Aviator Rigging & Switch
        if (showCoreCard("Car Racing Aviator कार रेसिंग एविएटर")) item {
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
                        Text("🏎️ CAR RACING AVIATOR CONTROL", fontWeight = FontWeight.Black, color = RoyalBlue, fontSize = 14.sp)
                        Switch(
                            checked = config.isCarRacingEnabled,
                            onCheckedChange = { repository.toggleNewGame("carRacing", it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = RoyalBlue)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("खिलाड़ी जीतेगा कि हारेगा? (Car Racing Aviator Outcome):", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    val carMode = config.carRacingOutcomeMode.ifBlank { if (config.carRacingPlayerWins) "PLAYER_WIN" else "HOUSE_WIN" }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                repository.setCarRacingOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Car Racing Aviator: YES (High 4.5x–18.5x)", Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, "❌ Car Racing Aviator: NO (Early Crash)", Toast.LENGTH_SHORT).show()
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
                                Toast.makeText(context, "⚖️ Car Racing Aviator: FAIR RNG", Toast.LENGTH_SHORT).show()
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

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "🎯 Forced Car Crash Target (${config.carRacingForcedCrash?.let { "${it}x" } ?: "AUTO"}):",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf<Double?>(null, 1.10, 1.50, 2.50, 5.00, 10.0).forEach { target ->
                            val isSelected = config.carRacingForcedCrash == target
                            Surface(
                                color = if (isSelected) GoldPrimary else DarkSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isSelected) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        repository.setCarRacingForcedCrash(target)
                                        Toast.makeText(
                                            context,
                                            target?.let { "🏎️ Forced Crash @ ${it}x" } ?: "🏎️ Auto Crash Mode Restored",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .testTag("admin_car_crash_target_${target?.toString() ?: "auto"}")
                            ) {
                                Text(
                                    text = target?.let { "${it}x" } ?: "AUTO",
                                    color = if (isSelected) DarkBackground else TextPrimary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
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

                    Spacer(modifier = Modifier.height(14.dp))
                    AdminCricketMatchManagerSection(repository = repository, config = config)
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
    val balanceListState = rememberLazyListState()

    val sortedBalanceUsers = remember(users, balanceSearchQuery) {
        val dummyMobiles = setOf("9876543210", "9823001122", "9711883344")
        val filtered = if (balanceSearchQuery.isBlank()) users else users.filter {
            it.name.contains(balanceSearchQuery, ignoreCase = true) ||
                it.mobileNumber.contains(balanceSearchQuery) ||
                it.id.contains(balanceSearchQuery, ignoreCase = true)
        }
        // Stable sort order so adding/deducting money never jumps a player's card to another row
        filtered.sortedWith(
            compareBy<User> { it.mobileNumber in dummyMobiles }
                .thenBy { it.name.lowercase() }
                .thenBy { it.mobileNumber }
        )
    }

    LazyColumn(
        state = balanceListState,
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
                            Text("Dep: ₹${user.wallet.depositBalance.toInt()} | Winning: ₹${user.wallet.winningsBalance.toInt()}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            Text("WINNING CUT", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp, maxLines = 1, softWrap = false)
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
                                "Total: ₹${String.format("%.2f", target.wallet.totalBalance)} | Dep: ₹${target.wallet.depositBalance.toInt()} | Winning: ₹${target.wallet.winningsBalance.toInt()}",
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
                        listOf("DEPOSIT" to "Deposit", "WINNINGS" to "Winning", "BONUS" to "Bonus").forEach { (typeKey, typeLabel) ->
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
// TAB: LIVE SUPPORT CHATS (Full-width player list + full-screen chat dialog)
// =============================================================================
private data class SupportThreadSummary(
    val mobile: String,
    val playerName: String,
    val category: SupportChatCategory,
    val agentName: String,
    val lastMessagePreview: String,
    val lastTimestamp: Long,
    val messageCount: Int
)

private fun supportCategoryColor(category: SupportChatCategory): Color = when (category) {
    SupportChatCategory.DEPOSIT -> NeonGreen
    SupportChatCategory.WITHDRAWAL -> GoldPrimary
    SupportChatCategory.NEW_ID -> Color(0xFFC084FC)
    SupportChatCategory.OTHER -> Color(0xFF56B4FF)
}

@Composable
fun LiveSupportChatsTab(
    repository: GameRepository,
    messages: List<SupportChatMessage>
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val callSettings by repository.supportCallSettings.collectAsState()
    var openChatMobile by remember { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var adminReplyText by remember { mutableStateOf("") }
    var selectedReplyAgent by remember { mutableStateOf(SupportChatCatalog.agentNames.first()) }
    var showAgentMenu by remember { mutableStateOf(false) }
    var attachedPayload by remember { mutableStateOf<ChatAttachmentPayload?>(null) }
    var isEncodingAttachment by remember { mutableStateOf(false) }
    var zoomChatImageUri by remember { mutableStateOf<String?>(null) }
    var activeOutgoingCallId by remember { mutableStateOf<String?>(null) }
    val chatListState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncodingAttachment = true
            coroutineScope.launch {
                val payload = ChatAttachmentHelper.readPhotoAttachment(context, uri)
                isEncodingAttachment = false
                if (payload != null) {
                    attachedPayload = payload
                    Toast.makeText(context, "Photo attached: ${payload.fileName}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Photo load nahi ho saki.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncodingAttachment = true
            coroutineScope.launch {
                val result = ChatAttachmentHelper.readDocumentAttachment(context, uri)
                isEncodingAttachment = false
                result.onSuccess { payload ->
                    attachedPayload = payload
                    Toast.makeText(context, "File attached: ${payload.fileName}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "File max 650 KB allowed.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val threadSummaries = remember(messages) {
        messages
            .filter { it.userMobile.isNotBlank() }
            .groupBy { it.userMobile }
            .map { (mobile, list) ->
                val sorted = list.sortedBy { it.timestamp }
                val latest = sorted.last()
                val latestUserMsg = sorted.lastOrNull { it.sender == "user" } ?: latest
                val preview = when {
                    latest.text.isNotBlank() -> latest.text
                    latest.attachmentType == ChatAttachmentType.PHOTO -> "Photo attached"
                    latest.attachmentType == ChatAttachmentType.PDF -> "PDF: ${latest.attachmentFileName.ifBlank { "Document.pdf" }}"
                    latest.attachmentType == ChatAttachmentType.DOCUMENT -> "File: ${latest.attachmentFileName.ifBlank { "Document" }}"
                    else -> "Tap to chat"
                }
                SupportThreadSummary(
                    mobile = mobile,
                    playerName = latestUserMsg.userName.ifBlank { "Player" },
                    category = SupportChatCatalog.categoryFromKey(latestUserMsg.category),
                    agentName = sorted.lastOrNull { it.agentName.isNotBlank() }?.agentName
                        ?: SupportChatCatalog.agentNames.first(),
                    lastMessagePreview = preview,
                    lastTimestamp = latest.timestamp,
                    messageCount = sorted.size
                )
            }
            .sortedByDescending { it.lastTimestamp }
    }

    val filteredThreads = remember(threadSummaries, selectedCategoryFilter) {
        if (selectedCategoryFilter == "ALL") {
            threadSummaries
        } else {
            threadSummaries.filter { it.category.key == selectedCategoryFilter }
        }
    }

    val activeThread = remember(threadSummaries, openChatMobile) {
        val mob = openChatMobile ?: return@remember null
        threadSummaries.firstOrNull { it.mobile == mob }
    }

    val timeFmt = remember { java.text.SimpleDateFormat("hh:mm a", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact single-row Direct Calls / Do Not Disturb control
        AdminDndControlCard(
            repository = repository,
            onCallBackPlayer = { c ->
                val s = repository.startSupportCall(c.userMobile, c.userName, selectedReplyAgent, c.category, initiatedBy = "admin")
                activeOutgoingCallId = s.id
            }
        )

        // Category Filter Pills
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val filterOptions = listOf(
                "ALL" to "All (${threadSummaries.size})",
                SupportChatCategory.DEPOSIT.key to "Deposit (${threadSummaries.count { it.category == SupportChatCategory.DEPOSIT }})",
                SupportChatCategory.WITHDRAWAL.key to "Withdrawal (${threadSummaries.count { it.category == SupportChatCategory.WITHDRAWAL }})",
                SupportChatCategory.NEW_ID.key to "Game New ID (${threadSummaries.count { it.category == SupportChatCategory.NEW_ID }})",
                SupportChatCategory.OTHER.key to "Other (${threadSummaries.count { it.category == SupportChatCategory.OTHER }})"
            )
            items(filterOptions) { (key, label) ->
                val isSelected = selectedCategoryFilter == key
                Surface(
                    color = if (isSelected) GoldPrimary else DarkSurfaceVariant,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, if (isSelected) GoldLight else DarkBorder),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .clickable { selectedCategoryFilter = key }
                        .testTag("admin_chat_filter_$key")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = label,
                            color = if (isSelected) DarkBackground else TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = DarkBorder)

        // Full-width Players List — tap any player to open BIG full-screen chat window!
        if (filteredThreads.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("💬", fontSize = 36.sp)
                        Text(
                            text = "LIVE CUSTOMER SUPPORT",
                            style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Kisi bhi player par tap karke full-screen chat kholen, photo/PDF/file bhejein ya call karein.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredThreads, key = { it.mobile }) { thread ->
                    val catColor = supportCategoryColor(thread.category)
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DarkBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                openChatMobile = thread.mobile
                                if (thread.agentName in SupportChatCatalog.agentNames) {
                                    selectedReplyAgent = thread.agentName
                                }
                            }
                            .testTag("admin_chat_thread_${thread.mobile}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = catColor, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${thread.playerName} • +91 ${thread.mobile}",
                                        color = TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = timeFmt.format(java.util.Date(thread.lastTimestamp)),
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = thread.lastMessagePreview,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = catColor.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = thread.category.label.uppercase(),
                                            color = catColor,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "Agent: ${SupportChatCatalog.formatAgentHandle(thread.agentName)} • ${thread.messageCount} msgs",
                                        color = GoldLight,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.Default.ChevronRight, contentDescription = "Open Chat", tint = GoldPrimary)
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // FULL-SCREEN SPACIOUS CHAT DIALOG (opens when Admin taps a player)
    // =========================================================================
    val active = activeThread
    if (active != null) {
        val chatForUser = remember(messages, active.mobile) {
            messages.filter { it.userMobile == active.mobile }.sortedBy { it.timestamp }
        }
        LaunchedEffect(chatForUser.size, active.mobile) {
            if (chatForUser.isNotEmpty()) {
                chatListState.animateScrollToItem(chatForUser.size - 1)
            }
        }

        Dialog(
            onDismissRequest = { openChatMobile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(
                color = DarkBackground,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Top Bar: Back | Name + Mobile | Agent Dropdown | Call | DND
                    Surface(color = DarkSurface, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { openChatMobile = null },
                                modifier = Modifier.testTag("admin_chat_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${active.playerName} (+91 ${active.mobile})",
                                    color = GoldPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val catColor = supportCategoryColor(active.category)
                                    Text(
                                        text = active.category.label.uppercase(),
                                        color = catColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = if (callSettings.doNotDisturb) "• DND ON" else "• Calls ON",
                                        color = if (callSettings.doNotDisturb) NeonRed else NeonGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Compact Agent Selector Dropdown (all 10 exact names)
                            Box {
                                Surface(
                                    color = DarkSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showAgentMenu = true }
                                        .testTag("admin_agent_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedReplyAgent,
                                            color = NeonGreen,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Agent", tint = NeonGreen, modifier = Modifier.size(18.dp))
                                    }
                                }
                                DropdownMenu(
                                    expanded = showAgentMenu,
                                    onDismissRequest = { showAgentMenu = false }
                                ) {
                                    SupportChatCatalog.agentNames.forEach { agent ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = SupportChatCatalog.formatAgentHandle(agent),
                                                    fontWeight = if (agent == selectedReplyAgent) FontWeight.Black else FontWeight.Normal,
                                                    color = if (agent == selectedReplyAgent) NeonGreen else TextPrimary
                                                )
                                            },
                                            onClick = {
                                                selectedReplyAgent = agent
                                                showAgentMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Quick Call Player Button
                            IconButton(
                                onClick = {
                                    val s = repository.startSupportCall(
                                        userMobile = active.mobile,
                                        userName = active.playerName,
                                        agentName = selectedReplyAgent,
                                        category = active.category.key,
                                        initiatedBy = "admin"
                                    )
                                    activeOutgoingCallId = s.id
                                },
                                modifier = Modifier.testTag("admin_call_player_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Call Player", tint = DarkBackground, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = DarkBorder)

                    // Show incoming player calls even while Admin is inside this full-screen chat window
                    AdminIncomingCallOverlay(repository = repository, playRingtone = false)

                    // LARGE Full-Width Messages Area
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(chatForUser, key = { it.id }) { msg ->
                            val isPlayer = msg.sender == "user"
                            val msgCategory = SupportChatCatalog.categoryFromKey(msg.category)
                            val catColor = supportCategoryColor(msgCategory)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (isPlayer) Alignment.Start else Alignment.End
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isPlayer) DarkSurface else Color(0xFF1A3422)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isPlayer) DarkBorder else NeonGreen.copy(alpha = 0.5f)),
                                    modifier = Modifier.widthIn(max = 320.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isPlayer) "👤 ${msg.userName}" else "🎧 ${SupportChatCatalog.formatAgentHandle(msg.agentName.ifBlank { msg.userName })}",
                                                color = if (isPlayer) GoldPrimary else NeonGreen,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                            Surface(
                                                color = catColor.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = msgCategory.label.uppercase(),
                                                    color = catColor,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = timeFmt.format(java.util.Date(msg.timestamp)),
                                                color = TextSecondary,
                                                fontSize = 9.5.sp
                                            )
                                        }

                                        if (msg.attachmentType == ChatAttachmentType.PHOTO && msg.attachmentUri.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            val bmp by produceState<Bitmap?>(
                                                initialValue = ImageUtils.peekSampledBitmap(msg.attachmentUri, 640),
                                                key1 = msg.attachmentUri
                                            ) {
                                                if (value == null && (msg.attachmentUri.startsWith("data:image") || msg.attachmentUri.length > 200)) {
                                                    value = withContext(Dispatchers.Default) {
                                                        ImageUtils.base64ToSampledBitmap(msg.attachmentUri, 640)
                                                    }
                                                }
                                            }
                                            Surface(
                                                color = Color.Black,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { zoomChatImageUri = msg.attachmentUri }
                                            ) {
                                                val loadedBmp = bmp
                                                if (loadedBmp != null) {
                                                    Image(
                                                        bitmap = loadedBmp.asImageBitmap(),
                                                        contentDescription = "Chat Photo Attachment",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxWidth().height(180.dp)
                                                    )
                                                } else {
                                                    AsyncImage(
                                                        model = msg.attachmentUri,
                                                        contentDescription = "Chat Photo Attachment",
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxWidth().height(180.dp)
                                                    )
                                                }
                                            }
                                        }

                                        if (msg.attachmentType == ChatAttachmentType.PDF || msg.attachmentType == ChatAttachmentType.DOCUMENT) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            ChatDocumentAttachmentCard(
                                                msg = msg,
                                                onOpen = { ChatAttachmentHelper.openChatAttachment(context, msg) }
                                            )
                                        }

                                        if (msg.text.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = msg.text,
                                                color = TextPrimary,
                                                fontSize = 13.5.sp,
                                                lineHeight = 19.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Spacious Full-Width Reply Composer (NEVER squished!)
                    Surface(
                        color = DarkSurface,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (isEncodingAttachment) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonGreen, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Preparing attachment...", color = GoldLight, fontSize = 11.5.sp)
                                }
                            }
                            val pendingAttachment = attachedPayload
                            if (pendingAttachment != null) {
                                Surface(
                                    color = DarkSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = when (pendingAttachment.type) {
                                                ChatAttachmentType.PHOTO -> Icons.Default.Image
                                                ChatAttachmentType.PDF -> Icons.Default.PictureAsPdf
                                                else -> Icons.Default.Description
                                            },
                                            contentDescription = null,
                                            tint = when (pendingAttachment.type) {
                                                ChatAttachmentType.PHOTO -> NeonGreen
                                                ChatAttachmentType.PDF -> NeonRed
                                                else -> GoldLight
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = pendingAttachment.fileName,
                                            color = TextPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { attachedPayload = null },
                                            modifier = Modifier.testTag("admin_remove_attachment")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = TextSecondary)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = adminReplyText,
                                onValueChange = { adminReplyText = it },
                                placeholder = { Text("Reply as $selectedReplyAgent...", fontSize = 14.sp) },
                                maxLines = 4,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonGreen,
                                    unfocusedBorderColor = DarkBorder,
                                    focusedContainerColor = DarkBackground,
                                    unfocusedContainerColor = DarkBackground
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .testTag("admin_reply_input")
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_attach_photo")
                                    ) {
                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach Photo", tint = NeonGreen, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Photo", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            documentPickerLauncher.launch(ChatAttachmentHelper.DOCUMENT_MIME_TYPES)
                                        },
                                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("admin_attach_file")
                                    ) {
                                        Icon(Icons.Default.AttachFile, contentDescription = "Attach PDF or File", tint = GoldLight, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("PDF / File", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val payload = attachedPayload
                                        if (isEncodingAttachment) {
                                            Toast.makeText(context, "Attachment prepare ho rahi hai...", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        if (adminReplyText.isNotBlank() || payload != null) {
                                            repository.sendAdminReply(
                                                targetMobile = active.mobile,
                                                replyText = adminReplyText.trim(),
                                                adminName = selectedReplyAgent,
                                                category = active.category.key,
                                                agentName = selectedReplyAgent,
                                                attachmentType = payload?.type ?: ChatAttachmentType.NONE,
                                                attachmentUri = payload?.encodedUri.orEmpty(),
                                                attachmentFileName = payload?.fileName.orEmpty(),
                                                attachmentMimeType = payload?.mimeType.orEmpty()
                                            )
                                            Toast.makeText(context, "Sent as $selectedReplyAgent", Toast.LENGTH_SHORT).show()
                                            adminReplyText = ""
                                            attachedPayload = null
                                        }
                                    },
                                    enabled = !isEncodingAttachment,
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_send_reply")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Send", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Outgoing / Callback Voice Call from Admin Panel
    val outgoingId = activeOutgoingCallId
    if (outgoingId != null) {
        DirectSupportCallDialog(
            repository = repository,
            callId = outgoingId,
            localRole = "admin",
            localDisplayName = SupportChatCatalog.formatAgentHandle(selectedReplyAgent),
            onDismiss = { activeOutgoingCallId = null }
        )
    }

    // Full-Screen Zoom Dialog for Chat Photos
    if (zoomChatImageUri != null) {
        val zoomUri = zoomChatImageUri ?: ""
        val zoomBmp by produceState<Bitmap?>(
            initialValue = ImageUtils.peekSampledBitmap(zoomUri, 1440),
            key1 = zoomUri
        ) {
            if (value == null && (zoomUri.startsWith("data:image") || zoomUri.length > 200)) {
                value = withContext(Dispatchers.Default) {
                    ImageUtils.base64ToSampledBitmap(zoomUri, 1440)
                }
            }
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
                    val loadedZoomBmp = zoomBmp
                    if (loadedZoomBmp != null) {
                        Image(
                            bitmap = loadedZoomBmp.asImageBitmap(),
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

// AviatorControlTab is defined in AdminAviatorControlTab.kt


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
                            color = if (config.isReferralEnabled) NeonGreen.copy(alpha = 0.15f) else NeonRed.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (config.isReferralEnabled) "1 Refer = ₹${config.defaultReferralBonus.toInt()}" else "REFER FAILED / OFF",
                                color = if (config.isReferralEnabled) NeonGreen else NeonRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "किसी भी यूजर की लाइव रेफरल संख्या देखें, बढ़ाएं, घटाएं या Refer Fail/Reject करें।",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Global Refer & Earn ON / FAIL ALL Switch
                    Surface(
                        color = DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (config.isReferralEnabled) NeonGreen.copy(alpha = 0.45f) else NeonRed.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (config.isReferralEnabled) "✅ Refer & Earn ACTIVE" else "❌ Refer & Earn FAILED (Band)",
                                    color = if (config.isReferralEnabled) NeonGreen else NeonRed,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (config.isReferralEnabled) "Players refer code laga kar bonus pa sakte hain" else "Band hai: Naye Refer Code apply karne par Refer Failed dikhega",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = config.isReferralEnabled,
                                onCheckedChange = { enabled ->
                                    repository.adminSetReferralEnabled(enabled)
                                    Toast.makeText(
                                        context,
                                        if (enabled) "✅ Refer & Earn Active!" else "❌ Refer & Earn Failed / Band!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NeonGreen,
                                    uncheckedThumbColor = NeonRed
                                ),
                                modifier = Modifier.testTag("admin_referral_enabled_switch")
                            )
                        }
                    }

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
                        val isReferFailed = player.referredBy == "FAILED"
                        Surface(
                            color = DarkCardSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        if (isReferFailed) NeonRed.copy(alpha = 0.7f) else DarkBorder,
                                        GoldPrimary.copy(alpha = 0.3f)
                                    )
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
                                        if (isReferFailed) {
                                            Text(
                                                text = "❌ REFER FAILED (Rejected by Admin)",
                                                color = NeonRed,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        } else if (player.referredBy.isNotBlank()) {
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
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("-1", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val newCount = player.totalReferrals + 1
                                            repository.adminUpdateUserReferrals(player.id, newCount)
                                            Toast.makeText(context, "${player.name} Refer Count: $newCount (+1)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("+1", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            val newCount = player.totalReferrals + 5
                                            repository.adminUpdateUserReferrals(player.id, newCount)
                                            Toast.makeText(context, "${player.name} Refer Count: $newCount (+5)", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text("+5", color = DarkBackground, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }

                                    Button(
                                        onClick = {
                                            repository.adminUpdateUserReferrals(player.id, 0, 0.0)
                                            Toast.makeText(context, "${player.name} Refer Count Reset to 0", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Reset", color = TextSecondary, fontSize = 10.sp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                OutlinedButton(
                                    onClick = {
                                        val res = repository.adminFailUserReferral(player.id)
                                        Toast.makeText(
                                            context,
                                            res.getOrNull() ?: res.exceptionOrNull()?.message ?: "Refer Failed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.75f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_fail_refer_${player.id}")
                                ) {
                                    Icon(Icons.Default.Cancel, contentDescription = "Fail Referral", tint = NeonRed, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isReferFailed) "REFER ALREADY FAILED ❌" else "REFER FAIL / REJECT ❌",
                                        color = NeonRed,
                                        fontWeight = FontWeight.Black,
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
    val approvalsListState = rememberLazyListState()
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

    val approvalStats = remember(transactions) {
        var pDep = 0
        var pWith = 0
        var aDep = 0
        var aWith = 0
        var rej = 0
        var depAmt = 0.0
        var withAmt = 0.0
        transactions.forEach { t ->
            when {
                t.status == TransactionStatus.PENDING && t.type == TransactionType.DEPOSIT -> pDep++
                t.status == TransactionStatus.PENDING && t.type == TransactionType.WITHDRAWAL -> pWith++
                t.status == TransactionStatus.APPROVED && t.type == TransactionType.DEPOSIT -> {
                    aDep++
                    depAmt += t.amount
                }
                t.status == TransactionStatus.APPROVED && t.type == TransactionType.WITHDRAWAL -> {
                    aWith++
                    withAmt += t.amount
                }
                t.status == TransactionStatus.REJECTED && (t.type == TransactionType.DEPOSIT || t.type == TransactionType.WITHDRAWAL) -> rej++
            }
        }
        Triple(
            intArrayOf(pDep, pWith, aDep, aWith, rej),
            depAmt,
            withAmt
        )
    }
    val counts = approvalStats.first
    val pendingDepCount = counts[0]
    val pendingWithCount = counts[1]
    val approvedDepCount = counts[2]
    val approvedWithCount = counts[3]
    val rejectedCount = counts[4]
    val totalApprovedDepAmt = approvalStats.second
    val totalApprovedWithAmt = approvalStats.third
    val userByMobile = remember(users) { users.associateBy { it.mobileNumber } }

    LazyColumn(
        state = approvalsListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PaymentRingtoneAlertCard(
                title = "🔔 ADMIN QR PAYMENT RINGTONE",
                subtitle = "Nayi QR/UPI payment receive hote hi turant Selected Song (jaise 'Pal Pal Dil Ke Paas') ya Mobile Ringtone bajega — Approve karne ke baad nahi bajega."
            )
        }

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
                        Text("SUCCESS DEPOSITS ✅", color = NeonGreen, fontSize = 10.sp, fontWeight = FontWeight.Black)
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
                        Text("SUCCESS WITHDRAWS 🏦", color = GoldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Black)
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
                        2 to "✅ Success Deposit ($approvedDepCount)",
                        3 to "🏦 Success Withdraw ($approvedWithCount)",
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
                            2 -> "No success deposit history found."
                            3 -> "No success withdrawal history found."
                            4 -> "No rejected deposit or withdrawal requests."
                            else -> "No deposit or withdrawal transactions recorded."
                        },
                        color = TextSecondary
                    )
                }
            }
        }

        items(
            items = displayedTransactions,
            key = { it.id },
            contentType = { it.type }
        ) { txn ->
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
                                val bmp by produceState<Bitmap?>(
                                    initialValue = ImageUtils.peekSampledBitmap(txn.receiptImageBase64, 720),
                                    key1 = txn.receiptImageBase64
                                ) {
                                    if (value == null && txn.receiptImageBase64.isNotBlank()) {
                                        value = withContext(Dispatchers.Default) {
                                            ImageUtils.base64ToSampledBitmap(txn.receiptImageBase64, 720)
                                        }
                                    }
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp!!.asImageBitmap(),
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
                        val matchedUser = userByMobile[txn.userMobile]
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
                                Text("Success", color = DarkBackground, fontWeight = FontWeight.Bold)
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
                                    Text("SUCCESS • CREDITED", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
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
        val receiptData = previewReceiptBase64 ?: ""
        val zoomBmp by produceState<Bitmap?>(
            initialValue = ImageUtils.peekSampledBitmap(receiptData, 1440),
            key1 = receiptData
        ) {
            if (value == null && receiptData.isNotBlank()) {
                value = withContext(Dispatchers.Default) {
                    ImageUtils.base64ToSampledBitmap(receiptData, 1440)
                }
            }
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
                    val loadedZoomBmp = zoomBmp
                    if (loadedZoomBmp != null) {
                        Image(
                            bitmap = loadedZoomBmp.asImageBitmap(),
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
    cloudSyncError: String? = null,
    onViewPlayerGameHistory: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val usersListState = rememberLazyListState()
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
        // Stable sort order so balance changes never reorder/jump cards while tapping Add/Deduct/Refund
        matching.sortedWith(
            compareBy<User> { it.mobileNumber in dummyMobiles }
                .thenBy { it.name.lowercase() }
                .thenBy { it.mobileNumber }
        )
    }
    val realUserCount = remember(users) { users.count { it.mobileNumber !in dummyMobiles } }
    val badgeTickMs by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(5000L)
            value = System.currentTimeMillis()
        }
    }

    LazyColumn(
        state = usersListState,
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

        items(
            items = filteredUsers,
            key = { it.mobileNumber },
            contentType = { "user_card" }
        ) { user ->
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
                                UserLiveStatusBadges(user = user, nowMs = badgeTickMs)
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total: ₹${String.format("%.2f", user.wallet.totalBalance)}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1, softWrap = false)
                            Text("Dep: ₹${user.wallet.depositBalance.toInt()} | Winning: ₹${user.wallet.winningsBalance.toInt()}", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                                        Text("Success KYC ✅", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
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
                                Text("Winning काटें", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1, softWrap = false)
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

                        OutlinedButton(
                            onClick = { onViewPlayerGameHistory(user.mobileNumber) },
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("user_game_history_btn_${user.mobileNumber}")
                        ) {
                            Icon(Icons.Default.History, contentDescription = "Game History", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Game History (${user.totalGamesPlayed} played) 🎮",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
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
                                "Total: ₹${String.format("%.2f", target.wallet.totalBalance)} | Dep: ₹${target.wallet.depositBalance.toInt()} | Winning: ₹${target.wallet.winningsBalance.toInt()}",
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
                        listOf("DEPOSIT" to "Deposit (डिपॉजिट)", "WINNINGS" to "Winning Wallet (विनिंग)").forEach { (type, label) ->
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

@Composable
private fun UserLiveStatusBadges(user: User, nowMs: Long = System.currentTimeMillis()) {
    val (bgBadgeText, bgBadgeColor) = when {
        user.isInBackground && user.backgroundedAtMs > 0L ->
            "⚫ BG Band: ${formatElapsedAgoShort(user.backgroundedAtMs, nowMs)}" to NeonRed
        user.lastActiveAtMs > 0L && (nowMs - user.lastActiveAtMs) <= 45_000L -> {
            val lastBgSuffix = if (user.backgroundedAtMs > 0L) {
                " • Last BG: ${formatElapsedAgoShort(user.backgroundedAtMs, nowMs)}"
            } else ""
            "🟢 Live$lastBgSuffix" to NeonGreen
        }
        user.backgroundedAtMs > 0L ->
            "⚫ Last BG: ${formatElapsedAgoShort(user.backgroundedAtMs, nowMs)}" to WarningOrange
        user.lastActiveAtMs > 0L ->
            "⚫ Last Seen: ${formatElapsedAgoShort(user.lastActiveAtMs, nowMs)}" to TextSecondary
        else -> "⚪ BG: No Data" to TextSecondary
    }
    Surface(
        color = bgBadgeColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = bgBadgeText,
            color = bgBadgeColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
    val waitBadgeText = buildString {
        if (user.waitingStartedAtMs > 0L) {
            append("⏳ Wait: ${formatElapsedAgoShort(user.waitingStartedAtMs, nowMs)}")
        } else {
            append("⏳ Wait: —")
        }
        if (user.lastBetAtMs > 0L) {
            append(" • 🎯 Bet: ${formatElapsedAgoShort(user.lastBetAtMs, nowMs)}")
        }
    }
    Surface(
        color = ChampagneGold.copy(alpha = 0.14f),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = waitBadgeText,
            color = ChampagneGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
    val otpLogs by repository.whatsAppOtpLogs.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PaymentRingtoneAlertCard(
                title = "🔔 RINGTONE & PLAYER GAME ALERT",
                subtitle = "Nayi QR payment ya koi bhi player game khelne aaye toh Admin Panel par Notification + Ringtone bajega."
            )
        }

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

        // 📨 Send Direct Gmail From techboy8416@gmail.com to Any Game Player
        item {
            val allUsers by repository.allUsers.collectAsState()
            val senderGmailDisplay = remember(config) { repository.resolveSenderGmail(config) }
            val playersWithGmail = remember(allUsers) {
                allUsers.filter { GmailAlertSender.isValidEmail(it.email) }
            }
            var sendToAllMode by remember { mutableStateOf(false) }
            var targetPlayerGmail by remember { mutableStateOf("") }
            var targetPlayerName by remember { mutableStateOf("") }
            var targetPlayerMobile by remember { mutableStateOf("") }
            var directSubject by remember { mutableStateOf("") }
            var directMessage by remember { mutableStateOf("") }
            var directStatusMsg by remember { mutableStateOf<String?>(null) }
            var isSendingDirect by remember { mutableStateOf(false) }
            var lastDirectCompose by remember { mutableStateOf<Triple<List<String>, String, String>?>(null) }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_direct_gmail_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📨 PLAYER GMAIL MESSAGE",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = GoldLight)
                            )
                            Text(
                                text = "From: $senderGmailDisplay → kisi bhi game player account pe",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !sendToAllMode,
                            onClick = { sendToAllMode = false },
                            label = { Text("Single Player", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = sendToAllMode,
                            onClick = { sendToAllMode = true },
                            label = { Text("All Players (${playersWithGmail.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    if (!sendToAllMode) {
                        if (playersWithGmail.isNotEmpty()) {
                            Text(
                                text = "Quick pick player (Gmail saved):",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                            androidx.compose.foundation.lazy.LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(playersWithGmail.take(15)) { p ->
                                    val isSelected = targetPlayerGmail.equals(p.email, ignoreCase = true)
                                    AssistChip(
                                        onClick = {
                                            targetPlayerGmail = p.email.trim()
                                            targetPlayerName = p.name
                                            targetPlayerMobile = p.mobileNumber
                                        },
                                        label = {
                                            Text(
                                                text = "${p.name.ifBlank { p.mobileNumber }} (${p.email.take(18)})",
                                                fontSize = 10.sp,
                                                color = if (isSelected) GoldLight else TextPrimary
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = targetPlayerGmail,
                            onValueChange = {
                                targetPlayerGmail = it.trim()
                                val matched = playersWithGmail.find { u -> u.email.equals(targetPlayerGmail, ignoreCase = true) }
                                targetPlayerName = matched?.name ?: ""
                                targetPlayerMobile = matched?.mobileNumber ?: ""
                            },
                            label = { Text("Player Gmail ID") },
                            placeholder = { Text("player@gmail.com") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_direct_gmail_recipient_input")
                        )
                    } else {
                        Text(
                            text = if (playersWithGmail.isNotEmpty())
                                "Sabhi ${playersWithGmail.size} players ko unke saved Gmail ID par message bheja jayega."
                            else
                                "Abhi kisi bhi player account me Gmail ID saved nahi hai.",
                            color = if (playersWithGmail.isNotEmpty()) NeonGreen else NeonRed,
                            fontSize = 11.sp
                        )
                    }

                    OutlinedTextField(
                        value = directSubject,
                        onValueChange = { directSubject = it },
                        label = { Text("Subject") },
                        placeholder = { Text("Account Update / Bonus Offer") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_direct_gmail_subject_input")
                    )

                    OutlinedTextField(
                        value = directMessage,
                        onValueChange = { directMessage = it },
                        label = { Text("Message") },
                        placeholder = { Text("Player ke liye apna message likhein...") },
                        minLines = 3,
                        maxLines = 6,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_direct_gmail_message_input")
                    )

                    Button(
                        enabled = !isSendingDirect,
                        onClick = {
                            if (sendToAllMode) {
                                isSendingDirect = true
                                directStatusMsg = "⏳ Sending from $senderGmailDisplay to all players..."
                                val subj = directSubject.trim().ifBlank { "Important Notice from 51CLUB" }
                                val msgBody = directMessage.trim()
                                repository.sendDirectGmailToAllPlayers(
                                    subject = subj,
                                    message = msgBody
                                ) { ok, msg, count ->
                                    isSendingDirect = false
                                    directStatusMsg = msg
                                    if (!ok && count > 0) {
                                        lastDirectCompose = Triple(
                                            playersWithGmail.map { it.email.trim() }.distinct(),
                                            subj,
                                            GmailAlertSender.formatDirectPlayerMessageBody(
                                                playerName = "Player",
                                                playerMobile = "",
                                                message = msgBody,
                                                senderEmail = senderGmailDisplay
                                            )
                                        )
                                    } else if (ok) {
                                        lastDirectCompose = null
                                        directMessage = ""
                                    }
                                }
                            } else {
                                isSendingDirect = true
                                directStatusMsg = "⏳ Sending from $senderGmailDisplay..."
                                val subj = directSubject.trim().ifBlank { "Official Update from 51CLUB" }
                                val msgBody = directMessage.trim()
                                repository.sendDirectGmailToPlayer(
                                    recipientEmail = targetPlayerGmail,
                                    subject = subj,
                                    message = msgBody,
                                    playerName = targetPlayerName,
                                    playerMobile = targetPlayerMobile
                                ) { ok, msg, logEntry ->
                                    isSendingDirect = false
                                    directStatusMsg = msg
                                    if (ok) {
                                        lastDirectCompose = null
                                        directMessage = ""
                                    } else if (logEntry != null) {
                                        lastDirectCompose = Triple(
                                            listOf(logEntry.recipients),
                                            logEntry.subject,
                                            logEntry.body
                                        )
                                    }
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_direct_gmail_send_btn")
                    ) {
                        Text(
                            text = if (isSendingDirect) "SENDING..." else if (sendToAllMode) "SEND GMAIL TO ALL PLAYERS" else "SEND GMAIL TO PLAYER",
                            color = DarkBackground,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp
                        )
                    }

                    if (directStatusMsg != null) {
                        Text(
                            text = directStatusMsg ?: "",
                            color = GoldLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (lastDirectCompose != null) {
                        OutlinedButton(
                            onClick = {
                                val (rcpts, subj, body) = lastDirectCompose!!
                                GmailAlertSender.openGmailAppCompose(context, rcpts, subj, body)
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("OPEN IN GMAIL APP", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 🔐 OTP Authentication Settings (Screenshot-matched Gmail OTP + SMS / WA)
        item {
            var otpProxyInput by remember(config.otpBackendProxyUrl) { mutableStateOf(config.otpBackendProxyUrl) }
            var waOtpSwitch by remember(config.isWhatsAppOtpEnabled) { mutableStateOf(config.isWhatsAppOtpEnabled) }
            var gmailOtpSwitch by remember(config.isGmailOtpEnabled) { mutableStateOf(config.isGmailOtpEnabled) }
            var gmailOtpReqLoginSwitch by remember(config.requireGmailOtpOnLogin) { mutableStateOf(config.requireGmailOtpOnLogin) }
            var selectedGmailProvider by remember(config.gmailOtpProvider) { mutableStateOf(config.gmailOtpProvider) }
            var selectedOtpLength by remember(config.gmailOtpLength) { mutableStateOf(if (config.gmailOtpLength == 4) 4 else 6) }

            // Direct Gmail SMTP fields
            var smtpHostInput by remember(config.gmailSmtpHost) { mutableStateOf(config.gmailSmtpHost.ifBlank { "smtp.gmail.com" }) }
            var smtpPortInput by remember(config.gmailSmtpPort) { mutableStateOf(if (config.gmailSmtpPort == 587) 587 else 465) }
            var smtpEmailInput by remember(config.gmailSmtpEmail) {
                mutableStateOf(config.gmailSmtpEmail.ifBlank { GameRepository.DEFAULT_ADMIN_ALERT_GMAIL })
            }
            var smtpAppPasswordInput by remember { mutableStateOf("") }
            var showSmtpPassword by remember { mutableStateOf(false) }

            // Professional Email API fields
            var selectedEmailApiService by remember(config.emailApiService) { mutableStateOf(config.emailApiService) }
            var emailApiSenderInput by remember(config.emailApiSenderEmail) {
                mutableStateOf(config.emailApiSenderEmail.ifBlank { GameRepository.DEFAULT_ADMIN_ALERT_GMAIL })
            }
            var emailApiDomainInput by remember(config.emailApiDomain) { mutableStateOf(config.emailApiDomain) }
            var emailApiKeyInput by remember { mutableStateOf("") }
            var showEmailApiKey by remember { mutableStateOf(false) }

            // Test inputs
            var testGmailOtpInput by remember(config.adminAlertGmail) { mutableStateOf(config.adminAlertGmail) }
            var testOtpMobile by remember { mutableStateOf("") }
            var otpConfigStatus by remember { mutableStateOf<String?>(null) }
            var isSendingTestOtp by remember { mutableStateOf(false) }

            val activeProviderOption = GmailOtpProviderOption.fromId(selectedGmailProvider)
            val activeApiServiceOption = EmailApiServiceOption.fromId(selectedEmailApiService)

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
                        Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🔐 GMAIL OTP & AUTH SETTINGS",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = NeonGreen)
                            )
                            Text(
                                text = "Email API (Resend/Brevo/SendGrid), Direct Gmail SMTP (465/587 + 16-digit App Password), Firebase Auth & Apps Script",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val savedProvider = GmailOtpProviderOption.fromId(config.gmailOtpProvider)
                    val readinessStatus: Pair<Boolean, String> = remember(config, activeProviderOption) {
                        when (savedProvider) {
                            GmailOtpProviderOption.GMAIL_SMTP -> {
                                val sender = config.gmailSmtpEmail.trim()
                                    .ifBlank { config.adminAlertGmail.trim() }
                                    .ifBlank { GameRepository.DEFAULT_ADMIN_ALERT_GMAIL }
                                if (config.isGmailSmtpPasswordSaved && GmailAlertSender.isValidEmail(sender)) {
                                    true to "✅ Direct Gmail SMTP Ready ($sender). Doosre Player phones ke liye Option 4 (Apps Script Proxy URL) bhi set karein."
                                } else {
                                    false to "⚠️ Direct Gmail SMTP incomplete: Sender Gmail aur 16-digit Google App Password dalkar SAVE dabayein."
                                }
                            }
                            GmailOtpProviderOption.EMAIL_API -> {
                                if (config.isEmailApiKeySaved) {
                                    true to "✅ ${EmailApiServiceOption.fromId(config.emailApiService).label} API Ready. Doosre Player phones ke liye Option 4 (Apps Script Proxy URL) bhi set karein."
                                } else {
                                    false to "⚠️ ${EmailApiServiceOption.fromId(config.emailApiService).label} API Key save nahi hai — neeche paste karke SAVE dabayein."
                                }
                            }
                            GmailOtpProviderOption.FIREBASE_AUTH -> {
                                true to "✅ Firebase Auth Active (Firebase Console -> Authentication -> Sign-in -> Email/Password ON rakhein)."
                            }
                            GmailOtpProviderOption.APPS_SCRIPT -> {
                                val proxy = config.otpBackendProxyUrl.trim().ifBlank { config.gmailWebhookUrl.trim() }
                                if (proxy.startsWith("https://")) {
                                    true to "✅ Apps Script / Secure Proxy Ready! Admin aur Player dono apps par Gmail OTP chalega."
                                } else {
                                    false to "⚠️ Abhi OTP Backend URL set nahi hai — isliye Gmail OTP nahi ja raha! Neeche Option 4 me Apps Script '/exec' URL dalein (ya Option 1 / Option 2 chunein)."
                                }
                            }
                        }
                    }

                    Surface(
                        color = if (readinessStatus.first) NeonGreen.copy(alpha = 0.12f) else NeonRed.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (readinessStatus.first) NeonGreen.copy(alpha = 0.45f) else NeonRed.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = readinessStatus.second,
                            color = if (readinessStatus.first) NeonGreen else NeonRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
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
                        Switch(
                            checked = gmailOtpSwitch,
                            onCheckedChange = { gmailOtpSwitch = it },
                            modifier = Modifier.testTag("admin_gmail_otp_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Login par Gmail OTP Recommended/Active", color = TextPrimary, fontSize = 12.sp)
                        Switch(
                            checked = gmailOtpReqLoginSwitch,
                            onCheckedChange = { gmailOtpReqLoginSwitch = it },
                            modifier = Modifier.testTag("admin_gmail_otp_login_req_switch")
                        )
                    }

                    HorizontalDivider(color = DarkBorder)

                    Text(
                        text = "📩 GMAIL OTP BHEJNE KA TARIKA CHUNEIN:",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )

                    // 2x2 Grid of 4 Gmail OTP Providers matching Screenshot
                    GmailOtpProviderOption.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { option ->
                                val isSelected = activeProviderOption == option
                                Surface(
                                    color = if (isSelected) GoldPrimary.copy(alpha = 0.2f) else DarkBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.2.dp, if (isSelected) GoldPrimary else DarkBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedGmailProvider = option.id }
                                        .testTag("gmail_otp_provider_${option.id.lowercase()}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = option.title,
                                                color = if (isSelected) GoldLight else TextPrimary,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                            if (option == GmailOtpProviderOption.EMAIL_API) {
                                                Text(
                                                    text = "BEST",
                                                    color = NeonGreen,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = option.subtitle,
                                            color = TextSecondary,
                                            fontSize = 9.sp,
                                            lineHeight = 12.sp,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Contextual Configuration Form per Selected Provider
                    when (activeProviderOption) {
                        GmailOtpProviderOption.EMAIL_API -> {
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "1. Professional Email API Service (Spam me nahi jaata, fast delivery)",
                                        color = NeonGreen,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(EmailApiServiceOption.entries) { svc ->
                                            val sel = activeApiServiceOption == svc
                                            FilterChip(
                                                selected = sel,
                                                onClick = { selectedEmailApiService = svc.id },
                                                label = {
                                                    Text(
                                                        svc.label,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp
                                                    )
                                                },
                                                modifier = Modifier.testTag("email_api_service_${svc.id.lowercase()}")
                                            )
                                        }
                                    }
                                    Text(
                                        text = "ℹ️ ${activeApiServiceOption.helperHint}",
                                        color = GoldLight,
                                        fontSize = 10.sp
                                    )
                                    OutlinedTextField(
                                        value = emailApiSenderInput,
                                        onValueChange = { emailApiSenderInput = it.trim() },
                                        label = { Text("Verified Sender Email ID") },
                                        placeholder = { Text("no-reply@yourdomain.com") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_email_api_sender_input")
                                    )
                                    if (activeApiServiceOption == EmailApiServiceOption.MAILGUN ||
                                        activeApiServiceOption == EmailApiServiceOption.AMAZON_SES
                                    ) {
                                        OutlinedTextField(
                                            value = emailApiDomainInput,
                                            onValueChange = { emailApiDomainInput = it.trim() },
                                            label = {
                                                Text(
                                                    if (activeApiServiceOption == EmailApiServiceOption.MAILGUN) {
                                                        "Mailgun Sending Domain"
                                                    } else {
                                                        "Amazon SES SMTP Endpoint"
                                                    }
                                                )
                                            },
                                            placeholder = {
                                                Text(
                                                    if (activeApiServiceOption == EmailApiServiceOption.MAILGUN) {
                                                        "mg.yourdomain.com"
                                                    } else {
                                                        "email-smtp.ap-south-1.amazonaws.com"
                                                    }
                                                )
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_email_api_domain_input")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = emailApiKeyInput,
                                        onValueChange = { emailApiKeyInput = it },
                                        label = {
                                            Text(
                                                if (config.isEmailApiKeySaved) {
                                                    "${activeApiServiceOption.label} API Key (Saved ✅ • Blank chhod sakte hain)"
                                                } else {
                                                    "${activeApiServiceOption.label} API Key"
                                                }
                                            )
                                        },
                                        placeholder = { Text("re_xxx / xkeysib-xxx / SG.xxx") },
                                        visualTransformation = if (showEmailApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { showEmailApiKey = !showEmailApiKey }) {
                                                Icon(
                                                    if (showEmailApiKey) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = "Toggle API Key visibility"
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_email_api_key_input")
                                    )
                                }
                            }
                        }

                        GmailOtpProviderOption.GMAIL_SMTP -> {
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "2. Direct Gmail SMTP Setup (2-Step Verification + 16-Digit App Password)",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "• Google Account Security -> 2-Step Verification ON karein\n• App Passwords me 16-digit password generate karein (normal Gmail password kaam nahi karega)",
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp
                                    )
                                    OutlinedTextField(
                                        value = smtpHostInput,
                                        onValueChange = { smtpHostInput = it.trim() },
                                        label = { Text("Gmail SMTP Host") },
                                        placeholder = { Text("smtp.gmail.com") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gmail_smtp_host_input")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(465 to "Port 465 (SSL)", 587 to "Port 587 (STARTTLS)").forEach { (portVal, label) ->
                                            val selPort = smtpPortInput == portVal
                                            Surface(
                                                color = if (selPort) NeonGreen.copy(alpha = 0.2f) else DarkSurface,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, if (selPort) NeonGreen else DarkBorder),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { smtpPortInput = portVal }
                                                    .testTag("admin_gmail_smtp_port_$portVal")
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                                    Text(
                                                        text = label,
                                                        color = if (selPort) NeonGreen else TextSecondary,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = smtpEmailInput,
                                        onValueChange = { smtpEmailInput = it.trim() },
                                        label = { Text("Aapki Sender Gmail ID") },
                                        placeholder = { Text("yourname@gmail.com") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gmail_smtp_email_input")
                                    )
                                    OutlinedTextField(
                                        value = smtpAppPasswordInput,
                                        onValueChange = { smtpAppPasswordInput = it },
                                        label = {
                                            Text(
                                                if (config.isGmailSmtpPasswordSaved) {
                                                    "16-Digit Google App Password (Saved ✅)"
                                                } else {
                                                    "16-Digit Google App Password"
                                                }
                                            )
                                        },
                                        placeholder = { Text("xxxx xxxx xxxx xxxx") },
                                        visualTransformation = if (showSmtpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { showSmtpPassword = !showSmtpPassword }) {
                                                Icon(
                                                    if (showSmtpPassword) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = "Toggle App Password visibility"
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_gmail_smtp_app_password_input")
                                    )
                                }
                            }
                        }

                        GmailOtpProviderOption.FIREBASE_AUTH -> {
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "3. Google Firebase Authentication (In-Built System)",
                                        color = GoldLight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "• Kisi third-party API ya SMTP password ki zaroorat nahi.\n• Firebase Auth direct Email Verification link (Signup/Login) aur Password Reset email bhejega.\n• Firebase Console -> Authentication -> Sign-in Method me Email/Password ON rakhein.",
                                        color = TextSecondary,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }

                        GmailOtpProviderOption.APPS_SCRIPT -> {
                            val badAppsScriptHint = com.example.util.SecureOtpProxyClient.validateAppsScriptExecUrl(otpProxyInput)
                            OutlinedTextField(
                                value = otpProxyInput,
                                onValueChange = { otpProxyInput = it.trim() },
                                label = { Text("Secure OTP Backend URL (Apps Script '/exec' / Server)") },
                                placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                                isError = badAppsScriptHint != null,
                                supportingText = {
                                    Text(
                                        text = badAppsScriptHint
                                            ?: "SCRIPT button se code copy karein -> script.google.com -> Deploy -> New deployment -> Web app (Who has access: Anyone) -> '/exec' URL yahan paste karein.",
                                        color = if (badAppsScriptHint != null) NeonRed else TextSecondary,
                                        fontSize = 10.sp
                                    )
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_otp_proxy_url_input")
                            )
                        }
                    }

                    // 4-Digit vs 6-Digit OTP Length Selector (Screenshot Step 3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("OTP Digits:", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        listOf(4 to "4-Digit OTP", 6 to "6-Digit OTP").forEach { (lenVal, lenLabel) ->
                            val selLen = selectedOtpLength == lenVal
                            Surface(
                                color = if (selLen) GoldPrimary.copy(alpha = 0.22f) else DarkBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selLen) GoldPrimary else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedOtpLength = lenVal }
                                    .testTag("admin_gmail_otp_len_$lenVal")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                                    Text(
                                        text = lenLabel,
                                        color = if (selLen) GoldLight else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    if (activeProviderOption == GmailOtpProviderOption.GMAIL_SMTP || activeProviderOption == GmailOtpProviderOption.EMAIL_API) {
                        Text(
                            text = "🔒 Credentials device par AES-encrypted store hote hain (Firestore/APK me plain expose nahi hote).",
                            color = TextSecondary,
                            fontSize = 9.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                repository.updateWhatsAppOtpSettings(
                                    isEnabled = waOtpSwitch,
                                    requireOnLogin = config.requireWhatsAppOtpOnLogin,
                                    requireOnSignup = config.requireWhatsAppOtpOnSignup,
                                    adminWhatsAppNumber = config.adminWhatsAppNumber
                                )
                                repository.updateGmailOtpMethodSettings(
                                    isGmailOtpEnabled = gmailOtpSwitch,
                                    requireGmailOtpOnLogin = gmailOtpReqLoginSwitch,
                                    providerId = selectedGmailProvider,
                                    otpLength = selectedOtpLength,
                                    smtpHost = smtpHostInput,
                                    smtpPort = smtpPortInput,
                                    smtpEmail = smtpEmailInput,
                                    smtpAppPasswordInput = smtpAppPasswordInput,
                                    emailApiService = selectedEmailApiService,
                                    emailApiSenderEmail = emailApiSenderInput,
                                    emailApiDomain = emailApiDomainInput,
                                    emailApiKeyInput = emailApiKeyInput,
                                    proxyUrl = otpProxyInput
                                ) { ok, msg ->
                                    otpConfigStatus = msg
                                    if (ok) {
                                        smtpAppPasswordInput = ""
                                        emailApiKeyInput = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_save_otp_settings_btn")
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

                    // Test Gmail OTP Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = testGmailOtpInput,
                            onValueChange = { testGmailOtpInput = it.trim() },
                            label = { Text("Test Gmail OTP ID (Apni Gmail dalein)") },
                            placeholder = { Text("name@gmail.com") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_test_gmail_otp_input")
                        )
                        OutlinedButton(
                            enabled = !isSendingTestOtp && GmailAlertSender.isValidEmail(testGmailOtpInput),
                            onClick = {
                                if (!gmailOtpSwitch) {
                                    otpConfigStatus = "❌ Pehle upar 'Gmail OTP Enable karein' switch ON karein."
                                    return@OutlinedButton
                                }
                                repository.updateGmailOtpMethodSettings(
                                    isGmailOtpEnabled = gmailOtpSwitch,
                                    requireGmailOtpOnLogin = gmailOtpReqLoginSwitch,
                                    providerId = selectedGmailProvider,
                                    otpLength = selectedOtpLength,
                                    smtpHost = smtpHostInput,
                                    smtpPort = smtpPortInput,
                                    smtpEmail = smtpEmailInput,
                                    smtpAppPasswordInput = smtpAppPasswordInput,
                                    emailApiService = selectedEmailApiService,
                                    emailApiSenderEmail = emailApiSenderInput,
                                    emailApiDomain = emailApiDomainInput,
                                    emailApiKeyInput = emailApiKeyInput,
                                    proxyUrl = otpProxyInput
                                ) { saveOk, saveMsg ->
                                    if (!saveOk) {
                                        otpConfigStatus = "❌ $saveMsg"
                                        return@updateGmailOtpMethodSettings
                                    }
                                    smtpAppPasswordInput = ""
                                    emailApiKeyInput = ""
                                    isSendingTestOtp = true
                                    otpConfigStatus = "⏳ Sending Test Gmail OTP (${activeProviderOption.title}) to $testGmailOtpInput..."
                                    repository.sendTestGmailOtp(testGmailOtpInput) { _, msg ->
                                        isSendingTestOtp = false
                                        otpConfigStatus = msg
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("admin_test_gmail_otp_btn")
                        ) {
                            Text("TEST GMAIL OTP", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }

                    // Test WhatsApp Mobile OTP Row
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
                            Text("TEST WA OTP", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                    }

                    if (otpConfigStatus != null) {
                        val statusText = otpConfigStatus ?: ""
                        val statusColor = when {
                            statusText.startsWith("❌") || statusText.startsWith("⚠️") || statusText.contains("Error", ignoreCase = true) -> NeonRed
                            statusText.startsWith("✅") -> NeonGreen
                            else -> GoldLight
                        }
                        Text(
                            text = statusText,
                            color = statusColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val recentGmailOtpLogs = remember(otpLogs) {
                        otpLogs.filter { it.channel.equals("GMAIL", ignoreCase = true) }.take(5)
                    }
                    if (recentGmailOtpLogs.isNotEmpty()) {
                        HorizontalDivider(color = DarkBorder)
                        Text(
                            text = "📋 RECENT GMAIL OTP LOGS (${recentGmailOtpLogs.size})",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp
                        )
                        recentGmailOtpLogs.forEach { entry ->
                            val badgeColor = when {
                                entry.deliveryStatus.startsWith("SENT_") -> NeonGreen
                                entry.deliveryStatus == "SENDING" -> GoldLight
                                else -> NeonRed
                            }
                            Surface(
                                color = DarkBackground,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${entry.purpose}: ${entry.recipient}",
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = entry.deliveryStatus,
                                            color = badgeColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 9.sp
                                        )
                                    }
                                    if (entry.detailMessage.isNotBlank()) {
                                        Text(
                                            text = entry.detailMessage,
                                            color = if (badgeColor == NeonRed) NeonRed else TextSecondary,
                                            fontSize = 9.sp,
                                            lineHeight = 12.sp
                                        )
                                    }
                                }
                            }
                        }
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
                                            remarks = "Success & Activated by Admin"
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
                                    Text("Success", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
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



