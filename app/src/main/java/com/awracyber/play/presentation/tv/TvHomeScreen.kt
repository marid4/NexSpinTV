package com.awracyber.play.presentation.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.awracyber.play.domain.model.MediaItem
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.presentation.components.CyberEmptyView
import com.awracyber.play.presentation.components.CyberErrorView
import com.awracyber.play.presentation.components.CyberLoadingView
import com.awracyber.play.presentation.home.HomeMoodChip
import com.awracyber.play.presentation.home.AppleMusicTab
import com.awracyber.play.presentation.home.HomePlatform
import com.awracyber.play.presentation.home.HomeViewModel
import com.awracyber.play.presentation.home.JooxTab
import com.awracyber.play.presentation.home.SpotifyTab
import com.awracyber.play.presentation.home.YouTubeVideoChip
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary

@Composable
fun TvHomeScreen(
    onOpenPlayer: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenPlaylist: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()

    val jooxGreen = Color(0xFF00E676)
    val ytRed = Color(0xFFFF0033)
    val spotifyGreen = Color(0xFF1DB954)
    val appleRed = Color(0xFFFA243C)

    fun playListItem(item: MediaItem, queue: List<MediaItem>) {
        if (viewModel.isPlaylistOrMix(item)) {
            viewModel.openPlaylist(item)
            onOpenPlaylist()
        } else {
            viewModel.playItem(item, queue)
            onOpenPlayer()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 20.dp)
    ) {
        // Top TV Header + 3-Platform Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "NexSpin TV",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                LazyRow(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(HomePlatform.entries) { platform ->
                        val accent = when (platform) {
                            HomePlatform.JOOX -> jooxGreen
                            HomePlatform.SPOTIFY -> spotifyGreen
                            HomePlatform.APPLE_MUSIC -> appleRed
                            HomePlatform.YOUTUBE -> ytRed
                            HomePlatform.YOUTUBE_MUSIC -> NeonCyan
                        }
                        TvFocusableChip(
                            label = platform.label,
                            selected = state.activePlatform == platform,
                            accentColor = accent,
                            onClick = { viewModel.selectPlatform(platform) }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvFocusableButton(
                    label = "Cari",
                    icon = Icons.Default.Search,
                    onClick = onNavigateToSearch
                )
                TvFocusableButton(
                    label = "Muat Ulang",
                    icon = Icons.Default.Refresh,
                    onClick = viewModel::refresh
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Platform-specific Category Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (state.activePlatform) {
                HomePlatform.YOUTUBE_MUSIC -> {
                    items(HomeMoodChip.entries) { chip ->
                        TvFocusableChip(
                            label = chip.label,
                            selected = state.selectedChip == chip,
                            onClick = { viewModel.selectChip(chip) }
                        )
                    }
                }
                HomePlatform.YOUTUBE -> {
                    items(YouTubeVideoChip.entries) { chip ->
                        TvFocusableChip(
                            label = chip.label,
                            selected = state.selectedYouTubeChip == chip,
                            accentColor = ytRed,
                            onClick = { viewModel.selectYouTubeChip(chip) }
                        )
                    }
                }
                HomePlatform.JOOX -> {
                    items(JooxTab.entries) { tab ->
                        TvFocusableChip(
                            label = tab.label,
                            selected = state.selectedJooxTab == tab,
                            accentColor = jooxGreen,
                            onClick = { viewModel.selectJooxTab(tab) }
                        )
                    }
                }
                HomePlatform.SPOTIFY -> {
                    items(SpotifyTab.entries) { tab ->
                        TvFocusableChip(
                            label = tab.label,
                            selected = state.selectedSpotifyTab == tab,
                            accentColor = spotifyGreen,
                            onClick = { viewModel.selectSpotifyTab(tab) }
                        )
                    }
                }
                HomePlatform.APPLE_MUSIC -> {
                    items(AppleMusicTab.entries) { tab ->
                        TvFocusableChip(
                            label = tab.label,
                            selected = state.selectedAppleTab == tab,
                            accentColor = appleRed,
                            onClick = { viewModel.selectAppleTab(tab) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val activeResource = when (state.activePlatform) {
            HomePlatform.YOUTUBE_MUSIC -> state.feedState
            HomePlatform.YOUTUBE -> state.youtubeVideoFeedState
            HomePlatform.JOOX -> state.jooxFeedState
            HomePlatform.SPOTIFY -> state.spotifyFeedState
            HomePlatform.APPLE_MUSIC -> state.appleFeedState
        }

        when (activeResource) {
            is Resource.Loading -> CyberLoadingView("Memuat konten TV...")
            is Resource.Empty -> CyberEmptyView(
                title = "Feed Kosong",
                subtitle = "Tidak ada konten untuk kategori ini.",
                actionLabel = "Muat Ulang",
                onAction = viewModel::refresh
            )
            is Resource.Error -> CyberErrorView(
                message = activeResource.message,
                onRetry = viewModel::refresh
            )
            is Resource.Success -> {
                val items = activeResource.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (recentlyPlayed.isNotEmpty() && state.activePlatform == HomePlatform.YOUTUBE_MUSIC) {
                        item {
                            TvCarouselRow(
                                title = "Dengarkan Lagi",
                                items = recentlyPlayed,
                                isWide = false,
                                onItemClick = { playListItem(it, recentlyPlayed) }
                            )
                        }
                    }

                    if (state.activePlatform == HomePlatform.YOUTUBE) {
                        val grouped = linkedMapOf<String, MutableList<MediaItem>>()
                        items.forEach { media ->
                            val key = media.category?.takeIf { it.isNotBlank() } ?: state.selectedYouTubeChip.label
                            grouped.getOrPut(key) { mutableListOf() }.add(media)
                        }
                        if (grouped.size > 1) {
                            grouped.forEach { (catTitle, catItems) ->
                                val chunks = catItems.chunked(16)
                                chunks.forEachIndexed { idx, chunk ->
                                    val rowTitle = if (chunks.size > 1) "$catTitle (${idx + 1})" else catTitle
                                    item(key = "yt_row_${rowTitle}") {
                                        TvCarouselRow(
                                            title = rowTitle,
                                            items = chunk,
                                            isWide = !catTitle.contains("Shorts", ignoreCase = true),
                                            onItemClick = { playListItem(it, catItems) }
                                        )
                                    }
                                }
                            }
                        } else {
                            val chipLabel = state.selectedYouTubeChip.label
                            val ytRowTitles = listOf(
                                "$chipLabel — Video Populer & Pilihan Utama",
                                "$chipLabel — Rekomendasi Untuk Anda",
                                "$chipLabel — Sorotan & Trending",
                                "$chipLabel — Video Terbaru",
                                "$chipLabel — Pilihan Favorit Penonton",
                                "$chipLabel — Tonton Lainnya",
                                "$chipLabel — Eksplorasi Lanjutan"
                            )
                            items.chunked(14).forEachIndexed { idx, chunk ->
                                val rowTitle = ytRowTitles.getOrElse(idx) { "$chipLabel — Bagian ${idx + 1}" }
                                item(key = "yt_chunk_${idx}") {
                                    TvCarouselRow(
                                        title = rowTitle,
                                        items = chunk,
                                        isWide = idx != 2,
                                        onItemClick = { playListItem(it, items) }
                                    )
                                }
                            }
                        }
                    } else {
                        val playlists = items.filter {
                            it.videoId == null ||
                                it.durationText.contains("MIX", ignoreCase = true) ||
                                it.durationText.contains("PLAYLIST", ignoreCase = true)
                        }
                        if (playlists.isNotEmpty()) {
                            playlists.chunked(16).forEachIndexed { idx, plChunk ->
                                val plTitle = if (idx == 0) "Playlist & Mix Untuk Anda" else "Mix & Koleksi Lainnya (${idx + 1})"
                                item(key = "pl_row_${idx}") {
                                    TvCarouselRow(
                                        title = plTitle,
                                        items = plChunk,
                                        isWide = false,
                                        onItemClick = { playListItem(it, playlists) }
                                    )
                                }
                            }
                        }

                        val playableItems = items.filter { it.videoId != null }.ifEmpty { items }
                        val groupedMusic = linkedMapOf<String, MutableList<MediaItem>>()
                        playableItems.forEach { media ->
                            val key = media.category?.takeIf { it.isNotBlank() } ?: run {
                                if (state.activePlatform == HomePlatform.JOOX) "Top Hits JOOX Indonesia" else "Pilihan Teratas Indonesia"
                            }
                            groupedMusic.getOrPut(key) { mutableListOf() }.add(media)
                        }

                        if (groupedMusic.size > 1) {
                            groupedMusic.forEach { (catTitle, catItems) ->
                                val chunks = catItems.chunked(15)
                                chunks.forEachIndexed { idx, chunk ->
                                    val rowTitle = if (chunks.size > 1) "$catTitle (${idx + 1})" else catTitle
                                    item(key = "mus_cat_${rowTitle}") {
                                        TvCarouselRow(
                                            title = rowTitle,
                                            items = chunk,
                                            isWide = false,
                                            onItemClick = { playListItem(it, catItems) }
                                        )
                                    }
                                }
                            }
                        } else {
                            val fallbackTitles = when (state.activePlatform) {
                                HomePlatform.JOOX -> listOf(
                                    "Kamu Mungkin Suka",
                                    "Tangga Lagu Terpopuler JOOX",
                                    "Pilihan Editor",
                                    "Rilis Terbaru",
                                    "Orkes Dangdut"
                                )
                                HomePlatform.SPOTIFY -> listOf(
                                    "Recently Played",
                                    "Made For You",
                                    "Popular Radio",
                                    "Charts",
                                    "Popular Albums and Singles",
                                    "Popular Artists",
                                    "New Releases For You"
                                )
                                HomePlatform.APPLE_MUSIC -> listOf(
                                    "New",
                                    "Nonstop Holiday Hits",
                                    "Best New Songs",
                                    "New This Week",
                                    "Recent Releases",
                                    "Updated Playlists",
                                    "Trending Songs",
                                    "Daily Top 100",
                                    "City Charts",
                                    "Only on Apple Music"
                                )
                                else ->
                                listOf(
                                    "Pilihan Teratas Indonesia",
                                    "Trending & Viral Saat Ini",
                                    "Rekomendasi Lagu Untukmu",
                                    "Pop, Akustik & Santai",
                                    "Rilis Terbaru & Populer",
                                    "Dangdut, Koplo & Remix",
                                    "Hits Mancanegara & Barat",
                                    "Eksplorasi Musik Lainnya"
                                )
                            }
                            playableItems.chunked(14).forEachIndexed { idx, chunk ->
                                val rowTitle = fallbackTitles.getOrElse(idx) { "Pilihan Lainnya (${idx + 1})" }
                                item(key = "mus_chunk_${idx}") {
                                    TvCarouselRow(
                                        title = rowTitle,
                                        items = chunk,
                                        isWide = false,
                                        onItemClick = { playListItem(it, playableItems) }
                                    )
                                }
                            }
                        }

                        if (favorites.isNotEmpty()) {
                            item(key = "fav_row") {
                                TvCarouselRow(
                                    title = "Favorit Anda",
                                    items = favorites,
                                    isWide = false,
                                    onItemClick = { playListItem(it, favorites) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvCarouselRow(
    title: String,
    items: List<MediaItem>,
    isWide: Boolean,
    onItemClick: (MediaItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 28.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(items, key = { "${title}_${it.id}" }) { item ->
                TvFocusableCard(
                    onClick = { onItemClick(item) },
                    modifier = Modifier.width(if (isWide) 270.dp else 176.dp)
                ) { _ ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isWide) Modifier.aspectRatio(16f / 9f)
                                    else Modifier.height(166.dp)
                                )
                                .background(CyberSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!item.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (isWide) Icons.Default.PlayArrow else Icons.Default.Audiotrack,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                            if (item.durationText.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.Black.copy(alpha = 0.78f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.artistOrChannel,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
