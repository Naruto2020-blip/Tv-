package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.example.R
import com.example.model.PlaybackUiState
import com.example.model.RadioStation
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue
import com.example.ui.theme.TvBroadcastRed
import com.example.ui.theme.TvCardActive
import com.example.ui.theme.TvCardBorderInactive
import com.example.ui.theme.TvCardInactive

@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    activeStation: RadioStation?,
    playbackState: PlaybackUiState,
    bottomPadding: PaddingValues,
    onSelectStation: (RadioStation) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding.calculateBottomPadding()),
    ) {
        val isTwoPane = maxWidth >= 560.dp

        if (isTwoPane) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(stations, key = { "radio_row_${it.id}" }) { station ->
                        RadioStationCard(
                            station = station,
                            isActive = activeStation?.id == station.id,
                            onClick = { onSelectStation(station) },
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val titleReserve = if (activeStation != null) 30.dp else 6.dp
                    val availableHeight = ((maxHeight - titleReserve) * 0.97f).coerceAtLeast(100.dp)
                    val stageWidth = minOf(maxWidth * 0.97f, availableHeight * (16f / 9f))

                    Column(
                        modifier = Modifier.width(stageWidth),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        RadioStagePlayer(
                            station = activeStation,
                            playbackState = playbackState,
                            onRetry = onRetry,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        )

                        if (activeStation != null) {
                            Text(
                                text = activeStation.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .testTag("radio_now_playing_name"),
                            )
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                RadioStagePlayer(
                    station = activeStation,
                    playbackState = playbackState,
                    onRetry = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )

                if (activeStation != null) {
                    Text(
                        text = activeStation.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("radio_now_playing_name"),
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(stations, key = { "radio_portrait_${it.id}" }) { station ->
                        RadioStationCard(
                            station = station,
                            isActive = activeStation?.id == station.id,
                            onClick = { onSelectStation(station) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: RadioStation,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) TvCardActive else TvCardInactive,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) TvBroadcastRed else TvCardBorderInactive,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("radio_item_${station.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioLogoAvatar(
                station = station,
                size = 46.dp,
                cornerRadius = 8.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Emisora en vivo",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = TextSecondary.copy(alpha = 0.78f),
                    maxLines = 1,
                )
            }
            if (isActive) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = TvBroadcastRed,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun RadioStagePlayer(
    station: RadioStation?,
    playbackState: PlaybackUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stagePreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_radio_stage)
    } else {
        null
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .testTag("radio_stage_player"),
    ) {
        AsyncImage(
            model = R.drawable.img_radio_stage,
            contentDescription = null,
            placeholder = stagePreviewPainter,
            error = stagePreviewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle dark gradient so the station logo stands out crisply against stage lighting
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Black.copy(alpha = 0.10f),
                            Color.Black.copy(alpha = 0.32f),
                        )
                    )
                )
        )

        if (playbackState is PlaybackUiState.Error) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = LiveCrimson.copy(alpha = 0.25f),
                    modifier = Modifier.size(46.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = LiveCrimson,
                        modifier = Modifier
                            .padding(10.dp)
                            .fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = playbackState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = TicoBlue),
                    modifier = Modifier.testTag("radio_retry_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        } else if (station != null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.94f),
                        shadowElevation = 14.dp,
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)),
                    ) {
                        RadioLogoAvatar(
                            station = station,
                            size = 104.dp,
                            cornerRadius = 18.dp,
                            transparentBackground = true,
                        )
                    }
                    if (playbackState is PlaybackUiState.Connecting || playbackState is PlaybackUiState.Buffering) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                if (playbackState is PlaybackUiState.Playing) {
                    Spacer(Modifier.height(10.dp))
                    LiveEqualizerBars()
                }
            }
        }
    }
}

@Composable
private fun RadioLogoAvatar(
    station: RadioStation,
    size: Dp,
    cornerRadius: Dp,
    transparentBackground: Boolean = false,
) {
    var loadFailed by remember(station.logoUrl) { mutableStateOf(false) }
    val accent = Color(station.accentHex)
    val onAccent = if (accent.luminance() > 0.5f) Color(0xFF111827) else Color.White

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                if (station.logoUrl.isNotBlank() && !loadFailed) {
                    if (transparentBackground) Color.Transparent else Color.White
                } else {
                    accent
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (station.logoUrl.isNotBlank() && !loadFailed) {
            AsyncImage(
                model = station.logoUrl,
                contentDescription = station.name,
                contentScale = ContentScale.Fit,
                onState = { state ->
                    if (state is AsyncImagePainter.State.Error) {
                        loadFailed = true
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (size > 72.dp) 8.dp else 4.dp),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(4.dp),
            ) {
                Text(
                    text = station.frequency,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (size > 72.dp) 24.sp else 12.sp,
                        fontWeight = FontWeight.Black,
                    ),
                    color = onAccent,
                    maxLines = 1,
                )
                if (station.frequency != "FM") {
                    Text(
                        text = "FM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (size > 72.dp) 12.sp else 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = onAccent.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveEqualizerBars() {
    val transition = rememberInfiniteTransition(label = "eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3",
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(390, easing = LinearEasing), RepeatMode.Reverse),
        label = "b4",
    )
    val bar5 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
        label = "b5",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(16.dp),
    ) {
        listOf(bar1, bar2, bar3, bar4, bar5).forEachIndexed { idx, level ->
            val color = if (idx % 2 == 0) Color(0xFF38BDF8) else Color(0xFFE879F9)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((16f * level).dp.coerceAtLeast(4.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}
