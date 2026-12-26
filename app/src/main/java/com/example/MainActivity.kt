package com.example

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AppTab
import com.example.ui.TvViewModel
import com.example.ui.components.AddChannelDialog
import com.example.ui.components.LiveVideoPlayer
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManageScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TicoTvTheme
import com.example.ui.theme.TvBgBottom
import com.example.ui.theme.TvBgTop
import com.example.ui.theme.TvBroadcastRed
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: TvViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContent {
            TicoTvTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                val videoSize by viewModel.videoSize.collectAsStateWithLifecycle()
                val activeExoPlayer by viewModel.playerController.playerFlow.collectAsStateWithLifecycle()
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
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(androidx.compose.ui.graphics.Color.Black)
                    ) {
                        val pipChannel = uiState.activeChannel
                        val pipZoom = if (pipChannel != null && (
                                pipChannel.id.equals("Canal2.cr@SD", ignoreCase = true) ||
                                    (pipChannel.number == 2 && pipChannel.name.contains("Canal 2", ignoreCase = true))
                                )
                        ) 1.12f else 1f
                        LiveVideoPlayer(
                            exoPlayer = activeExoPlayer,
                            playbackState = playbackState,
                            isFullscreen = true,
                            onToggleFullscreen = {},
                            onRetry = viewModel.playerController::retry,
                            onNextChannel = viewModel::zapNext,
                            videoSize = videoSize,
                            contentZoomScale = pipZoom,
                            showFullscreenButton = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    TicoTvApp(
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState,
                        onApplyFullscreen = ::applyFullscreenSystemUi,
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
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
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
    onApplyFullscreen: (Boolean) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val videoSize by viewModel.videoSize.collectAsStateWithLifecycle()
    val activeExoPlayer by viewModel.playerController.playerFlow.collectAsStateWithLifecycle()
    var showSearchBar by remember { mutableStateOf(false) }

    val isHomeFullscreen = uiState.isFullscreen && uiState.activeTab == AppTab.HOME
    val currentClock by rememberFormattedClock()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TvBgTop, TvBgBottom)
                )
            )
    ) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isHomeFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ),
            ) {
                if (!isHomeFullscreen) {
                    TvHeaderBar(
                        activeTab = uiState.activeTab,
                        isRefreshing = uiState.isRefreshing,
                        clockText = currentClock,
                        showSearchActive = showSearchBar && uiState.activeTab == AppTab.HOME,
                        onSelectLiveTv = { viewModel.selectTab(AppTab.HOME) },
                        onSelectRadio = {
                            showSearchBar = false
                            viewModel.selectTab(AppTab.RADIO)
                        },
                        onSelectManage = {
                            showSearchBar = false
                            viewModel.selectTab(AppTab.MANAGE)
                        },
                        onToggleSearch = {
                            if (uiState.activeTab != AppTab.HOME) {
                                viewModel.selectTab(AppTab.HOME)
                                showSearchBar = true
                            } else {
                                if (showSearchBar) {
                                    viewModel.updateSearchQuery("")
                                }
                                showSearchBar = !showSearchBar
                            }
                        },
                        onOpenAddDialog = viewModel::openAddChannelDialog,
                        onRefresh = { viewModel.refreshCatalog(silent = false) },
                    )
                }

                val bodyPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())

                when (uiState.activeTab) {
                    AppTab.RADIO -> RadioScreen(
                        stations = uiState.radioStations,
                        activeStation = uiState.activeRadioStation,
                        playbackState = playbackState,
                        bottomPadding = bodyPadding,
                        onSelectStation = viewModel::openRadioStation,
                        onRetry = viewModel.playerController::retry,
                        modifier = Modifier.weight(1f),
                    )

                    AppTab.MANAGE -> ManageScreen(
                        uiState = uiState,
                        bottomPadding = bodyPadding,
                        onAutoRetryChange = viewModel::setAutoRetry,
                        onHdOnlyChange = viewModel::setHdOnly,
                        modifier = Modifier.weight(1f),
                    )

                    else -> HomeScreen(
                        exoPlayer = activeExoPlayer,
                        uiState = uiState,
                        playbackState = playbackState,
                        bottomPadding = bodyPadding,
                        showSearchBar = showSearchBar,
                        onSearchChange = viewModel::updateSearchQuery,
                        onDismissSearch = {
                            viewModel.updateSearchQuery("")
                            showSearchBar = false
                        },
                        onSelectCategory = viewModel::selectCategory,
                        onSelectFavorites = viewModel::selectFavoritesFilter,
                        onWatchChannel = viewModel::openChannel,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onToggleFullscreen = {
                            val next = !uiState.isFullscreen
                            onApplyFullscreen(next)
                            viewModel.toggleFullscreen()
                        },
                        onExitFullscreen = {
                            onApplyFullscreen(false)
                            viewModel.exitFullscreen()
                        },
                        onRetry = viewModel.playerController::retry,
                        onNextChannel = viewModel::zapNext,
                        videoSize = videoSize,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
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

@Composable
private fun TvHeaderBar(
    activeTab: AppTab,
    isRefreshing: Boolean,
    clockText: String,
    showSearchActive: Boolean,
    onSelectLiveTv: () -> Unit,
    onSelectRadio: () -> Unit,
    onSelectManage: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onRefresh: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showRegionPill = maxWidth >= 720.dp
        val showClock = maxWidth >= 560.dp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Bold broadcast-style wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSelectLiveTv)
                    .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Text(
                    text = "TICO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.4.sp,
                    ),
                    color = TvBroadcastRed,
                )
                Spacer(Modifier.width(3.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = TvBroadcastRed,
                ) {
                    Text(
                        text = "TV",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                        ),
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            // Top navigation tabs: Televisión | Radio | Ajustes
            HeaderNavTab(
                label = "Televisión",
                selected = activeTab != AppTab.MANAGE && activeTab != AppTab.RADIO,
                onClick = onSelectLiveTv,
                testTag = "header_tab_live",
            )
            Spacer(Modifier.width(12.dp))
            HeaderNavTab(
                label = "Radio",
                selected = activeTab == AppTab.RADIO,
                onClick = onSelectRadio,
                testTag = "header_tab_radio",
            )
            Spacer(Modifier.width(12.dp))
            HeaderNavTab(
                label = "Ajustes",
                selected = activeTab == AppTab.MANAGE,
                onClick = onSelectManage,
                testTag = "header_tab_manage",
            )

            Spacer(Modifier.weight(1f))

            if (showRegionPill) {
                Surface(
                    shape = CircleShape,
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Text(
                        text = "Costa Rica",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }

            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier.testTag("header_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = if (showSearchActive) TvBroadcastRed else TextSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }

            IconButton(
                onClick = onOpenAddDialog,
                modifier = Modifier.testTag("home_add_channel_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.action_add_channel),
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("home_refresh_button"),
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = TvBroadcastRed,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            if (showClock) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HeaderNavTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(CircleShape)
                .background(if (selected) TvBroadcastRed else androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}

@Composable
private fun rememberFormattedClock() = remember {
    mutableStateOf(formatCurrentTime())
}.also { state ->
    LaunchedEffect(Unit) {
        while (true) {
            state.value = formatCurrentTime()
            delay(15_000L)
        }
    }
}

private fun formatCurrentTime(): String {
    val formatter = SimpleDateFormat("h:mm a", Locale("es", "CR"))
    return formatter.format(Date())
        .replace("AM", "a. m.")
        .replace("PM", "p. m.")
        .replace("am", "a. m.")
        .replace("pm", "p. m.")
}
