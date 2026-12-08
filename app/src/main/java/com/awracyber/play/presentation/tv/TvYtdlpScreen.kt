package com.awracyber.play.presentation.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.awracyber.play.data.remote.ytdlp.YtdlpDownloadMode
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary
import com.awracyber.play.presentation.ytdlp.YtdlpViewModel

@Composable
fun TvYtdlpScreen(
    onOpenPlayer: () -> Unit,
    viewModel: YtdlpViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "YTDLP Downloader TV",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            TvFocusableButton(
                label = if (state.isUpdatingBinary) "Memperbarui..." else "Update Engine",
                icon = Icons.Default.Refresh,
                onClick = viewModel::updateYtdlp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.urlInput,
                onValueChange = viewModel::onUrlChange,
                placeholder = { Text("Tempel link YouTube / Playlist / Mix...", color = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                    focusedContainerColor = CyberSurface,
                    unfocusedContainerColor = CyberSurface,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            TvFocusableButton(
                label = if (state.isDownloading) "Batal" else "Unduh",
                icon = Icons.Default.Download,
                highlighted = true,
                onClick = { if (state.isDownloading) viewModel.cancelDownload() else viewModel.startDownload() }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TvFocusableChip(
                label = "Video (MP4)",
                selected = !state.audioOnly,
                onClick = { viewModel.setAudioOnly(false) }
            )
            TvFocusableChip(
                label = "Audio (MP3)",
                selected = state.audioOnly,
                onClick = { viewModel.setAudioOnly(true) }
            )
            TvFocusableChip(
                label = "Single",
                selected = state.downloadMode == YtdlpDownloadMode.SINGLE,
                onClick = { viewModel.setDownloadMode(YtdlpDownloadMode.SINGLE) }
            )
            TvFocusableChip(
                label = "Playlist",
                selected = state.downloadMode == YtdlpDownloadMode.PLAYLIST,
                onClick = { viewModel.setDownloadMode(YtdlpDownloadMode.PLAYLIST) }
            )
        }

        if (state.isDownloading || state.statusLog.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            if (state.isDownloading) {
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth(), color = NeonCyan)
            }
            if (state.statusLog.isNotBlank()) {
                Text(state.statusLog, style = MaterialTheme.typography.bodySmall, color = NeonCyan, maxLines = 2)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Hasil Unduhan (${state.downloads.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.downloads, key = { "tv_dl_${it.id}" }) { item ->
                TvFocusableCard(
                    onClick = {
                        viewModel.playDownloaded(item)
                        onOpenPlayer()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { _ ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.artistOrChannel, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                        }
                        androidx.compose.material3.Icon(Icons.Default.PlayArrow, contentDescription = "Putar", tint = NeonCyan)
                    }
                }
            }
        }
    }
}
