package com.awracyber.play.presentation.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.awracyber.play.BuildConfig
import com.awracyber.play.presentation.components.AuthProvider
import com.awracyber.play.presentation.components.GoogleAuthWebViewDialog
import com.awracyber.play.presentation.settings.SettingsViewModel
import com.awracyber.play.presentation.theme.AppColorTheme
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary
import kotlin.math.roundToInt

private data class EqBandGroup(
    val label: String,
    val bandIndices: List<Int>
)

private val tvFiveBandGroups = listOf(
    EqBandGroup("60 Hz", listOf(0, 1)),
    EqBandGroup("230 Hz", listOf(2, 3)),
    EqBandGroup("910 Hz", listOf(4, 5)),
    EqBandGroup("3.6 kHz", listOf(6, 7)),
    EqBandGroup("14 kHz", listOf(8, 9))
)

@Composable
fun TvSettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()

    var activeAuthProvider by remember { mutableStateOf<AuthProvider?>(null) }
    var ytCookieInput by remember { mutableStateOf(settings.youtubeCookie) }
    var jooxCookieInput by remember { mutableStateOf(settings.jooxCookie) }
    var ytApiKeyInput by remember { mutableStateOf(settings.youtubeApiKey) }
    var authStatusMessage by remember { mutableStateOf<String?>(null) }
    var showPhonePairing by remember { mutableStateOf(false) }

    LaunchedEffect(settings.youtubeCookie) {
        if (ytCookieInput.isBlank() && settings.youtubeCookie.isNotBlank()) {
            ytCookieInput = settings.youtubeCookie
        }
    }
    LaunchedEffect(settings.jooxCookie) {
        if (jooxCookieInput.isBlank() && settings.jooxCookie.isNotBlank()) {
            jooxCookieInput = settings.jooxCookie
        }
    }
    LaunchedEffect(settings.youtubeApiKey) {
        if (ytApiKeyInput.isBlank() && settings.youtubeApiKey.isNotBlank()) {
            ytApiKeyInput = settings.youtubeApiKey
        }
    }

    activeAuthProvider?.let { provider ->
        GoogleAuthWebViewDialog(
            provider = provider,
            onAuthSuccess = { cookie ->
                when (provider) {
                    AuthProvider.YOUTUBE -> {
                        viewModel.setYouTubeAuth(true, cookie)
                        ytCookieInput = cookie
                        authStatusMessage = "Login YouTube berhasil disimpan."
                    }
                    AuthProvider.JOOX -> {
                        viewModel.setJooxAuth(true, cookie)
                        jooxCookieInput = cookie
                        authStatusMessage = "Login JOOX berhasil disimpan."
                    }
                    AuthProvider.SPOTIFY -> {
                        viewModel.setSpotifyAuth(true, cookie)
                        authStatusMessage = "Login Spotify berhasil disimpan."
                    }
                    AuthProvider.APPLE_MUSIC -> {
                        viewModel.setAppleMusicAuth(true, cookie)
                        authStatusMessage = "Login Apple Music berhasil disimpan."
                    }
                }
                activeAuthProvider = null
            },
            onDismiss = { activeAuthProvider = null }
        )
    }

    if (showPhonePairing) {
        TvCompanionPairingDialog(
            onPayloadReceived = { payload ->
                val updatedItems = mutableListOf<String>()
                if (payload.ytCookie.isNotBlank()) {
                    viewModel.setYouTubeAuth(true, payload.ytCookie)
                    ytCookieInput = payload.ytCookie
                    updatedItems.add("YouTube")
                }
                if (payload.ytApiKey.isNotBlank()) {
                    viewModel.setYouTubeApiKey(payload.ytApiKey)
                    ytApiKeyInput = payload.ytApiKey
                    updatedItems.add("API Key")
                }
                if (payload.jooxCookie.isNotBlank()) {
                    viewModel.setJooxAuth(true, payload.jooxCookie)
                    jooxCookieInput = payload.jooxCookie
                    updatedItems.add("JOOX")
                }
                authStatusMessage = if (updatedItems.isNotEmpty()) {
                    "Sinkronisasi dari HP berhasil: ${updatedItems.joinToString(", ")}."
                } else {
                    "Koneksi HP berhasil, tetapi tidak ada data baru yang dikirim."
                }
                showPhonePairing = false
            },
            onDismiss = { showPhonePairing = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "Pengaturan NexSpin TV",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Form Login Akun (YouTube, JOOX, API Key)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Akun & Login Streaming",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TvFocusableButton(
                        label = "Login via HP (QR / Kode)",
                        icon = Icons.Default.QrCode2,
                        highlighted = true,
                        onClick = { showPhonePairing = true }
                    )
                }

                // YouTube Account
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun YouTube & YT Music",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (settings.youtubeLoggedIn) "Status: Terhubung" else "Status: Akun Tamu (Belum Login)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.youtubeLoggedIn) NeonCyan else TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvFocusableButton(
                            label = if (settings.youtubeLoggedIn) "Login Ulang" else "Login Google (TV)",
                            icon = Icons.Default.Login,
                            highlighted = !settings.youtubeLoggedIn,
                            onClick = { activeAuthProvider = AuthProvider.YOUTUBE }
                        )
                        if (settings.youtubeLoggedIn) {
                            TvFocusableButton(
                                label = "Logout",
                                icon = Icons.Default.Logout,
                                onClick = {
                                    viewModel.setYouTubeAuth(false, "")
                                    ytCookieInput = ""
                                    authStatusMessage = "Akun YouTube telah logout."
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ytCookieInput,
                        onValueChange = { ytCookieInput = it },
                        label = { Text("Cookie YouTube (Opsional / Manual)") },
                        placeholder = { Text("Tempel cookie SAPISID=...; SID=...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TvFocusableButton(
                        label = "Simpan Cookie",
                        icon = Icons.Default.Save,
                        onClick = {
                            val trimmed = ytCookieInput.trim()
                            viewModel.setYouTubeAuth(trimmed.isNotBlank(), trimmed)
                            authStatusMessage = if (trimmed.isNotBlank()) "Cookie YouTube disimpan." else "Cookie YouTube dikosongkan."
                        }
                    )
                }

                // YouTube Data API v3 Key
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ytApiKeyInput,
                        onValueChange = { ytApiKeyInput = it },
                        label = { Text("YouTube Data API v3 Key (Opsional)") },
                        placeholder = { Text("AIzaSy...") },
                        leadingIcon = {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        singleLine = true,
                        visualTransformation = VisualTransformation.None,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TvFocusableButton(
                        label = "Simpan API Key",
                        icon = Icons.Default.Save,
                        onClick = {
                            viewModel.setYouTubeApiKey(ytApiKeyInput.trim())
                            authStatusMessage = "YouTube API Key diperbarui."
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // JOOX Account
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun JOOX Indonesia",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (settings.jooxLoggedIn) "Status: Terhubung" else "Status: Belum Login",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.jooxLoggedIn) NeonCyan else TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvFocusableButton(
                            label = if (settings.jooxLoggedIn) "Login Ulang" else "Login JOOX (TV)",
                            icon = Icons.Default.Login,
                            highlighted = !settings.jooxLoggedIn,
                            onClick = { activeAuthProvider = AuthProvider.JOOX }
                        )
                        if (settings.jooxLoggedIn) {
                            TvFocusableButton(
                                label = "Logout",
                                icon = Icons.Default.Logout,
                                onClick = {
                                    viewModel.setJooxAuth(false, "")
                                    jooxCookieInput = ""
                                    authStatusMessage = "Akun JOOX telah logout."
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = jooxCookieInput,
                        onValueChange = { jooxCookieInput = it },
                        label = { Text("Cookie JOOX (Opsional / Manual)") },
                        placeholder = { Text("Tempel cookie wmid=...; session_key=...") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    TvFocusableButton(
                        label = "Simpan Cookie",
                        icon = Icons.Default.Save,
                        onClick = {
                            val trimmed = jooxCookieInput.trim()
                            viewModel.setJooxAuth(trimmed.isNotBlank(), trimmed)
                            authStatusMessage = if (trimmed.isNotBlank()) "Cookie JOOX disimpan." else "Cookie JOOX dikosongkan."
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Spotify & Apple Music Login
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun Spotify",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (settings.spotifyLoggedIn) "Status: Terhubung" else "Status: Mode Tamu",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.spotifyLoggedIn) NeonCyan else TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvFocusableButton(
                            label = if (settings.spotifyLoggedIn) "Login Ulang" else "Login Spotify (TV)",
                            icon = Icons.Default.Login,
                            highlighted = !settings.spotifyLoggedIn,
                            onClick = { activeAuthProvider = AuthProvider.SPOTIFY }
                        )
                        if (settings.spotifyLoggedIn) {
                            TvFocusableButton(
                                label = "Logout",
                                icon = Icons.Default.Logout,
                                onClick = {
                                    viewModel.setSpotifyAuth(false, "")
                                    authStatusMessage = "Akun Spotify telah logout."
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun Apple Music",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (settings.appleMusicLoggedIn) "Status: Terhubung" else "Status: Mode Tamu",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.appleMusicLoggedIn) NeonCyan else TextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvFocusableButton(
                            label = if (settings.appleMusicLoggedIn) "Login Ulang" else "Login Apple (TV)",
                            icon = Icons.Default.Login,
                            highlighted = !settings.appleMusicLoggedIn,
                            onClick = { activeAuthProvider = AuthProvider.APPLE_MUSIC }
                        )
                        if (settings.appleMusicLoggedIn) {
                            TvFocusableButton(
                                label = "Logout",
                                icon = Icons.Default.Logout,
                                onClick = {
                                    viewModel.setAppleMusicAuth(false, "")
                                    authStatusMessage = "Akun Apple Music telah logout."
                                }
                            )
                        }
                    }
                }

                if (!authStatusMessage.isNullOrBlank()) {
                    Text(
                        text = authStatusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 2. Tema Warna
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

        // 3. Equalizer 5-Band Seekbar & Audio Hi-Fi
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Equalizer 5-Band & Audio Hi-Fi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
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

                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(viewModel.eqPresets) { preset ->
                        TvFocusableChip(
                            label = preset.name,
                            selected = settings.eqPresetName == preset.name,
                            onClick = { viewModel.selectEqPreset(preset) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Seekbar Equalizer 5 Band (Gunakan tombol Kiri/Kanan remote pada slider atau tombol - / +)",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                val levels = settings.eqBandLevelsDb
                tvFiveBandGroups.forEach { band ->
                    val currentDb = band.bandIndices
                        .mapNotNull { idx -> levels.getOrNull(idx) }
                        .let { vals -> if (vals.isEmpty()) 0 else vals.average().roundToInt() }
                        .coerceIn(-12, 12)

                    var sliderFocused by remember { mutableStateOf(false) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (sliderFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else Color.White.copy(alpha = 0.04f)
                            )
                            .border(
                                width = if (sliderFocused) 2.dp else 1.dp,
                                color = if (sliderFocused) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = band.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(68.dp)
                        )

                        TvFocusableButton(
                            label = "-",
                            paddingHorizontal = 12.dp,
                            paddingVertical = 6.dp,
                            onClick = {
                                val next = (currentDb - 1).coerceIn(-12, 12)
                                band.bandIndices.forEach { idx -> viewModel.updateEqBand(idx, next) }
                            }
                        )

                        Slider(
                            value = currentDb.toFloat(),
                            onValueChange = { raw ->
                                val rounded = raw.roundToInt().coerceIn(-12, 12)
                                band.bandIndices.forEach { idx -> viewModel.updateEqBand(idx, rounded) }
                            },
                            valueRange = -12f..12f,
                            steps = 23,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { sliderFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown) {
                                        when (keyEvent.key) {
                                            Key.DirectionLeft -> {
                                                val next = (currentDb - 1).coerceIn(-12, 12)
                                                band.bandIndices.forEach { idx -> viewModel.updateEqBand(idx, next) }
                                                true
                                            }
                                            Key.DirectionRight -> {
                                                val next = (currentDb + 1).coerceIn(-12, 12)
                                                band.bandIndices.forEach { idx -> viewModel.updateEqBand(idx, next) }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                        )

                        TvFocusableButton(
                            label = "+",
                            paddingHorizontal = 12.dp,
                            paddingVertical = 6.dp,
                            onClick = {
                                val next = (currentDb + 1).coerceIn(-12, 12)
                                band.bandIndices.forEach { idx -> viewModel.updateEqBand(idx, next) }
                            }
                        )

                        Text(
                            text = if (currentDb > 0) "+$currentDb dB" else "$currentDb dB",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }
            }
        }

        // 4. Tentang & Pembaruan
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tentang & Pembaruan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "NexSpin TV v${BuildConfig.VERSION_NAME} — Musik & Spirit. Pemutar musik & video Android TV dengan YouTube Music, YouTube, JOOX Indonesia, Multi-API Synced Lyrics, Equalizer 5-Band/10-Band, dan YTDLP.",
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
