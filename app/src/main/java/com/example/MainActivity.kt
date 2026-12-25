package com.example

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.ui.TvViewModel
import com.example.ui.components.AddChannelDialog
import com.example.ui.components.LiveVideoPlayer
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManageScreen
import com.example.ui.screens.WatchScreen
import com.example.ui.theme.MidnightCanvas
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoBlue
import com.example.ui.theme.TicoBlueContainer
import com.example.ui.theme.TicoTvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TvViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            TicoTvTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
                val videoSize by viewModel.videoSize.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    viewModel.snackbarEvents.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                LaunchedEffect(uiState.isFullscreen) {
                    applyFullscreenSystemUi(uiState.isFullscreen)
                }

                if (isInPipModeState && uiState.activeChannel != null) {
                    // Minimal full-bleed player inside Picture-in-Picture window
                    Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                        LiveVideoPlayer(
                            exoPlayer = viewModel.playerController.exoPlayer,
                            channel = uiState.activeChannel!!,
                            playbackState = playbackState,
                            isMuted = isMuted,
                            scaleMode = uiState.scaleMode,
                            isFullscreen = true,
                            videoSize = videoSize,
                            onBack = {},
                            onTogglePlayPause = viewModel.playerController::togglePlayPause,
                            onToggleMute = viewModel.playerController::toggleMute,
                            onCycleScaleMode = viewModel::cycleScaleMode,
                            onToggleFullscreen = {},
                            onEnterPip = {},
                            onRetry = viewModel.playerController::retry,
                            onPrevChannel = viewModel::zapPrevious,
                            onNextChannel = viewModel::zapNext,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    TicoTvApp(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState,
                        onEnterPip = ::enterPip,
                    )
                }
            }
        }
    }

    private fun applyFullscreenSystemUi(fullscreen: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    override fun onPause() {
        super.onPause()
        viewModel.onAppPause(isInPipModeState)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResume()
    }
}

@Composable
private fun TicoTvApp(
    viewModel: TvViewModel,
    snackbarHostState: SnackbarHostState,
    onEnterPip: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val videoSize by viewModel.videoSize.collectAsStateWithLifecycle()

    val navItems = remember {
        listOf(
            NavItem(AppTab.HOME, R.string.tab_home, Icons.Rounded.Home, Icons.Outlined.Home),
            NavItem(AppTab.CHANNELS, R.string.tab_channels, Icons.Rounded.GridView, Icons.Outlined.GridView),
            NavItem(AppTab.FAVORITES, R.string.tab_favorites, Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder),
            NavItem(AppTab.MANAGE, R.string.tab_manage, Icons.Rounded.Tune, Icons.Outlined.Tune),
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        androidx.compose.ui.graphics.Color(0xFF0E1830),
                        MidnightCanvas,
                        MidnightCanvas,
                    )
                )
            )
    ) {
        val isWideScreen = maxWidth >= 700.dp

        val mainContent: @Composable (PaddingValues) -> Unit = { contentPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
                contentAlignment = Alignment.TopCenter,
            ) {
                val widthModifier = Modifier
                    .fillMaxSize()
                    .then(if (isWideScreen) Modifier.widthIn(max = 920.dp) else Modifier)

                when (uiState.activeTab) {
                    AppTab.HOME -> HomeScreen(
                        uiState = uiState,
                        bottomPadding = contentPadding,
                        onWatchChannel = viewModel::openChannel,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onExploreAll = { viewModel.selectTab(AppTab.CHANNELS) },
                        onRefresh = { viewModel.refreshCatalog(silent = false) },
                        onOpenAddDialog = viewModel::openAddChannelDialog,
                        modifier = widthModifier,
                    )

                    AppTab.CHANNELS -> ChannelsScreen(
                        uiState = uiState,
                        bottomPadding = contentPadding,
                        onSearchChange = viewModel::updateSearchQuery,
                        onSelectCategory = viewModel::selectCategory,
                        onToggleHdOnly = viewModel::setHdOnly,
                        onWatchChannel = viewModel::openChannel,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteCustom = viewModel::removeCustomChannel,
                        onRefresh = { viewModel.refreshCatalog(silent = false) },
                        onOpenAddDialog = viewModel::openAddChannelDialog,
                        modifier = widthModifier,
                    )

                    AppTab.FAVORITES -> FavoritesScreen(
                        uiState = uiState,
                        bottomPadding = contentPadding,
                        onWatchChannel = viewModel::openChannel,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onExploreChannels = { viewModel.selectTab(AppTab.CHANNELS) },
                        modifier = widthModifier,
                    )

                    AppTab.MANAGE -> ManageScreen(
                        uiState = uiState,
                        bottomPadding = contentPadding,
                        onRefreshCatalog = { viewModel.refreshCatalog(silent = false) },
                        onOpenAddDialog = viewModel::openAddChannelDialog,
                        onWatchChannel = viewModel::openChannel,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteCustom = viewModel::removeCustomChannel,
                        onScaleModeChange = viewModel::setScaleMode,
                        onAutoRetryChange = viewModel::setAutoRetry,
                        onHdOnlyChange = viewModel::setHdOnly,
                        onClearRecents = viewModel::clearRecents,
                        modifier = widthModifier,
                    )
                }
            }
        }

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    navItems.forEach { item ->
                        val selected = uiState.activeTab == item.tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = TicoBlue,
                                selectedTextColor = TextPrimary,
                                indicatorColor = TicoBlueContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                            modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
                        )
                    }
                }
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        AnimatedVisibility(
                            visible = uiState.activeChannel != null && !uiState.isWatchScreenOpen,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            uiState.activeChannel?.let { active ->
                                MiniPlayerBar(
                                    channel = active,
                                    playbackState = playbackState,
                                    onExpand = viewModel::expandActivePlayer,
                                    onTogglePlayPause = viewModel.playerController::togglePlayPause,
                                    onClose = viewModel::closeMiniPlayer,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { innerPadding ->
                    mainContent(innerPadding)
                }
            }
        } else {
            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column {
                        AnimatedVisibility(
                            visible = uiState.activeChannel != null && !uiState.isWatchScreenOpen,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                        ) {
                            uiState.activeChannel?.let { active ->
                                MiniPlayerBar(
                                    channel = active,
                                    playbackState = playbackState,
                                    onExpand = viewModel::expandActivePlayer,
                                    onTogglePlayPause = viewModel.playerController::togglePlayPause,
                                    onClose = viewModel::closeMiniPlayer,
                                )
                            }
                        }
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            navItems.forEach { item ->
                                val selected = uiState.activeTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TicoBlue,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = TicoBlueContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                mainContent(innerPadding)
            }
        }

        // Full in-app native Media3 WatchScreen overlay
        val activeChannel = uiState.activeChannel
        if (uiState.isWatchScreenOpen && activeChannel != null) {
            WatchScreen(
                exoPlayer = viewModel.playerController.exoPlayer,
                channel = activeChannel,
                allChannels = uiState.allChannels,
                favoriteIds = uiState.favoriteIds,
                playbackState = playbackState,
                isMuted = isMuted,
                scaleMode = uiState.scaleMode,
                isFullscreen = uiState.isFullscreen,
                videoSize = videoSize,
                onBack = viewModel::closeWatchScreen,
                onExitFullscreen = viewModel::exitFullscreen,
                onTogglePlayPause = viewModel.playerController::togglePlayPause,
                onToggleMute = viewModel.playerController::toggleMute,
                onCycleScaleMode = viewModel::cycleScaleMode,
                onToggleFullscreen = viewModel::toggleFullscreen,
                onEnterPip = onEnterPip,
                onRetry = viewModel.playerController::retry,
                onPrevChannel = viewModel::zapPrevious,
                onNextChannel = viewModel::zapNext,
                onSelectChannel = viewModel::openChannel,
                onToggleFavorite = viewModel::toggleFavorite,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (uiState.showAddChannelDialog) {
            AddChannelDialog(
                isLoading = uiState.isAddingCustom,
                onDismiss = viewModel::dismissAddChannelDialog,
                onAddSingle = viewModel::addSingleCustomChannel,
                onImportPlaylist = viewModel::importM3uPlaylist,
            )
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)
