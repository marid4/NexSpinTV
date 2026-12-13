package com.awracyber.play.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.awracyber.play.data.remote.update.AppUpdateInfo
import com.awracyber.play.data.remote.update.GitHubUpdateChecker
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.domain.repository.UserSettings
import com.awracyber.play.domain.repository.YouTubeRepository
import com.awracyber.play.presentation.player.EqPreset
import com.awracyber.play.presentation.player.EqualizerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val youTubeRepository: YouTubeRepository,
    private val equalizerManager: EqualizerManager,
    private val updateChecker: GitHubUpdateChecker
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    private val _pendingUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val pendingUpdate: StateFlow<AppUpdateInfo?> = _pendingUpdate.asStateFlow()

    val eqPresets: List<EqPreset> = equalizerManager.presets
    val eqBandLabels: List<String> = equalizerManager.bandLabels
    val reverbPresets = equalizerManager.reverbNames

    fun setWifiOnlyScraper(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWifiOnlyScraper(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoPlayNext(enabled) }
    }

    fun setAutoLyricsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoLyricsEnabled(enabled) }
    }

    fun addMusicFolderUri(uri: String) {
        viewModelScope.launch { settingsRepository.addMusicFolderUri(uri) }
    }

    fun removeMusicFolderUri(uri: String) {
        viewModelScope.launch { settingsRepository.removeMusicFolderUri(uri) }
    }

    fun clearMusicFolderUris() {
        viewModelScope.launch { settingsRepository.clearMusicFolderUris() }
    }

    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setEqEnabled(enabled)
            equalizerManager.applyToHardware(enabled, settings.value.eqBandLevelsDb)
        }
    }

    fun selectEqPreset(preset: EqPreset) {
        viewModelScope.launch {
            settingsRepository.setEqPreset(preset.name, preset.bandsDb)
            equalizerManager.applyToHardware(settings.value.eqEnabled, preset.bandsDb)
        }
    }

    fun saveCustomEqPreset(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            settingsRepository.saveCustomEqPreset(name, settings.value.eqBandLevelsDb)
        }
    }

    fun deleteCustomEqPreset(name: String) {
        viewModelScope.launch {
            settingsRepository.deleteCustomEqPreset(name)
        }
    }

    fun updateEqBand(index: Int, dbValue: Int) {
        val updated = settings.value.eqBandLevelsDb.toMutableList()
        if (index in updated.indices) {
            updated[index] = dbValue.coerceIn(-12, 12)
            viewModelScope.launch {
                settingsRepository.setEqPreset("Custom", updated)
                equalizerManager.applyToHardware(settings.value.eqEnabled, updated)
            }
        }
    }

    fun checkGitHubUpdate() {
        viewModelScope.launch {
            _updateStatus.value = "Memeriksa rilis GitHub..."
            updateChecker.checkForUpdate()
                .onSuccess { info ->
                    _pendingUpdate.value = info
                    _updateStatus.value = if (info != null) {
                        "Versi baru tersedia: v${info.latestVersion}"
                    } else {
                        "Aplikasi sudah versi terbaru."
                    }
                }
                .onFailure { err ->
                    _updateStatus.value = "Gagal cek update: ${err.localizedMessage}"
                }
        }
    }

    fun installPendingUpdate() {
        val info = _pendingUpdate.value ?: return
        viewModelScope.launch {
            _updateStatus.value = "Mengunduh APK v${info.latestVersion}..."
            updateChecker.downloadAndInstallApk(info.apkDownloadUrl) { pct ->
                _updateStatus.value = "Mengunduh APK: ${(pct * 100).toInt()}%"
            }.onFailure { err ->
                _updateStatus.value = "Gagal mengunduh update: ${err.localizedMessage}"
            }
        }
    }

    fun setYouTubeApiKey(apiKey: String) {
        viewModelScope.launch { settingsRepository.setYouTubeApiKey(apiKey) }
    }

    fun setYouTubeAuth(loggedIn: Boolean, cookie: String) {
        viewModelScope.launch { settingsRepository.setYouTubeAuth(loggedIn, cookie) }
    }

    fun setJooxAuth(loggedIn: Boolean, cookie: String) {
        viewModelScope.launch { settingsRepository.setJooxAuth(loggedIn, cookie) }
    }

    fun setSpotifyAuth(loggedIn: Boolean, cookie: String) {
        viewModelScope.launch { settingsRepository.setSpotifyAuth(loggedIn, cookie) }
    }

    fun setAppleMusicAuth(loggedIn: Boolean, cookie: String) {
        viewModelScope.launch { settingsRepository.setAppleMusicAuth(loggedIn, cookie) }
    }

    fun updateDspEffects(
        bassStrength: Int = settings.value.bassBoostStrength,
        virtualizerStrength: Int = settings.value.virtualizerStrength,
        loudnessMb: Int = settings.value.loudnessGainMb,
        reverbPreset: Int = settings.value.reverbPreset
    ) {
        viewModelScope.launch {
            settingsRepository.setAudioDspEffects(bassStrength, virtualizerStrength, loudnessMb, reverbPreset)
            equalizerManager.applyDspEffects(bassStrength, virtualizerStrength, loudnessMb, reverbPreset)
        }
    }

    fun setAppThemeName(themeName: String) {
        viewModelScope.launch { settingsRepository.setAppThemeName(themeName) }
    }

    fun clearYouTubeCache() {
        viewModelScope.launch { youTubeRepository.clearCache() }
    }
}
