package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCardSurface
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.GoldCream
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LuxuryBrushes
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class FaqCategory(val label: String) {
    ALL("All"),
    DEPOSITS("Deposits"),
    WITHDRAWALS("Withdrawals"),
    GAMES("Casino Games"),
    VIP_KYC("VIP & KYC")
}

private data class SupportFaqItem(
    val id: String,
    val category: FaqCategory,
    val question: String,
    val answer: String,
    val icon: ImageVector,
    val accentColor: Color,
    val ctaLabel: String? = null,
    val onCtaClick: (() -> Unit)? = null,
    val ctaTestTag: String = ""
)

@Composable
fun SupportFaqSection(
    minDepositAmount: Double = 100.0,
    minWithdrawalAmount: Double = 100.0,
    onNavigateToDeposit: (() -> Unit)? = null,
    onNavigateToWithdraw: (() -> Unit)? = null,
    onNavigateToPassbook: (() -> Unit)? = null,
    onOpenFullSupport: (() -> Unit)? = null,
    isMiningApp: Boolean = false,
    testTagPrefix: String = "support_faq",
    modifier: Modifier = Modifier
) {
    var selectedCategory by rememberSaveable { mutableStateOf(FaqCategory.ALL) }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    val qAddBalance = stringResource(R.string.faq_q_add_balance)
    val aAddBalance = stringResource(R.string.faq_a_add_balance, minDepositAmount.toInt().coerceAtLeast(1))
    val qWithdraw = stringResource(R.string.faq_q_withdraw_winnings)
    val aWithdraw = stringResource(R.string.faq_a_withdraw_winnings, minWithdrawalAmount.toInt().coerceAtLeast(1))
    val qProcessing = stringResource(R.string.faq_q_processing_time)
    val aProcessing = stringResource(R.string.faq_a_processing_time)
    val qSecurity = if (isMiningApp) {
        "Is my mining vault and wallet secure?"
    } else {
        stringResource(R.string.faq_q_security_fairness)
    }
    val aSecurity = if (isMiningApp) {
        "All mining plans and ledger entries are tamper-proof. Your funds are protected by Biometric Vault Lock, Safe Vault 0.1% daily interest, and 3% GST applies solely on Account Payouts."
    } else {
        stringResource(R.string.faq_a_security_fairness)
    }
    val qKyc = stringResource(R.string.faq_q_kyc_limits)
    val aKyc = stringResource(R.string.faq_a_kyc_limits)
    val qVipRefer = stringResource(R.string.faq_q_vip_refer)
    val aVipRefer = stringResource(R.string.faq_a_vip_refer)
    val qCasino = stringResource(R.string.faq_q_casino_rules)
    val aCasino = stringResource(R.string.faq_a_casino_rules)
    val qNotifSupport = stringResource(R.string.faq_q_notifications_support)
    val aNotifSupport = stringResource(R.string.faq_a_notifications_support)

    val ctaDeposit = stringResource(R.string.faq_cta_deposit)
    val ctaWithdraw = stringResource(R.string.faq_cta_withdraw)
    val ctaPassbook = stringResource(R.string.faq_cta_passbook)

    val faqItems = remember(
        qAddBalance, aAddBalance,
        qWithdraw, aWithdraw,
        qProcessing, aProcessing,
        qSecurity, aSecurity,
        qKyc, aKyc,
        qVipRefer, aVipRefer,
        qCasino, aCasino,
        qNotifSupport, aNotifSupport,
        onNavigateToDeposit, onNavigateToWithdraw, onNavigateToPassbook, onOpenFullSupport
    ) {
        listOf(
            SupportFaqItem(
                id = "deposit",
                category = FaqCategory.DEPOSITS,
                question = qAddBalance,
                answer = aAddBalance,
                icon = Icons.Default.AccountBalanceWallet,
                accentColor = GoldPrimary,
                ctaLabel = if (onNavigateToDeposit != null) ctaDeposit else null,
                onCtaClick = onNavigateToDeposit,
                ctaTestTag = "${testTagPrefix}_deposit_cta"
            ),
            SupportFaqItem(
                id = "withdraw",
                category = FaqCategory.WITHDRAWALS,
                question = qWithdraw,
                answer = aWithdraw,
                icon = Icons.Default.Payments,
                accentColor = NeonGreen,
                ctaLabel = if (onNavigateToWithdraw != null) ctaWithdraw else null,
                onCtaClick = onNavigateToWithdraw,
                ctaTestTag = "${testTagPrefix}_withdraw_cta"
            ),
            SupportFaqItem(
                id = "processing",
                category = FaqCategory.DEPOSITS,
                question = qProcessing,
                answer = aProcessing,
                icon = Icons.Default.Bolt,
                accentColor = GoldLight,
                ctaLabel = if (onNavigateToPassbook != null) ctaPassbook else null,
                onCtaClick = onNavigateToPassbook,
                ctaTestTag = "${testTagPrefix}_passbook_cta"
            ),
            SupportFaqItem(
                id = "security",
                category = FaqCategory.VIP_KYC,
                question = qSecurity,
                answer = aSecurity,
                icon = Icons.Default.VerifiedUser,
                accentColor = EmeraldAccent
            ),
            SupportFaqItem(
                id = "kyc",
                category = FaqCategory.VIP_KYC,
                question = qKyc,
                answer = aKyc,
                icon = Icons.Default.Badge,
                accentColor = Color(0xFF00E5FF)
            ),
            SupportFaqItem(
                id = "vip",
                category = FaqCategory.VIP_KYC,
                question = qVipRefer,
                answer = aVipRefer,
                icon = Icons.Default.CardGiftcard,
                accentColor = Color(0xFFFFB74D)
            ),
            SupportFaqItem(
                id = "casino",
                category = FaqCategory.GAMES,
                question = qCasino,
                answer = aCasino,
                icon = Icons.Default.Casino,
                accentColor = Color(0xFFE040FB)
            ),
            SupportFaqItem(
                id = "notif",
                category = FaqCategory.GAMES,
                question = qNotifSupport,
                answer = aNotifSupport,
                icon = Icons.Default.NotificationsActive,
                accentColor = GoldPrimary,
                ctaLabel = if (onOpenFullSupport != null) "Open Support Chat" else null,
                onCtaClick = onOpenFullSupport,
                ctaTestTag = "${testTagPrefix}_notif_support_cta"
            )
        )
    }

    val filteredItems = remember(faqItems, selectedCategory) {
        if (selectedCategory == FaqCategory.ALL) {
            faqItems
        } else {
            faqItems.filter { it.category == selectedCategory }
        }
    }

    val containerShape = remember { RoundedCornerShape(12.dp) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(DarkBackground.copy(alpha = 0.72f))
            .border(1.dp, ChampagneGold.copy(alpha = 0.28f), containerShape)
            .padding(10.dp)
            .testTag("${testTagPrefix}_container")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.QuestionAnswer,
                    contentDescription = "Frequently Asked Questions",
                    tint = GoldPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.faq_section_title),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = GoldCream,
                        letterSpacing = 0.7.sp,
                        fontSize = 11.5.sp
                    )
                )
            }

            Surface(
                color = ChampagneGold.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(0.6.dp, ChampagneGold.copy(alpha = 0.4f))
            ) {
                Text(
                    text = stringResource(R.string.faq_section_badge),
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FaqCategory.values().forEach { cat ->
                val isSelected = selectedCategory == cat
                Surface(
                    color = if (isSelected) GoldPrimary else DarkCardSurface,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(
                        0.8.dp,
                        if (isSelected) GoldLight else DarkBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .clickable { selectedCategory = cat }
                        .testTag("${testTagPrefix}_cat_${cat.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (isSelected) DarkBackground else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        filteredItems.forEachIndexed { index, item ->
            val isExpanded = expandedId == item.id
            val arrowRotation by animateFloatAsState(
                targetValue = if (isExpanded) 180f else 0f,
                animationSpec = tween(durationMillis = 180),
                label = "faq_arrow_rotation_${item.id}"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isExpanded) DarkCardSurface.copy(alpha = 0.85f) else Color.Transparent)
                    .then(
                        if (isExpanded) {
                            Modifier.border(
                                0.8.dp,
                                item.accentColor.copy(alpha = 0.35f),
                                RoundedCornerShape(10.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            expandedId = if (isExpanded) null else item.id
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("${testTagPrefix}_item_$index"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(item.accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = item.accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = item.question,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (isExpanded) GoldCream else TextPrimary,
                            fontWeight = if (isExpanded) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse answer" else "Expand answer",
                        tint = if (isExpanded) GoldPrimary else TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(arrowRotation)
                    )
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(130))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 46.dp, end = 10.dp, bottom = 10.dp)
                    ) {
                        Text(
                            text = item.answer,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        )

                        if (item.ctaLabel != null && item.onCtaClick != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.8.dp, item.accentColor.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(LuxuryBrushes.obsidianSpotlightGradient)
                                    .clickable { item.onCtaClick.invoke() }
                                    .testTag(item.ctaTestTag)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.ctaLabel,
                                        color = item.accentColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = item.accentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (index < filteredItems.lastIndex) {
                HorizontalDivider(
                    color = DarkBorder.copy(alpha = 0.5f),
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        if (onOpenFullSupport != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenFullSupport,
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${testTagPrefix}_open_full_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = null,
                    tint = DarkBackground,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "24x7 Support & Full FAQ",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }
    }
}
