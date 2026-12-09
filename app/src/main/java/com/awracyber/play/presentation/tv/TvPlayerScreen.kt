package com.awracyber.play.presentation.tv

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.awracyber.play.presentation.components.LacunaTagEditorDialog
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.awracyber.play.presentation.player.PlayerViewModel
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
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.playbackManager.uiState.collectAsStateWithLifecycle()
    val controller by viewModel.playbackManager.controllerFlow.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val item = state.currentItem

    var isFullscreen by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }
    var showLacunaTagEditor by remember { mutableStateOf(false) }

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

    if (showLacunaTagEditor) {
        LacunaTagEditorDialog(onDismiss = { showLacunaTagEditor = false })
    }

    if (showTagEditor && item != null) {
        var editTitle by remember(item.id) { mutableStateOf(item.title) }
        var editArtist by remember(item.id) { mutableStateOf(item.artistOrChannel) }
        var editThumb by remember(item.id) { mutableStateOf(item.thumbnailUrl.orEmpty()) }

        Dialog(
            onDismissRequest = { showTagEditor = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .width(560.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(CyberBackground)
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tag Editor Lagu & Video",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                    TvFocusableButton(
                        label = "Tutup",
                        icon = Icons.Default.Close,
                        onClick = { showTagEditor = false },
                        paddingHorizontal = 10.dp,
                        paddingVertical = 6.dp
                    )
                }

                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("Judul Lagu / Video") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editArtist,
                    onValueChange = { editArtist = it },
                    label = { Text("Artis / Channel") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = editThumb,
                    onValueChange = { editThumb = it },
                    label = { Text("URL Cover / Thumbnail (Opsional)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvFocusableButton(
                        label = "Simpan Tag",
                        icon = Icons.Default.Save,
                        highlighted = true,
                        onClick = {
                            viewModel.updateTrackTags(editTitle, editArtist, editThumb)
                            showTagEditor = false
                            Toast.makeText(context, "Tag diperbarui & lirik disegarkan", Toast.LENGTH_SHORT).show()
                        }
                    )
                    TvFocusableButton(
                        label = "Lacuna Web Tag",
                        icon = Icons.Default.Edit,
                        onClick = {
                            showTagEditor = false
                            showLacunaTagEditor = true
                        }
                    )
                }
            }
        }
    }

    if (isFullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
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
                                useController = false
                            }
                        },
                        update = { view -> view.player = controller },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !item?.thumbnailUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = item?.thumbnailUrl,
                        contentDescription = item?.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.Audiotrack,
                        contentDescription = null,
                        tint = NeonPurple,
                        modifier = Modifier.size(96.dp)
                    )
                }
            }

            // Floating D-Pad Fullscreen Controls Bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusableButton(
                    label = "Keluar Full",
                    icon = Icons.Default.FullscreenExit,
                    onClick = { isFullscreen = false }
                )
                TvFocusableButton(
                    label = "Prev",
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
                    label = "Next",
                    icon = Icons.Default.SkipNext,
                    onClick = { viewModel.playbackManager.skipNext() }
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1529), CyberBackground)
                )
            )
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Left Column: Video / Cover Art + Transport Controls (weight(1f) on viewport guarantees bottom buttons stay visible)
        Column(modifier = Modifier.weight(1.15f).fillMaxHeight()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusableButton(
                    label = "Kembali",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    paddingHorizontal = 12.dp,
                    paddingVertical = 7.dp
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
                    TvFocusableButton(
                        label = "Full",
                        icon = Icons.Default.Fullscreen,
                        onClick = { isFullscreen = true },
                        paddingHorizontal = 12.dp,
                        paddingVertical = 7.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Video / Cover Viewport — flexible weight so bottom controls never clip off-screen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CyberSurface)
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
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
                        Icon(
                            imageVector = Icons.Default.Audiotrack,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item?.title ?: "Belum ada media dipilih",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item?.artistOrChannel.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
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
                Text(TimeFormatters.formatDuration(state.positionMs), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                Text(TimeFormatters.formatDuration(state.durationMs), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            }

            Spacer(modifier = Modifier.height(6.dp))

            // D-Pad Transport Row (horizontally scrollable so all buttons including Next & Fullscreen are always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvFocusableButton(
                    label = "",
                    icon = Icons.Default.SkipPrevious,
                    onClick = { viewModel.playbackManager.skipPrevious() },
                    paddingHorizontal = 12.dp,
                    paddingVertical = 8.dp
                )
                TvFocusableButton(
                    label = if (state.isPlaying) "Jeda" else "Putar",
                    icon = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    highlighted = true,
                    onClick = { viewModel.playbackManager.togglePlayPause() },
                    paddingHorizontal = 14.dp,
                    paddingVertical = 8.dp
                )
                TvFocusableButton(
                    label = "Next",
                    icon = Icons.Default.SkipNext,
                    onClick = { viewModel.playbackManager.skipNext() },
                    paddingHorizontal = 12.dp,
                    paddingVertical = 8.dp
                )
                TvFocusableButton(
                    label = "",
                    icon = Icons.Default.Shuffle,
                    highlighted = state.shuffleEnabled,
                    onClick = { viewModel.playbackManager.toggleShuffle() },
                    paddingHorizontal = 10.dp,
                    paddingVertical = 8.dp
                )
                TvFocusableButton(
                    label = "",
                    icon = if (state.repeatMode == RepeatModeOption.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    highlighted = state.repeatMode != RepeatModeOption.OFF,
                    onClick = { viewModel.playbackManager.cycleRepeatMode() },
                    paddingHorizontal = 10.dp,
                    paddingVertical = 8.dp
                )
                if (item != null) {
                    val isFav = item.id in favoriteIds
                    TvFocusableButton(
                        label = "",
                        icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        highlighted = isFav,
                        accentColor = CyberPink,
                        onClick = { viewModel.toggleFavorite(item) },
                        paddingHorizontal = 10.dp,
                        paddingVertical = 8.dp
                    )
                    if (item.isRemote) {
                        val dlAudio = state.isAudioOnlyMode || !item.isVideo
                        TvFocusableButton(
                            label = if (downloadState.isDownloading) "${(downloadState.progress * 100).toInt()}%" else if (dlAudio) "DL MP3" else "DL MP4",
                            icon = Icons.Default.Download,
                            highlighted = downloadState.isDownloading,
                            onClick = { viewModel.downloadCurrentMedia(item, audioOnly = dlAudio) },
                            paddingHorizontal = 12.dp,
                            paddingVertical = 8.dp
                        )
                    }
                    TvFocusableButton(
                        label = "Tag Editor",
                        icon = Icons.Default.Edit,
                        onClick = { showTagEditor = true },
                        paddingHorizontal = 12.dp,
                        paddingVertical = 8.dp
                    )
                }
            }
        }

        // Right Column: Live Synced Multi-API Lyrics Panel (seamless blend, no box/border)
        Column(
            modifier = Modifier
                .weight(0.85f)
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                        },
                        paddingHorizontal = 12.dp,
                        paddingVertical = 8.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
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
