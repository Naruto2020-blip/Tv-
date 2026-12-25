package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.TvChannel
import com.example.ui.TvUiState
import com.example.ui.components.ChannelListCard
import com.example.ui.components.FeaturedChannelCard
import com.example.ui.components.LivePulseBadge
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@Composable
fun HomeScreen(
    uiState: TvUiState,
    bottomPadding: PaddingValues,
    onWatchChannel: (TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    onExploreAll: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAddDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val heroPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_costarica)
    } else {
        null
    }

    val leadChannel = uiState.featuredChannels.firstOrNull() ?: uiState.allChannels.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Brand Top Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TicoBlue,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Tico",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "TV",
                            style = MaterialTheme.typography.headlineSmall,
                            color = LiveCrimson,
                        )
                    }
                    Text(
                        text = "${uiState.allChannels.size} canales de Costa Rica",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                IconButton(
                    onClick = onOpenAddDialog,
                    modifier = Modifier.testTag("home_add_channel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_add_channel),
                        tint = TextPrimary,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !uiState.isRefreshing,
                    modifier = Modifier.testTag("home_refresh_button"),
                ) {
                    if (uiState.isRefreshing) {
                        CircularProgressIndicator(
                            color = TicoBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = TextSecondary,
                        )
                    }
                }
            }
        }

        // Hero Banner featuring San José & Arenal twilight artwork
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SlateCard)
                    .testTag("home_hero_banner"),
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_costarica,
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    placeholder = heroPreviewPainter,
                    error = heroPreviewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Atmospheric directional scrim for crisp readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MidnightCanvas.copy(alpha = 0.22f),
                                    MidnightCanvas.copy(alpha = 0.55f),
                                    MidnightCanvas.copy(alpha = 0.94f),
                                )
                            )
                        )
                )
                // Top-left live pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LivePulseBadge()
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MidnightCanvas.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Text(
                            text = stringResource(R.string.hero_kicker),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                // Bottom hero text + CTAs
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hero_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.hero_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { leadChannel?.let(onWatchChannel) },
                            colors = ButtonDefaults.buttonColors(containerColor = TicoBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("hero_watch_now_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_watch_now),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        OutlinedButton(
                            onClick = onExploreAll,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("hero_explore_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_explore),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Recently watched rail
        if (uiState.recentChannels.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_recent),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.recentChannels, key = { "recent_${it.id}" }) { channel ->
                            FeaturedChannelCard(
                                channel = channel,
                                isActive = uiState.activeChannel?.id == channel.id,
                                isFavorite = channel.id in uiState.favoriteIds,
                                onClick = { onWatchChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) },
                            )
                        }
                    }
                }
            }
        }

        // Featured live Costa Rica carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.section_featured),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    TextButton(
                        onClick = onExploreAll,
                        modifier = Modifier.testTag("home_see_all_button"),
                    ) {
                        Text(
                            text = "Ver todos",
                            style = MaterialTheme.typography.labelLarge,
                            color = TicoBlue,
                        )
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(uiState.featuredChannels, key = { "feat_${it.id}" }) { channel ->
                        FeaturedChannelCard(
                            channel = channel,
                            isActive = uiState.activeChannel?.id == channel.id,
                            isFavorite = channel.id in uiState.favoriteIds,
                            onClick = { onWatchChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel) },
                        )
                    }
                }
            }
        }

        // Quick-access channel lineup header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "En antena ahora",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Text(
                        text = uiState.lastCatalogUpdatedLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Top 12 Costa Rica channels directly accessible on Home
        items(uiState.allChannels.take(12), key = { "home_row_${it.id}" }) { channel ->
            ChannelListCard(
                channel = channel,
                isActive = uiState.activeChannel?.id == channel.id,
                isFavorite = channel.id in uiState.favoriteIds,
                onClick = { onWatchChannel(channel) },
                onToggleFavorite = { onToggleFavorite(channel) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Button to open full directory
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                OutlinedButton(
                    onClick = onExploreAll,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TicoBlue.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_open_full_guide_button"),
                ) {
                    Text(
                        text = "Ver los ${uiState.allChannels.size} canales disponibles",
                        color = TicoBlue,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
