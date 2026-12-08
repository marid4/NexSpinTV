package com.awracyber.play.presentation.tv

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.awracyber.play.domain.model.RepeatModeOption
import com.awracyber.play.presentation.player.FullPlayerViewModel
import com.awracyber.play.presentation.theme.CyberBackground
import com.awracyber.play.presentation.theme.CyberPink
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.NeonPurple
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary
import com.awracyber.play.util.TimeFormatters
import kotlinx.coroutines.launch

@Composable
fun TvPlayerScreen(
    onBack: () -> Unit,
    viewModel: FullPlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.playbackManager.uiState.collectAsStateWithLifecycle()
    val controller by viewModel.playbackManager.controllerFlow.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val item = state.currentItem

    val lines = state.lyricsResult?.lines.orEmpty()
    val activeIdx = lines.indexOfLast { it.timeMs <= state.positionMs }.coerceAtLeast(0)
    val lyricsListState = rememberLazyListState()

    LaunchedEffect(activeIdx, state.lyricsResult) {
        if (lines.isNotEmpty() && activeIdx in lines.indices) {
            runCatching {
                lyricsListState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1529), CyberBackground)
                )
            )
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Left Column: Video / Cover Art + Transport Controls
        Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusableButton(
                    label = "Kembali",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvFocusableChip(
                        label = "Lagu",
                        selected = state.isAudioOnlyMode,
                        onClick = { viewModel.playbackManager.setAudioOnlyMode(true) }
                    )
                    TvFocusableChip(
                        label = "Video",
                        selected = !state.isAudioOnlyMode,
                        onClick = { viewModel.playbackManager.setAudioOnlyMode(false) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Video / Cover Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CyberSurface)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.isExtractingStream -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = NeonCyan)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Memuat stream...", color = TextPrimary)
                        }
                    }
                    !state.isAudioOnlyMode && item?.isVideo == true && controller != null -> {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = controller
                                    useController = true
                                }
                            },
                            update = { view ->
                                view.player = controller
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    !item?.thumbnailUrl.isNullOrBlank() -> {
                        AsyncImage(
                            model = item?.thumbnailUrl,
                            contentDescription = item?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = item?.title ?: "Belum ada media dipilih",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item?.artistOrChannel.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val maxDur = state.durationMs.coerceAtLeast(1L)
            Slider(
                value = state.positionMs.coerceIn(0L, maxDur).toFloat(),
                onValueChange = { viewModel.playbackManager.seekTo(it.toLong()) },
                valueRange = 0f..maxDur.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = NeonCyan,
                    activeTrackColor = NeonCyan,
                    inactiveTrackColor = NeonCyan.copy(alpha = 0.25f)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(TimeFormatters.formatDuration(state.positionMs), color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                Text(TimeFormatters.formatDuration(state.durationMs), color = TextSecondary, style = MaterialTheme.typography.labelMedium)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // D-Pad Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusableButton(
                    label = "",
                    icon = Icons.Default.Shuffle,
                    highlighted = state.shuffleEnabled,
                    onClick = { viewModel.playbackManager.toggleShuffle() }
                )
                TvFocusableButton(
                    label = "",
                    icon = Icons.Default.SkipPrevious,
                    onClick = { viewModel.playbackManager.skipPrevious() }
                )
                TvFocusableButton(
                    label = if (state.isPlaying) "Jeda" else "Putar",
                    icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    highlighted = true,
                    onClick = { viewModel.playbackManager.togglePlayPause() }
                )
                TvFocusableButton(
                    label = "",
                    icon = Icons.Default.SkipNext,
                    onClick = { viewModel.playbackManager.skipNext() }
                )
                TvFocusableButton(
                    label = "",
                    icon = if (state.repeatMode == RepeatModeOption.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    highlighted = state.repeatMode != RepeatModeOption.OFF,
                    onClick = { viewModel.playbackManager.cycleRepeatMode() }
                )
                if (item != null) {
                    val isFav = item.id in favoriteIds
                    TvFocusableButton(
                        label = "",
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        highlighted = isFav,
                        accentColor = CyberPink,
                        onClick = { viewModel.toggleFavorite(item) }
                    )
                    if (item.isRemote) {
                        val dlAudio = state.isAudioOnlyMode || !item.isVideo
                        TvFocusableButton(
                            label = if (downloadState.isDownloading) "${(downloadState.progress * 100).toInt()}%" else if (dlAudio) "DL MP3" else "DL MP4",
                            icon = Icons.Default.Download,
                            highlighted = downloadState.isDownloading,
                            onClick = { viewModel.downloadCurrentMedia(item, audioOnly = dlAudio) }
                        )
                    }
                }
            }
        }

        // Right Column: Live Synced Multi-API Lyrics Panel for TV
        Column(
            modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Lirik Sinkron",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.lyricsResult?.source ?: "Local (.lrc), LRCLIB, NetEase, Lyrics.ovh & Lyrist",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (state.lyricsResult != null) {
                    TvFocusableButton(
                        label = "DL Lirik",
                        icon = Icons.Default.Download,
                        onClick = {
                            scope.launch {
                                val saved = viewModel.playbackManager.downloadCurrentLyrics()
                                Toast.makeText(
                                    context,
                                    if (saved != null) "Lirik disimpan: $saved" else "Gagal menyimpan lirik",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                state.isLoadingLyrics -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
                lines.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Lirik tidak ditemukan untuk lagu ini.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
                else -> LazyColumn(
                    state = lyricsListState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lines) { idx, line ->
                        val active = state.lyricsResult?.isSynced == true && idx == activeIdx
                        Text(
                            text = line.text,
                            style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                            color = if (active) NeonCyan else TextPrimary.copy(alpha = 0.45f),
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
