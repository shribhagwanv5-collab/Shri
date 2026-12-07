package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.model.User
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldLight
import com.example.util.ImageUtils

const val CUSTOM_AVATAR_ID = "custom"

data class ProfileAvatarPreset(
    val id: String,
    val title: String,
    @DrawableRes val drawableRes: Int
)

object ProfileAvatarCatalog {
    val presets: List<ProfileAvatarPreset> = listOf(
        ProfileAvatarPreset("vip_queen", "VIP Queen", R.drawable.img_avatar_vip_queen),
        ProfileAvatarPreset("cool_gamer", "Pro Gamer", R.drawable.img_avatar_cool_gamer),
        ProfileAvatarPreset("anime_ace", "Anime Ace", R.drawable.img_avatar_anime_ace),
        ProfileAvatarPreset("pilot_pro", "Sky Pilot", R.drawable.img_avatar_pilot_pro),
        ProfileAvatarPreset("royal_captain", "Royal Star", R.drawable.img_avatar_royal_captain),
        ProfileAvatarPreset("spaceman", "Spaceman", R.drawable.img_spaceman_logo),
        ProfileAvatarPreset("golden_eagle", "Golden Eagle", R.drawable.img_eagle_game_logo),
        ProfileAvatarPreset("dragon_king", "Dragon King", R.drawable.img_dragon_tiger_logo),
        ProfileAvatarPreset("teen_patti", "Poker Ace", R.drawable.img_teenpatti_royal_logo),
        ProfileAvatarPreset("chicken_hero", "Lucky Mascot", R.drawable.img_chicken_road_logo),
        ProfileAvatarPreset("club51_vip", "51CLUB VIP", R.drawable.img_club51_luxury_seal_1796646848497)
    )

    fun findById(avatarId: String?): ProfileAvatarPreset {
        val normalizedId = if (avatarId == "angpt_vip") "club51_vip" else avatarId
        return presets.firstOrNull { it.id == normalizedId } ?: presets.first()
    }
}

@Composable
fun ProfileAvatarImage(
    user: User?,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    contentDescription: String = "Profile Avatar"
) {
    val avatarId = user?.avatarId?.ifBlank { "vip_queen" } ?: "vip_queen"
    val customSource = user?.customAvatarBase64.orEmpty()
    val customModel = remember(customSource) {
        if (avatarId == CUSTOM_AVATAR_ID && customSource.isNotBlank()) {
            ImageUtils.toCoilModel(customSource)
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.radialGradient(listOf(GoldLight, GoldDark))),
        contentAlignment = Alignment.Center
    ) {
        when {
            customModel != null -> {
                AsyncImage(
                    model = customModel,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            user != null -> {
                val preset = ProfileAvatarCatalog.findById(avatarId)
                Image(
                    painter = painterResource(id = preset.drawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = contentDescription,
                    tint = DarkBackground,
                    modifier = Modifier.fillMaxSize(0.6f)
                )
            }
        }
    }
}
