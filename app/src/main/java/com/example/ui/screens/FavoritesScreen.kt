package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.TvChannel
import com.example.ui.TvUiState
import com.example.ui.components.ChannelListCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@Composable
fun FavoritesScreen(
    uiState: TvUiState,
    bottomPadding: PaddingValues,
    onWatchChannel: (TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    onExploreChannels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favorites = uiState.favoriteChannels
    val emptyPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_favorites)
    } else {
        null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.tab_favorites),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Text(
                text = if (favorites.isEmpty()) {
                    "Guarda tus canales preferidos de Costa Rica"
                } else {
                    "${favorites.size} canales guardados"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }

        if (favorites.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_favorites,
                    contentDescription = stringResource(R.string.cd_empty_favorites),
                    placeholder = emptyPreviewPainter,
                    error = emptyPreviewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(24.dp)),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.empty_favorites_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_favorites_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onExploreChannels,
                    colors = ButtonDefaults.buttonColors(containerColor = TicoBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("favorites_explore_button"),
                ) {
                    Text(stringResource(R.string.action_explore))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = bottomPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(favorites, key = { "fav_${it.id}" }) { channel ->
                    ChannelListCard(
                        channel = channel,
                        isActive = uiState.activeChannel?.id == channel.id,
                        isFavorite = true,
                        onClick = { onWatchChannel(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) },
                    )
                }
            }
        }
    }
}
