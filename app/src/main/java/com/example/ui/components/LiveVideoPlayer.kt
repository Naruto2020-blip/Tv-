package com.example.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.model.PlaybackUiState
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@OptIn(UnstableApi::class)
@Composable
fun LiveVideoPlayer(
    exoPlayer: ExoPlayer,
    playbackState: PlaybackUiState,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    onNextChannel: () -> Unit,
    videoSize: Pair<Int, Int> = 0 to 0,
    showFullscreenButton: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val standbyPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_player_standby)
    } else {
        null
    }

    val showStandby = playbackState is PlaybackUiState.Connecting ||
        playbackState is PlaybackUiState.Idle ||
        playbackState is PlaybackUiState.Error

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black)
            .testTag("live_video_player"),
    ) {
        val playerVideoSize = if (!LocalInspectionMode.current) exoPlayer.videoSize else null
        val effectiveVideoWidth = when {
            playerVideoSize != null && playerVideoSize.width > 0 && playerVideoSize.height > 0 ->
                playerVideoSize.width * playerVideoSize.pixelWidthHeightRatio.takeIf { it > 0f }.let { it ?: 1f }
            videoSize.first > 0 && videoSize.second > 0 -> videoSize.first.toFloat()
            else -> 0f
        }
        val effectiveVideoHeight = when {
            playerVideoSize != null && playerVideoSize.width > 0 && playerVideoSize.height > 0 ->
                playerVideoSize.height.toFloat()
            videoSize.first > 0 && videoSize.second > 0 -> videoSize.second.toFloat()
            else -> 0f
        }
        val resizeMode = computeAutoResizeMode(
            containerWidth = constraints.maxWidth.toFloat(),
            containerHeight = constraints.maxHeight.toFloat(),
            videoWidth = effectiveVideoWidth,
            videoHeight = effectiveVideoHeight,
        )
        // Native Media3 ExoPlayer surface backed by TextureView so it resizes smoothly without teardown
        if (!LocalInspectionMode.current) {
            AndroidView(
                factory = { ctx ->
                    val view = LayoutInflater.from(ctx)
                        .inflate(R.layout.view_tico_player, null, false) as PlayerView
                    view.apply {
                        useController = false
                        keepScreenOn = true
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        player = exoPlayer
                        this.resizeMode = resizeMode
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                    if (view.resizeMode != resizeMode) {
                        view.resizeMode = resizeMode
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (showStandby) 0f else 1f),
            )
        }

        // Studio ambient backdrop shown while connecting or on error
        if (showStandby) {
            AsyncImage(
                model = R.drawable.img_player_standby,
                contentDescription = stringResource(R.string.cd_player_standby),
                placeholder = standbyPreviewPainter,
                error = standbyPreviewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightCanvas.copy(alpha = 0.52f))
            )
        }

        // Connecting / Buffering indicator (spinner only, no text message)
        if (playbackState is PlaybackUiState.Connecting || playbackState is PlaybackUiState.Buffering) {
            CircularProgressIndicator(
                color = TicoBlue,
                trackColor = Color.White.copy(alpha = 0.16f),
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp),
            )
        }

        // Error state with instant Retry + Next Channel
        if (playbackState is PlaybackUiState.Error) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = LiveCrimson.copy(alpha = 0.2f),
                    modifier = Modifier.size(52.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = LiveCrimson,
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_error_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = playbackState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = TicoBlue),
                        modifier = Modifier.testTag("player_retry_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry))
                    }
                    OutlinedButton(
                        onClick = onNextChannel,
                        modifier = Modifier.testTag("player_error_next_button"),
                    ) {
                        Text(stringResource(R.string.action_next_channel), color = TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Only control kept over the video: always-visible Fullscreen / Exit Fullscreen button
        if (showFullscreenButton) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .then(if (isFullscreen) Modifier.safeDrawingPadding() else Modifier)
                    .padding(10.dp),
            ) {
                Surface(
                    onClick = onToggleFullscreen,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_fullscreen_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFullscreen) {
                                Icons.Rounded.FullscreenExit
                            } else {
                                Icons.Rounded.Fullscreen
                            },
                            contentDescription = if (isFullscreen) {
                                stringResource(R.string.cd_exit_fullscreen)
                            } else {
                                stringResource(R.string.cd_fullscreen)
                            },
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun computeAutoResizeMode(
    containerWidth: Float,
    containerHeight: Float,
    videoWidth: Float,
    videoHeight: Float,
): Int {
    if (containerWidth <= 0f || containerHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) {
        return AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
    val containerRatio = containerWidth / containerHeight
    val videoRatio = videoWidth / videoHeight
    val ratioMismatch = maxOf(containerRatio / videoRatio, videoRatio / containerRatio)
    // Fill screens cleanly when proportions are close (e.g. 16:9 video on 18:9–21:9 phones),
    // while keeping FIT for larger differences (e.g. 4:3 broadcasts) so nothing gets cropped.
    return if (ratioMismatch <= 1.28f) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
}
