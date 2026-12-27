package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.model.ChannelCategory
import com.example.model.PlaybackUiState
import com.example.model.TvChannel
import com.example.ui.TvUiState
import com.example.ui.components.LiveVideoPlayer
import com.example.ui.components.TvGuideChannelCard
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TvBroadcastRed
import com.example.ui.theme.TvCardInactive
import com.example.ui.theme.TvPillInactive
import com.example.ui.theme.TvPillTextDark

@Composable
fun HomeScreen(
    exoPlayer: ExoPlayer,
    uiState: TvUiState,
    playbackState: PlaybackUiState,
    bottomPadding: PaddingValues,
    showSearchBar: Boolean,
    onSearchChange: (String) -> Unit,
    onDismissSearch: () -> Unit,
    onSelectCategory: (ChannelCategory) -> Unit,
    onSelectFavorites: () -> Unit,
    onWatchChannel: (TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onNextChannel: () -> Unit,
    videoSize: Pair<Int, Int> = 0 to 0,
    modifier: Modifier = Modifier,
) {
    val isFullscreen = uiState.isFullscreen
    val activeChannel = uiState.activeChannel
    val displayedChannels = uiState.filteredChannels

    BackHandler(enabled = isFullscreen) {
        onExitFullscreen()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else Color.Transparent),
    ) {
        val isTwoPane = maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isFullscreen) 0.dp else bottomPadding.calculateBottomPadding()),
        ) {
            if (!isFullscreen) {
                CategoryFilterPillsRow(
                    categories = uiState.availableCategories,
                    selectedCategory = uiState.selectedCategory,
                    showFavoritesOnly = uiState.showFavoritesOnly,
                    onSelectCategory = onSelectCategory,
                    onSelectFavorites = onSelectFavorites,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 0.dp, bottom = 4.dp),
                )
            }

            if (isTwoPane) {
                // Two-pane broadcast TV layout matching the reference design:
                // Left: scrollable channel cards; Right: live 16:9 video + "Estás viendo" info.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = if (isFullscreen) 0.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 0.dp else 16.dp),
                ) {
                    if (!isFullscreen) {
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                        ) {
                            AnimatedVisibility(visible = showSearchBar) {
                                CompactSearchField(
                                    query = uiState.searchQuery,
                                    onQueryChange = onSearchChange,
                                    onClose = onDismissSearch,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }

                            if (displayedChannels.isEmpty()) {
                                EmptyChannelFilterState(
                                    isFavorites = uiState.showFavoritesOnly,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(displayedChannels, key = { "tv_row_${it.id}" }) { channel ->
                                        TvGuideChannelCard(
                                            channel = channel,
                                            isActive = activeChannel?.id == channel.id,
                                            isFavorite = channel.id in uiState.favoriteIds,
                                            onClick = { onWatchChannel(channel) },
                                            onToggleFavorite = { onToggleFavorite(channel) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Key and unified layout tree keep the PlayerView slot identity stable across
                    // fullscreen toggles so video never tears down, blacks out, or reloads.
                    key("tv_video_pane") {
                        BoxWithConstraints(
                            modifier = if (isFullscreen) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .weight(0.54f)
                                    .fillMaxHeight()
                            },
                            contentAlignment = if (isFullscreen) Alignment.Center else Alignment.TopCenter,
                        ) {
                            val titleReserve = if (activeChannel != null) 30.dp else 6.dp
                            val availableVideoHeight = ((maxHeight - titleReserve) * 0.97f)
                                .coerceAtLeast(100.dp)
                            val videoWidth = minOf(
                                maxWidth * 0.97f,
                                availableVideoHeight * (16f / 9f),
                            )

                            Column(
                                modifier = if (isFullscreen) {
                                    Modifier.fillMaxSize()
                                } else {
                                    Modifier.width(videoWidth)
                                },
                                horizontalAlignment = Alignment.Start,
                            ) {
                                LiveVideoPlayer(
                                    exoPlayer = exoPlayer,
                                    playbackState = playbackState,
                                    isFullscreen = isFullscreen,
                                    onToggleFullscreen = onToggleFullscreen,
                                    onRetry = onRetry,
                                    onNextChannel = onNextChannel,
                                    videoSize = videoSize,
                                    contentZoomScale = channelZoomScale(activeChannel),
                                    showFullscreenButton = activeChannel != null,
                                    modifier = if (isFullscreen) {
                                        Modifier.fillMaxSize()
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                    },
                                )

                                if (!isFullscreen && activeChannel != null) {
                                    NowWatchingBanner(
                                        channel = activeChannel,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Compact portrait fallback (keeps player mounted stably across fullscreen toggles)
                LiveVideoPlayer(
                    exoPlayer = exoPlayer,
                    playbackState = playbackState,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = onToggleFullscreen,
                    onRetry = onRetry,
                    onNextChannel = onNextChannel,
                    videoSize = videoSize,
                    contentZoomScale = channelZoomScale(activeChannel),
                    showFullscreenButton = activeChannel != null,
                    modifier = if (isFullscreen) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    },
                )

                if (!isFullscreen) {
                    if (activeChannel != null) {
                        NowWatchingBanner(
                            channel = activeChannel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        CompactSearchField(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchChange,
                            onClose = onDismissSearch,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }

                    if (displayedChannels.isEmpty()) {
                        EmptyChannelFilterState(
                            isFavorites = uiState.showFavoritesOnly,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(displayedChannels, key = { "portrait_row_${it.id}" }) { channel ->
                                TvGuideChannelCard(
                                    channel = channel,
                                    isActive = activeChannel?.id == channel.id,
                                    isFavorite = channel.id in uiState.favoriteIds,
                                    onClick = { onWatchChannel(channel) },
                                    onToggleFavorite = { onToggleFavorite(channel) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterPillsRow(
    categories: List<ChannelCategory>,
    selectedCategory: ChannelCategory,
    showFavoritesOnly: Boolean,
    onSelectCategory: (ChannelCategory) -> Unit,
    onSelectFavorites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "pill_all") {
            TvFilterPill(
                label = "Todos los canales",
                selected = !showFavoritesOnly && selectedCategory == ChannelCategory.ALL,
                onClick = { onSelectCategory(ChannelCategory.ALL) },
                testTag = "filter_pill_all",
            )
        }

        if (ChannelCategory.PERU in categories) {
            item(key = "pill_peru") {
                TvFilterPill(
                    label = ChannelCategory.PERU.labelEs,
                    selected = !showFavoritesOnly && selectedCategory == ChannelCategory.PERU,
                    onClick = { onSelectCategory(ChannelCategory.PERU) },
                    testTag = "filter_pill_peru",
                )
            }
        }

        item(key = "pill_favorites") {
            TvFilterPill(
                label = "Favoritos",
                selected = showFavoritesOnly,
                onClick = onSelectFavorites,
                testTag = "filter_pill_favorites",
            )
        }

        items(
            items = categories.filter { it != ChannelCategory.ALL && it != ChannelCategory.PERU },
            key = { "pill_${it.name}" },
        ) { category ->
            TvFilterPill(
                label = category.labelEs,
                selected = !showFavoritesOnly && selectedCategory == category,
                onClick = { onSelectCategory(category) },
                testTag = "filter_pill_${category.name.lowercase()}",
            )
        }
    }
}

@Composable
private fun TvFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (selected) Color.White else TvPillInactive,
            border = if (selected) BorderStroke(1.5.dp, TvBroadcastRed) else null,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) TvPillTextDark else TextPrimary.copy(alpha = 0.92f),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun NowWatchingBanner(
    channel: TvChannel,
    modifier: Modifier = Modifier,
) {
    Text(
        text = channel.name,
        style = MaterialTheme.typography.titleMedium.copy(
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun CompactSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = stringResource(R.string.search_placeholder),
                color = TextMuted,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.cd_search),
                tint = TextSecondary,
            )
        },
        trailingIcon = {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("home_search_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_clear_search),
                    tint = TextSecondary,
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = TvCardInactive,
            unfocusedContainerColor = TvCardInactive,
            focusedBorderColor = TvBroadcastRed,
            unfocusedBorderColor = OutlineSubtle,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = TvBroadcastRed,
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_search_input"),
    )
}

@Composable
private fun EmptyChannelFilterState(
    isFavorites: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (isFavorites) Icons.Rounded.FavoriteBorder else Icons.Rounded.Tv,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(38.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isFavorites) {
                stringResource(R.string.empty_favorites_title)
            } else {
                stringResource(R.string.empty_search_title)
            },
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isFavorites) {
                stringResource(R.string.empty_favorites_desc)
            } else {
                stringResource(R.string.empty_search_desc)
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

private fun channelZoomScale(channel: TvChannel?): Float {
    if (channel == null) return 1f
    val isCanal2 = channel.id.equals("Canal2.cr@SD", ignoreCase = true) ||
        (channel.number == 2 && channel.name.contains("Canal 2", ignoreCase = true))
    return if (isCanal2) CANAL_2_WINDOWBOX_ZOOM else 1f
}

// Gentle uniform zoom solely for Canal 2 to trim baked-in windowbox margins while keeping
// the top-right Canal 2 logo safely inside the visible frame on any phone aspect ratio.
private const val CANAL_2_WINDOWBOX_ZOOM = 1.12f
