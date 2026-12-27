package com.example.model

enum class ChannelCategory(val labelEs: String) {
    ALL("Todos"),
    GENERAL("Nacionales"),
    PERU("Perú"),
    SPORTS("Deportes"),
    ENTERTAINMENT("Entretenimiento"),
    MUSIC("Música"),
    NEWS("Noticias"),
    REGIONAL("Regionales"),
    KIDS("Infantil"),
    CULTURE("Cultura"),
    RELIGIOUS("Fe y Familia"),
    CUSTOM("Mis canales");

    companion object {
        fun fromM3uGroup(group: String, name: String): ChannelCategory {
            val g = group.lowercase()
            val n = name.lowercase()
            return when {
                g.contains("sport") || n.contains("futv") || n.contains("tdtv") || n.contains("sport") -> SPORTS
                g.contains("kid") || g.contains("animation") || n.contains("kids") -> KIDS
                g.contains("music") || n.contains("stereo") || n.contains("vm latino") ||
                    n.contains("iq channel") || n.contains("plancha") || n.contains("vintage") ||
                    n.contains("urbano") -> MUSIC
                g.contains("news") || n.contains("informativo") || n.contains("telesur") -> NEWS
                g.contains("culture") || g.contains("travel") || n.contains("ucr") -> CULTURE
                g.contains("religious") || n.contains("enlace") || n.contains("cristo") ||
                    n.contains("hope") || n.contains("impact") || n.contains("luz") ||
                    n.contains("san jose tv") || n.contains("extrema tv") -> RELIGIOUS
                g.contains("entertainment") || g.contains("classic") || n.contains("opa") ||
                    n.contains("colosal") || n.contains("xpertv") -> ENTERTAINMENT
                n.contains("sur") || n.contains("nicoya") || n.contains("limon") ||
                    n.contains("guatuso") || n.contains("coto brus") || n.contains("sarapiqui") ||
                    n.contains("san vito") || n.contains("garabito") || n.contains("zurqui") ||
                    n.contains("los santos") || n.contains("brunca") || n.contains("cartago") ||
                    n.contains("tvn 14") || n.contains("ticavision") -> REGIONAL
                else -> GENERAL
            }
        }
    }
}

data class TvChannel(
    val id: String,
    val number: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val category: ChannelCategory = ChannelCategory.GENERAL,
    val quality: String = "HD",
    val description: String = "",
    val referrer: String = "",
    val userAgent: String = "",
    val fallbackUrls: List<String> = emptyList(),
    val isFeatured: Boolean = false,
    val isVerified: Boolean = false,
    val isCustom: Boolean = false,
    val is24x7: Boolean = true,
) {
    val allStreamUrls: List<String>
        get() = (listOf(streamUrl) + fallbackUrls).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val isHd: Boolean
        get() = quality.contains("1080") || quality.contains("720") || quality.equals("HD", ignoreCase = true)

    val initials: String
        get() {
            val cleaned = name.replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").trim()
            val parts = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                parts.isEmpty() -> "TV"
                parts.size == 1 -> parts[0].take(3).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
}

enum class VideoScaleMode(val labelEs: String) {
    FIT("Ajustar"),
    FILL("Llenar"),
    ZOOM("Zoom"),
}

sealed interface PlaybackUiState {
    data object Idle : PlaybackUiState
    data object Connecting : PlaybackUiState
    data object Buffering : PlaybackUiState
    data class Playing(val videoWidth: Int = 0, val videoHeight: Int = 0) : PlaybackUiState
    data object Paused : PlaybackUiState
    data class Error(val message: String, val isRecoverable: Boolean = true) : PlaybackUiState
}

enum class AppTab {
    HOME,
    RADIO,
    CHANNELS,
    FAVORITES,
    MANAGE,
}

data class RadioStation(
    val id: String,
    val name: String,
    val frequency: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val accentHex: Long = 0xFF1D4ED8,
    val fallbackUrls: List<String> = emptyList(),
) {
    fun toTvChannel(): TvChannel = TvChannel(
        id = id,
        number = 0,
        name = name,
        streamUrl = streamUrl,
        logoUrl = logoUrl,
        category = ChannelCategory.MUSIC,
        quality = "AUDIO",
        description = "$name • Emisora en vivo de Costa Rica",
        fallbackUrls = fallbackUrls,
        isVerified = true,
    )
}
