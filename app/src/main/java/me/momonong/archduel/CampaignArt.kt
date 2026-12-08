package me.momonong.archduel

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@Composable
internal fun CampaignArt(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.campaign_arena), contentDescription = null,
        modifier = modifier, contentScale = ContentScale.Crop)
}
