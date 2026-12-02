package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GameRepository
import com.example.model.AdminConfig
import com.example.model.HomeBannerConfig
import com.example.model.defaultHomeBanners
import com.example.ui.components.AdaptivePromoBannerCard
import com.example.ui.theme.*
import com.example.util.ImageUtils

@Composable
fun AdminThreeUpiGatewayCard(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    var upi1 by remember(config.merchantUpiId) { mutableStateOf(config.merchantUpiId) }
    var upi2 by remember(config.merchantUpiId2) { mutableStateOf(config.merchantUpiId2) }
    var upi3 by remember(config.merchantUpiId3) { mutableStateOf(config.merchantUpiId3) }
    var autoRotate by remember(config.isAutoRotateUpiEnabled) { mutableStateOf(config.isAutoRotateUpiEnabled) }
    var isSaving by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val configuredList = remember(upi1, upi2, upi3) {
        listOf(upi1.trim(), upi2.trim(), upi3.trim()).filter { it.isNotBlank() }.distinct()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(NeonGreen, GoldPrimary))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "💳 PAYMENT GATEWAY — 3 UPI IDs (AUTO-CHANGE)",
                        fontWeight = FontWeight.Black,
                        color = NeonGreen,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "जितनी बार खिलाड़ी Deposit खोलेगा, अपने आप अगली UPI ID (#1 → #2 → #3) दिखेगी!",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${configuredList.size}/3 ACTIVE",
                        color = GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkSurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (autoRotate) "🔄 Auto-Rotate UPI on Every Deposit: ON" else "⏸️ Auto-Rotate OFF (Only UPI #1 Fixed)",
                        color = if (autoRotate) NeonGreen else GoldLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                    Text(
                        text = if (configuredList.size > 1 && autoRotate) {
                            "Rotation: " + configuredList.mapIndexed { idx, _ -> "UPI #${idx + 1}" }.joinToString(" ➔ ") + " ➔ Repeat"
                        } else {
                            "Add 2 or 3 UPI IDs below for automatic rotation"
                        },
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = autoRotate,
                    onCheckedChange = { autoRotate = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                )
            }

            OutlinedTextField(
                value = upi1,
                onValueChange = { upi1 = it },
                label = { Text("Merchant UPI ID #1 (Primary UPI)") },
                placeholder = { Text("8416823705@fam") },
                leadingIcon = {
                    Surface(color = GoldPrimary, shape = CircleShape, modifier = Modifier.size(24.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("1", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_upi_input_1")
            )

            OutlinedTextField(
                value = upi2,
                onValueChange = { upi2 = it },
                label = { Text("Merchant UPI ID #2 (Auto-Rotate Gateway 2)") },
                placeholder = { Text("example2@okaxis") },
                leadingIcon = {
                    Surface(color = Color(0xFF00E5FF), shape = CircleShape, modifier = Modifier.size(24.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("2", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                },
                trailingIcon = {
                    if (upi2.isNotBlank()) {
                        IconButton(onClick = { upi2 = "" }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear UPI 2", tint = NeonRed)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = upi3,
                onValueChange = { upi3 = it },
                label = { Text("Merchant UPI ID #3 (Auto-Rotate Gateway 3)") },
                placeholder = { Text("example3@paytm") },
                leadingIcon = {
                    Surface(color = Color(0xFFE040FB), shape = CircleShape, modifier = Modifier.size(24.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("3", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                },
                trailingIcon = {
                    if (upi3.isNotBlank()) {
                        IconButton(onClick = { upi3 = "" }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear UPI 3", tint = NeonRed)
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFFE040FB)),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Live Active UPI #1: ${config.merchantUpiId}",
                color = GoldLight,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )

            if (statusMsg != null) {
                Text(
                    text = statusMsg ?: "",
                    color = if (statusMsg?.startsWith("❌") == true) NeonRed else NeonGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            Button(
                enabled = !isSaving,
                onClick = {
                    isSaving = true
                    statusMsg = "⏳ Saving 3 UPI Gateways to Cloud..."
                    repository.updateThreeMerchantUpiIds(
                        upi1 = upi1,
                        upi2 = upi2,
                        upi3 = upi3,
                        autoRotate = autoRotate
                    ) { ok, msg ->
                        isSaving = false
                        statusMsg = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_save_upi_gateways_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = DarkBackground)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSaving) "SAVING 3 UPI IDs..." else "SAVE ALL 3 UPI GATEWAYS & AUTO-ROTATE",
                    color = DarkBackground,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun AdminAllBannersManagerCard(
    repository: GameRepository,
    config: AdminConfig
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var draftBanners by remember {
        mutableStateOf(
            if (config.homeBanners.size == 6) config.homeBanners else defaultHomeBanners()
        )
    }
    var hasUnsavedEdit by remember { mutableStateOf(false) }
    var selectedSlot by remember { mutableStateOf(0) } // 0..5 for Banner 1..6
    var saveStatus by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(config.homeBanners) {
        if (!hasUnsavedEdit && config.homeBanners.size == 6) {
            draftBanners = config.homeBanners
        }
    }

    val currentBanner = draftBanners.getOrElse(selectedSlot) { defaultHomeBanners()[selectedSlot] }

    fun updateCurrentSlot(transform: (HomeBannerConfig) -> HomeBannerConfig) {
        hasUnsavedEdit = true
        draftBanners = draftBanners.toMutableList().also { list ->
            list[selectedSlot] = transform(currentBanner).copy(slot = selectedSlot + 1)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val compactBase64 = ImageUtils.uriToCompactBannerBase64(context, uri)
            if (!compactBase64.isNullOrBlank()) {
                updateCurrentSlot { it.copy(customImageUrl = compactBase64) }
                saveStatus = "📸 Banner #${selectedSlot + 1} फोटो लोड हो गई — SAVE या APPLY ALL दबाएं!"
                Toast.makeText(context, "📸 फोटो लोड! नीचे SAVE दबाएं", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "फोटो लोड नहीं हो सकी, कृपया दूसरी फोटो चुनें", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val targetRouteOptions = remember {
        listOf(
            "AVIATOR" to "Aviator",
            "BIG_SMALL" to "Wingo 30s",
            "VIP_LEVEL" to "VIP Club",
            "PROMOTION_AGENCY" to "Agency/Refer",
            "ROYAL_RUMMY" to "Royal Rummy",
            "CARROM" to "Carrom",
            "POOL_CHAMPS" to "8-Ball Pool",
            "LIVE_CASINO" to "Live Casino",
            "LUDO" to "Ludo",
            "COLOR_PREDICTION" to "Color Parity",
            "WALLET_DEPOSIT" to "Deposit"
        )
    }

    val themeOptions = remember {
        listOf(
            "LUXURY_GOLD" to "Gold 👑",
            "AVIATOR_RED" to "Red ✈️",
            "NEON_CYAN" to "Cyan 💎",
            "ROYAL_PURPLE" to "Purple 🔮",
            "EMERALD_GREEN" to "Green 💚",
            "SUNSET_ORANGE" to "Orange 🔥"
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), GoldPrimary))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text("🖼️", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "ALL 6 BANNERS UPDATE CENTER (सभी 6 बैनर बदलें)",
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF00E5FF),
                            fontSize = 13.sp
                        )
                        Text(
                            text = "होम स्क्रीन के सभी 6 ऑटो-रोटेटिंग बैनर एक जगह से अपडेट करें",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Banner 1..6 Selector Pills
            Text("Select Banner Slot (1 to 6):", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (slotIdx in 0 until 6) {
                    val b = draftBanners.getOrNull(slotIdx)
                    val isSel = selectedSlot == slotIdx
                    val isOn = b?.isEnabled ?: true
                    Surface(
                        color = if (isSel) GoldPrimary else DarkSurfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isSel) Color.White else if (isOn) Color(0xFF00E5FF).copy(alpha = 0.5f) else NeonRed.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clickable { selectedSlot = slotIdx }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "B${slotIdx + 1}",
                                color = if (isSel) DarkBackground else TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (!isOn) "OFF" else if (!b?.customImageUrl.isNullOrBlank()) "IMG" else "ON",
                                color = if (isSel) DarkBackground else if (isOn) NeonGreen else NeonRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Enable/Disable toggle for selected banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkSurfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Banner #${selectedSlot + 1} Active on Home Screen:",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Switch(
                    checked = currentBanner.isEnabled,
                    onCheckedChange = { enabled -> updateCurrentSlot { it.copy(isEnabled = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = NeonGreen)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Image Upload / Link / Presets
            Text("1. Banner #${selectedSlot + 1} Photo / Background:", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📱 गैलरी से फोटो चुनें", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }

                if (currentBanner.customImageUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { updateCurrentSlot { it.copy(customImageUrl = "") } },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonRed),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("रीसेट", fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = currentBanner.customImageUrl,
                onValueChange = { url -> updateCurrentSlot { it.copy(customImageUrl = url) } },
                label = { Text("Image URL या Base64 (Banner #${selectedSlot + 1})") },
                placeholder = { Text("https://example.com/banner.jpg") },
                trailingIcon = {
                    IconButton(onClick = {
                        val clip = clipboardManager.getText()?.text
                        if (!clip.isNullOrBlank()) {
                            updateCurrentSlot { it.copy(customImageUrl = clip.trim()) }
                            Toast.makeText(context, "URL पेस्ट हो गया!", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = "Paste", tint = Color(0xFF00E5FF))
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "👑 Gold VIP" to "https://images.unsplash.com/photo-1518609878373-06d740f60d8b?w=800&q=80",
                    "✈️ Aviator Jet" to "https://images.unsplash.com/photo-1540959733332-eab4deabeeaf?w=800&q=80",
                    "💎 Cyber Neon" to "https://images.unsplash.com/photo-1511193311914-0346f16efe90?w=800&q=80",
                    "🪔 Festive" to "https://images.unsplash.com/photo-1596838132731-3301c3fd4317?w=800&q=80"
                ).forEach { (label, url) ->
                    Surface(
                        color = if (currentBanner.customImageUrl == url) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(6.dp),
                        border = if (currentBanner.customImageUrl == url) BorderStroke(1.dp, Color.White) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { updateCurrentSlot { it.copy(customImageUrl = url) } }
                    ) {
                        Text(
                            text = label,
                            color = if (currentBanner.customImageUrl == url) DarkBackground else TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = DarkBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Text("2. Banner #${selectedSlot + 1} Text, Action & Theme:", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = currentBanner.title,
                onValueChange = { v -> updateCurrentSlot { it.copy(title = v) } },
                label = { Text("Banner Title") },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = currentBanner.subtitle,
                onValueChange = { v -> updateCurrentSlot { it.copy(subtitle = v) } },
                label = { Text("Banner Subtitle") },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentBanner.badge,
                    onValueChange = { v -> updateCurrentSlot { it.copy(badge = v) } },
                    label = { Text("Top Badge Tag") },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = currentBanner.actionText,
                    onValueChange = { v -> updateCurrentSlot { it.copy(actionText = v) } },
                    label = { Text("Button") },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF00E5FF)),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Click Destination Screen:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(targetRouteOptions) { (routeKey, routeLabel) ->
                    val sel = currentBanner.targetRoute == routeKey
                    Surface(
                        color = if (sel) Color(0xFF00E5FF) else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            updateCurrentSlot { it.copy(targetRoute = routeKey) }
                        }
                    ) {
                        Text(
                            text = routeLabel,
                            color = if (sel) DarkBackground else TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Banner Color Theme:", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(themeOptions) { (themeKey, themeLabel) ->
                    val isSel = currentBanner.theme == themeKey
                    Surface(
                        color = if (isSel) GoldPrimary else DarkCardSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = if (isSel) BorderStroke(1.dp, Color.White) else null,
                        modifier = Modifier.clickable {
                            updateCurrentSlot { it.copy(theme = themeKey) }
                        }
                    ) {
                        Text(
                            text = themeLabel,
                            color = if (isSel) DarkBackground else TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live Banner Preview (Auto-Adjusting to match uploaded banner dimensions cleanly)
            val previewGrad = bannerGradientForTheme(currentBanner.theme)
            val previewBadge = bannerBadgeColorForTheme(currentBanner.theme)
            Text("👀 LIVE PREVIEW (Auto-Adjust • Banner #${selectedSlot + 1}/6):", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))

            AdaptivePromoBannerCard(
                badge = currentBanner.badge.ifBlank { "VIP OFFER" },
                badgeColor = previewBadge,
                title = currentBanner.title.ifBlank { "51CLUB" },
                subtitle = currentBanner.subtitle,
                actionText = currentBanner.actionText.ifBlank { "PLAY NOW 👑" },
                gradient = previewGrad,
                icon = Icons.Default.Star,
                customImageUrl = currentBanner.customImageUrl,
                useDefaultArtwork = (selectedSlot == 0),
                pageNumber = selectedSlot + 1,
                totalPages = 6,
                onClick = {},
                cornerRadius = 16.dp,
                minHeight = 128.dp,
                maxHeight = 230.dp,
                testTagName = "admin_banner_live_preview"
            )

            if (saveStatus != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = saveStatus ?: "",
                    color = if (saveStatus?.startsWith("❌") == true) NeonRed else NeonGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Save Single Banner vs Apply Photo/Theme to All 6 vs Save All 6
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        saveStatus = "⏳ Banner #${selectedSlot + 1} क्लाउड पर सेव हो रहा है..."
                        repository.updateAllHomeBanners(draftBanners) { ok, msg ->
                            isSaving = false
                            hasUnsavedEdit = !ok
                            saveStatus = msg
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = DarkBackground, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SAVE BANNER #${selectedSlot + 1}", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }

                Button(
                    enabled = !isSaving,
                    onClick = {
                        val updatedAll = draftBanners.mapIndexed { idx, b ->
                            b.copy(
                                slot = idx + 1,
                                customImageUrl = currentBanner.customImageUrl,
                                theme = currentBanner.theme,
                                isEnabled = true
                            )
                        }
                        draftBanners = updatedAll
                        isSaving = true
                        saveStatus = "⏳ फोटो व थीम सभी 6 बैनर पर लग रही है..."
                        repository.updateAllHomeBanners(updatedAll) { ok, msg ->
                            isSaving = false
                            hasUnsavedEdit = !ok
                            saveStatus = if (ok) "✅ सभी 6 बैनर पर फोटो व थीम अपडेट हो गई!" else msg
                            Toast.makeText(context, saveStatus, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("APPLY TO ALL 6 BANNERS", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 10.sp, textAlign = TextAlign.Center)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        isSaving = true
                        saveStatus = "⏳ सभी 6 बैनर क्लाउड पर अपडेट हो रहे हैं..."
                        repository.updateAllHomeBanners(draftBanners) { ok, msg ->
                            isSaving = false
                            hasUnsavedEdit = !ok
                            saveStatus = msg
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.4f).height(46.dp)
                ) {
                    Text("🚀 UPDATE ALL 6 BANNERS LIVE", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }

                OutlinedButton(
                    enabled = !isSaving,
                    onClick = {
                        val defaults = defaultHomeBanners()
                        draftBanners = defaults
                        isSaving = true
                        repository.updateAllHomeBanners(defaults) { ok, msg ->
                            isSaving = false
                            hasUnsavedEdit = false
                            saveStatus = if (ok) "🔄 सभी 6 डिफ़ॉल्ट बैनर रीसेट हो गए!" else msg
                            Toast.makeText(context, saveStatus, Toast.LENGTH_SHORT).show()
                        }
                    },
                    border = BorderStroke(1.dp, NeonRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.8f).height(46.dp)
                ) {
                    Text("RESET ALL", color = NeonRed, fontWeight = FontWeight.Black, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun bannerGradientForTheme(theme: String): List<Color> = when (theme) {
    "AVIATOR_RED" -> listOf(Color(0xFF4A081C), Color(0xFF850D2E))
    "NEON_CYAN" -> listOf(Color(0xFF072D38), Color(0xFF0B4B59))
    "ROYAL_PURPLE" -> listOf(Color(0xFF290C4A), Color(0xFF4B167A))
    "EMERALD_GREEN" -> listOf(Color(0xFF083324), Color(0xFF0D5239))
    "SUNSET_ORANGE" -> listOf(Color(0xFF4A1D06), Color(0xFF82360A))
    else -> listOf(Color(0xFF2B1E08), Color(0xFF52380C))
}

private fun bannerBadgeColorForTheme(theme: String): Color = when (theme) {
    "AVIATOR_RED" -> Color(0xFFFF4D6D)
    "NEON_CYAN" -> Color(0xFF22D3EE)
    "ROYAL_PURPLE" -> Color(0xFFD946EF)
    "EMERALD_GREEN" -> EmeraldAccent
    "SUNSET_ORANGE" -> Color(0xFFFFAB40)
    else -> GoldPrimary
}
