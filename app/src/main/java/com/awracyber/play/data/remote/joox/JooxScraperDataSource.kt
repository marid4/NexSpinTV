package com.awracyber.play.data.remote.joox

import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JooxScraperDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val prefs: UserPreferencesDataStore
) : JooxDataSource {

    override suspend fun getIndonesiaCharts(): List<MediaItem> = withContext(Dispatchers.IO) {
        val cookie = prefs.settingsFlow.first().let { if (it.jooxLoggedIn) it.jooxCookie else "" }

        // 1. JOOX Indonesia Discover + Charts (country=id, lang=id)
        val discoverItems = scrapeJooxCharts("https://api-jooxtt.sanook.com/openjoox/v2/discover?country=id&lang=id", cookie)
        val chartItems = scrapeJooxCharts("https://api-jooxtt.sanook.com/openjoox/v2/charts?country=id&lang=id", cookie)
        val dangdutItems = searchItunesIndonesia("orkes dangdut koplo indonesia hits", "Orkes Dangdut")
        val recentItems = searchItunesIndonesia("lagu rilis terbaru indonesia 2025 2026", "Rilis Terbaru")
        val baseItems = (discoverItems + chartItems).distinctBy { it.id }
            .ifEmpty { scrapeJooxWeb("https://www.joox.com/id", cookie) }
            .ifEmpty { searchItunesIndonesia("lagu indonesia populer hits", "JOOX Indonesia") }

        val jooxItems = (baseItems + recentItems + dangdutItems).distinctBy { it.id }
        jooxItems.ifEmpty { JooxMockData.indonesiaCharts }
    }

    override suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val cookie = prefs.settingsFlow.first().let { if (it.jooxLoggedIn) it.jooxCookie else "" }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")

        val jooxResults = scrapeJooxSearch(
            "https://api-jooxtt.sanook.com/openjoox/v2/search?country=id&lang=id&key=$encoded",
            cookie
        ).ifEmpty { searchItunesIndonesia(query) }

        jooxResults.ifEmpty { JooxMockData.indonesiaCharts }
    }

    override suspend fun getVideos(): List<MediaItem> = withContext(Dispatchers.IO) {
        val cookie = prefs.settingsFlow.first().let { if (it.jooxLoggedIn) it.jooxCookie else "" }
        val encoded = URLEncoder.encode("lagu indonesia official music video", "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=musicVideo&country=ID&limit=50"
        val mvItems = runCatching {
            val builder = Request.Builder().url(url).header("User-Agent", "NexSpin/1.0")
            if (cookie.isNotBlank()) builder.header("Cookie", cookie)
            okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val results = root["results"]?.jsonArray ?: return@use emptyList()
                results.mapNotNull { el ->
                    val obj = el.jsonObject
                    val trackId = obj["trackId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["trackName"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artist = obj["artistName"]?.jsonPrimitive?.content ?: "Artis Indonesia"
                    val durationMs = obj["trackTimeMillis"]?.jsonPrimitive?.longOrNull ?: 0L
                    val thumb = obj["artworkUrl100"]?.jsonPrimitive?.content?.replace("100x100", "600x600")
                    MediaItem(
                        id = "jx_mv_$trackId",
                        title = title,
                        artistOrChannel = artist,
                        durationMs = durationMs,
                        durationText = TimeFormatters.formatDuration(durationMs),
                        thumbnailUrl = thumb,
                        mediaUri = "joox_query://$artist $title official music video",
                        isVideo = true,
                        isRemote = true,
                        category = "JOOX Video"
                    )
                }
            }
        }.getOrElse { emptyList() }

        mvItems.ifEmpty {
            JooxMockData.indonesiaCharts.map {
                it.copy(
                    id = "mv_${it.id}",
                    isVideo = true,
                    mediaUri = it.mediaUri.replace("official audio", "official music video"),
                    category = "JOOX Video"
                )
            }
        }
    }

    private fun scrapeJooxCharts(url: String, cookie: String): List<MediaItem> {
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
                .header("Referer", "https://www.joox.com/id")
            if (cookie.isNotBlank()) builder.header("Cookie", cookie)

            okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                val root = json.parseToJsonElement(body)
                val out = mutableListOf<MediaItem>()
                val seen = mutableSetOf<String>()
                collectJooxTracks(root, seen, out, "JOOX Indonesia")
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun scrapeJooxSearch(url: String, cookie: String): List<MediaItem> {
        return scrapeJooxCharts(url, cookie)
    }

    private fun scrapeJooxWeb(url: String, cookie: String): List<MediaItem> {
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                .header("Accept-Language", "id-ID,id;q=0.9")
            if (cookie.isNotBlank()) builder.header("Cookie", cookie)

            okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = resp.body?.string().orEmpty()
                val marker = "__NEXT_DATA__"
                val idx = html.indexOf(marker)
                if (idx == -1) return emptyList()
                val start = html.indexOf(">", idx) + 1
                val end = html.indexOf("</script>", start)
                if (start <= 0 || end <= start) return emptyList()
                val root = json.parseToJsonElement(html.substring(start, end))
                val out = mutableListOf<MediaItem>()
                val seen = mutableSetOf<String>()
                collectJooxTracks(root, seen, out, "JOOX Indonesia")
                out
            }
        }.getOrElse { emptyList() }
    }

    private fun searchItunesIndonesia(query: String, category: String = "JOOX Indonesia"): List<MediaItem> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&country=ID&limit=100"
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "AwraCyberPlay/1.0").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val results = root["results"]?.jsonArray ?: return@use emptyList()
                results.mapNotNull { el ->
                    val obj = el.jsonObject
                    val trackId = obj["trackId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["trackName"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artist = obj["artistName"]?.jsonPrimitive?.content ?: "Artis Indonesia"
                    val durationMs = obj["trackTimeMillis"]?.jsonPrimitive?.longOrNull ?: 0L
                    val thumb = obj["artworkUrl100"]?.jsonPrimitive?.content?.replace("100x100", "500x500")
                    MediaItem(
                        id = "jx_id_$trackId",
                        title = title,
                        artistOrChannel = artist,
                        durationMs = durationMs,
                        durationText = TimeFormatters.formatDuration(durationMs),
                        thumbnailUrl = thumb,
                        mediaUri = "joox_query://$artist $title official audio",
                        isVideo = false,
                        isRemote = true,
                        category = category
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun collectJooxTracks(
        element: JsonElement,
        seen: MutableSet<String>,
        out: MutableList<MediaItem>,
        category: String
    ) {
        when (element) {
            is JsonObject -> {
                val id = element["id"]?.jsonPrimitive?.content
                    ?: element["songid"]?.jsonPrimitive?.content
                val name = element["name"]?.jsonPrimitive?.content
                    ?: element["song_name"]?.jsonPrimitive?.content
                val artist = element["artist_list"]?.jsonArray?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.content
                    ?: element["singer_name"]?.jsonPrimitive?.content
                if (!id.isNullOrBlank() && !name.isNullOrBlank() && !artist.isNullOrBlank()) {
                    val durSec = element["play_duration"]?.jsonPrimitive?.longOrNull ?: 0L
                    val durMs = durSec * 1000L
                    val cover = element["images"]?.jsonArray?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content
                        ?: element["album_pic"]?.jsonPrimitive?.content
                    if (seen.add(id)) {
                        out.add(
                            MediaItem(
                                id = "jx_$id",
                                title = name,
                                artistOrChannel = artist,
                                durationMs = durMs,
                                durationText = TimeFormatters.formatDuration(durMs),
                                thumbnailUrl = cover,
                                mediaUri = "joox_query://$artist $name official audio",
                                isVideo = false,
                                isRemote = true,
                                category = category
                            )
                        )
                    }
                }
                for ((_, v) in element) {
                    collectJooxTracks(v, seen, out, category)
                }
            }
            is JsonArray -> {
                for (item in element) {
                    collectJooxTracks(item, seen, out, category)
                }
            }
            else -> Unit
        }
    }
}
