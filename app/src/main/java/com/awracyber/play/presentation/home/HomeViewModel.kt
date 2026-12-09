package com.awracyber.play.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.joox.JooxDataSource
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
    JOOX("JOOX")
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
    RADIO("Radio", "mix radio hits indonesia"),
    KARAOKE("Karaoke", "lagu karaoke populer indonesia"),
    PLAYLIST("Playlist", "playlist hits indonesia terbaru")
}

data class HomeUiState(
    val selectedChip: HomeMoodChip = HomeMoodChip.ALL,
    val selectedYouTubeChip: YouTubeVideoChip = YouTubeVideoChip.ALL,
    val selectedJooxTab: JooxTab = JooxTab.DISCOVER,
    val feedState: Resource<List<MediaItem>> = Resource.Loading,
    val youtubeVideoFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val jooxFeedState: Resource<List<MediaItem>> = Resource.Loading,
    val youtubeLoggedIn: Boolean = false,
    val jooxLoggedIn: Boolean = false,
    val activePlatform: HomePlatform = HomePlatform.YOUTUBE_MUSIC
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getYouTubeFeed: GetYouTubeFeedUseCase,
    private val searchYouTube: SearchYouTubeUseCase,
    private val jooxDataSource: JooxDataSource,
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

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { s ->
                val prevYt = _uiState.value.youtubeLoggedIn
                _uiState.update {
                    it.copy(
                        youtubeLoggedIn = s.youtubeLoggedIn,
                        jooxLoggedIn = s.jooxLoggedIn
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

    fun refresh() {
        when (_uiState.value.activePlatform) {
            HomePlatform.JOOX -> loadJooxFeed(_uiState.value.selectedJooxTab)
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
            if (chip == YouTubeVideoChip.ALL) {
                runCatching { youTubeScraperDataSource.fetchYouTubeHomeFeed() }
                    .onSuccess { list ->
                        _uiState.update {
                            it.copy(youtubeVideoFeedState = if (list.isEmpty()) Resource.Empty else Resource.Success(list))
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(youtubeVideoFeedState = Resource.Error(err.localizedMessage ?: "Gagal memuat Beranda YouTube", err))
                        }
                    }
            } else if (chip == YouTubeVideoChip.MIX) {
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
                if (tab.query == null) {
                    jooxDataSource.getIndonesiaCharts()
                } else {
                    jooxDataSource.search(tab.query)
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
