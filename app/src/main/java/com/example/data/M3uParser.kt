package com.example.data

import com.example.model.ChannelCategory
import com.example.model.TvChannel
import java.util.Locale

object M3uParser {

    private val tvgIdRegex = Regex("""tvg-id="([^"]*)"""")
    private val tvgLogoRegex = Regex("""tvg-logo="([^"]*)"""")
    private val groupTitleRegex = Regex("""group-title="([^"]*)"""")
    private val referrerRegex = Regex("""http-referrer="([^"]*)"""")
    private val userAgentRegex = Regex("""http-user-agent="([^"]*)"""")
    private val resolutionRegex = Regex("""\((\d{3,4}[pi])\)""", RegexOption.IGNORE_CASE)

    fun parse(content: String, startingNumber: Int = 1, isCustom: Boolean = false): List<TvChannel> {
        val result = mutableListOf<TvChannel>()
        val lines = content.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        var pendingMeta: PendingMeta? = null
        var nextNumber = startingNumber

        for (line in lines) {
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val rawTitle = line.substringAfterLast(',').trim()
                    val is24x7 = !rawTitle.contains("[Not 24/7]", ignoreCase = true)
                    val resolution = resolutionRegex.find(rawTitle)?.groupValues?.getOrNull(1) ?: "HD"
                    val cleanName = rawTitle
                        .replace(Regex("""\[.*?]"""), "")
                        .replace(Regex("""\(\d{3,4}[pi]\)""", RegexOption.IGNORE_CASE), "")
                        .replace("(Costa Rica)", "")
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                        .ifEmpty { "Canal CR $nextNumber" }

                    val tvgId = tvgIdRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    val logo = tvgLogoRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    val group = groupTitleRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    val ref = referrerRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    val ua = userAgentRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()

                    pendingMeta = PendingMeta(
                        id = tvgId.ifBlank { slugify(cleanName) },
                        name = cleanName,
                        logoUrl = logo,
                        group = group,
                        quality = resolution.uppercase(Locale.ROOT),
                        referrer = ref,
                        userAgent = ua,
                        is24x7 = is24x7,
                    )
                }

                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
                    val value = line.substringAfter('=').trim()
                    if (value.isNotEmpty()) {
                        pendingMeta = pendingMeta?.copy(referrer = value)
                    }
                }

                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    val value = line.substringAfter('=').trim()
                    if (value.isNotEmpty()) {
                        pendingMeta = pendingMeta?.copy(userAgent = value)
                    }
                }

                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) -> {
                    val meta = pendingMeta
                    if (meta != null) {
                        val category = if (isCustom) {
                            ChannelCategory.CUSTOM
                        } else {
                            ChannelCategory.fromM3uGroup(meta.group, meta.name)
                        }
                        result.add(
                            TvChannel(
                                id = meta.id.ifBlank { "${slugify(meta.name)}_$nextNumber" },
                                number = nextNumber++,
                                name = meta.name,
                                streamUrl = line,
                                logoUrl = meta.logoUrl,
                                category = category,
                                quality = meta.quality,
                                description = buildDescription(meta.name, category, meta.quality, isCustom),
                                referrer = meta.referrer,
                                userAgent = meta.userAgent,
                                isCustom = isCustom,
                                is24x7 = meta.is24x7,
                            )
                        )
                        pendingMeta = null
                    }
                }
            }
        }

        return result.distinctBy { it.streamUrl }
    }

    private fun buildDescription(
        name: String,
        category: ChannelCategory,
        quality: String,
        isCustom: Boolean,
    ): String = if (isCustom) {
        "Señal personalizada • $quality • Reproducción directa HLS"
    } else {
        "$name • ${category.labelEs} de Costa Rica en señal $quality"
    }

    private fun slugify(input: String): String = input
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')

    private data class PendingMeta(
        val id: String,
        val name: String,
        val logoUrl: String,
        val group: String,
        val quality: String,
        val referrer: String,
        val userAgent: String,
        val is24x7: Boolean,
    )
}
