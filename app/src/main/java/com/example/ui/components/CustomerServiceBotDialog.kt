package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import coil.compose.AsyncImage
import com.example.data.GameRepository
import com.example.model.ChatAttachmentType
import com.example.model.SupportChatMessage
import com.example.ui.theme.*
import com.example.util.UpiPaymentHelper
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.res.stringResource
import com.example.R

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
    val adminConfig by repo.adminConfig.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var faqSearchQuery by remember { mutableStateOf("") }
    var selectedFaqCategory by remember { mutableStateOf(FaqCategory.ALL) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    var inputText by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    var attachedBase64 by remember { mutableStateOf("") }
    var attachedType by remember { mutableStateOf(ChatAttachmentType.NONE) }
    var attachedFileName by remember { mutableStateOf("") }

    var showInAppCallDialog by remember { mutableStateOf(false) }
    var localSessionMessages by remember { mutableStateOf<List<SupportChatMessage>>(emptyList()) }

    // Normalize phone number for robust matching (with or without +91)
    val userMobile = currentUser?.mobileNumber?.takeLast(10) ?: "Guest"
    val defaultWelcome = remember(userMobile) {
        listOf(
            SupportChatMessage(
                id = "welcome",
                userId = userMobile,
                userName = currentUser?.name ?: "Player",
                userMobile = userMobile,
                sender = "bot",
                text = "🙏 नमस्ते! श्री गणेश 24x7 लाइव कस्टमर केयर और चैट सपोर्ट में आपका स्वागत है।\n\nडिपॉजिट (UTR), विथड्रॉल, गेम रूल्स या अकाउंट संबंधी किसी भी सहायता के लिए यहाँ मैसेज लिखें या पेमेंट रसीद/स्क्रीनशॉट भेजें!",
                timestamp = System.currentTimeMillis() - 1000
            )
        )
    }

    val conversation = remember(allSupportMessages, userMobile, localSessionMessages) {
        val cloudSpecific = allSupportMessages.filter {
            it.userMobile.takeLast(10) == userMobile ||
            it.userId == userMobile ||
            it.userMobile == userMobile ||
            userMobile == "Guest"
        }
        (defaultWelcome + cloudSpecific + localSessionMessages).distinctBy { it.id }.sortedBy { it.timestamp }
    }

    // Photo Picker with automatic Base64 compression for Cross-Phone Admin Sync
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedUri = uri
            attachedType = ChatAttachmentType.PHOTO
            attachedFileName = "Screenshot_${System.currentTimeMillis() % 10000}.jpg"
            coroutineScope.launch {
                val b64 = ImageUtils.uriToBase64(context, uri)
                if (b64 != null) {
                    attachedBase64 = b64
                }
            }
            Toast.makeText(context, "📸 फोटो अटैच हो गई!", Toast.LENGTH_SHORT).show()
        }
    }

    // PDF Document Picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedUri = uri
            attachedType = ChatAttachmentType.PDF
            attachedFileName = "Bank_Statement_${System.currentTimeMillis() % 10000}.pdf"
            Toast.makeText(context, "PDF attached: $attachedFileName", Toast.LENGTH_SHORT).show()
        }
    }

    // Scroll to bottom on new message
    LaunchedEffect(conversation.size) {
        if (conversation.isNotEmpty()) {
            listState.animateScrollToItem(conversation.size - 1)
        }
    }

    fun sendMessage(text: String, attachUri: Uri? = null, attachType: ChatAttachmentType = ChatAttachmentType.NONE, fileName: String = "") {
        if (text.isBlank() && attachUri == null && attachedBase64.isBlank()) return

        val finalAttachUri = if (attachType == ChatAttachmentType.PHOTO && attachedBase64.isNotBlank()) {
            attachedBase64
        } else {
            attachUri?.toString() ?: ""
        }

        val userMsg = SupportChatMessage(
            id = "MSG-${System.currentTimeMillis()}",
            userId = userMobile,
            userName = currentUser?.name ?: "Player ${userMobile.takeLast(4)}",
            userMobile = userMobile,
            sender = "user",
            text = text,
            attachmentType = attachType,
            attachmentUri = finalAttachUri,
            attachmentFileName = fileName,
            timestamp = System.currentTimeMillis()
        )
        // Add immediately to local state so user sees it right away!
        localSessionMessages = localSessionMessages + userMsg
        repo.sendChatMessage(userMsg)

        inputText = ""
        attachedUri = null
        attachedBase64 = ""
        attachedType = ChatAttachmentType.NONE
        attachedFileName = ""

        // Intelligent Automated Bot Response Engine (Hindi + English + Hinglish)
        coroutineScope.launch {
            delay(400)
            val lower = text.lowercase()
            val replyText = when {
                attachType == ChatAttachmentType.PHOTO || attachType == ChatAttachmentType.PDF ->
                    "✅ File Received ($fileName)!\n\nAapka screenshot hamari 24x7 verification team ko bhej diya gaya hai. UTR verification ke baad wallet balance 2-5 minute me update ho jayega!"

                // Statements / Passbook / Excel / PDF
                lower.contains("statement") || lower.contains("stetment") || lower.contains("pdf") || lower.contains("excel") || lower.contains("xl") || lower.contains("passbook") || lower.contains("hisab") || lower.contains("report") ->
                    "📊 Account Statement & Passbook (स्टेटमेंट रिपोर्ट):\n\n1. Wallet > Passbook tab me jayein.\n2. Wahan 'EXCEL (.CSV)' aur 'PDF STATEMENT' button par click karke poora deposit aur withdrawal hisab download/share kar sakte hain!\n3. Aap filter bhi kar sakte hain (All / Deposits / Withdrawals)."

                // Deposit / Recharge / UTR / Paisa
                lower.contains("deposit") || lower.contains("recharge") || lower.contains("jama") || lower.contains("utr") || lower.contains("bharatpe") || lower.contains("qr") || lower.contains("paisa") || lower.contains("add") ->
                    "💰 Deposit & Recharge Help (जमा सहायता):\n\n• Official Merchant UPI: ${UpiPaymentHelper.maskUpiIdLast4(repo.adminConfig.value.merchantUpiId)}\n• Min Deposit: ₹${repo.adminConfig.value.minDepositAmount.toInt()} | Max: ₹${repo.adminConfig.value.maxDepositAmount.toInt()}\n• QR Code: Wallet > Deposit tab me live UPI QR code show ho raha hai, kisi bhi UPI app (PhonePe/GPay/Paytm) se scan karein.\n• Payment ke baad 12-digit UTR No. enter karke Confirm karein. 2 se 5 minute me balance approve ho jayega!"

                // Withdrawal / Withrol / Nikasi
                lower.contains("withdraw") || lower.contains("withrol") || lower.contains("nikasi") || lower.contains("payout") || lower.contains("bank") || lower.contains("kab aayega") || lower.contains("kitna time") ->
                    "🏦 Withdrawal Help (निकासी सहायता):\n\n• Min Withdrawal Limit: ₹${repo.adminConfig.value.minWithdrawalAmount.toInt()}\n• Wallet > Withdraw tab me jakar apna UPI ID ya Bank Account number enter karein.\n• Payouts 5 se 15 minute ke andar direct bank account me transfer ho jate hain!"

                // Mining Plans & Daily Withdrawal (Mining mode only)
                isMiningOnly && (lower.contains("plan") || lower.contains("mining") || lower.contains("roi") || lower.contains("daily") || lower.contains("60") || lower.contains("90") || lower.contains("180")) ->
                    "⛏️ ANGPT Mining & Daily Withdrawal:\n\n• Daily Plans: ₹2,900, ₹3,500, ₹4,500, ₹6,500, ₹8,500 aur ₹9,500 available hain.\n• 60-Day Plans: ₹2,100 se ₹15,00,000 tak available hain.\n• 90-Day Plans: ₹2,900 se ₹15,00,000 tak available hain.\n• VIP 180-Day Featured Plan: ₹95,000 par 16% Monthly Interest!\n• Plan validity poori na hone par bhi roz ka Daily Profit ('Daily Withdraw' tab se) sidhe withdrawable balance me nikal sakte hain."

                // VIP & Rewards
                lower.contains("vip") || lower.contains("bonus") || lower.contains("reward") || lower.contains("refer") ->
                    "👑 51CLUB VIP & Referral Rewards:\n\n• VIP Levels 1–10 par Level-Up Bonus aur Monthly Reward milta hai.\n• Safe Vault me 0.1% daily interest payein.\n• 1 Refer = ₹100 Bonus! Account > Refer & Earn se apna code share karein."

                // Balance / Logout / Session
                lower.contains("balance") || lower.contains("ballence") || lower.contains("zero") || lower.contains("logout") || lower.contains("refresh") || lower.contains("kat gaya") ->
                    "🛡️ Permanent Balance & Session Security:\n\nAapka account refresh hone par logout nahi hoga! Aur logout karke login karne par bhi aapka exact Game ID aur wallet balance 100% safe restore hota hai."

                // Calling / Phone / Helpline / Live Chat Support
                lower.contains("call") || lower.contains("phone") || lower.contains("helpline") || lower.contains("number") || lower.contains("contact") || lower.contains("baat") || lower.contains("admin") ->
                    "💬 24x7 इन-ऐप लाइव चैट सपोर्ट:\n\nआपको किसी भी नंबर पर कॉल करने की आवश्यकता नहीं है। आप यहाँ सीधे इन-ऐप चैट में मैसेज या पेमेंट स्क्रीनशॉट भेजें, एडमिन टीम तुरंत वेरीफाई करके मदद करेगी।"

                // Games: Blackjack, Poker, Slots, Roulette, Bingo, Teen Patti, Dragon Tiger, Aviator, Car Racing, Cricket
                lower.contains("blackjack") || lower.contains("21") ->
                    "🃏 Blackjack 21 Royal Rules:\n\n• Beat dealer's hand without going over 21 (Natural 21 pays 3:2!).\n• Supports Hit, Stand, Double Down (2x bet), Single Player & 3-Seat Multiplayer!\n• Switch between Real Cash & Free Practice Chips anytime on the table."
                lower.contains("hold'em") || lower.contains("holdem") || lower.contains("texas") || lower.contains("poker") ->
                    "♠️ Texas Hold'em Poker:\n\n• 2 Hole Cards + 5 Community Cards (Flop, Turn, River) with automatic Best 5-Card hand ranking (Royal Flush to High Card).\n• Choose Cash Table or VIP Sit & Go Tournament, plus Free Practice Chips!"
                lower.contains("roulette") || lower.contains("tornado") ->
                    "🎡 Roulette & Tornado 500x:\n\n• Bet Red/Black, Even/Odd, Dozens or Straight Numbers (up to 500x multiplier!). Toggle Practice Mode free chips on top bar."
                lower.contains("slot") || lower.contains("fruit") || lower.contains("theme") ->
                    "🎰 Royal Slot Games:\n\n• Choose from 3 luxury Slot Themes (Vegas 777, Neon, Royal Gold) + toggle Jackpot Practice Points anytime."
                lower.contains("bingo") ->
                    "🔵 Bingo Hall & Skill Blitz:\n\n• Switch between Daily Bingo, Multiplayer Hall, and Practice Room inside the Bingo screen."
                lower.contains("teen patti") || lower.contains("private room") ->
                    "🃏 Teen Patti Royal:\n\n• Classic 3-Card poker (Trail > Pure Sequence > Sequence > Color > Pair > High Card). Supports Live Table, Practice Mode & Private Room (#TPxxxx) codes!"
                lower.contains("dragon") || lower.contains("tiger") ->
                    "🐉 Dragon vs Tiger: 15-second fast casino table. Highest card wins (A=1, K=13). Tie pays 8x!"
                lower.contains("aviator") || lower.contains("crash") ->
                    "✈️ Aviator: Plane udne se pehle Cashout karein. Multiplier 1.01x se 50x tak jata hai!"
                lower.contains("car") || lower.contains("racing") ->
                    "🏎️ Speed Car Racing: Ferrari (40x), Lamborghini (20x), Porsche (10x), Mercedes/BMW (5x)!"
                lower.contains("cricket") ->
                    "🏏 Live Cricket Betting: Asia Cup ball-by-ball live odds par bet lagayein (Dot, 1 Run, Four 4, Six 6, Wicket)!"
                lower.contains("kyc") || lower.contains("pan") || lower.contains("aadhaar") || lower.contains("limit") ->
                    "🛡️ KYC Verification & Payout Limits:\n\nMy Account > KYC Verification me apna PAN aur Aadhaar details submit karein. Verified players ko priority fast payouts aur higher daily limits milte hain!"
                lower.contains("notification") || lower.contains("alert") || lower.contains("bell") ->
                    "🔔 In-App Notification Center:\n\nTop header me Bell icon par tap karke sabhi deposit, withdrawal, promo bonus aur admin broadcast alerts ek jagah dekh sakte hain!"

                // Deposit help
                lower.contains("deposit") || lower.contains("add money") ->
                    "💳 Deposit Help:\n\nWallet me jakar QR Code scan karke payment karein aur 12-digit UTR submit karein. Admin approve karte hi balance turant add ho jayega!"

                // Hello / Hi
                lower.contains("hello") || lower.contains("hi") || lower.contains("namaste") || lower.contains("hey") || lower.contains("help") || lower.contains("madad") ->
                    if (isMiningOnly) {
                        "🙏 Namaste! Main ANGPT MINING ka 24x7 AI Support Bot hoon.\n\nMain Deposit, Daily Withdrawal, Excel/PDF Statements, Mining Plans, KYC aur Account queries me aapki poori madad kar sakta hoon."
                    } else {
                        "🙏 Namaste! Main 51CLUB ka 24x7 AI Support Bot hoon.\n\nMain Deposit (UTR), Withdrawal, Excel/PDF Statements, VIP Rewards, Game Rules, KYC aur Account queries me aapki poori madad kar sakta hoon."
                    }

                else ->
                    if (isMiningOnly) {
                        "🙏 Namaste! Aapka sandesh prapt hua hai.\n\nDeposit, Daily Withdrawal, Mining Plans, KYC ya Statements (Excel/PDF) help ke liye query likhein ya screenshot bhejein!"
                    } else {
                        "🙏 Namaste! Aapka sandesh prapt hua hai.\n\nDeposit, Withdrawal, Game Rules, VIP Rewards, KYC ya Statements (Excel/PDF) help ke liye query likhein ya screenshot bhejein!"
                    }
            }

            val botReply = SupportChatMessage(
                id = "BOT-${System.currentTimeMillis()}",
                userId = userMobile,
                userName = "AI Support Bot",
                userMobile = userMobile,
                sender = "bot",
                text = replyText,
                timestamp = System.currentTimeMillis()
            )
            localSessionMessages = localSessionMessages + botReply
            repo.sendChatMessage(botReply)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(GoldPrimary, NeonGreen))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("24x7 CUSTOMER SERVICE CHAT", color = GoldPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(NeonGreen))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("24x7 Live Support Online", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 380.dp, max = 540.dp)
            ) {
                // 2-Tab Pill Switcher: Live Chat | FAQ & Help Desk
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isChatTab = activeTab == 0
                    Surface(
                        color = if (isChatTab) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isChatTab) GoldLight else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { activeTab = 0 }
                            .testTag("support_tab_chat")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = null,
                                tint = if (isChatTab) DarkBackground else GoldLight,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Live Chat",
                                color = if (isChatTab) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    val isFaqTab = activeTab == 1
                    Surface(
                        color = if (isFaqTab) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isFaqTab) GoldLight else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { activeTab = 1 }
                            .testTag("support_tab_faq")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.QuestionAnswer,
                                contentDescription = null,
                                tint = if (isFaqTab) DarkBackground else NeonGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "FAQ & Help Desk",
                                color = if (isFaqTab) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }

                if (activeTab == 1) {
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
                        val textMatch = query.isBlank() ||
                            q.contains(query, ignoreCase = true) ||
                            a.contains(query, ignoreCase = true)
                        catMatch && textMatch
                    }

                    // Player Ticket / Account Help Desk Status Card
                    Surface(
                        color = Color(0xFF131F2E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "PLAYER HELP DESK SUMMARY",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Game ID: ${currentUser?.id ?: "Guest"} • KYC: ${currentUser?.kycStatus?.name ?: "NOT_SUBMITTED"} • Balance: ₹${String.format("%.2f", currentUser?.wallet?.totalBalance ?: 0.0)}",
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = faqSearchQuery,
                        onValueChange = { faqSearchQuery = it },
                        placeholder = { Text("Search FAQ (deposit, kyc, poker, blackjack...)", fontSize = 11.5.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GoldPrimary, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = DarkBorder,
                            focusedContainerColor = DarkCardSurface,
                            unfocusedContainerColor = DarkCardSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("support_faq_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FaqCategory.values().forEach { cat ->
                            val selected = selectedFaqCategory == cat
                            Surface(
                                color = if (selected) GoldPrimary else DarkCardSurface,
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(0.8.dp, if (selected) GoldLight else DarkBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { selectedFaqCategory = cat }
                            ) {
                                Text(
                                    text = cat.label,
                                    color = if (selected) DarkBackground else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = q,
                                            color = if (isExp) GoldCream else TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = if (isExp) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = GoldPrimary
                                        )
                                    }
                                    if (isExp) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = a,
                                            color = TextSecondary,
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = cat.label,
                                                color = GoldLight,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Button(
                                                onClick = {
                                                    inputText = "Help with: $q"
                                                    activeTab = 0
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.heightIn(min = 38.dp)
                                            ) {
                                                Text(
                                                    text = "Ask Support in Live Chat",
                                                    color = DarkBackground,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Top Live Chat Status Info Banner
                    Surface(
                        color = Color(0xFF131F2E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("💬", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "24x7 लाइव चैट सपोर्ट: पेमेंट स्क्रीनशॉट भेजें या डिपॉजिट/विड्रॉल संबंधी सवाल पूछें।",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    HorizontalDivider(color = DarkBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Chat Messages Feed
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(conversation) { msg ->
                            SupportBubble(msg = msg)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Attachment preview pill if selected
                    if (attachedUri != null) {
                        Surface(
                            color = DarkSurfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(GoldPrimary, DarkBorder))),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (attachedType == ChatAttachmentType.PHOTO) Icons.Default.Image else Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (attachedType == ChatAttachmentType.PHOTO) NeonGreen else NeonRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = attachedFileName,
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                                IconButton(onClick = {
                                    attachedUri = null
                                    attachedType = ChatAttachmentType.NONE
                                    attachedFileName = ""
                                }, modifier = Modifier.size(20.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Remove", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Quick Suggestion Chips for Fast Action
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            if (isMiningOnly) {
                                listOf(
                                    "💰 Deposit / UTR Help" to "Deposit nahi aaya, UTR check karein",
                                    "🏦 Withdrawal Time" to "Withdrawal kitne time me aayega?",
                                    "📊 Excel/PDF Statement" to "Mujhe Deposit aur Withdrawal statement chahiye (Excel/PDF)",
                                    "⛏️ Daily Withdraw" to "Daily withdrawal aur mining plans kaise kaam karte hain?",
                                    "⚡ Live Chat Support" to "Admin team se baat karni hai"
                                )
                            } else {
                                listOf(
                                    "💰 Deposit / UTR Help" to "Deposit nahi aaya, UTR check karein",
                                    "🏦 Withdrawal Time" to "Withdrawal kitne time me aayega?",
                                    "🃏 Blackjack / Poker" to "Blackjack aur Texas Hold'em Poker kaise khele?",
                                    "📊 Excel/PDF Statement" to "Mujhe Deposit aur Withdrawal statement chahiye (Excel/PDF)",
                                    "👑 VIP & Bonus" to "VIP levels aur referral bonus kaise milta hai?",
                                    "⚡ Live Chat Support" to "Admin team se baat karni hai"
                                )
                            }
                        ) { (chipLabel, promptQuery) ->
                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(DarkBorder, GoldPrimary.copy(alpha = 0.4f)))),
                                modifier = Modifier.clickable {
                                    sendMessage(promptQuery, attachedUri, attachedType, attachedFileName)
                                }
                            ) {
                                Text(
                                    text = chipLabel,
                                    color = GoldLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Chat Input Row with Attachments
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Photo Attach Button
                        IconButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(DarkSurfaceVariant)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach Photo", tint = NeonGreen, modifier = Modifier.size(20.dp))
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // PDF Attach Button
                        IconButton(
                            onClick = {
                                documentPickerLauncher.launch(arrayOf("application/pdf"))
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(DarkSurfaceVariant)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Attach PDF", tint = NeonRed, modifier = Modifier.size(20.dp))
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Type query or issue...", fontSize = 12.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GoldPrimary,
                                focusedContainerColor = DarkCardSurface,
                                unfocusedContainerColor = DarkCardSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = {
                                sendMessage(inputText, attachedUri, attachedType, attachedFileName)
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = DarkBackground, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )

    // In-App VIP Voice Assistant Simulator Dialog
    if (showInAppCallDialog) {
        InAppCallingDialog(
            isMiningApp = isMiningOnly,
            onEndCall = { showInAppCallDialog = false }
        )
    }
}

@Composable
fun SupportBubble(msg: SupportChatMessage) {
    val isUser = msg.sender == "user"
    val isAdmin = msg.sender == "admin"
    val bubbleColor = when {
        isUser -> GoldPrimary.copy(alpha = 0.25f)
        isAdmin -> NeonGreen.copy(alpha = 0.2f)
        else -> DarkSurfaceVariant
    }
    val borderColor = when {
        isUser -> GoldPrimary.copy(alpha = 0.5f)
        isAdmin -> NeonGreen.copy(alpha = 0.5f)
        else -> DarkBorder
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        // Sender Label
        Text(
            text = when {
                isUser -> "You"
                isAdmin -> "👑 VIP Admin Care"
                else -> "🤖 Support Bot"
            },
            color = if (isUser) GoldLight else if (isAdmin) NeonGreen else TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        )

        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(12.dp),
            border = CardDefaults.outlinedCardBorder().copy(brush = Brush.horizontalGradient(listOf(borderColor, borderColor))),
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                // If Photo Attachment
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
                    if (loadedBmp != null) {
                        Image(
                            bitmap = loadedBmp.asImageBitmap(),
                            contentDescription = "Attached Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        AsyncImage(
                            model = msg.attachmentUri,
                            contentDescription = "Attached Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // If PDF Attachment
                if (msg.attachmentType == ChatAttachmentType.PDF) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.4f))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = NeonRed, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (msg.attachmentFileName.isNotBlank()) msg.attachmentFileName else "Document.pdf",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("PDF Document Attached", color = TextSecondary, fontSize = 9.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Text
                if (msg.text.isNotBlank()) {
                    Text(
                        text = msg.text,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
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

    val minutes = callSeconds / 60
    val seconds = callSeconds % 60
    val durationStr = String.format("%02d:%02d", minutes, seconds)

    AlertDialog(
        onDismissRequest = onEndCall,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(NeonGreen, DarkBackground)))
                        .border(3.dp, NeonGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(46.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isMiningApp) "ANGPT MINING VIP Executive" else "51CLUB VIP Executive",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = GoldPrimary)
                )

                Text(
                    text = "24x7 In-App Voice Desk",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (callSeconds < 3) "Ringing..." else "Call Connected • $durationStr",
                    color = if (callSeconds < 3) GoldLight else NeonGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Call Control Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute
                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(if (isMuted) GoldPrimary else DarkSurfaceVariant)
                    ) {
                        Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, contentDescription = "Mute", tint = if (isMuted) DarkBackground else Color.White)
                    }

                    // End Call
                    IconButton(
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(NeonRed)
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(30.dp))
                    }

                    // Speaker
                    IconButton(
                        onClick = { isSpeaker = !isSpeaker },
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(if (isSpeaker) NeonGreen else DarkSurfaceVariant)
                    ) {
                        Icon(if (isSpeaker) Icons.Default.VolumeUp else Icons.Default.VolumeMute, contentDescription = "Speaker", tint = if (isSpeaker) DarkBackground else Color.White)
                    }
                }
            }
        },
        confirmButton = {}
    )
}

fun openWhatsApp(context: Context, phoneNumber: String, isMiningApp: Boolean = false) {
    try {
        val cleanNumber = phoneNumber.replace("+", "").replace(" ", "").trim()
        val brand = if (isMiningApp) "ANGPT%20MINING" else "51CLUB"
        val url = "https://api.whatsapp.com/send?phone=91$cleanNumber&text=Hello%20$brand%20Customer%20Support%2C%20I%20need%20help"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "WhatsApp not found. Please call $phoneNumber", Toast.LENGTH_LONG).show()
    }
}

fun makePhoneCall(context: Context, phoneNumber: String) {
    try {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber"))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "Call helpline: $phoneNumber", Toast.LENGTH_LONG).show()
    }
}
