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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.awracyber.play.BuildConfig
import com.awracyber.play.presentation.settings.SettingsViewModel
import com.awracyber.play.presentation.theme.AppColorTheme
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary

@Composable
fun TvSettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Pengaturan NexSpin TV",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tema Warna Glassmorphism", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppColorTheme.entries.forEach { theme ->
                        TvFocusableChip(
                            label = theme.label,
                            selected = settings.appThemeName == theme.name,
                            accentColor = theme.primary,
                            onClick = { viewModel.setAppThemeName(theme.name) }
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Equalizer & Audio Hi-Fi", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvFocusableChip(
                        label = if (settings.eqEnabled) "Equalizer: AKTIF" else "Equalizer: MATI",
                        selected = settings.eqEnabled,
                        onClick = { viewModel.setEqEnabled(!settings.eqEnabled) }
                    )
                    TvFocusableChip(
                        label = if (settings.autoLyricsEnabled) "Auto Lirik: AKTIF" else "Auto Lirik: MATI",
                        selected = settings.autoLyricsEnabled,
                        onClick = { viewModel.setAutoLyricsEnabled(!settings.autoLyricsEnabled) }
                    )
                    TvFocusableChip(
                        label = if (settings.autoPlayNext) "Auto Play Next: AKTIF" else "Auto Play Next: MATI",
                        selected = settings.autoPlayNext,
                        onClick = { viewModel.setAutoPlayNext(!settings.autoPlayNext) }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(viewModel.eqPresets) { preset ->
                        TvFocusableChip(
                            label = preset.name,
                            selected = settings.eqPresetName == preset.name,
                            onClick = { viewModel.selectEqPreset(preset) }
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tentang & Pembaruan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "NexSpin TV v${BuildConfig.VERSION_NAME} — Musik & Spirit. Pemutar musik & video Android TV dengan YouTube Music, YouTube, JOOX Indonesia, Multi-API Synced Lyrics, Equalizer 10-Band, dan YTDLP.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvFocusableButton(
                        label = "Cek Update GitHub",
                        onClick = viewModel::checkGitHubUpdate
                    )
                    TvFocusableButton(
                        label = "Bersihkan Cache YouTube",
                        onClick = viewModel::clearYouTubeCache
                    )
                }
                if (!updateStatus.isNullOrBlank()) {
                    Text(
                        text = updateStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
