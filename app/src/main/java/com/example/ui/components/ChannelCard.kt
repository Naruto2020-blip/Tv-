package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.example.R
import com.example.model.ChannelCategory
import com.example.model.TvChannel
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@Composable
fun ChannelLogoAvatar(
    channel: TvChannel,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier,
) {
    var loadFailed by remember(channel.logoUrl) { mutableStateOf(false) }

    val gradientColors = when (channel.category) {
        ChannelCategory.SPORTS -> listOf(Color(0xFF0E7490), Color(0xFF155E75))
        ChannelCategory.MUSIC -> listOf(Color(0xFFBE185D), Color(0xFF701A75))
        ChannelCategory.NEWS -> listOf(Color(0xFFB91C1C), Color(0xFF7F1D1D))
        ChannelCategory.KIDS -> listOf(Color(0xFFD97706), Color(0xFF92400E))
        ChannelCategory.CULTURE -> listOf(Color(0xFF047857), Color(0xFF065F46))
        ChannelCategory.ENTERTAINMENT -> listOf(Color(0xFF1D4ED8), Color(0xFF312E81))
        ChannelCategory.REGIONAL -> listOf(Color(0xFF0369A1), Color(0xFF1E3A8A))
        ChannelCategory.RELIGIOUS -> listOf(Color(0xFF4F46E5), Color(0xFF312E81))
        else -> listOf(Color(0xFF0052B4), Color(0xFF172554))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (channel.logoUrl.isNotBlank() && !loadFailed) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Error) {
                        loadFailed = true
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(5.dp),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = channel.initials,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "CH ${channel.number}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun FeaturedChannelCard(
    channel: TvChannel,
    isActive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) SlateCardElevated else SlateCard,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) TicoBlue else OutlineSubtle,
        ),
        modifier = modifier
            .width(168.dp)
            .testTag("featured_channel_card_${channel.number}"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ChannelLogoAvatar(channel = channel, size = 48.dp)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("featured_fav_${channel.number}"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) {
                            stringResource(R.string.cd_unfavorite)
                        } else {
                            stringResource(R.string.cd_favorite)
                        },
                        tint = if (isFavorite) LiveCrimson else TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "CH ${channel.number}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isActive) SignalEmerald else TextSecondary,
                    maxLines = 1,
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

@Composable
fun ChannelListCard(
    channel: TvChannel,
    isActive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) SlateCardElevated else SlateCard,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) TicoBlue else OutlineSubtle.copy(alpha = 0.7f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("channel_item_card_${channel.number}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogoAvatar(channel = channel, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "CH ${channel.number}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isActive) SignalEmerald else TextSecondary,
                    maxLines = 1,
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            if (isActive) {
                Surface(
                    shape = CircleShape,
                    color = TicoBlue.copy(alpha = 0.2f),
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = TicoBlue,
                        modifier = Modifier.padding(6.dp),
                    )
                }
            }

            if (onDeleteCustom != null && channel.isCustom) {
                IconButton(
                    onClick = onDeleteCustom,
                    modifier = Modifier.testTag("channel_delete_${channel.number}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete),
                        tint = TextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("channel_fav_${channel.number}"),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) {
                        stringResource(R.string.cd_unfavorite)
                    } else {
                        stringResource(R.string.cd_favorite)
                    },
                    tint = if (isFavorite) LiveCrimson else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun QualityPill(quality: String, modifier: Modifier = Modifier) {
    val isFullHd = quality.contains("1080")
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isFullHd) TicoBlue.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.09f),
        modifier = modifier,
    ) {
        Text(
            text = quality.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = if (isFullHd) Color(0xFF93C5FD) else TextSecondary,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun TvGuideChannelCard(
    channel: TvChannel,
    isActive: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) com.example.ui.theme.TvCardActive else com.example.ui.theme.TvCardInactive,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) com.example.ui.theme.TvBroadcastRed else com.example.ui.theme.TvCardBorderInactive,
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("channel_item_card_${channel.number}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelLogoAvatar(
                channel = channel,
                size = 46.dp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "CH ${channel.number}. ${channel.name}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("channel_fav_${channel.number}"),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) {
                        stringResource(R.string.cd_unfavorite)
                    } else {
                        stringResource(R.string.cd_favorite)
                    },
                    tint = if (isFavorite) com.example.ui.theme.TvBroadcastRed else TextSecondary.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
