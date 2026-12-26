package com.example.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.datasource.HttpDataSource
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import com.example.model.PlaybackUiState
import com.example.model.TvChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class TicoPlayerController(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var currentUserAgent: String = VLC_USER_AGENT

    @Volatile
    private var currentReferrer: String = ""

    @Volatile
    private var sendOriginHeader: Boolean = false

    @Volatile
    private var preferAlternatePathway: Boolean = false

    private val streamClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .connectionSpecs(
            listOf(
                ConnectionSpec.MODERN_TLS,
                ConnectionSpec.COMPATIBLE_TLS,
                ConnectionSpec.CLEARTEXT,
            )
        )
        .addInterceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("User-Agent", currentUserAgent.ifBlank { VLC_USER_AGENT })
                .header("Accept", "*/*")
                .header("Accept-Language", "es-CR,es;q=0.9,en;q=0.8")
            val ref = currentReferrer
            if (ref.isNotBlank()) {
                builder.header("Referer", ref)
                if (sendOriginHeader) {
                    val origin = runCatching {
                        val uri = Uri.parse(ref)
                        if (uri.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}" else ""
                    }.getOrDefault("")
                    if (origin.isNotBlank()) {
                        builder.header("Origin", origin)
                    }
                }
            }
            val response = chain.proceed(builder.build())
            sanitizeContentSteeringIfNeeded(response)
        }
        .build()

    private val bandwidthMeter: DefaultBandwidthMeter = DefaultBandwidthMeter.Builder(appContext)
        .setResetOnNetworkTypeChange(true)
        .build()

    private val dataSourceFactory = OkHttpDataSource.Factory(streamClient)
        .setTransferListener(bandwidthMeter)

    private val networkMonitor = AdaptiveNetworkMonitor(
        context = appContext,
        bandwidthMeter = bandwidthMeter,
        onQualityModeChanged = { useSd ->
            applySilentQualityCap(exoPlayer, useSd)
        },
    )

    private val _playbackState = MutableStateFlow<PlaybackUiState>(PlaybackUiState.Idle)
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _videoSize = MutableStateFlow(0 to 0)
    val videoSize: StateFlow<Pair<Int, Int>> = _videoSize.asStateFlow()

    private var activeChannel: TvChannel? = null
    private var attemptQueue: List<StreamAttempt> = emptyList()
    private var currentAttemptIndex = 0
    private var autoRetryEnabled = true
    private var pendingRetryRunnable: Runnable? = null
    private var watchdogRunnable: Runnable? = null
    private var currentListener: Player.Listener? = null
    private var hasEverPrepared = false

    private val renderersFactory = object : DefaultRenderersFactory(appContext) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
            // Force standard 16-bit PCM stereo AudioTrack output (no float/offload/passthrough issues)
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(false)
                .build()
        }
    }
        .setEnableDecoderFallback(true)
        .setEnableAudioTrackPlaybackParams(false)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

    private val mediaAudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .build()

    private val _playerFlow = MutableStateFlow(createExoPlayer())
    val playerFlow: StateFlow<ExoPlayer> = _playerFlow.asStateFlow()

    val exoPlayer: ExoPlayer
        get() = _playerFlow.value

    init {
        networkMonitor.start()
    }

    private fun isFutv(channel: TvChannel?): Boolean =
        channel != null && (channel.id.contains("FUTV", ignoreCase = true) ||
            channel.name.equals("FUTV", ignoreCase = true))

    private fun createLoadControl(futvMode: Boolean): DefaultLoadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            /* minBufferMs = */ 18_000,
            /* maxBufferMs = */ 50_000,
            /* bufferForPlaybackMs = */ if (futvMode) 3_000 else 2_000,
            /* bufferForPlaybackAfterRebufferMs = */ if (futvMode) 5_500 else 4_500,
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private fun createExoPlayer(futvMode: Boolean = false): ExoPlayer {
        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 12_000,
            /* maxDurationForQualityDecreaseMs = */ 6_000,
            /* minDurationToRetainAfterDiscardMs = */ 8_000,
            /* bandwidthFraction = */ 0.72f,
        )
        val trackSelector = DefaultTrackSelector(appContext, adaptiveFactory)

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(
                SmartLiveLoadErrorPolicy(
                    onTransientError = {
                        mainHandler.post { networkMonitor.onTransientLoadError() }
                    }
                )
            )

        val player = ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(trackSelector)
            .setBandwidthMeter(bandwidthMeter)
            .setLoadControl(createLoadControl(futvMode))
            .setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(false)
            .build()

        player.volume = if (_isMuted.value) 0f else 1f
        player.playWhenReady = true
        enforceAudioTrackParameters(player)

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (player !== _playerFlow.value) return
                when (playbackState) {
                    Player.STATE_READY -> {
                        if (!_isMuted.value && player.volume < 1f) {
                            player.volume = 1f
                        }
                        networkMonitor.onPlaybackReady()
                    }
                    Player.STATE_BUFFERING -> {
                        if (hasEverPrepared && _videoSize.value.first > 0) {
                            networkMonitor.onRebufferingStarted()
                        }
                    }
                    else -> Unit
                }
                updateUiState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (player !== _playerFlow.value) return
                if (isPlaying && !_isMuted.value && player.volume < 1f) {
                    player.volume = 1f
                }
                updateUiState()
            }

            override fun onVolumeChanged(volume: Float) {
                if (player !== _playerFlow.value) return
                if (!_isMuted.value && volume < 1f) {
                    player.volume = 1f
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (player !== _playerFlow.value) return
                val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                Log.d(
                    TAG_AUDIO,
                    "onTracksChanged audioGroups=${audioGroups.size} selected=${audioGroups.count { it.isSelected }} supported=${audioGroups.count { it.isSupported }} volume=${player.volume}",
                )
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                if (player !== _playerFlow.value) return
                if (size.width > 0 && size.height > 0) {
                    cancelWatchdog()
                    _videoSize.value = size.width to size.height
                    if (_playbackState.value is PlaybackUiState.Playing) {
                        _playbackState.value = PlaybackUiState.Playing(size.width, size.height)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (player !== _playerFlow.value) return
                handleError(error)
            }
        }
        currentListener = listener
        player.addListener(listener)
        return player
    }

    private fun replacePlayerWithFreshInstance(futvMode: Boolean = false) {
        val old = _playerFlow.value
        currentListener?.let { old.removeListener(it) }
        currentListener = null
        // Hard-stop old audio pipeline and destroy its AudioTrack so buffered PCM cannot keep playing
        old.volume = 0f
        old.playWhenReady = false
        old.pause()
        old.stop()
        old.clearMediaItems()
        streamClient.dispatcher.cancelAll()
        old.release()
        _playerFlow.value = createExoPlayer(futvMode)
    }

    fun setAutoRetry(enabled: Boolean) {
        autoRetryEnabled = enabled
    }

    fun playChannel(channel: TvChannel) {
        cancelTimers()
        val futvMode = isFutv(channel)
        _isMuted.value = false
        _videoSize.value = 0 to 0
        _playbackState.value = PlaybackUiState.Connecting
        if (hasEverPrepared || futvMode) {
            replacePlayerWithFreshInstance(futvMode)
        }
        activeChannel = channel
        attemptQueue = buildAttemptQueue(channel)
        currentAttemptIndex = 0
        networkMonitor.onChannelPlaybackStarting()
        startCurrentAttempt()
    }

    private fun buildAttemptQueue(channel: TvChannel): List<StreamAttempt> {
        val urls = channel.allStreamUrls
        val queue = mutableListOf<StreamAttempt>()
        val primaryUa = channel.userAgent.ifBlank { VLC_USER_AGENT }

        // First pass: every mirror with preferred/VLC User-Agent (primary steering pathway)
        urls.forEach { url ->
            queue.add(
                StreamAttempt(
                    url = url,
                    userAgent = primaryUa,
                    referrer = channel.referrer,
                    includeOrigin = false,
                    alternatePathway = false,
                )
            )
        }

        // Second pass: retry primary URL with alternate content-steering pathway (if any) + Chrome UA
        if (urls.isNotEmpty()) {
            queue.add(
                StreamAttempt(
                    url = urls.first(),
                    userAgent = BROWSER_USER_AGENT,
                    referrer = channel.referrer.ifBlank { deriveOrigin(urls.first()) },
                    includeOrigin = true,
                    alternatePathway = true,
                )
            )
        }
        return queue
    }

    private fun startCurrentAttempt() {
        val channel = activeChannel ?: return
        val attempt = attemptQueue.getOrNull(currentAttemptIndex) ?: run {
            _playbackState.value = PlaybackUiState.Error(
                "No se pudo conectar con este canal en este momento."
            )
            return
        }

        cancelTimers()
        currentUserAgent = attempt.userAgent
        currentReferrer = attempt.referrer
        sendOriginHeader = attempt.includeOrigin
        preferAlternatePathway = attempt.alternatePathway
        _videoSize.value = 0 to 0
        _playbackState.value = PlaybackUiState.Connecting

        val futvMode = isFutv(channel)
        val mediaId = "${channel.id}_$currentAttemptIndex"
        _isMuted.value = false
        val player = exoPlayer
        player.volume = 1f

        val uri = Uri.parse(attempt.url)
        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(uri)
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(if (futvMode) 7_500L else 6_000L)
                    .build()
            )

        if (attempt.url.contains(".m3u8", ignoreCase = true) ||
            attempt.url.contains("playlist", ignoreCase = true) ||
            attempt.url.contains("chunklist", ignoreCase = true) ||
            attempt.url.contains("master", ignoreCase = true) ||
            attempt.url.contains("/hls/", ignoreCase = true)
        ) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        hasEverPrepared = true
        player.stop()
        player.clearMediaItems()
        player.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
        enforceAudioTrackParameters(player)
        player.setMediaItem(mediaItemBuilder.build())
        player.prepare()
        player.playWhenReady = true

        // Watchdog guarantees no channel stays hung infinitely while connecting
        startWatchdog()
    }

    fun retry() {
        val ch = activeChannel ?: return
        playChannel(ch)
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying || exoPlayer.playWhenReady && exoPlayer.playbackState == Player.STATE_BUFFERING) {
            cancelWatchdog()
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            _playbackState.value = PlaybackUiState.Paused
        } else {
            val state = _playbackState.value
            if (state is PlaybackUiState.Error || exoPlayer.playbackState == Player.STATE_IDLE ||
                exoPlayer.playbackState == Player.STATE_ENDED
            ) {
                retry()
            } else {
                exoPlayer.playWhenReady = true
                exoPlayer.play()
                updateUiState()
            }
        }
    }

    fun pause() {
        cancelTimers()
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
        if (activeChannel != null && _playbackState.value !is PlaybackUiState.Error) {
            _playbackState.value = PlaybackUiState.Paused
        }
    }

    fun resume() {
        if (activeChannel != null && _playbackState.value is PlaybackUiState.Paused) {
            ensureAudioActive()
            exoPlayer.playWhenReady = true
            exoPlayer.play()
            updateUiState()
        }
    }

    fun ensureAudioActive() {
        _isMuted.value = false
        val player = exoPlayer
        player.volume = 1f
        player.setAudioAttributes(mediaAudioAttributes, /* handleAudioFocus = */ true)
        enforceAudioTrackParameters(player)
    }

    private fun enforceAudioTrackParameters(player: ExoPlayer) {
        val builder = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(
                        TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                    )
                    .build()
            )
        if (networkMonitor.useSdCap) {
            builder.setMaxVideoSizeSd()
        } else {
            builder.clearVideoSizeConstraints()
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun applySilentQualityCap(player: ExoPlayer, useSdCap: Boolean) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (useSdCap) {
            builder.setMaxVideoSizeSd()
        } else {
            builder.clearVideoSizeConstraints()
        }
        // Seamless segment-boundary update inside ExoPlayer: no stop, no reload, no UI notice.
        player.trackSelectionParameters = builder.build()
    }

    fun stopPlayback() {
        cancelTimers()
        networkMonitor.onPlaybackStopped()
        activeChannel = null
        attemptQueue = emptyList()
        currentAttemptIndex = 0
        if (hasEverPrepared) {
            replacePlayerWithFreshInstance()
            hasEverPrepared = false
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        _videoSize.value = 0 to 0
        _playbackState.value = PlaybackUiState.Idle
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        exoPlayer.volume = if (next) 0f else 1f
    }

    fun release() {
        cancelTimers()
        networkMonitor.release()
        val old = _playerFlow.value
        currentListener?.let { old.removeListener(it) }
        currentListener = null
        old.release()
        streamClient.dispatcher.executorService.shutdown()
    }

    private fun updateUiState() {
        if (activeChannel == null) {
            _playbackState.value = PlaybackUiState.Idle
            return
        }
        when (exoPlayer.playbackState) {
            Player.STATE_IDLE -> Unit
            Player.STATE_BUFFERING -> {
                _playbackState.value = if (_videoSize.value.first == 0) {
                    PlaybackUiState.Connecting
                } else {
                    PlaybackUiState.Buffering
                }
            }
            Player.STATE_READY -> {
                cancelWatchdog()
                if (exoPlayer.playWhenReady) {
                    val (w, h) = _videoSize.value
                    _playbackState.value = PlaybackUiState.Playing(w, h)
                } else {
                    _playbackState.value = PlaybackUiState.Paused
                }
            }
            Player.STATE_ENDED -> {
                if (tryNextAttempt(delayMs = 500L)) return
                _playbackState.value = PlaybackUiState.Error(
                    "La transmisión se detuvo. Toca reintentar para reconectar."
                )
            }
        }
    }

    private fun handleError(error: PlaybackException) {
        cancelWatchdog()
        val failedAttempt = attemptQueue.getOrNull(currentAttemptIndex)
        val rootCause = error.rootCauseOrSelf()
        val isTransportOrSslFailure = rootCause is ConnectException ||
            rootCause is UnknownHostException ||
            rootCause is SSLHandshakeException ||
            rootCause is SSLPeerUnverifiedException
        val httpStatus = (rootCause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
        val isNotFound = httpStatus == 404 || httpStatus == 410

        if (autoRetryEnabled) {
            val failedHostPort = failedAttempt?.let { hostPortKey(it.url) }
            if (isTransportOrSslFailure && failedHostPort != null) {
                if (tryNextDifferentHost(failedHostPort, delayMs = 250L)) return
            } else if (isNotFound && failedAttempt != null) {
                if (tryNextDifferentUrl(failedAttempt.url, delayMs = 250L)) return
            } else if (tryNextAttempt(delayMs = 400L)) {
                return
            }
        }

        val msg = when {
            rootCause is SSLHandshakeException || rootCause is SSLPeerUnverifiedException ->
                "El servidor de este canal tiene un problema temporal de seguridad SSL."
            rootCause is ConnectException ->
                "El servidor de este canal está fuera de línea en este momento."
            isNotFound ->
                "La transmisión de este canal no está disponible en este momento (404)."
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "El servidor de este canal no respondió. Puede estar fuera del aire temporalmente."
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "Señal protegida por región, horario o token temporal del canal."
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                "El formato de esta señal cambió temporalmente. Intenta con otro canal."
            else -> "No se pudo reproducir esta señal en este momento."
        }
        _playbackState.value = PlaybackUiState.Error(msg)
    }

    private fun tryNextDifferentUrl(excludedUrl: String, delayMs: Long): Boolean {
        var nextIdx = currentAttemptIndex + 1
        while (nextIdx < attemptQueue.size) {
            if (attemptQueue[nextIdx].url != excludedUrl) {
                currentAttemptIndex = nextIdx
                cancelTimers()
                _playbackState.value = PlaybackUiState.Connecting
                val runnable = Runnable { startCurrentAttempt() }
                pendingRetryRunnable = runnable
                mainHandler.postDelayed(runnable, delayMs)
                return true
            }
            nextIdx++
        }
        return false
    }

    private fun tryNextDifferentHost(excludedHostPort: String, delayMs: Long): Boolean {
        var nextIdx = currentAttemptIndex + 1
        while (nextIdx < attemptQueue.size) {
            if (hostPortKey(attemptQueue[nextIdx].url) != excludedHostPort) {
                currentAttemptIndex = nextIdx
                cancelTimers()
                _playbackState.value = PlaybackUiState.Connecting
                val runnable = Runnable { startCurrentAttempt() }
                pendingRetryRunnable = runnable
                mainHandler.postDelayed(runnable, delayMs)
                return true
            }
            nextIdx++
        }
        return false
    }

    private fun hostPortKey(url: String): String = runCatching {
        val uri = Uri.parse(url)
        val port = if (uri.port != -1) uri.port else if (uri.scheme.equals("https", true)) 443 else 80
        "${uri.host?.lowercase()}:$port"
    }.getOrDefault(url)

    private fun Throwable.rootCauseOrSelf(): Throwable {
        var curr: Throwable = this
        val seen = mutableSetOf<Throwable>()
        while (curr.cause != null && seen.add(curr)) {
            curr = curr.cause!!
        }
        return curr
    }

    private fun tryNextAttempt(delayMs: Long): Boolean {
        if (currentAttemptIndex + 1 >= attemptQueue.size) return false
        currentAttemptIndex++
        cancelTimers()
        _playbackState.value = PlaybackUiState.Connecting
        val runnable = Runnable { startCurrentAttempt() }
        pendingRetryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
        return true
    }

    private fun startWatchdog() {
        cancelWatchdog()
        val runnable = Runnable {
            val state = _playbackState.value
            if (state is PlaybackUiState.Connecting || state is PlaybackUiState.Idle) {
                if (autoRetryEnabled && tryNextAttempt(delayMs = 200L)) {
                    return@Runnable
                }
                exoPlayer.stop()
                _playbackState.value = PlaybackUiState.Error(
                    "Tiempo de espera agotado. El servidor puede estar caído o restringido por región."
                )
            }
        }
        watchdogRunnable = runnable
        mainHandler.postDelayed(runnable, CONNECT_TIMEOUT_MS)
    }

    private fun cancelWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    private fun cancelTimers() {
        pendingRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRetryRunnable = null
        cancelWatchdog()
    }

    private fun sanitizeContentSteeringIfNeeded(response: Response): Response {
        if (!response.isSuccessful) return response
        val reqPath = response.request.url.encodedPath.lowercase()
        val contentType = response.header("Content-Type").orEmpty().lowercase()
        val looksLikePlaylist = reqPath.endsWith(".m3u8") ||
            reqPath.endsWith(".m3u") ||
            contentType.contains("mpegurl")
        if (!looksLikePlaylist) return response

        val body = response.body ?: return response
        // Guard against unexpected huge responses
        if (body.contentLength() > 512_000L) return response

        val raw = body.string()
        if (!raw.contains("#EXT-X-CONTENT-STEERING") && !raw.contains("PATHWAY-ID=")) {
            return response.newBuilder()
                .body(raw.toResponseBody(body.contentType()))
                .build()
        }

        val cleaned = filterToSinglePathway(raw, pickAlternate = preferAlternatePathway)
        val mime = body.contentType() ?: "application/vnd.apple.mpegurl".toMediaTypeOrNull()
        return response.newBuilder()
            .removeHeader("Content-Length")
            .body(cleaned.toResponseBody(mime))
            .build()
    }

    /**
     * Media3 1.11's HlsRedundantGroup validator throws ParserException when HLS Content Steering
     * lists multiple pathways with non-identical subtitle/bandwidth groups. Keep only one clean
     * pathway so ExoPlayer parses all adaptive bitrates cleanly without errors.
     */
    private fun filterToSinglePathway(manifest: String, pickAlternate: Boolean): String {
        val pathwayRegex = Regex("""PATHWAY-ID="([^"]+)"""")
        val groupIdRegex = Regex("""GROUP-ID="([^"]+)"""")
        val subtitlesRefRegex = Regex("""SUBTITLES="([^"]+)"""")
        val audioRefRegex = Regex("""AUDIO="([^"]+)"""")

        val lines = manifest.lines()
        val discoveredPathways = linkedSetOf<String>()
        var steeringDefault: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.startsWith("#EXT-X-CONTENT-STEERING")) {
                steeringDefault = pathwayRegex.find(line)?.groupValues?.getOrNull(1)
            } else if (line.startsWith("#EXT-X-STREAM-INF")) {
                pathwayRegex.find(line)?.groupValues?.getOrNull(1)?.let { discoveredPathways.add(it) }
            }
        }

        if (discoveredPathways.isEmpty()) {
            return lines
                .filterNot { it.trim().startsWith("#EXT-X-CONTENT-STEERING") }
                .joinToString("\n")
        }

        val ordered = buildList {
            if (steeringDefault != null && steeringDefault in discoveredPathways) {
                add(steeringDefault)
            }
            discoveredPathways.forEach { if (it !in this) add(it) }
        }
        val targetPathway = if (pickAlternate && ordered.size > 1) ordered[1] else ordered[0]

        val out = mutableListOf<String>()
        val keptMediaGroups = mutableSetOf<String>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            when {
                line.startsWith("#EXT-X-CONTENT-STEERING") -> {
                    // Drop steering tag to avoid redundant-group validation failure
                }
                line.startsWith("#EXT-X-STREAM-INF") -> {
                    val path = pathwayRegex.find(line)?.groupValues?.getOrNull(1)
                    val uriLine = lines.getOrNull(i + 1)?.trim()
                    if (path == null || path == targetPathway) {
                        val stripped = line.replace(Regex(""",\s*PATHWAY-ID="[^"]*""""), "")
                            .replace(Regex("""PATHWAY-ID="[^"]*",?\s*"""), "")
                        out.add(stripped)
                        subtitlesRefRegex.find(stripped)?.groupValues?.getOrNull(1)?.let { keptMediaGroups.add(it) }
                        audioRefRegex.find(stripped)?.groupValues?.getOrNull(1)?.let { keptMediaGroups.add(it) }
                        if (!uriLine.isNullOrBlank() && !uriLine.startsWith("#")) {
                            out.add(uriLine)
                            i++
                        }
                    } else if (!uriLine.isNullOrBlank() && !uriLine.startsWith("#")) {
                        // Skip variant URI belonging to non-selected pathway
                        i++
                    }
                }
                line.startsWith("#EXT-X-MEDIA") -> {
                    // Defer filtering until after we know kept media groups
                }
                line.isNotEmpty() -> out.add(line)
            }
            i++
        }

        // Re-insert only #EXT-X-MEDIA tracks referenced by the chosen pathway
        val mediaLines = lines.map { it.trim() }.filter { line ->
            if (!line.startsWith("#EXT-X-MEDIA")) return@filter false
            val grp = groupIdRegex.find(line)?.groupValues?.getOrNull(1)
            grp == null || keptMediaGroups.isEmpty() || grp in keptMediaGroups
        }
        val insertAt = out.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF") }.takeIf { it >= 0 } ?: out.size
        out.addAll(insertAt, mediaLines)
        return out.joinToString("\n")
    }

    private fun deriveOrigin(url: String): String = runCatching {
        val uri = Uri.parse(url)
        if (uri.scheme != null && uri.host != null) "${uri.scheme}://${uri.host}/" else ""
    }.getOrDefault("")

    private data class StreamAttempt(
        val url: String,
        val userAgent: String,
        val referrer: String,
        val includeOrigin: Boolean,
        val alternatePathway: Boolean,
    )

    private class SmartLiveLoadErrorPolicy(
        private val onTransientError: () -> Unit,
    ) : DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 3) {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val ex = loadErrorInfo.exception
            var curr: Throwable? = ex
            val seen = mutableSetOf<Throwable>()
            while (curr != null && seen.add(curr)) {
                when (curr) {
                    is HttpDataSource.InvalidResponseCodeException -> {
                        if (curr.responseCode == 403 || curr.responseCode == 404 || curr.responseCode == 410) {
                            return C.TIME_UNSET
                        }
                    }
                    is ConnectException,
                    is UnknownHostException,
                    is SSLHandshakeException,
                    is SSLPeerUnverifiedException -> return C.TIME_UNSET
                }
                curr = curr.cause
            }
            onTransientError()
            return when (loadErrorInfo.errorCount) {
                1 -> 500L
                2 -> 1_200L
                3 -> 2_200L
                else -> C.TIME_UNSET
            }
        }
    }

    companion object {
        private const val TAG_AUDIO = "TicoAudio"
        private const val VLC_USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"
        private const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private const val CONNECT_TIMEOUT_MS = 10_000L
    }
}
