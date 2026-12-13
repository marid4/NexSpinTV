package com.awracyber.play.presentation.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.awracyber.play.data.local.db.dao.TrackTagDao
import com.awracyber.play.data.local.db.entity.TrackTagOverrideEntity
import com.awracyber.play.data.remote.lyrics.AutoLyricsService
import com.awracyber.play.data.remote.lyrics.LyricsResult
import com.awracyber.play.data.remote.youtube.NewPipeStreamExtractor
import com.awracyber.play.data.remote.youtube.YouTubeDataSource
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.RepeatModeOption
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.presentation.player.service.AwraMediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackUiState(
    val currentItem: MediaItem? = null,
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long = 0L,
    val isBuffering: Boolean = false,
    val isExtractingStream: Boolean = false,
    val useEmbedFallback: Boolean = false,
    val errorMessage: String? = null,
    val lyricsResult: LyricsResult? = null,
    val isLoadingLyrics: Boolean = false,
    val showFloatingLyrics: Boolean = false,
    val isAudioOnlyMode: Boolean = false
)

@Singleton
class PlaybackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localMediaRepository: LocalMediaRepository,
    private val streamExtractor: NewPipeStreamExtractor,
    private val youTubeDataSource: YouTubeDataSource,
    private val autoLyricsService: AutoLyricsService,
    private val settingsRepository: SettingsRepository,
    private val trackTagDao: TrackTagDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _controllerFlow = MutableStateFlow<MediaController?>(null)
    val controllerFlow: StateFlow<MediaController?> = _controllerFlow.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var extractJob: Job? = null
    private var lyricsJob: Job? = null

    init {
        connectController()
    }

    private fun connectController() {
        val token = SessionToken(context, ComponentName(context, AwraMediaSessionService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    _controllerFlow.value = controller
                    attachListener(controller)
                    startProgressTicker()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!_uiState.value.useEmbedFallback) {
                    _uiState.update { it.copy(isPlaying = isPlaying) }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!_uiState.value.useEmbedFallback) {
                    _uiState.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            durationMs = controller.duration.coerceAtLeast(it.currentItem?.durationMs ?: 0L)
                        )
                    }
                    if (playbackState == Player.STATE_ENDED && _uiState.value.currentItem?.isRemote == true) {
                        skipNext()
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: ExoMediaItem?, reason: Int) {
                if (_uiState.value.useEmbedFallback || _uiState.value.currentItem?.isRemote == true) return
                val idx = controller.currentMediaItemIndex
                val queue = _uiState.value.queue
                val current = queue.getOrNull(idx)
                _uiState.update {
                    it.copy(
                        currentIndex = idx,
                        currentItem = current ?: it.currentItem,
                        errorMessage = null
                    )
                }
                current?.let { item ->
                    scope.launch { localMediaRepository.recordPlayed(item) }
                    loadLyricsFor(item)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val current = _uiState.value.currentItem
                if (current?.isRemote == true) {
                    _uiState.update {
                        it.copy(
                            useEmbedFallback = true,
                            isExtractingStream = false,
                            isPlaying = true,
                            isBuffering = false,
                            errorMessage = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = error.localizedMessage ?: "Gagal memutar media"
                        )
                    }
                }
            }
        })
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val controller = _controllerFlow.value
                val state = _uiState.value
                if (!state.useEmbedFallback && controller != null && controller.isPlaying) {
                    _uiState.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(state.currentItem?.durationMs ?: 0L)
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    fun playMedia(item: MediaItem, queue: List<MediaItem> = listOf(item)) {
        scope.launch {
            val override = trackTagDao.getById(item.id)
            val effectiveItem = if (override != null) {
                item.copy(title = override.title, artistOrChannel = override.artistOrChannel, thumbnailUrl = override.thumbnailUrl ?: item.thumbnailUrl)
            } else item

            val normalizedQueue = queue.ifEmpty { listOf(effectiveItem) }
            val startIndex = normalizedQueue.indexOfFirst { it.id == effectiveItem.id }.coerceAtLeast(0)

            localMediaRepository.recordPlayed(effectiveItem)
            loadLyricsFor(effectiveItem)

            extractJob?.cancel()

            if (effectiveItem.mediaUri.contains("music.youtube.com/playlist?list=")) {
                val listId = effectiveItem.mediaUri.substringAfter("list=").substringBefore("&")
                _controllerFlow.value?.pause()
                _uiState.update {
                    it.copy(
                        currentItem = effectiveItem,
                        queue = normalizedQueue,
                        currentIndex = startIndex,
                        isPlaying = false,
                        isBuffering = true,
                        isExtractingStream = true,
                        useEmbedFallback = false,
                        errorMessage = null
                    )
                }
                extractJob = scope.launch {
                    val tracks = runCatching {
                        youTubeDataSource.search("${effectiveItem.title} ${effectiveItem.artistOrChannel}")
                    }.getOrElse { emptyList() }
                    val playableTracks = tracks.filter { !it.videoId.isNullOrBlank() }
                    if (playableTracks.isNotEmpty()) {
                        playMedia(playableTracks.first(), playableTracks)
                    } else {
                        _uiState.update {
                            it.copy(
                                isExtractingStream = false,
                                isBuffering = false,
                                errorMessage = "Playlist $listId tidak memiliki lagu yang dapat diputar."
                            )
                        }
                    }
                }
                return@launch
            }

            if (effectiveItem.mediaUri.startsWith("joox_query://") ||
                effectiveItem.mediaUri.startsWith("spotify_query://") ||
                effectiveItem.mediaUri.startsWith("apple_query://")
            ) {
                val query = effectiveItem.mediaUri
                    .removePrefix("joox_query://")
                    .removePrefix("spotify_query://")
                    .removePrefix("apple_query://")
                    .ifBlank { "${effectiveItem.artistOrChannel} ${effectiveItem.title}" }
                _controllerFlow.value?.pause()
                _uiState.update {
                    it.copy(
                        currentItem = effectiveItem,
                        queue = normalizedQueue,
                        currentIndex = startIndex,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = effectiveItem.durationMs,
                        isBuffering = true,
                        isExtractingStream = true,
                        useEmbedFallback = false,
                        errorMessage = null
                    )
                }

                extractJob = scope.launch {
                    val match = runCatching { youTubeDataSource.search(query).firstOrNull() }.getOrNull()
                    val videoId = match?.videoId
                    val extracted = if (!videoId.isNullOrBlank()) streamExtractor.extractStream(videoId) else null
                    val controller = _controllerFlow.value
                    if (extracted != null && controller != null) {
                        val resolvedItem = effectiveItem.copy(
                            mediaUri = extracted.videoUrl,
                            videoId = videoId,
                            thumbnailUrl = effectiveItem.thumbnailUrl ?: match?.thumbnailUrl
                        )
                        controller.setMediaItem(toExoMediaItem(resolvedItem))
                        controller.prepare()
                        controller.play()
                        _uiState.update {
                            it.copy(
                                currentItem = resolvedItem,
                                isExtractingStream = false,
                                useEmbedFallback = false,
                                isPlaying = true,
                                errorMessage = null
                            )
                        }
                    } else if (!videoId.isNullOrBlank()) {
                        val fallbackItem = effectiveItem.copy(
                            videoId = videoId,
                            thumbnailUrl = effectiveItem.thumbnailUrl ?: match?.thumbnailUrl
                        )
                        _uiState.update {
                            it.copy(
                                currentItem = fallbackItem,
                                isExtractingStream = false,
                                useEmbedFallback = true,
                                isBuffering = false,
                                isPlaying = true,
                                errorMessage = null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isExtractingStream = false,
                                isBuffering = false,
                                errorMessage = "Gagal memuat stream lagu JOOX"
                            )
                        }
                    }
                }
                return@launch
            }

            if (effectiveItem.isRemote && !effectiveItem.videoId.isNullOrBlank()) {
                _controllerFlow.value?.pause()
                _uiState.update {
                    it.copy(
                        currentItem = effectiveItem,
                        queue = normalizedQueue,
                        currentIndex = startIndex,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = effectiveItem.durationMs,
                        isBuffering = true,
                        isExtractingStream = true,
                        useEmbedFallback = false,
                        errorMessage = null
                    )
                }

                extractJob = scope.launch {
                    val extracted = streamExtractor.extractStream(effectiveItem.videoId)
                    val controller = _controllerFlow.value
                    if (extracted != null && controller != null) {
                        val resolvedItem = effectiveItem.copy(mediaUri = extracted.videoUrl)
                        controller.setMediaItem(toExoMediaItem(resolvedItem))
                        controller.prepare()
                        controller.play()
                        _uiState.update {
                            it.copy(
                                isExtractingStream = false,
                                useEmbedFallback = false,
                                isPlaying = true,
                                errorMessage = null
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isExtractingStream = false,
                                useEmbedFallback = true,
                                isBuffering = false,
                                isPlaying = true,
                                errorMessage = null
                            )
                        }
                    }
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    currentItem = effectiveItem,
                    queue = normalizedQueue,
                    currentIndex = startIndex,
                    isExtractingStream = false,
                    useEmbedFallback = false,
                    errorMessage = null
                )
            }

            val controller = _controllerFlow.value ?: return@launch
            val exoItems = normalizedQueue.map { toExoMediaItem(it) }
            controller.setMediaItems(exoItems, startIndex, 0L)
            controller.prepare()
            controller.play()
        }
    }

    private fun loadLyricsFor(item: MediaItem) {
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            val enabled = settingsRepository.settings.first().autoLyricsEnabled
            if (!enabled) {
                _uiState.update { it.copy(lyricsResult = null, isLoadingLyrics = false) }
                return@launch
            }
            _uiState.update { it.copy(isLoadingLyrics = true, lyricsResult = null) }
            val result = autoLyricsService.fetchLyrics(item)
            _uiState.update { it.copy(lyricsResult = result, isLoadingLyrics = false) }
        }
    }

    fun setAudioOnlyMode(audioOnly: Boolean) {
        _uiState.update { it.copy(isAudioOnlyMode = audioOnly) }
    }

    fun toggleFloatingLyrics() {
        _uiState.update { it.copy(showFloatingLyrics = !it.showFloatingLyrics) }
    }

    fun setFloatingLyricsVisible(visible: Boolean) {
        _uiState.update { it.copy(showFloatingLyrics = visible) }
    }

    fun updateTrackTags(item: MediaItem, newTitle: String, newArtist: String, newCoverUrl: String? = item.thumbnailUrl) {
        val cleanTitle = newTitle.trim().ifBlank { item.title }
        val cleanArtist = newArtist.trim().ifBlank { item.artistOrChannel }
        val cleanCover = newCoverUrl?.trim()?.ifBlank { null }
        scope.launch {
            trackTagDao.upsert(
                TrackTagOverrideEntity(
                    mediaId = item.id,
                    title = cleanTitle,
                    artistOrChannel = cleanArtist,
                    thumbnailUrl = cleanCover,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            val updated = item.copy(title = cleanTitle, artistOrChannel = cleanArtist, thumbnailUrl = cleanCover)
            _uiState.update { state ->
                state.copy(
                    currentItem = if (state.currentItem?.id == item.id) updated else state.currentItem,
                    queue = state.queue.map { if (it.id == item.id) updated else it }
                )
            }
            loadLyricsFor(updated)
        }
    }

    suspend fun downloadCurrentLyrics(): String? {
        val item = _uiState.value.currentItem ?: return null
        val lyrics = _uiState.value.lyricsResult ?: return null
        return autoLyricsService.downloadLyricsToStorage(item, lyrics)
    }

    fun retryNativeStream() {
        val current = _uiState.value.currentItem ?: return
        if (current.isRemote) {
            playMedia(current, _uiState.value.queue)
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.useEmbedFallback) {
            _uiState.update { it.copy(isPlaying = !it.isPlaying) }
            return
        }
        val controller = _controllerFlow.value ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun pause() {
        _controllerFlow.value?.pause()
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun seekTo(positionMs: Long) {
        if (_uiState.value.useEmbedFallback) return
        val controller = _controllerFlow.value ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return

        if (state.currentItem?.isRemote == true) {
            val nextIdx = when {
                state.shuffleEnabled && state.queue.size > 1 -> {
                    val candidates = state.queue.indices.filter { it != state.currentIndex }
                    candidates.random()
                }
                state.currentIndex + 1 < state.queue.size -> state.currentIndex + 1
                state.repeatMode == RepeatModeOption.ALL -> 0
                else -> -1
            }
            if (nextIdx in state.queue.indices) {
                playMedia(state.queue[nextIdx], state.queue)
            }
            return
        }

        val controller = _controllerFlow.value
        if (controller != null && controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (state.queue.size > 1) {
            val nextIdx = (state.currentIndex + 1) % state.queue.size
            playMedia(state.queue[nextIdx], state.queue)
        }
    }

    fun skipPrevious() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return

        if (state.currentItem?.isRemote == true) {
            val prevIdx = when {
                state.currentIndex - 1 >= 0 -> state.currentIndex - 1
                state.repeatMode == RepeatModeOption.ALL -> state.queue.lastIndex
                else -> 0
            }
            if (prevIdx in state.queue.indices) {
                playMedia(state.queue[prevIdx], state.queue)
            }
            return
        }

        val controller = _controllerFlow.value
        if (controller != null && controller.currentPosition > 3000L) {
            controller.seekTo(0L)
        } else if (controller != null && controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (state.queue.size > 1) {
            val prevIdx = if (state.currentIndex - 1 >= 0) state.currentIndex - 1 else state.queue.lastIndex
            playMedia(state.queue[prevIdx], state.queue)
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        _controllerFlow.value?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val nextMode = when (_uiState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        _controllerFlow.value?.repeatMode = when (nextMode) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
        }
        _uiState.update { it.copy(repeatMode = nextMode) }
    }

    fun updateCurrentTrackTags(title: String, artistOrChannel: String, thumbnailUrl: String?) {
        val current = _uiState.value.currentItem ?: return
        val cleanTitle = title.trim().ifBlank { current.title }
        val cleanArtist = artistOrChannel.trim().ifBlank { current.artistOrChannel }
        val cleanThumb = thumbnailUrl?.trim()?.takeIf { it.isNotBlank() } ?: current.thumbnailUrl
        val updatedItem = current.copy(
            title = cleanTitle,
            artistOrChannel = cleanArtist,
            thumbnailUrl = cleanThumb
        )
        _uiState.update { st ->
            st.copy(
                currentItem = updatedItem,
                queue = st.queue.map { if (it.id == updatedItem.id) updatedItem else it }
            )
        }
        scope.launch(Dispatchers.IO) {
            trackTagDao.upsert(
                TrackTagOverrideEntity(
                    mediaId = updatedItem.id,
                    title = cleanTitle,
                    artistOrChannel = cleanArtist,
                    thumbnailUrl = cleanThumb,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true) }
            val result = autoLyricsService.fetchLyrics(updatedItem)
            _uiState.update { it.copy(lyricsResult = result, isLoadingLyrics = false) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _controllerFlow.value?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        var remaining = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
        sleepTimerJob = scope.launch {
            while (remaining > 0L) {
                delay(1000L)
                remaining -= 1000L
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            _controllerFlow.value?.pause()
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    private fun toExoMediaItem(item: MediaItem): ExoMediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.artistOrChannel)
            .setArtworkUri(item.thumbnailUrl?.let { Uri.parse(it) })
            .build()

        val builder = ExoMediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.mediaUri)
            .setMediaMetadata(metadata)

        if (!item.subtitleUri.isNullOrBlank()) {
            val mime = if (item.subtitleUri.endsWith(".vtt", true)) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = ExoMediaItem.SubtitleConfiguration.Builder(Uri.parse(item.subtitleUri))
                .setMimeType(mime)
                .setLanguage("id")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }

        return builder.build()
    }
}
