package com.awracyber.play.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.apple.AppleMusicDataSource
import com.awracyber.play.data.remote.joox.JooxDataSource
import com.awracyber.play.data.remote.spotify.SpotifyDataSource
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.domain.usecase.SearchYouTubeUseCase
import com.awracyber.play.domain.usecase.ToggleFavoriteUseCase
import com.awracyber.play.presentation.player.PlaybackManager
import com.awracyber.play.presentation.playlist.SelectedPlaylistHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SearchPlatform(val label: String) {
    YOUTUBE_MUSIC("YT Music"),
    YOUTUBE("YouTube"),
    JOOX("JOOX"),
    SPOTIFY("Spotify"),
    APPLE_MUSIC("Apple Music")
}

data class SearchUiState(
    val query: String = "",
    val selectedPlatform: SearchPlatform = SearchPlatform.YOUTUBE_MUSIC,
    val resultsState: Resource<List<MediaItem>> = Resource.Empty,
    val hasSearched: Boolean = false
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchYouTubeUseCase: SearchYouTubeUseCase,
    private val jooxDataSource: JooxDataSource,
    private val spotifyDataSource: SpotifyDataSource,
    private val appleMusicDataSource: AppleMusicDataSource,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val localMediaRepository: LocalMediaRepository,
    private val settingsRepository: SettingsRepository,
    private val playbackManager: PlaybackManager,
    private val selectedPlaylistHolder: SelectedPlaylistHolder
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = localMediaRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val recentSearches: StateFlow<List<String>> = settingsRepository.settings
        .map { it.recentSearches }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _uiState.update {
            if (newQuery.isBlank()) it.copy(query = newQuery, hasSearched = false)
            else it.copy(query = newQuery)
        }
    }

    fun selectPlatform(platform: SearchPlatform) {
        if (_uiState.value.selectedPlatform == platform) return
        _uiState.update { it.copy(selectedPlatform = platform) }
        if (_uiState.value.query.isNotBlank() && _uiState.value.hasSearched) {
            submitSearch()
        }
    }

    fun submitSearch(overrideQuery: String? = null) {
        val raw = (overrideQuery ?: _uiState.value.query).trim()
        if (raw.isEmpty()) return
        val platform = _uiState.value.selectedPlatform
        _uiState.update { it.copy(query = raw, hasSearched = true, resultsState = Resource.Loading) }

        viewModelScope.launch {
            settingsRepository.addSearchHistory(raw)
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            when (platform) {
                SearchPlatform.YOUTUBE_MUSIC, SearchPlatform.YOUTUBE -> {
                    searchYouTubeUseCase(raw).collect { res ->
                        _uiState.update { it.copy(resultsState = res) }
                    }
                }
                SearchPlatform.JOOX -> {
                    runCatching { jooxDataSource.search(raw) }
                        .onSuccess { list ->
                            _uiState.update { it.copy(resultsState = if (list.isEmpty()) Resource.Empty else Resource.Success(list)) }
                        }
                        .onFailure { err ->
                            _uiState.update { it.copy(resultsState = Resource.Error(err.localizedMessage ?: "Gagal mencari di JOOX", err)) }
                        }
                }
                SearchPlatform.SPOTIFY -> {
                    runCatching { spotifyDataSource.search(raw) }
                        .onSuccess { list ->
                            _uiState.update { it.copy(resultsState = if (list.isEmpty()) Resource.Empty else Resource.Success(list)) }
                        }
                        .onFailure { err ->
                            _uiState.update { it.copy(resultsState = Resource.Error(err.localizedMessage ?: "Gagal mencari di Spotify", err)) }
                        }
                }
                SearchPlatform.APPLE_MUSIC -> {
                    runCatching { appleMusicDataSource.search(raw) }
                        .onSuccess { list ->
                            _uiState.update { it.copy(resultsState = if (list.isEmpty()) Resource.Empty else Resource.Success(list)) }
                        }
                        .onFailure { err ->
                            _uiState.update { it.copy(resultsState = Resource.Error(err.localizedMessage ?: "Gagal mencari di Apple Music", err)) }
                        }
                }
            }
        }
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch { settingsRepository.removeSearchHistory(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { settingsRepository.clearSearchHistory() }
    }

    fun isPlaylistOrMix(item: MediaItem): Boolean =
        item.videoId == null && item.mediaUri.contains("list=")

    fun openPlaylist(item: MediaItem) {
        selectedPlaylistHolder.set(item)
    }

    fun playItem(item: MediaItem, list: List<MediaItem>) {
        when (_uiState.value.selectedPlatform) {
            SearchPlatform.YOUTUBE -> playbackManager.setAudioOnlyMode(false)
            SearchPlatform.YOUTUBE_MUSIC, SearchPlatform.JOOX, SearchPlatform.SPOTIFY, SearchPlatform.APPLE_MUSIC -> playbackManager.setAudioOnlyMode(!item.isVideo)
        }
        playbackManager.playMedia(item, list)
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { toggleFavoriteUseCase(item) }
    }
}
