package com.awracyber.play.presentation.tv

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.awracyber.play.presentation.player.PlaybackManager
import com.awracyber.play.presentation.theme.CyberBackground
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.NeonPurple
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary

sealed class TvRoute(val route: String, val label: String, val icon: ImageVector?) {
    data object Home : TvRoute("tv_home", "Home", Icons.Default.Home)
    data object Library : TvRoute("tv_library", "Library", Icons.Default.LibraryMusic)
    data object Search : TvRoute("tv_search", "Search", Icons.Default.Search)
    data object Ytdlp : TvRoute("tv_ytdlp", "YTDLP", Icons.Default.Download)
    data object Settings : TvRoute("tv_settings", "Settings", Icons.Default.Settings)
    data object Player : TvRoute("tv_player", "Player", null)
    data object PlaylistDetail : TvRoute("tv_playlist_detail", "Playlist", null)
}

@Composable
fun TvMainShell(
    playbackManager: PlaybackManager,
    onExitApp: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val playbackState by playbackManager.uiState.collectAsStateWithLifecycle()
    var showExitDialog by remember { mutableStateOf(false) }

    val railItems = listOf(TvRoute.Home, TvRoute.Library, TvRoute.Search, TvRoute.Ytdlp, TvRoute.Settings)
    val isPlayerScreen = currentRoute == TvRoute.Player.route

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0A0F1F), MaterialTheme.colorScheme.background)
                )
            )
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (!isPlayerScreen) {
                // Left TV Navigation Rail (D-Pad friendly)
                Column(
                    modifier = Modifier
                        .width(96.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f))
                        .padding(vertical = 20.dp, horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(NeonCyan, NeonPurple))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "NexSpin TV",
                            tint = CyberBackground,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    railItems.forEach { dest ->
                        TvRailItem(
                            icon = dest.icon!!,
                            label = dest.label,
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(TvRoute.Home.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TvRailItem(
                        icon = Icons.Default.PowerSettingsNew,
                        label = "Exit",
                        selected = false,
                        accentColor = MaterialTheme.colorScheme.error,
                        onClick = { showExitDialog = true }
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    NavHost(
                        navController = navController,
                        startDestination = TvRoute.Home.route,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable(TvRoute.Home.route) {
                            TvHomeScreen(
                                onOpenPlayer = { navController.navigate(TvRoute.Player.route) },
                                onNavigateToSearch = { navController.navigate(TvRoute.Search.route) },
                                onOpenPlaylist = { navController.navigate(TvRoute.PlaylistDetail.route) }
                            )
                        }
                        composable(TvRoute.Library.route) {
                            TvLibraryScreen(
                                onOpenPlayer = { navController.navigate(TvRoute.Player.route) }
                            )
                        }
                        composable(TvRoute.Search.route) {
                            TvSearchScreen(
                                onOpenPlayer = { navController.navigate(TvRoute.Player.route) },
                                onOpenPlaylist = { navController.navigate(TvRoute.PlaylistDetail.route) }
                            )
                        }
                        composable(TvRoute.Ytdlp.route) {
                            TvYtdlpScreen(
                                onOpenPlayer = { navController.navigate(TvRoute.Player.route) }
                            )
                        }
                        composable(TvRoute.Settings.route) {
                            TvSettingsScreen()
                        }
                        composable(TvRoute.Player.route) {
                            TvPlayerScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(TvRoute.PlaylistDetail.route) {
                            TvPlaylistDetailScreen(
                                onBack = { navController.popBackStack() },
                                onOpenPlayer = { navController.navigate(TvRoute.Player.route) }
                            )
                        }
                    }
                }

                // Bottom Now Playing Strip for TV
                if (!isPlayerScreen) {
                    playbackState.currentItem?.let { current ->
                        var barFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (barFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                                )
                                .border(
                                    width = if (barFocused) 2.dp else 1.dp,
                                    color = if (barFocused) Color.White else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .onFocusChanged { barFocused = it.isFocused }
                                .focusable()
                                .clickable { navController.navigate(TvRoute.Player.route) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!current.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = current.thumbnailUrl,
                                    contentDescription = current.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = current.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${current.artistOrChannel} • Tekan OK untuk buka Pemutar TV",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TvFocusableButton(
                                label = "",
                                icon = if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                onClick = playbackManager::togglePlayPause,
                                paddingHorizontal = 12.dp,
                                paddingVertical = 8.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TvFocusableButton(
                                label = "",
                                icon = Icons.Default.SkipNext,
                                onClick = playbackManager::skipNext,
                                paddingHorizontal = 12.dp,
                                paddingVertical = 8.dp
                            )
                        }
                    }
                }
            }
        }

        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Keluar dari NexSpin TV?",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Pemutaran audio/video akan dihentikan. Yakin ingin menutup aplikasi TV?",
                        color = TextPrimary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitDialog = false
                            onExitApp()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Keluar", color = TextPrimary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExitDialog = false }) {
                        Text("Batal", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun TvRailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    focused -> accentColor.copy(alpha = 0.28f)
                    selected -> accentColor.copy(alpha = 0.18f)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected || focused) accentColor else TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected || focused) TextPrimary else TextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
