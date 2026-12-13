package com.awracyber.play.presentation.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.awracyber.play.domain.model.Resource
import com.awracyber.play.presentation.components.CyberEmptyView
import com.awracyber.play.presentation.components.CyberErrorView
import com.awracyber.play.presentation.components.CyberLoadingView
import com.awracyber.play.presentation.search.SearchPlatform
import com.awracyber.play.presentation.search.SearchViewModel
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary

@Composable
fun TvSearchScreen(
    onOpenPlayer: () -> Unit,
    onOpenPlaylist: () -> Unit = {},
    viewModel: SearchViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.submitSearch(spoken)
            }
        }
    }

    fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan judul lagu, artis, atau video...")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            Toast.makeText(context, "Pencarian suara tidak tersedia di perangkat ini", Toast.LENGTH_SHORT).show()
        }
    }
    val jooxGreen = Color(0xFF00E676)
    val ytRed = Color(0xFFFF0033)
    val spotifyGreen = Color(0xFF1DB954)
    val appleRed = Color(0xFFFA243C)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pencarian TV",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            SearchPlatform.entries.forEach { platform ->
                val accent = when (platform) {
                    SearchPlatform.JOOX -> jooxGreen
                    SearchPlatform.SPOTIFY -> spotifyGreen
                    SearchPlatform.APPLE_MUSIC -> appleRed
                    SearchPlatform.YOUTUBE -> ytRed
                    SearchPlatform.YOUTUBE_MUSIC -> NeonCyan
                }
                TvFocusableChip(
                    label = platform.label,
                    selected = state.selectedPlatform == platform,
                    accentColor = accent,
                    onClick = { viewModel.selectPlatform(platform) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = {
                    Text(
                        text = when (state.selectedPlatform) {
                            SearchPlatform.JOOX -> "Cari lagu, video, atau artis di JOOX..."
                            SearchPlatform.SPOTIFY -> "Cari lagu, mix, atau podcast di Spotify..."
                            SearchPlatform.APPLE_MUSIC -> "Cari lagu atau MV di Apple Music..."
                            SearchPlatform.YOUTUBE -> "Cari video atau channel di YouTube..."
                            SearchPlatform.YOUTUBE_MUSIC -> "Cari lagu atau playlist di YT Music..."
                        },
                        color = TextSecondary
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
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
                label = "Mic",
                icon = Icons.Default.Mic,
                highlighted = false,
                onClick = { startVoiceSearch() }
            )
            TvFocusableButton(
                label = "Cari",
                icon = Icons.Default.Search,
                highlighted = true,
                onClick = { viewModel.submitSearch() }
            )
        }

        if (recentSearches.isNotEmpty() && !state.hasSearched) {
            Spacer(modifier = Modifier.height(14.dp))
            Text("Histori Pencarian", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recentSearches) { q ->
                    TvFocusableChip(
                        label = q,
                        selected = false,
                        onClick = { viewModel.submitSearch(q) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!state.hasSearched) {
            CyberEmptyView(
                title = "Siap Mencari",
                subtitle = "Pilih YT Music, YouTube, atau JOOX lalu masukkan kata kunci."
            )
        } else {
            when (val res = state.resultsState) {
                is Resource.Loading -> CyberLoadingView("Mencari di ${state.selectedPlatform.label}...")
                is Resource.Empty -> CyberEmptyView("Tidak Ada Hasil", "Coba kata kunci lain.")
                is Resource.Error -> CyberErrorView(res.message, onRetry = { viewModel.submitSearch() })
                is Resource.Success -> {
                    val items = res.data
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 230.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { "tv_search_${it.id}" }) { item ->
                            TvFocusableCard(
                                onClick = {
                                    if (viewModel.isPlaylistOrMix(item)) {
                                        viewModel.openPlaylist(item)
                                        onOpenPlaylist()
                                    } else {
                                        viewModel.playItem(item, items)
                                        onOpenPlayer()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { _ ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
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
                                            Icon(Icons.Default.Audiotrack, contentDescription = null, tint = NeonCyan)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
        }
    }
}
