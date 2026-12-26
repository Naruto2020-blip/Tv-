package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.model.PlaybackUiState
import com.example.model.TvChannel
import com.example.model.VideoScaleMode
import com.example.ui.components.ChannelListCard
import com.example.ui.components.ChannelLogoAvatar
import com.example.ui.components.LiveVideoPlayer
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@Composable
fun WatchScreen(
    exoPlayer: ExoPlayer,
    channel: TvChannel,
    allChannels: List<TvChannel>,
    favoriteIds: Set<String>,
    playbackState: PlaybackUiState,
    scaleMode: VideoScaleMode,
    isFullscreen: Boolean,
    videoSize: Pair<Int, Int>,
    onBack: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onPrevChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onSelectChannel: (TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler {
        if (isFullscreen) {
            onExitFullscreen()
        } else {
            onBack()
        }
    }

    val isFavorite = channel.id in favoriteIds
    val relatedChannels = allChannels
        .sortedByDescending { it.category == channel.category && it.id != channel.id }

    // Single stable layout tree: LiveVideoPlayer stays mounted across fullscreen toggles
    // so the underlying PlayerView / TextureView is never destroyed, blacked out, or reloaded.
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else MidnightCanvas)
            .then(
                if (isFullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding()
            ),
    ) {
        LiveVideoPlayer(
            exoPlayer = exoPlayer,
            playbackState = playbackState,
            scaleMode = scaleMode,
            isFullscreen = isFullscreen,
            onToggleFullscreen = onToggleFullscreen,
            onRetry = onRetry,
            onNextChannel = onNextChannel,
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            },
        )

        if (!isFullscreen) {
            // Channel detail + zap controls + related lineup
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("watch_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = TextPrimary,
                                )
                            }
                            ChannelLogoAvatar(channel = channel, size = 48.dp)
                            Spacer(Modifier.width(10.dp))
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "CH ${channel.number}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(channel) },
                                modifier = Modifier.testTag("watch_favorite_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (isFavorite) {
                                        stringResource(R.string.cd_unfavorite)
                                    } else {
                                        stringResource(R.string.cd_favorite)
                                    },
                                    tint = if (isFavorite) LiveCrimson else TextSecondary,
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        val statusColor = when (playbackState) {
                            is PlaybackUiState.Playing -> SignalEmerald
                            is PlaybackUiState.Error -> LiveCrimson
                            else -> TicoBlue
                        }
                        val statusLabel = when (playbackState) {
                            is PlaybackUiState.Playing -> "Reproduciendo en directo"
                            is PlaybackUiState.Connecting -> "Estableciendo conexión directa…"
                            is PlaybackUiState.Buffering -> "Sincronizando transmisión…"
                            is PlaybackUiState.Paused -> "En pausa"
                            is PlaybackUiState.Error -> "Señal interrumpida"
                            PlaybackUiState.Idle -> "Listo"
                        }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateCard,
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f))
            }

            item {
                Text(
                    text = stringResource(R.string.section_related),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
                )
            }

            items(relatedChannels, key = { "rel_${it.id}" }) { other ->
                ChannelListCard(
                    channel = other,
                    isActive = other.id == channel.id,
                    isFavorite = other.id in favoriteIds,
                    onClick = { onSelectChannel(other) },
                    onToggleFavorite = { onToggleFavorite(other) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
}
