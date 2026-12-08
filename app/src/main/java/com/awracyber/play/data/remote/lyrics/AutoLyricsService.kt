package com.awracyber.play.data.remote.lyrics

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.awracyber.play.domain.model.MediaItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val source: String,
    val rawLrc: String = ""
)

@Serializable
private data class LrcLibResponse(
    val trackName: String? = null,
    val artistName: String? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

@Singleton
class AutoLyricsService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")

    suspend fun fetchLyrics(item: MediaItem): LyricsResult? = withContext(Dispatchers.IO) {
        // 1. Auto-scan local storage (.lrc beside file, Downloads/AwraCyberPlay, Downloads/NexSpin, Music, Music/Lyrics)
        val safeTitle = item.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim()
        val candidateFiles = buildList {
            item.filePath?.let { path ->
                val audioFile = File(path)
                add(File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc"))
            }
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            add(File(File(downloads, "AwraCyberPlay"), "$safeTitle.lrc"))
            add(File(File(downloads, "NexSpin"), "$safeTitle.lrc"))
            add(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "$safeTitle.lrc"))
            add(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Lyrics/$safeTitle.lrc"))
        }

        for (lrcFile in candidateFiles) {
            if (lrcFile.exists() && lrcFile.canRead()) {
                val content = runCatching { lrcFile.readText() }.getOrNull()
                if (!content.isNullOrBlank()) {
                    val parsed = parseLrc(content)
                    if (parsed.isNotEmpty()) {
                        return@withContext LyricsResult(parsed, isSynced = true, source = "Local Storage (.lrc)", rawLrc = content)
                    }
                    val plain = parsePlainLines(content)
                    if (plain.isNotEmpty()) {
                        return@withContext LyricsResult(plain, isSynced = false, source = "Local Storage (.lrc)", rawLrc = content)
                    }
                }
            }
        }

        val cleanTitle = cleanTrackTitle(item.title)
        val cleanArtist = cleanArtistName(item.artistOrChannel)

        // 2. Query LRCLIB (/api/get then fallback to /api/search)
        fetchFromLrcLib(cleanTitle, cleanArtist)?.let { return@withContext it }

        // 3. Query NetEase Cloud Music (synced LRC support, strong coverage for Indonesian & Asian/Global pop)
        fetchFromNetEase(cleanTitle, cleanArtist)?.let { return@withContext it }

        // 4. Query Lyrics.ovh (free plain-text lyrics API)
        if (cleanArtist.isNotBlank()) {
            fetchFromLyricsOvh(cleanTitle, cleanArtist)?.let { return@withContext it }
        }

        // 5. Query Lyrist (Genius-backed free API)
        fetchFromLyrist(cleanTitle, cleanArtist)?.let { return@withContext it }

        null
    }

    private fun fetchFromLrcLib(cleanTitle: String, cleanArtist: String): LyricsResult? {
        val urls = buildList {
            if (cleanArtist.isNotBlank()) {
                add("https://lrclib.net/api/get?artist_name=${encode(cleanArtist)}&track_name=${encode(cleanTitle)}")
                add("https://lrclib.net/api/search?q=${encode("$cleanArtist $cleanTitle")}")
            }
            add("https://lrclib.net/api/search?q=${encode(cleanTitle)}")
        }

        for (queryUrl in urls) {
            val dto = runCatching {
                val req = Request.Builder()
                    .url(queryUrl)
                    .header("User-Agent", "NexSpin/1.0 (Android)")
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    if (body.trimStart().startsWith("[")) {
                        val list = json.decodeFromString<List<LrcLibResponse>>(body)
                        list.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: list.firstOrNull()
                    } else {
                        json.decodeFromString<LrcLibResponse>(body)
                    }
                }
            }.getOrNull() ?: continue

            val synced = dto.syncedLyrics
            if (!synced.isNullOrBlank()) {
                val parsed = parseLrc(synced)
                if (parsed.isNotEmpty()) {
                    return LyricsResult(parsed, isSynced = true, source = "LRCLIB Synced", rawLrc = synced)
                }
            }

            val plain = dto.plainLyrics
            if (!plain.isNullOrBlank()) {
                val lines = parsePlainLines(plain)
                if (lines.isNotEmpty()) {
                    return LyricsResult(lines, isSynced = false, source = "LRCLIB Plain", rawLrc = plain)
                }
            }
        }
        return null
    }

    private fun fetchFromNetEase(cleanTitle: String, cleanArtist: String): LyricsResult? {
        val query = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
        val searchUrl = "https://music.163.com/api/search/get/web?s=${encode(query)}&type=1&offset=0&total=true&limit=5"
        val songIds = runCatching {
            val req = Request.Builder()
                .url(searchUrl)
                .header("Referer", "https://music.163.com/")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<Long>()
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return@use emptyList<Long>()
                buildList {
                    for (i in 0 until songs.length()) {
                        val id = songs.optJSONObject(i)?.optLong("id", -1L) ?: -1L
                        if (id > 0L) add(id)
                    }
                }
            }
        }.getOrDefault(emptyList())

        for (songId in songIds) {
            val lrcText = runCatching {
                val lyricUrl = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1"
                val req = Request.Builder()
                    .url(lyricUrl)
                    .header("Referer", "https://music.163.com/")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val root = JSONObject(body)
                    root.optJSONObject("lrc")?.optString("lyric")?.takeIf { it.isNotBlank() }
                }
            }.getOrNull() ?: continue

            val parsed = parseLrc(lrcText)
            if (parsed.isNotEmpty()) {
                return LyricsResult(parsed, isSynced = true, source = "NetEase Synced", rawLrc = lrcText)
            }
            val plain = parsePlainLines(lrcText)
            if (plain.isNotEmpty()) {
                return LyricsResult(plain, isSynced = false, source = "NetEase Plain", rawLrc = lrcText)
            }
        }
        return null
    }

    private fun fetchFromLyricsOvh(cleanTitle: String, cleanArtist: String): LyricsResult? {
        val url = "https://api.lyrics.ovh/v1/${encode(cleanArtist).replace("+", "%20")}/${encode(cleanTitle).replace("+", "%20")}"
        val lyrics = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "NexSpin/1.0 (Android)")
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                JSONObject(body).optString("lyrics").takeIf { it.isNotBlank() }
            }
        }.getOrNull() ?: return null

        val lines = parsePlainLines(lyrics)
        return if (lines.isNotEmpty()) {
            LyricsResult(lines, isSynced = false, source = "Lyrics.ovh", rawLrc = lyrics)
        } else null
    }

    private fun fetchFromLyrist(cleanTitle: String, cleanArtist: String): LyricsResult? {
        val urls = buildList {
            if (cleanArtist.isNotBlank()) {
                add("https://lyrist.vercel.app/api/${encode(cleanTitle).replace("+", "%20")}/${encode(cleanArtist).replace("+", "%20")}")
            }
            add("https://lyrist.vercel.app/api/${encode(cleanTitle).replace("+", "%20")}")
        }
        for (url in urls) {
            val lyrics = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "NexSpin/1.0 (Android)")
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    JSONObject(body).optString("lyrics").takeIf { it.isNotBlank() && it != "null" }
                }
            }.getOrNull() ?: continue

            val lines = parsePlainLines(lyrics)
            if (lines.isNotEmpty()) {
                return LyricsResult(lines, isSynced = false, source = "Lyrist / Genius", rawLrc = lyrics)
            }
        }
        return null
    }

    suspend fun downloadLyricsToStorage(item: MediaItem, lyrics: LyricsResult): String? = withContext(Dispatchers.IO) {
        val safeName = item.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").take(60).ifBlank { "lyrics" }
        val fileName = "$safeName.lrc"
        val content = lyrics.rawLrc.ifBlank {
            lyrics.lines.joinToString("\n") { line ->
                val min = (line.timeMs / 60000L)
                val sec = (line.timeMs % 60000L) / 1000L
                val cs = (line.timeMs % 1000L) / 10L
                String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, cs, line.text)
            }
        }

        return@withContext runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/AwraCyberPlay")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                "Downloads/AwraCyberPlay/$fileName"
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "AwraCyberPlay"
                ).apply { mkdirs() }
                val outFile = File(dir, fileName)
                outFile.writeText(content, Charsets.UTF_8)
                outFile.absolutePath
            }
        }.getOrNull()
    }

    private fun cleanTrackTitle(raw: String): String {
        return raw
            .replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ")
            .replace(Regex("""(?i)\b(official\s*(music\s*)?video|official\s*audio|lyric\s*video|lyrics|lirik|hd|4k|mv|visualizer)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanArtistName(raw: String): String {
        return raw
            .replace("Unknown Artist", "", ignoreCase = true)
            .replace(" - Topic", "", ignoreCase = true)
            .replace(Regex("""(?i)\b(official|vevo)\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val list = mutableListOf<LyricLine>()
        for (rawLine in lrc.lines()) {
            val match = lrcRegex.find(rawLine.trim()) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: 0L
            val sec = match.groupValues[2].toLongOrNull() ?: 0L
            val msPart = match.groupValues[3]
            val ms = when (msPart.length) {
                1 -> (msPart.toLongOrNull() ?: 0L) * 100L
                2 -> (msPart.toLongOrNull() ?: 0L) * 10L
                3 -> msPart.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                list.add(LyricLine((min * 60L + sec) * 1000L + ms, text))
            }
        }
        return list.sortedBy { it.timeMs }
    }

    private fun parsePlainLines(plain: String): List<LyricLine> {
        return plain.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, line -> LyricLine(idx * 4000L, line) }
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
