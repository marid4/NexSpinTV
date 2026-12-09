package com.awracyber.play.presentation.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.ytdlp.YtdlpDownloadMode
import com.awracyber.play.data.remote.ytdlp.YtdlpManager
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.usecase.ToggleFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerDownloadState(
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val message: String? = null
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    val playbackManager: PlaybackManager,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    localMediaRepository: LocalMediaRepository,
    val ytdlpManager: YtdlpManager
) : ViewModel() {

    val uiState: StateFlow<PlaybackUiState> = playbackManager.uiState
    val controllerFlow = playbackManager.controllerFlow

    val favoriteIds: StateFlow<Set<String>> = localMediaRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _downloadState = MutableStateFlow(PlayerDownloadState())
    val downloadState: StateFlow<PlayerDownloadState> = _downloadState.asStateFlow()

    private val activeDownloadId = "awra_player_ytdlp"

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { toggleFavoriteUseCase(item) }
    }

    fun updateTrackTags(title: String, artistOrChannel: String, thumbnailUrl: String?) {
        playbackManager.updateCurrentTrackTags(title, artistOrChannel, thumbnailUrl)
    }

    fun setAudioOnlyMode(audioOnly: Boolean) {
        playbackManager.setAudioOnlyMode(audioOnly)
    }

    fun downloadCurrentMedia(item: MediaItem, audioOnly: Boolean) {
        if (_downloadState.value.isDownloading) {
            ytdlpManager.cancel(activeDownloadId)
            _downloadState.update { it.copy(isDownloading = false, message = "Unduhan dibatalkan") }
            return
        }

        viewModelScope.launch {
            _downloadState.value = PlayerDownloadState(
                isDownloading = true,
                progress = 0f,
                message = if (audioOnly) "Mengunduh Audio MP3..." else "Mengunduh Video MP4..."
            )
            val targetUrl = if (!item.videoId.isNullOrBlank()) {
                "https://www.youtube.com/watch?v=${item.videoId}"
            } else {
                item.mediaUri
            }
            val cleanName = if (item.id.startsWith("jx_") || item.category?.contains("JOOX", true) == true) {
                "${item.artistOrChannel} - ${item.title}"
            } else {
                item.title
            }
            ytdlpManager.download(
                url = targetUrl,
                mode = YtdlpDownloadMode.SINGLE,
                audioOnly = audioOnly,
                mp3BitrateKbps = 320,
                videoMaxHeight = 720,
                processId = activeDownloadId,
                preferredFileName = cleanName,
                onProgress = { pct, _ ->
                    _downloadState.update { it.copy(progress = pct) }
                }
            ).onSuccess { outDir ->
                _downloadState.value = PlayerDownloadState(
                    isDownloading = false,
                    progress = 1f,
                    message = "Tersimpan di $outDir"
                )
            }.onFailure { err ->
                _downloadState.value = PlayerDownloadState(
                    isDownloading = false,
                    progress = 0f,
                    message = "Gagal unduh: ${err.localizedMessage ?: "Error"}"
                )
            }
        }
    }

    fun clearDownloadMessage() {
        _downloadState.update { it.copy(message = null) }
    }
}
