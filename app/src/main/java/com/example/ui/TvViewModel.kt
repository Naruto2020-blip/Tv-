package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChannelRepository
import com.example.data.CostaRicaRadioStations
import com.example.model.AppTab
import com.example.model.ChannelCategory
import com.example.model.PlaybackUiState
import com.example.model.RadioStation
import com.example.model.TvChannel
import com.example.model.VideoScaleMode
import com.example.player.TicoPlayerController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TvUiState(
    val publicChannels: List<TvChannel> = emptyList(),
    val customChannels: List<TvChannel> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
    val selectedCategory: ChannelCategory = ChannelCategory.ALL,
    val showFavoritesOnly: Boolean = false,
    val searchQuery: String = "",
    val activeTab: AppTab = AppTab.HOME,
    val activeChannel: TvChannel? = null,
    val isWatchScreenOpen: Boolean = false,
    val isFullscreen: Boolean = false,
    val isRefreshing: Boolean = false,
    val isAddingCustom: Boolean = false,
    val showAddChannelDialog: Boolean = false,
    val lastCatalogUpdatedLabel: String = "Lista base verificada",
    val scaleMode: VideoScaleMode = VideoScaleMode.FIT,
    val autoRetry: Boolean = true,
    val hdOnly: Boolean = false,
    val radioStations: List<RadioStation> = CostaRicaRadioStations.defaultStations,
    val activeRadioStation: RadioStation? = CostaRicaRadioStations.defaultStations.firstOrNull(),
) {
    val allChannels: List<TvChannel>
        get() = customChannels + publicChannels.sortedBy { it.number }

    val featuredChannels: List<TvChannel>
        get() = allChannels.filter { it.isFeatured }.ifEmpty { allChannels.take(6) }

    val recentChannels: List<TvChannel>
        get() {
            val map = allChannels.associateBy { it.id }
            return recentIds.mapNotNull { map[it] }
        }

    val favoriteChannels: List<TvChannel>
        get() = allChannels.filter { it.id in favoriteIds }

    val filteredChannels: List<TvChannel>
        get() {
            val query = searchQuery.trim().lowercase()
            return allChannels.filter { ch ->
                val matchesCategory = when {
                    showFavoritesOnly -> ch.id in favoriteIds
                    selectedCategory == ChannelCategory.ALL -> true
                    selectedCategory == ChannelCategory.CUSTOM -> ch.isCustom
                    else -> ch.category == selectedCategory
                }
                val matchesHd = !hdOnly || ch.isHd
                val matchesQuery = query.isEmpty() ||
                    ch.name.lowercase().contains(query) ||
                    ch.category.labelEs.lowercase().contains(query) ||
                    ch.number.toString() == query
                matchesCategory && matchesHd && matchesQuery
            }
        }

    val availableCategories: List<ChannelCategory>
        get() {
            val present = allChannels.map { it.category }.toSet()
            return ChannelCategory.entries.filter {
                it == ChannelCategory.ALL || it in present
            }
        }
}

class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChannelRepository(application.applicationContext)
    val playerController = TicoPlayerController(application.applicationContext)

    private val _uiState = MutableStateFlow(
        TvUiState(publicChannels = repository.getSeedChannels())
    )
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackUiState> = playerController.playbackState
    val isMuted: StateFlow<Boolean> = playerController.isMuted
    val videoSize: StateFlow<Pair<Int, Int>> = playerController.videoSize

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var lastPlayedIsRadio = false

    init {
        viewModelScope.launch {
            repository.userPrefs.collect { prefs ->
                playerController.setAutoRetry(prefs.autoRetry)
                _uiState.update { state ->
                    state.copy(
                        favoriteIds = prefs.favoriteIds,
                        recentIds = prefs.recentIds,
                        customChannels = prefs.customChannels,
                        scaleMode = prefs.scaleMode,
                        autoRetry = prefs.autoRetry,
                        hdOnly = prefs.hdOnly,
                    )
                }
            }
        }
        // Preselect the first channel (CH 1 Canal 1); playback starts in onAppResume once Activity is active
        _uiState.value.publicChannels.firstOrNull()?.let { firstChannel ->
            _uiState.update { it.copy(activeChannel = firstChannel) }
        }
        // Silently sync fresh public Costa Rica playlist while showing instant verified seeds
        refreshCatalog(silent = true)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                isWatchScreenOpen = false,
                isFullscreen = false,
            )
        }
        when (tab) {
            AppTab.RADIO -> if (!lastPlayedIsRadio) {
                val station = _uiState.value.activeRadioStation ?: _uiState.value.radioStations.firstOrNull()
                if (station != null) {
                    _uiState.update { it.copy(activeRadioStation = station) }
                    lastPlayedIsRadio = true
                    playerController.playChannel(station.toTvChannel())
                }
            }
            AppTab.HOME -> if (lastPlayedIsRadio) {
                val tvChannel = _uiState.value.activeChannel
                if (tvChannel != null) {
                    lastPlayedIsRadio = false
                    playerController.playChannel(tvChannel)
                }
            }
            else -> Unit
        }
    }

    fun openRadioStation(station: RadioStation) {
        val current = _uiState.value.activeRadioStation
        _uiState.update {
            it.copy(
                activeRadioStation = station,
                activeTab = AppTab.RADIO,
                isWatchScreenOpen = false,
                isFullscreen = false,
            )
        }
        if (!lastPlayedIsRadio ||
            current?.id != station.id ||
            playbackState.value is PlaybackUiState.Error ||
            playbackState.value is PlaybackUiState.Idle ||
            playbackState.value is PlaybackUiState.Paused
        ) {
            lastPlayedIsRadio = true
            playerController.playChannel(station.toTvChannel())
        }
    }

    fun selectCategory(category: ChannelCategory) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                showFavoritesOnly = false,
            )
        }
    }

    fun selectFavoritesFilter() {
        _uiState.update {
            it.copy(
                showFavoritesOnly = true,
                selectedCategory = ChannelCategory.ALL,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun openChannel(channel: TvChannel) {
        val current = _uiState.value.activeChannel
        _uiState.update {
            it.copy(
                activeChannel = channel,
                activeTab = AppTab.HOME,
                isWatchScreenOpen = false,
                isFullscreen = false,
            )
        }
        if (lastPlayedIsRadio ||
            current?.id != channel.id ||
            playbackState.value is PlaybackUiState.Error ||
            playbackState.value is PlaybackUiState.Idle ||
            playbackState.value is PlaybackUiState.Paused
        ) {
            lastPlayedIsRadio = false
            playerController.playChannel(channel)
        }
        viewModelScope.launch {
            repository.recordRecent(channel.id)
        }
    }

    fun expandActivePlayer() {
        if (_uiState.value.activeChannel != null) {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.HOME,
                    isWatchScreenOpen = false,
                )
            }
        }
    }

    fun closeWatchScreen() {
        _uiState.update {
            it.copy(
                isWatchScreenOpen = false,
                isFullscreen = false,
            )
        }
    }

    fun closeMiniPlayer() {
        playerController.stopPlayback()
        _uiState.update {
            it.copy(
                activeChannel = null,
                isWatchScreenOpen = false,
                isFullscreen = false,
            )
        }
    }

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun exitFullscreen() {
        _uiState.update { it.copy(isFullscreen = false) }
    }

    fun zapNext() {
        val list = _uiState.value.allChannels
        val current = _uiState.value.activeChannel ?: return
        val idx = list.indexOfFirst { it.id == current.id }
        val next = list[(idx + 1).mod(list.size)]
        openChannel(next)
    }

    fun zapPrevious() {
        val list = _uiState.value.allChannels
        val current = _uiState.value.activeChannel ?: return
        val idx = list.indexOfFirst { it.id == current.id }
        val prev = list[(idx - 1).mod(list.size)]
        openChannel(prev)
    }

    fun cycleScaleMode() {
        val entries = VideoScaleMode.entries
        val next = entries[(_uiState.value.scaleMode.ordinal + 1) % entries.size]
        setScaleMode(next)
    }

    fun setScaleMode(mode: VideoScaleMode) {
        viewModelScope.launch {
            repository.setScaleMode(mode)
        }
    }

    fun setAutoRetry(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoRetry(enabled)
        }
    }

    fun setHdOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHdOnly(enabled)
        }
    }

    fun toggleFavorite(channel: TvChannel) {
        val wasFavorite = channel.id in _uiState.value.favoriteIds
        viewModelScope.launch {
            repository.toggleFavorite(channel.id)
            _snackbarEvents.emit(
                if (wasFavorite) "${channel.name} eliminado de favoritos"
                else "${channel.name} guardado en favoritos"
            )
        }
    }

    fun clearRecents() {
        viewModelScope.launch {
            repository.clearRecents()
            _snackbarEvents.emit("Historial reciente limpiado")
        }
    }

    fun refreshCatalog(silent: Boolean = false) {
        if (_uiState.value.isRefreshing) return
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isRefreshing = true) }
            val result = repository.refreshPublicCatalog()
            result.onSuccess { merged ->
                _uiState.update {
                    it.copy(
                        publicChannels = merged,
                        isRefreshing = false,
                        lastCatalogUpdatedLabel = "Actualizado • ${merged.size} canales",
                    )
                }
                if (!silent) {
                    _snackbarEvents.emit("Catálogo actualizado: ${merged.size} canales disponibles")
                }
            }.onFailure {
                _uiState.update { it.copy(isRefreshing = false) }
                if (!silent) {
                    _snackbarEvents.emit("Mostrando lista verificada (${_uiState.value.publicChannels.size} canales)")
                }
            }
        }
    }

    fun openAddChannelDialog() {
        _uiState.update { it.copy(showAddChannelDialog = true) }
    }

    fun dismissAddChannelDialog() {
        _uiState.update { it.copy(showAddChannelDialog = false) }
    }

    fun addSingleCustomChannel(name: String, streamUrl: String) {
        val cleanUrl = streamUrl.trim()
        val cleanName = name.trim().ifEmpty { "Mi Canal CR" }
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            viewModelScope.launch {
                _snackbarEvents.emit("El enlace debe iniciar con http:// o https://")
            }
            return
        }
        val channel = TvChannel(
            id = "custom_${System.currentTimeMillis()}",
            number = 500 + _uiState.value.customChannels.size,
            name = cleanName,
            streamUrl = cleanUrl,
            category = ChannelCategory.CUSTOM,
            quality = "HD",
            description = "$cleanName • Señal personalizada en reproducción directa",
            isCustom = true,
        )
        viewModelScope.launch {
            repository.addCustomChannels(listOf(channel))
            _uiState.update { it.copy(showAddChannelDialog = false) }
            _snackbarEvents.emit("Canal \"$cleanName\" agregado")
            openChannel(channel)
        }
    }

    fun importM3uPlaylist(playlistUrl: String) {
        if (_uiState.value.isAddingCustom) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingCustom = true) }
            val result = repository.importPlaylistFromUrl(playlistUrl)
            result.onSuccess { imported ->
                repository.addCustomChannels(imported)
                _uiState.update {
                    it.copy(
                        isAddingCustom = false,
                        showAddChannelDialog = false,
                    )
                }
                _snackbarEvents.emit("Se agregaron ${imported.size} canales a tu lista")
            }.onFailure { err ->
                _uiState.update { it.copy(isAddingCustom = false) }
                _snackbarEvents.emit(err.message ?: "No se pudo importar la lista M3U")
            }
        }
    }

    fun removeCustomChannel(channel: TvChannel) {
        viewModelScope.launch {
            repository.removeCustomChannel(channel.id)
            if (_uiState.value.activeChannel?.id == channel.id) {
                closeMiniPlayer()
            }
            _snackbarEvents.emit("${channel.name} eliminado")
        }
    }

    fun onAppPause(isInPip: Boolean) {
        if (!isInPip) {
            playerController.pause()
        }
    }

    fun onAppResume() {
        when (_uiState.value.activeTab) {
            AppTab.HOME -> {
                val active = _uiState.value.activeChannel ?: return
                if (playbackState.value is PlaybackUiState.Idle) {
                    playerController.playChannel(active)
                } else {
                    playerController.resume()
                    playerController.ensureAudioActive()
                }
            }
            AppTab.RADIO -> {
                val station = _uiState.value.activeRadioStation ?: return
                if (playbackState.value is PlaybackUiState.Idle) {
                    playerController.playChannel(station.toTvChannel())
                } else {
                    playerController.resume()
                    playerController.ensureAudioActive()
                }
            }
            else -> Unit
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
