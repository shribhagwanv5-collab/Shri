package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GameRepository
import com.example.model.User
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun FirstDepositBonusPopup(
    user: User?,
    repository: GameRepository,
    onDismiss: () -> Unit,
    onSelectDepositAmount: (Double) -> Unit,
    onOpenActivity: () -> Unit
) {
    val context = LocalContext.current
    val mobile = user?.mobileNumber.orEmpty()
    val firstDepositAmount = remember(user, repository.transactions.collectAsState().value) {
        repository.getFirstDepositProgressAmount(mobile)
    }
    var claimRevision by remember { mutableIntStateOf(0) }
    val alreadyClaimedAny = remember(mobile, claimRevision) {
        repository.isFirstDepositBonusClaimed(mobile)
    }
    var noMoreRemindersToday by remember(mobile) {
        mutableStateOf(repository.isFirstDepositPopupDismissedToday(mobile))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(
                        listOf(GoldPrimary.copy(alpha = 0.85f), Color(0xFFFF5252).copy(alpha = 0.55f))
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .testTag("first_deposit_bonus_popup_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Extra first deposit bonus",
                            color = GoldLight,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Each account can only receive rewards once",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    HorizontalDivider(color = DarkBorder)

                    // Tier List
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(repository.firstDepositBonusTiers) { tier ->
                            val targetLong = tier.targetAmount.toLong()
                            val bonusFormatted = NumberFormat.getNumberInstance(Locale.US).format(tier.bonusAmount.toLong()) + ".00"
                            val currentVal = firstDepositAmount.coerceAtMost(tier.targetAmount).toLong()
                            val progress = (firstDepositAmount / tier.targetAmount).toFloat().coerceIn(0f, 1f)
                            val tierClaimed = remember(mobile, targetLong, claimRevision) {
                                repository.isFirstDepositTierClaimed(mobile, tier.targetAmount)
                            }
                            val canClaim = firstDepositAmount >= tier.targetAmount && !alreadyClaimedAny

                            Surface(
                                color = DarkCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (canClaim) NeonGreen.copy(alpha = 0.7f) else DarkBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.Bold)) {
                                                    append("First deposit ")
                                                }
                                                withStyle(SpanStyle(color = WarningOrange, fontWeight = FontWeight.Black)) {
                                                    append("$targetLong")
                                                }
                                            },
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "+ ₹$bonusFormatted",
                                            color = WarningOrange,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Deposit $targetLong for the first time and you will receive ${tier.bonusAmount.toLong()} bonus",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // Progress Pill
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(22.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(Color(0xFF0E131D))
                                                .border(1.dp, DarkBorder, RoundedCornerShape(11.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(progress)
                                                    .align(Alignment.CenterStart)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(GoldPrimary, NeonGreen)
                                                        )
                                                    )
                                            )
                                            Text(
                                                text = "$currentVal/$targetLong",
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }

                                        // Action Button
                                        when {
                                            tierClaimed -> {
                                                Surface(
                                                    color = NeonGreen.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f)),
                                                    modifier = Modifier.height(34.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(horizontal = 14.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "Claimed",
                                                            color = NeonGreen,
                                                            fontWeight = FontWeight.Black,
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }
                                            canClaim -> {
                                                Button(
                                                    onClick = {
                                                        repository.claimFirstDepositTierBonus(tier.targetAmount)
                                                            .onSuccess { amt ->
                                                                claimRevision++
                                                                Toast.makeText(
                                                                    context,
                                                                    "🎉 Extra First Deposit Bonus ₹${amt.toInt()} credited!",
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                            }
                                                            .onFailure { err ->
                                                                Toast.makeText(context, err.message ?: "Error", Toast.LENGTH_SHORT).show()
                                                            }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .testTag("first_dep_claim_btn_$targetLong")
                                                ) {
                                                    Text(
                                                        text = "Claim",
                                                        color = DarkBackground,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                            else -> {
                                                OutlinedButton(
                                                    onClick = { onSelectDepositAmount(tier.targetAmount) },
                                                    border = BorderStroke(1.dp, WarningOrange),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .testTag("first_dep_btn_$targetLong")
                                                ) {
                                                    Text(
                                                        text = "Deposit",
                                                        color = WarningOrange,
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

                    HorizontalDivider(color = DarkBorder)

                    // Footer Bar: No more reminders today + Activity CTA
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    noMoreRemindersToday = !noMoreRemindersToday
                                    repository.setFirstDepositPopupDismissedToday(mobile, noMoreRemindersToday)
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                .testTag("first_dep_no_reminder_toggle")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (noMoreRemindersToday) Color(0xFFFF4D4F) else Color.Transparent,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (noMoreRemindersToday) Color(0xFFFF4D4F) else TextSecondary.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.size(22.dp)
                            ) {
                                if (noMoreRemindersToday) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "No more reminders today",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Button(
                            onClick = onOpenActivity,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5252)),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("first_dep_activity_btn")
                        ) {
                            Text(
                                text = "Activity",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Centered Circular Dismiss 'X' Button below the card
            Surface(
                color = DarkSurface.copy(alpha = 0.9f),
                shape = CircleShape,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onDismiss() }
                    .testTag("first_dep_popup_close_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Bonus Popup",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
