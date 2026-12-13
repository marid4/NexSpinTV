package com.awracyber.play.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.apple.AppleMusicDataSource
import com.awracyber.play.data.remote.joox.JooxDataSource
import com.awracyber.play.data.remote.spotify.SpotifyDataSource
import com.awracyber.play.data.remote.youtube.YouTubeScraperDataSource
import com.awracyber.play.domain.model.FeedCategory
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.domain.repository.LocalMediaRepository
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.domain.usecase.GetYouTubeFeedUseCase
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class HomePlatform(val label: String) {
    YOUTUBE_MUSIC("YT Music"),
    YOUTUBE("YouTube"),
    JOOX("JOOX"),
    SPOTIFY("Spotify"),
    APPLE_MUSIC("Apple Music")
}

enum class HomeMoodChip(
    val label: String,
    val category: FeedCategory?,
    val searchQuery: String?,
    val isJooxChip: Boolean = false
) {
    ALL("Semua", FeedCategory.TRENDING, null, isJooxChip = true),
    ENERGIZE("Mengisi energi", null, "lagu semangat mengisi energi playlist indonesia", isJooxChip = true),
    RELAX("Bersantai", null, "lagu santai akustik indonesia", isJooxChip = true),
    HAPPY("Senang", null, "lagu ceria senang upbeat indonesia", isJooxChip = true),
    SAD("Sedih", null, "lagu galau sedih indonesia", isJooxChip = true),
    PARTY("Pesta", null, "lagu pesta party dj remix indonesia", isJooxChip = true),
    FOCUS("Fokus", null, "musik fokus belajar lofi instrumental", isJooxChip = true),
    ROMANCE("Romansa", null, "lagu romantis cinta indonesia", isJooxChip = true),
    COMMUTE("Perjalanan", null, "lagu perjalanan road trip indonesia", isJooxChip = true),
    WORKOUT("Olahraga", null, "lagu olahraga gym workout energik", isJooxChip = true),
    SLEEP("Tidur", null, "musik pengantar tidur ambient tenang", isJooxChip = true)
}

enum class YouTubeVideoChip(
    val label: String,
    val category: FeedCategory?,
    val searchQuery: String?
) {
    ALL("Semua", null, "video trending populer indonesia terbaru hari ini"),
    MUSIC("Musik", null, "video musik indonesia terbaru official"),
    MIX("Mix", null, "Mix - lagu indonesia playlist"),
    LIVE("Live", null, "live streaming indonesia sekarang"),
    FOOTBALL("Sepak Bola", null, "highlights sepak bola terbaru liga inggris liga champions timnas indonesia"),
    SHORTS("Shorts", null, "youtube shorts viral indonesia terbaru"),
    GAMING("Game", null, "gaming indonesia terbaru"),
    NEWS("Berita", null, "berita terkini indonesia hari ini"),
    PODCAST("Podcast", null, "podcast indonesia terbaru"),
    TECH("Teknologi", null, "review gadget teknologi indonesia"),
    COOKING("Kuliner", null, "vlog kuliner indonesia")
}

enum class JooxTab(val label: String, val query: String?) {
    DISCOVER("Discover", null),
    CHARTS("Top Charts", "lagu indonesia terpopuler"),
    VIDEO("Video", "video musik official indonesia"),
    RADIO("Radio", "mix radio hits indonesia"),
    KARAOKE("Karaoke", "lagu karaoke populer indonesia"),
    PLAYLIST("Playlist", "playlist hits indonesia terbaru")
}

enum class SpotifyTab(val label: String, val query: String?) {
    DISCOVER("Discover", "top hits indonesia spotify viral"),
    TOP_50("Top 50 ID", "lagu indonesia terpopuler 2025 2026"),
    VIRAL("Viral", "lagu viral tiktok indonesia"),
    MIX("Daily Mix", "mix lagu pop akustik indonesia"),
    PODCAST("Podcast", "podcast indonesia populer")
}

enum class AppleMusicTab(val label: String, val query: String?, val isVideo: Boolean = false) {
    TOP_CHARTS("Top Charts", null, false),
    HITS_ID("Hits ID", "lagu indonesia populer hits", false),
    VIDEO("Video Musik", null, true),
    POP_RNB("Pop & R&B", "pop rnb hits terbaru", false),
    CHILL("Santai", "akustik santai indonesia", false)
}

data class HomeUiState(
    val selectedChip: HomeMoodChip = HomeMoodChip.ALL,
    val selectedYouTubeChip: YouTubeVideoChip = YouTubeVideoChip.ALL,
    val selectedJooxTab: JooxTab = JooxTab.DISCOVER,
    val selectedSpotifyTab: SpotifyTab = SpotifyTab.DISCOVER,
    val selectedAppleTab: AppleMusicTab = AppleMusicTab.TOP_CHARTS,
    val feedState: Resource<List<MediaItem>> = Resource.Loading,
    val youtubeVideoFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val jooxFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val spotifyFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val appleFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val youtubeLoggedIn: Boolean = false,
    val jooxLoggedIn: Boolean = false,
    val spotifyLoggedIn: Boolean = false,
    val appleMusicLoggedIn: Boolean = false,
    val activePlatform: HomePlatform = HomePlatform.YOUTUBE_MUSIC
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getYouTubeFeed: GetYouTubeFeedUseCase,
    private val searchYouTube: SearchYouTubeUseCase,
    private val jooxDataSource: JooxDataSource,
    private val spotifyDataSource: SpotifyDataSource,
    private val appleMusicDataSource: AppleMusicDataSource,
    private val youTubeScraperDataSource: YouTubeScraperDataSource,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    localMediaRepository: LocalMediaRepository,
    private val settingsRepository: SettingsRepository,
    private val playbackManager: PlaybackManager,
    private val selectedPlaylistHolder: SelectedPlaylistHolder
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val favoriteIds: StateFlow<Set<String>> = localMediaRepository.observeFavoriteIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val favorites: StateFlow<List<MediaItem>> = localMediaRepository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<MediaItem>> = localMediaRepository.observeRecentlyPlayed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var feedJob: Job? = null
    private var ytVideoJob: Job? = null
    private var jooxJob: Job? = null
    private var spotifyJob: Job? = null
    private var appleJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                val prevYt = _uiState.value.youtubeLoggedIn
                _uiState.update {
                    it.copy(
                        youtubeLoggedIn = s.youtubeLoggedIn,
                        jooxLoggedIn = s.jooxLoggedIn,
                        spotifyLoggedIn = s.spotifyLoggedIn,
                        appleMusicLoggedIn = s.appleMusicLoggedIn
                    )
                }
                if (prevYt != s.youtubeLoggedIn) {
                    loadChip(_uiState.value.selectedChip, forceRefresh = true)
                    if (_uiState.value.activePlatform == HomePlatform.YOUTUBE) {
                        loadYouTubeVideoChip(_uiState.value.selectedYouTubeChip, forceRefresh = true)
                    }
                }
            }
        }
        loadChip(HomeMoodChip.ALL)
    }

    fun selectPlatform(platform: HomePlatform) {
        _uiState.update { it.copy(activePlatform = platform) }
        when (platform) {
            HomePlatform.YOUTUBE -> {
                if (_uiState.value.youtubeVideoFeedState !is Resource.Success) {
                    loadYouTubeVideoChip(_uiState.value.selectedYouTubeChip)
                }
            }
            HomePlatform.JOOX -> {
                if (_uiState.value.jooxFeedState !is Resource.Success) {
                    loadJooxFeed(_uiState.value.selectedJooxTab)
                }
            }
            HomePlatform.SPOTIFY -> {
                if (_uiState.value.spotifyFeedState !is Resource.Success) {
                    loadSpotifyFeed(_uiState.value.selectedSpotifyTab)
                }
            }
            HomePlatform.APPLE_MUSIC -> {
                if (_uiState.value.appleFeedState !is Resource.Success) {
                    loadAppleFeed(_uiState.value.selectedAppleTab)
                }
            }
            HomePlatform.YOUTUBE_MUSIC -> Unit
        }
    }

    fun selectChip(chip: HomeMoodChip) {
        _uiState.update { it.copy(selectedChip = chip) }
        loadChip(chip, forceRefresh = false)
    }

    fun selectYouTubeChip(chip: YouTubeVideoChip) {
        _uiState.update { it.copy(selectedYouTubeChip = chip) }
        loadYouTubeVideoChip(chip, forceRefresh = false)
    }

    fun selectJooxTab(tab: JooxTab) {
        _uiState.update { it.copy(selectedJooxTab = tab) }
        loadJooxFeed(tab)
    }

    fun selectSpotifyTab(tab: SpotifyTab) {
        _uiState.update { it.copy(selectedSpotifyTab = tab) }
        loadSpotifyFeed(tab)
    }

    fun selectAppleTab(tab: AppleMusicTab) {
        _uiState.update { it.copy(selectedAppleTab = tab) }
        loadAppleFeed(tab)
    }

    fun refresh() {
        when (_uiState.value.activePlatform) {
            HomePlatform.JOOX -> loadJooxFeed(_uiState.value.selectedJooxTab)
            HomePlatform.SPOTIFY -> loadSpotifyFeed(_uiState.value.selectedSpotifyTab)
            HomePlatform.APPLE_MUSIC -> loadAppleFeed(_uiState.value.selectedAppleTab)
            HomePlatform.YOUTUBE -> loadYouTubeVideoChip(_uiState.value.selectedYouTubeChip, forceRefresh = true)
            HomePlatform.YOUTUBE_MUSIC -> loadChip(_uiState.value.selectedChip, forceRefresh = true)
        }
    }

    private fun loadChip(chip: HomeMoodChip, forceRefresh: Boolean = false) {
        feedJob?.cancel()
        _uiState.update { it.copy(selectedChip = chip, feedState = Resource.Loading) }
        feedJob = viewModelScope.launch {
            val flow = if (chip.category != null) {
                getYouTubeFeed(chip.category, forceRefresh)
            } else {
                searchYouTube(chip.searchQuery.orEmpty(), forceRefresh)
            }
            flow.collect { res ->
                _uiState.update { it.copy(feedState = res) }
            }
        }
    }

    private fun loadYouTubeVideoChip(chip: YouTubeVideoChip, forceRefresh: Boolean = false) {
        ytVideoJob?.cancel()
        _uiState.update { it.copy(selectedYouTubeChip = chip, youtubeVideoFeedState = Resource.Loading) }
        ytVideoJob = viewModelScope.launch {
            if (chip == YouTubeVideoChip.MIX) {
                runCatching { youTubeScraperDataSource.fetchYouTubeVideoMixes() }
                    .onSuccess { list ->
                        _uiState.update {
                            it.copy(youtubeVideoFeedState = if (list.isEmpty()) Resource.Empty else Resource.Success(list))
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(youtubeVideoFeedState = Resource.Error(err.localizedMessage ?: "Gagal memuat Mix Video", err))
                        }
                    }
            } else {
                val flow = if (chip.category != null) {
                    getYouTubeFeed(chip.category, forceRefresh)
                } else {
                    searchYouTube(chip.searchQuery.orEmpty(), forceRefresh)
                }
                flow.collect { res ->
                    _uiState.update { it.copy(youtubeVideoFeedState = res) }
                }
            }
        }
    }

    private fun loadJooxFeed(tab: JooxTab) {
        jooxJob?.cancel()
        _uiState.update { it.copy(jooxFeedState = Resource.Loading) }
        jooxJob = viewModelScope.launch {
            runCatching {
                when {
                    tab == JooxTab.VIDEO -> jooxDataSource.getVideos()
                    tab.query == null -> jooxDataSource.getIndonesiaCharts()
                    else -> jooxDataSource.search(tab.query)
                }
            }.onSuccess { list ->
                if (list.isEmpty()) {
                    _uiState.update { it.copy(jooxFeedState = Resource.Empty) }
                } else {
                    _uiState.update { it.copy(jooxFeedState = Resource.Success(list)) }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(jooxFeedState = Resource.Error(err.localizedMessage ?: "Gagal memuat JOOX Indonesia", err))
                }
            }
        }
    }

    private fun loadSpotifyFeed(tab: SpotifyTab) {
        spotifyJob?.cancel()
        _uiState.update { it.copy(spotifyFeedState = Resource.Loading) }
        spotifyJob = viewModelScope.launch {
            runCatching { if (tab == SpotifyTab.DISCOVER) spotifyDataSource.getHomeDashboard() else spotifyDataSource.getHomeFeed(tab.query) }
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(spotifyFeedState = if (list.isEmpty()) Resource.Empty else Resource.Success(list))
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(spotifyFeedState = Resource.Error(err.localizedMessage ?: "Gagal memuat Spotify", err))
                    }
                }
        }
    }

    private fun loadAppleFeed(tab: AppleMusicTab) {
        appleJob?.cancel()
        _uiState.update { it.copy(appleFeedState = Resource.Loading) }
        appleJob = viewModelScope.launch {
            runCatching {
                when {
                    tab == AppleMusicTab.TOP_CHARTS -> appleMusicDataSource.getHomeDashboard()
                    tab.query == null -> appleMusicDataSource.getTopCharts(isVideo = tab.isVideo)
                    else -> appleMusicDataSource.search(tab.query, isVideo = tab.isVideo)
                }
            }
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(appleFeedState = if (list.isEmpty()) Resource.Empty else Resource.Success(list))
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(appleFeedState = Resource.Error(err.localizedMessage ?: "Gagal memuat Apple Music", err))
                    }
                }
        }
    }

    fun isPlaylistOrMix(item: MediaItem): Boolean =
        item.videoId == null && item.mediaUri.contains("list=")

    fun openPlaylist(item: MediaItem) {
        selectedPlaylistHolder.set(item)
    }

    fun playItem(item: MediaItem, list: List<MediaItem>) {
        // Never limit the queue: pass full list as queue
        playbackManager.playMedia(item, list)
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { toggleFavoriteUseCase(item) }
    }
}
