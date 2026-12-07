package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GameRepository
import com.example.ui.theme.*
import com.example.util.ProvablyFairEngine
import com.example.util.ProvablyFairVerificationResult
import java.util.Locale

@Composable
fun ProvablyFairModal(
    repository: GameRepository,
    onDismiss: () -> Unit,
    initialProviderId: String? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val serverSeedHash by repository.pfServerSeedHash.collectAsState()
    val clientSeed by repository.pfClientSeed.collectAsState()
    val nonce by repository.pfNonce.collectAsState()
    val revealedSeed by repository.pfLastRevealedServerSeed.collectAsState()
    val recentProofs by repository.pfRecentProofs.collectAsState()
    val adminConfig by repository.adminConfig.collectAsState()

    val latestProof = recentProofs.firstOrNull()
    var editableClientSeed by remember(clientSeed) { mutableStateOf(clientSeed) }
    var verifyServerSeedInput by remember { mutableStateOf(latestProof?.serverSeed ?: revealedSeed ?: "") }
    var verifyClientSeedInput by remember { mutableStateOf(latestProof?.clientSeed ?: clientSeed) }
    var verifyNonceInput by remember { mutableStateOf(latestProof?.nonce?.toString() ?: "1") }
    var verifyExpectedHashInput by remember { mutableStateOf(latestProof?.serverSeedHash ?: serverSeedHash) }
    var verifyProviderId by remember {
        mutableStateOf(
            initialProviderId ?: latestProof?.providerId ?: adminConfig.selectedAviatorProvider.id
        )
    }
    var verificationResult by remember { mutableStateOf<ProvablyFairVerificationResult?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = EmeraldVelvetSurface),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, ChampagneGold),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = "Provably Fair", tint = EmeraldAccent)
                        Column {
                            Text("PROVABLY FAIR SHA-256", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("Pre-Committed Hash • HmacSHA256 Verifiable Crash", color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pf_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Active Committed Hash Card
                    Surface(
                        color = EmeraldObsidianBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ACTIVE SERVER SEED HASH (PRE-COMMITTED)", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Surface(color = ChampagneGold.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                    Text("Nonce #$nonce", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        clipboard.setText(AnnotatedString(serverSeedHash))
                                        Toast.makeText(context, "Server Seed Hash copied!", Toast.LENGTH_SHORT).show()
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = serverSeedHash,
                                    color = TextPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Hash", tint = GoldPrimary, modifier = Modifier.size(16.dp))
                            }
                            if (!revealedSeed.isNullOrBlank()) {
                                Text(
                                    text = "Last Revealed Server Seed: $revealedSeed",
                                    color = NeonGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    // Editable Client Seed + Rotate Seed
                    Surface(
                        color = EmeraldCardSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CUSTOM CLIENT SEED (CHANGE ANYTIME)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            OutlinedTextField(
                                value = editableClientSeed,
                                onValueChange = { editableClientSeed = it },
                                singleLine = true,
                                label = { Text("Client Seed") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pf_client_seed_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        repository.updateProvablyFairClientSeed(editableClientSeed)
                                        verifyClientSeedInput = repository.pfClientSeed.value
                                        Toast.makeText(context, "✅ Client Seed Updated!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pf_save_client_seed_btn")
                                ) {
                                    Text("Save Seed", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val lastProofHash = serverSeedHash
                                        val prevNonce = nonce
                                        val revealed = repository.rotateProvablyFairServerSeed()
                                        verifyServerSeedInput = revealed
                                        verifyExpectedHashInput = lastProofHash
                                        verifyClientSeedInput = clientSeed
                                        verifyNonceInput = prevNonce.toString()
                                        verifyProviderId = adminConfig.selectedAviatorProvider.id
                                        Toast.makeText(context, "🔓 Previous Server Seed Revealed for Audit!", Toast.LENGTH_SHORT).show()
                                    },
                                    border = BorderStroke(1.dp, EmeraldAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("pf_rotate_seed_btn")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reveal & Rotate", color = EmeraldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // On-Device SHA-256 / HMAC Verification Tester
                    Surface(
                        color = EmeraldObsidianBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("INDEPENDENT SHA-256 CRASH VERIFIER", color = GoldLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            OutlinedTextField(
                                value = verifyServerSeedInput,
                                onValueChange = { verifyServerSeedInput = it },
                                label = { Text("Revealed Server Seed") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pf_server_seed_input")
                            )
                            OutlinedTextField(
                                value = verifyExpectedHashInput,
                                onValueChange = { verifyExpectedHashInput = it },
                                label = { Text("Committed Server Hash (SHA-256)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pf_expected_hash_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = verifyClientSeedInput,
                                    onValueChange = { verifyClientSeedInput = it },
                                    label = { Text("Client Seed") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.55f)
                                )
                                OutlinedTextField(
                                    value = verifyNonceInput,
                                    onValueChange = { verifyNonceInput = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Nonce") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.22f)
                                )
                                OutlinedTextField(
                                    value = verifyProviderId,
                                    onValueChange = { verifyProviderId = it },
                                    label = { Text("Engine") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.23f)
                                )
                            }
                            Button(
                                onClick = {
                                    if (verifyServerSeedInput.isBlank()) {
                                        Toast.makeText(context, "Tap 'Reveal & Rotate' or tap any settled round below.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        verificationResult = ProvablyFairEngine.verifyAviatorCrash(
                                            serverSeed = verifyServerSeedInput,
                                            clientSeed = verifyClientSeedInput,
                                            nonce = verifyNonceInput.toLongOrNull() ?: 1L,
                                            expectedServerHash = verifyExpectedHashInput,
                                            providerId = verifyProviderId
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("pf_verify_now_btn")
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldObsidianBg)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("VERIFY SHA-256 PROOF NOW", color = EmeraldObsidianBg, fontWeight = FontWeight.Black, fontSize = 12.sp)
                            }

                            verificationResult?.let { res ->
                                Surface(
                                    color = if (res.isServerHashValid) NeonGreen.copy(alpha = 0.14f) else NeonRed.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (res.isServerHashValid) NeonGreen else NeonRed)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (res.isServerHashValid) "✅ CRYPTOGRAPHIC MATCH VERIFIED" else "⚠️ HASH MISMATCH (CHECK INPUTS)",
                                            color = if (res.isServerHashValid) NeonGreen else NeonRed,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "✈️ Verified Crash Multiplier: ${String.format(Locale.US, "%.2f", res.aviatorCrashMultiplier)}x (${res.providerId})",
                                            color = GoldPrimary,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "HMAC-SHA256: ${res.computedHmacHex.take(28)}...",
                                            color = TextPrimary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            text = "Roll ${res.normalizedRoll} | Roulette Pocket #${res.roulettePocket}",
                                            color = GoldLight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (recentProofs.isNotEmpty()) {
                        Text("RECENT VERIFIABLE SETTLED ROUNDS (TAP TO AUDIT)", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        recentProofs.take(10).forEach { proof ->
                            Surface(
                                color = EmeraldCardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DarkBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        verifyServerSeedInput = proof.serverSeed
                                        verifyExpectedHashInput = proof.serverSeedHash
                                        verifyClientSeedInput = proof.clientSeed
                                        verifyNonceInput = proof.nonce.toString()
                                        verifyProviderId = proof.providerId
                                        verificationResult = ProvablyFairEngine.verifyAviatorCrash(
                                            serverSeed = proof.serverSeed,
                                            clientSeed = proof.clientSeed,
                                            nonce = proof.nonce,
                                            expectedServerHash = proof.serverSeedHash,
                                            providerId = proof.providerId
                                        )
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${proof.gameName} • Nonce #${proof.nonce}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(proof.summaryOutcome, color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                    Text(
                                        text = "Crash ${String.format(Locale.US, "%.2f", proof.aviatorCrashMultiplier)}x • Hash: ${proof.serverSeedHash.take(18)}...",
                                        color = GoldLight,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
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
