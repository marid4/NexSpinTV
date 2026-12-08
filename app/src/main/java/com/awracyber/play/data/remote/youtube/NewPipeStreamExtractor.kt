package com.awracyber.play.data.remote.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NPRequest
import org.schabi.newpipe.extractor.downloader.Response as NPResponse
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedYouTubeStream(
    val videoUrl: String,
    val audioUrl: String? = null,
    val isHls: Boolean = false
)

@Singleton
class NewPipeStreamExtractor @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    private val initialized = AtomicBoolean(false)

    private fun ensureInit() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(OkHttpNewPipeDownloader(okHttpClient), Localization("id", "ID"), ContentCountry("ID"))
        }
    }

    suspend fun extractStream(videoId: String): ExtractedYouTubeStream? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(8500L) {
            runCatching {
                ensureInit()
                val watchUrl = "https://www.youtube.com/watch?v=$videoId"
                val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl)

                // 1. Prefer muxed MP4 stream <= 1080p for fast native ExoPlayer startup
                val bestMuxed = info.videoStreams
                    .filter { !it.content.isNullOrBlank() }
                    .sortedByDescending { it.resolution?.replace("p", "")?.toIntOrNull() ?: 0 }
                    .firstOrNull { (it.resolution?.replace("p", "")?.toIntOrNull() ?: 0) <= 1080 }
                    ?: info.videoStreams.firstOrNull { !it.content.isNullOrBlank() }

                if (bestMuxed != null && !bestMuxed.content.isNullOrBlank()) {
                    return@runCatching ExtractedYouTubeStream(videoUrl = bestMuxed.content)
                }

                // 2. Fallback to HLS playlist if available
                val hlsUrl = info.hlsUrl
                if (!hlsUrl.isNullOrBlank()) {
                    return@runCatching ExtractedYouTubeStream(videoUrl = hlsUrl, isHls = true)
                }

                // 3. Adaptive video-only + audio-only streams
                val bestVideo = info.videoOnlyStreams
                    .filter { !it.content.isNullOrBlank() }
                    .sortedByDescending { it.resolution?.replace("p", "")?.toIntOrNull() ?: 0 }
                    .firstOrNull { (it.resolution?.replace("p", "")?.toIntOrNull() ?: 0) <= 1080 }
                val bestAudio = info.audioStreams
                    .filter { !it.content.isNullOrBlank() }
                    .maxByOrNull { it.averageBitrate }

                if (bestVideo != null && bestAudio != null) {
                    return@runCatching ExtractedYouTubeStream(
                        videoUrl = bestVideo.content,
                        audioUrl = bestAudio.content
                    )
                }

                null
            }.getOrNull()
        }
    }
}

private class OkHttpNewPipeDownloader(
    private val client: OkHttpClient
) : Downloader() {

    @Throws(IOException::class)
    override fun execute(request: NPRequest): NPResponse {
        val builder = Request.Builder()
            .url(request.url())
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            )

        request.headers().forEach { (name, values) ->
            values.forEach { value ->
                builder.addHeader(name, value)
            }
        }

        val bodyBytes = request.dataToSend()
        when (request.httpMethod().uppercase()) {
            "POST" -> builder.post((bodyBytes ?: ByteArray(0)).toRequestBody("application/json".toMediaTypeOrNull()))
            "HEAD" -> builder.head()
            else -> builder.get()
        }

        client.newCall(builder.build()).execute().use { resp ->
            val responseBody = resp.body?.string()
            val latestUrl = resp.request.url.toString()
            return NPResponse(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                responseBody,
                latestUrl
            )
        }
    }
}
