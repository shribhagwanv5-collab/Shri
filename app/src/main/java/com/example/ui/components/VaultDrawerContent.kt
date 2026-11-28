package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CryptoDualCurrencyFormatter
import com.example.model.CryptoHubSection
import com.example.model.User
import com.example.ui.theme.*
import java.util.Locale

enum class VaultDrawerAction(
    val title: String,
    val icon: ImageVector,
    val section: CryptoHubSection? = null,
    val isUpiGateway: Boolean = false
) {
    NORMAL_VIP_PLANS("Normal / VIP Plans", Icons.Default.Layers, section = CryptoHubSection.NORMAL_VIP_PLANS),
    DAILY_WITHDRAW("Daily Withdraw", Icons.Default.Payments, section = CryptoHubSection.DAILY_WITHDRAW),
    E_NACH_MANDATE("e-NACH Mandate", Icons.Default.AccountBalance, section = CryptoHubSection.E_NACH_MANDATE),
    OVERVIEW("Overview", Icons.Default.GridView, section = CryptoHubSection.OVERVIEW),
    INVEST_TRADE("Invest & Trade", Icons.Default.SwapHoriz, section = CryptoHubSection.INVEST_TRADE),
    MINING_HUB("Mining Hub", Icons.Default.Memory, section = CryptoHubSection.MINING_HUB),
    PORTFOLIO("Portfolio", Icons.Default.PieChart, section = CryptoHubSection.PORTFOLIO),
    UPI_GATEWAY("UPI & Gateway", Icons.Default.CreditCard, isUpiGateway = true),
    ACTIVITY("Activity", Icons.Default.History, section = CryptoHubSection.ACTIVITY)
}

@Composable
fun VaultDrawerSheetContent(
    user: User?,
    activeSection: CryptoHubSection?,
    netWorthInr: Double,
    walletCashInr: Double,
    usdtRateInr: Double,
    onActionClick: (VaultDrawerAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val netWorthUsdt = CryptoDualCurrencyFormatter.usdtFromInr(netWorthInr, usdtRateInr)
    val cashUsdt = CryptoDualCurrencyFormatter.usdtFromInr(walletCashInr, usdtRateInr)
    val drawerBg = Color(0xFF0E131D)
    val activePillBg = Color(0xFF1F293B)

    ModalDrawerSheet(
        drawerContainerColor = drawerBg,
        drawerContentColor = TextPrimary,
        modifier = modifier
            .widthIn(max = 310.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(drawerBg)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Brand & Close Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.app_logo),
                        contentDescription = "ANGPT MINING Logo",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, GoldPrimary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ANGPT MINING",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "₹+USDT",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("vault_drawer_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Vault Menu",
                        tint = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Scrollable Nav Items List
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VaultDrawerAction.entries.forEach { action ->
                    val isSelected = action.section != null && action.section == activeSection
                    Surface(
                        color = if (isSelected) activePillBg else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable { onActionClick(action) }
                            .testTag("vault_drawer_item_${action.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.title,
                                tint = if (isSelected) GoldPrimary else Color(0xFF94A3B8),
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = action.title,
                                color = if (isSelected) Color.White else Color(0xFFCBD5E1),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))

            // Net Worth & Cash Summary (Both INR & USDT)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Net Worth",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${String.format(Locale.US, "%,.2f", netWorthInr)}",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.5.sp
                        )
                        Text(
                            text = "${String.format(Locale.US, "%,.2f", netWorthUsdt)} USDT",
                            color = GoldPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INR / USDT Cash",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${String.format(Locale.US, "%,.2f", walletCashInr)}",
                            color = NeonGreen,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${String.format(Locale.US, "%,.2f", cashUsdt)} USDT",
                            color = EmeraldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color(0xFF1E293B), thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            // Bottom User Profile Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, GoldPrimary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                ) {
                    ProfileAvatarImage(
                        user = user,
                        shape = RoundedCornerShape(10.dp),
                        contentDescription = "User Avatar",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.name?.ifBlank { "VIP Member" } ?: "VIP Member",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Verified Vault • ${user?.vipTier?.name ?: "VIP"}",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
