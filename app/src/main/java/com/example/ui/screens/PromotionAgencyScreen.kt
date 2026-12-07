package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.User
import com.example.ui.theme.*

@Composable
fun PromotionAgencyScreen(
    user: User?,
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isMiningOnly by repository.isMiningOnlyMode.collectAsState()
    val refCode = user?.referralCode?.takeIf { it.isNotBlank() } ?: "SG${user?.mobileNumber?.takeLast(5) ?: "78210"}"
    val invitationLink = repository.getReferralLinkForCode(refCode)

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
                IconButton(onClick = onBack) {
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
            // Main Agency Commission Card (matching Screenshot 4 exactly)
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
                        Text("Agency", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(10.dp))

                        Text("₹25,959.84", fontWeight = FontWeight.Black, color = Color(0xFFFF5252), fontSize = 32.sp)
                        Spacer(modifier = Modifier.height(4.dp))

                        Surface(
                            color = Color(0xFFFFECEF),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "Yesterday's total commission",
                                color = Color(0xFFFF3D71),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Upgrade the level to increase commission income",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Subordinates Grid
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

                                Text("${user?.totalReferrals ?: 12}", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Number of register", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("88", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Deposit number", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("₹98,040", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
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

                                Text("171", color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Number of register", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("700", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Deposit number", color = TextSecondary, fontSize = 10.sp)
                                Spacer(modifier = Modifier.height(6.dp))

                                Text("₹11,62,955", color = TextGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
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
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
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
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(refCode))
                                    Toast.makeText(context, "✅ Invitation Code Copied: $refCode", Toast.LENGTH_SHORT).show()
                                }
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

                        Spacer(modifier = Modifier.height(8.dp))

                        // Subordinate Data Action
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Subordinate data", color = TextPrimary, fontSize = 12.sp)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Commission Detail Action
                        Surface(
                            color = Color(0xFF131722),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Commission detail", color = TextPrimary, fontSize = 12.sp)
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
