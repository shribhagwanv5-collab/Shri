package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GameRepository
import com.example.model.ChatAttachmentType
import com.example.model.SupportCallStatus
import com.example.model.SupportChatCatalog
import com.example.model.SupportChatCategory
import com.example.model.SupportChatMessage
import com.example.ui.theme.*
import com.example.util.ChatAttachmentHelper
import com.example.util.ChatAttachmentPayload
import com.example.util.ChatDocumentAttachmentCard
import com.example.util.ImageUtils
import com.example.util.UpiPaymentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChatHeaderRed = Color(0xFFD32F2F)
private val ChatBgLight = Color(0xFFFAFAFA)
private val ChatBubbleGray = Color(0xFFF1F2F4)
private val ChatCardWhite = Color(0xFFFFFFFF)
private val ChatTextDark = Color(0xFF1F2329)
private val ChatTextMuted = Color(0xFF6B7280)
private val ChatDividerLight = Color(0xFFE5E7EB)

@Composable
fun CustomerServiceBotDialog(
    repository: GameRepository? = null,
    initialTab: Int = 0,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val repo = repository ?: remember { GameRepository.getInstance(context) }
    val isMiningOnly by repo.isMiningOnlyMode.collectAsState()
    val currentUser by repo.currentUser.collectAsState()
    val allSupportMessages by repo.supportMessages.collectAsState()
    val allSupportCalls by repo.supportCalls.collectAsState()
    val callSettings by repo.supportCallSettings.collectAsState()
    val adminConfig by repo.adminConfig.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var faqSearchQuery by remember { mutableStateOf("") }
    var selectedFaqCategory by remember { mutableStateOf(FaqCategory.ALL) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    var inputText by remember { mutableStateOf("") }
    var attachedPayload by remember { mutableStateOf<ChatAttachmentPayload?>(null) }
    var isEncodingAttachment by remember { mutableStateOf(false) }
    var zoomPhotoUri by remember { mutableStateOf<String?>(null) }
    var activeCallId by remember { mutableStateOf<String?>(null) }

    // Rotate to a different Customer Care executive on every join
    val assignedAgent = remember { SupportChatCatalog.assignNextAgent(context) }
    val agentHandle = remember(assignedAgent) { SupportChatCatalog.formatAgentHandle(assignedAgent) }
    val brandLabel = if (isMiningOnly) "ANGPT Mining" else "51 Club"
    var selectedCategory by remember { mutableStateOf(SupportChatCategory.DEPOSIT) }

    var showInAppCallDialog by remember { mutableStateOf(false) }
    var localSessionMessages by remember { mutableStateOf<List<SupportChatMessage>>(emptyList()) }

    val userMobile = currentUser?.mobileNumber?.takeLast(10) ?: "Guest"
    val playerLabel = remember(currentUser, userMobile) {
        val base = currentUser?.name?.trim().orEmpty()
        if (base.isNotBlank()) base else "Player${userMobile.takeLast(4)}"
    }
    val joinTimestamp = remember { System.currentTimeMillis() - 1000 }

    val defaultWelcome = remember(userMobile, assignedAgent, brandLabel) {
        listOf(
            SupportChatMessage(
                id = "welcome_${assignedAgent}_$joinTimestamp",
                userId = userMobile,
                userName = agentHandle,
                userMobile = userMobile,
                sender = "bot",
                category = SupportChatCategory.OTHER.key,
                agentName = assignedAgent,
                text = SupportChatCatalog.buildWelcomeGreeting(assignedAgent, brandLabel),
                timestamp = joinTimestamp
            )
        )
    }

    val conversation = remember(allSupportMessages, userMobile, localSessionMessages, defaultWelcome) {
        val cloudSpecific = allSupportMessages.filter {
            it.userMobile.takeLast(10) == userMobile ||
                it.userId == userMobile ||
                it.userMobile == userMobile ||
                userMobile == "Guest"
        }
        (defaultWelcome + cloudSpecific + localSessionMessages).distinctBy { it.id }.sortedBy { it.timestamp }
    }

    // Auto-surface incoming callback from Admin while chat is open
    val incomingAdminCall = remember(allSupportCalls, userMobile, activeCallId) {
        allSupportCalls.firstOrNull {
            it.userMobile.takeLast(10) == userMobile &&
                it.initiatedBy == "admin" &&
                it.status == SupportCallStatus.RINGING &&
                it.id != activeCallId &&
                (System.currentTimeMillis() - it.createdAt) < 120_000L
        }
    }
    LaunchedEffect(incomingAdminCall?.id) {
        if (incomingAdminCall != null && activeCallId == null) {
            activeCallId = incomingAdminCall.id
        }
    }

    // Photo Picker (zero-permission)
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

    // General File / Document / PDF Picker (zero-permission)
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

    LaunchedEffect(conversation.size) {
        if (conversation.isNotEmpty() && activeTab == 0) {
            listState.animateScrollToItem(conversation.size - 1)
        }
    }

    fun startDirectAdminCall() {
        val session = repo.startSupportCall(
            userMobile = userMobile,
            userName = playerLabel,
            agentName = assignedAgent,
            category = selectedCategory.key,
            initiatedBy = "player"
        )
        activeCallId = session.id
        if (session.status == SupportCallStatus.BUSY_DND) {
            Toast.makeText(context, "Customer Care abhi Do Not Disturb (DND) mode me hai.", Toast.LENGTH_LONG).show()
        }
    }

    fun sendMessage(
        text: String,
        payload: ChatAttachmentPayload? = null,
        categoryOverride: SupportChatCategory = selectedCategory
    ) {
        if (isEncodingAttachment) {
            Toast.makeText(context, "File prepare ho rahi hai, 1 second rukien...", Toast.LENGTH_SHORT).show()
            return
        }
        if (text.isBlank() && payload == null) return

        val attachType = payload?.type ?: ChatAttachmentType.NONE
        val finalAttachUri = payload?.encodedUri.orEmpty()
        val fileName = payload?.fileName.orEmpty()
        val mimeType = payload?.mimeType.orEmpty()

        val userMsg = SupportChatMessage(
            id = "MSG-${System.currentTimeMillis()}",
            userId = userMobile,
            userName = playerLabel,
            userMobile = userMobile,
            sender = "user",
            text = text,
            category = categoryOverride.key,
            agentName = assignedAgent,
            attachmentType = attachType,
            attachmentUri = finalAttachUri,
            attachmentFileName = fileName,
            attachmentMimeType = mimeType,
            timestamp = System.currentTimeMillis()
        )
        localSessionMessages = localSessionMessages + userMsg
        repo.sendChatMessage(userMsg)

        inputText = ""
        attachedPayload = null

        coroutineScope.launch {
            delay(400)
            val lower = text.lowercase()
            val replyText = when {
                attachType == ChatAttachmentType.PHOTO || attachType == ChatAttachmentType.PDF || attachType == ChatAttachmentType.DOCUMENT ->
                    "🔍 File Received ($fileName)!\nPlease give me 1 minute while I check your issue. 🙏"

                lower.contains("statement") || lower.contains("stetment") || lower.contains("pdf") || lower.contains("excel") || lower.contains("xl") || lower.contains("passbook") || lower.contains("hisab") || lower.contains("report") ->
                    "📊 Account Statement & Passbook:\n\n1. Wallet > Passbook tab me jayein.\n2. 'EXCEL (.CSV)' aur 'PDF STATEMENT' se poora deposit aur withdrawal hisab download/share kar sakte hain!"

                categoryOverride == SupportChatCategory.WITHDRAWAL || lower.contains("withdraw") || lower.contains("withrol") || lower.contains("nikasi") || lower.contains("payout") || lower.contains("kab aayega") || lower.contains("kitna time") ->
                    "🔍 Please give me 1 minute while I check your issue. 🙏\n\n$playerLabel ji kripya apni withdrawal details confirm kare.\n• Min Withdrawal: ₹${repo.adminConfig.value.minWithdrawalAmount.toInt()}\n• Withdrawal time: 24 hours ke andar direct bank/UPI me aa jata hai!"

                categoryOverride == SupportChatCategory.DEPOSIT || lower.contains("deposit") || lower.contains("recharge") || lower.contains("jama") || lower.contains("utr") || lower.contains("bharatpe") || lower.contains("qr") || lower.contains("paisa") || lower.contains("add") ->
                    "🔍 Please give me 1 minute while I check your issue. 🙏\n\n• Official Merchant UPI: ${UpiPaymentHelper.maskUpiIdLast4(repo.adminConfig.value.merchantUpiId)}\n• Min Deposit: ₹${repo.adminConfig.value.minDepositAmount.toInt()} | Max: ₹${repo.adminConfig.value.maxDepositAmount.toInt()}\n• Payment screenshot aur 12-digit UTR number yahan bhejein, $agentHandle turant verify karega!"

                isMiningOnly && (lower.contains("plan") || lower.contains("mining") || lower.contains("roi") || lower.contains("daily")) ->
                    "⛏️ ANGPT Mining & Daily Withdrawal:\n\n• Daily Plans, 60-Day, 90-Day & VIP 180-Day plans available hain.\n• Withdrawal 24 hours ke andar bank/UPI me process hota hai."

                lower.contains("vip") || lower.contains("bonus") || lower.contains("reward") || lower.contains("refer") ->
                    "👑 51 Club VIP & Referral Rewards:\n\n• VIP Levels 1–10 par Level-Up Bonus aur Monthly Reward milta hai.\n• Safe Vault me 0.1% daily interest payein.\n• 1 Refer = ₹100 Bonus!"

                lower.contains("call") || lower.contains("phone") || lower.contains("helpline") || lower.contains("baat") || lower.contains("admin") ->
                    if (callSettings.doNotDisturb) {
                        "🔕 Customer Care abhi Do Not Disturb (DND) mode me hai. Kripya apna sawal ya screenshot yahin chat me bhejein, $agentHandle turant help karega!"
                    } else {
                        "📞 Direct Calling Available!\n\nUpar red bar me Call icon (📞) par tap karke sidhe Admin Panel se baat kar sakte hain!"
                    }

                else ->
                    "🔍 Please give me 1 minute while I check your issue. 🙏\n\n$playerLabel ji kripya apni ${categoryOverride.label.lowercase()} details ya screenshot share karein. Withdrawal 24 hours ke andar aa jata hai."
            }

            val botReply = SupportChatMessage(
                id = "BOT-${System.currentTimeMillis()}",
                userId = userMobile,
                userName = agentHandle,
                userMobile = userMobile,
                sender = "bot",
                category = categoryOverride.key,
                agentName = assignedAgent,
                text = replyText,
                timestamp = System.currentTimeMillis()
            )
            localSessionMessages = localSessionMessages + botReply
            repo.sendChatMessage(botReply)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ChatBgLight,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 8.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Screenshot-Style Bold Red Header Bar: <  [Avatar] Ravi.l   [Call] [Menu] [X]
                Surface(
                    color = ChatHeaderRed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFFB0B7C3),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = agentHandle,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (callSettings.doNotDisturb) "DND • Chat Online" else "Live Agent Online",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }

                        // Direct Call Admin Panel button
                        IconButton(
                            onClick = { startDirectAdminCall() },
                            modifier = Modifier.testTag("support_call_button")
                        ) {
                            Icon(
                                imageVector = if (callSettings.doNotDisturb) Icons.Default.PhoneDisabled else Icons.Default.Call,
                                contentDescription = if (callSettings.doNotDisturb) "Calls in DND" else "Call Admin Support",
                                tint = if (callSettings.doNotDisturb) Color(0xFFFFCDD2) else Color.White
                            )
                        }

                        // Switch Chat / FAQ
                        IconButton(
                            onClick = { activeTab = if (activeTab == 0) 1 else 0 },
                            modifier = Modifier.testTag("support_toggle_faq_button")
                        ) {
                            Icon(
                                imageVector = if (activeTab == 0) Icons.Default.MoreVert else Icons.Default.Chat,
                                contentDescription = if (activeTab == 0) "FAQ & Help Desk" else "Live Chat",
                                tint = Color.White
                            )
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }

                if (activeTab == 1) {
                    // FAQ & Help Desk view
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(DarkBackground)
                            .padding(10.dp)
                    ) {
                        val faqCatalog = listOf(
                            Triple(FaqCategory.DEPOSITS, stringResource(R.string.faq_q_add_balance), stringResource(R.string.faq_a_add_balance, adminConfig.minDepositAmount.toInt().coerceAtLeast(1))),
                            Triple(FaqCategory.WITHDRAWALS, stringResource(R.string.faq_q_withdraw_winnings), stringResource(R.string.faq_a_withdraw_winnings, adminConfig.minWithdrawalAmount.toInt().coerceAtLeast(1))),
                            Triple(FaqCategory.DEPOSITS, stringResource(R.string.faq_q_processing_time), stringResource(R.string.faq_a_processing_time)),
                            Triple(FaqCategory.VIP_KYC, stringResource(R.string.faq_q_security_fairness), stringResource(R.string.faq_a_security_fairness)),
                            Triple(FaqCategory.VIP_KYC, stringResource(R.string.faq_q_kyc_limits), stringResource(R.string.faq_a_kyc_limits)),
                            Triple(FaqCategory.VIP_KYC, stringResource(R.string.faq_q_vip_refer), stringResource(R.string.faq_a_vip_refer)),
                            Triple(FaqCategory.GAMES, stringResource(R.string.faq_q_casino_rules), stringResource(R.string.faq_a_casino_rules)),
                            Triple(FaqCategory.GAMES, stringResource(R.string.faq_q_notifications_support), stringResource(R.string.faq_a_notifications_support))
                        )
                        val visibleFaqs = faqCatalog.filter { (cat, q, a) ->
                            val catMatch = selectedFaqCategory == FaqCategory.ALL || cat == selectedFaqCategory
                            val query = faqSearchQuery.trim()
                            catMatch && (query.isBlank() || q.contains(query, true) || a.contains(query, true))
                        }

                        OutlinedTextField(
                            value = faqSearchQuery,
                            onValueChange = { faqSearchQuery = it },
                            placeholder = { Text("Search FAQ...", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("support_faq_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FaqCategory.values().forEach { cat ->
                                val selected = selectedFaqCategory == cat
                                Surface(
                                    color = if (selected) GoldPrimary else DarkCardSurface,
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { selectedFaqCategory = cat }
                                ) {
                                    Text(
                                        text = cat.label,
                                        color = if (selected) DarkBackground else TextSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(visibleFaqs) { (cat, q, a) ->
                                val isExp = expandedFaqId == q
                                Surface(
                                    color = if (isExp) DarkCardSurface else DarkSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isExp) GoldPrimary.copy(alpha = 0.6f) else DarkBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { expandedFaqId = if (isExp) null else q }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(q, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                            Icon(if (isExp) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = GoldPrimary)
                                        }
                                        if (isExp) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(a, color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Button(
                                                onClick = {
                                                    inputText = "Help with: $q"
                                                    activeTab = 0
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = ChatHeaderRed),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Ask $agentHandle in Chat", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Clean Light Chat Feed matching the user's screenshot
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(ChatBgLight),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Connection Timeline Banner (matching screenshot)
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    color = ChatBubbleGray,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Connecting you to a live agent",
                                            color = ChatTextDark,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = formatChatTime(joinTimestamp),
                                            color = ChatTextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "$brandLabel Support - 24x7 is forwarding the chat",
                                    color = ChatTextMuted,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Connected to Live agent",
                                    color = ChatTextMuted,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center
                                )
                                if (callSettings.doNotDisturb) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = Color(0xFFFFEBEE),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, ChatHeaderRed.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "🔕 Voice calls are in Do Not Disturb mode. Chat support is live!",
                                            color = ChatHeaderRed,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        items(conversation) { msg ->
                            SupportBubble(
                                msg = msg,
                                playerDisplayName = playerLabel,
                                onOpenPhoto = { zoomPhotoUri = it },
                                onOpenFile = { ChatAttachmentHelper.openChatAttachment(context, msg) }
                            )
                        }
                    }

                    // Withdrawal 24h note + Category Selector: Deposit | Withdrawal | Other
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                    ) {
                        HorizontalDivider(color = ChatDividerLight)

                        // Encoding indicator
                        if (isEncodingAttachment) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = ChatHeaderRed, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("File attach ho rahi hai...", color = ChatHeaderRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Pending Attachment Preview
                        val currentAttachment = attachedPayload
                        if (currentAttachment != null) {
                            Surface(
                                color = Color(0xFFFFF3F3),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, ChatHeaderRed.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (currentAttachment.type) {
                                            ChatAttachmentType.PHOTO -> Icons.Default.Image
                                            ChatAttachmentType.PDF -> Icons.Default.PictureAsPdf
                                            else -> Icons.Default.Description
                                        },
                                        contentDescription = null,
                                        tint = ChatHeaderRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = currentAttachment.fileName,
                                        color = ChatTextDark,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { attachedPayload = null },
                                        modifier = Modifier.testTag("support_remove_attachment")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = ChatTextMuted)
                                    }
                                }
                            }
                        }

                        // Compact Category Pills: Deposit | Withdrawal | Other
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SupportChatCategory.values().forEach { cat ->
                                val isSelected = selectedCategory == cat
                                Surface(
                                    color = if (isSelected) ChatHeaderRed else ChatBubbleGray,
                                    shape = RoundedCornerShape(99.dp),
                                    border = BorderStroke(1.dp, if (isSelected) ChatHeaderRed else ChatDividerLight),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { selectedCategory = cat }
                                        .testTag("support_category_${cat.key}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(
                                            text = cat.label,
                                            color = if (isSelected) Color.White else ChatTextDark,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Expandable + Attachment Tray (Photo | PDF / Document / File)
                        if (showAttachMenu) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showAttachMenu = false
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    border = BorderStroke(1.dp, ChatHeaderRed),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("support_attach_photo")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = ChatHeaderRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Photo", color = ChatTextDark, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        showAttachMenu = false
                                        documentPickerLauncher.launch(ChatAttachmentHelper.DOCUMENT_MIME_TYPES)
                                    },
                                    border = BorderStroke(1.dp, ChatHeaderRed),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("support_attach_file")
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = ChatHeaderRed, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PDF / File", color = ChatTextDark, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        HorizontalDivider(color = ChatDividerLight)

                        // Screenshot-style Bottom Composer:  +  | We are here to help you | [Mic/Call] [Send]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showAttachMenu = !showAttachMenu },
                                modifier = Modifier.testTag("support_plus_attach_button")
                            ) {
                                Icon(
                                    imageVector = if (showAttachMenu) Icons.Default.Close else Icons.Default.Add,
                                    contentDescription = "Attach Photo or File",
                                    tint = ChatTextDark
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(ChatDividerLight)
                            )

                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                placeholder = {
                                    Text(
                                        text = "We are here to help you",
                                        color = ChatTextMuted,
                                        fontSize = 13.5.sp
                                    )
                                },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = ChatTextDark,
                                    unfocusedTextColor = ChatTextDark
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("support_message_input")
                            )

                            IconButton(
                                onClick = { startDirectAdminCall() },
                                modifier = Modifier.testTag("support_mic_call_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice Call Admin",
                                    tint = if (callSettings.doNotDisturb) Color(0xFFBDBDBD) else ChatTextMuted
                                )
                            }

                            IconButton(
                                onClick = { sendMessage(inputText, attachedPayload, selectedCategory) },
                                enabled = !isEncodingAttachment,
                                modifier = Modifier.testTag("support_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = if (inputText.isNotBlank() || attachedPayload != null) ChatHeaderRed else Color(0xFFBDBDBD)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Active Direct Player <-> Admin Call Dialog
    val openCallId = activeCallId
    if (openCallId != null) {
        DirectSupportCallDialog(
            repository = repo,
            callId = openCallId,
            localRole = "player",
            localDisplayName = playerLabel,
            onDismiss = { activeCallId = null }
        )
    }

    if (showInAppCallDialog) {
        InAppCallingDialog(
            isMiningApp = isMiningOnly,
            onEndCall = { showInAppCallDialog = false }
        )
    }

    // Full-screen photo zoom dialog
    if (zoomPhotoUri != null) {
        val targetUri = zoomPhotoUri.orEmpty()
        val zoomBmp by produceState<Bitmap?>(
            initialValue = ImageUtils.peekSampledBitmap(targetUri, 1440),
            key1 = targetUri
        ) {
            if (value == null && (targetUri.startsWith("data:image") || targetUri.length > 200)) {
                value = withContext(Dispatchers.Default) {
                    ImageUtils.base64ToSampledBitmap(targetUri, 1440)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { zoomPhotoUri = null },
            title = { Text("PHOTO PREVIEW", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .background(Color.Black, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = zoomBmp
                    if (bmp != null) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "Zoomed Photo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    } else {
                        AsyncImage(model = targetUri, contentDescription = "Zoomed Photo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                }
            },
            confirmButton = {
                Button(onClick = { zoomPhotoUri = null }, colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary)) {
                    Text("CLOSE", color = DarkBackground, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = DarkSurface
        )
    }
}

private fun formatChatTime(timestamp: Long): String {
    return try {
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(timestamp))
    } catch (_: Exception) {
        ""
    }
}

@Composable
fun SupportBubble(
    msg: SupportChatMessage,
    playerDisplayName: String = "Player",
    onOpenPhoto: (String) -> Unit = {},
    onOpenFile: () -> Unit = {}
) {
    val isUser = msg.sender == "user"
    val isAdmin = msg.sender == "admin"
    val agentHandle = SupportChatCatalog.formatAgentHandle(msg.agentName.ifBlank { msg.userName })
    val category = SupportChatCatalog.categoryFromKey(msg.category)
    val timeText = remember(msg.timestamp) { formatChatTime(msg.timestamp) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (!isUser) {
            Text(
                text = agentHandle,
                color = ChatTextMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 3.dp)
            )
        }

        Surface(
            color = if (isUser) Color(0xFFFFF1F1) else ChatBubbleGray,
            shape = RoundedCornerShape(12.dp),
            shadowElevation = 0.5.dp,
            border = if (isAdmin) BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)) else null,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                // Quoted Reply Header (matching screenshot's red left bar + ↩ PlayerName / Category)
                if (msg.id.startsWith("BOT-") || msg.id.startsWith("ADM_MSG-") || isUser) {
                    Surface(
                        color = ChatCardWhite,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(ChatHeaderRed)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = null,
                                            tint = ChatTextMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = if (isUser) playerDisplayName else msg.userMobile.takeLast(4).let { playerDisplayName.ifBlank { "Player$it" } },
                                            color = ChatTextDark,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = timeText,
                                        color = ChatTextMuted,
                                        fontSize = 9.5.sp
                                    )
                                }
                                Text(
                                    text = category.label,
                                    color = ChatTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Photo Attachment (tap to zoom)
                if (msg.attachmentType == ChatAttachmentType.PHOTO && msg.attachmentUri.isNotBlank()) {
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
                    val loadedBmp = bmp
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenPhoto(msg.attachmentUri) }
                    ) {
                        if (loadedBmp != null) {
                            Image(
                                bitmap = loadedBmp.asImageBitmap(),
                                contentDescription = "Attached Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(150.dp)
                            )
                        } else {
                            AsyncImage(
                                model = msg.attachmentUri,
                                contentDescription = "Attached Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(150.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // PDF / Document Attachment (tap to open)
                if (msg.attachmentType == ChatAttachmentType.PDF || msg.attachmentType == ChatAttachmentType.DOCUMENT) {
                    ChatDocumentAttachmentCard(msg = msg, onOpen = onOpenFile)
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (msg.text.isNotBlank()) {
                    Text(
                        text = msg.text,
                        color = ChatTextDark,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }

                // Timestamp bottom-right
                Text(
                    text = timeText,
                    color = ChatTextMuted,
                    fontSize = 9.5.sp,
                    modifier = Modifier.align(Alignment.End).padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
fun InAppCallingDialog(
    isMiningApp: Boolean = false,
    onEndCall: () -> Unit
) {
    var callSeconds by remember { mutableIntStateOf(0) }
    var isMuted by remember { mutableStateOf(false) }
    var isSpeaker by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            callSeconds++
        }
    }

    val durationStr = String.format(Locale.US, "%02d:%02d", callSeconds / 60, callSeconds % 60)

    AlertDialog(
        onDismissRequest = onEndCall,
        title = null,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(ChatHeaderRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (isMiningApp) "ANGPT Mining Support" else "51 Club Support",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = GoldPrimary)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (callSeconds < 3) "Ringing..." else "Connected • $durationStr",
                    color = if (callSeconds < 3) GoldLight else NeonGreen,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = { isMuted = !isMuted }) {
                        Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Mute", tint = Color.White)
                    }
                    IconButton(onClick = onEndCall) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(CircleShape).background(ChatHeaderRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                        }
                    }
                    IconButton(onClick = { isSpeaker = !isSpeaker }) {
                        Icon(if (isSpeaker) Icons.Default.VolumeUp else Icons.Default.VolumeMute, contentDescription = "Speaker", tint = Color.White)
                    }
                }
            }
        },
        confirmButton = {},
        containerColor = DarkSurface
    )
}

fun openWhatsApp(context: Context, phoneNumber: String, isMiningApp: Boolean = false) {
    try {
        val cleanNumber = phoneNumber.replace("+", "").replace(" ", "").trim()
        val brand = if (isMiningApp) "ANGPT%20MINING" else "51CLUB"
        val url = "https://api.whatsapp.com/send?phone=91$cleanNumber&text=Hello%20$brand%20Customer%20Support%2C%20I%20need%20help"
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "WhatsApp not found. Please call $phoneNumber", Toast.LENGTH_LONG).show()
    }
}

fun makePhoneCall(context: Context, phoneNumber: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber")))
    } catch (_: Exception) {
        Toast.makeText(context, "Call helpline: $phoneNumber", Toast.LENGTH_LONG).show()
    }
}
