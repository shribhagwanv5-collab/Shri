package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.model.User
import com.example.ui.theme.*

@Composable
fun TopHeaderBar(
    user: User?,
    onNavigateToWallet: () -> Unit,
    onNavigateToWithdraw: () -> Unit = onNavigateToWallet,
    onNavigateToProfile: () -> Unit,
    onNavigateToHome: () -> Unit,
    onOpenSupport: () -> Unit = {},
    onRefreshBalance: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    isMiningApp: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val logoResId = if (isMiningApp) R.drawable.app_logo else R.drawable.img_club51_luxury_seal_1796646848497
    val logoRequest = remember(context, logoResId) {
        ImageRequest.Builder(context)
            .data(logoResId)
            .size(96, 96)
            .precision(Precision.INEXACT)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .memoryCacheKey("top_bar_app_logo_$logoResId")
            .crossfade(false)
            .build()
    }

    Surface(
        color = DarkBackground,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Brand Seal + Editorial Serif Wordmark
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onNavigateToHome() }
                        .padding(2.dp)
                ) {
                    AsyncImage(
                        model = logoRequest,
                        contentDescription = if (isMiningApp) "ANGPT MINING Logo" else "51CLUB Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, LuxuryBrushes.goldBezelHorizontal, CircleShape)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMiningApp) "ANGPT MINING" else "51CLUB",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFontFamily,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp,
                                color = GoldCream,
                                fontSize = 13.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(NeonGreen)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (user != null) {
                                    val displayName = user.name.trim().ifBlank { "VIP ${user.id}" }
                                    "$displayName • ${user.id}"
                                } else if (isMiningApp) {
                                    "BTC Cloud Mining Vault"
                                } else {
                                    "48+ Live Games & Sports"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (user != null) GoldLight else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (user != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(DarkCardSurface)
                                .border(1.dp, LuxuryBrushes.goldBezelHorizontal, RoundedCornerShape(99.dp))
                                .clickable { onNavigateToWallet() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("wallet_balance_header_chip"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Wallet",
                                tint = GoldPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "₹${String.format("%.2f", user.wallet.totalBalance)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GoldCream,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Surface(
                            color = DarkSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.48f)),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onRefreshBalance() }
                                .testTag("refresh_balance_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Account Balance",
                                    tint = GoldLight,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Box(modifier = Modifier.size(34.dp)) {
                            Surface(
                                color = DarkSurface,
                                shape = CircleShape,
                                border = BorderStroke(
                                    1.dp,
                                    if (unreadNotificationCount > 0) GoldPrimary else ChampagneGold.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .size(32.dp)
                                    .align(Alignment.Center)
                                    .clip(CircleShape)
                                    .clickable { onOpenNotifications() }
                                    .testTag("notifications_bell_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (unreadNotificationCount > 0) {
                                            Icons.Default.NotificationsActive
                                        } else {
                                            Icons.Default.Notifications
                                        },
                                        contentDescription = "In-App Notifications",
                                        tint = if (unreadNotificationCount > 0) GoldPrimary else GoldLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (unreadNotificationCount > 0) {
                                Surface(
                                    color = NeonRed,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, DarkBackground),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                        .testTag("notifications_unread_badge")
                                ) {
                                    Text(
                                        text = if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString(),
                                        color = androidx.compose.ui.graphics.Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            color = DarkSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onOpenSupport() }
                                .testTag("customer_support_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.SupportAgent,
                                    contentDescription = "24x7 Customer Service",
                                    tint = NeonGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Surface(
                            color = DarkSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { onNavigateToProfile() }
                                .testTag("profile_button")
                        ) {
                            ProfileAvatarImage(
                                user = user,
                                shape = CircleShape,
                                contentDescription = "My Account",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Shimmering 24K Gold Hairline Divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(LuxuryBrushes.bottomBarTopHairline)
            )
        }
    }
}
