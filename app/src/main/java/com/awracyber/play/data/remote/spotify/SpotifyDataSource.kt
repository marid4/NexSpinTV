package com.awracyber.play.data.remote.spotify

import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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
class SpotifyDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val prefs: UserPreferencesDataStore
) {
    suspend fun getHomeDashboard(): List<MediaItem> = withContext(Dispatchers.IO) {
        val merged = LinkedHashMap<String, MediaItem>()
        coroutineScope {
            val jobs = listOf(
                async { fetchItunesFallback("mix radio lagu hits indonesia", "Popular Radio", 18) },
                async { fetchItunesFallback("top hits indonesia populer", "Charts", 24) },
                async { fetchItunesFallback("album single populer indonesia 2025 2026", "Popular Albums and Singles", 18) },
                async { fetchItunesFallback("tulus mahalini bernadya hindia sheila on 7", "Popular Artists", 18) },
                async { fetchItunesFallback("akustik santai pop indonesia", "Made For You", 18) },
                async { fetchItunesFallback("lagu rilis terbaru indonesia", "New Releases For You", 18) }
            )
            jobs.awaitAll().flatten().forEach { item ->
                val catItem = item.copy(id = "sp_${item.category.hashCode()}_${item.id}")
                merged.putIfAbsent(catItem.id, catItem)
            }
        }
        merged.values.toList().ifEmpty { defaultSpotifyTracks() }
    }

    suspend fun getHomeFeed(query: String? = null): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val cookie = if (settings.spotifyLoggedIn) settings.spotifyCookie else ""
        val targetQuery = query?.takeIf { it.isNotBlank() } ?: "top hits indonesia spotify viral"

        val webTracks = if (cookie.isNotBlank()) {
            fetchSpotifyWebCatalog(targetQuery, cookie)
        } else {
            emptyList()
        }
        if (webTracks.isNotEmpty()) return@withContext webTracks

        val chartTracks = fetchItunesFallback(targetQuery, "Spotify Indonesia")
        chartTracks.ifEmpty { defaultSpotifyTracks() }
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val cookie = if (settings.spotifyLoggedIn) settings.spotifyCookie else ""
        val webTracks = if (cookie.isNotBlank()) {
            fetchSpotifyWebCatalog(query, cookie)
        } else {
            emptyList()
        }
        if (webTracks.isNotEmpty()) return@withContext webTracks

        fetchItunesFallback(query, "Spotify Search").ifEmpty { defaultSpotifyTracks() }
    }

    private fun fetchSpotifyWebCatalog(query: String, cookie: String): List<MediaItem> {
        return runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val req = Request.Builder()
                .url("https://open.spotify.com/search/$encoded")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Cookie", cookie)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val html = resp.body?.string().orEmpty()
                val titleMatches = Regex(""""name":"([^"]{2,90})","track_number"""").findAll(html).take(30).toList()
                if (titleMatches.isEmpty()) return emptyList()
                titleMatches.mapIndexed { idx, m ->
                    val title = m.groupValues[1]
                    MediaItem(
                        id = "sp_web_${idx}_${title.hashCode()}",
                        title = title,
                        artistOrChannel = "Spotify",
                        durationMs = 210_000L,
                        durationText = "3:30",
                        thumbnailUrl = null,
                        mediaUri = "spotify_query://$title official audio",
                        isVideo = false,
                        isRemote = true,
                        category = "Spotify"
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun fetchItunesFallback(query: String, category: String, limit: Int = 60): List<MediaItem> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "https://itunes.apple.com/search?term=$encoded&media=music&country=ID&limit=$limit"
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "NexSpin/1.0").build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val results = root["results"]?.jsonArray ?: return@use emptyList()
                results.mapNotNull { el ->
                    val obj = el.jsonObject
                    val trackId = obj["trackId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["trackName"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artist = obj["artistName"]?.jsonPrimitive?.content ?: "Artis Spotify"
                    val durationMs = obj["trackTimeMillis"]?.jsonPrimitive?.longOrNull ?: 0L
                    val thumb = obj["artworkUrl100"]?.jsonPrimitive?.content?.replace("100x100", "500x500")
                    MediaItem(
                        id = "sp_id_$trackId",
                        title = title,
                        artistOrChannel = artist,
                        durationMs = durationMs,
                        durationText = TimeFormatters.formatDuration(durationMs),
                        thumbnailUrl = thumb,
                        mediaUri = "spotify_query://$artist $title official audio",
                        isVideo = false,
                        isRemote = true,
                        category = category
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun defaultSpotifyTracks(): List<MediaItem> = listOf(
        MediaItem("sp_1", "Sial", "Mahalini", 243000L, "4:03", null, "spotify_query://Mahalini Sial official audio", false, true, category = "Spotify Indonesia"),
        MediaItem("sp_2", "Komang", "Raim Laode", 222000L, "3:42", null, "spotify_query://Raim Laode Komang official audio", false, true, category = "Spotify Indonesia"),
        MediaItem("sp_3", "Gala Bunga Matahari", "Sal Priadi", 248000L, "4:08", null, "spotify_query://Sal Priadi Gala Bunga Matahari official audio", false, true, category = "Spotify Indonesia"),
        MediaItem("sp_4", "Untungnya, Hidup Harus Tetap Berjalan", "Bernadya", 182000L, "3:02", null, "spotify_query://Bernadya Untungnya Hidup Harus Tetap Berjalan official audio", false, true, category = "Spotify Indonesia")
    )
}
