package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.GameRepository
import com.example.model.User
import com.example.ui.components.CUSTOM_AVATAR_ID
import com.example.ui.components.ProfileAvatarCatalog
import com.example.ui.components.ProfileAvatarImage
import com.example.ui.components.ProfileAvatarPreset
import com.example.ui.theme.*
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChangeAvatarScreen(
    user: User?,
    repository: GameRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val selectedAvatarId = user?.avatarId?.ifBlank { "vip_queen" } ?: "vip_queen"
    val customAvatarBase64 = user?.customAvatarBase64.orEmpty()
    val hasCustomPhoto = customAvatarBase64.isNotBlank()
    val isCustomActive = selectedAvatarId == CUSTOM_AVATAR_ID && hasCustomPhoto

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isProcessingPhoto = true
                scope.launch {
                    val encoded = withContext(Dispatchers.IO) {
                        ImageUtils.uriToSquareAvatarBase64(context, uri)
                    }
                    isProcessingPhoto = false
                    if (encoded != null) {
                        repository.updateUserProfileAvatar(
                            avatarId = CUSTOM_AVATAR_ID,
                            customAvatarBase64 = encoded
                        ).onSuccess {
                            Toast.makeText(
                                context,
                                "✅ Apna Photo Profile Par Lag Gaya!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Photo save nahi ho paya",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        Toast.makeText(
                            context,
                            "Photo load nahi ho paya, kripya dusri photo chunein",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )

    val launchGalleryPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar ("Change avatar")
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp
        ) {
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
                        .testTag("change_avatar_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Text(
                    text = "Change avatar",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = TextPrimary,
                        fontSize = 18.sp
                    ),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("avatar_picker_grid")
        ) {
            // Hero Preview + "Apna Photo Lagayein (Gallery)" Action Card
            item(span = { GridItemSpan(3) }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ProfileAvatarImage(
                                user = user,
                                shape = RoundedCornerShape(16.dp),
                                contentDescription = "Current Profile Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(2.dp, GoldPrimary, RoundedCornerShape(16.dp))
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.name ?: "VIP Player",
                                color = TextPrimary,
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCustomActive) "Apna Custom Photo Active" else "Game Avatar: ${ProfileAvatarCatalog.findById(selectedAvatarId).title}",
                                color = GoldLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = launchGalleryPicker,
                                enabled = !isProcessingPhoto,
                                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_custom_avatar_btn")
                            ) {
                                if (isProcessingPhoto) {
                                    CircularProgressIndicator(
                                        color = DarkBackground,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Saving Photo...",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = "Choose Photo from Gallery",
                                        tint = DarkBackground,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasCustomPhoto) "Apna Photo Badlein" else "Apna Photo Lagayein",
                                        color = DarkBackground,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tile 1: Custom User Photo Slot (Always reachable directly from the grid)
            item(key = "custom_photo_tile") {
                CustomPhotoAvatarTile(
                    customAvatarBase64 = customAvatarBase64,
                    isSelected = isCustomActive,
                    isLoading = isProcessingPhoto,
                    onClick = {
                        if (hasCustomPhoto && !isCustomActive) {
                            repository.updateUserProfileAvatar(
                                avatarId = CUSTOM_AVATAR_ID,
                                customAvatarBase64 = customAvatarBase64
                            )
                            Toast.makeText(context, "✅ Apna Photo Select Ho Gaya!", Toast.LENGTH_SHORT).show()
                        } else {
                            launchGalleryPicker()
                        }
                    },
                    onPickNew = launchGalleryPicker
                )
            }

            // Tiles 2..12: Preset 3D & Game Avatars (3-Column Grid matching reference UI)
            items(
                items = ProfileAvatarCatalog.presets,
                key = { it.id }
            ) { preset ->
                val isSelected = !isCustomActive && selectedAvatarId == preset.id
                PresetAvatarTile(
                    preset = preset,
                    isSelected = isSelected,
                    onClick = {
                        repository.updateUserProfileAvatar(avatarId = preset.id)
                            .onSuccess {
                                Toast.makeText(
                                    context,
                                    "✅ Avatar Changed: ${preset.title}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    }
                )
            }
        }
    }
}

@Composable
private fun CustomPhotoAvatarTile(
    customAvatarBase64: String,
    isSelected: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    onPickNew: () -> Unit
) {
    val activeAccent = Color(0xFFFF5252)
    val customModel = remember(customAvatarBase64) {
        if (customAvatarBase64.isNotBlank()) ImageUtils.toCoilModel(customAvatarBase64) else null
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(DarkCardSurface, Color(0xFF1A2233))
                )
            )
            .border(
                width = if (isSelected) 2.5.dp else 1.2.dp,
                color = if (isSelected) activeAccent else GoldPrimary.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = !isLoading) { onClick() }
            .testTag("avatar_tile_custom")
    ) {
        if (customModel != null) {
            AsyncImage(
                model = customModel,
                contentDescription = "My Custom Profile Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { onPickNew() }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "CHANGE",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(GoldPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = "Upload Own Photo",
                        tint = GoldPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Apna Photo",
                    color = GoldLight,
                    fontWeight = FontWeight.Black,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Gallery Se",
                    color = TextSecondary,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (isSelected) {
            SelectedAvatarCheckBadge(
                badgeColor = activeAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
private fun PresetAvatarTile(
    preset: ProfileAvatarPreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val activeAccent = Color(0xFFFF5252)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(DarkCardSurface)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) activeAccent else DarkBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .testTag("avatar_tile_${preset.id}")
    ) {
        Image(
            painter = painterResource(id = preset.drawableRes),
            contentDescription = preset.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isSelected) {
            SelectedAvatarCheckBadge(
                badgeColor = activeAccent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            )
        }
    }
}

@Composable
private fun SelectedAvatarCheckBadge(
    badgeColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(badgeColor)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Selected Avatar",
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}
