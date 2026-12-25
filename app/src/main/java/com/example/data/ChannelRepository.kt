package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ChannelCategory
import com.example.model.TvChannel
import com.example.model.VideoScaleMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val Context.ticoDataStore: DataStore<Preferences> by preferencesDataStore(name = "ticotv_prefs")

data class UserPrefs(
    val favoriteIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
    val customChannels: List<TvChannel> = emptyList(),
    val scaleMode: VideoScaleMode = VideoScaleMode.FIT,
    val autoRetry: Boolean = true,
    val hdOnly: Boolean = false,
)

class ChannelRepository(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private object Keys {
        val FAVORITES = stringSetPreferencesKey("favorite_channel_ids")
        val RECENTS = stringPreferencesKey("recent_channel_ids_csv")
        val CUSTOM_CHANNELS = stringPreferencesKey("custom_channels_json")
        val SCALE_MODE = stringPreferencesKey("video_scale_mode")
        val AUTO_RETRY = booleanPreferencesKey("auto_retry_enabled")
        val HD_ONLY = booleanPreferencesKey("hd_only_filter")
    }

    val userPrefs: Flow<UserPrefs> = context.ticoDataStore.data.map { prefs ->
        val favorites = prefs[Keys.FAVORITES].orEmpty()
        val recents = prefs[Keys.RECENTS].orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val customJson = prefs[Keys.CUSTOM_CHANNELS].orEmpty()
        val scaleName = prefs[Keys.SCALE_MODE] ?: VideoScaleMode.FIT.name
        val scaleMode = runCatching { VideoScaleMode.valueOf(scaleName) }.getOrDefault(VideoScaleMode.FIT)

        UserPrefs(
            favoriteIds = favorites,
            recentIds = recents,
            customChannels = decodeCustomChannels(customJson),
            scaleMode = scaleMode,
            autoRetry = prefs[Keys.AUTO_RETRY] ?: true,
            hdOnly = prefs[Keys.HD_ONLY] ?: false,
        )
    }

    fun getSeedChannels(): List<TvChannel> = CostaRicaSeedChannels.defaultChannels

    /**
     * Fetches the live public Costa Rica M3U catalog and merges it with verified seeds.
     * Verified seed channels keep their curated ordering, descriptions, and featured flags.
     */
    suspend fun refreshPublicCatalog(): Result<List<TvChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val publicBody = fetchText(CostaRicaSeedChannels.PUBLIC_CR_PLAYLIST_URL)
            val mirrorBody = runCatching {
                fetchText(CostaRicaSeedChannels.PUBLIC_CR_MIRRORS_URL)
            }.getOrDefault("")

            val parsed = M3uParser.parse(publicBody, startingNumber = 100, isCustom = false)
            if (parsed.isEmpty()) error("Lista vacía")

            val mirrorEntries = if (mirrorBody.isNotBlank()) {
                M3uParser.parse(mirrorBody, startingNumber = 300, isCustom = false)
            } else {
                emptyList()
            }

            // Collect alternate mirror URLs grouped by lowercase tvg-id
            val mirrorsById = mutableMapOf<String, MutableList<String>>()
            for (m in mirrorEntries) {
                val key = m.id.lowercase()
                mirrorsById.getOrPut(key) { mutableListOf() }.add(m.streamUrl.trim())
            }

            val seeds = CostaRicaSeedChannels.defaultChannels
            val seedById = seeds.associateBy { it.id.lowercase() }
            val merged = seeds.map { seed ->
                val discovered = mirrorsById[seed.id.lowercase()].orEmpty()
                val combinedFallbacks = (seed.fallbackUrls + discovered)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != seed.streamUrl.trim() && !isKnownDeadHost(it) }
                    .distinct()
                seed.copy(fallbackUrls = combinedFallbacks)
            }.toMutableList()

            val knownIds = seeds.map { it.id.lowercase() }.toMutableSet()
            val knownUrls = seeds.flatMap { it.allStreamUrls }.toMutableSet()
            var nextNum = 70

            for (ch in parsed) {
                val key = ch.id.lowercase()
                if (seedById.containsKey(key) || !knownIds.add(key)) continue
                if (ch.streamUrl.trim() in knownUrls) continue

                val discovered = mirrorsById[key].orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it != ch.streamUrl.trim() && !isKnownDeadHost(it) }
                    .distinct()

                merged.add(
                    ch.copy(
                        number = nextNum++,
                        fallbackUrls = discovered,
                    )
                )
                knownUrls.add(ch.streamUrl.trim())
            }
            merged
        }
    }

    private fun isKnownDeadHost(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("mediatiquestream.com") ||
            lower.contains("d2hha8xu9trvi8.cloudfront.net") ||
            lower.contains("d3bgcstab9qhdz.cloudfront.net") ||
            lower.contains("lbgo.bozztv.com") ||
            lower.contains("live-stream.iblups.com") ||
            lower.contains("5d16127744872.streamlock.net")
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "VLC/3.0.20")
            .build()
        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
    }

    suspend fun importPlaylistFromUrl(url: String): Result<List<TvChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                "Usa un enlace que empiece con http:// o https://"
            }
            val lower = trimmed.lowercase()
            if (lower.contains(".m3u8") || lower.contains("/live/") && !lower.endsWith(".m3u")) {
                // Single stream URL
                val ch = TvChannel(
                    id = "custom_${System.currentTimeMillis()}",
                    number = 500,
                    name = "Canal Personalizado",
                    streamUrl = trimmed,
                    category = ChannelCategory.CUSTOM,
                    quality = "HD",
                    description = "Señal personalizada • Reproducción directa HLS",
                    isCustom = true,
                )
                return@runCatching listOf(ch)
            }

            val request = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "VLC/3.0.20")
                .build()

            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("Error de red (HTTP ${response.code})")
                response.body?.string().orEmpty()
            }

            val parsed = M3uParser.parse(body, startingNumber = 500, isCustom = true)
            if (parsed.isEmpty()) error("No se encontraron canales válidos en esa lista")
            parsed
        }
    }

    suspend fun toggleFavorite(channelId: String) {
        context.ticoDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITES].orEmpty().toMutableSet()
            if (!current.add(channelId)) {
                current.remove(channelId)
            }
            prefs[Keys.FAVORITES] = current
        }
    }

    suspend fun recordRecent(channelId: String) {
        context.ticoDataStore.edit { prefs ->
            val current = prefs[Keys.RECENTS].orEmpty()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != channelId }
            val updated = (listOf(channelId) + current).take(12)
            prefs[Keys.RECENTS] = updated.joinToString(",")
        }
    }

    suspend fun clearRecents() {
        context.ticoDataStore.edit { prefs ->
            prefs.remove(Keys.RECENTS)
        }
    }

    suspend fun addCustomChannels(newChannels: List<TvChannel>) {
        context.ticoDataStore.edit { prefs ->
            val existing = decodeCustomChannels(prefs[Keys.CUSTOM_CHANNELS].orEmpty()).toMutableList()
            val existingUrls = existing.map { it.streamUrl }.toMutableSet()
            var nextNum = (existing.maxOfOrNull { it.number } ?: 499) + 1
            for (ch in newChannels) {
                if (existingUrls.add(ch.streamUrl)) {
                    existing.add(ch.copy(number = nextNum++, isCustom = true, category = ChannelCategory.CUSTOM))
                }
            }
            prefs[Keys.CUSTOM_CHANNELS] = encodeCustomChannels(existing)
        }
    }

    suspend fun removeCustomChannel(channelId: String) {
        context.ticoDataStore.edit { prefs ->
            val remaining = decodeCustomChannels(prefs[Keys.CUSTOM_CHANNELS].orEmpty())
                .filterNot { it.id == channelId }
            prefs[Keys.CUSTOM_CHANNELS] = encodeCustomChannels(remaining)
        }
    }

    suspend fun setScaleMode(mode: VideoScaleMode) {
        context.ticoDataStore.edit { prefs ->
            prefs[Keys.SCALE_MODE] = mode.name
        }
    }

    suspend fun setAutoRetry(enabled: Boolean) {
        context.ticoDataStore.edit { prefs ->
            prefs[Keys.AUTO_RETRY] = enabled
        }
    }

    suspend fun setHdOnly(enabled: Boolean) {
        context.ticoDataStore.edit { prefs ->
            prefs[Keys.HD_ONLY] = enabled
        }
    }

    private fun encodeCustomChannels(channels: List<TvChannel>): String {
        val array = JSONArray()
        channels.forEach { ch ->
            array.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("number", ch.number)
                    put("name", ch.name)
                    put("streamUrl", ch.streamUrl)
                    put("logoUrl", ch.logoUrl)
                    put("quality", ch.quality)
                    put("referrer", ch.referrer)
                    put("userAgent", ch.userAgent)
                }
            )
        }
        return array.toString()
    }

    private fun decodeCustomChannels(json: String): List<TvChannel> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                val name = o.optString("name", "Canal Personalizado")
                val quality = o.optString("quality", "HD")
                TvChannel(
                    id = o.optString("id", "custom_$i"),
                    number = o.optInt("number", 500 + i),
                    name = name,
                    streamUrl = o.optString("streamUrl", ""),
                    logoUrl = o.optString("logoUrl", ""),
                    category = ChannelCategory.CUSTOM,
                    quality = quality,
                    description = "$name • Señal personalizada en $quality",
                    referrer = o.optString("referrer", ""),
                    userAgent = o.optString("userAgent", ""),
                    isCustom = true,
                )
            }.filter { it.streamUrl.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}
