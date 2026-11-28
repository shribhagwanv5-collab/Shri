package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.ui.theme.*

private data class CasinoTableControlMeta(
    val id: String,
    val name: String,
    val emoji: String,
    val provider: String
)

private val CASINO_TABLE_METAS = listOf(
    CasinoTableControlMeta("tbl_roulette_1", "Lightning Roulette Live", "⚡", "Evolution Gaming"),
    CasinoTableControlMeta("tbl_baccarat_1", "Speed Baccarat Gold", "🃏", "Ezugi Live"),
    CasinoTableControlMeta("tbl_andar_bahar_1", "Live Andar Bahar", "🇮🇳", "Super Spade Live"),
    CasinoTableControlMeta("tbl_blackjack_1", "Infinite Blackjack 21", "♠️", "Pragmatic Live"),
    CasinoTableControlMeta("tbl_sicbo_1", "Mega Sic Bo Live", "🎲", "Evolution Live"),
    CasinoTableControlMeta("tbl_roulette_hindi", "Namaste Roulette Live", "👑", "Jaipur Palace")
)

@Composable
fun CasinoControlTab(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. MASTER LIVE CASINO SUITE CONTROL
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF140D1B)),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(GoldPrimary, Color(0xFFE91E63)))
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
                                text = "🎰 LIVE CASINO MASTER CONTROL",
                                color = GoldLight,
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "सभी Live Casino गेम्स का YES/NO और ON/OFF कंट्रोल",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = config.isLiveCasinoEnabled,
                            onCheckedChange = { enabled ->
                                repository.toggleNewGame("liveCasino", enabled)
                                Toast.makeText(
                                    context,
                                    "Live Casino Suite: ${if (enabled) "ON ✅" else "OFF 🔒"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = NeonRed.copy(alpha = 0.7f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "मास्टर रिजल्ट कंट्रोल (Live Casino Result Mode):",
                        color = GoldPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isYes = config.liveCasinoOutcomeMode == "PLAYER_WIN"
                        val isNo = config.liveCasinoOutcomeMode == "HOUSE_WIN"
                        val isFair = config.liveCasinoOutcomeMode == "FAIR"

                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("PLAYER_WIN")
                                Toast.makeText(context, "✅ Live Casino: YES (खिलाड़ी 100% जीतेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isYes) NeonGreen else DarkSurfaceVariant),
                            border = if (isYes) BorderStroke(2.dp, Color.White) else null,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("casino_master_yes_btn")
                        ) {
                            Text("YES जीतेगा ✅", color = if (isYes) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("HOUSE_WIN")
                                Toast.makeText(context, "❌ Live Casino: NO (खिलाड़ी 100% हारेगा)", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isNo) NeonRed else DarkSurfaceVariant),
                            border = if (isNo) BorderStroke(2.dp, Color.White) else null,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(44.dp).testTag("casino_master_no_btn")
                        ) {
                            Text("NO हारेगा ❌", color = if (isNo) Color.White else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                repository.setLiveCasinoOutcomeMode("FAIR")
                                Toast.makeText(context, "⚖️ Live Casino: FAIR RNG", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isFair) Color(0xFF2979FF) else DarkSurfaceVariant),
                            border = if (isFair) BorderStroke(2.dp, Color.White) else null,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.9f).height(44.dp)
                        ) {
                            Text("FAIR ⚖️", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                repository.setAllCasinoTablesEnabled(true)
                                Toast.makeText(context, "✅ All 6 Casino Tables ON", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, NeonGreen),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ALL 6 TABLES ON ✅", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                repository.setAllCasinoTablesEnabled(false)
                                Toast.makeText(context, "🔒 All 6 Casino Tables OFF", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, NeonRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ALL 6 TABLES OFF 🔒", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 2. INDIVIDUAL 6 LIVE CASINO TABLES CONTROL
        item {
            Text(
                text = "🎭 ALL 6 LIVE CASINO TABLES (हर टेबल का अलग कंट्रोल):",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )
        }

        items(CASINO_TABLE_METAS, key = { it.id }) { table ->
            val isEnabled = config.isLiveCasinoEnabled && (table.id !in config.disabledCasinoTables)
            val currentOverride = config.casinoTableOutcomes[table.id] ?: "FOLLOW_MASTER"

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isEnabled) DarkSurface else Color(0xFF1D1014)
                ),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (isEnabled) GoldPrimary.copy(alpha = 0.45f) else NeonRed.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GoldPrimary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(table.emoji, fontSize = 18.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(table.name, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                Text(
                                    text = "${table.provider} • ${if (isEnabled) "LIVE 🟢" else "OFF BY ADMIN 🔒"}",
                                    color = if (isEnabled) NeonGreen else NeonRed,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Switch(
                            checked = table.id !in config.disabledCasinoTables,
                            onCheckedChange = { enabled ->
                                repository.toggleCasinoTableEnabled(table.id, enabled)
                                Toast.makeText(
                                    context,
                                    "${table.name}: ${if (enabled) "ON ✅" else "OFF 🔒"}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = NeonRed.copy(alpha = 0.7f)
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Per-Table Outcome Override Selector: MASTER / YES / NO / FAIR
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val options = listOf(
                            "FOLLOW_MASTER" to "MASTER",
                            "PLAYER_WIN" to "YES ✅",
                            "HOUSE_WIN" to "NO ❌",
                            "FAIR" to "FAIR ⚖️"
                        )
                        options.forEach { (modeKey, label) ->
                            val selected = currentOverride == modeKey
                            val chipColor = when (modeKey) {
                                "PLAYER_WIN" -> NeonGreen
                                "HOUSE_WIN" -> NeonRed
                                "FAIR" -> Color(0xFF2979FF)
                                else -> GoldPrimary
                            }
                            Surface(
                                color = if (selected) chipColor else DarkCardSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) Color.White else DarkBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        repository.setCasinoTableOutcome(table.id, modeKey)
                                        Toast.makeText(context, "${table.name}: $label", Toast.LENGTH_SHORT).show()
                                    }
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected && (modeKey == "FOLLOW_MASTER" || modeKey == "PLAYER_WIN")) DarkBackground
                                    else if (selected) Color.White
                                    else TextSecondary,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. OTHER CASINO / TABLE / SLOT GAMES QUICK CONTROL
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "🃏 CASINO TABLE & SLOT GAMES (त्वरित कंट्रोल):",
                color = GoldLight,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCasinoClassicRow(
                    title = "🃏 Teen Patti Royal",
                    isEnabled = config.isTeenPattiEnabled,
                    playerWins = config.teenPattiPlayerWins,
                    onToggleEnabled = { repository.toggleNewGame("teenPatti", it) },
                    onSetWin = { repository.setTeenPattiPlayerWins(it) }
                )
                QuickCasinoClassicRow(
                    title = "🐉 Dragon vs Tiger",
                    isEnabled = config.isDragonTigerEnabled,
                    playerWins = config.dragonTigerPlayerWins,
                    onToggleEnabled = { repository.toggleNewGame("dragonTiger", it) },
                    onSetWin = { repository.setDragonTigerPlayerWins(it) }
                )
                QuickCasinoClassicRow(
                    title = "🎡 51CLUB Royal Spin",
                    isEnabled = config.isSpinEnabled,
                    playerWins = config.spinPlayerWins,
                    onToggleEnabled = { repository.toggleNewGame("spin", it) },
                    onSetWin = { repository.setSpinPlayerWins(it) }
                )
                RolexSpinAdminCard(
                    isEnabled = config.isRollxSpinEnabled,
                    playerWins = config.rollxSpinPlayerWins,
                    selectedSector = config.rollxSpinWinningSector,
                    onToggleEnabled = { repository.toggleNewGame("rollxSpin", it) },
                    onSetWin = { wins ->
                        repository.setRollxSpinPlayerWins(wins)
                        Toast.makeText(
                            context,
                            if (wins) "✅ Rolex Spin: YES (जीतेगा)" else "❌ Rolex Spin: NO (0X हारेगा)",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onSelectSector = { sectorId, label ->
                        repository.setRollxWinningSector(sectorId)
                        Toast.makeText(context, "👑 Rolex Wheel Set: $label", Toast.LENGTH_SHORT).show()
                    }
                )
                QuickCasinoClassicRow(
                    title = "🔥 Multi Hot 5 Slots",
                    isEnabled = config.isMultiHot5Enabled,
                    playerWins = config.multiHot5PlayerWins,
                    onToggleEnabled = { repository.toggleNewGame("multiHot5", it) },
                    onSetWin = { repository.setMultiHot5PlayerWins(it) }
                )
                QuickCasinoClassicRow(
                    title = "🍒 Lucky Fruits 777",
                    isEnabled = config.isFruitsEnabled,
                    playerWins = config.fruitsPlayerWins,
                    onToggleEnabled = { repository.toggleNewGame("fruits", it) },
                    onSetWin = { repository.setFruitsPlayerWins(it) }
                )
            }
        }
    }
}

@Composable
private fun QuickCasinoClassicRow(
    title: String,
    isEnabled: Boolean,
    playerWins: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSetWin: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isEnabled) DarkBorder else NeonRed.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = NeonGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = NeonRed.copy(alpha = 0.7f)
                    )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSetWin(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (playerWins) NeonGreen else DarkSurfaceVariant),
                    border = if (playerWins) BorderStroke(1.5.dp, Color.White) else null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text("YES (जीतेगा ✅)", color = if (playerWins) DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
                Button(
                    onClick = { onSetWin(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (!playerWins) NeonRed else DarkSurfaceVariant),
                    border = if (!playerWins) BorderStroke(1.5.dp, Color.White) else null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text("NO (हारेगा ❌)", color = if (!playerWins) Color.White else TextPrimary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun RolexSpinAdminCard(
    isEnabled: Boolean,
    playerWins: Boolean,
    selectedSector: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onSetWin: (Boolean) -> Unit,
    onSelectSector: (Int, String) -> Unit,
    outcomeMode: String = if (playerWins) "PLAYER_WIN" else "HOUSE_WIN",
    onSelectMode: ((String) -> Unit)? = null
) {
    val sectorChips = listOf(
        1 to "1.5X",
        2 to "1.8X",
        3 to "2.0X",
        4 to "2.5X",
        5 to "0.5X",
        6 to "8X",
        7 to "0X"
    )
    val effectiveMode = outcomeMode.ifBlank { if (playerWins) "PLAYER_WIN" else "HOUSE_WIN" }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141824)),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (isEnabled) GoldPrimary else NeonRed.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("👑 ROLEX LUXURY SPIN", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(
                        text = "1.5 • 1.8 • 2.0 • 2.5 • 0.5 • 8 • 0 कंट्रोल",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = NeonGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = NeonRed.copy(alpha = 0.7f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { onSelectMode?.invoke("PLAYER_WIN") ?: onSetWin(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (effectiveMode == "PLAYER_WIN") NeonGreen else DarkSurfaceVariant),
                    border = if (effectiveMode == "PLAYER_WIN") BorderStroke(1.5.dp, Color.White) else null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(40.dp).testTag("rolex_yes_btn"),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text("YES (जीतेगा ✅)", color = if (effectiveMode == "PLAYER_WIN") DarkBackground else TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
                Button(
                    onClick = { onSelectMode?.invoke("HOUSE_WIN") ?: onSetWin(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = if (effectiveMode == "HOUSE_WIN") NeonRed else DarkSurfaceVariant),
                    border = if (effectiveMode == "HOUSE_WIN") BorderStroke(1.5.dp, Color.White) else null,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(40.dp).testTag("rolex_no_btn"),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text("NO (हारेगा ❌)", color = if (effectiveMode == "HOUSE_WIN") Color.White else TextPrimary, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
                if (onSelectMode != null) {
                    Button(
                        onClick = { onSelectMode("FAIR") },
                        colors = ButtonDefaults.buttonColors(containerColor = if (effectiveMode == "FAIR") RoyalBlue else DarkSurfaceVariant),
                        border = if (effectiveMode == "FAIR") BorderStroke(1.5.dp, Color.White) else null,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(40.dp).testTag("rolex_fair_btn"),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        Text("FAIR ⚖️", color = Color.White, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "टारगेट मल्टीप्लायर चुनें (Exact Landing X):",
                color = GoldPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sectorChips.forEach { (sectorId, label) ->
                    val effectiveSelected = if (!playerWins) sectorId == 7 else selectedSector == sectorId
                    val chipColor = when (sectorId) {
                        7 -> NeonRed
                        6 -> GoldPrimary
                        5 -> Color(0xFFFF6D00)
                        else -> NeonGreen
                    }
                    Surface(
                        color = if (effectiveSelected) chipColor else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (effectiveSelected) Color.White else DarkBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectSector(sectorId, label) }
                            .testTag("rolex_mult_$label")
                    ) {
                        Text(
                            text = label,
                            color = if (effectiveSelected && sectorId != 7) DarkBackground
                            else if (effectiveSelected) Color.White
                            else TextPrimary,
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

