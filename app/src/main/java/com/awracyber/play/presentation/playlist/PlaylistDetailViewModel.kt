package com.awracyber.play.presentation.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.youtube.YouTubeScraperDataSource
import com.awracyber.play.data.remote.ytdlp.YtdlpDownloadMode
import com.awracyber.play.data.remote.ytdlp.YtdlpManager
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.usecase.ToggleFavoriteUseCase
import com.awracyber.play.presentation.player.PlaybackManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val holder: SelectedPlaylistHolder,
    private val youTubeScraperDataSource: YouTubeScraperDataSource,
    private val playbackManager: PlaybackManager,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val ytdlpManager: YtdlpManager,
    localMediaRepository: LocalMediaRepository
) : ViewModel() {

    val playlistItem: StateFlow<MediaItem?> = holder.selected

    private val _tracksState = MutableStateFlow<Resource<List<MediaItem>>>(Resource.Loading)
    val tracksState: StateFlow<Resource<List<MediaItem>>> = _tracksState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = localMediaRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    init {
        viewModelScope.launch {
            holder.selected.collect { item ->
                if (item != null) {
                    loadTracks(item)
                }
            }
        }
    }

    fun refresh() {
        holder.selected.value?.let { loadTracks(it) }
    }

    private fun loadTracks(item: MediaItem) {
        _tracksState.value = Resource.Loading
        viewModelScope.launch {
            runCatching { youTubeScraperDataSource.fetchPlaylistTracks(item.mediaUri) }
                .onSuccess { list ->
                    _tracksState.value = if (list.isEmpty()) Resource.Empty else Resource.Success(list)
                }
                .onFailure { err ->
                    _tracksState.value = Resource.Error(err.localizedMessage ?: "Gagal memuat daftar putar", err)
                }
        }
    }

    fun playAll(tracks: List<MediaItem>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val queue = if (shuffle) tracks.shuffled() else tracks
        playbackManager.setAudioOnlyMode(true)
        playbackManager.playMedia(queue.first(), queue)
    }

    fun playTrack(track: MediaItem, tracks: List<MediaItem>) {
        playbackManager.setAudioOnlyMode(true)
        playbackManager.playMedia(track, tracks)
    }

    fun toggleBookmark(item: MediaItem) {
        viewModelScope.launch { toggleFavoriteUseCase(item) }
    }

    fun downloadPlaylist(item: MediaItem) {
        viewModelScope.launch {
            ytdlpManager.download(
                url = item.mediaUri,
                mode = YtdlpDownloadMode.PLAYLIST,
                audioOnly = true,
                mp3BitrateKbps = 320,
                videoMaxHeight = 720,
                processId = "pl_dl_${item.id}",
                onProgress = { _, _ -> }
            )
        }
    }
}
