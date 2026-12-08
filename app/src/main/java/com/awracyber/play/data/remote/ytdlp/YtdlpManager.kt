package com.awracyber.play.data.remote.ytdlp

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import com.awracyber.play.data.local.datastore.UserPreferencesDataStore
import com.awracyber.play.domain.model.MediaItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.awracyber.play.util.TimeFormatters
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class YtdlpDownloadMode(val label: String) {
    SINGLE("Single"),
    PLAYLIST("Playlist"),
    MIX("Mix Video")
}

data class YtdlpVideoInfo(
    val url: String,
    val title: String,
    val uploader: String,
    val durationSec: Long,
    val thumbnailUrl: String?
)

data class YtdlpPlaylistEntry(
    val index: Int,
    val id: String,
    val title: String,
    val url: String,
    val durationSec: Long,
    val thumbnailUrl: String? = null
)

@Singleton
class YtdlpManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val prefs: UserPreferencesDataStore
) {
    @Volatile
    private var initialized = false

    private val _pendingUrl = MutableStateFlow("")
    val pendingUrl: StateFlow<String> = _pendingUrl.asStateFlow()

    fun setPendingUrl(url: String) {
        _pendingUrl.value = url
    }

    @Synchronized
    fun ensureInit(force: Boolean = false) {
        if (!initialized || force) {
            val appCtx = context.applicationContext
            YoutubeDL.getInstance().init(appCtx)
            runCatching { FFmpeg.getInstance().init(appCtx) }
            initialized = true
        }
    }

    fun getOutputDirectory(): File {
        val customPath = runCatching { runBlocking { prefs.settingsFlow.first().ytdlpDownloadDir } }.getOrNull().orEmpty()
        if (customPath.isNotBlank()) {
            val customDir = File(customPath)
            if (customDir.exists() || customDir.mkdirs()) {
                if (customDir.canWrite()) return customDir
            }
        }

        val publicDir = runCatching {
            val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            File(base, "AwraCyberPlay").apply {
                if (!exists()) mkdirs()
            }
        }.getOrNull()

        if (publicDir != null && publicDir.exists() && publicDir.canWrite()) {
            return publicDir
        }

        val appDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
            "AwraCyberPlay"
        )
        if (!appDir.exists()) appDir.mkdirs()
        return appDir
    }

    fun createNewDownloadFolder(folderName: String): Result<String> = runCatching {
        val clean = folderName.trim().replace(Regex("[^a-zA-Z0-9._ -]"), "_")
        require(clean.isNotBlank()) { "Nama folder tidak boleh kosong" }
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val target = File(base, clean)
        if (!target.exists() && !target.mkdirs()) {
            val fallbackBase = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val fallbackTarget = File(fallbackBase, clean)
            fallbackTarget.mkdirs()
            return@runCatching fallbackTarget.absolutePath
        }
        target.absolutePath
    }

    suspend fun listDownloadedFiles(): List<MediaItem> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = getOutputDirectory()
            val thumbCacheDir = File(context.cacheDir, "ytdl_thumbs").apply { mkdirs() }
            val files = dir.listFiles()?.filter {
                it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "webm", "mp3", "m4a", "aac", "ogg")
            }?.sortedByDescending { it.lastModified() }.orEmpty()

            files.map { file ->
                val isVideo = file.extension.lowercase() in setOf("mp4", "mkv", "webm")
                val thumbUri = resolveThumbnailUri(file, isVideo, thumbCacheDir)
                MediaItem(
                    id = "ytdl_${file.absolutePath.hashCode()}",
                    title = file.nameWithoutExtension,
                    artistOrChannel = "Unduhan YTDLP",
                    durationMs = 0L,
                    durationText = file.extension.uppercase(),
                    thumbnailUrl = thumbUri,
                    mediaUri = Uri.fromFile(file).toString(),
                    isVideo = isVideo,
                    isRemote = false,
                    sizeBytes = file.length(),
                    folderName = "AwraCyberPlay",
                    filePath = file.absolutePath
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun resolveThumbnailUri(file: File, isVideo: Boolean, cacheDir: File): String? {
        if (isVideo) {
            // Coil / VideoFrameDecoder or sidecar jpg
            val sidecarJpg = File(file.parentFile, "${file.nameWithoutExtension}.jpg")
            if (sidecarJpg.exists()) return Uri.fromFile(sidecarJpg).toString()
            return Uri.fromFile(file).toString()
        }
        val cachedThumb = File(cacheDir, "${file.absolutePath.hashCode()}.jpg")
        if (cachedThumb.exists() && cachedThumb.length() > 0L) {
            return Uri.fromFile(cachedThumb).toString()
        }
        return runCatching {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(file.absolutePath)
            val art = mmr.embeddedPicture
            mmr.release()
            if (art != null && art.isNotEmpty()) {
                cachedThumb.writeBytes(art)
                Uri.fromFile(cachedThumb).toString()
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun updateBinary(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            try {
                val status = YoutubeDL.getInstance().updateYoutubeDL(
                    context.applicationContext,
                    YoutubeDL.UpdateChannel._STABLE
                )
                status?.name ?: "UP_TO_DATE"
            } catch (e: Throwable) {
                if (e.message?.contains("not installed", ignoreCase = true) == true ||
                    e.message?.contains("not initialized", ignoreCase = true) == true
                ) {
                    ensureInit(force = true)
                    val retryStatus = YoutubeDL.getInstance().updateYoutubeDL(
                        context.applicationContext,
                        YoutubeDL.UpdateChannel._STABLE
                    )
                    retryStatus?.name ?: "UP_TO_DATE"
                } else {
                    throw e
                }
            }
        }
    }

    suspend fun fetchInfo(url: String): Result<YtdlpVideoInfo> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val info = YoutubeDL.getInstance().getInfo(url.trim())
            YtdlpVideoInfo(
                url = url.trim(),
                title = info.title ?: "Video",
                uploader = info.uploader ?: "Unknown",
                durationSec = info.duration.toLong(),
                thumbnailUrl = info.thumbnail
            )
        }
    }

    suspend fun fetchPlaylistEntries(url: String, mode: YtdlpDownloadMode): Result<List<YtdlpPlaylistEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureInit()
                val req = YoutubeDLRequest(url.trim()).apply {
                    addOption("--flat-playlist")
                    addOption("--dump-single-json")
                    addOption("--yes-playlist")
                    addOption("--ignore-errors")
                    if (mode == YtdlpDownloadMode.MIX) {
                        addOption("--playlist-end", "35")
                    }
                }
                val response = YoutubeDL.getInstance().execute(req, "ytdl_list_${System.currentTimeMillis()}", null)
                val outJson = response.out.orEmpty().trim()
                if (outJson.isBlank()) return@runCatching emptyList()

                val root = json.parseToJsonElement(outJson).jsonObject
                val entriesArray = root["entries"]?.jsonArray
                if (entriesArray != null) {
                    entriesArray.mapIndexedNotNull { idx, el ->
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null
                        val title = obj["title"]?.jsonPrimitive?.content ?: return@mapIndexedNotNull null

                        // Skip unavailable, deleted, or private videos
                        if (isUnavailableTitle(title)) return@mapIndexedNotNull null

                        val entryUrl = obj["url"]?.jsonPrimitive?.content
                            ?: obj["webpage_url"]?.jsonPrimitive?.content
                            ?: "https://www.youtube.com/watch?v=$id"
                        val dur = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                        val thumb = obj["thumbnails"]?.jsonArray?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content
                            ?: obj["thumbnail"]?.jsonPrimitive?.content
                            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"

                        YtdlpPlaylistEntry(
                            index = idx + 1,
                            id = id,
                            title = title,
                            url = entryUrl,
                            durationSec = dur,
                            thumbnailUrl = thumb
                        )
                    }
                } else {
                    val id = root["id"]?.jsonPrimitive?.content ?: "single"
                    val title = root["title"]?.jsonPrimitive?.content ?: "Video"
                    if (isUnavailableTitle(title)) return@runCatching emptyList()
                    val dur = root["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                    val thumb = root["thumbnail"]?.jsonPrimitive?.content
                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
                    listOf(
                        YtdlpPlaylistEntry(
                            index = 1,
                            id = id,
                            title = title,
                            url = url.trim(),
                            durationSec = dur,
                            thumbnailUrl = thumb
                        )
                    )
                }
            }
        }

    private fun isUnavailableTitle(title: String): Boolean {
        val t = title.trim().lowercase()
        return t.isBlank() ||
            t == "[deleted video]" ||
            t == "[private video]" ||
            t == "[unavailable video]" ||
            t.contains("video unavailable") ||
            t.contains("deleted video") ||
            t.contains("private video")
    }

    suspend fun download(
        url: String,
        mode: YtdlpDownloadMode,
        audioOnly: Boolean,
        mp3BitrateKbps: Int,
        videoMaxHeight: Int,
        processId: String,
        playlistItemsSpec: String? = null,
        preferredFileName: String? = null,
        onProgress: (Float, String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInit()
            val outDir = getOutputDirectory()
            val request = YoutubeDLRequest(url.trim())
            request.addOption("--no-mtime")
            request.addOption("--ignore-errors")
            request.addOption("--embed-thumbnail")
            request.addOption("--add-metadata")
            val safeTitle = preferredFileName
                ?.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                ?.trim()
                ?.take(80)
                ?.takeIf { it.isNotBlank() }
            if (safeTitle != null) {
                request.addOption("-o", "${outDir.absolutePath}/$safeTitle.%(ext)s")
            } else {
                request.addOption("-o", "${outDir.absolutePath}/%(title).80s.%(ext)s")
            }

            when (mode) {
                YtdlpDownloadMode.SINGLE -> request.addOption("--no-playlist")
                YtdlpDownloadMode.PLAYLIST -> {
                    request.addOption("--yes-playlist")
                    if (!playlistItemsSpec.isNullOrBlank()) {
                        request.addOption("--playlist-items", playlistItemsSpec)
                    }
                }
                YtdlpDownloadMode.MIX -> {
                    request.addOption("--yes-playlist")
                    if (!playlistItemsSpec.isNullOrBlank()) {
                        request.addOption("--playlist-items", playlistItemsSpec)
                    } else {
                        request.addOption("--playlist-end", "35")
                    }
                }
            }

            if (audioOnly) {
                request.addOption("-x")
                request.addOption("--audio-format", "mp3")
                val ytQuality = when (mp3BitrateKbps) {
                    320 -> "0"
                    192 -> "5"
                    else -> "7"
                }
                request.addOption("--audio-quality", ytQuality)
            } else {
                request.addOption(
                    "-f",
                    "bestvideo[height<=$videoMaxHeight]+bestaudio/best[height<=$videoMaxHeight]/best"
                )
                request.addOption("--merge-output-format", "mp4")
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                val pct = (progress / 100f).coerceIn(0f, 1f)
                val statusText = line.ifBlank {
                    "Progress: ${progress.toInt()}% (ETA ${TimeFormatters.formatDuration(etaInSeconds * 1000L)})"
                }
                onProgress(pct, statusText)
            }
            outDir.absolutePath
        }
    }

    suspend fun deleteDownloadedFile(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val path = item.filePath ?: return@runCatching false
            val file = File(path)
            if (file.exists()) file.delete() else false
        }.getOrElse { false }
    }

    fun cancel(processId: String) {
        runCatching { YoutubeDL.getInstance().destroyProcessById(processId) }
    }
}
