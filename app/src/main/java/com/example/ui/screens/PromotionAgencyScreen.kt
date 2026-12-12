package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.TransactionStatus
import com.example.model.TransactionType
import com.example.model.User
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun PromotionAgencyScreen(
    user: User?,
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val currentUserState by repository.currentUser.collectAsState()
    val allUsers by repository.allUsers.collectAsState()
    val transactions by repository.transactions.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()

    val activeUser = currentUserState ?: user
    val refCode = activeUser?.referralCode?.takeIf { it.isNotBlank() }
        ?: "SG${activeUser?.mobileNumber?.takeLast(5) ?: "78210"}"
    val invitationLink = repository.getReferralLinkForCode(refCode)

    // Real platform referral & subordinate metrics (no fake hardcoded numbers)
    val directSubordinates = remember(allUsers, activeUser?.mobileNumber, activeUser?.referralCode) {
        val mob = activeUser?.mobileNumber.orEmpty()
        val code = activeUser?.referralCode.orEmpty()
        if (mob.isBlank()) emptyList()
        else allUsers.filter {
            it.referredBy.isNotBlank() &&
                it.referredBy != "FAILED" &&
                (it.referredBy == mob || (code.isNotBlank() && it.referredBy.equals(code, ignoreCase = true)))
        }
    }
    val directMobiles = remember(directSubordinates) { directSubordinates.map { it.mobileNumber }.toSet() }
    val teamSubordinates = remember(allUsers, directMobiles) {
        if (directMobiles.isEmpty()) emptyList()
        else allUsers.filter {
            it.referredBy.isNotBlank() &&
                it.referredBy != "FAILED" &&
                it.referredBy in directMobiles
        }
    }
    val directDeposits = remember(transactions, directMobiles) {
        transactions.filter {
            it.userMobile in directMobiles &&
                it.type == TransactionType.DEPOSIT &&
                it.status == TransactionStatus.APPROVED
        }
    }
    val teamMobiles = remember(teamSubordinates) { teamSubordinates.map { it.mobileNumber }.toSet() }
    val teamDeposits = remember(transactions, teamMobiles) {
        transactions.filter {
            it.userMobile in teamMobiles &&
                it.type == TransactionType.DEPOSIT &&
                it.status == TransactionStatus.APPROVED
        }
    }
    val referralCommissionHistory = remember(transactions, activeUser?.mobileNumber) {
        val mob = activeUser?.mobileNumber.orEmpty()
        if (mob.isBlank()) emptyList()
        else transactions.filter {
            it.userMobile == mob && (
                it.paymentMethod.contains("Refer", ignoreCase = true) ||
                    it.paymentMethod.contains("Welcome", ignoreCase = true) ||
                    it.remarks.contains("Refer", ignoreCase = true)
                )
        }
    }

    val directCountDisplay = maxOf(directSubordinates.size, activeUser?.totalReferrals ?: 0)
    val teamCountDisplay = teamSubordinates.size + directCountDisplay
    val totalEarnedDisplay = activeUser?.referralEarnings ?: 0.0

    var promoReferInput by remember { mutableStateOf("") }
    var promoReferMsg by remember { mutableStateOf("") }
    var promoReferIsError by remember { mutableStateOf(false) }
    var isApplyingPromoRefer by remember { mutableStateOf(false) }
    var showSubordinatesSection by remember { mutableStateOf(false) }
    var showCommissionSection by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F131C))
    ) {
        // Top Header
        Surface(color = DarkSurface, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("promo_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "AGENCY & PROMOTION",
                    fontWeight = FontWeight.Black,
                    color = GoldLight,
                    fontSize = 17.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Agency Commission & Live Referral Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1F2C)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(Color(0xFFFF3D71), Color(0xFFFF8A00)))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Agency & Referrals", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "₹${String.format(Locale.US, "%.2f", totalEarnedDisplay)}",
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFF5252),
                            fontSize = 32.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            color = Color(0xFFFFECEF),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (adminConfig.isReferralEnabled) {
                                    "Total referral commission • 1 Refer = ₹${adminConfig.defaultReferralBonus.toInt()}"
                                } else {
                                    "Referrals paused / failed by Admin"
                                },
                                color = Color(0xFFFF3D71),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Invite friends with your link or apply a friend's refer code below",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Real Subordinates Grid
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF131722))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Direct Subordinates
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Direct subordinates", color = Color(0xFFFF3D71), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(8.dp))

                                Text("$directCountDisplay", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Number of register", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("${directDeposits.size}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Deposit number", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("₹${directDeposits.sumOf { it.amount }.toInt()}", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Deposit amount", color = TextSecondary, fontSize = 10.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(130.dp)
                                    .background(Color(0xFF2C3549))
                            )

                            // Team Subordinates
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Team subordinates", color = Color(0xFFFF8A00), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(8.dp))

                                Text("$teamCountDisplay", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Number of register", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("${directDeposits.size + teamDeposits.size}", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Deposit number", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "₹${(directDeposits.sumOf { it.amount } + teamDeposits.sumOf { it.amount }).toInt()}",
                                    color = TextGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp
                                )
                                Text("Deposit amount", color = TextSecondary, fontSize = 10.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Big Red INVITATION LINK Share & Copy Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(invitationLink))
                                    val shareMsg = repository.getReferralShareMessageForCode(refCode)
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, shareMsg)
                                        type = "text/plain"
                                    }
                                    try {
                                        context.startActivity(Intent.createChooser(sendIntent, "Share Invitation Link"))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "✅ Invitation Link Copied!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3D71)),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("promo_share_link_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share link", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SHARE INVITE LINK", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(invitationLink))
                                    Toast.makeText(context, "✅ Invitation Link Copied!", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, Color(0xFFFF3D71)),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("promo_copy_link_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy link", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("COPY LINK", color = Color(0xFFFF5252), fontWeight = FontWeight.Black, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Copy Code Row
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(refCode))
                                    Toast.makeText(context, "✅ Invitation Code Copied: $refCode", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("promo_copy_code_row")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Copy invitation code", color = TextPrimary, fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(refCode, color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Enter / Apply Friend's Refer Code Field
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    activeUser?.referredBy == "FAILED" || !adminConfig.isReferralEnabled -> NeonRed.copy(alpha = 0.6f)
                                    activeUser?.referredBy?.isNotBlank() == true -> NeonGreen.copy(alpha = 0.6f)
                                    else -> Color(0xFFFF8A00).copy(alpha = 0.55f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("promo_refer_field_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "🎁 APPLY REFER CODE / LINK FIELD",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )

                                val appliedRef = activeUser?.referredBy.orEmpty()
                                when {
                                    appliedRef == "FAILED" -> {
                                        Surface(
                                            color = NeonRed.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Cancel, contentDescription = "Refer failed", tint = NeonRed, modifier = Modifier.size(20.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "❌ Refer Failed / Rejected by Admin. Aap dobara refer bonus claim nahi kar sakte.",
                                                    color = NeonRed,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp
                                                )
                                            }
                                        }
                                    }
                                    appliedRef.isNotBlank() -> {
                                        Surface(
                                            color = NeonGreen.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = "Refer applied", tint = NeonGreen, modifier = Modifier.size(20.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "✅ Refer Code Applied! Invited By: $appliedRef",
                                                    color = NeonGreen,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        if (!adminConfig.isReferralEnabled) {
                                            Text(
                                                text = "⚠️ Refer & Earn abhi Admin dwara band / failed kar diya gaya hai.",
                                                color = NeonRed,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Text(
                                                text = "Apne dost ka Refer Code, Link ya Mobile Number yahan dalein (₹${adminConfig.defaultReferralBonus.toInt()} Bonus):",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        }

                                        OutlinedTextField(
                                            value = promoReferInput,
                                            onValueChange = {
                                                promoReferInput = it
                                                promoReferMsg = ""
                                            },
                                            label = { Text("Enter Refer Code / Link / Mobile", fontSize = 12.sp) },
                                            placeholder = { Text("e.g. SG12345 ya 51club://refer?ref=...", fontSize = 11.sp) },
                                            singleLine = true,
                                            leadingIcon = {
                                                Icon(Icons.Default.ConfirmationNumber, contentDescription = null, tint = NeonGreen)
                                            },
                                            trailingIcon = {
                                                IconButton(
                                                    onClick = {
                                                        val pasted = clipboardManager.getText()?.text?.toString().orEmpty().trim()
                                                        if (pasted.isNotBlank()) {
                                                            promoReferInput = GameRepository.extractReferralCode(pasted).ifBlank { pasted }
                                                            promoReferMsg = ""
                                                        } else {
                                                            Toast.makeText(context, "Clipboard khali hai", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("promo_paste_refer_btn")
                                                ) {
                                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste Refer Code", tint = GoldPrimary)
                                                }
                                            },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = NeonGreen,
                                                unfocusedBorderColor = DarkBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("promo_refer_code_input")
                                        )

                                        Button(
                                            enabled = !isApplyingPromoRefer && promoReferInput.isNotBlank(),
                                            onClick = {
                                                isApplyingPromoRefer = true
                                                promoReferMsg = ""
                                                repository.applyReferralCodeInSettings(promoReferInput) { res ->
                                                    isApplyingPromoRefer = false
                                                    if (res.isSuccess) {
                                                        val okMsg = res.getOrNull() ?: "Refer Code Applied!"
                                                        promoReferIsError = false
                                                        promoReferMsg = okMsg
                                                        promoReferInput = ""
                                                        Toast.makeText(context, okMsg, Toast.LENGTH_LONG).show()
                                                    } else {
                                                        val errMsg = res.exceptionOrNull()?.message ?: "❌ Refer Failed!"
                                                        promoReferIsError = true
                                                        promoReferMsg = errMsg
                                                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("promo_apply_refer_btn")
                                        ) {
                                            Text(
                                                text = if (isApplyingPromoRefer) "VERIFYING..." else "APPLY REFER CODE (+BONUS)",
                                                color = DarkBackground,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.sp
                                            )
                                        }

                                        if (promoReferMsg.isNotBlank()) {
                                            Text(
                                                text = promoReferMsg,
                                                color = if (promoReferIsError) NeonRed else NeonGreen,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.testTag("promo_refer_status_text")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Subordinate Data Expandable Action
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSubordinatesSection = !showSubordinatesSection }
                                .testTag("promo_subordinate_data_btn")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Subordinate data (${directSubordinates.size})", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Icon(
                                        imageVector = if (showSubordinatesSection) Icons.Default.KeyboardArrowUp else Icons.Default.ChevronRight,
                                        contentDescription = "Toggle subordinate data",
                                        tint = TextSecondary
                                    )
                                }
                                AnimatedVisibility(visible = showSubordinatesSection) {
                                    Column(
                                        modifier = Modifier.padding(top = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (directSubordinates.isEmpty()) {
                                            Text(
                                                text = "Abhi koi subordinate join nahi hua hai. Apna Refer Link share karein!",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        } else {
                                            directSubordinates.forEach { sub ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(Color(0xFF1A1F2C))
                                                        .padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text(sub.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        Text("+91 ${sub.mobileNumber} • ${sub.id}", color = TextSecondary, fontSize = 10.sp)
                                                    }
                                                    Text("Active ✅", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Commission Detail Expandable Action
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showCommissionSection = !showCommissionSection }
                                .testTag("promo_commission_detail_btn")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Commission & Refer history (${referralCommissionHistory.size})", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Icon(
                                        imageVector = if (showCommissionSection) Icons.Default.KeyboardArrowUp else Icons.Default.ChevronRight,
                                        contentDescription = "Toggle commission detail",
                                        tint = TextSecondary
                                    )
                                }
                                AnimatedVisibility(visible = showCommissionSection) {
                                    Column(
                                        modifier = Modifier.padding(top = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (referralCommissionHistory.isEmpty()) {
                                            Text(
                                                text = "Abhi koi referral commission record nahi hai.",
                                                color = TextSecondary,
                                                fontSize = 11.sp
                                            )
                                        } else {
                                            referralCommissionHistory.take(15).forEach { tx ->
                                                val isFailed = tx.status == TransactionStatus.REJECTED || tx.paymentMethod.contains("Failed", ignoreCase = true)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(Color(0xFF1A1F2C))
                                                        .padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = tx.paymentMethod,
                                                            color = if (isFailed) NeonRed else NeonGreen,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 11.5.sp
                                                        )
                                                        Text(tx.remarks, color = TextSecondary, fontSize = 10.sp)
                                                    }
                                                    Text(
                                                        text = if (isFailed) "FAILED" else "+₹${tx.amount.toInt()}",
                                                        color = if (isFailed) NeonRed else GoldLight,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 11.5.sp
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
        }
    }
}
