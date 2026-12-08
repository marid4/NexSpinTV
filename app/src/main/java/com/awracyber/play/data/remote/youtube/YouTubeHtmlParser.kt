package com.awracyber.play.data.remote.youtube

import com.awracyber.play.data.remote.youtube.dto.YouTubeVideoDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import javax.inject.Inject

class YouTubeHtmlParser @Inject constructor(
    private val json: Json
) {
    fun parseMusicItemsFromJson(jsonText: String, defaultCategory: String): List<YouTubeVideoDto> {
        val root = runCatching { json.parseToJsonElement(jsonText) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<YouTubeVideoDto>()
        val seenIds = mutableSetOf<String>()
        collectMusicRenderers(root, defaultCategory, seenIds, results)
        return results
    }

    private fun collectMusicRenderers(
        element: JsonElement,
        currentShelfTitle: String,
        seenIds: MutableSet<String>,
        out: MutableList<YouTubeVideoDto>
    ) {
        if (out.size >= 1000) return
        when (element) {
            is JsonObject -> {
                // Capture real YouTube Music shelf title if present
                val shelfTitle = element["musicCarouselShelfRenderer"]?.jsonObject
                    ?.get("header")?.jsonObject
                    ?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
                    ?.get("title")?.let { extractText(it) }
                    ?: element["musicShelfRenderer"]?.jsonObject
                        ?.get("title")?.let { extractText(it) }
                    ?: currentShelfTitle

                element["musicResponsiveListItemRenderer"]?.jsonObject?.let { r ->
                    parseMusicResponsiveRenderer(r, shelfTitle)?.let { dto ->
                        if (seenIds.add(dto.videoId)) out.add(dto)
                    }
                }
                element["musicTwoRowItemRenderer"]?.jsonObject?.let { r ->
                    parseMusicTwoRowRenderer(r, shelfTitle)?.let { dto ->
                        if (seenIds.add(dto.videoId)) out.add(dto)
                    }
                }
                for ((_, value) in element) {
                    collectMusicRenderers(value, shelfTitle, seenIds, out)
                }
            }
            is JsonArray -> {
                for (item in element) {
                    collectMusicRenderers(item, currentShelfTitle, seenIds, out)
                }
            }
            else -> Unit
        }
    }

    private fun parseMusicResponsiveRenderer(obj: JsonObject, category: String): YouTubeVideoDto? {
        val watchEp = obj["overlay"]?.jsonObject
            ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("musicPlayButtonRenderer")?.jsonObject
            ?.get("playNavigationEndpoint")?.jsonObject
            ?.get("watchEndpoint")?.jsonObject

        val videoId = obj["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.content
            ?: watchEp?.get("videoId")?.jsonPrimitive?.content

        val playlistId = watchEp?.get("playlistId")?.jsonPrimitive?.content
            ?: obj["navigationEndpoint"]?.jsonObject?.get("watchPlaylistEndpoint")?.jsonObject?.get("playlistId")?.jsonPrimitive?.content
            ?: obj["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.content
                ?.takeIf { it.startsWith("VL") || it.startsWith("RD") || it.startsWith("MPRE") }

        val resolvedId = videoId ?: playlistId?.let { "pl_$it" } ?: return null

        val flexCols = obj["flexColumns"]?.jsonArray ?: return null
        val title = flexCols.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.let { extractText(it) } ?: return null
        if (isUnavailableTitle(title)) return null

        val subtitle = flexCols.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.let { extractText(it) } ?: "YouTube Music"

        val thumb = obj["thumbnail"]?.jsonObject
            ?.get("musicThumbnailRenderer")?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content
            ?: if (videoId != null) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else ""

        return YouTubeVideoDto(
            videoId = resolvedId,
            title = title,
            channelName = subtitle,
            durationText = if (videoId == null) "PLAYLIST" else "AUDIO",
            durationMs = 0L,
            thumbnailUrl = thumb,
            viewCountText = if (videoId == null) "Playlist / Mix" else "YouTube Music",
            category = category
        )
    }

    private fun parseMusicTwoRowRenderer(obj: JsonObject, category: String): YouTubeVideoDto? {
        val nav = obj["navigationEndpoint"]?.jsonObject
        val overlayWatch = obj["thumbnailOverlay"]?.jsonObject
            ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("musicPlayButtonRenderer")?.jsonObject
            ?.get("playNavigationEndpoint")?.jsonObject

        val videoId = nav?.get("watchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.content
            ?: overlayWatch?.get("watchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.content

        val playlistId = nav?.get("watchPlaylistEndpoint")?.jsonObject?.get("playlistId")?.jsonPrimitive?.content
            ?: overlayWatch?.get("watchPlaylistEndpoint")?.jsonObject?.get("playlistId")?.jsonPrimitive?.content
            ?: nav?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.content
                ?.takeIf { it.startsWith("VL") || it.startsWith("RD") || it.startsWith("PL") || it.startsWith("OLAK") || it.startsWith("MPRE") }

        val resolvedId = videoId ?: playlistId?.let { "pl_$it" } ?: return null

        val title = extractText(obj["title"]) ?: return null
        if (isUnavailableTitle(title)) return null

        val subtitle = extractText(obj["subtitle"]) ?: if (videoId == null) "Playlist & Mix" else "YouTube Music"
        val thumb = obj["thumbnailRenderer"]?.jsonObject
            ?.get("musicThumbnailRenderer")?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content
            ?: if (videoId != null) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else ""

        return YouTubeVideoDto(
            videoId = resolvedId,
            title = title,
            channelName = subtitle,
            durationText = if (videoId == null) "MIX / PL" else "MUSIC",
            durationMs = 0L,
            thumbnailUrl = thumb,
            viewCountText = if (videoId == null) "Playlist / Mix" else "YouTube Music",
            category = category
        )
    }

    fun parseVideosFromJson(jsonText: String, category: String): List<YouTubeVideoDto> {
        val root = runCatching { json.parseToJsonElement(jsonText) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<YouTubeVideoDto>()
        val seenIds = mutableSetOf<String>()
        collectVideoRenderers(root, category, seenIds, results)
        return results
    }

    fun extractContinuationToken(htmlOrJson: String): String? {
        val cmdRegex = Regex(""""continuationCommand"\s*:\s*\{[^}]*"token"\s*:\s*"([^"]{16,})"""")
        cmdRegex.find(htmlOrJson)?.groupValues?.getOrNull(1)?.let { return it }
        val fallbackRegex = Regex(""""token"\s*:\s*"([A-Za-z0-9_=-]{24,})"""")
        return fallbackRegex.find(htmlOrJson)?.groupValues?.getOrNull(1)
    }

    fun parseVideosFromHtml(html: String, category: String): List<YouTubeVideoDto> {
        val initialDataJson = extractYtInitialData(html) ?: return emptyList()
        val root = runCatching { json.parseToJsonElement(initialDataJson) }.getOrNull() ?: return emptyList()
        val results = mutableListOf<YouTubeVideoDto>()
        val seenIds = mutableSetOf<String>()
        collectVideoRenderers(root, category, seenIds, results)
        return results
    }

    private fun extractYtInitialData(html: String): String? {
        val doc = Jsoup.parse(html)
        for (script in doc.select("script")) {
            val data = script.data()
            val marker = "var ytInitialData = "
            val idx = data.indexOf(marker)
            if (idx != -1) {
                val start = idx + marker.length
                val end = data.indexOf(";</script>", start).let {
                    if (it == -1) data.lastIndexOf(";") else it
                }
                if (end > start) {
                    return data.substring(start, end).trim()
                }
            }
            val altMarker = "window[\"ytInitialData\"] = "
            val altIdx = data.indexOf(altMarker)
            if (altIdx != -1) {
                val start = altIdx + altMarker.length
                val end = data.lastIndexOf(";")
                if (end > start) {
                    return data.substring(start, end).trim()
                }
            }
        }
        return null
    }

    private fun collectVideoRenderers(
        element: JsonElement,
        category: String,
        seenIds: MutableSet<String>,
        out: MutableList<YouTubeVideoDto>
    ) {
        if (out.size >= 1000) return
        when (element) {
            is JsonObject -> {
                val renderer = element["videoRenderer"]?.jsonObject
                    ?: element["gridVideoRenderer"]?.jsonObject
                    ?: element["compactVideoRenderer"]?.jsonObject
                    ?: element["playlistVideoRenderer"]?.jsonObject
                    ?: element["playlistPanelVideoRenderer"]?.jsonObject
                if (renderer != null) {
                    parseRenderer(renderer, category)?.let { dto ->
                        if (seenIds.add(dto.videoId)) {
                            out.add(dto)
                        }
                    }
                }
                val mixRenderer = element["radioRenderer"]?.jsonObject
                    ?: element["compactRadioRenderer"]?.jsonObject
                    ?: element["playlistRenderer"]?.jsonObject
                    ?: element["gridPlaylistRenderer"]?.jsonObject
                if (mixRenderer != null) {
                    val isMix = element.containsKey("radioRenderer") || element.containsKey("compactRadioRenderer")
                    parseRadioOrPlaylistRenderer(mixRenderer, category, isMix)?.let { dto ->
                        if (seenIds.add(dto.videoId)) {
                            out.add(dto)
                        }
                    }
                }
                for ((_, value) in element) {
                    collectVideoRenderers(value, category, seenIds, out)
                }
            }
            is JsonArray -> {
                for (item in element) {
                    collectVideoRenderers(item, category, seenIds, out)
                }
            }
            else -> Unit
        }
    }

    private fun parseRenderer(obj: JsonObject, category: String): YouTubeVideoDto? {
        val videoId = obj["videoId"]?.jsonPrimitive?.content ?: return null
        val title = extractText(obj["title"]) ?: return null
        if (isUnavailableTitle(title)) return null

        val channel = extractText(obj["ownerText"])
            ?: extractText(obj["longBylineText"])
            ?: extractText(obj["shortBylineText"])
            ?: "YouTube Creator"
        val durationText = extractText(obj["lengthText"]) ?: "LIVE"
        val viewCountText = extractText(obj["shortViewCountText"])
            ?: extractText(obj["viewCountText"])
            ?: "Public"
        val thumbUrl = obj["thumbnail"]?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return YouTubeVideoDto(
            videoId = videoId,
            title = title,
            channelName = channel,
            durationText = durationText,
            durationMs = parseDurationMs(durationText),
            thumbnailUrl = thumbUrl,
            viewCountText = viewCountText,
            category = category
        )
    }

    private fun isUnavailableTitle(title: String): Boolean {
        val t = title.trim().lowercase()
        return t == "[deleted video]" || t == "[private video]" || t.contains("video unavailable")
    }

    private fun extractText(element: JsonElement?): String? {
        if (element == null || element !is JsonObject) return null
        element["simpleText"]?.jsonPrimitive?.content?.let { return it }
        val runs = element["runs"]?.jsonArray ?: return null
        return runs.joinToString("") { run ->
            run.jsonObject["text"]?.jsonPrimitive?.content.orEmpty()
        }.ifBlank { null }
    }

    private fun parseDurationMs(text: String): Long {
        if (text.equals("LIVE", ignoreCase = true)) return 0L
        val parts = text.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun parseRadioOrPlaylistRenderer(obj: JsonObject, category: String, isMix: Boolean): YouTubeVideoDto? {
        val playlistId = obj["playlistId"]?.jsonPrimitive?.content ?: return null
        val title = extractText(obj["title"]) ?: return null
        if (isUnavailableTitle(title)) return null
        val subtitle = extractText(obj["longBylineText"])
            ?: extractText(obj["shortBylineText"])
            ?: if (isMix) "Mix YouTube" else "Playlist YouTube"
        val thumb = obj["thumbnail"]?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content
            ?: obj["thumbnails"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("thumbnails")?.jsonArray
                ?.lastOrNull()?.jsonObject
                ?.get("url")?.jsonPrimitive?.content
            ?: ""
        return YouTubeVideoDto(
            videoId = "pl_$playlistId",
            title = title,
            channelName = subtitle,
            durationText = if (isMix || title.contains("Mix", ignoreCase = true)) "Mix" else "Playlist",
            durationMs = 0L,
            thumbnailUrl = thumb,
            viewCountText = if (isMix) "Mix Video" else "Playlist",
            category = category
        )
    }

}