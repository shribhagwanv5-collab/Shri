package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.TopUpCoupon
import com.example.model.TopUpCouponStatus
import com.example.ui.theme.*

@Composable
fun MyTopUpCouponsScreen(
    repository: GameRepository,
    onBack: () -> Unit,
    onUseCouponForDeposit: (TopUpCoupon) -> Unit,
    onOpenSupport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val currentUser by repository.currentUser.collectAsState()
    val usedCodes by repository.usedTopUpCouponCodes.collectAsState()

    var selectedTab by remember { mutableStateOf(TopUpCouponStatus.UNUSED) }

    val allCoupons = remember(currentUser?.mobileNumber, usedCodes) {
        repository.getTopUpCouponsForCurrentUser()
    }
    val filteredCoupons = remember(allCoupons, selectedTab) {
        allCoupons.filter { it.status == selectedTab }
    }

    val coralRed = Color(0xFFFB5855)
    val coralDark = Color(0xFFE03E3B)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Navigation Bar
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("coupons_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = "My Top-Up Coupons",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = TextPrimary,
                            fontSize = 18.sp
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // 3-Tab Coral Header Bar: Unused | Used | Expired
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(coralDark, coralRed, coralDark))
                    )
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        TopUpCouponStatus.UNUSED to "Unused",
                        TopUpCouponStatus.USED to "Used",
                        TopUpCouponStatus.EXPIRED to "Expired"
                    ).forEach { (status, label) ->
                        val isSelected = selectedTab == status
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { selectedTab = status }
                                .testTag("coupon_tab_${status.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = label,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.72f),
                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.Medium,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (isSelected) {
                                Canvas(modifier = Modifier.size(width = 16.dp, height = 7.dp)) {
                                    val tri = Path().apply {
                                        moveTo(size.width / 2f, 0f)
                                        lineTo(size.width, size.height)
                                        lineTo(0f, size.height)
                                        close()
                                    }
                                    drawPath(tri, Color(0xFF0A0D16))
                                }
                            } else {
                                Spacer(modifier = Modifier.height(7.dp))
                            }
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredCoupons.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ConfirmationNumber,
                                    contentDescription = "No Coupons",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No ${selectedTab.name.lowercase()} coupons",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Active deposit coupons appear under Unused tab.",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredCoupons, key = { it.id }) { coupon ->
                        TopUpCouponTicketCard(
                            coupon = coupon,
                            coralRed = coralRed,
                            coralDark = coralDark,
                            onCopyCode = {
                                clipboardManager.setText(AnnotatedString(coupon.code))
                                Toast.makeText(context, "✅ Code Copied: ${coupon.code}", Toast.LENGTH_SHORT).show()
                            },
                            onUseClick = {
                                repository.selectTopUpCouponForDeposit(coupon)
                                Toast.makeText(
                                    context,
                                    "🎟️ ${coupon.bonusPercent}% Top-Up Coupon Applied!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onUseCouponForDeposit(coupon)
                            }
                        )
                    }

                    item {
                        Text(
                            text = "No more",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 24.dp)
                        )
                    }
                }
            }
        }

        // Floating Support Quick Bubble (like screenshot bottom-right)
        Surface(
            color = coralRed,
            shape = CircleShape,
            shadowElevation = 6.dp,
            border = BorderStroke(2.dp, Color.White),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .size(54.dp)
                .clip(CircleShape)
                .clickable { onOpenSupport() }
                .testTag("coupons_support_fab")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = "24x7 Coupon Support",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun TopUpCouponTicketCard(
    coupon: TopUpCoupon,
    coralRed: Color,
    coralDark: Color,
    onCopyCode: () -> Unit,
    onUseClick: () -> Unit
) {
    val isUsable = coupon.status == TopUpCouponStatus.UNUSED
    val ticketBg = MaterialTheme.colorScheme.background
    val cardBg = DarkSurface

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isUsable) coralRed.copy(alpha = 0.45f) else DarkBorder
        ),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coupon_ticket_${coupon.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Left Coral Ticket Stub with semicircular side notches
            Box(
                modifier = Modifier
                    .width(114.dp)
                    .fillMaxHeight()
                    .background(
                        if (isUsable) {
                            Brush.verticalGradient(listOf(coralRed, coralDark))
                        } else {
                            Brush.verticalGradient(listOf(Color(0xFF3E4452), Color(0xFF282C36)))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = 6.dp.toPx()
                    drawCircle(
                        color = ticketBg,
                        radius = r,
                        center = Offset(0f, size.height * 0.52f)
                    )
                    drawCircle(
                        color = cardBg,
                        radius = r,
                        center = Offset(size.width, size.height * 0.52f)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "${coupon.bonusPercent}%",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 30.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Up to ₹${String.format("%,.0f", coupon.maxBonusAmount)}",
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Right Coupon Details + Action Button
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Top-Up Coupons",
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onCopyCode() }
                ) {
                    Text(
                        text = "Code ${coupon.code}",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy Coupon Code",
                        tint = GoldLight,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = coupon.channelRestriction,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    text = "Valid until ${coupon.validUntil}",
                    color = TextSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onUseClick,
                    enabled = isUsable,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = coralRed,
                        disabledContainerColor = DarkCardSurface
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier
                        .widthIn(min = 104.dp)
                        .heightIn(min = 38.dp)
                        .testTag("use_coupon_btn_${coupon.code}")
                ) {
                    Text(
                        text = when (coupon.status) {
                            TopUpCouponStatus.UNUSED -> "Use"
                            TopUpCouponStatus.USED -> "Used"
                            TopUpCouponStatus.EXPIRED -> "Expired"
                        },
                        color = if (isUsable) Color.White else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
