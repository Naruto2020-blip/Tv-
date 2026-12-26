package com.example.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter

/**
 * Monitors real device connectivity (ConnectivityManager + NetworkCapabilities + signal RSSI)
 * alongside Media3's measured end-to-end download throughput and live rebuffer events.
 *
 * Uses strict hysteresis so playback stays in HD on fair or good connections, silently drops
 * to SD only when speed or signal is genuinely weak, and silently recovers back to HD once
 * connectivity stays healthy. Never emits any UI message or toast.
 */
@OptIn(UnstableApi::class)
internal class AdaptiveNetworkMonitor(
    context: Context,
    val bandwidthMeter: DefaultBandwidthMeter,
    private val onQualityModeChanged: (useSdCap: Boolean) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    var useSdCap: Boolean = false
        private set

    private var isRegistered = false
    private var lastRebufferTimestamps = ArrayDeque<Long>()
    private var bufferingStartedAtMs: Long = 0L
    private var healthySinceMs: Long = 0L
    private var lastQualityChangeMs: Long = 0L
    private var isActivePlayback = false

    private val evaluateRunnable = object : Runnable {
        override fun run() {
            evaluateQuality(forceInitial = false)
            if (isActivePlayback) {
                mainHandler.postDelayed(this, EVALUATE_INTERVAL_MS)
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post { evaluateQuality(forceInitial = false) }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            mainHandler.post { evaluateQuality(forceInitial = false) }
        }

        override fun onLost(network: Network) {
            mainHandler.post { applyQuality(shouldUseSd = true, now = SystemClock.elapsedRealtime()) }
        }
    }

    fun start() {
        val cm = connectivityManager ?: return
        if (!isRegistered) {
            runCatching {
                cm.registerDefaultNetworkCallback(networkCallback)
                isRegistered = true
            }
        }
    }

    fun onChannelPlaybackStarting() {
        val now = SystemClock.elapsedRealtime()
        isActivePlayback = true
        bufferingStartedAtMs = 0L
        lastRebufferTimestamps.clear()
        healthySinceMs = now
        // Start in HD on fair/good networks; only start capped to SD if signal/link is truly weak
        evaluateQuality(forceInitial = true)
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.postDelayed(evaluateRunnable, EVALUATE_INTERVAL_MS)
    }

    fun onPlaybackReady() {
        bufferingStartedAtMs = 0L
    }

    fun onRebufferingStarted() {
        val now = SystemClock.elapsedRealtime()
        if (bufferingStartedAtMs == 0L) {
            bufferingStartedAtMs = now
        }
        pruneOldRebuffers(now)
        lastRebufferTimestamps.addLast(now)
        healthySinceMs = 0L
        // Repeated rebuffers within 30s -> silently drop to SD immediately to stop freezing
        if (lastRebufferTimestamps.size >= 2) {
            applyQuality(shouldUseSd = true, now = now)
        }
    }

    fun onTransientLoadError() {
        val now = SystemClock.elapsedRealtime()
        healthySinceMs = 0L
        applyQuality(shouldUseSd = true, now = now)
    }

    fun onPlaybackStopped() {
        isActivePlayback = false
        bufferingStartedAtMs = 0L
        mainHandler.removeCallbacks(evaluateRunnable)
    }

    fun release() {
        onPlaybackStopped()
        val cm = connectivityManager
        if (isRegistered && cm != null) {
            runCatching {
                cm.unregisterNetworkCallback(networkCallback)
            }
            isRegistered = false
        }
    }

    private fun evaluateQuality(forceInitial: Boolean) {
        val now = SystemClock.elapsedRealtime()
        pruneOldRebuffers(now)

        val snapshot = readNetworkSnapshot()
        val measuredBps = bandwidthMeter.bitrateEstimate
        val hasMeasuredSpeed = measuredBps > 0L

        val isLongRebuffer = bufferingStartedAtMs > 0L && (now - bufferingStartedAtMs) >= LONG_REBUFFER_MS
        val isRepeatedRebuffer = lastRebufferTimestamps.size >= 2

        val signalTrulyWeak = snapshot.hasWeakSignal
        val linkTrulySlow = snapshot.downstreamKbps in 1..LOW_LINK_DOWNSTREAM_KBPS
        val measuredTrulySlow = hasMeasuredSpeed && measuredBps < LOW_BITRATE_THRESHOLD_BPS
        val unvalidatedDrop = !snapshot.isConnected || (!snapshot.isValidated && isLongRebuffer)

        val shouldDropToSd = isLongRebuffer ||
            isRepeatedRebuffer ||
            signalTrulyWeak ||
            measuredTrulySlow ||
            unvalidatedDrop ||
            (!hasMeasuredSpeed && linkTrulySlow)

        if (forceInitial) {
            val initialSd = signalTrulyWeak || measuredTrulySlow || (!hasMeasuredSpeed && linkTrulySlow)
            setQualityInternal(initialSd, now)
            return
        }

        if (shouldDropToSd) {
            healthySinceMs = 0L
            if (!useSdCap) {
                applyQuality(shouldUseSd = true, now = now)
            }
            return
        }

        // Network looks fair or good: check if we should silently climb back up to HD
        if (useSdCap) {
            val measuredGoodForHd = hasMeasuredSpeed && measuredBps >= HD_RECOVERY_BITRATE_BPS
            val linkGoodAndNoStalls = !snapshot.hasWeakSignal &&
                snapshot.isValidated &&
                lastRebufferTimestamps.isEmpty() &&
                bufferingStartedAtMs == 0L &&
                (snapshot.downstreamKbps >= HD_RECOVERY_LINK_KBPS || snapshot.hasStrongSignal)

            if (measuredGoodForHd || linkGoodAndNoStalls) {
                if (healthySinceMs == 0L) {
                    healthySinceMs = now
                }
                val requiredWaitMs = if (measuredGoodForHd) HD_RECOVERY_HOLD_MS else HD_RECOVERY_LINK_HOLD_MS
                if (now - healthySinceMs >= requiredWaitMs) {
                    applyQuality(shouldUseSd = false, now = now)
                }
            } else {
                healthySinceMs = 0L
            }
        }
    }

    private fun applyQuality(shouldUseSd: Boolean, now: Long) {
        if (shouldUseSd == useSdCap) return
        // Avoid rapid flapping on upshift; downshift to SD is allowed immediately to prevent stalls
        if (!shouldUseSd && (now - lastQualityChangeMs) < MIN_UPSHIFT_COOLDOWN_MS) return
        setQualityInternal(shouldUseSd, now)
    }

    private fun setQualityInternal(shouldUseSd: Boolean, now: Long) {
        val changed = shouldUseSd != useSdCap
        useSdCap = shouldUseSd
        lastQualityChangeMs = now
        if (!shouldUseSd) {
            healthySinceMs = now
        }
        if (changed) {
            onQualityModeChanged(shouldUseSd)
        }
    }

    private fun pruneOldRebuffers(now: Long) {
        while (lastRebufferTimestamps.isNotEmpty() && (now - lastRebufferTimestamps.first()) > REBUFFER_WINDOW_MS) {
            lastRebufferTimestamps.removeFirst()
        }
    }

    private data class NetworkSnapshot(
        val isConnected: Boolean,
        val isValidated: Boolean,
        val downstreamKbps: Int,
        val hasWeakSignal: Boolean,
        val hasStrongSignal: Boolean,
    )

    private fun readNetworkSnapshot(): NetworkSnapshot {
        val cm = connectivityManager ?: return NetworkSnapshot(
            isConnected = true,
            isValidated = true,
            downstreamKbps = 0,
            hasWeakSignal = false,
            hasStrongSignal = false,
        )
        val network = cm.activeNetwork ?: return NetworkSnapshot(
            isConnected = false,
            isValidated = false,
            downstreamKbps = 0,
            hasWeakSignal = true,
            hasStrongSignal = false,
        )
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkSnapshot(
            isConnected = false,
            isValidated = false,
            downstreamKbps = 0,
            hasWeakSignal = true,
            hasStrongSignal = false,
        )

        val isConnected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

        var hasWeakSignal = false
        var hasStrongSignal = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rssi = caps.signalStrength
            if (rssi != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) {
                when {
                    isWifi -> {
                        hasWeakSignal = rssi <= WIFI_WEAK_RSSI_DBM
                        hasStrongSignal = rssi >= WIFI_STRONG_RSSI_DBM
                    }
                    isCellular -> {
                        hasWeakSignal = rssi <= CELLULAR_WEAK_RSSI_DBM
                        hasStrongSignal = rssi >= CELLULAR_STRONG_RSSI_DBM
                    }
                }
            }
        }

        return NetworkSnapshot(
            isConnected = isConnected,
            isValidated = isValidated,
            downstreamKbps = downstreamKbps,
            hasWeakSignal = hasWeakSignal,
            hasStrongSignal = hasStrongSignal,
        )
    }

    companion object {
        private const val EVALUATE_INTERVAL_MS = 2_000L
        private const val LONG_REBUFFER_MS = 2_200L
        private const val REBUFFER_WINDOW_MS = 30_000L
        private const val MIN_UPSHIFT_COOLDOWN_MS = 8_000L
        private const val HD_RECOVERY_HOLD_MS = 10_000L
        private const val HD_RECOVERY_LINK_HOLD_MS = 12_000L

        // Drop to SD only when genuinely slow/weak; fair or good stays in HD
        private const val LOW_BITRATE_THRESHOLD_BPS = 2_000_000L // < 2.0 Mbps
        private const val HD_RECOVERY_BITRATE_BPS = 3_200_000L   // >= 3.2 Mbps
        private const val LOW_LINK_DOWNSTREAM_KBPS = 1_800       // < 1.8 Mbps carrier hint
        private const val HD_RECOVERY_LINK_KBPS = 5_000          // >= 5.0 Mbps carrier hint

        private const val WIFI_WEAK_RSSI_DBM = -80
        private const val WIFI_STRONG_RSSI_DBM = -72
        private const val CELLULAR_WEAK_RSSI_DBM = -110
        private const val CELLULAR_STRONG_RSSI_DBM = -95
    }
}
