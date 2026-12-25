package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChannelCategory
import com.example.model.TvChannel
import com.example.ui.TvUiState
import com.example.ui.components.ChannelListCard
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue

@Composable
fun ChannelsScreen(
    uiState: TvUiState,
    bottomPadding: PaddingValues,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (ChannelCategory) -> Unit,
    onToggleHdOnly: (Boolean) -> Unit,
    onWatchChannel: (TvChannel) -> Unit,
    onToggleFavorite: (TvChannel) -> Unit,
    onDeleteCustom: (TvChannel) -> Unit,
    onRefresh: () -> Unit,
    onOpenAddDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val channels = uiState.filteredChannels

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.section_all_channels),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "${channels.size} señales listas para reproducir",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            IconButton(
                onClick = onOpenAddDialog,
                modifier = Modifier.testTag("channels_add_button"),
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
                modifier = Modifier.testTag("channels_refresh_button"),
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

        Spacer(Modifier.height(10.dp))

        // Search input
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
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
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.testTag("channels_clear_search"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = TextSecondary,
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SlateCard,
                unfocusedContainerColor = SlateCard,
                focusedBorderColor = TicoBlue,
                unfocusedBorderColor = OutlineSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("channels_search_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Category + HD filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "hd_filter") {
                FilterChip(
                    selected = uiState.hdOnly,
                    onClick = { onToggleHdOnly(!uiState.hdOnly) },
                    label = { Text("HD") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Hd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TicoBlue.copy(alpha = 0.28f),
                        selectedLabelColor = TextPrimary,
                        selectedLeadingIconColor = TicoBlue,
                        containerColor = SlateCard,
                        labelColor = TextSecondary,
                    ),
                    modifier = Modifier.testTag("filter_chip_hd"),
                )
            }
            items(uiState.availableCategories, key = { it.name }) { category ->
                val selected = uiState.selectedCategory == category
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category.labelEs) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TicoBlue,
                        selectedLabelColor = Color.White,
                        containerColor = SlateCard,
                        labelColor = TextSecondary,
                    ),
                    modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}"),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (channels.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SlateCard,
                    modifier = Modifier.size(64.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SearchOff,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.empty_search_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_search_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = {
                        onSearchChange("")
                        onSelectCategory(ChannelCategory.ALL)
                        onToggleHdOnly(false)
                    },
                    modifier = Modifier.testTag("channels_reset_filters_button"),
                ) {
                    Text("Limpiar filtros", color = TicoBlue)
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
                items(channels, key = { it.id }) { channel ->
                    ChannelListCard(
                        channel = channel,
                        isActive = uiState.activeChannel?.id == channel.id,
                        isFavorite = channel.id in uiState.favoriteIds,
                        onClick = { onWatchChannel(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) },
                        onDeleteCustom = if (channel.isCustom) {
                            { onDeleteCustom(channel) }
                        } else null,
                    )
                }
            }
        }
    }
}
