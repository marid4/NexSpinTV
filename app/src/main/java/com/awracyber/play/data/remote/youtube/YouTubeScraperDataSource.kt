package com.awracyber.play.data.remote.youtube

import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.data.mapper.toDomain
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URLEncoder
import java.security.MessageDigest
import javax.inject.Inject

class YouTubeScraperDataSource @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val parser: YouTubeHtmlParser,
    private val prefs: UserPreferencesDataStore,
    private val json: Json
) : YouTubeDataSource {

    override suspend fun getTrending(): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()

        // 1. Official YouTube Data API v3 if API Key is provided in Settings
        if (settings.youtubeApiKey.isNotBlank()) {
            val apiItems = fetchOfficialApiTrending(settings.youtubeApiKey)
            if (apiItems.isNotEmpty()) return@withContext apiItems
        }

        val cookie = if (settings.youtubeLoggedIn) settings.youtubeCookie else ""
        val categoryLabel = if (cookie.isNotBlank()) "YouTube Music (Akun)" else "YouTube Music (Tamu)"

        // 2. YouTube Music Home (FEmusic_home for logged-in Google account, or FEmusic_explore for Guest)
        val browseId = "FEmusic_home"
        val ytmHome = fetchYouTubeMusicBrowse("FEmusic_home", categoryLabel, cookie)
        val ytmExplore = if (ytmHome.size < 25) fetchYouTubeMusicBrowse("FEmusic_explore", categoryLabel, cookie) else emptyList()
        val ytmItems = (ytmHome + ytmExplore).distinctBy { it.id }
            .ifEmpty {
                fetchAndParseHtml("https://www.youtube.com/feed/trending?bp=4gINGgt5dG1hX2NoYXJ0cw%3D%3D&gl=ID&hl=id", categoryLabel, cookie).first
            }

        ytmItems.ifEmpty { YouTubeMockData.trendingItems }
    }

    override suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()

        if (settings.youtubeApiKey.isNotBlank()) {
            val apiItems = fetchOfficialApiSearch(query, settings.youtubeApiKey)
            if (apiItems.isNotEmpty()) return@withContext apiItems
        }

        val cookie = if (settings.youtubeLoggedIn) settings.youtubeCookie else ""
        val encoded = URLEncoder.encode(query, "UTF-8")
        val primaryUrl = "https://www.youtube.com/results?search_query=$encoded&gl=ID&hl=id"
        val (page1, firstToken) = fetchAndParseHtml(primaryUrl, "Search ID", cookie)

        val allItems = LinkedHashMap<String, MediaItem>()
        page1.forEach { allItems[it.videoId ?: it.id] = it }

        var token = firstToken
        var pageCount = 0
        while (token != null && allItems.size < 500 && pageCount < 12) {
            val (nextItems, nextToken) = fetchContinuation(token, "Search ID", cookie)
            if (nextItems.isEmpty()) break
            nextItems.forEach { allItems.putIfAbsent(it.videoId ?: it.id, it) }
            token = nextToken
            pageCount++
        }

        if (allItems.size < 80) {
            val extraSuffixes = listOf("terbaru", "populer", "indonesia", "hari ini")
            for (suffix in extraSuffixes) {
                if (allItems.size >= 150) break
                val extraEncoded = URLEncoder.encode("$query $suffix", "UTF-8")
                val extraUrl = "https://www.youtube.com/results?search_query=$extraEncoded&gl=ID&hl=id"
                val (extraItems, extraToken) = fetchAndParseHtml(extraUrl, "Search ID", cookie)
                extraItems.forEach { allItems.putIfAbsent(it.videoId ?: it.id, it) }
                if (extraToken != null && allItems.size < 150) {
                    fetchContinuation(extraToken, "Search ID", cookie).first.forEach {
                        allItems.putIfAbsent(it.videoId ?: it.id, it)
                    }
                }
            }
        }

        val finalList = allItems.values.toList()
        finalList.ifEmpty { YouTubeMockData.searchMock(query) }
    }

    private fun fetchYouTubeMusicBrowse(browseId: String, category: String, cookie: String): List<MediaItem> {
        return runCatching {
            val payload = """
                {
                  "context": {
                    "client": {
                      "clientName": "WEB_REMIX",
                      "clientVersion": "1.20240724.01.00",
                      "hl": "id",
                      "gl": "ID"
                    }
                  },
                  "browseId": "$browseId"
                }
            """.trimIndent()
            val builder = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Origin", "https://music.youtube.com")
                .header("Referer", "https://music.youtube.com/")
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
                builder.header("X-Goog-AuthUser", "0")
                buildSapisidHash(cookie, "https://music.youtube.com")?.let { auth ->
                    builder.header("Authorization", auth)
                }
            }

            okHttpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                parser.parseMusicItemsFromJson(body, category).map { it.toDomain() }
            }
        }.getOrElse { emptyList() }
    }

    private fun buildSapisidHash(cookie: String, origin: String): String? {
        val sapisid = cookie.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
            ?.substringAfter("=")
            ?: return null
        val ts = System.currentTimeMillis() / 1000L
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$ts $sapisid $origin".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${ts}_$digest"
    }

    private fun fetchOfficialApiTrending(apiKey: String): List<MediaItem> {
        val url = "https://www.googleapis.com/youtube/v3/videos?part=snippet,contentDetails,statistics&chart=mostPopular&regionCode=ID&videoCategoryId=10&maxResults=30&key=$apiKey"
        return runCatching {
            val req = Request.Builder().url(url).build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val items = root["items"]?.jsonArray ?: return emptyList()
                items.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val snippet = obj["snippet"]?.jsonObject ?: return@mapNotNull null
                    val title = snippet["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val channel = snippet["channelTitle"]?.jsonPrimitive?.content ?: "YouTube"
                    val thumb = snippet["thumbnails"]?.jsonObject?.get("high")?.jsonObject?.get("url")?.jsonPrimitive?.content
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    val durMs = parseIsoDuration(obj["contentDetails"]?.jsonObject?.get("duration")?.jsonPrimitive?.content)
                    val views = obj["statistics"]?.jsonObject?.get("viewCount")?.jsonPrimitive?.content?.toLongOrNull()
                    MediaItem(
                        id = "yt_$id",
                        title = title,
                        artistOrChannel = channel,
                        durationMs = durMs,
                        durationText = TimeFormatters.formatDuration(durMs),
                        thumbnailUrl = thumb,
                        mediaUri = "https://www.youtube.com/watch?v=$id",
                        isVideo = true,
                        isRemote = true,
                        videoId = id,
                        viewCountText = views?.let { "$it x ditonton" } ?: "YouTube API",
                        category = "YouTube API v3"
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun fetchOfficialApiSearch(query: String, apiKey: String): List<MediaItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&regionCode=ID&maxResults=35&q=$encoded&key=$apiKey"
        return runCatching {
            val req = Request.Builder().url(url).build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val items = root["items"]?.jsonArray ?: return emptyList()
                items.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonObject?.get("videoId")?.jsonPrimitive?.content ?: return@mapNotNull null
                    val snippet = obj["snippet"]?.jsonObject ?: return@mapNotNull null
                    val title = snippet["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val channel = snippet["channelTitle"]?.jsonPrimitive?.content ?: "YouTube"
                    val thumb = snippet["thumbnails"]?.jsonObject?.get("high")?.jsonObject?.get("url")?.jsonPrimitive?.content
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    MediaItem(
                        id = "yt_$id",
                        title = title,
                        artistOrChannel = channel,
                        durationMs = 0L,
                        durationText = "API",
                        thumbnailUrl = thumb,
                        mediaUri = "https://www.youtube.com/watch?v=$id",
                        isVideo = true,
                        isRemote = true,
                        videoId = id,
                        viewCountText = "YouTube API v3",
                        category = "Search API"
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun parseIsoDuration(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val m = regex.find(iso) ?: return 0L
        val h = m.groupValues[1].toLongOrNull() ?: 0L
        val min = m.groupValues[2].toLongOrNull() ?: 0L
        val s = m.groupValues[3].toLongOrNull() ?: 0L
        return ((h * 3600L) + (min * 60L) + s) * 1000L
    }

    private fun fetchAndParseHtml(url: String, category: String, cookie: String): Pair<List<MediaItem>, String?> {
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }

            okHttpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return emptyList<MediaItem>() to null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList<MediaItem>() to null
                val items = parser.parseVideosFromHtml(body, category).map { it.toDomain() }
                val token = parser.extractContinuationToken(body)
                items to token
            }
        }.getOrElse { emptyList<MediaItem>() to null }
    }

    private fun fetchContinuation(token: String, category: String, cookie: String): Pair<List<MediaItem>, String?> {
        return runCatching {
            val payload = """
                {
                  "context": {
                    "client": {
                      "clientName": "WEB",
                      "clientVersion": "2.20240726.00.00",
                      "hl": "id",
                      "gl": "ID"
                    }
                  },
                  "continuation": "$token"
                }
            """.trimIndent()
            val builder = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }

            okHttpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return emptyList<MediaItem>() to null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList<MediaItem>() to null
                val items = parser.parseVideosFromJson(body, category).map { it.toDomain() }
                val nextToken = parser.extractContinuationToken(body)
                items to nextToken
            }
        }.getOrElse { emptyList<MediaItem>() to null }
    }

    suspend fun fetchPlaylistTracks(playlistUrl: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val cookie = if (settings.youtubeLoggedIn) settings.youtubeCookie else ""
        val listId = Regex("[?&]list=([^&]+)").find(playlistUrl)?.groupValues?.getOrNull(1)
            ?: return@withContext emptyList()
        val cleanListId = listId.removePrefix("VL")
        val seedVid = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(playlistUrl)?.groupValues?.getOrNull(1)
            ?: if (cleanListId.startsWith("RD") && cleanListId.length >= 13) cleanListId.substring(2, 13) else null

        // 0. If this is a YouTube Radio/Mix (RD...), fetch via InnerTube /youtubei/v1/next
        if (cleanListId.startsWith("RD") && !seedVid.isNullOrBlank()) {
            val nextTracks = fetchNextMixTracks(seedVid, cleanListId, cookie)
            if (nextTracks.isNotEmpty()) return@withContext nextTracks

            val watchMixUrl = "https://www.youtube.com/watch?v=$seedVid&list=$cleanListId&gl=ID&hl=id"
            val watchTracks = fetchAndParseHtml(watchMixUrl, "Mix", cookie).first.filter { !it.videoId.isNullOrBlank() }
            if (watchTracks.isNotEmpty()) return@withContext watchTracks
        }

        // 1. Try YouTube Music InnerTube browse (VL + listId)
        val browseId = if (cleanListId.startsWith("MPRE") || cleanListId.startsWith("VL")) cleanListId else "VL$cleanListId"
        val musicTracks = fetchYouTubeMusicBrowse(browseId, "Playlist", cookie)
            .filter { !it.videoId.isNullOrBlank() }
        if (musicTracks.isNotEmpty()) return@withContext musicTracks

        // 2. Try YouTube Web playlist HTML
        val webUrl = "https://www.youtube.com/playlist?list=$cleanListId&gl=ID&hl=id"
        val (webTracks, _) = fetchAndParseHtml(webUrl, "Playlist", cookie)
        val playableWeb = webTracks.filter { !it.videoId.isNullOrBlank() }
        if (playableWeb.isNotEmpty()) return@withContext playableWeb

        // 3. Fallback to NewPipe PlaylistInfo
        val npTracks = runCatching {
            val infoUrl = if (seedVid != null) "https://www.youtube.com/watch?v=$seedVid&list=$cleanListId"
            else "https://www.youtube.com/playlist?list=$cleanListId"
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, infoUrl)
            info.relatedItems.filterIsInstance<StreamInfoItem>().mapNotNull { stream ->
                val vid = Regex("""(?:v=|youtu\.be/)([a-zA-Z0-9_-]{11})""").find(stream.url)?.groupValues?.getOrNull(1)
                    ?: return@mapNotNull null
                val durMs = (stream.duration.coerceAtLeast(0L)) * 1000L
                val min = stream.duration / 60
                val sec = stream.duration % 60
                val durText = if (stream.duration > 0) String.format("%d:%02d", min, sec) else "AUDIO"
                MediaItem(
                    id = "yt_$vid",
                    title = stream.name ?: "Unknown",
                    artistOrChannel = stream.uploaderName ?: "YouTube",
                    durationMs = durMs,
                    durationText = durText,
                    thumbnailUrl = stream.thumbnails.lastOrNull()?.url ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                    mediaUri = "https://www.youtube.com/watch?v=$vid",
                    isVideo = true,
                    isRemote = true,
                    videoId = vid,
                    viewCountText = "Playlist",
                    category = "Playlist"
                )
            }
        }.getOrElse { emptyList() }
        if (npTracks.isNotEmpty()) return@withContext npTracks

        // 4. Final fallback for RD Mixes: fetch related videos via InnerTube next without playlistId
        if (!seedVid.isNullOrBlank()) {
            return@withContext fetchNextMixTracks(seedVid, null, cookie)
        }
        emptyList()
    }

    private fun fetchNextMixTracks(videoId: String, playlistId: String?, cookie: String): List<MediaItem> {
        return runCatching {
            val plField = if (!playlistId.isNullOrBlank()) "\"playlistId\": \"$playlistId\"," else ""
            val payload = """
                {
                  "context": {
                    "client": {
                      "clientName": "WEB",
                      "clientVersion": "2.20240726.00.00",
                      "hl": "id",
                      "gl": "ID"
                    }
                  },
                  $plField
                  "videoId": "$videoId"
                }
            """.trimIndent()
            val builder = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
            if (cookie.isNotBlank()) {
                builder.header("Cookie", cookie)
            }
            okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                parser.parseVideosFromJson(body, "Mix")
                    .map { it.toDomain() }
                    .filter { !it.videoId.isNullOrBlank() }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun fetchYouTubeVideoMixes(): List<MediaItem> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val cookie = if (settings.youtubeLoggedIn) settings.youtubeCookie else ""
        val out = LinkedHashMap<String, MediaItem>()

        // 1. Fetch YouTube Music Home/Explore real Mixes & Playlists
        val ytmMixes = (fetchYouTubeMusicBrowse("FEmusic_home", "Mix", cookie) +
            fetchYouTubeMusicBrowse("FEmusic_explore", "Mix", cookie))
            .filter { it.videoId == null }
        ytmMixes.forEach { item ->
            out[item.id] = item.copy(durationText = "Mix", viewCountText = "Mix Video")
        }

        // 2. Fetch YouTube Web filtered Playlists/Mixes (sp=EgIQAw%3D%3D)
        val plUrl = "https://www.youtube.com/results?search_query=lagu+indonesia+terbaru&sp=EgIQAw%3D%3D&gl=ID&hl=id"
        fetchAndParseHtml(plUrl, "Mix", cookie).first
            .filter { it.videoId == null }
            .forEach { item ->
                out.putIfAbsent(
                    item.id,
                    item.copy(
                        title = if (item.title.startsWith("Mix", ignoreCase = true)) item.title else "Mix - ${item.title}",
                        durationText = "Mix",
                        viewCountText = "Mix Video"
                    )
                )
            }

        // 3. Build real YouTube RD-Mixes from popular Indonesian music videos so Mix cards are always rich & playable
        val seedVideos = fetchAndParseHtml(
            "https://www.youtube.com/results?search_query=lagu+pop+rock+indonesia+official+music+video&gl=ID&hl=id",
            "Mix",
            cookie
        ).first.filter { !it.videoId.isNullOrBlank() }

        seedVideos.forEach { v ->
            val vid = v.videoId ?: return@forEach
            val rdId = "yt_pl_RD$vid"
            out.putIfAbsent(
                rdId,
                MediaItem(
                    id = rdId,
                    title = if (v.title.startsWith("Mix", ignoreCase = true)) v.title else "Mix - ${v.title}",
                    artistOrChannel = "${v.artistOrChannel}, dan lainnya",
                    durationMs = 0L,
                    durationText = "Mix",
                    thumbnailUrl = v.thumbnailUrl,
                    mediaUri = "https://www.youtube.com/playlist?list=RD$vid",
                    isVideo = false,
                    isRemote = true,
                    videoId = null,
                    viewCountText = "Mix Video",
                    category = "Mix"
                )
            )
        }

        out.values.toList()
    }

}