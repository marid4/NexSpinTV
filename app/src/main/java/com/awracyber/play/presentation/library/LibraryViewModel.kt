package com.awracyber.play.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Playlist
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.usecase.ScanLocalAudioUseCase
import com.awracyber.play.domain.usecase.ScanLocalVideosUseCase
import com.awracyber.play.domain.usecase.ToggleFavoriteUseCase
import com.awracyber.play.presentation.player.PlaybackManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab(val title: String) {
    SONGS("Songs"),
    VIDEOS("Videos"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    RECENT("Recently Played"),
    PLAYLISTS("Playlists")
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val songs: List<MediaItem> = emptyList(),
    val videos: List<MediaItem> = emptyList(),
    val isScanning: Boolean = false,
    val selectedFolder: String? = null,
    val selectedPlaylist: Playlist? = null,
    val selectedPlaylistItems: List<MediaItem> = emptyList()
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val scanAudioUseCase: ScanLocalAudioUseCase,
    private val scanVideosUseCase: ScanLocalVideosUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val localMediaRepository: LocalMediaRepository,
    private val playbackManager: PlaybackManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val favorites: StateFlow<List<MediaItem>> = localMediaRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds: StateFlow<Set<String>> = localMediaRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val recentlyPlayed: StateFlow<List<MediaItem>> = localMediaRepository.observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = localMediaRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: LibraryTab) {
        _uiState.update { it.copy(selectedTab = tab, selectedFolder = null, selectedPlaylist = null) }
    }

    fun scanDeviceMedia() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val audio = scanAudioUseCase()
            val videos = scanVideosUseCase()
            _uiState.update {
                it.copy(
                    songs = audio,
                    videos = videos,
                    isScanning = false
                )
            }
        }
    }

    fun selectFolder(folderName: String?) {
        _uiState.update { it.copy(selectedFolder = folderName) }
    }

    fun openPlaylist(playlist: Playlist?) {
        _uiState.update { it.copy(selectedPlaylist = playlist, selectedPlaylistItems = emptyList()) }
        if (playlist != null) {
            viewModelScope.launch {
                localMediaRepository.observePlaylistItems(playlist.id).collect { items ->
                    _uiState.update { it.copy(selectedPlaylistItems = items) }
                }
            }
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { localMediaRepository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { localMediaRepository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            localMediaRepository.deletePlaylist(playlistId)
            if (_uiState.value.selectedPlaylist?.id == playlistId) {
                _uiState.update { it.copy(selectedPlaylist = null) }
            }
        }
    }

    fun addToPlaylist(playlistId: Long, item: MediaItem) {
        viewModelScope.launch { localMediaRepository.addToPlaylist(playlistId, item) }
    }

    fun removeFromPlaylist(playlistId: Long, mediaId: String) {
        viewModelScope.launch { localMediaRepository.removeFromPlaylist(playlistId, mediaId) }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { toggleFavoriteUseCase(item) }
    }

    fun playItem(item: MediaItem, queue: List<MediaItem>) {
        playbackManager.playMedia(item, queue)
    }
}
